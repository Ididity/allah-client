package main

import (
	"embed"
	"image"
	"image/color"
	"image/draw"
	"math"
	"strings"

	"methodinjector/pen"

	"golang.org/x/image/font"
	"golang.org/x/image/font/opentype"
	"golang.org/x/image/math/fixed"
	"golang.org/x/image/vector"
)

//go:embed font/*.ttf
var fonts embed.FS

// Die Farben, mit denen gerade gezeichnet wird. look füllt sie.
var (
	cBg, cCard, cLine, cGold, cText, cDim, cBad, cGood color.RGBA
	cField                                             color.RGBA // Knöpfe und Schalter
	cEdge                                              color.RGBA // Textfelder
	cInk                                               color.RGBA // Schrift auf cMain
	cHead                                              color.RGBA
	cMain, cOver                                       color.RGBA // der wichtigste Knopf, und wenn die Maus darauf ist

	now = skin{kind: -1}
)

func init() { look(skin{kind: method, tint: orange}) }

// look stellt auf das Aussehen um, das der Client gerade hat. Läuft nur im Fenster-Faden.
func look(s skin) {
	if s == now {
		return
	}
	now = s
	c := s.colours()
	for i, p := range []*color.RGBA{&cBg, &cCard, &cLine, &cGold, &cText, &cDim, &cBad, &cGood, &cField, &cEdge, &cInk, &cHead, &cMain, &cOver} {
		*p = c[i]
	}
}

type cut struct {
	name string
	size float64
}

// Die Schriften der anderen Stile. Sie laufen breiter oder schmaler, deshalb nicht ganz gleich groß.
var fontsOf = map[int]map[string]cut{
	method: {"messiri_bold": {"chakra_bold", .9}, "tajawal_bold": {"barlow_semibold", 1.02}, "tajawal_medium": {"barlow_medium", 1}},
	cyber:  {"messiri_bold": {"oxanium_bold", .86}, "tajawal_bold": {"oxanium_semibold", .88}, "tajawal_medium": {"oxanium_medium", .88}},
}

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
	if q, ok := fontsOf[now.kind][name]; ok {
		name, px = q.name, px*q.size
	}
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
	p.fill(x0, y0, x1, y1, image.NewUniform(c), path)
}

func (p *paint) fill(x0, y0, x1, y1 float64, src image.Image, path func(z *vector.Rasterizer, f func(x, y float64) (float32, float32))) {
	b := image.Rect(int(math.Floor(x0*p.s)), int(math.Floor(y0*p.s)), int(math.Ceil(x1*p.s)), int(math.Ceil(y1*p.s)))
	if b = b.Intersect(p.img.Bounds()); b.Empty() {
		return
	}
	z := vector.NewRasterizer(b.Dx(), b.Dy())
	path(z, func(x, y float64) (float32, float32) {
		return float32(x*p.s - float64(b.Min.X)), float32(y*p.s - float64(b.Min.Y))
	})
	z.Draw(p.img, b, src, b.Min)
}

func (p *paint) round(x, y, w, h, r float64, c color.RGBA) {
	const k = 0.5523
	if now.kind == method && r >= 3 && !(w == h && r >= w/2) {
		// Im Stil Method sind alle Ecken schräg geschliffen, nur Kreise bleiben rund
		q := r * .62
		p.poly(c, [2]float64{x + q, y}, [2]float64{x + w - q, y}, [2]float64{x + w, y + q}, [2]float64{x + w, y + h - q},
			[2]float64{x + w - q, y + h}, [2]float64{x + q, y + h}, [2]float64{x, y + h - q}, [2]float64{x, y + q})
		return
	}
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

// fall ist ein Verlauf von oben nach unten, in Bildpunkten.
type fall struct {
	a, b   color.RGBA
	y0, y1 float64
}

func (f fall) ColorModel() color.Model { return color.RGBAModel }
func (f fall) Bounds() image.Rectangle { return image.Rect(-1e6, -1e6, 1e6, 1e6) }
func (f fall) At(_, y int) color.Color { return mix(f.a, f.b, (float64(y)-f.y0)/(f.y1-f.y0)) }

// fade macht eine Farbe durchsichtig.
func fade(c color.RGBA, a float64) color.RGBA {
	f := func(v uint8) uint8 { return uint8(float64(v)*a + .5) }
	return color.RGBA{f(c.R), f(c.G), f(c.B), uint8(a*255 + .5)}
}

// orb ist ein weiches Licht, in der Mitte mit der Stärke a und zum Rand hin immer schwächer.
func (p *paint) orb(x, y, r float64, c color.RGBA, a float64) {
	b := image.Rect(int((x-r)*p.s), int((y-r)*p.s), int((x+r)*p.s)+1, int((y+r)*p.s)+1).Intersect(p.img.Bounds())
	for py := b.Min.Y; py < b.Max.Y; py++ {
		for px := b.Min.X; px < b.Max.X; px++ {
			d := 1 - math.Hypot((float64(px)+.5)/p.s-x, (float64(py)+.5)/p.s-y)/r
			if d <= 0 {
				continue
			}
			p.img.SetRGBA(px, py, mix(p.img.RGBAAt(px, py), c, a*d*d*(3-2*d)))
		}
	}
}

func (p *paint) poly(c color.RGBA, pts ...[2]float64) { p.polyOf(image.NewUniform(c), pts...) }

// polyV: oben die eine Farbe, unten die andere.
func (p *paint) polyV(a, b color.RGBA, pts ...[2]float64) {
	lo, hi := pts[0][1], pts[0][1]
	for _, q := range pts {
		lo, hi = math.Min(lo, q[1]), math.Max(hi, q[1])
	}
	p.polyOf(fall{a, b, lo * p.s, hi * p.s}, pts...)
}

func (p *paint) polyOf(src image.Image, pts ...[2]float64) {
	x0, y0, x1, y1 := pts[0][0], pts[0][1], pts[0][0], pts[0][1]
	for _, q := range pts {
		x0, y0, x1, y1 = math.Min(x0, q[0]), math.Min(y0, q[1]), math.Max(x1, q[0]), math.Max(y1, q[1])
	}
	p.fill(x0, y0, x1, y1, src, func(z *vector.Rasterizer, f func(x, y float64) (float32, float32)) {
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

// nib gibt dem Stift vom Logo die Fläche, auf der er schreibt.
type nib struct {
	z *vector.Rasterizer
	f func(x, y float64) (float32, float32)
}

func (n nib) Move(x, y float64) { n.z.MoveTo(n.f(x, y)) }
func (n nib) Line(x, y float64) { n.z.LineTo(n.f(x, y)) }
func (n nib) Close()            { n.z.ClosePath() }

// write schreibt ein Wort in der Handschrift vom Logo, mittig um cx und cy. done 0 bis 1: wie weit schon.
func (p *paint) write(w *pen.Word, cx, cy, wide float64, c color.RGBA, done float64) {
	p.shape(cx-wide*.6, cy-wide*.7, cx+wide*.6, cy+wide*.7, c, func(z *vector.Rasterizer, f func(x, y float64) (float32, float32)) {
		w.Center(nib{z, f}, cx, cy, wide, done)
	})
}
