// Package pen zeichnet die Handschrift vom Logo: Striche wie mit einem Stift gezogen, überall ein wenig anders dick. Dieselben Punkte wie render/Pen im Client.
package pen

import (
	"math"
	"strconv"
	"strings"
)

const (
	thick = 0.118 // wie dick der Stift ist, gemessen an der Höhe der kleinen Buchstaben
	gap   = 0.155
	lift  = 0.28 // zwischen zwei Strichen hebt der Stift kurz ab: so viel Weg zählt das
)

// Path bekommt geschlossene Flächen, alle gleich herum. Zusammen ergeben sie die Schrift.
type Path interface {
	Move(x, y float64)
	Line(x, y float64)
	Close()
}

type point struct{ x, y, w, way float64 }

type stroke struct {
	p    []point
	from float64
}

// Word ist ein fertiges Wort. Die kleinen Buchstaben gehen von y = 0 bis y = 1, Top ist die Oberkante der hohen.
type Word struct {
	strokes         []stroke
	Width, Top, way float64
}

var (
	letters = map[rune]struct {
		width float64
		s     string
	}{
		'm': {.5, "0.035,-0.05,0.8 0.03,0.3,1 0.02,0.7,1.02 0,1.02,0.85 | 0.03,0.36,0.7 0.09,0.12,0.95 0.17,0.02,1.05 0.235,0.14,1 0.245,0.5,1 0.235,0.9,0.9 0.24,1,0.75 | 0.24,0.34,0.7 0.3,0.1,0.95 0.385,0.03,1.05 0.455,0.16,1 0.47,0.55,1 0.47,0.86,0.95 0.5,1.03,0.7"},
		'e': {.37, "0.05,0.56,0.75 0.17,0.53,0.9 0.3,0.43,1 0.335,0.22,1 0.235,0.03,1.05 0.105,0.08,1 0.02,0.32,1.02 0,0.62,1.05 0.06,0.92,1.05 0.17,1.01,1 0.29,0.93,0.9 0.37,0.78,0.65"},
		't': {.3, "0.155,-0.34,0.75 0.15,0,1 0.135,0.5,1.05 0.135,0.84,1 0.19,1,0.95 0.29,0.95,0.65 | -0.02,0.13,0.7 0.12,0.1,0.95 0.34,0.02,0.72"},
		'h': {.36, "0.045,-0.56,0.75 0.035,0,1 0.02,0.55,1.05 0,1.02,0.85 | 0.025,0.44,0.7 0.085,0.16,0.95 0.19,0.03,1.05 0.285,0.14,1 0.31,0.5,1 0.315,0.86,0.95 0.36,1.02,0.68"},
		'o': {.37, "0.21,0.02,0.85 0.09,0.07,1 0,0.38,1.05 0.02,0.76,1.05 0.14,1.01,1 0.28,0.92,1 0.365,0.58,1.02 0.335,0.2,1 0.22,0.01,0.95 0.12,0.045,0.7"},
		'd': {.4, "0.315,0.2,0.72 0.22,0.03,0.95 0.1,0.09,1 0,0.44,1.05 0.03,0.84,1.05 0.14,1.01,1 0.26,0.86,0.95 0.335,0.52,0.72 | 0.375,-0.6,0.75 0.36,0,1 0.345,0.55,1.05 0.355,0.88,1 0.41,1.02,0.68"},
		'1': {1.02, "0.1,-0.06,1.1 0.09,0.3,1.35 0.06,0.7,1.4 0.02,1,1.2 | 0.09,0.42,0.9 0.19,0.14,1.25 0.34,0.02,1.4 0.47,0.16,1.35 0.5,0.55,1.35 0.47,0.99,1.15 | 0.5,0.42,0.9 0.6,0.14,1.25 0.76,0.02,1.4 0.9,0.17,1.35 0.935,0.55,1.35 0.94,0.86,1.25 1.02,1.01,0.95"},
	}
	// Method ist der Name in ganzer Länge, M ein einzelnes kräftiges m für alles, was klein ist.
	Method, M = word("method"), word("1")
)

