package main

import (
	"context"
	"embed"
	"encoding/json"
	"errors"
	"fmt"
	"math"
	"math/rand"
	"os"
	"path/filepath"
	"strings"
	"sync"
	"time"
)

//go:embed afk/*.txt
var itemFiles embed.FS

var itemNames [4][]string

func itemName(i, id int) string {
	if id >= 0 && id < len(itemNames[i]) {
		return itemNames[i][id]
	}
	return "?"
}

func init() {
	for i := range itemNames {
		b, _ := itemFiles.ReadFile(fmt.Sprintf("afk/items%d.txt", i))
		itemNames[i] = strings.Split(string(b), "\n")
	}
}

// afkConf sind die Einstellungen eines Kontos.
type afkConf struct {
	Name   string `json:"name"`
	Login  string `json:"login,omitempty"` // verschlüsselter Schlüssel von Microsoft, leer: ohne Konto
	Server string `json:"server"`

	Sub     string `json:"sub"`  // Befehl für den Unterserver
	Home    string `json:"home"` // Befehl nach Hause
	OnJoin  bool   `json:"onJoin"`
	Every   int    `json:"every"` // Minuten, 0: nie wieder
	Rejoin  bool   `json:"rejoin"`
	Respawn bool   `json:"respawn"`
	Alert   bool   `json:"alert"`

	Lock  bool `json:"lock"`
	Yaw   int  `json:"yaw"`
	Pitch int  `json:"pitch"`
	Use   bool `json:"use"`
	Sneak bool `json:"sneak"`
	Slot  int  `json:"slot"`

	Sell       bool   `json:"sell"`
	SellCmd    string `json:"sellCmd"`
	SellFull   int    `json:"sellFull"`   // Prozent voll
	SellButton int    `json:"sellButton"` // 0: Menü schließen, sonst Feld im Menü
	SellSpeed  int    `json:"sellSpeed"`  // Klicks pro Sekunde
	SellOnly   string `json:"sellOnly"`
	KeepBar    bool   `json:"keepBar"`
}

func newConf(name string) *afkConf {
	return &afkConf{Name: name, Rejoin: true, Respawn: true, Alert: true, Slot: 1, SellCmd: "/sell", SellFull: 50, SellSpeed: 8, KeepBar: true}
}

type bot struct {
	mu   sync.Mutex
	move sync.Mutex // vor mu nehmen
	conf *afkConf
	all  *afk
	acc  *account

	on     bool
	stop   context.CancelFunc
	state  string
	bad    bool
	good   bool
	alert  string
	log    []string
	sold   int
	since  time.Time
	health float64
	food   int
	x      [3]float64

	c         *mcConn
	v         mcVer
	play      bool
	placed    bool
	yaw, pit  float32
	home      [3]float64 // Platz zum Vergleichen
	hasHome   bool
	moveOK    time.Time // bis dahin ist ein Ortswechsel gewollt
	seen      int       // unterschriebene Nachrichten, die noch zu bestätigen sind
	seq       int
	inv       [36]int // Hotbar 0-8, Rucksack 9-35: -1 unbekannt, 0 leer, sonst Nummer+1
	menu      int
	menuSize  int
	menuItem  []int
	menuState int
	todo      chan string
	sellNow   bool
	cookies   map[string][]byte
	moveTo    string
	fall      float64
	fine      bool
}

type afk struct {
	mu     sync.Mutex
	file   string
	Bots   []*bot
	Server string
	Gap    int
	change func()
	ring   func() // Ton und Blinken bei Alarm
}

type afkFile struct {
	Server   string     `json:"server"`
	Gap      int        `json:"gap"`
	Accounts []*afkConf `json:"accounts"`
}

func openAfk(change func()) *afk {
	a := &afk{Gap: 5, change: change}
	if d, err := os.UserConfigDir(); err == nil {
		a.file = filepath.Join(d, "MethodClient", "afk.json")
		// Konten aus der Zeit, als der Client noch anders hieß
		if b, err := os.ReadFile(filepath.Join(d, "AllahClient", "afk.json")); err == nil && !exists(a.file) && os.MkdirAll(filepath.Dir(a.file), 0o700) == nil {
			write(a.file, b)
		}
	}
	a.load()
	return a
}

