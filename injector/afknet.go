package main

import (
	"bufio"
	"bytes"
	"compress/zlib"
	"crypto/aes"
	"crypto/cipher"
	"crypto/ecdh"
	"crypto/hkdf"
	"crypto/hmac"
	"crypto/rand"
	"crypto/rsa"
	"crypto/sha1"
	"crypto/sha256"
	"crypto/x509"
	"encoding/base32"
	"encoding/binary"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"math"
	"math/big"
	"net"
	"strconv"
	"strings"
	"sync"
	"time"
)

// Netzwerk von MethodAFK: verbindet sich wie ein normales Minecraft, nur ohne Bild. Verändert kein Spiel.

type mcVer struct {
	proto int
	name  string
	i     int // Spalte in ids
}

var mcVers = []mcVer{{774, "1.21.11", 0}, {776, "26.2", 1}, {777, "26.3", 2}, {778, "26.4", 3}, {779, "26.4.1", 3}}

// Paketnummern im Spiel je Version, aus den Listen, die der Minecraft-Server selbst ausgibt.
var ids = map[string][4]int{
	"c.keep_alive": {43, 44, 45, 46}, "c.ping": {59, 61, 62, 63}, "c.disconnect": {32, 32, 32, 33}, "c.login": {48, 49, 50, 51},
	"c.player_position": {70, 72, 73, 74}, "c.respawn": {80, 82, 84, 85}, "c.set_health": {102, 104, 106, 107},
	"c.start_configuration": {116, 118, 120, 121}, "c.system_chat": {119, 121, 124, 125}, "c.player_chat": {63, 65, 66, 67},
	"c.disguised_chat": {33, 33, 33, 34}, "c.open_screen": {57, 59, 60, 61}, "c.container_set_content": {18, 18, 18, 19},
	"c.container_set_slot": {20, 20, 20, 21}, "c.container_close": {17, 17, 17, 18}, "c.chunk_batch_finished": {11, 11, 11, 12},
	"c.resource_pack_push": {79, 81, 82, 83}, "c.cookie_request": {21, 21, 21, 22}, "c.store_cookie": {118, 120, 122, 123},
	"c.transfer": {127, 129, 132, 133}, "c.player_rotation": {71, 73, 74, 75}, "c.set_player_inventory": {106, 108, 110, 111},
	"s.accept_teleportation": {0, 0, 0, 0}, "s.move_player_pos_rot": {30, 31, 31, 31}, "s.move_player_rot": {31, 32, 32, 32},
	"s.keep_alive": {27, 28, 28, 28}, "s.pong": {44, 45, 45, 45}, "s.chat_command": {6, 7, 7, 7}, "s.chat": {8, 9, 9, 9}, "s.chat_ack": {5, 6, 6, 6},
	"s.client_command": {11, 12, 12, 12}, "s.client_tick_end": {12, 13, 13, 13}, "s.container_click": {17, 18, 18, 18},
	"s.container_close": {18, 19, 19, 19}, "s.use_item": {64, 67, 67, 67}, "s.set_carried_item": {52, 53, 54, 54},
	"s.player_input": {42, 43, 43, 43}, "s.player_loaded": {43, 44, 44, 44}, "s.chunk_batch_received": {10, 11, 11, 11},
	"s.configuration_acknowledged": {15, 16, 16, 16}, "s.cookie_response": {20, 21, 21, 21}, "s.resource_pack": {48, 49, 50, 50},
}

// ---- Lesen und Schreiben

type in struct {
	b   []byte
	bad bool
}

