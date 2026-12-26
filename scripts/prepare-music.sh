#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SOURCE_DIR="$ROOT/assets-source/music-full"
TARGET_DIR="$ROOT/src/main/resources/assets/siege/sounds/music"
DURATION_FILE="$ROOT/src/main/resources/assets/siege/music_durations.properties"

if ! command -v ffmpeg >/dev/null 2>&1 || ! command -v ffprobe >/dev/null 2>&1; then
  echo "ffmpeg/ffprobe is required to prepare the SIEGE soundtrack." >&2
  exit 1
fi

TALE_SOURCE="$SOURCE_DIR/tale_cruel_world.ogg"
DARKEST_SOURCE="$SOURCE_DIR/darkest_of_days.ogg"
DVN_SOURCE="$SOURCE_DIR/dvn_lobby_music.ogg"
HEAVEN_SOURCE="$SOURCE_DIR/heavens_hell_sent_gift.ogg"

find_single_master() {
  local stem="$1"
  local -a candidates=()
  mapfile -t candidates < <(find "$SOURCE_DIR" -maxdepth 1 -type f -iname "$stem.*" -print | sort)
  if [ "${#candidates[@]}" -gt 1 ]; then
    printf 'More than one source matches %s; refusing to choose a version:\n' "$stem" >&2
    printf '  %s\n' "${candidates[@]}" >&2
    return 1
  fi
  if [ "${#candidates[@]}" -eq 1 ]; then
    if [ ! -s "${candidates[0]}" ]; then
      echo "Source master is empty: ${candidates[0]}" >&2
      return 1
    fi
    printf '%s' "${candidates[0]}"
  fi
}

ARC_SOURCE="$(find_single_master arc_enemy)" || exit 1
STRANGER_SOURCE="$(find_single_master a_stranger_i_remain)" || exit 1
RECEIVE_SOURCE="$(find_single_master receive_you_the_hyperactive)" || exit 1

KAPTAIN_START="179.599646"
KAPTAIN_DURATION="139.968604"
OUTPUT_RATE="44100"
HEADROOM_DB="-3dB"

for source in "$TALE_SOURCE" "$DARKEST_SOURCE" "$DVN_SOURCE" "$HEAVEN_SOURCE"; do
  if [ ! -s "$source" ]; then
    echo "Missing clean soundtrack master: $source" >&2
    exit 1
  fi
done

probe_ms() {
  local seconds
  seconds="$(ffprobe -v error -show_entries format=duration -of csv=p=0 "$1")"
  awk -v s="$seconds" 'BEGIN { printf "%.0f", s * 1000.0 }'
}

validate_source() {
  local label="$1" file="$2" minimum_ms="$3" duration_ms
  duration_ms="$(probe_ms "$file")"
  if [ "$duration_ms" -lt "$minimum_ms" ]; then
    echo "Source master $label is truncated: ${duration_ms}ms (expected >= ${minimum_ms}ms)" >&2
    exit 1
  fi
  printf 'SIEGE source: %-30s %8sms\n' "$label" "$duration_ms"
}

validate_optional_source() {
  local label="$1" file="$2" minimum_ms="$3" maximum_ms="$4" duration_ms
  duration_ms="$(probe_ms "$file")"
  if [ "$duration_ms" -lt "$minimum_ms" ] || [ "$duration_ms" -gt "$maximum_ms" ]; then
    echo "Approved source $label has an unexpected duration: ${duration_ms}ms (expected ${minimum_ms}-${maximum_ms}ms)." >&2
    exit 1
  fi
  printf 'SIEGE approved source: %-21s %8sms\n' "$label" "$duration_ms"
}

validate_source "Tale of a Cruel World" "$TALE_SOURCE" 260000
validate_source "Darkest of Days" "$DARKEST_SOURCE" 280000
validate_source "DVN lobby mix" "$DVN_SOURCE" 535000
validate_source "Heaven's Hell-Sent Gift" "$HEAVEN_SOURCE" 215000
if [ -n "$ARC_SOURCE" ]; then
  validate_optional_source "Arc - Enemy" "$ARC_SOURCE" 60000 600000
else
  echo "SIEGE optional: Arc - Enemy source master not supplied; catalog entry retained but audio is omitted."
fi
if [ -n "$STRANGER_SOURCE" ]; then
  validate_optional_source "A Stranger I Remain" "$STRANGER_SOURCE" 135000 160000
else
  echo "SIEGE optional: A Stranger I Remain master not supplied; track remains optional."
fi
if [ -n "$RECEIVE_SOURCE" ]; then
  validate_optional_source "Receive You The Hyperactive" "$RECEIVE_SOURCE" 275000 305000
else
  echo "SIEGE optional: Receive You The Hyperactive master not supplied; track remains optional."
fi

# Encode into a staging directory first. An unavailable/corrupt master or failed
# encode never truncates the previous complete set of generated resources.
mkdir -p "$TARGET_DIR"
STAGE_DIR="$(mktemp -d "$TARGET_DIR/.music-prep.XXXXXX")"
cleanup() { rm -rf "$STAGE_DIR"; }
trap cleanup EXIT
DURATION_STAGE="$STAGE_DIR/music_durations.properties"
: > "$DURATION_STAGE"

