#!/bin/sh
# Odswieza wzorce testow z kodu SupLans. Uzycie: narzedzia/wzorce.sh ../SupLans
set -e
S=$(cd "$1" && pwd); cd "$(dirname "$0")/.."
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
for f in srpc proto lck; do gcc -O1 -w -DSUPLA_DEVICE -I"$S/src" -I"$S/src/supla_common" -c "$S/src/supla_common/$f.c" -o "$T/$f.o"; done
g++ -O1 -w -DSUPLA_DEVICE -I"$S/src" -I"$S/src/supla_common" -o "$T/wzorce" narzedzia/wzorce.cpp "$S/src/supla_proto.cpp" "$S/src/channels.cpp" "$S/src/announce.cpp" "$T"/*.o -lpthread
"$T/wzorce" > core/src/test/resources/wzorce.tsv
wc -l core/src/test/resources/wzorce.tsv
