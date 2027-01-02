# taste.sh name xdotool-befehle... : schickt echte Tasten und Klicks an das offene Spiel. "bild datei" am Ende macht ein Bild
D=@ABLAGE@/live/offen-$1; shift; export DISPLAY=$(cat $D/disp); [ "$1" = bild ] || xdotool "$@"; [ "$1" = bild ] && import -window root $D/shots/$2.png; true
