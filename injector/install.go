package main

import (
	"bytes"
	"encoding/json"
	"errors"
	"fmt"
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"strings"
	"time"
)

const loader = "0.20.1"
const profileKey = "allah-client-"

var profileFiles = []string{"launcher_profiles.json", "launcher_profiles_microsoft_store.json"}

type pack struct {
	Components []map[string]any `json:"components"`
}

func verID(v string) string { return "allah-client-" + v }

func (a *App) modsDir(v string) string { return filepath.Join(a.dir, "allah-client", v, "mods") }

func (a *App) target(id string) (Target, error) {
	for _, t := range a.Scan().Targets {
		if t.ID == id {
			if !t.OK {
				return t, errors.New(t.Note)
			}
			return t, nil
		}
	}
	return Target{}, errors.New("Ziel nicht gefunden, bitte neu suchen")
}

func (a *App) Install(id, v string) (string, error) {
	t, err := a.target(id)
	if err != nil {
		return "", err
	}
	if t.Version != "" {
		v = t.Version
	}
	if !isSupported(v) {
		return "", fmt.Errorf("Version %q wird nicht unterstützt", v)
	}
	if t.Kind == "launcher" {
		return a.installLauncher(v)
	}
	if t.Kind == "prism" {
		if err := addFabric(t.Path); err != nil {
			return "", err
		}
	}
	if err := putMods(filepath.Join(t.game, "mods"), v); err != nil {
		return "", err
	}
	return fmt.Sprintf("Fertig. Starte „%s“ (%s) wie gewohnt.", t.Name, v), nil
}

// putMods legt Client und Fabric API ab. Alte Versionen des Clients werden nur stillgelegt, nicht gelöscht.
func putMods(dir, v string) error {
	if err := os.MkdirAll(dir, 0o755); err != nil {
		return err
	}
	es, err := os.ReadDir(dir)
	if err != nil {
		return err
	}
	src, _ := files.ReadDir("data/mods/" + v)
	ours := map[string]bool{}
	for _, f := range src {
		ours[f.Name()] = true
	}
	hasAPI := false
	for _, e := range es {
		n := strings.ToLower(e.Name())
		if !strings.HasSuffix(n, ".jar") || ours[e.Name()] {
			continue
		}
		if strings.HasPrefix(n, "fabric-api-") {
			hasAPI = true
		}
		if strings.Contains(n, "allah-client") {
			p := filepath.Join(dir, e.Name())
			if err := os.Rename(p, p+".disabled"); err != nil {
				return busy(err)
			}
		}
	}
	for _, f := range src {
		if hasAPI && strings.HasPrefix(f.Name(), "fabric-api-") {
			continue
		}
		b, err := files.ReadFile("data/mods/" + v + "/" + f.Name())
		if err != nil {
			return err
		}
		if old, err := os.ReadFile(filepath.Join(dir, f.Name())); err == nil && bytes.Equal(old, b) {
			continue
		}
		if err := write(filepath.Join(dir, f.Name()), b); err != nil {
			return busy(err)
		}
	}
	return nil
}

func busy(err error) error {
	return fmt.Errorf("Datei ist gesperrt. Beende Minecraft und versuche es noch einmal (%w)", err)
}

// write schreibt erst in eine Nebendatei, damit nie eine halbe Datei entsteht.
func write(p string, b []byte) error {
	tmp := p + ".neu"
	if err := os.WriteFile(tmp, b, 0o644); err != nil {
		return err
	}
	if err := os.Rename(tmp, p); err != nil {
		os.Remove(tmp)
		return err
	}
	return nil
}

func backup(p string) error {
	if exists(p + ".vor-allah-client") {
		return nil
	}
	b, err := os.ReadFile(p)
	if err != nil {
		return err
	}
	return os.WriteFile(p+".vor-allah-client", b, 0o600)
}

