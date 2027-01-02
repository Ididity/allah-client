package main

import (
	"bytes"
	"errors"
	"image"
	"image/color"
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"syscall"
	"time"
	"unsafe"
)

var (
	user32    = syscall.NewLazyDLL("user32.dll")
	gdi32     = syscall.NewLazyDLL("gdi32.dll")
	ole32     = syscall.NewLazyDLL("ole32.dll")
	shell32   = syscall.NewLazyDLL("shell32.dll")
	dwmapi    = syscall.NewLazyDLL("dwmapi.dll")
	defProc   = user32.NewProc("DefWindowProcW")
	inval     = user32.NewProc("InvalidateRect")
	setCur    = user32.NewProc("SetCursor")
	capture   = user32.NewProc("SetCapture")
	uncapture = user32.NewProc("ReleaseCapture")
)

const className = "MethodClientFenster"

type wndClass struct {
	size, style                        uint32
	proc                               uintptr
	clsExtra, wndExtra                 int32
	instance, icon, cursor, background uintptr
	menu, name                         *uint16
	iconSm                             uintptr
}

type rect struct{ left, top, right, bottom int32 }

type message struct {
	hwnd    uintptr
	message uint32
	w, l    uintptr
	time    uint32
	x, y    int32
	private uint32
}

type paintStruct struct {
	dc      uintptr
	erase   int32
	r       rect
	restore int32
	update  int32
	rgb     [32]byte
}

type win struct {
	h           uintptr
	v           *view
	scale       float64
	hand, arrow uintptr
	img         *image.RGBA
	bgr         []byte
	down        string
	track       bool
	bar         color.RGBA
}

func w16(s string) *uint16 { p, _ := syscall.UTF16PtrFromString(s); return p }

func call(d *syscall.LazyDLL, name string, a ...uintptr) uintptr {
	p := d.NewProc(name)
	if p.Find() != nil {
		return 0
	}
	r, _, _ := p.Call(a...)
	return r
}

func ptr[T any](p *T) uintptr { return uintptr(unsafe.Pointer(p)) }

// window zeigt das eigene Fenster und kehrt zurück, wenn es zu ist. false: Windows gab uns keins.
func window(app *App) bool {
	runtime.LockOSThread()
	name := w16(className)
	one, _, e := kernel32.NewProc("CreateMutexW").Call(0, 0, ptr(w16(`Local\MethodClientApp`)))
	if e == syscall.Errno(183) {
		// Läuft schon: das vorhandene Fenster nach vorne holen
		if h := call(user32, "FindWindowW", ptr(name), 0); h != 0 {
			call(user32, "ShowWindow", h, 9)
			call(user32, "SetForegroundWindow", h)
			return true
		}
	}
	call(user32, "SetProcessDpiAwarenessContext", ^uintptr(3)) // je Bildschirm scharf
	inst := call(kernel32, "GetModuleHandleW", 0)
	g := &win{scale: 1, hand: call(user32, "LoadCursorW", 0, 32649), arrow: call(user32, "LoadCursorW", 0, 32512)}
	icon := call(user32, "LoadIconW", inst, ptr(w16("APP")))
	c := wndClass{proc: syscall.NewCallback(g.proc), instance: inst, icon: icon, iconSm: icon, name: name}
	c.size = uint32(unsafe.Sizeof(c))
	if call(user32, "RegisterClassExW", ptr(&c)) == 0 {
		return false
	}
	g.v = newView(app, func() { inval.Call(g.h, 0, 0) })
	g.v.setup = setupLabel()
	clipGet, clipSet = func() string { return clipRead(g.h) }, func(s string) { clipWrite(g.h, s) }
	g.v.afk.all.ring = func() {
		call(user32, "MessageBeep", 0x30)
		call(user32, "FlashWindow", g.h, 1)
	}
	const def = 0x80000000
	g.h = call(user32, "CreateWindowExW", 0, ptr(name), ptr(w16("Method Client")), 0x00CF0000, def, def, 760, 660, 0, 0, inst, 0)
	if g.h == 0 {
		return false
	}
	if d := call(user32, "GetDpiForWindow", g.h); d >= 96 {
		g.scale = float64(d) / 96
	}
	on := uint32(1)
	call(dwmapi, "DwmSetWindowAttribute", g.h, 20, ptr(&on), 4) // dunkle Titelleiste
	g.place()
	// Beim Öffnen wachsen die Kristalle, außer Windows soll nichts bewegen
	move := uint32(1)
	call(user32, "SystemParametersInfoW", 0x1042, 0, ptr(&move), 0)
	if move != 0 {
		g.v.born = time.Now()
		go func() {
			for time.Since(g.v.born) < 1300*time.Millisecond {
				inval.Call(g.h, 0, 0)
				time.Sleep(33 * time.Millisecond)
			}
		}()
	}
	call(user32, "ShowWindow", g.h, 1)
	call(user32, "SetForegroundWindow", g.h)
	go g.v.watch()
	if self, err := os.Executable(); err == nil && version != "" {
		g.v.restart = func() error {
			// Erst die Sperre lösen, sonst holt die neue App nur dieses Fenster nach vorne
			call(kernel32, "CloseHandle", one)
			call(user32, "SetWindowTextW", g.h, ptr(w16("Method Client wird neu gestartet")))
			c := exec.Command(self, os.Args[1:]...)
			c.Dir = filepath.Dir(self)
			if err := c.Start(); err != nil {
				return err
			}
			app.handOver(c.Process.Pid)
			os.Exit(0)
			return nil
		}
		go g.v.updates(self, []string{home()}, g.v.restart)
	}
	var m message
	for int32(call(user32, "GetMessageW", ptr(&m), 0, 0, 0)) > 0 {
		call(user32, "TranslateMessage", ptr(&m))
		call(user32, "DispatchMessageW", ptr(&m))
	}
	return true
}

