package main

import (
	"bytes"
	"encoding/json"
	"errors"
	"fmt"
	"os"
	"path/filepath"
	"strings"
)

// Aufräumen für alle, die eine frühere Fassung benutzt haben: Die legte feste Launcher-Profile an.

var profileFiles = []string{"launcher_profiles.json", "launcher_profiles_microsoft_store.json"}

func readJSON(p string, v any) error {
	b, err := os.ReadFile(p)
	if err != nil {
		return err
	}
	return json.Unmarshal(b, v)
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

func (a *App) Old() []string {
	out := []string{}
	m, _ := filepath.Glob(filepath.Join(a.dir, "versions", "allah-client-*"))
	for _, d := range m {
		out = append(out, strings.TrimPrefix(filepath.Base(d), "allah-client-"))
	}
	return out
}

func (a *App) CleanOld() (string, error) {
	for _, v := range a.Old() {
		id := "allah-client-" + v
		mods := filepath.Join(a.dir, "allah-client", v, "mods")
		// Nur die eigenen Dateien; selbst hinzugefügte Mods bleiben liegen.
		for _, n := range []string{"allah-client-1.6.0+" + v + ".jar"} {
			if err := os.Remove(filepath.Join(mods, n)); err != nil && !errors.Is(err, os.ErrNotExist) {
				return "", fmt.Errorf("Datei ist gesperrt. Beende Minecraft und versuche es noch einmal (%w)", err)
			}
		}
		if api, _ := filepath.Glob(filepath.Join(mods, "*.jar")); len(api) == 1 && strings.HasPrefix(filepath.Base(api[0]), "fabric-api-") {
			os.Remove(api[0])
		}
		os.Remove(mods)
		os.Remove(filepath.Dir(mods))
		os.Remove(filepath.Join(a.dir, "allah-client"))
		if err := a.profiles(func(p map[string]any) { delete(p, id) }); err != nil {
			return "", err
		}
		d := filepath.Join(a.dir, "versions", id)
		os.Remove(filepath.Join(d, id+".json"))
		os.Remove(filepath.Join(d, id+".jar"))
		os.Remove(d)
	}
	return "Die alten Profile sind entfernt.", nil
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
			continue
		}
		change(ps)
		var b bytes.Buffer
		e := json.NewEncoder(&b)
		e.SetEscapeHTML(false)
		e.SetIndent("", "  ")
		if err := e.Encode(all); err != nil {
			return err
		}
		if err := write(p, b.Bytes()); err != nil {
			return err
		}
	}
	return nil
}
