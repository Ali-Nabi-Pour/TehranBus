#!/bin/bash
set -e
cd "$(dirname "$0")/.."

ZOOM_MAX=${1:-14}
BBOX_NORTH=35.830
BBOX_SOUTH=35.355
BBOX_WEST=51.110
BBOX_EAST=51.670

echo "Preparing tiles: z10-z$ZOOM_MAX, bbox N=$BBOX_NORTH S=$BBOX_SOUTH W=$BBOX_WEST E=$BBOX_EAST"

# Clear old tiles
sqlite3 app/src/main/assets/bithex_transit.db "DELETE FROM tile_cache; VACUUM;"

TMP=/tmp/bithex_tiles_build
rm -rf "$TMP"
mkdir -p "$TMP"

python3 - "$BBOX_NORTH" "$BBOX_SOUTH" "$BBOX_WEST" "$BBOX_EAST" "$ZOOM_MAX" "$TMP" << 'PYEOF'
import math, os, sys, time, urllib.request

NORTH = float(sys.argv[1])
SOUTH = float(sys.argv[2])
WEST = float(sys.argv[3])
EAST = float(sys.argv[4])
ZMAX = int(sys.argv[5])
OUTDIR = sys.argv[6]
SERVER = "https://tile.openstreetmap.org"
UA = "BitHexTransit/1.0 (https://github.com/bithextransit; mailto:dev@bithextransit.local)"
REFERER = "https://github.com/bithextransit"

os.makedirs(OUTDIR, exist_ok=True)

def deg2num(lat, lon, z):
    n = 2.0 ** z
    return int((lon + 180.0) / 360.0 * n), int((1.0 - math.asinh(math.tan(math.radians(lat))) / math.pi) / 2.0 * n)

all_tiles = []
for z in range(10, ZMAX + 1):
    x_min, y_max = deg2num(SOUTH, WEST, z)
    x_max, y_min = deg2num(NORTH, EAST, z)
    for x in range(x_min, x_max + 1):
        for y in range(y_min, y_max + 1):
            all_tiles.append((z, x, y))

print(f"Total: {len(all_tiles)} tiles")
headers = {"User-Agent": UA, "Referer": REFERER, "Accept": "image/png"}
done = 0
failed = 0
for i, (z, x, y) in enumerate(all_tiles, 1):
    zdir = os.path.join(OUTDIR, str(z))
    os.makedirs(zdir, exist_ok=True)
    path = os.path.join(zdir, f"{x}_{y}.png")
    if os.path.exists(path) and os.path.getsize(path) > 2000:
        done += 1; continue
    url = f"{SERVER}/{z}/{x}/{y}.png"
    try:
        req = urllib.request.Request(url, headers=headers)
        with urllib.request.urlopen(req, timeout=15) as r:
            data = r.read()
        if len(data) < 500 or not data.startswith(b'\x89PNG'):
            raise ValueError("invalid")
        with open(path, "wb") as f:
            f.write(data)
        done += 1
        if done % 100 == 0:
            print(f"  {done} ok / {failed} failed")
        time.sleep(0.4)
    except Exception as e:
        failed += 1
        time.sleep(1)

print(f"Download: {done} ok, {failed} failed")
PYEOF

python3 - "$TMP" << 'PYEOF'
import sqlite3, os, sys, time
src = sys.argv[1]
db_path = "app/src/main/assets/bithex_transit.db"
conn = sqlite3.connect(db_path)
now = int(time.time() * 1000)
forever = 4102444800000
count = 0
total = 0
for zdir in sorted(os.listdir(src), key=int):
    z = int(zdir)
    for fname in os.listdir(os.path.join(src, zdir)):
        x, y = map(int, fname[:-4].split("_"))
        with open(os.path.join(src, zdir, fname), "rb") as f:
            data = f.read()
        if len(data) < 500 or not data.startswith(b'\x89PNG'):
            continue
        conn.execute(
            "INSERT OR REPLACE INTO tile_cache (zoom, x, y, image_bytes, etag, last_modified, expires_at, access_time, size_bytes) VALUES (?,?,?,?,?,?,?,?,?)",
            (z, x, y, data, None, None, forever, now, len(data)))
        count += 1
        total += len(data)
conn.commit(); conn.execute("VACUUM"); conn.close()
print(f"Packed {count} tiles ({total/1024/1024:.1f} MB)")
print(f"DB: {os.path.getsize(db_path)/1024/1024:.1f} MB")
PYEOF

echo "Done. Now: ./gradlew assembleDebug"