// place: mittig, nie größer als der freie Bildschirm.
func (g *win) place() {
	var r rect
	if call(user32, "SystemParametersInfoW", 0x30, 0, ptr(&r), 0) == 0 {
		return
	}
	w, h := min(int32(760*g.scale), r.right-r.left), min(int32(660*g.scale), r.bottom-r.top)
	call(user32, "SetWindowPos", g.h, 0, uintptr(r.left+(r.right-r.left-w)/2), uintptr(r.top+(r.bottom-r.top-h)/2), uintptr(w), uintptr(h), 0x14)
}

func (g *win) pos(l uintptr) (float64, float64) {
	return float64(int16(l)) / g.scale, float64(int16(l>>16)) / g.scale
}

func (g *win) proc(h, msg, w, l uintptr) uintptr {
	switch msg {
	case 0x0F: // WM_PAINT
		g.paint(h)
		return 0
	case 0x14: // WM_ERASEBKGND
		return 1
	case 0x05: // WM_SIZE
		inval.Call(h, 0, 0)
	case 0x24: // WM_GETMINMAXINFO
		m := (*[10]int32)(unsafe.Pointer(l))
		m[6], m[7] = int32(520*g.scale), int32(420*g.scale)
		return 0
	case 0x2E0: // WM_DPICHANGED
		g.scale = float64(w&0xffff) / 96
		r := (*rect)(unsafe.Pointer(l))
		call(user32, "SetWindowPos", h, 0, uintptr(r.left), uintptr(r.top), uintptr(r.right-r.left), uintptr(r.bottom-r.top), 0x14)
		return 0
	case 0x200: // WM_MOUSEMOVE
		if !g.track {
			t := struct {
				size, flags uint32
				h           uintptr
				time        uint32
			}{24, 2, h, 0}
			g.track = call(user32, "TrackMouseEvent", ptr(&t)) != 0
		}
		c := g.arrow
		if g.v.move(g.pos(l)) {
			c = g.hand
		}
		setCur.Call(c)
		return 0
	case 0x2A3: // WM_MOUSELEAVE
		g.track = false
		g.v.move(-1, -1)
		return 0
	case 0x201: // WM_LBUTTONDOWN
		g.v.blur()
		g.down = ""
		if b := g.v.at(g.pos(l)); b != nil {
			g.down = b.id
		}
		capture.Call(h)
		return 0
	case 0x202: // WM_LBUTTONUP
		uncapture.Call()
		if b := g.v.at(g.pos(l)); b != nil && b.id == g.down {
			b.run()
		}
		g.down = ""
		return 0
	case 0x20A: // WM_MOUSEWHEEL
		g.v.scroll -= float64(int16(w>>16)) / 120 * 60
		inval.Call(h, 0, 0)
		return 0
	case 0x102: // WM_CHAR
		if w >= 32 && w != 127 {
			g.v.insert(string(rune(w)))
		}
		return 0
	case 0x100: // WM_KEYDOWN
		if g.v.key(w, int16(call(user32, "GetKeyState", 17)) < 0 && int16(call(user32, "GetKeyState", 18)) >= 0) {
			return 0
		}
		switch w {
		case 9:
			step := 1
			if int16(call(user32, "GetKeyState", 16)) < 0 {
				step = -1
			}
			g.v.tab(step)
		case 13, 32:
			g.v.enter()
		case 40, 34:
			g.v.scroll += 60
			inval.Call(h, 0, 0)
		case 38, 33:
			g.v.scroll -= 60
			inval.Call(h, 0, 0)
		}
		return 0
	case 0x02: // WM_DESTROY
		call(user32, "PostQuitMessage", 0)
		return 0
	}
	r, _, _ := defProc.Call(h, msg, w, l)
	return r
}