func (r *in) take(n int) []byte {
	if n < 0 || n > len(r.b) {
		r.bad, r.b = true, nil
		return make([]byte, max(0, min(n, 1<<16)))
	}
	x := r.b[:n]
	r.b = r.b[n:]
	return x
}
func (r *in) u8() byte      { return r.take(1)[0] }
func (r *in) flag() bool    { return r.u8() != 0 }
func (r *in) i16() int      { return int(int16(binary.BigEndian.Uint16(r.take(2)))) }
func (r *in) i32() int32    { return int32(binary.BigEndian.Uint32(r.take(4))) }
func (r *in) i64() int64    { return int64(binary.BigEndian.Uint64(r.take(8))) }
func (r *in) f32() float32  { return math.Float32frombits(uint32(r.i32())) }
func (r *in) f64() float64  { return math.Float64frombits(uint64(r.i64())) }
func (r *in) str() string   { return string(r.take(r.vi())) }
func (r *in) bytes() []byte { return append([]byte{}, r.take(r.vi())...) }
func (r *in) vi() int {
	var v uint32
	for i := 0; i < 5; i++ {
		b := r.u8()
		v |= uint32(b&127) << (7 * i)
		if b < 128 {
			return int(int32(v))
		}
	}
	r.bad = true
	return 0
}

type out struct{ b []byte }

func (w *out) u8(v byte) *out     { w.b = append(w.b, v); return w }
func (w *out) raw(v []byte) *out  { w.b = append(w.b, v...); return w }
func (w *out) i16(v int) *out     { w.b = binary.BigEndian.AppendUint16(w.b, uint16(v)); return w }
func (w *out) i32(v int32) *out   { w.b = binary.BigEndian.AppendUint32(w.b, uint32(v)); return w }
func (w *out) i64(v int64) *out   { w.b = binary.BigEndian.AppendUint64(w.b, uint64(v)); return w }
func (w *out) f32(v float32) *out { return w.i32(int32(math.Float32bits(v))) }
func (w *out) f64(v float64) *out { return w.i64(int64(math.Float64bits(v))) }
func (w *out) str(s string) *out  { return w.vi(len(s)).raw([]byte(s)) }
func (w *out) arr(b []byte) *out  { return w.vi(len(b)).raw(b) }
func (w *out) flag(b bool) *out {
	if b {
		return w.u8(1)
	}
	return w.u8(0)
}
func (w *out) vi(v int) *out {
	u := uint32(int32(v))
	for u >= 128 {
		w.b = append(w.b, byte(u)|128)
		u >>= 7
	}
	w.b = append(w.b, byte(u))
	return w
}

// ---- Verbindung

// cfb8 fehlt in Go, Minecraft verschlüsselt damit.
type cfb8 struct {
	b   cipher.Block
	reg [16]byte
	dec bool
}

func newCfb8(key, iv []byte, dec bool) *cfb8 {
	b, err := aes.NewCipher(key)
	if err != nil {
		panic(err)
	}
	c := &cfb8{b: b, dec: dec}
	copy(c.reg[:], iv)
	return c
}

func (c *cfb8) run(p []byte) {
	var t [16]byte
	for i, x := range p {
		c.b.Encrypt(t[:], c.reg[:])
		y := x ^ t[0]
		copy(c.reg[:], c.reg[1:])
		if c.reg[15] = y; c.dec {
			c.reg[15] = x
		}
		p[i] = y
	}
}

type mcConn struct {
	c        net.Conn
	r        *bufio.Reader
	dec, enc *cfb8
	pack     int // ab dieser Größe gepackt, -1: nie
	mu       sync.Mutex
}

func (c *mcConn) Read(p []byte) (int, error) {
	n, err := c.r.Read(p)
	if c.dec != nil {
		c.dec.run(p[:n])
	}
	return n, err
}

func (c *mcConn) readVi() (int, error) {
	v, one := 0, make([]byte, 1)
	for i := 0; i < 5; i++ {
		if _, err := io.ReadFull(c, one); err != nil {
			return 0, err
		}
		v |= int(one[0]&127) << (7 * i)
		if one[0] < 128 {
			return v, nil
		}
	}
	return 0, errors.New("Unlesbare Antwort vom Server")
}

