package main

import (
	"context"
	"encoding/json"
	"fmt"
	"image/color"
	"regexp"
	"strconv"
	"strings"
	uni "unicode"
)

// Der rechte Reiter: AllahAFK. Hier wird nur angezeigt und eingestellt, die Arbeit macht afkbot.go.

type field struct {
	get  func() string
	set  func(string)
	send func(string) // Eingabetaste schickt ab, sonst wird nur übernommen
}

type afkView struct {
	all        *afk
	sel        *bot
	code, page string
	cancel     context.CancelFunc
	msg        note
	name, chat string
}

// platform setzt window_windows.go, damit alles hier auch ohne Windows testbar bleibt.
var (
	clipSet = func(string) {}
	clipGet = func() string { return "" }
)

func (v *view) begin(id string) {
	for _, h := range v.hits {
		if h.id == id && h.fld != nil {
			v.focus, v.edit, v.mark = id, []rune(h.fld.get()), false
			v.cur = len(v.edit)
			v.changed()
		}
	}
}

func (v *view) editing() *field {
	for _, h := range v.hits {
		if h.id == v.focus && h.fld != nil {
			return h.fld
		}
	}
	return nil
}

func (v *view) blur() {
	if v.editing() != nil {
		v.afk.all.save()
	}
	v.focus = ""
	v.changed()
}

func (v *view) insert(s string) {
	f := v.editing()
	if f == nil {
		return
	}
	if v.mark {
		v.edit, v.cur, v.mark = nil, 0, false
	}
	for _, r := range s {
		if uni.IsPrint(r) && len(v.edit) < 400 {
			v.edit = append(v.edit[:v.cur], append([]rune{r}, v.edit[v.cur:]...)...)
			v.cur++
		}
	}
	f.set(string(v.edit))
	v.changed()
}

// key behandelt eine Taste im Textfeld. false: Das Feld wollte sie nicht.
func (v *view) key(k uintptr, ctrl bool) bool {
	f := v.editing()
	if f == nil {
		return false
	}
	cut := func(a, b int) {
		if v.mark {
			a, b = 0, len(v.edit)
		}
		if a >= 0 && b <= len(v.edit) && a < b {
			v.edit, v.cur = append(append([]rune{}, v.edit[:a]...), v.edit[b:]...), a
			f.set(string(v.edit))
		}
		v.mark = false
	}
	switch {
	case ctrl && k == 'A':
		v.mark = len(v.edit) > 0
	case ctrl && k == 'C':
		clipSet(string(v.edit))
	case ctrl && k == 'V':
		v.insert(strings.TrimSpace(clipGet()))
	case k == 8:
		cut(v.cur-1, v.cur)
	case k == 46:
		cut(v.cur, v.cur+1)
	case k == 37:
		v.cur, v.mark = max(0, v.cur-1), false
	case k == 39:
		v.cur, v.mark = min(len(v.edit), v.cur+1), false
	case k == 36:
		v.cur, v.mark = 0, false
	case k == 35:
		v.cur, v.mark = len(v.edit), false
	case k == 27:
		v.blur()
	case k == 13:
		if f.send == nil {
			v.blur()
			break
		}
		f.send(string(v.edit))
		v.edit, v.cur, v.mark = []rune(f.get()), 0, false
		v.cur = len(v.edit)
	default:
		return k != 9
	}
	v.changed()
	return true
}

func (v *view) field(p *paint, id, hint string, x, y, w float64, f field) {
	on := v.focus == id
	line := cLine
	if on || v.hover == id {
		line = cGold
	}
	p.box(x, y, w, 40, 8, rgb(0x150e08), line, 1)
	s, c, cur := f.get(), cText, 0
	if on {
		s, cur = string(v.edit), min(v.cur, len(v.edit))
	}
	// Zu lange Texte: den Teil um den Strich zeigen
	r := []rune(s)
	from := 0
	size := func(a, b int) float64 { return p.width(string(r[a:b]), "tajawal_medium", 16) }
	for on && from < cur && size(from, cur) > w-28 {
		from++
	}
	to := len(r)
	for to > from && size(from, to) > w-22 {
		to--
	}
	if on && v.mark {
		p.round(x+9, y+8, size(from, to)+6, 24, 4, mix(cCard, cGold, .4))
	}
	if s == "" && !on {
		p.text(x+12, y+25.5, hint, "tajawal_medium", 15, mix(cDim, cCard, .35))
	}
	p.text(x+12, y+25.5, string(r[from:to]), "tajawal_medium", 16, c)
	if on && !v.mark {
		p.round(x+12+size(from, cur), y+9, 1.6, 22, .8, cGold)
	}
	v.hits = append(v.hits, hit{id: id, x: x, y: y, w: w, h: 40, run: func() { v.begin(id) }, fld: &f})
}

