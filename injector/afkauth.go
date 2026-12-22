package main

import (
	"bytes"
	"context"
	"crypto/md5"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"net/http"
	"net/url"
	"strings"
	"time"
)

// Anmeldung mit dem Microsoft-Konto: Der Nutzer gibt auf microsoft.com einen Code ein. Das Passwort sieht diese App nie.

const liveApp, liveScope = "00000000402b5328", "service::user.auth.xboxlive.com::MBI_SSL"

// Im Test zeigen beide auf eine eigene Kontoprüfung.
var (
	sessions  = "https://sessionserver.mojang.com"
	discovery = "https://discovery.minecraftservices.com/minecraft/client"
)

// joinPage: Ab 26.4 steht die Adresse für den Beitritt in einem Verzeichnis von Mojang.
func joinPage(ctx context.Context, proto int) string {
	if proto >= 778 {
		var d struct {
			Discovery struct {
				Session struct {
					Endpoints map[string]struct{ URI string }
				}
			}
		}
		if _, err := ask(ctx, "GET", discovery, "", nil, nil, &d); err == nil {
			if u := d.Discovery.Session.Endpoints["join"].URI; strings.HasPrefix(u, "https://") || u != "" && strings.HasPrefix(u, sessions) {
				return u
			}
		}
	}
	return sessions + "/session/minecraft/join"
}

var web = &http.Client{Timeout: 20 * time.Second}

type account struct {
	Name, Token string
	ID          []byte
	until       time.Time
}

func md5v3(s string) []byte {
	h := md5.Sum([]byte(s))
	h[6], h[8] = h[6]&15|0x30, h[8]&63|0x80
	return h[:]
}

func ask(ctx context.Context, method, to, token string, form url.Values, body any, into any) (int, error) {
	var rd io.Reader
	kind := "application/json"
	if form != nil {
		rd, kind = strings.NewReader(form.Encode()), "application/x-www-form-urlencoded"
	} else if body != nil {
		b, _ := json.Marshal(body)
		rd = bytes.NewReader(b)
	}
	q, err := http.NewRequestWithContext(ctx, method, to, rd)
	if err != nil {
		return 0, err
	}
	q.Header.Set("Content-Type", kind)
	q.Header.Set("Accept", "application/json")
	if token != "" {
		q.Header.Set("Authorization", "Bearer "+token)
	}
	r, err := web.Do(q)
	if err != nil {
		return 0, errors.New("Keine Verbindung zu " + q.URL.Host)
	}
	defer r.Body.Close()
	b, _ := io.ReadAll(io.LimitReader(r.Body, 1<<20))
	if into != nil {
		json.Unmarshal(b, into)
	}
	return r.StatusCode, nil
}

type liveToken struct {
	Access  string `json:"access_token"`
	Refresh string `json:"refresh_token"`
	Error   string `json:"error"`
}

// signIn zeigt über show einen Code und wartet, bis er eingegeben ist. Zurück kommt der Schlüssel zum Merken.
func signIn(ctx context.Context, show func(code, page string)) (string, *account, error) {
	var d struct {
		User     string `json:"user_code"`
		Device   string `json:"device_code"`
		Page     string `json:"verification_uri"`
		Interval int    `json:"interval"`
		Expires  int    `json:"expires_in"`
	}
	st, err := ask(ctx, "POST", "https://login.live.com/oauth20_connect.srf", "", url.Values{"scope": {liveScope}, "client_id": {liveApp}, "response_type": {"device_code"}}, nil, &d)
	if err != nil {
		return "", nil, err
	}
	if st != 200 || d.User == "" {
		return "", nil, fmt.Errorf("Microsoft gibt gerade keinen Code aus (%d)", st)
	}
	show(d.User, d.Page)
	end := time.Now().Add(time.Duration(max(d.Expires, 60)) * time.Second)
	for time.Now().Before(end) {
		select {
		case <-ctx.Done():
			return "", nil, errors.New("Anmeldung abgebrochen")
		case <-time.After(time.Duration(max(d.Interval, 3)) * time.Second):
		}
		var t liveToken
		_, err = ask(ctx, "POST", "https://login.live.com/oauth20_token.srf?client_id="+liveApp, "", url.Values{"client_id": {liveApp}, "device_code": {d.Device}, "grant_type": {"urn:ietf:params:oauth:grant-type:device_code"}}, nil, &t)
		if t.Access != "" {
			a, err := minecraft(ctx, t.Access)
			return t.Refresh, a, err
		}
		if err == nil && t.Error != "authorization_pending" && t.Error != "slow_down" {
			return "", nil, errors.New("Microsoft hat die Anmeldung abgelehnt")
		}
	}
	return "", nil, errors.New("Der Code ist abgelaufen")
}