encode_full() {
  local key="$1" source="$2"
  ffmpeg -nostdin -hide_banner -loglevel error -y \
    -i "$source" -map_metadata -1 -vn -af "volume=$HEADROOM_DB" \
    -ar "$OUTPUT_RATE" -ac 2 -c:a libvorbis -q:a 5 \
    "$STAGE_DIR/$key.ogg"
}

encode_full "tale_cruel_world" "$TALE_SOURCE"
encode_full "darkest_of_days" "$DARKEST_SOURCE"
encode_full "heavens_hell_sent_gift" "$HEAVEN_SOURCE"
ffmpeg -nostdin -hide_banner -loglevel error -y \
  -ss "$KAPTAIN_START" -i "$DVN_SOURCE" -t "$KAPTAIN_DURATION" \
  -map_metadata -1 -vn -af "volume=$HEADROOM_DB" \
  -ar "$OUTPUT_RATE" -ac 2 -c:a libvorbis -q:a 5 \
  "$STAGE_DIR/kaptain_music_box.ogg"

tracks=(tale_cruel_world darkest_of_days kaptain_music_box heavens_hell_sent_gift)
if [ -n "$ARC_SOURCE" ]; then encode_full arc_enemy "$ARC_SOURCE"; tracks+=(arc_enemy); fi
if [ -n "$STRANGER_SOURCE" ]; then
  encode_full a_stranger_i_remain "$STRANGER_SOURCE"
  tracks+=(a_stranger_i_remain)
fi
if [ -n "$RECEIVE_SOURCE" ]; then
  encode_full receive_you_the_hyperactive "$RECEIVE_SOURCE"
  tracks+=(receive_you_the_hyperactive)
fi

declare -A min_ms=(
  [tale_cruel_world]=260000 [darkest_of_days]=280000 [kaptain_music_box]=139000
  [heavens_hell_sent_gift]=215000 [arc_enemy]=60000
  [a_stranger_i_remain]=135000 [receive_you_the_hyperactive]=275000
)
declare -A max_ms=(
  [tale_cruel_world]=263000 [darkest_of_days]=283000 [kaptain_music_box]=141000
  [heavens_hell_sent_gift]=219000 [arc_enemy]=600000
  [a_stranger_i_remain]=160000 [receive_you_the_hyperactive]=305000
)

for key in "${tracks[@]}"; do
  target="$STAGE_DIR/$key.ogg"
  codec="$(ffprobe -v error -select_streams a:0 -show_entries stream=codec_name -of csv=p=0 "$target")"
  rate="$(ffprobe -v error -select_streams a:0 -show_entries stream=sample_rate -of csv=p=0 "$target")"
  channels="$(ffprobe -v error -select_streams a:0 -show_entries stream=channels -of csv=p=0 "$target")"
  test "$codec" = vorbis || { echo "Prepared track $key is not Ogg Vorbis: $codec" >&2; exit 1; }
  test "$rate" = "$OUTPUT_RATE" || { echo "Prepared track $key has wrong sample rate: $rate" >&2; exit 1; }
  test "$channels" -eq 2 || { echo "Prepared track $key must remain stereo: $channels channels" >&2; exit 1; }
  ffmpeg -nostdin -v error -xerror -i "$target" -f null -
  duration_ms="$(probe_ms "$target")"
  if [ "$duration_ms" -lt "${min_ms[$key]}" ] || [ "$duration_ms" -gt "${max_ms[$key]}" ]; then
    echo "Prepared track $key has unexpected duration: ${duration_ms}ms" >&2
    exit 1
  fi
  peak="$(ffmpeg -hide_banner -nostats -i "$target" -af volumedetect -f null - 2>&1 \
    | sed -n 's/.*max_volume: \([-0-9.]*\) dB.*/\1/p' | tail -n1)"
  if [ -z "$peak" ] || ! awk -v p="$peak" 'BEGIN { exit !(p <= -1.0) }'; then
    echo "Prepared track $key has invalid decoded headroom: ${peak:-unknown} dB" >&2
    exit 1
  fi
  printf '%s=%s\n' "$key" "$duration_ms" >> "$DURATION_STAGE"
  printf 'SIEGE music: %-28s %8sms  codec=%s rate=%s peak=%sdB\n' "$key" "$duration_ms" "$codec" "$rate" "$peak"
done

# Commit only validated encodes; remove known optional leftovers when their
# masters are absent so ignored stale OGGs cannot reappear in sounds.json/JAR.
for key in "${tracks[@]}"; do mv -f "$STAGE_DIR/$key.ogg" "$TARGET_DIR/$key.ogg"; done
for key in arc_enemy a_stranger_i_remain receive_you_the_hyperactive; do
  master="$(find_single_master "$key")"
  if [ -z "$master" ]; then rm -f "$TARGET_DIR/$key.ogg"; fi
done
install -m 0644 "$DURATION_STAGE" "$DURATION_FILE.tmp.$$"
mv -f "$DURATION_FILE.tmp.$$" "$DURATION_FILE"
printf '\nApproved duration metadata:\n'
cat "$DURATION_FILE"
