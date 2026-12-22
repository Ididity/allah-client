//go:build !windows

package main

import (
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"strconv"
	"strings"
)

func hide(*exec.Cmd) {}

func processes() []proc {
	out := []proc{}
	if runtime.GOOS == "linux" {
		es, _ := filepath.Glob("/proc/[0-9]*/cmdline")
		for _, f := range es {
			b, _ := os.ReadFile(f)
			l := strings.Split(strings.TrimRight(string(b), "\x00"), "\x00")
			if !strings.HasPrefix(filepath.Base(l[0]), "java") {
				continue
			}
			d := filepath.Dir(f)
			pid, _ := strconv.Atoi(filepath.Base(d))
			exe, _ := os.Readlink(filepath.Join(d, "exe"))
			p := proc{pid: pid, exe: exe, line: strings.Join(l, " ")}
			if st, err := os.Stat(d); err == nil {
				p.start = st.ModTime().UnixNano()
			}
			out = append(out, p)
		}
		return out
	}
	b, _ := exec.Command("ps", "-axww", "-o", "pid=,command=").Output()
	for _, l := range strings.Split(string(b), "\n") {
		id, line, _ := strings.Cut(strings.TrimSpace(l), " ")
		i := strings.Index(line, "/bin/java ")
		if pid, err := strconv.Atoi(id); err == nil && i > 0 {
			out = append(out, proc{pid: pid, exe: line[:i] + "/bin/java", line: line, start: int64(pid)})
		}
	}
	return out
}
