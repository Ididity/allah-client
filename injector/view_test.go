package main

import (
	"fmt"
	"image"
	"image/color"
	"image/png"
	"math"
	"os"
	"path/filepath"
	"strings"
	"testing"
	"time"
)

// Zeichnet das Fenster ohne Windows. Mit BILD=ordner landen die Bilder dort.
func TestView(t *testing.T) {
	n := 0
	t.Setenv("XDG_CONFIG_HOME", t.TempDir())
	home := t.TempDir()
	t.Setenv("HOME", home)
	t.Setenv("USERPROFILE", home)
	v := newView(&App{games: map[int]*Game{}}, func() { n++ })
	v.setup = "Installieren"
	shot := func(name string, w, h int, s float64) {
		img := image.NewRGBA(image.Rect(0, 0, w, h))
		v.draw(img, s)
		if d := os.Getenv("BILD"); d != "" {
			f, _ := os.Create(filepath.Join(d, name+".png"))
			png.Encode(f, img)
			f.Close()
		}
	}
	shot("suche", 760, 660, 1)
	v.ready = true
	shot("leer", 760, 660, 1)
	v.games = []Game{
		{Pid: 12, Version: "26.4.1", Fabric: true, Dir: `C:\Users\Test\AppData\Roaming\.minecraft`, OK: true, On: true},
		{Pid: 13, Version: "1.21.11", Dir: `C:\Users\Test\AppData\Roaming\PrismLauncher\instances\Ein ziemlich langer Name\.minecraft`, OK: true},
		{Pid: 14, Version: "1.20.4", Note: "Diese Version wird nicht unterstützt"},
	}
	v.say[13] = note{"Das Spiel antwortet nicht. Warte, bis es fertig geladen ist, und versuche es noch einmal", true}
	v.old = true
	shot("spiele", 760, 660, 1)
	if len(v.hits) != 6 || v.high < 660 {
		t.Fatal("Knöpfe oder Höhe falsch", len(v.hits), v.high)
	}
	v.tab(1)
	if b := v.at(v.hits[3].x+5, v.hits[3].y+5); b == nil || b.id != "g13" || v.focus != "tab0" {
		t.Fatal("Knopf nicht getroffen")
	}
	if !v.move(v.hits[2].x+5, v.hits[2].y+5) || v.move(0, 0) || n != 3 {
		t.Fatal("Maus über Knopf falsch", n)
	}
	v.scroll = 9999
	shot("spiele150", 1140, 900, 1.5)
	if v.scroll != v.high-600 {
		t.Fatal("Scrollen falsch", v.scroll, v.high)
	}

	// Der rechte Reiter
	push := func(id string) {
		v.draw(image.NewRGBA(image.Rect(0, 0, 760, 660)), 1)
		for _, b := range v.hits {
			if b.id == id {
				b.run()
				return
			}
		}
		t.Fatal("Knopf fehlt: " + id)
	}
	typed := func(id, s string) {
		push(id)
		v.key('A', true)
		v.insert(s)
	}
	push("tab1")
	shot("afk-leer", 760, 660, 1)
	typed("server", "play.test.netx")
	v.key(8, false)
	typed("name", "Ali_1")
	v.key(13, false)
	typed("name", "zu kurz?")
	v.key(13, false)
	typed("name", "Ali_2")
	v.key(13, false)
	a := v.afk.all
	if len(a.Bots) != 2 || a.Server != "play.test.net" || a.Bots[1].conf.Name != "Ali_2" {
		t.Fatal("Eingabe falsch", len(a.Bots), a.Server)
	}
	b := a.Bots[0]
	b.good, b.on, b.state, b.v, b.health, b.food, b.x = true, true, "Im Spiel", mcVers[4], 20, 18, [3]float64{100, 64, -20}
	a.Bots[1].bad, a.Bots[1].state, a.Bots[1].alert = true, "Verbindung verloren. Neuer Versuch in 20 Sekunden", "Gestorben um 12:30 Uhr"
	for i := 0; i < 14; i++ {
		b.say("<Spieler%d> hallo, wer kauft Kürbisse?", i)
	}
	shot("afk-konten", 760, 760, 1)
	v.afk.cancel, v.afk.code = func() {}, "ABCD1234"
	shot("afk-code", 760, 900, 1)
	v.afk.cancel = nil
	v.afk.sel = b
	shot("afk-konto", 760, 2000, 1)
	typed("c.home", "/home farm")
	typed("c.pitch", "200")
	push("c.sell")
	copied := ""
	clipSet, clipGet = func(s string) { copied = s }, func() string { return copied }
	push("copy")
	push("toall")
	q := a.Bots[1].conf
	if q.Name != "Ali_2" || q.Home != "/home farm" || q.Pitch != 90 || !q.Sell || strings.Contains(copied, "Ali_1") {
		t.Fatalf("Übernehmen falsch: %+v %s", q, copied)
	}
	if c := openAfk(func() {}); len(c.Bots) != 2 || c.Bots[0].conf.Home != "/home farm" || c.Server != "play.test.net" {
		t.Fatal("Speichern falsch")
	}
	push("back")
	push("tab0")
	if v.tabNr != 0 {
		t.Fatal("Reiter falsch")
	}

	// Der Client schreibt sein Aussehen in eine Datei, die App übernimmt es
	dir := filepath.Join(home, ".method-client")
	old := filepath.Join(home, ".allah-client")
	os.MkdirAll(old, 0o755)
	set := func(d, s string, want skin, name string) {
		t.Helper()
		os.MkdirAll(d, 0o755)
		os.WriteFile(filepath.Join(d, "stil.txt"), []byte(s), 0o644)
		if v.skin = readSkin(); v.skin != want {
			t.Fatalf("%q gelesen als %+v", s, v.skin)
		}
		v.draw(image.NewRGBA(image.Rect(0, 0, 760, 660)), 1)
		if b := brand("Method Client"); b != name {
			t.Fatalf("%q: Name im Kopf ist %q", s, b)
		}
	}
	start := skin{kind: method, tint: orange}
	if readSkin() != start {
		t.Fatal("ohne Datei nicht im Orange vom Logo")
	}
	// Aus der Zeit vom Allah Client: Wer Cyber hatte, behält es. Die Wüste war einfach die Voreinstellung
	set(old, "cyber", skin{kind: cyber, tint: orange}, "Cyber Client")
	set(old, "wueste", start, "Method Client")
	set(dir, "wueste\n", skin{kind: sand, tint: orange}, "Allah Client")
	if cBg != rgb(0x120d09) || cGold != rgb(0xeebf73) {
		t.Fatal("Die Wüste sieht nicht mehr aus wie früher")
	}
	shot("allah-spiele", 760, 660, 1)
	set(dir, "cyber\n", skin{kind: cyber, tint: orange}, "Cyber Client")
	shot("cyber-spiele", 760, 660, 1)
	push("tab1")
	shot("cyber-afk", 760, 900, 1)
	push("tab0")
	set(dir, "method regenbogen", skin{kind: method, tint: orange, rainbow: true}, "Method Client")
	shot("regenbogen", 760, 660, 1)
	for name, c := range map[string]uint32{"rot": 0x782327, "pink": 0x732349, "lila": 0x50337a, "blau": 0x164383, "tuerkis": 0x005054, "gruen": 0x20522a, "grau": 0x3c3c42, "gelb": 0xffe14a, "weiss": 0xffffff, "schwarz": 0} {
		set(dir, fmt.Sprintf("method #%06X", c), skin{kind: method, tint: rgb(c)}, "Method Client")
		shot("farbe-"+name, 760, 660, 1)
		// Alles muss lesbar bleiben, egal welche Farbe jemand aussucht
		for what, q := range map[string][2]color.RGBA{"Text": {cText, cCard}, "Hinweis": {cDim, cBg}, "Überschrift": {cGold, cCard}, "Knopf": {cInk, cMain}, "Knopf mit Maus": {cInk, cOver}, "Feld": {cText, cEdge}} {
			a, b := shine(q[0]), shine(q[1])
			if r := (math.Max(a, b) + .05) / (math.Min(a, b) + .05); r < 4 {
				t.Errorf("%s: %s kaum lesbar, Kontrast %.1f", name, what, r)
			}
		}
	}
	set(dir, "method #6D3301", start, "Method Client")
	shot("schmal", 520, 660, 1)
	shot("breit", 1500, 700, 1.25)

	// Beim Öffnen wachsen die Kristalle, danach steht das Bild still
	v.born = time.Now().Add(-300 * time.Millisecond)
	if g := v.grown(); g < .2 || g > .6 {
		t.Fatal("Wachsen falsch", g)
	}
	shot("waechst", 760, 660, 1)
	v.born = time.Now().Add(-time.Minute)
	v.draw(image.NewRGBA(image.Rect(0, 0, 760, 660)), 1)
	if a := v.head; v.grown() != 1 || a == nil {
		t.Fatal("Landschaft fehlt")
	} else if v.draw(image.NewRGBA(image.Rect(0, 0, 760, 660)), 1); v.head != a {
		t.Fatal("Landschaft wird jedes Mal neu gemalt")
	}
}

func shine(c color.RGBA) float64 { return .2126*lin(c.R) + .7152*lin(c.G) + .0722*lin(c.B) }
