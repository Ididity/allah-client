package main

import (
	"os"
	"path/filepath"
	"regexp"
	"runtime"
	"sort"
	"strconv"
	"strings"
	"sync"
	"time"
)

// proc ist ein laufender Java-Prozess. line verlässt die Erkennung nie, darin steht auch das Login-Token.
type proc struct {
	pid       int
	exe, line string
	start     int64
}

// Game ist ein laufendes Minecraft.
type Game struct {
	Pid     int    `json:"pid"`
	Version string `json:"version"` // leer: erst beim Injizieren bekannt
	Fabric  bool   `json:"fabric"`
	Dir     string `json:"dir"`
	OK      bool   `json:"ok"`
	Note    string `json:"note"`
	On      bool   `json:"on"`
	Busy    bool   `json:"busy"`
	java    string
	start   int64
	asked   bool
}

type App struct {
	dir   string
	tools string // entpackter Agent samt Jars
	stay  bool   // Fenster offen: geht die App zu, geht der Client aus dem Spiel
	mu    sync.Mutex
	games map[int]*Game
	order []int
}

func exists(p string) bool { _, err := os.Stat(p); return err == nil }

func defaultDir() string {
	home, _ := os.UserHomeDir()
	switch runtime.GOOS {
	case "windows":
		return filepath.Join(os.Getenv("APPDATA"), ".minecraft")
	case "darwin":
		return filepath.Join(home, "Library", "Application Support", "minecraft")
	}
	return filepath.Join(home, ".minecraft")
}

func supported() []string {
	es, _ := files.ReadDir("data/live")
	v := []string{}
	for _, e := range es {
		n := strings.TrimSuffix(strings.TrimSuffix(strings.TrimSuffix(e.Name(), ".jar"), "-fabric"), "-vanilla")
		if n != "agent" && (len(v) == 0 || v[len(v)-1] != n) {
			v = append(v, n)
		}
	}
	sort.Strings(v)
	return v
}

func isSupported(v string) bool {
	for _, s := range supported() {
		if s == v {
			return true
		}
	}
	return false
}

func plain(name string) bool {
	return name != "" && name != "." && name != ".." && !strings.ContainsAny(name, `/\:`)
}

// baseVersion löst z.B. "fabric-loader-0.20.1-26.2" zu "26.2" auf.
func (a *App) baseVersion(id string) string {
	for i := 0; i < 6; i++ {
		var v struct {
			InheritsFrom string `json:"inheritsFrom"`
		}
		if !plain(id) || readJSON(filepath.Join(a.dir, "versions", id, id+".json"), &v) != nil || v.InheritsFrom == "" {
			break
		}
		id = v.InheritsFrom
	}
	return id
}

var (
	isMC     = regexp.MustCompile(`(?i)net\.minecraft\.client\.main\.main|knotclient|--gamedir|org\.prismlauncher\.entrypoint|org\.multimc\.entrypoint|newlaunch\.jar`)
	clientIn = regexp.MustCompile(`(?i)minecraft-(\d+(?:\.\d+)+)-client\.jar|[/\\]versions[/\\]([^/\\;:"]+)[/\\][^/\\;:"]+\.jar|[/\\]libraries[/\\]com[/\\]mojang[/\\]minecraft[/\\](\d+(?:\.\d+)+)[/\\]`)
	release  = regexp.MustCompile(`^\d+(\.\d+)+$`)
	tail     = regexp.MustCompile(`\d+\.\d+(\.\d+)?$`)
	other    = regexp.MustCompile(`(?i)neoforge|net\.minecraftforge|minecraftforge|cpw\.mods|quilt-loader|org\.quiltmc`)
)

func arg(line, k string) string {
	m := regexp.MustCompile(`(?:^|\s)"?--` + k + `"?(?:\s+|=)(?:"([^"]*)"|(.*?))(?:\s+"?--|\s*$)`).FindStringSubmatch(line)
	if m == nil {
		return ""
	}
	return strings.TrimSpace(m[1] + m[2])
}

