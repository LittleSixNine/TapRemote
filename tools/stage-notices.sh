#!/bin/bash
# Run from the repository root. Keep shared notices identical on phone and Wear OS.
set -euo pipefail
if [[ $# != 2 ]]; then echo 'Expected phone and watch asset directories' >&2; exit 2; fi
# The remainder documents phone assets and includes repository-only links.
grep -Fxq '<!-- end-shared-notices -->' THIRD_PARTY.md
for dest in "$@"; do
  mkdir -p "$dest/licenses"
  cp LICENSE "$dest/"
  sed '/^<!-- end-shared-notices -->$/,$d' THIRD_PARTY.md > "$dest/THIRD_PARTY.md"
  test -s "$dest/THIRD_PARTY.md"
  cp licenses/{Companion-GPL-3.0,Apache-2.0,BSL-1.0,BouncyCastle-MIT,dd-plist-MIT,pyatv-MIT,Kotlinx-Coroutines-Apache-2.0,Kotlin-Compiler-NOTICE,LGPL-2.1}.txt "$dest/licenses/"
done
# Keep data notices beside the phone-only catalog, with local links that work after extraction.
mkdir -p "$1/ir"
cp licenses/Flipper-*.txt licenses/IR-*.txt "$1/ir/"
sed -e 's|(licenses/|(|g' -e 's|\[红外遥控说明\](docs/Infrared.md)|源码中的 docs/Infrared.md|g' IR_LICENSES.md > "$1/ir/IR_LICENSES.md"
