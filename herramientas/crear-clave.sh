#!/usr/bin/env bash
# Crea la clave privada con la que se firma Bisel. Se ejecuta una sola vez, en tu ordenador y fuera del repositorio.
# Uso: bash crear-clave.sh [carpeta]     Por defecto, ~/bisel-clave
set -euo pipefail
umask 077
D=${1:-$HOME/bisel-clave}
[ ! -e "$D/bisel.p12" ] || { echo "Ya hay una clave en $D. No se ha tocado."; exit 1; }
mkdir -p "$D"
D=$(cd "$D" && pwd)
if git -C "$D" rev-parse --is-inside-work-tree > /dev/null 2>&1; then echo "Esa carpeta está dentro de un repositorio. Elige otra."; exit 1; fi
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
C=$(openssl rand -hex 24)
openssl req -x509 -newkey rsa:4096 -sha256 -days 12000 -nodes -subj "/CN=Bisel" -keyout "$T/k.pem" -out "$T/c.pem" 2> /dev/null
printf '%s' "$C" > "$D/contrasena.txt"
openssl pkcs12 -export -name bisel -inkey "$T/k.pem" -in "$T/c.pem" -passout "file:$D/contrasena.txt" -out "$D/bisel.p12"
openssl base64 -A -in "$D/bisel.p12" > "$D/bisel.p12.txt"
echo "Clave creada en $D"
echo "  bisel.p12.txt    su contenido va en el secreto BISEL_KEYSTORE_BASE64"
echo "  contrasena.txt   su contenido va en el secreto BISEL_KEYSTORE_PASSWORD"
echo "Guarda una copia de la carpeta en un sitio seguro. Si la pierdes, no podrás publicar actualizaciones."