func (c *mcConn) read() (int, *in, error) {
	c.c.SetReadDeadline(time.Now().Add(40 * time.Second))
	n, err := c.readVi()
	if err != nil {
		return 0, nil, err
	}
	if n < 1 || n > 1<<22 {
		return 0, nil, errors.New("Unlesbare Antwort vom Server")
	}
	b := make([]byte, n)
	if _, err = io.ReadFull(c, b); err != nil {
		return 0, nil, err
	}
	r := &in{b: b}
	if c.pack >= 0 {
		if size := r.vi(); size > 0 {
			if size > 1<<23 {
				return 0, nil, errors.New("Zu großes Paket")
			}
			z, err := zlib.NewReader(bytes.NewReader(r.b))
			if err != nil {
				return 0, nil, err
			}
			b = make([]byte, size)
			if _, err = io.ReadFull(z, b); err != nil {
				return 0, nil, err
			}
			r = &in{b: b}
		}
	}
	return r.vi(), r, nil
}

func (c *mcConn) send(id int, w *out) error {
	body := (&out{}).vi(id)
	if w != nil {
		body.raw(w.b)
	}
	c.mu.Lock()
	defer c.mu.Unlock()
	b := body.b
	if c.pack >= 0 {
		if len(b) >= c.pack {
			var z bytes.Buffer
			q := zlib.NewWriter(&z)
			q.Write(b)
			q.Close()
			b = (&out{}).vi(len(b)).raw(z.Bytes()).b
		} else {
			b = (&out{}).vi(0).raw(b).b
		}
	}
	b = (&out{}).arr(b).b
	if c.enc != nil {
		c.enc.run(b)
	}
	c.c.SetWriteDeadline(time.Now().Add(15 * time.Second))
	_, err := c.c.Write(b)
	return err
}

func split(host string) (string, int) {
	host = strings.TrimSpace(host)
	if h, p, err := net.SplitHostPort(host); err == nil {
		if n, err := strconv.Atoi(p); err == nil && n > 0 && n < 65536 {
			return h, n
		}
	}
	return host, 0
}

func dial(host string, proto, intent int) (*mcConn, error) {
	h, p := split(host)
	to, port := h, p
	if port == 0 {
		port = 25565
		if net.ParseIP(h) == nil {
			if _, l, err := net.LookupSRV("minecraft", "tcp", h); err == nil && len(l) > 0 {
				to, port = strings.TrimSuffix(l[0].Target, "."), int(l[0].Port)
			}
		}
	}
	c, err := net.DialTimeout("tcp", net.JoinHostPort(to, strconv.Itoa(port)), 12*time.Second)
	if err != nil {
		return nil, errors.New("Server nicht erreichbar")
	}
	m := &mcConn{c: c, r: bufio.NewReaderSize(c, 1<<16), pack: -1}
	if err := m.send(0, (&out{}).vi(proto).str(h).i16(port).vi(intent)); err != nil {
		c.Close()
		return nil, err
	}
	return m, nil
}

// pick fragt den Server nach seiner Version und nimmt die passende von unseren.
func pick(host string) (mcVer, error) {
	last := mcVers[len(mcVers)-1]
	c, err := dial(host, last.proto, 1)
	if err != nil {
		return last, err
	}
	defer c.c.Close()
	c.send(0, nil)
	_, r, err := c.read()
	if err != nil {
		return last, nil // Manche Server antworten darauf nicht, dann einfach versuchen
	}
	var s struct{ Version struct{ Protocol int } }
	json.Unmarshal([]byte(r.str()), &s)
	best := last
	for _, x := range mcVers {
		if x.proto == s.Version.Protocol {
			return x, nil
		}
		if abs(x.proto-s.Version.Protocol) < abs(best.proto-s.Version.Protocol) {
			best = x
		}
	}
	return best, nil
}

func abs(i int) int {
	if i < 0 {
		return -i
	}
	return i
}

// ---- Anmelden am Server

type kicked struct{ why string }

func (k kicked) Error() string { return k.why }

