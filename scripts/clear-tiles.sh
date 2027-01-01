#!/bin/bash
set -e
cd "$(dirname "$0")/.."

echo "Clearing tiles from DB (runtime download mode)..."
sqlite3 app/src/main/assets/bithex_transit.db "DELETE FROM tile_cache; VACUUM;"
echo "DB size: $(du -h app/src/main/assets/bithex_transit.db | cut -f1)"
echo "Done. Now: ./gradlew assembleDebug"
echo "On device: first launch shows zoom picker"