func (a *afk) load() {
	b, err := os.ReadFile(a.file)
	var f afkFile
	if err != nil || json.Unmarshal(b, &f) != nil {
		return
	}
	a.Server, a.Gap = f.Server, max(1, f.Gap)
	for _, c := range f.Accounts {
		if c != nil {
			a.Bots = append(a.Bots, &bot{conf: c, all: a})
		}
	}
}

func (a *afk) save() {
	if a.file == "" {
		return
	}
	a.mu.Lock()
	defer a.mu.Unlock()
	f := afkFile{a.Server, a.Gap, []*afkConf{}}
	for _, b := range a.Bots {
		b.mu.Lock()
		c := *b.conf
		b.mu.Unlock()
		f.Accounts = append(f.Accounts, &c)
	}
	d, _ := json.MarshalIndent(f, "", " ")
	os.MkdirAll(filepath.Dir(a.file), 0o700)
	if os.WriteFile(a.file+".neu", d, 0o600) == nil {
		os.Rename(a.file+".neu", a.file)
	}
}

func (a *afk) add(c *afkConf, acc *account) *bot {
	b := &bot{conf: c, all: a, acc: acc}
	a.mu.Lock()
	a.Bots = append(a.Bots, b)
	a.mu.Unlock()
	a.save()
	return b
}

func (a *afk) remove(b *bot) {
	b.halt()
	a.mu.Lock()
	for i, x := range a.Bots {
		if x == b {
			a.Bots = append(append([]*bot{}, a.Bots[:i]...), a.Bots[i+1:]...)
			break
		}
	}
	a.mu.Unlock()
	a.save()
}

func (a *afk) list() []*bot {
	a.mu.Lock()
	defer a.mu.Unlock()
	return append([]*bot{}, a.Bots...)
}

func (a *afk) startAll() {
	n := 0
	for _, b := range a.list() {
		if b.start(time.Duration(n*a.gap()) * time.Second) {
			n++
		}
	}
}

func (a *afk) stopAll() {
	for _, b := range a.list() {
		b.halt()
	}
}

func (b *bot) say(format string, v ...any) {
	b.mu.Lock()
	b.log = append(b.log, time.Now().Format("15:04 ")+fmt.Sprintf(format, v...))
	if len(b.log) > 200 {
		b.log = b.log[len(b.log)-200:]
	}
	b.mu.Unlock()
	b.all.change()
}

func (b *bot) status(s string, good, bad bool) {
	b.mu.Lock()
	b.state, b.good, b.bad = s, good, bad
	b.mu.Unlock()
	b.all.change()
}

func (b *bot) start(wait time.Duration) bool {
	b.mu.Lock()
	if b.on {
		b.mu.Unlock()
		return false
	}
	ctx, stop := context.WithCancel(context.Background())
	b.on, b.stop, b.alert, b.hasHome = true, stop, "", false
	b.mu.Unlock()
	b.status("Startet gleich …", false, false)
	go b.run(ctx, wait)
	return true
}

func (b *bot) halt() {
	b.mu.Lock()
	on, stop, c := b.on, b.stop, b.c
	b.on = false
	b.mu.Unlock()
	if on {
		stop()
		if c != nil {
			c.c.Close()
		}
		b.status("Aus", false, false)
	}
}

// chat schickt eine Nachricht oder einen Befehl.
func (b *bot) chat(s string) error {
	s = strings.TrimSpace(clean(s))
	if s == "" {
		return nil
	}
	b.mu.Lock()
	c, v, ok, seen := b.c, b.v, b.play, b.seen
	if ok && !strings.HasPrefix(s, "/") {
		b.seen = 0
	}
	b.mu.Unlock()
	if !ok {
		return errors.New("Nicht verbunden")
	}
	if strings.HasPrefix(s, "/") {
		b.mu.Lock()
		b.moveOK = time.Now().Add(30 * time.Second)
		b.mu.Unlock()
		return c.send(ids["s.chat_command"][v.i], (&out{}).str(s[1:]))
	}
	if r := []rune(s); len(r) > 256 {
		s = string(r[:256])
	}
	w := (&out{}).str(s).i64(time.Now().UnixMilli()).i64(rand.Int63()).flag(false).vi(seen).raw([]byte{0, 0, 0}).u8(0)
	return c.send(ids["s.chat"][v.i], w)
}

func cmd(s string) string {
	if s = strings.TrimSpace(s); s != "" && s[0] != '/' {
		s = "/" + s
	}
	return s
}