func (v *view) toggle(p *paint, id string, x, y float64, on bool, run func()) {
	fill, knob, dx := rgb(0x2a1e13), cDim, 3.0
	line := cLine
	if on {
		fill, knob, dx = cGold, rgb(0x241607), 25
		line = cGold
	}
	if v.hover == id || v.focus == id {
		line = rgb(0xfff1d8)
	}
	p.box(x, y, 48, 26, 13, fill, line, 1)
	p.round(x+dx, y+3, 20, 20, 10, knob)
	v.hits = append(v.hits, hit{id: id, x: x, y: y, w: 48, h: 26, run: run})
}

func (v *view) tabs(p *paint, m, in, y float64) {
	p.box(m, y, in, 48, 12, cCard, cLine, 1)
	for i, s := range []string{"Client", "AllahAFK"} {
		x, w := m+4+float64(i)*(in-8)/2, (in-8)/2
		id := "tab" + itoa(i)
		c := cDim
		if v.tabNr == i {
			p.round(x, y+4, w, 40, 9, cGold)
			c = rgb(0x241607)
		} else if v.hover == id || v.focus == id {
			c = cGold
		}
		p.text(x+(w-p.width(s, "messiri_bold", 20))/2, y+31, s, "messiri_bold", 20, c)
		v.hits = append(v.hits, hit{id: id, x: x, y: y + 4, w: w, h: 40, run: func() {
			v.blur()
			v.tabNr, v.scroll, v.afk.sel = i, 0, nil
			v.changed()
		}})
	}
}

var goodName = regexp.MustCompile(`^[A-Za-z0-9_]{3,16}$`)

func (v *view) tell(s string, bad bool) {
	v.mu.Lock()
	v.afk.msg = note{s, bad}
	v.mu.Unlock()
	v.changed()
}

func (v *view) signIn() {
	ctx, stop := context.WithCancel(context.Background())
	v.mu.Lock()
	if v.afk.cancel != nil {
		v.mu.Unlock()
		stop()
		return
	}
	v.afk.cancel, v.afk.code, v.afk.msg = stop, "", note{}
	v.mu.Unlock()
	v.changed()
	go func() {
		defer stop()
		key, acc, err := signIn(ctx, func(code, page string) {
			v.mu.Lock()
			v.afk.code, v.afk.page = code, page
			v.mu.Unlock()
			v.changed()
		})
		v.mu.Lock()
		v.afk.cancel, v.afk.code = nil, ""
		v.mu.Unlock()
		if err == nil {
			key, err = seal(key)
		}
		if err != nil {
			v.tell(err.Error(), true)
			return
		}
		for _, b := range v.afk.all.list() { // Schon da: nur die Anmeldung erneuern
			b.mu.Lock()
			same := b.conf.Login != "" && b.conf.Name == acc.Name
			if same {
				b.conf.Login, b.acc = key, acc
			}
			b.mu.Unlock()
			if same {
				v.afk.all.save()
				v.tell(acc.Name+" ist wieder angemeldet.", false)
				return
			}
		}
		c := newConf(acc.Name)
		c.Login = key
		v.afk.all.add(c, acc)
		v.tell(acc.Name+" ist angemeldet.", false)
	}()
}

type afkLook struct {
	name, state, alert, server, ver string
	good, bad, on, ms               bool
	health                          float64
	food, sold                      int
	x                               [3]float64
	log                             []string
	conf                            afkConf
}

func (b *bot) look() afkLook {
	b.mu.Lock()
	defer b.mu.Unlock()
	return afkLook{b.conf.Name, b.state, b.alert, b.conf.Server, b.v.name, b.good, b.bad, b.on, b.conf.Login != "", b.health, b.food, b.sold, b.x, append([]string{}, b.log...), *b.conf}
}

func (v *view) power(p *paint, b *bot, l afkLook, x, y float64) {
	s := "Starten"
	if l.on {
		s = "Stoppen"
	}
	v.button(p, fmt.Sprintf("p%p", b), s, x, y, 104, 40, !l.on, false, func() {
		if l.on {
			go b.halt()
		} else {
			b.start(0)
		}
	})
}

