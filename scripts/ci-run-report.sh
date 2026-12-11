#!/usr/bin/env bash
# Ejecuta un comando de CI y, si falla, publica su salida como anotaciones
# ::error:: en base64.
#
# Los logs de los jobs a veces no se pueden descargar (el almacenamiento de
# resultados bloquea la descarga), pero las anotaciones del check sí llegan:
# así el error real queda a la vista sin bajar el log entero.
#
# Uso: scripts/ci-run-report.sh <etiqueta> <programa> [argumentos...]
# El comando se ejecuta tal cual (sin pasar por un shell), así las listas de
# fuentes no se rompen ni se re-evalúan.
set -uo pipefail

label="${1:?falta la etiqueta}"
shift
if [ "$#" -eq 0 ]; then
  echo "falta el comando" >&2
  exit 2
fi

mkdir -p build
log="build/ci-${label}.log"

if "$@" >"${log}" 2>&1; then
  echo "[${label}] ok"
  exit 0
fi

echo "[${label}] FALLÓ: $*"
tail -n 80 "${log}" || true

# Las anotaciones de GitHub se cortan alrededor de 1000 caracteres, así que se
# publica una por línea de error (las de javac son cortas y autocontenidas).
line_count=0
while IFS= read -r line; do
  [ -z "${line}" ] && continue
  short="${line:0:900}"
  printf '::error title=CI %s::%s\n' "${label}" "${short}"
  line_count=$((line_count + 1))
  [ "${line_count}" -ge 20 ] && break
done <"${log}"
echo "[${label}] publicado en $((line_count)) anotaciones; log completo en ${log}"
exit 1
