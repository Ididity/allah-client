package main

import (
	"embed"
	"image"
	"image/color"
	"image/draw"
	"math"
	"strings"

	"golang.org/x/image/font"
	"golang.org/x/image/font/opentype"
	"golang.org/x/image/math/fixed"
	"golang.org/x/image/vector"
)

//go:embed font/*.ttf
var fonts embed.FS

var (
	cBg   = rgb(0x120d09)
	cCard = rgb(0x1d150e)
	cLine = rgb(0x5a4125)
	cGold = rgb(0xeebf73)
	cText = rgb(0xf3e6d2)
	cDim  = rgb(0xb39a7b)
	cBad  = rgb(0xff8f7a)
	cGood = rgb(0xa5d58a)
)

func rgb(v uint32) color.RGBA { return color.RGBA{uint8(v >> 16), uint8(v >> 8), uint8(v), 255} }

func mix(a, b color.RGBA, t float64) color.RGBA {
	t = math.Max(0, math.Min(1, t))
	f := func(x, y uint8) uint8 { return uint8(float64(x) + (float64(y)-float64(x))*t + .5) }
	return color.RGBA{f(a.R, b.R), f(a.G, b.G), f(a.B, b.B), 255}
}

type faceKey struct {
	name string
	px   int
}

var (
	parsed = map[string]*opentype.Font{}
	faces  = map[faceKey]font.Face{}
)

// face läuft nur im Fenster-Faden.
func face(name string, px float64) font.Face {
	k := faceKey{name, int(px*4 + .5)}
	if f := faces[k]; f != nil {
		return f
	}
	if parsed[name] == nil {
		b, _ := fonts.ReadFile("font/" + name + ".ttf")
		f, err := opentype.Parse(b)
		if err != nil {
			panic(err)
		}
		parsed[name] = f
	}
	f, err := opentype.NewFace(parsed[name], &opentype.FaceOptions{Size: float64(k.px) / 4, DPI: 72, Hinting: font.HintingNone})
	if err != nil {
		panic(err)
	}
	faces[k] = f
	return f
}

// paint zeichnet in gedachten Bildpunkten; s ist die Vergrößerung von Windows.
type paint struct {
	img *image.RGBA
	s   float64
}

func (p *paint) shape(x0, y0, x1, y1 float64, c color.RGBA, path func(z *vector.Rasterizer, f func(x, y float64) (float32, float32))) {
	b := image.Rect(int(math.Floor(x0*p.s)), int(math.Floor(y0*p.s)), int(math.Ceil(x1*p.s)), int(math.Ceil(y1*p.s)))
	if b = b.Intersect(p.img.Bounds()); b.Empty() {
		return
	}
	z := vector.NewRasterizer(b.Dx(), b.Dy())
	path(z, func(x, y float64) (float32, float32) {
		return float32(x*p.s - float64(b.Min.X)), float32(y*p.s - float64(b.Min.Y))
	})
	z.Draw(p.img, b, image.NewUniform(c), image.Point{})
}

func (p *paint) round(x, y, w, h, r float64, c color.RGBA) {
	const k = 0.5523
	p.shape(x, y, x+w, y+h, c, func(z *vector.Rasterizer, f func(x, y float64) (float32, float32)) {
		q := r * (1 - k)
		curve := func(a, b, c, d, e, g float64) {
			ax, ay := f(a, b)
			bx, by := f(c, d)
			cx, cy := f(e, g)
			z.CubeTo(ax, ay, bx, by, cx, cy)
		}
		z.MoveTo(f(x+r, y))
		z.LineTo(f(x+w-r, y))
		curve(x+w-q, y, x+w, y+q, x+w, y+r)
		z.LineTo(f(x+w, y+h-r))
		curve(x+w, y+h-q, x+w-q, y+h, x+w-r, y+h)
		z.LineTo(f(x+r, y+h))
		curve(x+q, y+h, x, y+h-q, x, y+h-r)
		z.LineTo(f(x, y+r))
		curve(x, y+q, x+q, y, x+r, y)
		z.ClosePath()
	})
}

// box ist eine Karte mit Rand.
func (p *paint) box(x, y, w, h, r float64, fill, line color.RGBA, t float64) {
	p.round(x, y, w, h, r, line)
	p.round(x+t, y+t, w-2*t, h-2*t, r-t, fill)
}

func (p *paint) poly(c color.RGBA, pts ...[2]float64) {
	x0, y0, x1, y1 := pts[0][0], pts[0][1], pts[0][0], pts[0][1]
	for _, q := range pts {
		x0, y0, x1, y1 = math.Min(x0, q[0]), math.Min(y0, q[1]), math.Max(x1, q[0]), math.Max(y1, q[1])
	}
	p.shape(x0, y0, x1, y1, c, func(z *vector.Rasterizer, f func(x, y float64) (float32, float32)) {
		z.MoveTo(f(pts[0][0], pts[0][1]))
		for _, q := range pts[1:] {
			z.LineTo(f(q[0], q[1]))
		}
		z.ClosePath()
	})
}

func (p *paint) width(s, f string, size float64) float64 {
	return float64(font.MeasureString(face(f, size*p.s), s)) / 64 / p.s
}

// text: y ist die Grundlinie.
func (p *paint) text(x, y float64, s, f string, size float64, c color.RGBA) {
	d := font.Drawer{Dst: p.img, Src: image.NewUniform(c), Face: face(f, size*p.s), Dot: fixed.Point26_6{X: fixed.Int26_6(x * p.s * 64), Y: fixed.Int26_6(math.Round(y*p.s) * 64)}}
	d.DrawString(s)
}

// wrap bricht an Leerzeichen um, zu lange Pfade auch mitten im Wort.
func (p *paint) wrap(s, f string, size, w float64) []string {
	out, line := []string{}, ""
	for _, word := range strings.Fields(s) {
		try := strings.TrimSpace(line + " " + word)
		if p.width(try, f, size) <= w {
			line = try
			continue
		}
		if line != "" {
			out = append(out, line)
		}
		line = ""
		for _, r := range word {
			if p.width(line+string(r), f, size) > w && line != "" {
				out = append(out, line)
				line = ""
			}
			line += string(r)
		}
	}
	if line != "" {
		out = append(out, line)
	}
	return out
}

func (p *paint) gradient(y0, y1 float64, a, b color.RGBA) {
	r := p.img.Bounds()
	for y := int(y0 * p.s); y < int(math.Ceil(y1*p.s)) && y < r.Max.Y; y++ {
		if y >= 0 {
			draw.Draw(p.img, image.Rect(0, y, r.Max.X, y+1), image.NewUniform(mix(a, b, (float64(y)/p.s-y0)/(y1-y0))), image.Point{}, draw.Src)
		}
	}
}