func (a *App) installLauncher(v string) (string, error) {
	n := 0
	for _, f := range profileFiles {
		if exists(filepath.Join(a.dir, f)) {
			n++
		}
	}
	if n == 0 {
		return "", errors.New("Keine Launcher-Profile gefunden. Starte den Minecraft Launcher einmal und versuche es noch einmal")
	}
	if err := putMods(a.modsDir(v), v); err != nil {
		return "", err
	}
	b, err := versionJSON(v, a.modsDir(v))
	if err != nil {
		return "", err
	}
	dir := filepath.Join(a.dir, "versions", verID(v))
	if err := os.MkdirAll(dir, 0o755); err != nil {
		return "", err
	}
	if err := write(filepath.Join(dir, verID(v)+".json"), b); err != nil {
		return "", err
	}
	now := time.Now().UTC().Format("2006-01-02T15:04:05.000Z")
	err = a.profiles(func(p map[string]any) {
		x, _ := p[profileKey+v].(map[string]any)
		if x == nil {
			x = map[string]any{"created": now, "icon": "Gold_Block", "type": "custom", "name": "Allah Client " + v}
		}
		x["lastUsed"], x["lastVersionId"] = now, verID(v)
		p[profileKey+v] = x
	})
	if err != nil {
		return "", err
	}
	return "Fertig. Wähle im Minecraft Launcher das Profil „Allah Client " + v + "“ und drück auf Spielen.", nil
}

// profiles ändert nur unsere Einträge, alles andere in der Datei bleibt erhalten.
func (a *App) profiles(change func(map[string]any)) error {
	for _, f := range profileFiles {
		p := filepath.Join(a.dir, f)
		raw, err := os.ReadFile(p)
		if errors.Is(err, os.ErrNotExist) {
			continue
		}
		if err != nil {
			return err
		}
		var all map[string]any
		d := json.NewDecoder(bytes.NewReader(raw))
		d.UseNumber()
		if err := d.Decode(&all); err != nil || all == nil {
			return fmt.Errorf("%s ist beschädigt, ich ändere sie nicht", f)
		}
		ps, ok := all["profiles"].(map[string]any)
		if !ok {
			ps = map[string]any{}
			all["profiles"] = ps
		}
		if err := backup(p); err != nil {
			return err
		}
		change(ps)
		b, err := encode(all)
		if err != nil {
			return err
		}
		if err := write(p, b); err != nil {
			return err
		}
	}
	return nil
}

func encode(v any) ([]byte, error) {
	var b bytes.Buffer
	e := json.NewEncoder(&b)
	e.SetEscapeHTML(false)
	e.SetIndent("", "  ")
	err := e.Encode(v)
	return b.Bytes(), err
}

// versionJSON baut die Fabric-Version selbst; Spiel und Bibliotheken lädt der Minecraft Launcher.
func versionJSON(v, mods string) ([]byte, error) {
	var l struct {
		Libraries map[string][]map[string]any `json:"libraries"`
		MainClass map[string]string           `json:"mainClass"`
	}
	b, err := files.ReadFile("data/loader.json")
	if err != nil {
		return nil, err
	}
	if err := json.Unmarshal(b, &l); err != nil {
		return nil, err
	}
	libs := []map[string]any{}
	for _, k := range []string{"client", "common"} {
		libs = append(libs, l.Libraries[k]...)
	}
	const mvn = "https://maven.fabricmc.net/"
	if strings.HasPrefix(v, "1.") {
		libs = append(libs, map[string]any{"name": "net.fabricmc:intermediary:" + v, "url": mvn})
	}
	libs = append(libs, map[string]any{"name": "net.fabricmc:fabric-loader:" + loader, "url": mvn})
	now := time.Now().UTC().Format(time.RFC3339)
	return encode(map[string]any{
		"id": verID(v), "inheritsFrom": v, "type": "release", "time": now, "releaseTime": now,
		"mainClass": l.MainClass["client"], "libraries": libs,
		// Eigener Mods-Ordner: deine Mods in .minecraft/mods bleiben unberührt, Welten und Einstellungen sind dieselben.
		"arguments": map[string]any{"game": []string{}, "jvm": []string{"-DFabricMcEmu= net.minecraft.client.main.Main ", "-Dfabric.modsFolder=" + mods}},
	})
}

