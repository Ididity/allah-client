//go:build !windows

package main

import "encoding/base64"

// Ohne Windows schützt nur das Dateirecht 0600.
func seal(s string) (string, error) { return base64.StdEncoding.EncodeToString([]byte(s)), nil }

func unseal(s string) (string, error) {
	b, err := base64.StdEncoding.DecodeString(s)
	return string(b), err
}