func stateOf(l afkLook) (string, color.RGBA) {
	s, c := l.state, cDim
	if s == "" {
		s = "Aus"
	}
	if l.good {
		c = cGood
		s += fmt.Sprintf(" · %s · %.0f Leben · %d Hunger", l.ver, l.health, l.food)
	} else if l.bad {
		c = cBad
	}
	return s, c
}

func (v *view) drawAfk(p *paint, m, in, y float64) float64 {
	if v.afk.sel != nil {
		return v.drawBot(p, m, in, y, v.afk.sel)
	}
	a := v.afk.all
	bots := a.list()
	// Server und alle Konten
	p.box(m, y, in, 118, 12, cCard, cLine, 1)
	p.text(m+20, y+38, "Server", "messiri_bold", 22, cGold)
	bx := m + in - 20 - 130
	v.button(p, "stopall", "Alle stoppen", bx, y+14, 130, 36, false, len(bots) == 0, func() { go a.stopAll() })
	v.button(p, "startall", "Alle starten", bx-142, y+14, 130, 36, true, len(bots) == 0, func() { a.startAll() })
	tw := p.width("Abstand in Sekunden", "tajawal_medium", 15)
	v.field(p, "server", "z. B. play.meinserver.net", m+20, y+62, in-40-tw-90, field{a.server, func(s string) {
		a.mu.Lock()
		a.Server = strings.TrimSpace(s)
		a.mu.Unlock()
	}, nil})
	p.text(m+in-20-62-tw-10, y+87, "Abstand in Sekunden", "tajawal_medium", 15, cDim)
	v.field(p, "gap", "5", m+in-20-62, y+62, 62, number(func() int { return a.gap() }, func(n int) {
		a.mu.Lock()
		a.Gap = n
		a.mu.Unlock()
	}, 1, 600))
	y += 130
	for _, b := range bots {
		l := b.look()
		s, c := stateOf(l)
		tw := in - 40 - 104 - 12 - 104 - 18
		sl := p.wrap(s, "tajawal_medium", 15, tw)
		ch := 58 + float64(len(sl))*20
		if l.alert != "" {
			ch += 44
		}
		line := cLine
		if l.good {
			line = cGood
		}
		if l.alert != "" {
			line = cBad
		}
		p.box(m, y, in, ch, 12, cCard, line, 1)
		kind := "ohne Konto"
		if l.ms {
			kind = "Microsoft"
		}
		p.text(m+20, y+37, l.name, "messiri_bold", 22, cGold)
		p.text(m+30+p.width(l.name, "messiri_bold", 22), y+36, kind, "tajawal_medium", 13, cDim)
		for i, t := range sl {
			p.text(m+20, y+60+float64(i)*20, t, "tajawal_medium", 15, c)
		}
		v.button(p, fmt.Sprintf("o%p", b), "Öffnen", m+in-20-104, y+18, 104, 40, false, false, func() {
			v.blur()
			v.afk.sel, v.scroll, v.afk.chat, v.afk.msg = b, 0, "", note{}
			v.changed()
		})
		v.power(p, b, l, m+in-20-104-12-104, y+18)
		if l.alert != "" {
			v.alert(p, b, l, m, in, y+ch-46)
		}
		y += ch + 12
	}
	// Konto dazu
	if v.afk.cancel != nil {
		p.box(m, y, in, 138, 12, cCard, cGold, 1)
		if v.afk.code == "" {
			p.text(m+20, y+40, "Microsoft wird gefragt …", "messiri_bold", 22, cGold)
		} else {
			p.text(m+20, y+40, "Dein Code: "+v.afk.code, "messiri_bold", 24, cGold)
			p.text(m+20, y+66, "Öffne die Seite, gib den Code ein und melde dich dort an.", "tajawal_medium", 15, cText)
		}
		code, page := v.afk.code, v.afk.page
		v.button(p, "msopen", "Code kopieren und Seite öffnen", m+20, y+82, 262, 40, true, code == "", func() {
			clipSet(code)
			if strings.HasPrefix(page, "https://") {
				openPath(page)
			}
		})
		v.button(p, "msstop", "Abbrechen", m+294, y+82, 110, 40, false, false, v.afk.cancel)
		y += 150
	} else {
		p.box(m, y, in, 160, 12, cCard, cLine, 1)
		p.text(m+20, y+38, "Konto hinzufügen", "messiri_bold", 22, cGold)
		v.button(p, "ms", "Mit Microsoft anmelden", m+20, y+54, 214, 40, true, false, v.signIn)
		p.text(m+250, y+79, "Das Passwort gibst du nur bei Microsoft ein.", "tajawal_medium", 15, cDim)
		add := func(string) {
			if !goodName.MatchString(v.afk.name) {
				v.tell("Der Name braucht 3 bis 16 Zeichen: Buchstaben, Zahlen oder _", true)
				return
			}
			v.afk.all.add(newConf(v.afk.name), nil)
			v.afk.name = ""
			v.tell("Konto hinzugefügt.", false)
		}
		v.field(p, "name", "Name, nur für Server ohne Kontoprüfung", m+20, y+104, in-40-190, field{func() string { return v.afk.name }, func(s string) { v.afk.name = strings.TrimSpace(s) }, add})
		v.button(p, "off", "Ohne Konto dazu", m+in-20-178, y+104, 178, 40, false, false, func() { add("") })
		y += 172
	}
	if len(bots) > 0 {
		send := func(string) {
			n := 0
			for _, b := range bots {
				if b.chat(v.afk.chat) == nil {
					n++
				}
			}
			v.afk.chat = ""
			v.tell(fmt.Sprintf("An %d von %d Konten geschickt.", n, len(bots)), n == 0)
		}
		p.box(m, y, in, 72, 12, cCard, cLine, 1)
		v.field(p, "chatall", "Nachricht oder /Befehl an alle Konten", m+16, y+16, in-32-122, field{func() string { return v.afk.chat }, func(s string) { v.afk.chat = s }, send})
		v.button(p, "sendall", "Senden", m+in-16-110, y+16, 110, 40, false, false, func() { send("") })
		y += 84
	}
	y += 14
	v.note(p, m, in, &y)
	v.para(p, m, in, &y, "AllahAFK hält Konten ohne Minecraft-Fenster auf einem Server. Darin sind keine Cheats. Manche Server verbieten auch AFK-Programme, schau vorher in die Regeln.", cDim)
	v.para(p, m, in, &y, "Schließt du dieses Fenster, gehen alle Konten offline.", cDim)
	return y
}

