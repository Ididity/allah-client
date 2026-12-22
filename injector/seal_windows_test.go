package main

import (
	"strings"
	"testing"
)

func TestSeal(t *testing.T) {
	s, err := seal("geheim")
	if err != nil || strings.Contains(s, "geheim") {
		t.Fatal(err)
	}
	if r, err := unseal(s); err != nil || r != "geheim" {
		t.Fatal(r, err)
	}
	clipWrite(0, "Zwischenablage ü")
	if c := clipRead(0); c != "Zwischenablage ü" {
		t.Fatal("Zwischenablage", c)
	}
}