func clipRead(h uintptr) string {
	if call(user32, "OpenClipboard", h) == 0 {
		return ""
	}
	defer call(user32, "CloseClipboard")
	m := call(user32, "GetClipboardData", 13)
	if m == 0 {
		return ""
	}
	size := call(kernel32, "GlobalSize", m) / 2
	p := call(kernel32, "GlobalLock", m)
	if p == 0 || size == 0 {
		return ""
	}
	defer call(kernel32, "GlobalUnlock", m)
	return syscall.UTF16ToString(unsafe.Slice((*uint16)(unsafe.Pointer(p)), min(size, 1<<16)))
}

func clipWrite(h uintptr, s string) {
	u, err := syscall.UTF16FromString(s)
	if err != nil || call(user32, "OpenClipboard", h) == 0 {
		return
	}
	defer call(user32, "CloseClipboard")
	call(user32, "EmptyClipboard")
	m := call(kernel32, "GlobalAlloc", 2, uintptr(len(u)*2))
	if p := call(kernel32, "GlobalLock", m); p != 0 {
		copy(unsafe.Slice((*uint16)(unsafe.Pointer(p)), len(u)), u)
		call(kernel32, "GlobalUnlock", m)
		call(user32, "SetClipboardData", 13, m)
	}
}

func (g *win) paint(h uintptr) {
	var ps paintStruct
	dc := call(user32, "BeginPaint", h, ptr(&ps))
	defer call(user32, "EndPaint", h, ptr(&ps))
	var r rect
	call(user32, "GetClientRect", h, ptr(&r))
	w, ht := int(r.right), int(r.bottom)
	if w <= 0 || ht <= 0 {
		return
	}
	if g.img == nil || g.img.Rect.Dx() != w || g.img.Rect.Dy() != ht {
		g.img, g.bgr = image.NewRGBA(image.Rect(0, 0, w, ht)), make([]byte, w*ht*4)
	}
	g.v.draw(g.img, g.scale)
	// Die Titelleiste hat die Farbe vom Himmel darunter, ab Windows 11
	if c := g.img.RGBAAt(0, 0); g.v.scroll == 0 && c != g.bar {
		g.bar = c
		bar := uint32(c.B)<<16 | uint32(c.G)<<8 | uint32(c.R)
		call(dwmapi, "DwmSetWindowAttribute", g.h, 35, ptr(&bar), 4)
	}
	for i := 0; i < len(g.bgr); i += 4 {
		g.bgr[i], g.bgr[i+1], g.bgr[i+2], g.bgr[i+3] = g.img.Pix[i+2], g.img.Pix[i+1], g.img.Pix[i], 255
	}
	head := struct {
		size          uint32
		w, h          int32
		planes, bits  uint16
		comp, bytes   uint32
		xp, yp        int32
		used, needful uint32
	}{40, int32(w), -int32(ht), 1, 32, 0, 0, 0, 0, 0, 0}
	call(gdi32, "SetDIBitsToDevice", dc, 0, 0, uintptr(w), uintptr(ht), 0, 0, 0, uintptr(ht), ptr(&g.bgr[0]), ptr(&head), 0)
}