func addFabric(dir string) error {
	p := filepath.Join(dir, "mmc-pack.json")
	raw, err := os.ReadFile(p)
	if err != nil {
		return err
	}
	var all map[string]any
	d := json.NewDecoder(bytes.NewReader(raw))
	d.UseNumber()
	if err := d.Decode(&all); err != nil {
		return err
	}
	cs, _ := all["components"].([]any)
	for _, c := range cs {
		m, _ := c.(map[string]any)
		if m["uid"] == "net.fabricmc.fabric-loader" {
			if have, _ := m["version"].(string); !newer("0.19.3", have) {
				return nil
			}
			m["version"] = loader
			delete(m, "cachedVersion")
			cs = nil
			break
		}
	}
	if cs != nil {
		all["components"] = append(cs, map[string]any{"uid": "net.fabricmc.fabric-loader", "version": loader})
	}
	if err := backup(p); err != nil {
		return err
	}
	b, err := encode(all)
	if err != nil {
		return err
	}
	return write(p, b)
}

func (a *App) Remove(id, v string) (string, error) {
	t, err := a.target(id)
	if err != nil {
		return "", err
	}
	if t.Kind != "launcher" {
		v = t.Version
	}
	if !isSupported(v) {
		return "", errors.New("unbekannte Version")
	}
	dir := filepath.Join(t.game, "mods")
	if t.Kind == "launcher" {
		dir = a.modsDir(v)
	}
	// Nur die eigenen Dateien; selbst hinzugefügte Mods bleiben liegen.
	src, _ := files.ReadDir("data/mods/" + v)
	for _, f := range src {
		if t.Kind != "launcher" && strings.HasPrefix(f.Name(), "fabric-api-") {
			continue
		}
		if err := os.Remove(filepath.Join(dir, f.Name())); err != nil && !errors.Is(err, os.ErrNotExist) {
			return "", busy(err)
		}
	}
	if t.Kind != "launcher" {
		return "Der Client ist aus „" + t.Name + "“ entfernt.", nil
	}
	os.Remove(dir)
	os.Remove(filepath.Dir(dir))
	os.Remove(filepath.Join(a.dir, "allah-client"))
	vd := filepath.Join(a.dir, "versions", verID(v))
	for _, f := range []string{".json", ".jar"} {
		os.Remove(filepath.Join(vd, verID(v)+f))
	}
	os.Remove(vd)
	if err := a.profiles(func(p map[string]any) { delete(p, profileKey+v) }); err != nil {
		return "", err
	}
	return "Allah Client " + v + " ist entfernt.", nil
}

func (a *App) OpenMods(id, v string) (string, error) {
	t, err := a.target(id)
	if err != nil {
		return "", err
	}
	dir := filepath.Join(t.game, "mods")
	if t.Kind == "launcher" {
		if !isSupported(v) {
			return "", errors.New("unbekannte Version")
		}
		dir = a.modsDir(v)
	}
	if !exists(dir) {
		return "", errors.New("Noch nicht eingerichtet")
	}
	return dir, openPath(dir)
}

func (a *App) OpenLauncher(id string) (string, error) {
	if id != "launcher" {
		return "Starte die Instanz in deinem Launcher.", nil
	}
	switch runtime.GOOS {
	case "windows":
		for _, base := range []string{os.Getenv("ProgramFiles(x86)"), os.Getenv("ProgramFiles")} {
			f := filepath.Join(base, "Minecraft Launcher", "MinecraftLauncher.exe")
			if base != "" && exists(f) {
				return "Launcher geöffnet", exec.Command(f).Start()
			}
		}
		cmd := exec.Command("powershell", "-NoProfile", "-NonInteractive", "-Command", `$a = Get-StartApps | Where-Object { $_.AppID -like 'Microsoft.4297127D64EC6*' } | Select-Object -First 1; if (-not $a) { exit 1 }; Start-Process ('shell:AppsFolder\' + $a.AppID)`)
		hide(cmd)
		if cmd.Run() != nil {
			return "", errors.New("Launcher nicht gefunden, bitte selbst öffnen")
		}
		return "Launcher geöffnet", nil
	case "darwin":
		return "Launcher geöffnet", exec.Command("open", "-a", "Minecraft").Run()
	}
	if err := exec.Command("minecraft-launcher").Start(); err != nil {
		return "", errors.New("Launcher nicht gefunden, bitte selbst öffnen")
	}
	return "Launcher geöffnet", nil
}