func (b *bot) run(ctx context.Context, wait time.Duration) {
	fails := 0
	sleep := func(d time.Duration) bool {
		select {
		case <-ctx.Done():
			return false
		case <-time.After(d):
			return true
		}
	}
	if !sleep(wait) {
		return
	}
	for ctx.Err() == nil {
		b.status("Verbindet …", false, false)
		begin := time.Now()
		err := b.once(ctx)
		b.mu.Lock()
		b.play, b.placed, b.c = false, false, nil
		again, hop := b.conf.Rejoin, b.moveTo
		b.mu.Unlock()
		if ctx.Err() != nil {
			return
		}
		if hop != "" {
			continue
		}
		why := "Verbindung verloren"
		var k kicked
		if errors.As(err, &k) {
			why = k.why
		} else if err != nil && err.Error() != "" && !strings.Contains(err.Error(), "tcp") && !strings.Contains(err.Error(), "EOF") {
			why = err.Error()
		}
		b.say("Getrennt: %s", why)
		low := strings.ToLower(why)
		if errors.Is(err, errLogin) || strings.Contains(why, "echtes Microsoft") || strings.Contains(why, "anderen Ort") || strings.Contains(low, "gebannt") || strings.Contains(low, "banned") || strings.Contains(low, "whitelist") {
			again = false
		}
		if !again {
			b.mu.Lock()
			b.on = false
			b.mu.Unlock()
			b.status(why, false, true)
			return
		}
		if time.Since(begin) > 2*time.Minute {
			fails = 0
		}
		d := min(10*time.Second<<min(fails, 5), 5*time.Minute)
		fails++
		b.status(fmt.Sprintf("%s. Neuer Versuch in %d Sekunden", strings.TrimRight(why, ". "), int(d.Seconds())), false, true)
		if !sleep(d + time.Duration(rand.Intn(3000))*time.Millisecond) {
			return
		}
	}
}

func (b *bot) once(ctx context.Context) error {
	b.mu.Lock()
	host, hop, login, acc := b.conf.Server, b.moveTo, b.conf.Login, b.acc
	name := b.conf.Name
	b.moveTo = ""
	if b.cookies == nil || hop == "" {
		b.cookies = map[string][]byte{}
	}
	cookies := b.cookies
	b.mu.Unlock()
	if host == "" {
		host = b.all.server()
	}
	intent := 2
	if hop != "" {
		host, intent = hop, 3
	}
	if strings.TrimSpace(host) == "" {
		return errors.New("Trage zuerst einen Server ein")
	}
	if login == "" {
		acc = &account{Name: name, ID: offlineID(name)}
	} else if acc == nil || time.Now().After(acc.until) {
		key, err := unseal(login)
		if err != nil {
			return errLogin
		}
		fresh, a, err := renew(ctx, key)
		if err != nil {
			return err
		}
		if fresh != key {
			if s, err := seal(fresh); err == nil {
				b.mu.Lock()
				b.conf.Login = s
				b.mu.Unlock()
				b.all.save()
			}
		}
		b.mu.Lock()
		b.acc, b.conf.Name = a, a.Name
		b.mu.Unlock()
		acc = a
	}
	v, err := pick(host)
	if err != nil {
		return err
	}
	c, err := dial(host, v.proto, intent)
	if err != nil {
		return err
	}
	defer c.c.Close()
	b.mu.Lock()
	if !b.on {
		b.mu.Unlock()
		return nil
	}
	b.c, b.v, b.play, b.placed = c, v, false, false
	b.menu, b.seen, b.fall = 0, 0, 0
	b.todo = make(chan string, 64)
	b.mu.Unlock()
	err = c.login(v, acc.Name, acc.ID, cookies, func(h string) error {
		if login == "" {
			return kicked{"Dieser Server braucht ein echtes Microsoft-Konto"}
		}
		return acc.join(ctx, v.proto, h)
	})
	if err != nil {
		return err
	}
	in, stop := context.WithCancel(ctx)
	defer stop()
	go b.ticks(in, c, v)
	b.info(c, 0)
	for conf := true; ; {
		n, r, err := c.read()
		if err != nil {
			return err
		}
		if conf {
			conf, err = b.setup(c, v, n, r)
		} else {
			conf, err = b.packet(c, v, n, r)
		}
		if err != nil {
			return err
		}
	}
}

