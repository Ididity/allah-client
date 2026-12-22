package main

import (
	"encoding/base64"
	"errors"
	"syscall"
	"unsafe"
)

var crypt32 = syscall.NewLazyDLL("crypt32.dll")

type blob struct {
	n uint32
	p *byte
}

// crypt lässt Windows verschlüsseln: Nur dieser Windows-Benutzer auf diesem PC kann es wieder lesen.
func crypt(name string, b []byte) ([]byte, error) {
	if len(b) == 0 {
		return nil, errors.New("leer")
	}
	from, to := blob{uint32(len(b)), &b[0]}, blob{}
	if call(crypt32, name, ptr(&from), 0, 0, 0, 0, 1, ptr(&to)) == 0 || to.p == nil {
		return nil, errors.New("Windows konnte den Schlüssel nicht schützen")
	}
	r := append([]byte{}, unsafe.Slice(to.p, to.n)...)
	call(kernel32, "LocalFree", ptr(to.p))
	return r, nil
}

func seal(s string) (string, error) {
	b, err := crypt("CryptProtectData", []byte(s))
	return base64.StdEncoding.EncodeToString(b), err
}

func unseal(s string) (string, error) {
	b, err := base64.StdEncoding.DecodeString(s)
	if err == nil {
		b, err = crypt("CryptUnprotectData", b)
	}
	return string(b), err
}
