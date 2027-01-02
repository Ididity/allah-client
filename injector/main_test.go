package main

import (
	"encoding/json"
	"os"
	"path/filepath"
	"reflect"
	"strings"
	"testing"
)

func app(t *testing.T) *App {
	d := t.TempDir()
	put := func(p, s string) {
		p = filepath.Join(d, p)
		os.MkdirAll(filepath.Dir(p), 0o755)
		if err := os.WriteFile(p, []byte(s), 0o644); err != nil {
			t.Fatal(err)
		}
	}
	put("versions/fabric-loader-0.20.1-26.3/fabric-loader-0.20.1-26.3.json", `{"inheritsFrom":"26.3"}`)
	put("versions/Mein Pack/Mein Pack.json", `{"inheritsFrom":"1.21.11"}`)
	return &App{dir: d, games: map[int]*Game{}}
}

func TestGame(t *testing.T) {
	a := app(t)
	for _, x := range []struct {
		line, version, dir string
		fabric, ok         bool
	}{
		{`"C:\jre\javaw.exe" -cp x net.minecraft.client.main.Main --username A --version 26.2 --gameDir "C:\Users\A B\.minecraft" --accessToken geheim`, "26.2", `C:\Users\A B\.minecraft`, false, true},
		{`java net.fabricmc.loader.impl.launch.knot.KnotClient --gameDir /home/a b/mc --version fabric-loader-0.20.1-26.3 --accessToken geheim`, "26.3", "/home/a b/mc", true, true},
		{`java net.fabricmc.loader.impl.launch.knot.KnotClient --version "Mein Pack" --gameDir x`, "1.21.11", "x", true, true},
		{`java net.fabricmc.loader.impl.launch.knot.KnotClient --version fabric-loader-0.19.3-26.4.1 --gameDir x`, "26.4.1", "x", true, true},
		{`javaw.exe -cp C:/p/libraries/com/mojang/minecraft/26.4/minecraft-26.4-client.jar;C:/p/libraries/net/fabricmc/fabric-loader/0.20.1/fabric-loader-0.20.1.jar;NewLaunch.jar org.prismlauncher.EntryPoint`, "26.4", "", true, true},
		{`java net.minecraft.client.main.Main --version 1.20.1 --gameDir x`, "1.20.1", "x", false, false},
		{`java -cp a/net/neoforged/neoforge/x.jar net.minecraft.client.main.Main --version 26.4.1 --gameDir x`, "26.4.1", "x", false, false},
		{`java org.prismlauncher.EntryPoint`, "", "", false, true},
	} {
		g, ok := a.game(proc{line: x.line})
		if !ok || g.Version != x.version || g.Dir != x.dir || g.Fabric != x.fabric || g.OK != x.ok {
			t.Fatalf("%s: %+v", x.line, g)
		}
		if b, _ := json.Marshal(g); strings.Contains(string(b), "geheim") {
			t.Fatal("Login-Token darf nicht weitergegeben werden")
		}
	}
	if _, ok := a.game(proc{line: `java -jar idea.jar`}); ok {
		t.Fatal()
	}
	if s := supported(); !reflect.DeepEqual(s, []string{"1.21.11", "26.2", "26.3", "26.4", "26.4.1"}) {
		t.Fatal(s)
	}
	if _, err := a.Do("inject", 1); err == nil {
		t.Fatal("unbekannter Prozess")
	}
}

func TestUnpack(t *testing.T) {
	c := t.TempDir()
	t.Setenv("XDG_CACHE_HOME", c)
	alt := filepath.Join(c, "MethodInjector", "0123456789abcdef")
	os.MkdirAll(alt, 0o755)
	d, err := unpack()
	if err != nil || !exists(filepath.Join(d, "agent.jar")) || !exists(filepath.Join(d, "26.4.1.jar")) || exists(alt) {
		t.Fatal(d, err)
	}
	if e, err := unpack(); e != d || err != nil {
		t.Fatal(e, err)
	}
}

func TestOld(t *testing.T) {
	a := app(t)
	for p, s := range map[string]string{"versions/allah-client-26.2/allah-client-26.2.json": "{}", "allah-client/26.2/mods/allah-client-1.6.0+26.2.jar": "x", "allah-client/26.2/mods/fabric-api-1+26.2.jar": "x", "mods/sodium.jar": "x",
		"launcher_profiles.json": `{"profiles":{"a":{"name":"Meins"},"allah-client-26.2":{}},"settings":{"x":12345678901234567890}}`} {
		os.MkdirAll(filepath.Dir(filepath.Join(a.dir, p)), 0o755)
		os.WriteFile(filepath.Join(a.dir, p), []byte(s), 0o644)
	}
	if len(a.Old()) != 1 {
		t.Fatal(a.Old())
	}
	if _, err := a.CleanOld(); err != nil {
		t.Fatal(err)
	}
	b, _ := os.ReadFile(filepath.Join(a.dir, "launcher_profiles.json"))
	if len(a.Old()) != 0 || exists(filepath.Join(a.dir, "allah-client")) || !exists(filepath.Join(a.dir, "mods/sodium.jar")) || !strings.Contains(string(b), "Meins") || !strings.Contains(string(b), "12345678901234567890") || strings.Contains(string(b), "allah") {
		t.Fatal(string(b))
	}
}
