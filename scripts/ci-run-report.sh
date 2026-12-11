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

payload="$(base64 -w0 "${log}" 2>/dev/null || base64 "${log}")"
index=0
while [ -n "${payload}" ]; do
  printf '::error title=CI %s %d::%s\n' "${label}" "${index}" "${payload:0:12000}"
  payload="${payload:12000}"
  index=$((index + 1))
  [ "${index}" -ge 8 ] && break
done
exit 1