// game liest aus der Befehlszeile nur Version, Ordner und Mod-Loader.
func (a *App) game(p proc) (*Game, bool) {
	if !isMC.MatchString(p.line) {
		return nil, false
	}
	low := strings.ToLower(p.line)
	g := &Game{Pid: p.pid, java: p.exe, start: p.start, Dir: arg(p.line, "gameDir"), OK: true}
	g.Fabric = strings.Contains(low, "knotclient") || strings.Contains(low, "fabric-loader") || strings.Contains(low, "fabricloader")
	id := arg(p.line, "version")
	v := a.baseVersion(id)
	if !release.MatchString(v) {
		v = tail.FindString(v)
	}
	if v == "" {
		for _, m := range clientIn.FindAllStringSubmatch(p.line, -1) {
			if w := a.baseVersion(m[1] + m[2] + m[3]); release.MatchString(w) {
				v = w
			}
		}
	}
	g.Version = v
	switch {
	case other.MatchString(p.line):
		g.OK, g.Note = false, "Läuft mit Forge, NeoForge oder Quilt. Das geht nicht, nur normales Minecraft und Fabric"
	case v != "" && !isSupported(v):
		g.OK, g.Note = false, "Diese Version wird nicht unterstützt"
	case strings.Contains(low, "+disableattachmechanism"):
		g.OK, g.Note = false, "Dieser Launcher sperrt das Injizieren"
	}
	return g, true
}

// Scan sucht laufende Spiele. Bekannte behalten ihren Zustand, neue werden einmal gefragt, ob der Client schon drin ist.
func (a *App) Scan() []Game {
	ps := processes()
	a.mu.Lock()
	seen := map[int]bool{}
	var ask []*Game
	for _, p := range ps {
		old := a.games[p.pid]
		if old == nil || old.start != p.start {
			g, ok := a.game(p)
			if !ok {
				continue
			}
			a.games[p.pid] = g
			a.order = append(drop(a.order, p.pid), p.pid)
			old = g
		}
		seen[p.pid] = true
		// Im Spiel über das Menü entfernt
		if f := a.offFile(p.pid); old.On && !old.Busy && exists(f) {
			os.Remove(f)
			old.On = false
		}
		if old.OK && !old.asked && !old.Busy {
			old.asked, old.Busy = true, true
			ask = append(ask, old)
		}
	}
	for pid := range a.games {
		if !seen[pid] {
			delete(a.games, pid)
			a.order = drop(a.order, pid)
		}
	}
	a.mu.Unlock()
	for _, g := range ask {
		go func() {
			on := false
			// Ein gerade startendes Spiel erst hochkommen lassen.
			if wait := 3*time.Second - time.Since(time.Unix(0, g.start)); wait > 0 && wait < 4*time.Second {
				time.Sleep(wait)
			}
			if s, _, err := a.attach("status", g); err == nil {
				on = s == "on"
			}
			a.mu.Lock()
			g.On, g.Busy = on, false
			a.mu.Unlock()
		}()
	}
	return a.list()
}

// appFile: darin steht, welche App das Spiel im Auge behalten soll. Ist sie weg, geht der Client von selbst heraus.
func (a *App) appFile(pid int) string {
	// Neben dem Ordner der Fassung, denn den räumt eine neue App weg
	return filepath.Join(filepath.Dir(a.tools), "app-"+strconv.Itoa(pid))
}

// handOver: Nach einem Update startet die App neu. Dann passt die neue auf, und der Client bleibt im Spiel.
func (a *App) handOver(app int) {
	a.mu.Lock()
	defer a.mu.Unlock()
	for pid, g := range a.games {
		if g.On && exists(a.appFile(pid)) {
			os.WriteFile(a.appFile(pid), []byte(strconv.Itoa(app)), 0o600)
		}
	}
}

func (a *App) offFile(pid int) string {
	return filepath.Join(a.tools, "off-"+strconv.Itoa(pid))
}

func (a *App) list() []Game {
	a.mu.Lock()
	defer a.mu.Unlock()
	out := []Game{}
	for _, pid := range a.order {
		out = append(out, *a.games[pid])
	}
	return out
}

func drop(l []int, x int) []int {
	out := []int{}
	for _, y := range l {
		if y != x {
			out = append(out, y)
		}
	}
	return out
}
