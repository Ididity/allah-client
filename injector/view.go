package main

import (
	"image"
	"image/color"
	"math"
	"os"
	"path/filepath"
	"strings"
	"sync"
	"time"
)

type note struct {
	text string
	bad  bool
}

// view ist der Inhalt des Fensters. Alles hier läuft auch ohne Windows, damit es sich testen lässt.
type view struct {
	app     *App
	changed func()
	mu      sync.Mutex
	ready   bool
	games   []Game
	old     bool
	setup   string // Beschriftung des Knopfs für Desktop und Startmenü, leer: nicht nötig
	say     map[int]note
	work    map[int]string
	info    note
	busy    bool

	upText         string // Zeile zum Update, leer: nichts Neues
	upReady, upBad bool
	restart        func() error

	hover, focus string
	scroll, high float64
	hits         []hit

	afk   afkView
	tabNr int
	edit  []rune // Text im Feld, das gerade bearbeitet wird
	cur   int
	mark  bool // alles markiert
	neon  bool // Cyber-Stil
}

// cyber liest den Stil, den der Client zuletzt hatte.
func cyber() bool {
	d, err := os.UserHomeDir()
	if err != nil {
		return false
	}
	b, err := os.ReadFile(filepath.Join(d, ".method-client", "stil.txt"))
	if err != nil {
		b, _ = os.ReadFile(filepath.Join(d, ".allah-client", "stil.txt")) // so hieß der Ordner früher
	}
	return strings.TrimSpace(string(b)) == "cyber"
}

type hit struct {
	id         string
	x, y, w, h float64
	run        func()
	fld        *field
}

func newView(app *App, changed func()) *view {
	return &view{app: app, changed: changed, say: map[int]note{}, work: map[int]string{}, afk: afkView{all: openAfk(changed)}, neon: cyber()}
}

// watch sucht alle zwei Sekunden nach laufenden Spielen.
func (v *view) watch() {
	for {
		v.scan()
		time.Sleep(2 * time.Second)
	}
}

func (v *view) scan() {
	g, old, n := v.app.Scan(), len(v.app.Old()) > 0, cyber()
	v.mu.Lock()
	same := v.ready && v.old == old && v.neon == n && len(g) == len(v.games)
	for i := 0; same && i < len(g); i++ {
		same = g[i] == v.games[i]
	}
	v.games, v.old, v.ready, v.neon = g, old, true, n
	v.mu.Unlock()
	if !same {
		v.changed()
	}
}

func (v *view) act(g Game) {
	op, text := "inject", "Wird injiziert …"
	if g.On {
		op, text = "eject", "Wird entfernt …"
	}
	v.mu.Lock()
	if v.work[g.Pid] != "" {
		v.mu.Unlock()
		return
	}
	delete(v.say, g.Pid)
	v.work[g.Pid] = text
	v.mu.Unlock()
	v.changed()
	go func() {
		msg, err := v.app.Do(op, g.Pid)
		n := note{msg, false}
		if err != nil {
			n = note{err.Error(), true}
		}
		v.mu.Lock()
		delete(v.work, g.Pid)
		v.say[g.Pid] = n
		v.mu.Unlock()
		v.scan()
		v.changed()
	}()
}

// once führt eine Sache im Hintergrund aus und zeigt das Ergebnis unten an.
func (v *view) once(f func() (string, error)) {
	v.mu.Lock()
	if v.busy {
		v.mu.Unlock()
		return
	}
	v.busy = true
	v.mu.Unlock()
	v.changed()
	go func() {
		msg, err := f()
		v.mu.Lock()
		v.info, v.busy = note{msg, false}, false
		if err != nil {
			v.info = note{err.Error(), true}
		}
		v.mu.Unlock()
		v.scan()
		v.changed()
	}()
}