func (v *view) alert(p *paint, b *bot, l afkLook, m, in, y float64) {
	p.text(m+20, y+25, l.alert, "tajawal_bold", 15, cBad)
	v.button(p, fmt.Sprintf("a%p", b), "Gesehen", m+in-20-104, y+2, 104, 34, false, false, func() {
		b.mu.Lock()
		b.alert = ""
		b.mu.Unlock()
		v.changed()
	})
}

func (v *view) note(p *paint, m, in float64, y *float64) {
	if v.afk.msg.text != "" {
		c := cGood
		if v.afk.msg.bad {
			c = cBad
		}
		v.para(p, m, in, y, v.afk.msg.text, c)
	}
}

func (v *view) para(p *paint, m, in float64, y *float64, s string, c color.RGBA) {
	for _, l := range p.wrap(s, "tajawal_medium", 14, in) {
		p.text(m, *y, l, "tajawal_medium", 14, c)
		*y += 19
	}
	*y += 9
}

func number(get func() int, set func(int), lo, hi int) field {
	return field{func() string { return strconv.Itoa(get()) }, func(s string) {
		if n, err := strconv.Atoi(strings.TrimSpace(s)); err == nil {
			set(min(hi, max(lo, n)))
		}
	}, nil}
}

func (a *afk) server() string { a.mu.Lock(); defer a.mu.Unlock(); return a.Server }
func (a *afk) gap() int       { a.mu.Lock(); defer a.mu.Unlock(); return a.Gap }