func word(s string) *Word {
	w := &Word{}
	x, top := 0.0, 0.0
	for _, r := range s {
		l := letters[r]
		for _, part := range strings.Split(l.s, " | ") {
			k := round(part, x, w.way)
			w.strokes = append(w.strokes, k)
			w.way += k.p[len(k.p)-1].way + lift
			for _, q := range k.p {
				top = math.Min(top, q.y)
			}
		}
		x += l.width + gap
	}
	w.Width, w.Top = x-gap, top-thick/2
	return w
}

// round macht aus den Stützpunkten eine weiche Linie.
func round(s string, left, from float64) stroke {
	var p [][3]float64
	for _, q := range strings.Fields(s) {
		var v [3]float64
		for i, n := range strings.Split(q, ",") {
			v[i], _ = strconv.ParseFloat(n, 64)
		}
		p = append(p, v)
	}
	const fine = 9
	out := stroke{from: from}
	for i := 0; i <= (len(p)-1)*fine; i++ {
		k := min(i/fine, len(p)-2)
		t := float64(i-k*fine) / fine
		a, b, c, e := p[max(0, k-1)], p[k], p[k+1], p[min(len(p)-1, k+2)]
		var o [3]float64
		for j := range o {
			o[j] = .5 * (2*b[j] + (c[j]-a[j])*t + (2*a[j]-5*b[j]+4*c[j]-e[j])*t*t + (3*b[j]-a[j]-3*c[j]+e[j])*t*t*t)
		}
		q := point{x: o[0] + left, y: o[1], w: o[2] * thick}
		if i > 0 {
			l := out.p[i-1]
			q.way = l.way + math.Hypot(q.x-l.x, q.y-l.y)
		}
		out.p = append(out.p, q)
	}
	return out
}

// Draw: k ist die Höhe eines kleinen Buchstabens, done 0 bis 1, wie weit schon geschrieben ist.
func (w *Word) Draw(z Path, x, y, k, done float64) {
	reach := done * w.way
	if done >= 1 {
		reach = math.Inf(1)
	}
	for _, s := range w.strokes {
		left := reach - s.from
		if left <= 0 {
			return
		}
		p := append([]point{}, s.p...)
		for i := range p {
			if p[i].way > left {
				a, b := p[i-1], p[i]
				t := (left - a.way) / math.Max(1e-5, b.way-a.way)
				p[i] = point{a.x + (b.x-a.x)*t, a.y + (b.y-a.y)*t, a.w + (b.w-a.w)*t, left}
				p = p[:i+1]
				break
			}
		}
		for i, q := range p {
			cx, cy, r := x+q.x*k, y+q.y*k, q.w*k/2
			const n = 14
			for j := 0; j < n; j++ {
				sin, cos := math.Sincos(float64(j) * 2 * math.Pi / n)
				if j == 0 {
					z.Move(cx+r*cos, cy+r*sin)
				} else {
					z.Line(cx+r*cos, cy+r*sin)
				}
			}
			z.Close()
			if i == 0 {
				continue
			}
			l := p[i-1]
			dx, dy := q.x-l.x, q.y-l.y
			d := math.Hypot(dx, dy)
			if d < 1e-7 {
				continue
			}
			nx, ny := -dy/d, dx/d
			lx, ly, lr := x+l.x*k, y+l.y*k, l.w*k/2
			z.Move(lx-nx*lr, ly-ny*lr)
			z.Line(cx-nx*r, cy-ny*r)
			z.Line(cx+nx*r, cy+ny*r)
			z.Line(lx+nx*lr, ly+ny*lr)
			z.Close()
		}
	}
}

// Center setzt das Wort mittig um cx und cy, so breit wie angegeben.
func (w *Word) Center(z Path, cx, cy, wide, done float64) {
	k := wide / w.Width
	w.Draw(z, cx-wide/2, cy-(1+w.Top)/2*k, k, done)
}
