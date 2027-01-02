// Zeichnet das Symbol der App in allen Größen: go run ./icon <ordner>
package main

import (
	"fmt"
	"image"
	"image/color"
	"image/png"
	"math"
	"os"
	"path/filepath"

	"methodinjector/pen"

	"golang.org/x/image/vector"
)

// Sizes sind die Größen, die Windows für Taskleiste, Desktop und große Ansichten braucht.
var sizes = []int{16, 20, 24, 32, 40, 48, 64, 128, 256}

type rgb [3]float64

var (
	plate = rgb{0x6d, 0x33, 0x01} // das Orange vom Logo
	light = rgb{0xff, 0xb7, 0x7a}
	white = rgb{0xff, 0xff, 0xff}
	black = rgb{0, 0, 0}
)

func mix(a, b rgb, t float64) rgb {
	t = math.Max(0, math.Min(1, t))
	return rgb{a[0] + (b[0]-a[0])*t, a[1] + (b[1]-a[1])*t, a[2] + (b[2]-a[2])*t}
}

func main() {
	for _, n := range sizes {
		f, err := os.Create(filepath.Join(os.Args[1], fmt.Sprintf("icon%d.png", n)))
		if err != nil {
			panic(err)
		}
		if err := png.Encode(f, draw(n)); err != nil {
			panic(err)
		}
		f.Close()
	}
}

// draw: ein schräg geschliffenes Feld im Orange vom Logo. Groß steht der ganze Name darauf, klein nur ein m, das man noch lesen kann.
func draw(n int) image.Image {
	s := float64(n)
	corner, rim := .15, math.Max(.011, 1/s)
	img := image.NewNRGBA(image.Rect(0, 0, n, n))
	// Abstand zum Rand des Achtecks, innen größer als 0
	edge := func(x, y float64) float64 {
		dx, dy := .5-math.Abs(x-.5), .5-math.Abs(y-.5)
		return math.Min(math.Min(dx, dy), (dx+dy-corner)/math.Sqrt2)
	}
	const k = 6
	for y := 0; y < n; y++ {
		for x := 0; x < n; x++ {
			var c rgb
			a := 0.0
			for i := 0; i < k*k; i++ {
				u, v := (float64(x)+(float64(i%k)+.5)/k)/s, (float64(y)+(float64(i/k)+.5)/k)/s
				e := edge(u, v)
				if e <= 0 {
					continue
				}
				q := mix(mix(plate, white, .09), mix(plate, black, .1), v)
				if n >= 48 && u+v*.35 > .86 {
					q = mix(q, light, .07) // eine Fläche, auf die mehr Licht fällt
				}
				if e < rim {
					q = mix(mix(plate, light, .85), mix(plate, light, .3), (u+v)/2)
				}
				c, a = rgb{c[0] + q[0], c[1] + q[1], c[2] + q[2]}, a+1
			}
			if a > 0 {
				img.SetNRGBA(x, y, color.NRGBA{uint8(c[0]/a + .5), uint8(c[1]/a + .5), uint8(c[2]/a + .5), uint8(a/k/k*255 + .5)})
			}
		}
	}
	z := vector.NewRasterizer(n, n)
	if n >= 64 {
		pen.Method.Center(path{z}, s/2, s*.48, s*.78, 1)
	} else {
		pen.M.Center(path{z}, s/2, s/2, s*.66, 1)
	}
	z.Draw(img, img.Rect, image.NewUniform(color.NRGBA{9, 4, 0, 255}), image.Point{})
	return img
}

type path struct{ z *vector.Rasterizer }

func (p path) Move(x, y float64) { p.z.MoveTo(float32(x), float32(y)) }
func (p path) Line(x, y float64) { p.z.LineTo(float32(x), float32(y)) }
func (p path) Close()            { p.z.ClosePath() }