func offlineID(name string) []byte { // so rechnet ein Server ohne Kontoprüfung
	return md5v3("OfflinePlayer:" + name)
}

// login geht bis zum Ende der Anmeldung. join meldet den Beitritt bei Mojang an.
func (c *mcConn) login(v mcVer, name string, id []byte, cookies map[string][]byte, join func(hash string) error) error {
	if err := c.send(0, (&out{}).str(name).raw(id)); err != nil {
		return err
	}
	var next *session
	limit := -1
	apply := func(opt byte, answer int) error {
		if opt&1 != 0 {
			if next == nil {
				return errors.New("Verschlüsselung ohne Schlüssel")
			}
			c.dec = newCfb8(next.in, next.ivIn, true)
		}
		packIn := c.pack
		if opt&2 != 0 {
			packIn = limit
		}
		if err := c.send(answer, nil); err != nil {
			return err
		}
		c.mu.Lock()
		if opt&1 != 0 {
			c.enc = newCfb8(next.out, next.ivOut, false)
		}
		c.pack = packIn
		c.mu.Unlock()
		return nil
	}
	for {
		n, r, err := c.read()
		if err != nil {
			return err
		}
		switch n {
		case 0:
			var j any
			json.Unmarshal([]byte(r.str()), &j)
			return kicked{flat(j)}
		case 1:
			if v.proto >= 778 {
				salt, sid, key, auth := r.i64(), r.str(), r.bytes(), r.flag()
				if next, err = exchange(name, sid, v.proto, salt, key, auth); err != nil {
					return err
				}
				if auth {
					if err = join(next.hash); err != nil {
						return err
					}
				}
				err = c.send(1, (&out{}).arr(next.pub).raw(next.sign))
			} else {
				sid, key, token, auth := r.str(), r.bytes(), r.bytes(), r.flag()
				pub, e := x509.ParsePKIXPublicKey(key)
				rk, ok := pub.(*rsa.PublicKey)
				if e != nil || !ok {
					return errors.New("Der Server schickt keinen gültigen Schlüssel")
				}
				s := make([]byte, 16)
				rand.Read(s)
				if auth {
					if err = join(oldHash(sid, s, key)); err != nil {
						return err
					}
				}
				a, e1 := rsa.EncryptPKCS1v15(rand.Reader, rk, s)
				b, e2 := rsa.EncryptPKCS1v15(rand.Reader, rk, token)
				if e1 != nil || e2 != nil {
					return errors.New("Verschlüsseln ging nicht")
				}
				if err = c.send(1, (&out{}).arr(a).arr(b)); err == nil {
					c.dec = newCfb8(s, s, true)
					c.mu.Lock()
					c.enc = newCfb8(s, s, false)
					c.mu.Unlock()
				}
			}
		case 2:
			if v.proto >= 778 {
				return apply(r.b[len(r.b)-1], 3)
			}
			return c.send(3, nil)
		case 3:
			limit = r.vi()
			if v.proto < 778 {
				c.mu.Lock()
				c.pack = limit
				c.mu.Unlock()
			}
		case 4:
			err = c.send(2, (&out{}).vi(r.vi()).flag(false))
		case 5:
			err = c.send(4, cookie(cookies, r.str()))
		case 6:
			err = apply(r.u8(), 5)
		}
		if err != nil {
			return err
		}
	}
}

func cookie(m map[string][]byte, key string) *out {
	w := (&out{}).str(key)
	if b, ok := m[key]; ok {
		return w.flag(true).arr(b)
	}
	return w.flag(false)
}

// oldHash ist der Beitritts-Hash bis 26.3: SHA-1 als Zahl mit Vorzeichen.
func oldHash(sid string, secret, key []byte) string {
	h := sha1.New()
	io.WriteString(h, sid)
	h.Write(secret)
	h.Write(key)
	s := h.Sum(nil)
	n := new(big.Int).SetBytes(s)
	if s[0] >= 128 {
		n.Sub(n, new(big.Int).Lsh(big.NewInt(1), 160))
	}
	return n.Text(16)
}

