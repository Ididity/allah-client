package main

import (
	"encoding/json"
	"os"
	"path/filepath"
	"reflect"
	"testing"
)

func fake(t *testing.T) *App {
	home := t.TempDir()
	t.Setenv("HOME", home)
	a := &App{dir: filepath.Join(home, ".minecraft")}
	put := func(p, s string) {
		p = filepath.Join(home, p)
		os.MkdirAll(filepath.Dir(p), 0o755)
		if err := os.WriteFile(p, []byte(s), 0o644); err != nil {
			t.Fatal(err)
		}
	}
	put(".minecraft/versions/26.2/26.2.json", `{"id":"26.2"}`)
	put(".minecraft/versions/1.20.1/1.20.1.json", `{"id":"1.20.1"}`)
	put(".minecraft/versions/fabric-loader-0.20.1-26.3/fabric-loader-0.20.1-26.3.json", `{"inheritsFrom":"26.3"}`)
	put(".minecraft/mods/sodium.jar", "x")
	put(".minecraft/launcher_profiles.json", `{"profiles":{"a":{"lastUsed":"2026-12-01T10:00:00.000Z","lastVersionId":"fabric-loader-0.20.1-26.3","name":"Meins"},"b":{"lastUsed":"2026-12-20T10:00:00.000Z","lastVersionId":"1.20.1"},"c":{"lastUsed":"1970-01-02T00:00:00.000Z","lastVersionId":"latest-release"}},"settings":{"x":12345678901234567890},"version":3}`)
	put(".local/share/PrismLauncher/instances/Test/mmc-pack.json", `{"components":[{"uid":"net.minecraft","version":"26.4.1","important":true}],"formatVersion":1}`)
	put(".local/share/PrismLauncher/instances/Test/instance.cfg", "[General]\nname=Meine Instanz\n")
	put(".local/share/PrismLauncher/instances/Test/.minecraft/mods/allah-client-1.5.0_26.2.jar", "alt")
	put(".local/share/PrismLauncher/instances/Forge/mmc-pack.json", `{"components":[{"uid":"net.minecraft","version":"26.3"},{"uid":"net.neoforged","version":"1"}]}`)
	return a
}

func TestAll(t *testing.T) {
	a := fake(t)
	st := a.Scan()
	if st.Best.Version != "26.3" || st.Best.Target != "launcher" {
		t.Fatalf("best %+v", st.Best)
	}
	if !reflect.DeepEqual(st.Supported, []string{"26.4.1", "26.4", "26.3", "26.2", "1.21.11"}) {
		t.Fatal(st.Supported)
	}
	prof := filepath.Join(a.dir, "launcher_profiles.json")
	before, _ := os.ReadFile(prof)
	for _, v := range st.Supported {
		if _, err := a.Install("launcher", v); err != nil {
			t.Fatal(v, err)
		}
		if _, err := a.Install("launcher", v); err != nil {
			t.Fatal("zweites Mal", v, err)
		}
	}
	if got := a.Scan().Targets[0].Installed; len(got) != 5 {
		t.Fatal(got)
	}
	if v := a.Scan().Best.Version; v != "1.21.11" {
		t.Fatal("eigenes Profil wird nicht aufgelöst: ", v)
	}
	for _, v := range st.Supported {
		if _, err := a.Remove("launcher", v); err != nil {
			t.Fatal(err)
		}
	}
	after, _ := os.ReadFile(prof)
	var x, y map[string]json.RawMessage
	json.Unmarshal(before, &x)
	json.Unmarshal(after, &y)
	norm := func(r json.RawMessage) (o any) { json.Unmarshal(r, &o); return }
	for k := range x {
		if !reflect.DeepEqual(norm(x[k]), norm(y[k])) {
			t.Fatal("Profildatei verändert: ", k)
		}
	}
	if exists(filepath.Join(a.dir, "allah-client")) || !exists(filepath.Join(a.dir, "mods", "sodium.jar")) {
		t.Fatal("Aufräumen")
	}
	for _, x := range st.Targets[1:] {
		if x.Name == "Forge" {
			if _, err := a.Install(x.ID, ""); err == nil {
				t.Fatal("Forge darf nicht gehen")
			}
			continue
		}
		if x.Name != "Meine Instanz" {
			t.Fatal(x.Name)
		}
		for range 2 {
			if _, err := a.Install(x.ID, ""); err != nil {
				t.Fatal(err)
			}
		}
		es, _ := os.ReadDir(filepath.Join(x.game, "mods"))
		if len(es) != 3 {
			t.Fatal(es)
		}
		var p pack
		readJSON(filepath.Join(x.Path, "mmc-pack.json"), &p)
		if len(p.Components) != 2 {
			t.Fatal(p)
		}
	}
	os.WriteFile(prof, []byte("{kaputt"), 0o644)
	if _, err := a.Install("launcher", "26.2"); err == nil {
		t.Fatal("beschädigte Datei muss abgelehnt werden")
	}
	for _, bad := range []string{"../x", "1.20.1", ""} {
		if _, err := a.Install("launcher", bad); err == nil {
			t.Fatal(bad)
		}
	}
}

func TestArgs(t *testing.T) {
	for line, want := range map[string]proc{
		`"C:\jre\javaw.exe" -cp x net.minecraft.client.main.Main --username A --version 26.2 --gameDir "C:\Users\A B\.minecraft" --accessToken geheim`: {version: "26.2", dir: `C:\Users\A B\.minecraft`},
		`java net.fabricmc.loader.impl.launch.knot.KnotClient --gameDir /home/a b/mc --version allah-client-26.3 --accessToken x`:                       {version: "allah-client-26.3", dir: "/home/a b/mc", fabric: true, client: true},
	} {
		if got, ok := parseArgs(line); !ok || got != want {
			t.Fatalf("%+v", got)
		}
	}
	if _, ok := parseArgs(`java -jar idea.jar`); ok {
		t.Fatal()
	}
}
