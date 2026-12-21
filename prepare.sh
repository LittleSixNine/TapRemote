#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
case "${1:-}" in
  ""|--test) ;;
  *) echo "Usage: bash prepare.sh [--test]" >&2; exit 2 ;;
esac
cache=${REMOTE_CACHE:-.cache}
mkdir -p "$cache"
while read -r hash path url; do
  if [[ ${1:-} == --test && $path == tv-art/* ]]; then continue; fi
  file="$cache/$path"
  mkdir -p "$(dirname "$file")"
  if [[ ! -f "$file" ]]; then
    curl --fail --location --proto '=https' --retry 2 -o "$file.tmp" "$url"
    [[ $(shasum -a 256 "$file.tmp" | cut -d' ' -f1) == "$hash" ]]
    mv "$file.tmp" "$file"
  fi
  [[ $(shasum -a 256 "$file" | cut -d' ' -f1) == "$hash" ]] || { echo "Checksum failed: $path" >&2; exit 1; }
done < dependencies.lock
tar xzf "$cache/reference/ref.tar.gz" -C "$cache/reference"
