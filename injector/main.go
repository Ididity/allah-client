// Allah Client Injector: findet laufende Minecraft-Spiele, holt den Client live hinein und wieder heraus.
package main

import (
	"context"
	"crypto/rand"
	"embed"
	"encoding/hex"
	"encoding/json"
	"flag"
	"fmt"
	"net"
	"net/http"
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"strings"
	"sync"
	"time"
)

//go:embed ui/index.html data
var files embed.FS

func main() {
	mc := flag.String("minecraft", "", "Pfad zu .minecraft (sonst automatisch)")
	list := flag.Bool("list", false, "nur anzeigen, welche Spiele laufen")
	inject := flag.Int("inject", 0, "ohne Fenster injizieren: Prozessnummer")
	eject := flag.Int("eject", 0, "ohne Fenster entfernen: Prozessnummer")
	noOpen := flag.Bool("no-open", false, "Browserfenster nicht öffnen")
	flag.Parse()
	app := &App{dir: *mc, games: map[int]*Game{}}
	if app.dir == "" {
		app.dir = defaultDir()
	}
	var err error
	if app.tools, err = unpack(); err != nil {
		fmt.Fprintln(os.Stderr, "Fehler:", err)
		os.Exit(1)
	}
	if *list || *inject != 0 || *eject != 0 {
		l := app.Scan()
		for busy := true; busy; {
			time.Sleep(200 * time.Millisecond)
			busy = false
			l = app.list()
			for _, g := range l {
				busy = busy || g.Busy
			}
		}
		if *list {
			b, _ := json.MarshalIndent(l, "", "  ")
			fmt.Println(string(b))
			return
		}
		op, pid := "inject", *inject
		if *eject != 0 {
			op, pid = "eject", *eject
		}
		msg, err := app.Do(op, pid)
		if err != nil {
			fmt.Fprintln(os.Stderr, "Fehler:", err)
			os.Exit(1)
		}
		fmt.Println(msg)
		return
	}
	serve(app, *noOpen)
}

func serve(app *App, noOpen bool) {
	ln, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		fmt.Fprintln(os.Stderr, err)
		os.Exit(1)
	}
	raw := make([]byte, 24)
	rand.Read(raw)
	token := hex.EncodeToString(raw)
	host := ln.Addr().String()

	var mu sync.Mutex
	open, seen := 0, false
	var last time.Time
	// Nur unsere eigene Seite darf die Befehle benutzen, keine fremde Webseite.
	guard := func(h func(w http.ResponseWriter, r *http.Request)) http.HandlerFunc {
		return func(w http.ResponseWriter, r *http.Request) {
			if r.Host != host || r.URL.Query().Get("t") != token && r.Header.Get("X-Token") != token {
				http.Error(w, "nein", http.StatusForbidden)
				return
			}
			w.Header().Set("Cache-Control", "no-store")
			w.Header().Set("Referrer-Policy", "no-referrer")
			h(w, r)
		}
	}
	reply := func(w http.ResponseWriter, v any, err error) {
		w.Header().Set("Content-Type", "application/json")
		if err != nil {
			json.NewEncoder(w).Encode(map[string]any{"error": err.Error()})
			return
		}
		json.NewEncoder(w).Encode(map[string]any{"ok": v})
	}
	action := func(f func(pid int) (string, error)) http.HandlerFunc {
		return guard(func(w http.ResponseWriter, r *http.Request) {
			if r.Method != "POST" || r.Header.Get("X-Token") != token {
				http.Error(w, "nein", http.StatusForbidden)
				return
			}
			var in struct{ Pid int }
			if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&in); err != nil {
				reply(w, nil, err)
				return
			}
			msg, err := f(in.Pid)
			reply(w, msg, err)
		})
	}
	mux := http.NewServeMux()
	mux.HandleFunc("/{$}", guard(func(w http.ResponseWriter, r *http.Request) {
		b, _ := files.ReadFile("ui/index.html")
		w.Header().Set("Content-Type", "text/html; charset=utf-8")
		w.Write(b)
	}))
	mux.HandleFunc("/scan", guard(func(w http.ResponseWriter, r *http.Request) {
		reply(w, map[string]any{"games": app.Scan(), "supported": supported(), "old": app.Old()}, nil)
	}))
	mux.HandleFunc("/inject", action(func(pid int) (string, error) { return app.Do("inject", pid) }))
	mux.HandleFunc("/eject", action(func(pid int) (string, error) { return app.Do("eject", pid) }))
	mux.HandleFunc("/clean", action(func(int) (string, error) { return app.CleanOld() }))
	// Solange das Fenster offen ist, steht diese Verbindung. Danach beendet sich die App.
	mux.HandleFunc("/alive", guard(func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Content-Type", "text/event-stream")
		fmt.Fprint(w, "data: da\n\n")
		w.(http.Flusher).Flush()
		mu.Lock()
		open++
		seen = true
		mu.Unlock()
		<-r.Context().Done()
		mu.Lock()
		open--
		last = time.Now()
		mu.Unlock()
	}))
	srv := &http.Server{Handler: mux}
	go srv.Serve(ln)
	url := "http://" + host + "/?t=" + token
	if noOpen {
		fmt.Println(url)
	} else {
		openWindow(url)
	}
	start := time.Now()
	for {
		time.Sleep(time.Second)
		mu.Lock()
		done := seen && open == 0 && time.Since(last) > 5*time.Second || !seen && time.Since(start) > 2*time.Minute
		mu.Unlock()
		if done {
			break
		}
	}
	ctx, c := context.WithTimeout(context.Background(), time.Second)
	defer c()
	srv.Shutdown(ctx)
}

// openWindow nimmt Edge oder Chrome als eigenes Fenster, sonst den normalen Browser.
func openWindow(url string) {
	if runtime.GOOS == "windows" {
		for _, base := range []string{os.Getenv("ProgramFiles(x86)"), os.Getenv("ProgramFiles"), os.Getenv("LocalAppData")} {
			for _, p := range []string{`Microsoft\Edge\Application\msedge.exe`, `Google\Chrome\Application\chrome.exe`} {
				f := filepath.Join(base, p)
				if base != "" && exists(f) && exec.Command(f, "--app="+url, "--window-size=720,680").Start() == nil {
					return
				}
			}
		}
	}
	openPath(url)
}

func openPath(p string) error {
	switch runtime.GOOS {
	case "windows":
		if strings.HasPrefix(p, "http") {
			return exec.Command("rundll32", "url.dll,FileProtocolHandler", p).Start()
		}
		return exec.Command("explorer", p).Start()
	case "darwin":
		return exec.Command("open", p).Start()
	}
	return exec.Command("xdg-open", p).Start()
}
