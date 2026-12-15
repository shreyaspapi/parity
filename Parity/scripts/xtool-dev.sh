#!/usr/bin/env bash
# Build / install Parity on a connected iPhone from Linux or WSL with xtool.
#
#   bash Parity/scripts/xtool-dev.sh          # build + install + launch (xtool dev run)
#   bash Parity/scripts/xtool-dev.sh build    # build only
#
# From Windows:  wsl -d Ubuntu -- bash /mnt/c/.../parity/Parity/scripts/xtool-dev.sh
#
# The package is staged in ~/parity-xt (Linux filesystem; much faster than /mnt/c and
# avoids SwiftPM path issues). Staging also converts Localizable.xcstrings to .lproj
# string tables, because Apple's xcstringstool/actool don't exist on Linux.
# App Store builds don't use any of this: they go through Parity.xcodeproj on macOS CI.
set -euo pipefail
export PATH="$HOME/.local/bin:$HOME/.local/share/swiftly/bin:$PATH"

SRC="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
STAGE="${PARITY_XT_STAGE:-$HOME/parity-xt}"
MODE="${1:-run}"

mkdir -p "$STAGE"
rsync -a --delete \
  --exclude .build --exclude xtool --exclude .bsp --exclude Parity.xcodeproj \
  --exclude 'Parity/Strings' \
  "$SRC/" "$STAGE/"
python3 "$SRC/scripts/xcstrings_to_lproj.py" "$STAGE/Parity/Localizable.xcstrings" "$STAGE/Parity/Strings"

cd "$STAGE"
case "$MODE" in
  build) xtool dev build ;;
  run)   xtool dev run ;;
  *) echo "usage: $0 [run|build]" >&2; exit 2 ;;
esac
