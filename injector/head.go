package main

import (
	"image"
	"image/color"
	"image/draw"
	"math"
	"strings"
	"time"

	"methodinjector/pen"
)

// Der Kopf des Fensters: in jedem Stil eine eigene kleine Landschaft, darauf Name und Logo.

const headHigh = 176

type headKey struct {
	w    int
	s    float64
	look skin
}

// brand setzt den Namen ein, den der Client in diesem Stil trägt.
func brand(s string) string {
	return strings.Replace(s, "Method", [...]string{"Method", "Cyber", "Allah"}[now.kind], 1)
}

// grown: wie weit die Kristalle beim Öffnen schon gewachsen sind. Danach immer 1.
func (v *view) grown() float64 {
	if v.born.IsZero() {
		return 1
	}
	return math.Min(1, time.Since(v.born).Seconds()/1.1)
}

// land zeichnet die Landschaft. Sie ändert sich selten, darum wird sie nur einmal gemalt und dann kopiert.
func (v *view) land(p *paint, w, o float64) {
	grow := 1.0
	if now.kind == method {
		grow = v.grown()
	}
	k := headKey{p.img.Rect.Dx(), p.s, now}
	if v.head == nil || v.headKey != k || grow < 1 || v.growing {
		v.head, v.headKey, v.growing = image.NewRGBA(image.Rect(0, 0, k.w, int(math.Ceil(headHigh*p.s)))), k, grow < 1
		q := &paint{v.head, p.s}
		q.gradient(0, headHigh, cBg, cBg)
		switch now.kind {
		case cyber:
			city(q, w, 0)
		case sand:
			q.gradient(0, 150, rgb(0x7a3d1c), rgb(0xc9793a))
			for i, c := range []uint32{0xd08a48, 0xe0a45c, 0xf4cf8a} {
				r := 44 - float64(i)*9
				q.round(w-130-r, 72-r, 2*r, 2*r, r, rgb(c))
			}
			dunes(q, w, 118, 9, .6, rgb(0x8a4c22))
			dunes(q, w, 136, 8, 2.4, rgb(0x55301a))
			dunes(q, w, 150, 6, 4.4, cBg)
			q.gradient(160, headHigh, cBg, cBg)
		default:
			crystals(q, w, now, grow)
		}
	}
	at := v.head.Rect.Add(image.Pt(0, int(math.Round(o*p.s))))
	draw.Draw(p.img, at, v.head, image.Point{}, draw.Src)
}

// lot ist ein fester Zufall: für dieselbe Zahl immer derselbe Wert zwischen 0 und 1.
func lot(i int) float64 {
	n := uint32(i)*374761393 + 668265263
	n = (n ^ n>>13) * 1274126177
	return float64((n^n>>16)&0xffff) / 65536
}

func ease(t float64) float64 {
	t = 1 - math.Max(0, math.Min(1, t))
	return 1 - t*t*t
}

