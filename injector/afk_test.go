package main

import (
	"encoding/hex"
	"encoding/json"
	"fmt"
	"net/http"
	"os"
	"strings"
	"testing"
	"time"
)

func TestCrypto(t *testing.T) {
	// Beispiele von wiki.vg für den alten Beitritts-Hash
	if h := oldHash("jeb_", nil, nil); h != "-7c9d5b0044c130109a5d7b5fb5c317c02b4e28c1" {
		t.Fatal(h)
	}
	if h := oldHash("Notch", nil, nil); h != "4ed1f46bbe04bc756bcb17c0c7ce3e4632f06a48" {
		t.Fatal(h)
	}
	k, iv := []byte("0123456789abcdef"), []byte("fedcba9876543210")
	b := []byte("hallo welt, das ist ein langer text")
	c := append([]byte{}, b...)
	newCfb8(k, iv, false).run(c)
	newCfb8(k, iv, true).run(c)
	if string(b) != string(c) {
		t.Fatal("CFB8")
	}
	// So nennt ein Server ohne Kontoprüfung den Spieler Notch
	if hex.EncodeToString(offlineID("Notch")) != "b50ad385829d3141a2167e7d7539ba7f" {
		t.Fatal("UUID")
	}
}

func TestText(t *testing.T) {
	if s := flat(map[string]any{"translate": "chat.type.text", "with": []any{"A§c", map[string]any{"text": "x", "extra": []any{"y"}}}}); s != "<A> xy" {
		t.Fatal(s)
	}
}

// Gegen einen echten Server: AFKTEST=127.0.0.1:25565
func TestServer(t *testing.T) {
	to := os.Getenv("AFKTEST")
	if to == "" {
		t.Skip()
	}
	a := &afk{Server: to, Gap: 1, change: func() {}}
	c := newConf("AfkBot")
	c.Home, c.OnJoin, c.Sneak, c.Slot, c.Lock, c.Yaw, c.Use = "me ist zuhause", true, true, 3, true, 90, true
	if x := os.Getenv("AFKSELL"); x != "" {
		c.Sell, c.SellCmd, c.SellFull, c.SellOnly, c.SellSpeed = true, x, 10, "pumpkin, melon_slice", 20
		c.Use = false
	}
	var acc *account
	if os.Getenv("AFKAUTH") != "" { // Eigene Kontoprüfung: Client und Server müssen auf denselben Hash kommen
		acc = &account{Name: "AfkBot", Token: "x", ID: offlineID("echt"), until: time.Now().Add(time.Hour)}
		c.Login = "x"
		hash := ""
		web := http.NewServeMux()
		join := func(w http.ResponseWriter, r *http.Request) {
			t.Log("Beitritt über", r.URL.Path)
			var j map[string]string
			json.NewDecoder(r.Body).Decode(&j)
			hash = j["serverId"]
			w.WriteHeader(204)
		}
		web.HandleFunc("/session/minecraft/join", join)
		web.HandleFunc("/neu/join", join)
		web.HandleFunc("/session/minecraft/hasJoined", func(w http.ResponseWriter, r *http.Request) {
			t.Log("Hash gleich:", hash != "" && r.FormValue("serverId") == hash, hash)
			if r.FormValue("serverId") != hash {
				w.WriteHeader(204)
				return
			}
			fmt.Fprintf(w, `{"id":"%x","name":"AfkBot","properties":[],"profileActions":[]}`, acc.ID)
		})
		sessions = "http://" + os.Getenv("AFKAUTH")
		discovery = sessions + "/minecraft/client"
		web.HandleFunc("/minecraft/client", func(w http.ResponseWriter, r *http.Request) {
			fmt.Fprintf(w, `{"environment":"test","product":"minecraft","discovery":{"product":"minecraft","session":{"endpoints":{"join":{"uri":"%[1]s/neu/join"},"verify":{"uri":"%[1]s/session/minecraft/hasJoined"}}}}}`, sessions)
		})
		go http.ListenAndServe(os.Getenv("AFKAUTH"), web)
	}
	b := a.add(c, acc)
	b.start(0)
	time.Sleep(19 * time.Second)
	b.chat("hallo vom bot")
	time.Sleep(11 * time.Second)
	b.mu.Lock()
	t.Log(b.v.name, b.state, b.x, b.yaw, "Leben", b.health, "fall", b.fall, "Alarm:", b.alert, "verkauft", b.sold, "Inventar", b.inv)
	t.Log("\n" + strings.Join(b.log, "\n"))
	ok := b.good
	b.mu.Unlock()
	a.stopAll()
	if !ok {
		t.Fatal("nicht im Spiel")
	}
}

// Zwei Konten, eins wird zwischendurch gekickt: AFKLANG=127.0.0.1:25565
func TestLang(t *testing.T) {
	to := os.Getenv("AFKLANG")
	if to == "" {
		t.Skip()
	}
	a := &afk{Server: to, Gap: 3, change: func() {}}
	for _, n := range []string{"AfkBot", "AfkZwei"} {
		c := newConf(n)
		c.Use, c.Sneak, c.Home, c.Every = true, true, "/me heim", 1
		a.add(c, nil)
	}
	a.startAll()
	time.Sleep(75 * time.Second)
	for _, b := range a.list() {
		l := b.look()
		t.Log(l.name, l.state, l.x, l.alert, "\n"+strings.Join(l.log, "\n"))
		if !l.good {
			t.Error("nicht im Spiel")
		}
	}
	a.stopAll()
	time.Sleep(300 * time.Millisecond)
	for _, b := range a.list() {
		if l := b.look(); l.on || l.state != "Aus" {
			t.Error("Stoppen ging nicht", l.state)
		}
	}
}
