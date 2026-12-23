package main

import (
	"crypto/sha256"
	"encoding/hex"
	"fmt"
	"net/http"
	"net/http/httptest"
	"os"
	"path/filepath"
	"testing"
	"time"
)

func TestNewer(t *testing.T) {
	for _, x := range []struct {
		a, b string
		want bool
	}{{"1.9.4", "1.9.3", true}, {"1.10.0", "1.9.9", true}, {"2", "1.9.9", true}, {"1.9.3", "1.9.3", false}, {"1.9.2", "1.9.3", false}, {"1.9", "1.9.0", false}, {"", "1.9.3", false}, {"2.x", "1.9.3", false}, {"9.x", "1.9.3", false}, {"1.9.3.1", "1.9.3", true}} {
		if newer(x.a, x.b) != x.want {
			t.Error(x)
		}
	}
}

func TestUpdate(t *testing.T) {
	t.Setenv("XDG_CONFIG_HOME", t.TempDir())
	body, sum := []byte("neues Programm"), ""
	s := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if r.URL.Path == "/version.json" {
			fmt.Fprintf(w, `{"version":"1.9.9","sha256":"%s"}`, sum)
			return
		}
		w.Write(body)
	}))
	defer s.Close()
	f, o := feed, version
	defer func() { feed, version = f, o }()
	feed, version = s.URL+"/", "1.9.3"
	run := func(good, busy bool) (string, string, *view, bool) {
		h := sha256.Sum256(body)
		if sum = hex.EncodeToString(h[:]); !good {
			sum = "00"
		}
		d := t.TempDir()
		self, home := filepath.Join(d, "a.exe"), filepath.Join(d, "b.exe")
		os.WriteFile(self, []byte("alt"), 0o755)
		os.WriteFile(home, []byte("alt"), 0o755)
		v := newView(&App{games: map[int]*Game{}}, func() {})
		if busy {
			v.work[1] = "läuft"
		}
		again := make(chan bool, 1)
		go v.updates(self, []string{home, filepath.Join(d, "fehlt.exe")}, func() error { again <- true; return nil })
		started := false
		select {
		case started = <-again:
		case <-time.After(700 * time.Millisecond):
		}
		x, _ := os.ReadFile(self)
		y, _ := os.ReadFile(home)
		if l, _ := os.ReadDir(d); len(l) != 2 {
			t.Error("Reste", l)
		}
		return string(x), string(y), v, started
	}
	if x, y, _, r := run(true, false); x != string(body) || y != x || !r {
		t.Error("normal", x, y, r)
	}
	if x, _, v, r := run(true, true); x != string(body) || r || !v.upReady {
		t.Error("beschäftigt", x, r, v.upReady)
	}
	if x, y, v, r := run(false, false); x != "alt" || y != "alt" || r || v.upText != "" {
		t.Error("falsche Prüfsumme", x, y, r)
	}
	version = "1.9.9"
	if x, _, _, r := run(true, false); x != "alt" || r {
		t.Error("schon aktuell", x, r)
	}
}
