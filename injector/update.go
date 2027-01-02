package main

import (
	"context"
	"crypto/sha256"
	"encoding/hex"
	"encoding/json"
	"errors"
	"io"
	"net/http"
	"os"
	"path/filepath"
	"strconv"
	"strings"
	"time"
)

// Beides setzt build.sh. Ohne Version sucht die App nicht nach Updates.
var (
	version = ""
	feed    = "https://raw.githubusercontent.com/Ididity/allah-client/main/dist/"
)

const page = "https://github.com/Ididity/allah-client"

// So oft wird nach einer neuen Version geschaut, und so lange gewartet, wenn das Laden nicht klappte.
const (
	poll  = 30 * time.Second
	retry = 3 * time.Minute
)

type fassung struct {
	Version string `json:"version"`
	Sha256  string `json:"sha256"`
}

// newer: ist a eine höhere Version als b? Unlesbares zählt nie als neuer.
func newer(a, b string) bool {
	x, y := strings.Split(a, "."), strings.Split(b, ".")
	for i := 0; i < max(len(x), len(y)); i++ {
		var n, m int
		var err error
		if i < len(x) {
			if n, err = strconv.Atoi(x[i]); err != nil || n < 0 {
				return false
			}
		}
		if i < len(y) {
			if m, err = strconv.Atoi(y[i]); err != nil {
				return false
			}
		}
		if n != m {
			for _, s := range x[i:] {
				if _, err := strconv.Atoi(s); err != nil {
					return false
				}
			}
			return n > m
		}
	}
	return false
}

func fetch(name string, limit int64, wait time.Duration) ([]byte, error) {
	ctx, stop := context.WithTimeout(context.Background(), wait)
	defer stop()
	q, err := http.NewRequestWithContext(ctx, "GET", feed+name, nil)
	if err != nil {
		return nil, err
	}
	q.Header.Set("User-Agent", "MethodClient")
	r, err := http.DefaultClient.Do(q)
	if err != nil {
		return nil, err
	}
	defer r.Body.Close()
	if r.StatusCode != 200 {
		return nil, errors.New(r.Status)
	}
	b, err := io.ReadAll(io.LimitReader(r.Body, limit+1))
	if err == nil && int64(len(b)) > limit {
		err = errors.New("zu groß")
	}
	return b, err
}

// latest liefert die neuere Version, oder leer, wenn diese hier aktuell ist.
func latest() (fassung, error) {
	var n fassung
	b, err := fetch("method.json", 4096, 20*time.Second)
	if err == nil {
		err = json.Unmarshal(b, &n)
	}
	if err != nil || !newer(n.Version, version) {
		return fassung{}, err
	}
	return n, nil
}

// load holt das neue Programm und nimmt es nur, wenn die Prüfsumme genau stimmt.
func download(n fassung) ([]byte, error) {
	b, err := fetch("MethodInjector.exe", 200<<20, 10*time.Minute)
	if err != nil {
		return nil, err
	}
	if s := sha256.Sum256(b); hex.EncodeToString(s[:]) != strings.ToLower(n.Sha256) {
		return nil, errors.New("Prüfsumme falsch")
	}
	return b, nil
}

// swap tauscht ein Programm aus, auch wenn es gerade läuft: Windows erlaubt dann nur das Umbenennen.
func swap(to string, b []byte) error {
	tmp, old := to+".neu", to+".alt"
	defer os.Remove(tmp)
	if err := os.WriteFile(tmp, b, 0o755); err != nil {
		return err
	}
	os.Remove(old)
	if err := os.Rename(to, old); err != nil {
		return err
	}
	if err := os.Rename(tmp, to); err != nil {
		os.Rename(old, to)
		return err
	}
	os.Remove(old) // geht erst nach dem Neustart, wenn es noch läuft
	return nil
}

// sweep räumt nach einem Update das alte Programm weg.
func sweep(to string) {
	for i := 0; i < 20; i++ {
		if err := os.Remove(to + ".alt"); err == nil || os.IsNotExist(err) {
			return
		}
		time.Sleep(500 * time.Millisecond)
	}
}

// free: Ein Neustart stört gerade niemanden.
func (v *view) free() bool {
	for _, b := range v.afk.all.list() {
		b.mu.Lock()
		on := b.on
		b.mu.Unlock()
		if on {
			return false
		}
	}
	v.mu.Lock()
	defer v.mu.Unlock()
	return !v.busy && len(v.work) == 0 && v.afk.cancel == nil && v.editing() == nil
}

func (v *view) news(text string, ready, bad bool) {
	v.mu.Lock()
	v.upText, v.upReady, v.upBad = text, ready, bad
	v.mu.Unlock()
	v.changed()
}

// updates schaut beim Start und danach alle 30 Sekunden nach. Von selbst startet die App nur direkt nach dem Öffnen neu.
func (v *view) updates(self string, also []string, restart func() error) {
	sweep(self)
	for first := true; ; first = false {
		if n, err := latest(); err == nil && n.Version != "" {
			v.news("Version "+n.Version+" wird geladen …", false, false)
			b, err := download(n)
			if err != nil {
				// Zum Beispiel kein Netz mehr, oder GitHub hat die Dateien gerade erst bekommen
				v.news("", false, false)
				// Nicht alle 30 Sekunden das ganze Programm neu laden
				time.Sleep(retry)
			} else if err = swap(self, b); err != nil {
				v.news("Version "+n.Version+" ist da, ließ sich hier aber nicht ablegen. Lade sie von Hand.", false, true)
				return
			} else {
				for _, p := range also {
					if _, err := os.Stat(p); err == nil && !same(p, self) {
						swap(p, b)
					}
				}
				if first && v.free() && restart() == nil {
					return
				}
				v.news("Version "+n.Version+" ist geladen und gilt ab dem nächsten Start.", true, false)
				return
			}
		}
		time.Sleep(poll)
	}
}

func same(a, b string) bool {
	x, e := os.Stat(a)
	y, f := os.Stat(b)
	return e == nil && f == nil && os.SameFile(x, y) || filepath.Clean(a) == filepath.Clean(b)
}
