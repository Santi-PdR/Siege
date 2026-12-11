#!/usr/bin/env bash
# Ejecuta un comando de CI y, si falla, publica su salida como anotaciones
# ::error:: en base64. Los logs de los jobs a veces no se pueden descargar
# (almacenamiento de resultados bloqueado), pero las anotaciones del check sí
# llegaron siempre: así el error real queda a la vista sin bajar el log.
#
# Uso: scripts/ci-run-report.sh <etiqueta> '<comando>'
set -uo pipefail

label="${1:?falta la etiqueta}"
command="${2:?falta el comando}"

mkdir -p build
log="build/ci-${label}.log"

if bash -euo pipefail -c "${command}" >"${log}" 2>&1; then
  echo "[${label}] ok"
  exit 0
fi

echo "[${label}] FALLÓ (ver ${log})"
tail -n 60 "${log}" || true

payload="$(base64 -w0 "${log}" 2>/dev/null || base64 "${log}")"
index=0
while [ -n "${payload}" ]; do
  printf '::error title=CI %s %d::%s\n' "${label}" "${index}" "${payload:0:12000}"
  payload="${payload:12000}"
  index=$((index + 1))
  [ "${index}" -ge 8 ] && break
done
exit 1