func (v *view) button(p *paint, id, label string, x, y, w, h float64, gold, off bool, run func()) {
	fill, line, text := cField, cLine, cText
	if gold {
		fill, line, text = cGold, cGold, cInk
	}
	if off {
		fill, line, text = mix(fill, cCard, .5), mix(line, cCard, .5), mix(text, cCard, .4)
	} else {
		if v.hover == id {
			line = cGold
			if fill = mix(fill, cGold, .12); gold {
				fill = mix(cGold, rgb(0xffffff), .25)
				line = fill
			}
		}
		v.hits = append(v.hits, hit{id: id, x: x, y: y, w: w, h: h, run: run})
	}
	if v.focus == id && !off {
		p.round(x-3, y-3, w+6, h+6, 11, rgb(0xffffff))
		p.round(x-1, y-1, w+2, h+2, 9, cCard)
	}
	p.box(x, y, w, h, 8, fill, line, 1)
	p.text(x+(w-p.width(label, "tajawal_bold", 16))/2, y+h/2+5.5, label, "tajawal_bold", 16, text)
}

func dunes(p *paint, w, base, amp, phase float64, c color.RGBA) {
	pts := [][2]float64{{0, base + 90}}
	for x := 0.0; x <= w+8; x += 8 {
		pts = append(pts, [2]float64{x, base - amp*(math.Sin(x/130+phase)+.45*math.Sin(x/61+phase*2.3))})
	}
	p.poly(c, append(pts, [2]float64{w + 8, base + 90})...)
}

// brand: im Cyber-Stil heißt der Client auch so.
func brand(s string) string {
	if neon {
		return strings.Replace(s, "Meth", "Cyber", 1)
	}
	return s
}

// city ist der Kopf im Cyber-Stil: Nachthimmel, Ringe und zwei Reihen Hochhäuser mit hellen Fenstern.
func city(p *paint, w, o float64) {
	low, high := rgb(0x4a2aa8), rgb(0x0d1038)
	p.gradient(o, o+150, high, low)
	sky := func(y float64) color.RGBA { return mix(high, low, (y-o)/150) }
	for i, c := range []uint32{0x7a4ff0, 0x6fdcff} {
		r := 46 - float64(i)*13
		p.round(w-130-r, o+72-r, 2*r, 2*r, r, rgb(c))
		p.round(w-130-r+2.4, o+72-r+2.4, 2*r-4.8, 2*r-4.8, r-2.4, sky(o+72))
	}
	p.round(w-130-19, o+72-19, 38, 38, 19, rgb(0xb79bff))
	n := uint32(7)
	next := func(most int) float64 {
		n = n*1103515245 + 12345
		return float64(int(n>>16) % most)
	}
	rect := func(x, y, w, h float64, c color.RGBA) {
		p.poly(c, [2]float64{x, y}, [2]float64{x + w, y}, [2]float64{x + w, y + h}, [2]float64{x, y + h})
	}
	for row, c := range []color.RGBA{rgb(0x2a1c78), rgb(0x100f3c)} {
		for x := -4.0; x < w; {
			b, h := 18+next(22), 14+next(34)-float64(row)*8
			y := o + 150 - h - 6
			rect(x, y, b, h+6, c)
			rect(x, y, b, 1.2, mix(c, cGold, .55))
			for wy := y + 5; wy < o+146; wy += 6 {
				for wx := x + 4; wx < x+b-4; wx += 6 {
					if k := next(7); k < 2 {
						rect(wx, wy, 2.4, 2.6, mix(c, []color.RGBA{cGold, rgb(0xc08cff)}[int(k)], .8))
					}
				}
			}
			x += b + next(5)
		}
	}
	for x := 0.0; x < w; x += 8 {
		rect(x, o+149, 8, 1.6, mix(cGold, rgb(0xb06cff), x/w))
	}
}