// info meldet kleine Sichtweite, das spart Daten.
func (b *bot) info(c *mcConn, id int) error {
	c.send(2, (&out{}).str("minecraft:brand").str("methodafk"))
	return c.send(id, (&out{}).str("de_de").u8(2).vi(0).flag(true).u8(127).vi(1).flag(false).flag(true).vi(2))
}

func pack(c *mcConn, id int, r *in) error {
	u := r.take(16)
	r.str()
	r.str()
	// Nur nehmen, wenn der Server sonst rauswirft; geladen wird nichts
	if !r.flag() {
		return c.send(id, (&out{}).raw(u).vi(1))
	}
	c.send(id, (&out{}).raw(u).vi(3))
	c.send(id, (&out{}).raw(u).vi(4))
	return c.send(id, (&out{}).raw(u).vi(0))
}

func (b *bot) setup(c *mcConn, v mcVer, n int, r *in) (bool, error) {
	if v.proto >= 777 && n > 10 { // ab 26.3 liegt ein Paket dazwischen
		n--
	} else if v.proto >= 777 && n == 10 {
		return true, nil
	}
	switch n {
	case 0:
		return true, c.send(1, cookie(b.cookies, r.str()))
	case 2:
		return true, kicked{r.text()}
	case 3:
		err := c.send(3, nil)
		b.mu.Lock()
		b.play, b.since = true, time.Now()
		b.inv = [36]int{}
		b.menu = 0
		b.mu.Unlock()
		b.status("Im Spiel", true, false)
		return false, err
	case 4:
		return true, c.send(4, (&out{}).i64(r.i64()))
	case 5:
		return true, c.send(5, (&out{}).i32(r.i32()))
	case 9:
		return true, pack(c, 6, r)
	case 10:
		k := r.str()
		b.cookies[k] = r.bytes()
	case 11:
		return true, b.hop(r)
	case 14:
		return true, c.send(7, (&out{}).raw(r.b))
	case 19:
		return true, c.send(9, nil)
	}
	return true, nil
}

func (b *bot) hop(r *in) error {
	h := r.str()
	p := r.vi()
	b.mu.Lock()
	b.moveTo = fmt.Sprintf("%s:%d", h, p)
	b.mu.Unlock()
	return errors.New("")
}

// stack liest nur Sorte und Anzahl. ok ist falsch, wenn dahinter Zusatzdaten kommen, die wir nicht lesen.
func stack(r *in) (int, bool) {
	if r.vi() <= 0 {
		return 0, !r.bad
	}
	id := r.vi() + 1
	return id, r.vi() == 0 && r.vi() == 0 && !r.bad
}

