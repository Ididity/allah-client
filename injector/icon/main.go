// Zeichnet das Symbol der App: go run ./icon <ziel.png>
package main

import (
	"image"
	"image/color"
	"image/png"
	"math"
	"os"
)

func main() {
	const n, k = 256, 4
	img := image.NewRGBA(image.Rect(0, 0, n, n))
	for y := 0; y < n; y++ {
		for x := 0; x < n; x++ {
			var r, g, b, a float64
			for i := 0; i < k*k; i++ {
				c, ok := at((float64(x)+(float64(i%k)+.5)/k)/n, (float64(y)+(float64(i/k)+.5)/k)/n)
				if ok {
					r, g, b, a = r+c[0], g+c[1], b+c[2], a+1
				}
			}
			if a > 0 {
				img.Set(x, y, color.NRGBA{uint8(r / a), uint8(g / a), uint8(b / a), uint8(a / k / k * 255)})
			}
		}
	}
	f, err := os.Create(os.Args[1])
	if err != nil {
		panic(err)
	}
	defer f.Close()
	png.Encode(f, img)
}

func at(x, y float64) ([3]float64, bool) {
	const r = .21
	dx, dy := math.Max(0, math.Abs(x-.5)-.5+r), math.Max(0, math.Abs(y-.5)-.5+r)
	if dx*dx+dy*dy > r*r {
		return [3]float64{}, false
	}
	mix := func(a, b [3]float64, t float64) [3]float64 {
		return [3]float64{a[0] + (b[0]-a[0])*t, a[1] + (b[1]-a[1])*t, a[2] + (b[2]-a[2])*t}
	}
	switch {
	case y > .84-.05*math.Sin(x*5.2+.4):
		return [3]float64{0x3a, 0x20, 0x10}, true
	case y > .70-.07*math.Sin(x*5.8+3.2):
		return [3]float64{0x8a, 0x4c, 0x22}, true
	case math.Hypot(x-.5, y-.42) < .235:
		return [3]float64{0xff, 0xe0, 0xa0}, true
	}
	return mix([3]float64{0x6e, 0x30, 0x18}, [3]float64{0xe8, 0x96, 0x48}, y/.75), true
}