// draw zeichnet das ganze Fenster neu und merkt sich, wo die Knöpfe liegen.
func (v *view) draw(img *image.RGBA, scale float64) {
	v.mu.Lock()
	defer v.mu.Unlock()
	p := &paint{img, scale}
	w, h := float64(img.Rect.Dx())/scale, float64(img.Rect.Dy())/scale
	v.scroll = math.Max(0, math.Min(v.scroll, v.high-h))
	v.hits = v.hits[:0]
	o := -v.scroll

	look(v.neon)
	p.gradient(0, h+1, cBg, cBg)
	if neon {
		city(p, w, o)
	} else {
		p.gradient(o, o+150, rgb(0x7a3d1c), rgb(0xc9793a))
		for i, c := range []uint32{0xd08a48, 0xe0a45c, 0xf4cf8a} {
			r := 44 - float64(i)*9
			p.round(w-130-r, o+72-r, 2*r, 2*r, r, rgb(c))
		}
		dunes(p, w, o+118, 9, .6, rgb(0x8a4c22))
		dunes(p, w, o+136, 8, 2.4, rgb(0x55301a))
		dunes(p, w, o+150, 6, 4.4, cBg)
	}
	p.gradient(o+160, o+260, cBg, cBg)

	m := math.Max(24, (w-720)/2)
	in := w - 2*m
	title, sub := brand("Method Client"), "Starte Minecraft wie immer, dein Spiel erscheint hier."
	if v.tabNr == 1 {
		title, sub = brand("MethodAFK"), "Hält deine Konten auf dem Server, ganz ohne Spiel und ohne Cheats."
	}
	p.text(m, o+54, title, "messiri_bold", 36, cHead)
	p.text(m, o+82, sub, "tajawal_medium", 16, mix(cHead, cGold, .2))
	v.tabs(p, m, in, o+164)
	y := o + 224
	if v.tabNr == 1 {
		y = v.drawAfk(p, m, in, y)
	} else {
		y = v.drawClient(p, m, in, y)
	}
	v.high = y + v.scroll + 8
	if v.high > h {
		t := h * h / v.high
		p.round(w-9, v.scroll/v.high*h+2, 5, t-4, 2.5, cLine)
	}
}