func (b *bot) packet(c *mcConn, v mcVer, n int, r *in) (bool, error) {
	is := func(k string) bool { return ids["c."+k][v.i] == n }
	send := func(k string, w *out) error { return c.send(ids["s."+k][v.i], w) }
	switch {
	case is("keep_alive"):
		return false, send("keep_alive", (&out{}).i64(r.i64()))
	case is("ping"):
		return false, send("pong", (&out{}).i32(r.i32()))
	case is("disconnect"):
		return false, kicked{r.text()}
	case is("login"), is("respawn"):
		b.mu.Lock()
		b.placed = false
		b.mu.Unlock()
	case is("start_configuration"):
		b.mu.Lock()
		b.play, b.placed = false, false
		b.mu.Unlock()
		return true, send("configuration_acknowledged", nil)
	case is("player_position"):
		b.place(send, v, r)
	case is("player_rotation"):
		b.mu.Lock()
		if y, dy, p, dp := r.f32(), false, float32(0), false; true {
			dy = r.flag()
			p, dp = r.f32(), r.flag()
			if dy {
				y += b.yaw
			}
			if dp {
				p += b.pit
			}
			b.yaw, b.pit = y, p
		}
		y, p := b.yaw, b.pit
		b.mu.Unlock()
		return false, send("move_player_rot", (&out{}).f32(y).f32(p).u8(1))
	case is("set_health"):
		h, f := float64(r.f32()), r.vi()
		b.mu.Lock()
		dead := h <= 0 && b.health > 0
		b.health, b.food = h, f
		re := b.conf.Respawn
		if dead {
			b.alert = "Gestorben um " + time.Now().Format("15:04") + " Uhr"
			b.hasHome = false
		}
		b.mu.Unlock()
		if dead {
			b.say("Gestorben")
			b.all.bell()
			if re {
				time.AfterFunc(1500*time.Millisecond, func() { send("client_command", (&out{}).vi(0)) })
			}
		}
		b.all.change()
	case is("system_chat"):
		t := r.text()
		if !r.flag() && t != "" {
			b.say("%s", t)
		}
	case is("disguised_chat"):
		b.say("%s", r.text())
	case is("player_chat"):
		b.message(send, r)
	case is("chunk_batch_finished"):
		return false, send("chunk_batch_received", (&out{}).f32(9))
	case is("resource_pack_push"):
		return false, pack(c, ids["s.resource_pack"][v.i], r)
	case is("cookie_request"):
		return false, send("cookie_response", cookie(b.cookies, r.str()))
	case is("store_cookie"):
		k := r.str()
		b.cookies[k] = r.bytes()
	case is("transfer"):
		return false, b.hop(r)
	case is("open_screen"):
		b.mu.Lock()
		b.menu, b.menuSize, b.menuItem = r.vi(), 0, nil
		b.mu.Unlock()
	case is("container_close"):
		b.mu.Lock()
		b.menu = 0
		b.mu.Unlock()
	case is("container_set_content"):
		id, state, n := r.vi(), r.vi(), r.vi()
		if n < 0 || n > 1000 {
			break
		}
		l, known := make([]int, n), true
		for i := range l {
			if l[i] = -1; known {
				l[i], known = stack(r)
			}
		}
		b.mu.Lock()
		if id == 0 && n >= 45 {
			for i := 0; i < 36; i++ {
				b.inv[i] = l[invSlot(i)]
			}
		} else if id != 0 && id == b.menu && n >= 36 {
			b.menuSize, b.menuItem, b.menuState = n-36, l, state
			for i := 0; i < 36; i++ {
				b.inv[(i+9)%36] = l[n-36+i]
			}
		}
		b.mu.Unlock()
	case is("container_set_slot"):
		id, state, slot := r.vi(), r.vi(), r.i16()
		it, _ := stack(r)
		b.mu.Lock()
		if id == 0 {
			if slot >= 36 && slot < 45 {
				b.inv[slot-36] = it
			} else if slot >= 9 && slot < 36 {
				b.inv[slot] = it
			}
		} else if id == b.menu && slot >= 0 && slot < len(b.menuItem) {
			b.menuItem[slot], b.menuState = it, state
			if i := slot - b.menuSize; i >= 0 {
				b.inv[(i+9)%36] = it
			}
		}
		b.mu.Unlock()
	case is("set_player_inventory"):
		if i := r.vi(); i >= 0 && i < 36 {
			it, _ := stack(r)
			b.mu.Lock()
			b.inv[i] = it
			b.mu.Unlock()
		}
	}
	return false, nil
}

func invSlot(i int) int {
	if i < 9 {
		return 36 + i
	}
	return i
}

func (b *bot) place(send func(string, *out) error, v mcVer, r *in) {
	b.move.Lock() // Kein alter Ort darf nach der Bestätigung kommen
	defer b.move.Unlock()
	id := r.vi()
	p := [3]float64{r.f64(), r.f64(), r.f64()}
	r.take(24)
	y, t := r.f32(), r.f32()
	rel := r.i32()
	b.mu.Lock()
	for i := range p {
		if rel&(1<<i) != 0 {
			p[i] += b.x[i]
		}
	}
	if rel&8 != 0 {
		y += b.yaw
	}
	if rel&16 != 0 {
		t += b.pit
	}
	first := !b.placed
	same := !first && math.Abs(p[0]-b.x[0]) < .01 && math.Abs(p[2]-b.x[2]) < .01 && math.Abs(p[1]-b.x[1]) < 4
	if same {
		// Da ist Boden, der Server hat das Fallen zurückgenommen. Den Rest in kleinen Schritten
		if b.fall > .1 {
			b.fine = true
			b.fall = 0
		} else {
			b.fall = -1
		}
	} else {
		b.fall, b.fine = 0, false
	}
	b.x, b.yaw, b.pit, b.placed = p, y, t, true
	far := b.hasHome && math.Hypot(math.Hypot(p[0]-b.home[0], p[1]-b.home[1]), p[2]-b.home[2]) > 4
	if far && b.conf.Alert && time.Now().After(b.moveOK) {
		b.alert = "Steht nicht mehr am alten Platz"
		b.home = p
	} else if !b.hasHome || far {
		b.home, b.hasHome = p, true
	}
	moved := b.alert != "" && far
	b.mu.Unlock()
	if moved {
		b.all.bell()
	}
	w := (&out{}).vi(id)
	if v.proto >= 777 { // Ab 26.3 steckt der Ort in der Bestätigung, ein zweiter im selben Tick führt zum Rauswurf
		send("accept_teleportation", w.f64(p[0]).f64(p[1]).f64(p[2]).f32(y).f32(t))
	} else {
		send("accept_teleportation", w)
		send("move_player_pos_rot", (&out{}).f64(p[0]).f64(p[1]).f64(p[2]).f32(y).f32(t).u8(0))
	}
	if first {
		send("player_loaded", nil)
	}
	b.all.change()
}

