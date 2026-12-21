package main

import (
	"encoding/json"
	"os"
	"os/exec"
	"path/filepath"
	"regexp"
	"runtime"
	"sort"
	"strings"
	"sync"
	"time"
)

type App struct {
	dir string
	mu  sync.Mutex
}

// Target ist ein Ort, an dem der Client eingerichtet werden kann.
type Target struct {
	ID        string   `json:"id"`
	Kind      string   `json:"kind"` // launcher, prism, curseforge
	Name      string   `json:"name"`
	Path      string   `json:"path"`
	Version   string   `json:"version"` // leer: jede unterstützte Version möglich
	OK        bool     `json:"ok"`
	Note      string   `json:"note"`
	Installed []string `json:"installed"`
	game      string
}

type Running struct {
	Version string `json:"version"`
	Fabric  bool   `json:"fabric"`
	Client  bool   `json:"client"`
	Dir     string `json:"dir"`
	OK      bool   `json:"ok"`
}

type Best struct {
	Target  string `json:"target"`
	Version string `json:"version"`
	Why     string `json:"why"`
}

type State struct {
	Supported []string  `json:"supported"`
	Dir       string    `json:"dir"`
	Found     []string  `json:"found"`
	Running   []Running `json:"running"`
	Targets   []Target  `json:"targets"`
	Best      Best      `json:"best"`
	Launcher  bool      `json:"launcherOpen"`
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
	es, _ := files.ReadDir("data/mods")
	var v []string
	for _, e := range es {
		v = append(v, e.Name())
	}
	sort.Slice(v, func(i, j int) bool { return newer(v[i], v[j]) })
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

func newer(a, b string) bool {
	x, y := nums(a), nums(b)
	for i := 0; i < len(x) || i < len(y); i++ {
		p, q := 0, 0
		if i < len(x) {
			p = x[i]
		}
		if i < len(y) {
			q = y[i]
		}
		if p != q {
			return p > q
		}
	}
	return false
}

func nums(s string) []int {
	var r []int
	for _, p := range strings.Split(s, ".") {
		n := 0
		for _, c := range p {
			if c < '0' || c > '9' {
				break
			}
			n = n*10 + int(c-'0')
		}
		r = append(r, n)
	}
	return r
}

func readJSON(p string, v any) error {
	b, err := os.ReadFile(p)
	if err != nil {
		return err
	}
	return json.Unmarshal(b, v)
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

func plain(name string) bool {
	return name != "" && name != "." && name != ".." && !strings.ContainsAny(name, `/\:`)
}

func (a *App) Scan() State {
	st := State{Supported: supported(), Dir: a.dir, Found: []string{}, Running: []Running{}}
	set := map[string]bool{}
	es, _ := os.ReadDir(filepath.Join(a.dir, "versions"))
	for _, e := range es {
		if e.IsDir() && exists(filepath.Join(a.dir, "versions", e.Name(), e.Name()+".json")) {
			set[a.baseVersion(e.Name())] = true
		}
	}
	for v := range set {
		st.Found = append(st.Found, v)
	}
	sort.Slice(st.Found, func(i, j int) bool { return newer(st.Found[i], st.Found[j]) })

	l := Target{ID: "launcher", Kind: "launcher", Name: "Minecraft Launcher", Path: a.dir, OK: exists(a.dir), Installed: []string{}, game: a.dir}
	if !l.OK {
		l.Note = "Kein .minecraft-Ordner gefunden. Starte den Minecraft Launcher einmal."
	}
	for _, v := range st.Supported {
		if exists(filepath.Join(a.dir, "versions", verID(v), verID(v)+".json")) {
			l.Installed = append(l.Installed, v)
		}
	}
	st.Targets = append([]Target{l}, instances()...)

	procs := processes()
	for _, p := range procs {
		if p.launcher {
			st.Launcher = true
			continue
		}
		v := a.baseVersion(p.version)
		if !regexp.MustCompile(`^\d+(\.\d+)+$`).MatchString(v) {
			if m := regexp.MustCompile(`\d+\.\d+(\.\d+)?$`).FindString(v); m != "" {
				v = m
			}
		}
		st.Running = append(st.Running, Running{Version: v, Fabric: p.fabric, Client: p.client, Dir: p.dir, OK: isSupported(v)})
	}
	st.Best = a.best(st)
	return st
}

// best: laufendes Spiel, dann zuletzt gespieltes Profil, dann neueste installierte Version, dann die neueste überhaupt.
func (a *App) best(st State) Best {
	for _, r := range st.Running {
		if !r.OK {
			continue
		}
		for _, t := range st.Targets[1:] {
			if t.OK && samePath(t.game, r.Dir) {
				return Best{t.ID, r.Version, "läuft gerade"}
			}
		}
		return Best{"launcher", r.Version, "läuft gerade"}
	}
	var when time.Time
	b := Best{Target: "launcher"}
	for _, f := range profileFiles {
		var p struct {
			Profiles map[string]struct {
				LastUsed      time.Time `json:"lastUsed"`
				LastVersionID string    `json:"lastVersionId"`
			} `json:"profiles"`
		}
		if readJSON(filepath.Join(a.dir, f), &p) != nil {
			continue
		}
		for _, x := range p.Profiles {
			id := x.LastVersionID
			if id == "latest-release" {
				var m struct {
					Latest struct {
						Release string `json:"release"`
					} `json:"latest"`
				}
				readJSON(filepath.Join(a.dir, "versions", "version_manifest_v2.json"), &m)
				id = m.Latest.Release
			}
			if v := a.baseVersion(id); isSupported(v) && x.LastUsed.After(when) {
				when = x.LastUsed
				b.Version, b.Why = v, "zuletzt gespielt"
			}
		}
	}
	if b.Version != "" {
		return b
	}
	for _, v := range st.Found {
		if isSupported(v) {
			return Best{"launcher", v, "installiert"}
		}
	}
	for _, t := range st.Targets[1:] {
		if t.OK && !st.Targets[0].OK {
			return Best{t.ID, t.Version, "gefundene Instanz"}
		}
	}
	return Best{"launcher", st.Supported[0], "neueste unterstützte Version"}
}

func samePath(a, b string) bool {
	if a == "" || b == "" {
		return false
	}
	a, b = filepath.Clean(a), filepath.Clean(b)
	return a == b || runtime.GOOS == "windows" && strings.EqualFold(a, b)
}

// instances sucht Prism, MultiMC und CurseForge.
func instances() []Target {
	home, _ := os.UserHomeDir()
	app, local := os.Getenv("APPDATA"), os.Getenv("LOCALAPPDATA")
	var prism []string
	switch runtime.GOOS {
	case "windows":
		prism = []string{filepath.Join(app, "PrismLauncher", "instances"), filepath.Join(local, "Programs", "PrismLauncher", "instances"), filepath.Join(home, "scoop", "persist", "prismlauncher", "instances"), filepath.Join(home, "MultiMC", "instances"), filepath.Join(home, "Desktop", "MultiMC", "instances"), `C:\MultiMC\instances`}
	case "darwin":
		prism = []string{filepath.Join(home, "Library", "Application Support", "PrismLauncher", "instances"), "/Applications/MultiMC.app/Data/instances"}
	default:
		prism = []string{filepath.Join(home, ".local", "share", "PrismLauncher", "instances"), filepath.Join(home, ".var", "app", "org.prismlauncher.PrismLauncher", "data", "PrismLauncher", "instances"), filepath.Join(home, ".local", "share", "multimc", "instances")}
	}
	out := []Target{}
	add := func(t Target) {
		t.OK = isSupported(t.Version) && t.Note == ""
		if t.Note == "" && !t.OK {
			t.Note = "Version " + t.Version + " wird nicht unterstützt"
		}
		t.Installed = []string{}
		if m, _ := filepath.Glob(filepath.Join(globEsc(t.game), "mods", "allah-client-*.jar")); len(m) > 0 {
			t.Installed = append(t.Installed, t.Version)
		}
		out = append(out, t)
	}
	for _, root := range prism {
		es, _ := os.ReadDir(root)
		for _, e := range es {
			dir := filepath.Join(root, e.Name())
			var p pack
			if readJSON(filepath.Join(dir, "mmc-pack.json"), &p) != nil {
				continue
			}
			t := Target{ID: "prism:" + dir, Kind: "prism", Name: e.Name(), Path: dir, game: filepath.Join(dir, ".minecraft")}
			if !exists(t.game) && exists(filepath.Join(dir, "minecraft")) {
				t.game = filepath.Join(dir, "minecraft")
			}
			if b, err := os.ReadFile(filepath.Join(dir, "instance.cfg")); err == nil {
				if m := regexp.MustCompile(`(?m)^name=(.+)$`).FindSubmatch(b); m != nil {
					t.Name = strings.TrimSpace(string(m[1]))
				}
			}
			for _, c := range p.Components {
				uid, _ := c["uid"].(string)
				ver, _ := c["version"].(string)
				switch uid {
				case "net.minecraft":
					t.Version = ver
				case "net.minecraftforge", "net.neoforged", "org.quiltmc.quilt-loader":
					t.Note = "Nutzt einen anderen Mod-Loader, der Client braucht Fabric"
				}
			}
			add(t)
		}
	}
	es, _ := os.ReadDir(filepath.Join(home, "curseforge", "minecraft", "Instances"))
	for _, e := range es {
		dir := filepath.Join(home, "curseforge", "minecraft", "Instances", e.Name())
		var c struct {
			Name          string `json:"name"`
			GameVersion   string `json:"gameVersion"`
			BaseModLoader *struct {
				Name string `json:"name"`
			} `json:"baseModLoader"`
		}
		if readJSON(filepath.Join(dir, "minecraftinstance.json"), &c) != nil {
			continue
		}
		t := Target{ID: "curseforge:" + dir, Kind: "curseforge", Name: c.Name, Path: dir, Version: c.GameVersion, game: dir}
		if c.BaseModLoader == nil || !strings.HasPrefix(strings.ToLower(c.BaseModLoader.Name), "fabric") {
			t.Note = "Kein Fabric. Lege in CurseForge ein Fabric-Profil an"
		}
		add(t)
	}
	return out
}

func globEsc(p string) string {
	if runtime.GOOS == "windows" {
		return p
	}
	return regexp.MustCompile(`([*?\[\\])`).ReplaceAllString(p, `\$1`)
}

type proc struct {
	version, dir             string
	fabric, client, launcher bool
}

// parseArgs holt aus der Befehlszeile nur Version und Ordner. Der Rest (auch das Login-Token) wird verworfen.
func parseArgs(line string) (proc, bool) {
	low := strings.ToLower(line)
	if !strings.Contains(low, "net.minecraft.client.main.main") && !strings.Contains(low, "knotclient") && !strings.Contains(low, "--gamedir") {
		return proc{}, false
	}
	get := func(k string) string {
		m := regexp.MustCompile(`(?:^|\s)"?--` + k + `"?(?:\s+|=)(?:"([^"]*)"|(.*?))(?:\s+"?--|\s*$)`).FindStringSubmatch(line)
		if m == nil {
			return ""
		}
		return strings.TrimSpace(m[1] + m[2])
	}
	p := proc{version: get("version"), dir: get("gameDir"), fabric: strings.Contains(low, "knotclient")}
	p.client = strings.Contains(low, "allah-client")
	return p, p.version != ""
}

func processes() []proc {
	var lines []string
	out := []proc{}
	switch runtime.GOOS {
	case "windows":
		ps := `[Console]::OutputEncoding=[Text.Encoding]::UTF8; Get-CimInstance Win32_Process -Filter "Name='javaw.exe' or Name='java.exe'" | ForEach-Object { $_.CommandLine -replace '[\r\n]',' ' }; Get-Process MinecraftLauncher,Minecraft -ErrorAction SilentlyContinue | ForEach-Object { 'LAUNCHER' }`
		cmd := exec.Command("powershell", "-NoProfile", "-NonInteractive", "-Command", ps)
		hide(cmd)
		b, _ := cmd.Output()
		lines = strings.Split(string(b), "\n")
	case "linux":
		es, _ := filepath.Glob("/proc/[0-9]*/cmdline")
		for _, f := range es {
			b, _ := os.ReadFile(f)
			a := strings.Split(strings.TrimRight(string(b), "\x00"), "\x00")
			exe := filepath.Base(a[0])
			if exe == "minecraft-launcher" {
				lines = append(lines, "LAUNCHER")
			}
			if strings.HasPrefix(exe, "java") {
				lines = append(lines, strings.Join(a, " "))
			}
		}
	default:
		b, _ := exec.Command("ps", "-axww", "-o", "command=").Output()
		for _, l := range strings.Split(string(b), "\n") {
			if strings.Contains(l, "Minecraft.app/Contents/MacOS") {
				lines = append(lines, "LAUNCHER")
			} else if strings.Contains(l, "java") {
				lines = append(lines, l)
			}
		}
	}
	for _, l := range lines {
		l = strings.TrimSpace(l)
		if l == "LAUNCHER" {
			out = append(out, proc{launcher: true})
		} else if p, ok := parseArgs(l); ok {
			out = append(out, p)
		}
	}
	return out
}
