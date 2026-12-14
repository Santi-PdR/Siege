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

# Fuera de build/: el paso real corre `gradle clean build`, y clean borra esa
# carpeta. Si el log viviera ahi, el archivo quedaria desvinculado y vacio justo
# cuando mas se lo necesita.
mkdir -p ci-logs
log="ci-logs/ci-${label}.log"

if "$@" >"${log}" 2>&1; then
  echo "[${label}] ok"
  exit 0
fi

echo "[${label}] FALLÓ: $*"
tail -n 80 "${log}" || true

# Las anotaciones de GitHub se cortan: hay un tope por paso y por mensaje. El
# resumen del paso ($GITHUB_STEP_SUMMARY) no tiene ese problema y los check-runs
# lo exponen como output.summary, así que el log completo va ahí.
if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
  {
    echo "## CI ${label}: FALLÓ"
    echo
    echo '```'
    tail -n 300 "${log}"
    echo '```'
  } >>"${GITHUB_STEP_SUMMARY}"
fi

line_count=0
while IFS= read -r line; do
  [ -z "${line}" ] && continue
  case "${line}" in
    *error:*|*Error*|*FAILED*|*FAILURE*|*"what went wrong"*) ;;
    *) continue ;;
  esac
  printf '::error title=CI %s::%s\n' "${label}" "${line:0:900}"
  line_count=$((line_count + 1))
  [ "${line_count}" -ge 8 ] && break
done <"${log}"
# Incluso errores del lanzador (por ejemplo, `java: command not found`) deben
# dejar una pista visible en el check, no solo el resumen genérico del job.
if [ "${line_count}" -lt 8 ]; then
  while IFS= read -r line; do
    [ -z "${line}" ] && continue
    printf '::error title=CI %s (salida)::%s\n' "${label}" "${line:0:900}"
    line_count=$((line_count + 1))
    [ "${line_count}" -ge 8 ] && break
  done < <(tail -n 80 "${log}")
fi
echo "[${label}] log completo en ${log} y en el resumen del paso"
exit 1
