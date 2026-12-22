//go:build !windows

package main

import "errors"

func window(*App) bool { return false }

func install() error { return errors.New("Das geht nur unter Windows") }