func (v *view) drawBot(p *paint, m, in, y float64, b *bot) float64 {
	l := b.look()
	s, c := stateOf(l)
	set := func(f func(c *afkConf)) { b.mu.Lock(); f(b.conf); b.mu.Unlock() }
	// Kopf
	sl := p.wrap(s, "tajawal_medium", 15, in-40)
	ch := 66 + float64(len(sl))*20 + 58
	if l.alert != "" {
		ch += 44
	}
	p.box(m, y, in, ch, 12, cCard, cLine, 1)
	v.button(p, "back", "Zurück", m+20, y+14, 92, 40, false, false, func() {
		v.blur()
		v.afk.sel, v.scroll, v.afk.chat, v.afk.msg = nil, 0, "", note{}
		v.changed()
	})
	p.text(m+128, y+43, l.name, "messiri_bold", 24, cGold)
	v.power(p, b, l, m+in-20-104, y+14)
	yy := y + 82
	for _, t := range sl {
		p.text(m+20, yy, t, "tajawal_medium", 15, c)
		yy += 20
	}
	info := ""
	if l.good {
		info = fmt.Sprintf("Steht bei %.0f, %.0f, %.0f", l.x[0], l.x[1], l.x[2])
	}
	if l.sold > 0 {
		info = strings.Trim(info+fmt.Sprintf(" · %d-mal verkauft", l.sold), " ·")
	}
	p.text(m+20, yy+18, info, "tajawal_medium", 14, cDim)
	v.button(p, "sellnow", "Jetzt verkaufen", m+in-20-146, yy-4, 146, 36, false, !l.good, func() { set(func(*afkConf) { b.sellNow = true }) })
	v.button(p, "homenow", "Nach Hause", m+in-20-146-12-118, yy-4, 118, 36, false, !l.good || l.conf.Home == "", b.goHome)
	if l.alert != "" {
		v.alert(p, b, l, m, in, y+ch-46)
	}
	y += ch + 12
	// Chat
	var lines []string
	for i := len(l.log) - 1; i >= 0 && len(lines) < 10; i-- {
		lines = append(p.wrap(l.log[i], "tajawal_medium", 14, in-40), lines...)
	}
	lines = lines[max(0, len(lines)-10):]
	p.box(m, y, in, 284, 12, cCard, cLine, 1)
	if len(lines) == 0 {
		p.text(m+20, y+30, "Hier erscheint der Chat.", "tajawal_medium", 14, cDim)
	}
	for i, t := range lines {
		p.text(m+20, y+30+float64(i)*20, t, "tajawal_medium", 14, cText)
	}
	send := func(string) {
		if err := b.chat(v.afk.chat); err != nil {
			v.tell(err.Error(), true)
			return
		}
		v.afk.chat = ""
		v.changed()
	}
	v.field(p, "chat", "Nachricht oder /Befehl", m+16, y+230, in-32-122, field{func() string { return v.afk.chat }, func(s string) { v.afk.chat = s }, send})
	v.button(p, "send", "Senden", m+in-16-110, y+230, 110, 40, false, !l.good, func() { send("") })
	y += 296
	// Einstellungen
	type opt struct {
		id, label, hint string
		b               *bool
		s               *string
		n               *int
		lo, hi          int
		wide            float64
	}
	group := func(title string, opts ...opt) {
		p.box(m, y, in, 54+float64(len(opts))*48, 12, cCard, cLine, 1)
		p.text(m+20, y+36, title, "messiri_bold", 22, cGold)
		oy := y + 50
		for _, o := range opts {
			x := m + in - 20
			p.text(m+20, oy+25, o.label, "tajawal_medium", 16, cText)
			switch {
			case o.b != nil:
				v.toggle(p, o.id, x-48, oy+7, load(b, o.b), func() {
					store(b, o.b, !load(b, o.b))
					v.afk.all.save()
					v.changed()
				})
			case o.n != nil:
				v.field(p, o.id, "", x-80, oy, 80, number(func() int { return load(b, o.n) }, func(n int) { store(b, o.n, n) }, o.lo, o.hi))
			default:
				w := in - 40 - p.width(o.label, "tajawal_medium", 16) - 20
				if w > 380 {
					w = 380
				}
				v.field(p, o.id, o.hint, x-w, oy, w, field{func() string { return load(b, o.s) }, func(s string) { store(b, o.s, s) }, nil})
			}
			oy += 48
		}
		y += 54 + float64(len(opts))*48 + 12
	}
	k := b.conf // bleibt immer dasselbe Stück Speicher, gelesen wird mit load
	group("Verbindung",
		opt{id: "c.server", label: "Eigener Server", hint: "leer: der gemeinsame", s: &k.Server},
		opt{id: "c.sub", label: "Unterserver-Befehl", hint: "z. B. /server citybuild", s: &k.Sub},
		opt{id: "c.rejoin", label: "Bei Rauswurf neu verbinden", b: &k.Rejoin},
		opt{id: "c.respawn", label: "Nach dem Tod gleich wiederbeleben", b: &k.Respawn})
	group("Zuhause",
		opt{id: "c.home", label: "Befehl", hint: "z. B. /home farm", s: &k.Home},
		opt{id: "c.onjoin", label: "Gleich nach dem Beitreten", b: &k.OnJoin},
		opt{id: "c.every", label: "Alle wie viele Minuten (0 = nie)", n: &k.Every, hi: 1440},
		opt{id: "c.alert", label: "Warnen, wenn der Platz sich ändert", b: &k.Alert})
	group("Haltung",
		opt{id: "c.lock", label: "Blick festhalten", b: &k.Lock},
		opt{id: "c.yaw", label: "Richtung (-180 bis 180)", n: &k.Yaw, lo: -180, hi: 180},
		opt{id: "c.pitch", label: "Neigung (-90 oben, 90 unten)", n: &k.Pitch, lo: -90, hi: 90},
		opt{id: "c.use", label: "Rechtsklick halten", b: &k.Use},
		opt{id: "c.sneak", label: "Schleichen", b: &k.Sneak},
		opt{id: "c.slot", label: "Platz in der Leiste (1 bis 9)", n: &k.Slot, lo: 1, hi: 9})
	group("Verkaufen",
		opt{id: "c.sell", label: "Automatisch verkaufen", b: &k.Sell},
		opt{id: "c.sellcmd", label: "Befehl", hint: "/sell", s: &k.SellCmd},
		opt{id: "c.sellfull", label: "Ab wie viel Prozent voll", n: &k.SellFull, lo: 1, hi: 100},
		opt{id: "c.sellonly", label: "Nur diese Sachen", hint: "leer: alles, sonst z. B. pumpkin, melon", s: &k.SellOnly},
		opt{id: "c.keepbar", label: "Leiste unten nie verkaufen", b: &k.KeepBar},
		opt{id: "c.sellbutton", label: "Knopf im Menü (Platz, 0 = nur schließen)", n: &k.SellButton, hi: 54},
		opt{id: "c.sellspeed", label: "Klicks pro Sekunde", n: &k.SellSpeed, lo: 1, hi: 40})
	// Übertragen
	p.box(m, y, in, 116, 12, cCard, cLine, 1)
	v.button(p, "toall", "Für alle Konten übernehmen", m+20, y+14, 246, 40, false, false, func() {
		for _, o := range v.afk.all.list() {
			if o != b {
				o.mu.Lock()
				o.conf.take(l.conf)
				o.mu.Unlock()
			}
		}
		v.afk.all.save()
		v.tell("Alle Konten haben jetzt diese Einstellungen.", false)
	})
	v.button(p, "copy", "Einstellungen kopieren", m+20, y+62, 206, 40, false, false, func() {
		c := l.conf
		c.Name, c.Login = "", ""
		j, _ := json.Marshal(c)
		clipSet(string(j))
		v.tell("Einstellungen kopiert, ohne Namen und Anmeldung.", false)
	})
	v.button(p, "paste", "Einfügen", m+238, y+62, 104, 40, false, false, func() {
		c := newConf("")
		if s := strings.TrimSpace(clipGet()); !strings.HasPrefix(s, "{") || json.Unmarshal([]byte(s), c) != nil {
			v.tell("In der Zwischenablage liegen keine Einstellungen.", true)
			return
		}
		set(func(k *afkConf) { k.take(*c) })
		v.afk.all.save()
		v.tell("Einstellungen eingefügt.", false)
	})
	v.button(p, "del", "Konto entfernen", m+in-20-154, y+62, 154, 40, false, false, func() {
		v.afk.sel, v.scroll = nil, 0
		go func() { v.afk.all.remove(b); v.tell(l.name+" ist entfernt.", false) }()
	})
	y += 142
	v.note(p, m, in, &y)
	return y
}

func load[T any](b *bot, p *T) T     { b.mu.Lock(); defer b.mu.Unlock(); return *p }
func store[T any](b *bot, p *T, x T) { b.mu.Lock(); *p = x; b.mu.Unlock() }

// take übernimmt alles außer Name und Anmeldung.
func (c *afkConf) take(o afkConf) {
	o.Name, o.Login = c.Name, c.Login
	*c = o
	c.Slot, c.SellSpeed, c.SellFull = min(9, max(1, c.Slot)), min(40, max(1, c.SellSpeed)), min(100, max(1, c.SellFull))
}