// session sind die Schlüssel ab 26.4 (X25519 statt RSA).
type session struct {
	in, out, ivIn, ivOut, pub, sign []byte
	hash                            string
}

var derHead = []byte{0x30, 0x2a, 0x30, 5, 6, 3, 0x2b, 0x65, 0x6e, 3, 0x21, 0}

func exchange(name, sid string, proto int, salt int64, peer []byte, auth bool) (*session, error) {
	bad := errors.New("Der Server schickt keinen gültigen Schlüssel")
	if len(peer) != 44 || !bytes.Equal(peer[:12], derHead) {
		return nil, bad
	}
	pk, err := ecdh.X25519().NewPublicKey(peer[12:])
	if err != nil {
		return nil, bad
	}
	own, err := ecdh.X25519().GenerateKey(rand.Reader)
	if err != nil {
		return nil, err
	}
	secret, err := own.ECDH(pk)
	if err != nil {
		return nil, bad
	}
	return derive(name, sid, proto, salt, peer, append(append([]byte{}, derHead...), own.PublicKey().Bytes()...), secret, auth)
}

func derive(name, sid string, proto int, salt int64, peer, pub, secret []byte, auth bool) (*session, error) {
	s := (&out{}).i64(salt).i64(3195254534265565831).i64(8302438179253405948).i64(6794457759077931664)
	prk, err := hkdf.Extract(sha256.New, secret, s.b)
	if err != nil {
		return nil, err
	}
	who := "a=" + sid + ";b=" + name
	key := func(info string, n int) []byte { b, _ := hkdf.Expand(sha256.New, prk, info, n); return b }
	k := &session{pub: pub, in: key(fmt.Sprint("a_to_b;", who, ";protocol=", proto), 16), out: key(fmt.Sprint("b_to_a;", who, ";protocol=", proto), 16)}
	m := hmac.New(sha256.New, key("authenticate;"+who, 32))
	m.Write(peer)
	m.Write([]byte{43})
	m.Write(pub)
	k.hash = base32.HexEncoding.EncodeToString(m.Sum(nil)[:25])
	a := byte(2)
	if auth {
		a = 1
	}
	m = hmac.New(sha256.New, key("verify;"+who, 32))
	m.Write((&out{}).i32(int32(proto)).u8(43).i64(salt).u8(43).u8(a).u8(43).raw([]byte(sid)).u8(43).raw(peer).u8(43).raw([]byte(name)).u8(43).raw(pub).b)
	k.sign = m.Sum(nil)
	seed := int32(1) // Arrays.hashCode
	for _, b := range k.sign {
		seed = seed*31 + int32(int8(b))
	}
	j := (uint64(int64(seed)) ^ 0x5DEECE66D) & (1<<48 - 1) // java.util.Random
	iv := func() []byte {
		w := []byte{}
		for i := 0; i < 4; i++ {
			j = (j*0x5DEECE66D + 11) & (1<<48 - 1)
			w = binary.LittleEndian.AppendUint32(w, uint32(j>>16))
		}
		return w
	}
	k.ivIn = iv()
	k.ivOut = iv()
	return k, nil
}

// ---- Texte

// nbt liest einen Wert; Texte kommen so statt als JSON.
func (r *in) nbt(kind byte, deep int) any {
	if deep > 64 || r.bad {
		r.bad = true
		return nil
	}
	short := func() string { return string(r.take(int(uint16(r.i16())))) }
	switch kind {
	case 1:
		return float64(int8(r.u8()))
	case 2:
		return float64(r.i16())
	case 3:
		return float64(r.i32())
	case 4:
		return float64(r.i64())
	case 5:
		return float64(r.f32())
	case 6:
		return r.f64()
	case 7, 11, 12:
		n := int(r.i32())
		r.take(n * map[byte]int{7: 1, 11: 4, 12: 8}[kind])
	case 8:
		return short()
	case 9:
		k, n, l := r.u8(), int(r.i32()), []any{}
		for i := 0; i < n && !r.bad; i++ {
			l = append(l, r.nbt(k, deep+1))
		}
		return l
	case 10:
		m := map[string]any{}
		for !r.bad {
			k := r.u8()
			if k == 0 {
				break
			}
			n := short()
			m[n] = r.nbt(k, deep+1)
		}
		return m
	}
	return nil
}

