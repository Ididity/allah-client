package main

import (
	"os/exec"
	"strings"
	"syscall"
	"unsafe"
)

func hide(c *exec.Cmd) {
	c.SysProcAttr = &syscall.SysProcAttr{HideWindow: true, CreationFlags: 0x08000000}
}

var (
	kernel32  = syscall.NewLazyDLL("kernel32.dll")
	ntdll     = syscall.NewLazyDLL("ntdll.dll")
	imageName = kernel32.NewProc("QueryFullProcessImageNameW")
	read      = kernel32.NewProc("ReadProcessMemory")
	query     = ntdll.NewProc("NtQueryInformationProcess")
)

type unicode struct {
	length, max uint16
	buf         *uint16
}

// processes fragt Windows direkt, ohne Hilfsprogramme. Dafür reichen die normalen Rechte des Benutzers.
func processes() []proc {
	out := []proc{}
	s, err := syscall.CreateToolhelp32Snapshot(syscall.TH32CS_SNAPPROCESS, 0)
	if err != nil {
		return out
	}
	defer syscall.CloseHandle(s)
	var e syscall.ProcessEntry32
	e.Size = uint32(unsafe.Sizeof(e))
	for err = syscall.Process32First(s, &e); err == nil; err = syscall.Process32Next(s, &e) {
		n := strings.ToLower(syscall.UTF16ToString(e.ExeFile[:]))
		if n == "javaw.exe" || n == "java.exe" {
			if p, ok := details(e.ProcessID); ok {
				out = append(out, p)
			}
		}
	}
	return out
}

func details(pid uint32) (proc, bool) {
	h, err := syscall.OpenProcess(0x1000, false, pid) // PROCESS_QUERY_LIMITED_INFORMATION
	if err != nil {
		return proc{}, false
	}
	defer syscall.CloseHandle(h)
	p := proc{pid: int(pid)}
	path := make([]uint16, 32768)
	n := uint32(len(path))
	if r, _, _ := imageName.Call(uintptr(h), 0, uintptr(unsafe.Pointer(&path[0])), uintptr(unsafe.Pointer(&n))); r != 0 {
		p.exe = syscall.UTF16ToString(path[:n])
	}
	var c, x, k, u syscall.Filetime
	if syscall.GetProcessTimes(h, &c, &x, &k, &u) == nil {
		p.start = c.Nanoseconds()
	}
	if p.line = commandLine(h); p.line == "" {
		p.line = fromMemory(pid)
	}
	return p, p.line != ""
}

func commandLine(h syscall.Handle) string {
	buf := make([]uint64, 1<<14) // 128 KB, die längste Befehlszeile hat 64 KB
	var got uint32
	r, _, _ := query.Call(uintptr(h), 60, uintptr(unsafe.Pointer(&buf[0])), uintptr(len(buf)*8), uintptr(unsafe.Pointer(&got)))
	us := (*unicode)(unsafe.Pointer(&buf[0]))
	if r != 0 || us.buf == nil {
		return ""
	}
	return syscall.UTF16ToString(unsafe.Slice(us.buf, us.length/2))
}

// fromMemory liest die Befehlszeile aus dem Startblock des Prozesses, falls Windows sie nicht direkt herausgibt.
func fromMemory(pid uint32) string {
	h, err := syscall.OpenProcess(0x1000|0x10, false, pid) // zusätzlich PROCESS_VM_READ
	if err != nil {
		return ""
	}
	defer syscall.CloseHandle(h)
	get := func(at uintptr, to unsafe.Pointer, n uintptr) bool {
		var got uintptr
		r, _, _ := read.Call(uintptr(h), at, uintptr(to), n, uintptr(unsafe.Pointer(&got)))
		return r != 0 && got == n
	}
	var info [6]uintptr // PROCESS_BASIC_INFORMATION, [1] ist die Adresse des PEB
	if r, _, _ := query.Call(uintptr(h), 0, uintptr(unsafe.Pointer(&info[0])), unsafe.Sizeof(info), 0); r != 0 || info[1] == 0 {
		return ""
	}
	var params uintptr
	var us struct {
		length, max uint16
		buf         uintptr
	}
	if !get(info[1]+0x20, unsafe.Pointer(&params), 8) || !get(params+0x70, unsafe.Pointer(&us), unsafe.Sizeof(us)) || us.length < 2 {
		return ""
	}
	b := make([]uint16, us.length/2)
	if !get(us.buf, unsafe.Pointer(&b[0]), uintptr(us.length)) {
		return ""
	}
	return syscall.UTF16ToString(b)
}
