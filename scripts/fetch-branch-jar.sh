#!/usr/bin/env bash
# Descarga el JAR de la ultima compilacion verde de una rama, sin publicar nada.
#
# El flujo normal (scripts/install-latest.sh) toma el JAR de dist/ en main, es
# decir de una version ya publicada. Mientras una tanda esta en curso, en cambio,
# el unico binario existe como artefacto del workflow: este script lo baja, lo
# verifica y lo deja con el nombre canonico siege-menu-<version>.jar.
#
# Uso:
#   scripts/fetch-branch-jar.sh [rama] [carpeta-destino]
set -Eeuo pipefail

REPO="Santi-PdR/Siege"
BRANCH="${1:-arena/20949bf6-siege}"
DEST="${2:-$PWD/dist}"
WORK_DIR="$(mktemp -d -t siege-fetch-XXXXXX)"
trap 'rm -rf -- "$WORK_DIR"' EXIT

for dependency in gh python3 unzip sha256sum; do
    if ! command -v "$dependency" >/dev/null 2>&1; then
        echo "ERROR: falta $dependency. Instalalo antes de continuar." >&2
        exit 1
    fi
done

gh auth status >/dev/null 2>&1 || { echo "ERROR: gh no esta autenticado." >&2; exit 1; }

# Solo la ultima ejecucion terminada de la rama; si no esta verde, no se baja.
read -r RUN_ID SHA CONCLUSION < <(gh run list --repo "$REPO" --branch "$BRANCH" --limit 1 \
    --json databaseId,headSha,conclusion \
    --jq '.[0] | "\(.databaseId) \(.headSha) \(.conclusion)"')
if [[ "$CONCLUSION" != "success" ]]; then
    echo "ERROR: la ultima ejecucion de $BRANCH termino en '$CONCLUSION'." >&2
    echo "       Se espera una compilacion verde antes de entregar el JAR." >&2
    exit 1
fi
echo "SIEGE // build verde: run $RUN_ID ($SHA)"

gh run download "$RUN_ID" --repo "$REPO" --dir "$WORK_DIR/artifact" >/dev/null
JAR="$(find "$WORK_DIR/artifact" -type f -name '*.jar' -print -quit)"
if [[ -z "$JAR" ]]; then echo "ERROR: el artefacto no trae ningun JAR." >&2; exit 1; fi

# La version sale del propio mods.toml: el nombre del artefacto lleva el sha.
VERSION="$(unzip -p "$JAR" META-INF/mods.toml \
    | python3 -c 'import re,sys; m=re.search(r"(?m)^\s*version\s*=\s*\"([^\"]+)\"", sys.stdin.read()); print(m.group(1) if m else "")')"
if [[ ! "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
    echo "ERROR: no se pudo leer una version valida de mods.toml ('$VERSION')." >&2
    exit 1
fi

unzip -p "$JAR" META-INF/mods.toml | grep -Eq '^\s*modId\s*=\s*"siege"\s*$' \
    || { echo "ERROR: el JAR no es el mod SIEGE." >&2; exit 1; }

mkdir -p -- "$DEST"
TARGET="$DEST/siege-menu-$VERSION.jar"
cp -- "$JAR" "$TARGET"
chmod 644 -- "$TARGET"

SUM="$(sha256sum "$TARGET" | cut -d' ' -f1)"
echo "Listo: $TARGET"
echo "  version: $VERSION"
echo "  commit:  $SHA"
echo "  sha256:  $SUM"