func renew(ctx context.Context, refresh string) (string, *account, error) {
	var t liveToken
	if _, err := ask(ctx, "POST", "https://login.live.com/oauth20_token.srf", "", url.Values{"scope": {liveScope}, "client_id": {liveApp}, "grant_type": {"refresh_token"}, "refresh_token": {refresh}}, nil, &t); err != nil {
		return refresh, nil, err
	}
	if t.Access == "" {
		return refresh, nil, errLogin
	}
	if t.Refresh != "" {
		refresh = t.Refresh
	}
	a, err := minecraft(ctx, t.Access)
	return refresh, a, err
}

var errLogin = errors.New("Bitte neu mit Microsoft anmelden")

func minecraft(ctx context.Context, live string) (*account, error) {
	type m = map[string]any
	var x struct {
		Token  string
		XErr   int64
		Claims struct {
			Xui []struct{ Uhs string }
		} `json:"DisplayClaims"`
	}
	if st, err := ask(ctx, "POST", "https://user.auth.xboxlive.com/user/authenticate", "", nil, m{"RelyingParty": "http://auth.xboxlive.com", "TokenType": "JWT",
		"Properties": m{"AuthMethod": "RPS", "SiteName": "user.auth.xboxlive.com", "RpsTicket": "t=" + live}}, &x); err != nil {
		return nil, err
	} else if x.Token == "" {
		return nil, fmt.Errorf("Xbox-Anmeldung ging nicht (%d)", st)
	}
	user := x.Token
	x.Token = ""
	if st, err := ask(ctx, "POST", "https://xsts.auth.xboxlive.com/xsts/authorize", "", nil, m{"RelyingParty": "rp://api.minecraftservices.com/", "TokenType": "JWT",
		"Properties": m{"SandboxId": "RETAIL", "UserTokens": []string{user}}}, &x); err != nil {
		return nil, err
	} else if x.Token == "" || len(x.Claims.Xui) == 0 {
		switch x.XErr {
		case 2148916233:
			return nil, errors.New("Dieses Konto hat noch kein Xbox-Profil")
		case 2148916238:
			return nil, errors.New("Kinderkonto: Ein Erwachsener muss es erst in eine Familie aufnehmen")
		}
		return nil, fmt.Errorf("Xbox-Anmeldung ging nicht (%d, %d)", st, x.XErr)
	}
	var t struct {
		Access  string `json:"access_token"`
		Expires int    `json:"expires_in"`
	}
	if st, err := ask(ctx, "POST", "https://api.minecraftservices.com/authentication/login_with_xbox", "", nil, m{"identityToken": "XBL3.0 x=" + x.Claims.Xui[0].Uhs + ";" + x.Token}, &t); err != nil {
		return nil, err
	} else if t.Access == "" {
		return nil, fmt.Errorf("Minecraft-Anmeldung ging nicht (%d)", st)
	}
	var p struct{ ID, Name string }
	if _, err := ask(ctx, "GET", "https://api.minecraftservices.com/minecraft/profile", t.Access, nil, nil, &p); err != nil {
		return nil, err
	}
	id, _ := hex.DecodeString(p.ID)
	if p.Name == "" || len(id) != 16 {
		return nil, errors.New("Auf diesem Konto ist kein Minecraft Java")
	}
	return &account{Name: p.Name, Token: t.Access, ID: id, until: time.Now().Add(time.Duration(t.Expires)*time.Second - 5*time.Minute)}, nil
}

func (a *account) join(ctx context.Context, proto int, hash string) error {
	st, err := ask(ctx, "POST", joinPage(ctx, proto), "", nil, map[string]string{"accessToken": a.Token, "selectedProfile": hex.EncodeToString(a.ID), "serverId": hash}, nil)
	if err == nil && st != 204 && st != 200 {
		a.until = time.Time{}
		err = fmt.Errorf("Mojang lässt den Beitritt nicht zu (%d)", st)
	}
	return err
}