func home() string {
	return filepath.Join(os.Getenv("LOCALAPPDATA"), "Programs", "Method Client", "Method Client.exe")
}

// setupLabel: Knopf nur zeigen, wenn die App noch nicht abgelegt ist oder dort eine andere Fassung liegt.
func setupLabel() string {
	self, err := os.Executable()
	if err != nil || os.Getenv("LOCALAPPDATA") == "" {
		return ""
	}
	a, err := os.Stat(home())
	if err != nil {
		return "Installieren"
	}
	if b, err := os.Stat(self); err != nil || os.SameFile(a, b) {
		return ""
	}
	x, _ := os.ReadFile(home())
	y, _ := os.ReadFile(self)
	if bytes.Equal(x, y) {
		return ""
	}
	return "App aktualisieren"
}

// install legt eine Kopie in den Programme-Ordner des Benutzers und zwei Verknüpfungen an. Keine Admin-Rechte nötig.
func install() error {
	self, err := os.Executable()
	if err != nil {
		return err
	}
	b, err := os.ReadFile(self)
	if err != nil {
		return err
	}
	to := home()
	if err := os.MkdirAll(filepath.Dir(to), 0o755); err != nil {
		return err
	}
	if err := write(to, b); err != nil {
		return errors.New("Die App ließ sich nicht ablegen: " + err.Error())
	}
	runtime.LockOSThread()
	defer runtime.UnlockOSThread()
	if r := int32(call(ole32, "CoInitializeEx", 0, 2)); r >= 0 {
		defer call(ole32, "CoUninitialize")
	}
	for _, id := range []syscall.GUID{
		{Data1: 0xB4BFCC3A, Data2: 0xDB2C, Data3: 0x424C, Data4: [8]byte{0xB0, 0x29, 0x7F, 0xE9, 0x9A, 0x87, 0xC6, 0x41}}, // Desktop
		{Data1: 0xA77F5D77, Data2: 0x2E2B, Data3: 0x44C3, Data4: [8]byte{0xA6, 0xA2, 0xAB, 0xA6, 0x01, 0x05, 0x4A, 0x51}}, // Startmenü
	} {
		var p *uint16
		if call(shell32, "SHGetKnownFolderPath", ptr(&id), 0, 0, ptr(&p)) != 0 || p == nil {
			return errors.New("Desktop oder Startmenü nicht gefunden")
		}
		dir := syscall.UTF16ToString((*[32768]uint16)(unsafe.Pointer(p))[:])
		call(ole32, "CoTaskMemFree", ptr(p))
		if err := shortcut(to, filepath.Join(dir, "Method Client.lnk")); err != nil {
			return err
		}
	}
	return nil
}

type comObject struct{ table *[32]uintptr }

func (o *comObject) call(i int, a ...uintptr) int32 {
	r, _, _ := syscall.SyscallN(o.table[i], append([]uintptr{ptr(o)}, a...)...)
	return int32(r)
}

func shortcut(exe, lnk string) error {
	tail := [8]byte{0xC0, 0, 0, 0, 0, 0, 0, 0x46}
	cls := syscall.GUID{Data1: 0x00021401, Data4: tail}
	link := syscall.GUID{Data1: 0x000214F9, Data4: tail}
	file := syscall.GUID{Data1: 0x0000010B, Data4: tail}
	bad := errors.New("Die Verknüpfung ließ sich nicht anlegen")
	var o, f *comObject
	if int32(call(ole32, "CoCreateInstance", ptr(&cls), 0, 1, ptr(&link), ptr(&o))) < 0 || o == nil {
		return bad
	}
	defer o.call(2)
	if o.call(20, ptr(w16(exe))) < 0 || o.call(9, ptr(w16(filepath.Dir(exe)))) < 0 || o.call(17, ptr(w16(exe)), 0) < 0 || o.call(0, ptr(&file), ptr(&f)) < 0 || f == nil {
		return bad
	}
	defer f.call(2)
	if f.call(6, ptr(w16(lnk)), 1) < 0 {
		return bad
	}
	return nil
}
