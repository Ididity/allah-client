package main

import (
	"bytes"
	"context"
	"crypto/sha256"
	"encoding/hex"
	"errors"
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"strconv"
	"strings"
	"time"
)

// unpack legt Agent und Jars in einen Ordner je Fassung. Windows sperrt Dateien, die ein Spiel noch benutzt,
// deshalb überschreibt eine neue Fassung nie die alte.
func unpack() (string, error) {
	base, err := os.UserCacheDir()
	if err != nil {
		return "", err
	}
	base = filepath.Join(base, "MethodInjector")
	es, err := files.ReadDir("data/live")
	if err != nil {
		return "", err
	}
	h := sha256.New()
	data := map[string][]byte{}
	for _, e := range es {
		b, err := files.ReadFile("data/live/" + e.Name())
		if err != nil {
			return "", err
		}
		data[e.Name()] = b
		h.Write([]byte(e.Name()))
		h.Write(b)
	}
	name := hex.EncodeToString(h.Sum(nil))[:16]
	dir := filepath.Join(base, name)
	if err := os.MkdirAll(dir, 0o700); err != nil {
		return "", err
	}
	for n, b := range data {
		p := filepath.Join(dir, n)
		if old, err := os.ReadFile(p); err == nil && bytes.Equal(old, b) {
			continue
		}
		if err := write(p, b); err != nil {
			return "", err
		}
	}
	// So hieß der Ordner, als der Client noch anders hieß. Geht erst weg, wenn kein Spiel die alten Dateien mehr benutzt
	os.RemoveAll(filepath.Join(filepath.Dir(base), "AllahInjector"))
	old, _ := os.ReadDir(base)
	for _, e := range old {
		if i, err := e.Info(); err == nil && strings.HasPrefix(e.Name(), "app-") && time.Since(i.ModTime()) > 7*24*time.Hour {
			os.Remove(filepath.Join(base, e.Name())) // von einem Spiel, das längst zu ist
		}
		if len(e.Name()) == 16 && e.Name() != name {
			os.RemoveAll(filepath.Join(base, e.Name())) // schlägt fehl, solange ein Spiel sie benutzt
		}
	}
	return dir, nil
}

// javas: zuerst das Java des Spiels selbst, das passt immer. Manchen fehlt der Teil zum Anhängen, dann andere.
func (a *App) javas(g *Game) []string {
	name := "java"
	if runtime.GOOS == "windows" {
		name = "java.exe"
	}
	l := []string{filepath.Join(filepath.Dir(g.java), name), g.java}
	for _, root := range []string{filepath.Join(a.dir, "runtime"), filepath.Join(os.Getenv("LOCALAPPDATA"), "Packages", "Microsoft.4297127D64EC6_8wekyb3d8bbwe", "LocalCache", "Local", "runtime"), filepath.Join(os.Getenv("ProgramFiles(x86)"), "Minecraft Launcher", "runtime")} {
		m, _ := filepath.Glob(filepath.Join(root, "java-runtime-*", "*", "java-runtime-*", "bin", name))
		l = append(l, m...)
	}
	out, seen := []string{}, map[string]bool{}
	for _, j := range l {
		if !seen[j] && exists(j) {
			seen[j] = true
			out = append(out, j)
		}
	}
	return out
}

func (a *App) attach(op string, g *Game) (state, msg string, err error) {
	raw := "kein Java gefunden"
	for _, j := range a.javas(g) {
		ctx, stop := context.WithTimeout(context.Background(), 150*time.Second)
		agent := filepath.Join(a.tools, "agent.jar")
		c := exec.CommandContext(ctx, j, "-Xmx64m", "-cp", agent, "methodlive.Attach", op, strconv.Itoa(g.Pid), agent, a.tools)
		for _, e := range os.Environ() {
			if !strings.HasPrefix(e, "JAVA_TOOL_OPTIONS=") && !strings.HasPrefix(e, "_JAVA_OPTIONS=") && !strings.HasPrefix(e, "JDK_JAVA_OPTIONS=") {
				c.Env = append(c.Env, e)
			}
		}
		hide(c)
		var out, bad bytes.Buffer
		c.Stdout, c.Stderr = &out, &bad
		e := c.Run()
		late := ctx.Err() != nil
		stop()
		if late {
			return "", "", errors.New("Das Spiel antwortet nicht. Warte, bis es fertig geladen ist, und versuche es noch einmal")
		}
		s, m, ok := strings.Cut(strings.TrimSpace(out.String()), "\t")
		if !ok {
			s, m, ok = strings.TrimSpace(out.String()), "", s == "on" || s == "off"
		}
		if ok && (s == "on" || s == "off") {
			return s, m, nil
		}
		if ok {
			raw = m
			break // Das Java kann anhängen, das Spiel lässt es nicht zu. Ein anderes Java ändert daran nichts.
		}
		raw = strings.TrimSpace(bad.String())
		if raw == "" && e != nil {
			raw = e.Error()
		}
	}
	low := strings.ToLower(raw)
	switch {
	case strings.Contains(low, "access") && strings.Contains(low, "denied") || strings.Contains(low, "zugriff") || strings.Contains(low, "insufficient"):
		return "", "", errors.New("Kein Zugriff auf das Spiel. Läuft Minecraft als Administrator? Dann starte diese App auch mit Rechtsklick „Als Administrator ausführen“")
	case strings.Contains(low, "no such process") || strings.Contains(low, "invalid process") || strings.Contains(low, "premature eof"):
		return "", "", errors.New("Das Spiel wurde gerade beendet")
	}
	if i := strings.IndexByte(raw, '\n'); i > 0 {
		raw = raw[:i]
	}
	return "", "", errors.New("Injizieren ging nicht: " + raw)
}

// Do injiziert oder entfernt. pid muss aus der letzten Suche stammen.
func (a *App) Do(op string, pid int) (string, error) {
	a.mu.Lock()
	g := a.games[pid]
	if g == nil || g.Busy || op == "inject" && !g.OK {
		a.mu.Unlock()
		switch {
		case g == nil:
			return "", errors.New("Dieses Spiel läuft nicht mehr")
		case g.Busy:
			return "", errors.New("Einen Moment, da läuft noch etwas")
		}
		return "", errors.New(g.Note)
	}
	g.Busy = true
	os.Remove(a.offFile(pid))
	os.Remove(a.appFile(pid))
	if op == "inject" && a.stay {
		os.WriteFile(a.appFile(pid), []byte(strconv.Itoa(os.Getpid())), 0o600)
	}
	a.mu.Unlock()
	s, msg, err := a.attach(op, g)
	a.mu.Lock()
	defer a.mu.Unlock()
	g.Busy = false
	if err != nil {
		return "", err
	}
	g.On = s == "on"
	if g.On != (op == "inject") {
		if msg == "" {
			msg = "Das hat nicht geklappt"
		}
		return "", errors.New(msg)
	}
	if op == "eject" {
		return "Entfernt. Das Spiel ist wieder normal.", nil
	}
	if msg != "" {
		msg = " " + msg + "."
	}
	if a.stay {
		msg += " Lass die App offen: Wenn du sie schließt, geht der Client wieder raus."
	}
	return "Drin. Im Spiel öffnet die rechte Umschalttaste das Menü." + msg, nil
}