func (b *bot) message(send func(string, *out) error, r *in) {
	r.vi()
	r.take(16)
	r.vi()
	signed := r.flag()
	if signed {
		r.take(256)
	}
	text := clean(r.str())
	r.take(16)
	for n := r.vi(); n > 0 && !r.bad; n-- {
		if r.vi() == 0 {
			r.take(256)
		}
	}
	if r.flag() {
		text = r.text()
	}
	if r.vi() == 2 {
		r.take(8 * r.vi())
	}
	who := ""
	if r.vi() != 0 {
		who = r.text()
	}
	if r.bad {
		who = ""
	}
	if who != "" {
		text = "<" + who + "> " + text
	}
	b.say("%s", text)
	if signed {
		b.mu.Lock()
		b.seen++
		n := b.seen
		if n >= 64 {
			b.seen = 0
		}
		b.mu.Unlock()
		if n >= 64 { // sonst wirft der Server nach tausenden Nachrichten raus
			send("chat_ack", (&out{}).vi(n))
		}
	}
}

// ticks läuft 20-mal pro Sekunde wie das echte Spiel.
func (b *bot) ticks(ctx context.Context, c *mcConn, v mcVer) {
	send := func(k string, w *out) { c.send(ids["s."+k][v.i], w) }
	t := time.NewTicker(50 * time.Millisecond)
	defer t.Stop()
	n, slot, sneak := 0, 0, false
	inGame := 0
	var nextHome time.Time
	sentSub, sentHome := false, false
	s := seller{b: b, send: send}
	for {
		select {
		case <-ctx.Done():
			return
		case <-t.C:
		}
		b.move.Lock()
		b.mu.Lock()
		ok := b.play && b.placed
		if !ok {
			b.mu.Unlock()
			b.move.Unlock()
			if s.step != 0 {
				s = seller{b: b, send: send}
			}
			slot, sneak = 0, false
			continue
		}
		n++
		inGame++
		k := *b.conf
		dead := b.health <= 0 && b.food > 0
		if k.Lock {
			b.yaw, b.pit = float32(k.Yaw), float32(k.Pitch)
		}
		// Fallen, bis der Server sagt, dass da Boden ist
		drop := 0.0
		if b.fall >= 0 && inGame > 10 && !dead {
			if b.fall = (b.fall + .08) * .98; b.fine {
				b.fall = .05
			}
			drop = b.fall
			b.x[1] -= drop
		}
		x, y, p, menu := b.x, b.yaw, b.pit, b.menu
		ground := byte(1)
		if drop > 0 {
			ground = 0
		}
		b.mu.Unlock()
		if want := min(9, max(1, k.Slot)); want != slot {
			slot = want
			send("set_carried_item", (&out{}).i16(slot-1))
		}
		if k.Sneak != sneak {
			sneak = k.Sneak
			f := byte(0)
			if sneak {
				f = 32
			}
			send("player_input", (&out{}).u8(f))
		}
		if drop > 0 || n%20 == 0 {
			send("move_player_pos_rot", (&out{}).f64(x[0]).f64(x[1]).f64(x[2]).f32(y).f32(p).u8(ground))
		}
		b.move.Unlock()
		if k.Use && menu == 0 && s.step == 0 && inGame > 40 && n%4 == 0 && !dead {
			b.seq++
			send("use_item", (&out{}).vi(0).vi(b.seq).f32(y).f32(p))
		}
		if !sentSub && inGame > 60 {
			sentSub = true
			if x := cmd(k.Sub); x != "" {
				b.say("%s", x)
				b.chat(x)
				inGame = 0
			}
		} else if sentSub && !sentHome && inGame > 100 {
			sentHome = true
			nextHome = time.Now().Add(time.Duration(k.Every) * time.Minute)
			if k.OnJoin {
				b.goHome()
			}
		}
		if k.Every > 0 && sentHome && time.Now().After(nextHome) && s.step == 0 {
			nextHome = time.Now().Add(time.Duration(k.Every) * time.Minute)
			b.goHome()
		}
		if sentHome && !dead {
			s.tick(k, v)
		}
		send("client_tick_end", nil)
	}
}

