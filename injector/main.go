// Allah Client Injector: erkennt Minecraft-Versionen und richtet die passende Jar samt Fabric ein.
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
	list := flag.Bool("list", false, "nur anzeigen, was gefunden wurde")
	install := flag.String("install", "", "ohne Fenster einrichten: 'auto' oder eine Version")
	noOpen := flag.Bool("no-open", false, "Browserfenster nicht öffnen")
	flag.Parse()
	app := &App{dir: *mc}
	if app.dir == "" {
		app.dir = defaultDir()
	}
	if *list {
		b, _ := json.MarshalIndent(app.Scan(), "", "  ")
		fmt.Println(string(b))
		return
	}
	if *install != "" {
		st := app.Scan()
		id := "launcher"
		v := *install
		if v == "auto" {
			id, v = st.Best.Target, st.Best.Version
		}
		msg, err := app.Install(id, v)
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
	action := func(f func(id, v string) (string, error)) http.HandlerFunc {
		return guard(func(w http.ResponseWriter, r *http.Request) {
			if r.Method != "POST" || r.Header.Get("X-Token") != token {
				http.Error(w, "nein", http.StatusForbidden)
				return
			}
			var in struct{ Target, Version string }
			if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&in); err != nil {
				reply(w, nil, err)
				return
			}
			app.mu.Lock()
			defer app.mu.Unlock()
			msg, err := f(in.Target, in.Version)
			reply(w, msg, err)
		})
	}
	mux := http.NewServeMux()
	mux.HandleFunc("/{$}", guard(func(w http.ResponseWriter, r *http.Request) {
		b, _ := files.ReadFile("ui/index.html")
		w.Header().Set("Content-Type", "text/html; charset=utf-8")
		w.Write(b)
	}))
	mux.HandleFunc("/scan", guard(func(w http.ResponseWriter, r *http.Request) { reply(w, app.Scan(), nil) }))
	mux.HandleFunc("/install", action(app.Install))
	mux.HandleFunc("/remove", action(app.Remove))
	mux.HandleFunc("/launch", action(func(id, v string) (string, error) { return app.OpenLauncher(id) }))
	mux.HandleFunc("/folder", action(func(id, v string) (string, error) { return app.OpenMods(id, v) }))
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
				if base != "" && exists(f) && exec.Command(f, "--app="+url, "--window-size=940,760").Start() == nil {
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