func (r *in) text() string { return flat(r.nbt(r.u8(), 0)) }

var words = map[string]string{
	"chat.type.text": "<%s> %s", "chat.type.announcement": "[%s] %s", "chat.type.emote": "* %s %s", "commands.message.display.incoming": "%s flüstert dir: %s",
	"multiplayer.player.joined": "%s ist beigetreten", "multiplayer.player.left": "%s ist gegangen",
	"multiplayer.disconnect.duplicate_login": "Von einem anderen Ort angemeldet", "multiplayer.disconnect.not_whitelisted": "Du stehst nicht auf der Whitelist",
	"multiplayer.disconnect.unverified_username": "Dieser Server braucht ein echtes Microsoft-Konto", "multiplayer.disconnect.flying": "Der Server hat Fliegen erkannt",
	"multiplayer.disconnect.server_shutdown": "Der Server wurde beendet", "multiplayer.disconnect.kicked": "Vom Server gekickt", "multiplayer.disconnect.banned": "Du bist auf diesem Server gebannt",
	"multiplayer.disconnect.banned.reason": "Gebannt: %s", "multiplayer.disconnect.server_full": "Der Server ist voll", "multiplayer.disconnect.idling": "Zu lange nichts getan",
	"multiplayer.disconnect.outdated_client": "Der Server will Version %s", "multiplayer.disconnect.incompatible": "Der Server will Version %s", "disconnect.timeout": "Zeit abgelaufen",
	"multiplayer.disconnect.invalid_player_movement": "Der Server mochte die Bewegung nicht", "command.unknown.command": "Unbekannter Befehl", "command.context.here": " (hier)", "command.unknown.argument": "Falsche Angabe im Befehl",
	"multiplayer.disconnect.authservers_down": "Die Kontoprüfung von Mojang ist gerade nicht erreichbar", "disconnect.spam": "Zu viel geschrieben", "multiplayer.disconnect.slow_login": "Anmeldung hat zu lange gedauert",
}

func flat(v any) string {
	switch t := v.(type) {
	case string:
		return clean(t)
	case []any:
		s := ""
		for _, x := range t {
			s += flat(x)
		}
		return s
	case map[string]any:
		s, _ := t["text"].(string)
		if e, ok := t[""]; ok {
			s += flat(e)
		}
		s = clean(s)
		if k, ok := t["translate"].(string); ok {
			with, _ := t["with"].([]any)
			f := words[k]
			if f == "" && strings.HasPrefix(k, "death.") && len(with) > 0 {
				f, with = "%s ist gestorben", with[:1]
			}
			if f == "" {
				if f, _ = t["fallback"].(string); f == "" {
					f = k + strings.Repeat(" %s", len(with))
				}
			}
			for _, x := range with {
				f = strings.Replace(f, "%s", flat(x), 1)
			}
			s += f
		}
		if e, ok := t["extra"]; ok {
			s += flat(e)
		}
		return s
	case float64:
		return strconv.FormatFloat(t, 'f', -1, 64)
	}
	return ""
}

// clean nimmt Farbzeichen und Steuerzeichen heraus.
func clean(s string) string {
	var b strings.Builder
	skip := false
	for _, r := range s {
		if skip {
			skip = false
			continue
		}
		if r == '§' {
			skip = true
		} else if r == '\n' {
			b.WriteByte(' ')
		} else if r >= 32 {
			b.WriteRune(r)
		}
	}
	return b.String()
}
