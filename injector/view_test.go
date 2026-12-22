package main

import (
	"image"
	"image/png"
	"os"
	"path/filepath"
	"testing"
)

// Zeichnet das Fenster ohne Windows. Mit BILD=ordner landen die Bilder dort.
func TestView(t *testing.T) {
	n := 0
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
	if len(v.hits) != 4 || v.high < 660 {
		t.Fatal("Knöpfe oder Höhe falsch", len(v.hits), v.high)
	}
	v.tab(1)
	if b := v.at(v.hits[1].x+5, v.hits[1].y+5); b == nil || b.id != "g13" || v.focus != "g12" {
		t.Fatal("Knopf nicht getroffen")
	}
	if !v.move(v.hits[0].x+5, v.hits[0].y+5) || v.move(0, 0) || n != 3 {
		t.Fatal("Maus über Knopf falsch", n)
	}
	v.scroll = 9999
	shot("spiele150", 1140, 900, 1.5)
	if v.scroll != v.high-600 {
		t.Fatal("Scrollen falsch", v.scroll, v.high)
	}
}
