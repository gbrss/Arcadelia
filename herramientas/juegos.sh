#!/bin/sh
# Vuelve a compilar los juegos incluidos desde su código fuente (submódulos).
# Necesita make, python3 con Pillow y cc65 (ca65 y ld65).
set -e
cd "$(dirname "$0")/.."
destino=$PWD/app/src/androidMain/assets/juegos
for j in thwaite croom; do
    copia=$(mktemp -d)
    cp -r "terceros/$j/." "$copia"
    make -C "$copia" "$j.nes" >/dev/null
    cp "$copia/$j.nes" "$destino/$j.nes"
    rm -rf "$copia"
done
ls -l "$destino"
