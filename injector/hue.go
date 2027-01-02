package main

import (
	"fmt"
	"image/color"
	"math"
	"os"
	"path/filepath"
	"strconv"
	"strings"
)

// Rechnet mit Farben so, wie das Auge sie sieht (OKLCH). Dieselben Formeln wie render/Hue im Client, damit App und Spiel gleich aussehen.

func lin(c uint8) float64 {
	v := float64(c) / 255
	if v <= .04045 {
		return v / 12.92
	}
	return math.Pow((v+.055)/1.055, 2.4)
}

func gam(c float64) uint8 {
	c = math.Max(0, math.Min(1, c))
	if c <= .0031308 {
		return uint8(255*12.92*c + .5)
	}
	return uint8(255*(1.055*math.Pow(c, 1/2.4)-.055) + .5)
}

// lch: Helligkeit 0 bis 1, Sattheit ab 0, Farbton in Bogenmaß.
func lch(c color.RGBA) (float64, float64, float64) {
	r, g, b := lin(c.R), lin(c.G), lin(c.B)
	l := math.Cbrt(.4122214708*r + .5363325363*g + .0514459929*b)
	m := math.Cbrt(.2119034982*r + .6806995451*g + .1073969566*b)
	s := math.Cbrt(.0883024619*r + .2817188376*g + .6299787005*b)
	x := 1.9779984951*l - 2.4285922050*m + .4505937099*s
	y := .0259040371*l + .7827717662*m - .8086757660*s
	return .2104542553*l + .7936177850*m - .0040720468*s, math.Hypot(x, y), math.Atan2(y, x)
}

// tone ist der Weg zurück. Was der Bildschirm so satt nicht zeigen kann, wird nur blasser, Ton und Helligkeit bleiben.
func tone(light, rich, hue float64) color.RGBA {
	at := func(rich float64) (c [3]float64, ok bool) {
		x, y := rich*math.Cos(hue), rich*math.Sin(hue)
		l, m, s := light+.3963377774*x+.2158037573*y, light-.1055613458*x-.0638541728*y, light-.0894841775*x-1.2914855480*y
		l, m, s = l*l*l, m*m*m, s*s*s
		c = [3]float64{4.0767416621*l - 3.3077115913*m + .2309699292*s, -1.2684380046*l + 2.6097574011*m - .3413193965*s, -.0041960863*l - .7034186147*m + 1.7076147010*s}
		ok = true
		for _, v := range c {
			ok = ok && v > -.0005 && v < 1.0005
		}
		return
	}
	c, ok := at(rich)
	if !ok {
		lo, hi := 0.0, rich
		for i := 0; i < 14; i++ {
			if _, ok := at((lo + hi) / 2); ok {
				lo = (lo + hi) / 2
			} else {
				hi = (lo + hi) / 2
			}
		}
		c, _ = at(lo)
	}
	return color.RGBA{gam(c[0]), gam(c[1]), gam(c[2]), 255}
}

const (
	method = iota
	cyber
	sand
)

// skin ist das Aussehen: einer der drei Stile, bei Method dazu die gewählte Farbe.
type skin struct {
	kind    int
	tint    color.RGBA
	rainbow bool
}

var orange = rgb(0x6d3301)

// readSkin liest, wie der Client zuletzt aussah. Er schreibt das in eine kleine Datei.
func readSkin() skin {
	s := skin{kind: method, tint: orange}
	d, err := os.UserHomeDir()
	if err != nil {
		return s
	}
	b, err := os.ReadFile(filepath.Join(d, ".method-client", "stil.txt"))
	if err != nil {
		// So hieß der Ordner früher. Dort gab es nur die Wüste und Cyber, und wer Cyber mochte, soll es behalten.
		if b, _ = os.ReadFile(filepath.Join(d, ".allah-client", "stil.txt")); strings.TrimSpace(string(b)) == "cyber" {
			s.kind = cyber
		}
		return s
	}
	f := strings.Fields(string(b))
	switch {
	case len(f) == 0:
	case f[0] == "cyber":
		s.kind = cyber
	case f[0] == "wueste":
		s.kind = sand
	case len(f) > 1 && f[1] == "regenbogen":
		s.rainbow = true
	case len(f) > 1:
		if v, err := strconv.ParseUint(strings.TrimPrefix(f[1], "#"), 16, 32); err == nil {
			s.tint = rgb(uint32(v))
		}
	}
	return s
}

// shade gibt die gewählte Farbe in einer anderen Helligkeit. Grau bleibt grau.
func (s skin) shade(light, rich float64) color.RGBA {
	_, c, h := lch(s.tint)
	return tone(light, rich*math.Min(1, math.Max(0, c-.008)/.05), h)
}

// on ist lesbare Schrift auf dieser Farbe.
func on(c color.RGBA) color.RGBA {
	if l, _, _ := lch(c); l > .64 {
		return mix(c, rgb(0), .88)
	}
	return mix(c, rgb(0xffffff), .93)
}

// colours: in der Reihenfolge von look.
func (s skin) colours() []color.RGBA {
	l := []uint32{0x120d09, 0x1d150e, 0x5a4125, 0xeebf73, 0xf3e6d2, 0xb39a7b, 0xff8f7a, 0xa5d58a, 0x2a1e13, 0x150e08, 0x241607, 0xfff1d8, 0xeebf73, 0xf2cf96}
	switch s.kind {
	case cyber:
		l = []uint32{0x070a1c, 0x0f1435, 0x34449a, 0x6fdcff, 0xe8edff, 0x9caade, 0xff8db4, 0x7ff0c4, 0x182050, 0x0a0e27, 0x0a1130, 0xf4f1ff, 0x6fdcff, 0x93e5ff}
	case method:
		light, rich, h := lch(s.tint)
		main := tone(math.Max(.69, math.Min(.86, light)), math.Max(rich, .155), h)
		if rich < .02 {
			main = tone(.86, rich, h)
		}
		fill := mix(s.tint, main, .24)
		return []color.RGBA{
			s.shade(.172, .008), s.shade(.216, .011), mix(s.shade(.35, .02), s.tint, .45), main, s.shade(.955, .006), s.shade(.72, .02), rgb(0xff8f7a), rgb(0x9ccb8f),
			s.shade(.27, .016), s.shade(.15, .008), on(fill), s.shade(.97, .012), fill, mix(s.tint, main, .4),
		}
	}
	o := make([]color.RGBA, len(l))
	for i, v := range l {
		o[i] = rgb(v)
	}
	return o
}

// web gibt Name und Farben an die Seite, die es statt des Fensters auf Mac und Linux gibt.
func (s skin) web() map[string]any {
	c := s.colours()
	top, low := s.shade(.145, .03), s.shade(.37, .095)
	switch s.kind {
	case cyber:
		top, low = rgb(0x0d1038), rgb(0x4a2aa8)
	case sand:
		top, low = rgb(0x7a3d1c), rgb(0xa85f26)
	}
	m := map[string]string{}
	for i, k := range []string{"bg", "card", "line", "gold", "text", "dim", "bad", "good", "field", "", "ink", "head", "main", "over", "top", "low"} {
		if k != "" {
			q := append(c[:14:14], top, low)[i]
			m[k] = fmt.Sprintf("#%02x%02x%02x", q.R, q.G, q.B)
		}
	}
	return map[string]any{"name": [...]string{"Method", "Cyber", "Allah"}[s.kind], "colors": m}
}