// crystals: Kristalle in der gewählten Farbe wachsen aus dem Boden, hinten im Dunst, vorne scharf geschliffen.
func crystals(p *paint, w float64, s skin, grow float64) {
	const base = 152.0
	high, low := s.shade(.145, .03), s.shade(.37, .095)
	p.gradient(0, 150, high, low)
	sky := func(y float64) color.RGBA { return mix(high, low, y/150) }
	glow := s.shade(.6, .15)
	for i := 0; i < 30; i++ {
		r := 168 - float64(i)*5.4
		p.round(w-170-r, 126-r, 2*r, 2*r, r, fade(glow, .024*ease(grow*1.4)))
	}
	// Die Sonne mit ihrem Ring, wie im Himmel vom Client
	sx, sy := w-76, 44.0
	p.round(sx-25, sy-25, 50, 50, 25, mix(sky(sy), s.shade(.8, .1), .4))
	p.round(sx-23.9, sy-23.9, 47.8, 47.8, 23.9, mix(sky(sy), glow, .12))
	p.round(sx-9, sy-9, 18, 18, 9, s.shade(.95, .05))

	n := 0
	stone := func(x, lean, h, b, near float64) {
		n++
		t := s
		if s.rainbow {
			t.tint = tone(.45, .12, float64(n)*.37)
		}
		h *= ease(grow*1.7 - .7*lot(n*7))
		if h < 2 {
			return
		}
		haze := sky(128)
		dark, mid, lit := mix(haze, t.shade(.27, .07), near), mix(haze, t.shade(.52, .125), near), mix(haze, t.shade(.84, .1), near)
		neckX, neck, tip, top, e := x+lean*h*.74, base-h*.74, x+lean*h+b*.1, base-h, b*.14
		foot := func(c color.RGBA) color.RGBA { return mix(c, t.shade(.2, .045), .62) }
		p.polyV(dark, foot(dark), [2]float64{x - b, base}, [2]float64{x + e, base}, [2]float64{neckX + e, neck - h*.04}, [2]float64{neckX - b*.9, neck})
		p.polyV(mid, foot(mid), [2]float64{x + e, base}, [2]float64{x + b, base}, [2]float64{neckX + b*.86, neck + h*.05}, [2]float64{neckX + e, neck - h*.04})
		p.poly(mix(dark, mid, .55), [2]float64{neckX - b*.9, neck}, [2]float64{neckX + e, neck - h*.04}, [2]float64{tip, top})
		p.poly(lit, [2]float64{neckX + e, neck - h*.04}, [2]float64{neckX + b*.86, neck + h*.05}, [2]float64{tip, top})
		// Die Kante in der Mitte fängt etwas Licht
		p.polyV(mix(mid, lit, .55), mid, [2]float64{neckX + e - .5, neck - h*.04}, [2]float64{neckX + e + .5, neck - h*.04}, [2]float64{x + e + .5, base}, [2]float64{x + e - .5, base})
	}
	// Hinten eine lange Reihe im Dunst
	for x, i := w*.36, 0; x < w+20; i++ {
		stone(x, .22*(lot(i*3+40)-.5), 20+34*lot(i*3+41)*math.Min(1, .35+(x-w*.36)/(w*.3)), 5+4*lot(i*3+42), .34)
		x += 9 + 9*lot(i*3+43)
	}
	// Davor Gruppen, in denen der mittlere Kristall am höchsten steht
	for g, c := range [][3]float64{{w - 268, 46, 4}, {w - 176, 92, 6}, {w - 62, 74, 6}} {
		for k := 0; k < int(c[2]); k++ {
			q := float64(k/2) - (c[2]-1)/2
			if k%2 == 1 {
				q = -q
			}
			h := c[1] * (.82 + .3*lot(g*31+k)) * (1 - .17*math.Abs(q))
			stone(c[0]+q*c[1]*.17, q*.13+.1*(lot(g*31+k+9)-.5), h, c[1]*(.085+.05*lot(g*31+k+17)), 1)
		}
	}
	// Ganz vorne gebrochener Stein, der unten in den Hintergrund übergeht
	rock, shade := s.shade(.27, .06), s.shade(.19, .035)
	p.polyV(mix(rock, shade, .6), cBg, [2]float64{-4, 146}, [2]float64{w + 4, 146}, [2]float64{w + 4, headHigh}, [2]float64{-4, headHigh})
	for x, i := -30.0, 0; x < w+30; i++ {
		b := 30 + 34*lot(i*5+700)
		h := 7 + 19*lot(i*5+701)*(.45+.55*math.Max(0, x/w))
		top := x + b*(.35+.3*lot(i*5+702))
		m := top + b*.12
		p.polyV(shade, cBg, [2]float64{x - 6, 170}, [2]float64{m, 170}, [2]float64{top, 152 - h})
		p.polyV(mix(rock, s.shade(.45, .1), .5*lot(i*5+703)), cBg, [2]float64{m, 170}, [2]float64{x + b + 12, 170}, [2]float64{top, 152 - h})
		x += b
	}
	p.gradient(170, headHigh, cBg, cBg)
}

// sign: das Logo. Ein Feld in genau der gewählten Farbe, darauf der Name von Hand geschrieben.
func (p *paint) sign(x, y, size float64, s skin, w *pen.Word, wide, done float64) {
	c := s.tint
	if s.rainbow {
		c = orange
	}
	p.round(x-3, y-1, size+6, size+8, size*.16, fade(rgb(0), .35))
	p.round(x, y, size, size, size*.15, mix(c, on(c), .34))
	p.round(x+1.2, y+1.2, size-2.4, size-2.4, size*.14, c)
	ink := mix(c, rgb(0), .93)
	if l, _, _ := lch(c); l < .27 {
		ink = rgb(0xb0b0b0)
	}
	p.write(w, x+size/2, y+size*.48, size*wide, ink, done)
}

// title schreibt Name und Unterzeile, im Stil Method mit dem Logo davor.
func (v *view) title(p *paint, m, in, o float64) {
	name, end, sub := "Method ", "Client", "Starte Minecraft wie immer, dein Spiel erscheint hier."
	if v.tabNr == 1 {
		name, end, sub = "Method", "AFK", "Hält deine Konten auf dem Server, ganz ohne Spiel und ohne Cheats."
	}
	if now.kind != method {
		p.text(m, o+54, brand(name)+end, "messiri_bold", 36, cHead)
		p.text(m, o+82, sub, "tajawal_medium", 16, mix(cHead, cGold, .2))
		return
	}
	x := m
	if in > 560 {
		p.sign(m, o+28, 80, now, pen.Method, .78, math.Min(1, math.Max(0, v.grown()*1.5-.35)))
		x += 102
	}
	name = strings.ToUpper(name)
	p.text(x, o+66, name, "messiri_bold", 36, cHead)
	p.text(x+p.width(name, "messiri_bold", 36), o+66, strings.ToUpper(end), "messiri_bold", 36, cGold)
	if x+p.width(sub, "tajawal_medium", 16) > m+in-205 {
		sub = strings.Replace(sub, " und ohne Cheats", "", 1) // sonst steht die Zeile mitten in den Kristallen
	}
	p.text(x, o+92, sub, "tajawal_medium", 16, mix(cHead, cGold, .25))
}
