#!/bin/bash
# Stage only catalogued images. Optional local TV artwork stays outside the source tree.
set -euo pipefail
cache=$1
assets=$2
mkdir -p "$assets/tv-art"
if [[ -n ${REMOTE_TV_ART:-} ]]; then
  (cd "$REMOTE_TV_ART" && shasum -a 256 -c WEBP-SHA256SUMS)
fi
while read -r hash path url; do
  [[ "$path" == tv-art/*.png || "$path" == tv-art/*.jpg ]] || continue
  if [[ -n ${REMOTE_TV_ART:-} && $path != tv-art/hbomax.jpg ]]; then
    name=${path##*/}
    name=${name%.*}
    name=${name%-large}.webp
    cp "$REMOTE_TV_ART/$name" "$assets/tv-art/$name"
    continue
  fi
  [[ $(shasum -a 256 "$cache/$path" | cut -d' ' -f1) == "$hash" ]] || { echo "Run bash prepare.sh to verify $path" >&2; exit 1; }
  cp "$cache/$path" "$assets/$path"
done < dependencies.lock
