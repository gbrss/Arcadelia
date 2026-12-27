#!/bin/bash
# Compila los complementos: núcleos que no son software libre (prohíben venderlos) y por
# eso no van dentro de Arcadelia. Se publican aparte y la app los descarga si la persona acepta.
# Uso: herramientas/complementos.sh CARPETA_DE_SALIDA   (necesita MinGW y el NDK de Android)
set -euo pipefail
FBNEO=463c546b4d200d5c6b56139b1dd04a1cfea9ed4e
raiz=$PWD
salida=$(realpath -m "$1")
trabajo=$(mktemp -d)
mkdir -p "$salida" "$trabajo/fuente" "$trabajo/vacio"
licencia=app/src/commonMain/composeResources/files/FBNeo-licencia.txt  # la que muestra la app
cp "$licencia" "$salida/"

git -C "$trabajo/fuente" init -q
git -C "$trabajo/fuente" fetch -q --depth 1 https://github.com/libretro/FBNeo "$FBNEO"
git -C "$trabajo/fuente" checkout -q FETCH_HEAD
# Si la licencia cambiara, la que se muestra tiene que cambiar con ella.
diff -q "$trabajo/fuente/src/license.txt" "$raiz/$licencia"

# Solo la parte de Neo Geo. $1 es el nombre final; lo demás va a make.
compilar() {
    local nombre=$1 sistema=$2
    shift 2
    cp -r "$trabajo/fuente" "$trabajo/$nombre"
    local m="$trabajo/$nombre/src/burner/libretro"
    # Las herramientas que generan código corren en este equipo, no en el de destino.
    make -C "$m" SUBSET=neogeo generate-files > /dev/null
    local archivo=fbneo_neogeo_libretro.so
    [ "$sistema" = win ] && archivo=fbneo_neogeo_libretro.dll
    make -C "$m" -j"$(nproc)" SUBSET=neogeo platform="$sistema" "$@" "$archivo" > "$trabajo/$nombre.log" 2>&1 ||
        { tail -40 "$trabajo/$nombre.log"; return 1; }
    cp "$m/$archivo" "$salida/$nombre"
}

compilar fbneo-Linux.so unix
strip --strip-unneeded "$salida/fbneo-Linux.so"
# -static: sin esto pide libwinpthread-1.dll, que un Windows normal no trae.
compilar fbneo-Windows.dll win CC="x86_64-w64-mingw32-gcc-posix -static" CXX="x86_64-w64-mingw32-g++-posix -static"
x86_64-w64-mingw32-strip --strip-unneeded "$salida/fbneo-Windows.dll"

ndk="${ANDROID_NDK_LATEST_HOME:-${ANDROID_NDK_HOME:?falta el NDK}}/toolchains/llvm/prebuilt/linux-x86_64/bin"
# El Makefile pide libpthread, que en Android ya viene dentro de la biblioteca de C.
"$ndk/llvm-ar" rcs "$trabajo/vacio/libpthread.a"
for par in arm64-v8a:aarch64-linux-android23 armeabi-v7a:armv7a-linux-androideabi23 x86_64:x86_64-linux-android23; do
    abi=${par%:*} destino=${par#*:}
    extra="-L$trabajo/vacio -Wl,-z,max-page-size=16384"
    grandes=1
    [ "$abi" = armeabi-v7a ] && grandes=0  # en 32 bits, Android 6 no trae las funciones de archivos grandes
    compilar "fbneo-Android-$abi.so" unix SUPPORT_LARGE_FILES=$grandes \
        CC="$ndk/$destino-clang $extra" CXX="$ndk/$destino-clang++ $extra -static-libstdc++" AR="$ndk/llvm-ar"
    "$ndk/llvm-strip" --strip-unneeded "$salida/fbneo-Android-$abi.so"
done
ls -l "$salida"
rm -rf "$trabajo"