func (v *view) drawClient(p *paint, m, in, y float64) float64 {

	center := func(title, sub string) {
		p.box(m, y, in, 118, 12, cCard, cLine, 1)
		p.text(m+(in-p.width(title, "messiri_bold", 25))/2, y+54, title, "messiri_bold", 25, cGold)
		p.text(m+(in-p.width(sub, "tajawal_medium", 15))/2, y+84, sub, "tajawal_medium", 15, cDim)
		y += 130
	}
	if !v.ready {
		center("Suche …", "Einen Moment")
	} else if len(v.games) == 0 {
		center("Kein laufendes Minecraft", "Unterstützt: "+strings.Join(supported(), ", "))
	}
	for _, g := range v.games {
		bw := 0.0
		if g.OK || g.On {
			bw = 142
		}
		tw := in - 40 - bw
		if bw > 0 {
			tw -= 18
		}
		dir := g.Dir
		if g.Fabric {
			dir = strings.Trim("mit Fabric · "+dir, " ·")
		}
		state, sc := "Client ist nicht drin", cText
		switch n, ok := v.say[g.Pid]; {
		case v.work[g.Pid] != "":
			state = v.work[g.Pid]
		case ok && n.bad:
			state, sc = n.text, cBad
		case ok:
			state, sc = n.text, cGood
		case !g.OK && !g.On:
			state, sc = g.Note, cBad
		case g.Busy:
			state = "Wird geprüft …"
		case g.On:
			state, sc = "Client ist drin", cGood
		}
		dl, sl := p.wrap(dir, "tajawal_medium", 14, tw), p.wrap(state, "tajawal_medium", 16, tw)
		ch := 56 + float64(len(dl))*18 + 8 + float64(len(sl))*21 + 12
		line := cLine
		if g.On {
			line = cGood
		}
		p.box(m, y, in, ch, 12, cCard, line, 1)
		p.text(m+20, y+40, strings.TrimSpace("Minecraft "+g.Version), "messiri_bold", 25, cGold)
		ty := y + 62
		for _, l := range dl {
			p.text(m+20, ty, l, "tajawal_medium", 14, cDim)
			ty += 18
		}
		ty += 8
		for _, l := range sl {
			p.text(m+20, ty, l, "tajawal_medium", 16, sc)
			ty += 21
		}
		if bw > 0 {
			label := "Injizieren"
			if g.On {
				label = "Entfernen"
			}
			v.button(p, "g"+itoa(g.Pid), label, m+in-20-bw, y+(ch-46)/2, bw, 46, !g.On, g.Busy || v.work[g.Pid] != "", func() { v.act(g) })
		}
		y += ch + 12
	}
	row := func(id, text, label string, run func() (string, error)) {
		bw := p.width(label, "tajawal_bold", 16) + 36
		l := p.wrap(text, "tajawal_medium", 15, in-40-bw-18)
		ch := math.Max(68, float64(len(l))*20+30)
		p.box(m, y, in, ch, 12, cCard, cLine, 1)
		for i, s := range l {
			p.text(m+20, y+(ch-float64(len(l))*20)/2+15+float64(i)*20, s, "tajawal_medium", 15, cText)
		}
		v.button(p, id, label, m+in-20-bw, y+(ch-42)/2, bw, 42, false, v.busy, func() { v.once(run) })
		y += ch + 12
	}
	if v.upText != "" {
		if v.upReady && v.restart != nil {
			row("up", v.upText, "Jetzt neu starten", func() (string, error) { return "", v.restart() })
		} else if v.upBad {
			row("up", v.upText, "Seite öffnen", func() (string, error) { return "", openPath(page) })
		}
	}
	if v.old {
		row("clean", "Von einer früheren Fassung sind noch feste Launcher-Profile da. Dort startet der Client immer mit.", "Alte Profile entfernen", v.app.CleanOld)
	}
	if v.setup != "" {
		text := "Method Client als App installieren, mit Symbol auf dem Desktop und im Startmenü."
		if v.setup != "Installieren" {
			text = "Installiert ist noch eine andere Fassung. Diese hier übernehmen?"
		}
		row("setup", text, v.setup, func() (string, error) {
			err := install()
			if err != nil {
				return "", err
			}
			v.mu.Lock()
			v.setup = ""
			v.mu.Unlock()
			return "Fertig. Method Client liegt jetzt auf dem Desktop und im Startmenü.", nil
		})
	}
	y += 14
	if v.upText != "" && !v.upReady && !v.upBad {
		v.para(p, m, in, &y, v.upText, cGood)
	}
	if v.info.text != "" {
		c := cGood
		if v.info.bad {
			c = cBad
		}
		v.para(p, m, in, &y, v.info.text, c)
	}
	v.para(p, m, in, &y, "Der Client ist nur in Spielen aktiv, in die du ihn injizierst. Schließt du diese App, wird er automatisch aus dem Spiel entfernt.", cDim)
	v.para(p, m, in, &y, "Auf 2b2t laufen alle Module sofort. Auf anderen Servern warnt der Client zuerst, denn die meisten Server bannen dafür.", cDim)
	if version != "" {
		v.para(p, m, in, &y, "Version "+version+". Neue Versionen lädt die App beim Start von selbst.", cDim)
	}
	return y
}

func (v *view) at(x, y float64) *hit {
	for i := range v.hits {
		if b := &v.hits[i]; x >= b.x && x < b.x+b.w && y >= b.y && y < b.y+b.h {
			return b
		}
	}
	return nil
}

func (v *view) move(x, y float64) bool {
	id := ""
	if b := v.at(x, y); b != nil {
		id = b.id
	}
	if id != v.hover {
		v.hover = id
		v.changed()
	}
	return id != ""
}

func (v *view) tab(step int) {
	if len(v.hits) == 0 {
		return
	}
	i := -1
	if step < 0 {
		i = 0
	}
	for j, b := range v.hits {
		if b.id == v.focus {
			i = j
		}
	}
	b := v.hits[(i+step+len(v.hits))%len(v.hits)]
	if v.editing() != nil {
		v.blur()
	}
	v.focus = b.id
	v.begin(b.id)
	v.changed()
}

func (v *view) enter() {
	for _, b := range v.hits {
		if b.id == v.focus {
			b.run()
			return
		}
	}
}

func itoa(i int) string {
	if i < 10 {
		return string(rune('0' + i))
	}
	return itoa(i/10) + string(rune('0'+i%10))
}