func (b *bot) goHome() {
	b.mu.Lock()
	x := cmd(b.conf.Home)
	b.mu.Unlock()
	if x != "" && b.chat(x) == nil {
		b.say("%s", x)
	}
}

// seller öffnet das Verkaufsmenü, legt die Sachen hinein und schließt es wieder.
type seller struct {
	b    *bot
	send func(string, *out)
	step int
	wait int
	left float64
	list []int
	n    int
}

func (s *seller) tick(k afkConf, v mcVer) {
	b := s.b
	s.wait--
	b.mu.Lock()
	menu, size, state, items := b.menu, b.menuSize, b.menuState, append([]int{}, b.menuItem...)
	full := 0
	from := 0
	if k.KeepBar {
		from = 9
	}
	for i := from; i < 36; i++ {
		if s.wants(b.inv[i], k, v) {
			full++
		}
	}
	now := b.sellNow
	b.sellNow = false
	b.mu.Unlock()
	click := func(slot int, kind int) {
		s.send("container_click", (&out{}).vi(menu).vi(state).i16(slot).u8(0).vi(kind).vi(0).flag(false))
	}
	switch s.step {
	case 0:
		if (now || k.Sell && s.wait <= 0 && full*100 >= max(1, k.SellFull)*(36-from)) && menu == 0 {
			if full == 0 {
				b.say("Nichts zum Verkaufen da")
				return
			}
			s.step, s.wait = 1, 100
			b.chat(cmd(k.SellCmd))
		}
	case 1:
		if menu != 0 && size > 0 && len(items) == size+36 {
			s.list, s.n, s.left = nil, 0, 0
			for i := 0; i < 36; i++ {
				if k.KeepBar && i >= 27 {
					continue
				}
				if s.wants(items[size+i], k, v) {
					s.list = append(s.list, size+i)
				}
			}
			s.step, s.wait = 2, 6
		} else if s.wait <= 0 {
			b.say("Das Verkaufsmenü ging nicht auf")
			s.step, s.wait = 0, 1200
		}
	case 2:
		if menu == 0 {
			s.step, s.wait = 0, 200
			return
		}
		if s.wait > 0 {
			return
		}
		s.left += float64(min(40, max(1, k.SellSpeed))) / 20
		for ; s.left >= 1 && len(s.list) > 0; s.left-- {
			click(s.list[0], 1) // Umschalt-Klick
			s.list = s.list[1:]
			s.n++
		}
		if len(s.list) == 0 {
			s.step, s.wait = 3, 8
		}
	case 3:
		if s.wait > 0 {
			return
		}
		if k.SellButton > 0 && k.SellButton <= size {
			click(k.SellButton-1, 0)
		}
		s.step, s.wait = 4, 10
	case 4:
		if s.wait > 0 {
			return
		}
		if menu != 0 {
			s.send("container_close", (&out{}).vi(menu))
		}
		b.mu.Lock()
		b.menu = 0
		b.sold++
		b.mu.Unlock()
		b.say("Verkauft: %d Plätze", s.n)
		s.step, s.wait = 0, 100
	}
}

// wants: soll das weg? Unbekanntes nur, wenn alles verkauft werden darf.
func (s *seller) wants(it int, k afkConf, v mcVer) bool {
	if it == 0 {
		return false
	}
	if strings.TrimSpace(k.SellOnly) == "" {
		return true
	}
	if it < 0 {
		return false
	}
	name := itemName(v.i, it-1)
	for _, x := range strings.FieldsFunc(k.SellOnly, func(r rune) bool { return r == ',' || r == ' ' || r == ';' }) {
		if strings.TrimPrefix(strings.ToLower(x), "minecraft:") == name {
			return true
		}
	}
	return false
}

func (a *afk) bell() {
	if a.ring != nil {
		a.ring()
	}
}
