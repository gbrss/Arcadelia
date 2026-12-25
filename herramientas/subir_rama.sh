#!/bin/sh
# Deja unos archivos en una rama suelta, que se reemplaza cada vez.
set -e
rama=$1; shift
carpeta=$(mktemp -d)
cp "$@" "$carpeta/"
cd "$carpeta"
git init -q -b "$rama"
git config user.name "github-actions[bot]"
git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
git add .
git commit -qm "Última ejecución de $GITHUB_SHA"
git push -qf "https://x-access-token:$GH_PUSH_TOKEN@github.com/$GITHUB_REPOSITORY.git" "$rama"
