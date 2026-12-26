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

# La causa real no siempre esta en la misma linea que la palabra clave: Gradle
# escribe el encabezado ("What went wrong") y la causa debajo, y puede cambiar
# mayusculas. Se recolectan coincidencias sin distinguir mayusculas junto con
# dos lineas de contexto y, si aun asi no alcanza, la cola del log.
mapfile -t clues < <(awk '
  { low = tolower($0) }
  low ~ /error|failed|failure|what went wrong|caused by|exception|could not|not found|missing/ { print; context = 2; next }
  context > 0 { print; context-- }
' "${log}" | head -n 10)

line_count=0
for line in "${clues[@]}"; do
  [ -z "${line}" ] && continue
  printf '::error title=CI %s::%s\n' "${label}" "${line:0:900}"
  line_count=$((line_count + 1))
  [ "${line_count}" -ge 10 ] && break
done
if [ "${line_count}" -lt 6 ]; then
  # Incluso errores del lanzador (`java: command not found`) o un fallo sin
  # palabras clave deben dejar una pista visible en el check.
  while IFS= read -r line; do
    [ -z "${line}" ] && continue
    printf '::error title=CI %s (salida)::%s\n' "${label}" "${line:0:900}"
    line_count=$((line_count + 1))
    [ "${line_count}" -ge 6 ] && break
  done < <(tail -n 80 "${log}")
fi
echo "[${label}] log completo en ${log} y en el resumen del paso"
exit 1
