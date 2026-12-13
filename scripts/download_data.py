#!/usr/bin/env python3
"""
Descarga los datos offline de CafeBooberNaver y (opcional) los sube al teléfono por adb.

Detección de zona (de más a menos preciso):
  --lat/--lon        coordenadas explícitas
  --state "Jalisco"  nombre de estado
  --adb-gps          última ubicación GPS del teléfono conectado por adb
  --auto-ip          geolocalización por IP (envía tu IP a ip-api.com; opt-in)
  --all              todo México (equipos ≥ 4 GB RAM)

Ejemplos:
  python scripts/download_data.py --state "Ciudad de México"
  python scripts/download_data.py --adb-gps --adb-push
  python scripts/download_data.py --all --out D:/CafeBooberNaver
"""
import argparse, json, math, os, re, shutil, subprocess, sys, unicodedata, urllib.parse, urllib.request

MAP_URL = "https://download.mapsforge.org/maps/v5/north-america/mexico.map"
POI_URL = "https://download.mapsforge.org/pois/north-america/mexico.poi"
SEG_URL = "https://brouter.de/brouter/segments4/"
PROFILES_URL = "https://brouter.de/brouter/profiles2/"
OVERPASS = "https://overpass-api.de/api/interpreter"
UA = {"User-Agent": "CafeBooberNaver-downloader/1.0"}

# Igual que core/routing/RoutingTiles.kt (minLat, minLon, maxLat, maxLon)
STATES = {
    "Aguascalientes": (21.6, -102.9, 22.5, -101.8), "Baja California": (28.0, -117.2, 32.8, -112.6),
    "Baja California Sur": (22.8, -115.3, 28.0, -109.4), "Campeche": (17.8, -92.5, 20.9, -89.1),
    "Chiapas": (14.5, -94.2, 17.99, -90.3), "Chihuahua": (25.5, -109.1, 31.8, -103.3),
    "Ciudad de México": (19.0, -99.4, 19.6, -98.9), "Coahuila": (24.5, -103.97, 29.9, -99.8),
    "Colima": (18.6, -104.7, 19.6, -103.5), "Durango": (22.3, -107.2, 26.8, -102.5),
    "Estado de México": (18.3, -100.6, 20.3, -98.6), "Guanajuato": (19.9, -102.1, 21.9, -99.6),
    "Guerrero": (16.3, -102.2, 18.9, -98.0), "Hidalgo": (19.6, -99.9, 21.4, -97.98),
    "Jalisco": (18.9, -105.7, 22.8, -101.5), "Michoacán": (17.9, -103.8, 20.4, -100.1),
    "Morelos": (18.3, -99.5, 19.2, -98.6), "Nayarit": (20.6, -106.7, 23.1, -103.7),
    "Nuevo León": (23.1, -101.3, 27.8, -98.4), "Oaxaca": (15.6, -98.6, 18.7, -93.9),
    "Puebla": (17.8, -99.1, 20.9, -96.7), "Querétaro": (20.0, -100.6, 21.7, -99.0),
    "Quintana Roo": (17.8, -89.3, 21.6, -86.7), "San Luis Potosí": (21.1, -102.3, 24.5, -98.3),
    "Sinaloa": (22.5, -109.5, 27.1, -105.4), "Sonora": (26.3, -115.1, 32.5, -108.4),
    "Tabasco": (17.2, -94.2, 18.7, -90.9), "Tamaulipas": (22.2, -100.2, 27.7, -97.1),
    "Tlaxcala": (19.1, -98.8, 19.8, -97.6), "Veracruz": (17.1, -98.7, 22.5, -93.6),
    "Yucatán": (19.5, -90.5, 21.7, -87.5), "Zacatecas": (21.0, -104.4, 25.2, -100.7),
}


def fold(s):
    return unicodedata.normalize("NFD", s.lower()).encode("ascii", "ignore").decode()


def tile_name(lat, lon):
    lon5 = int(math.floor((lon + 180) / 5) * 5 - 180)
    lat5 = int(math.floor((lat + 90) / 5) * 5 - 90)
    return f"{'W' if lon5 < 0 else 'E'}{abs(lon5)}_{'S' if lat5 < 0 else 'N'}{abs(lat5)}.rd5"


def tiles_for(b):
    out, lat = [], math.floor(b[0] / 5) * 5
    while lat < b[2]:
        lon = math.floor(b[1] / 5) * 5
        while lon < b[3]:
            t = tile_name(lat + 0.01, lon + 0.01)
            if t not in out:
                out.append(t)
            lon += 5
        lat += 5
    return out


def expand(b, d):
    return (b[0] - d, b[1] - d, b[2] + d, b[3] + d)


def state_at(lat, lon):
    hits = [(k, v) for k, v in STATES.items() if v[0] <= lat <= v[2] and v[1] <= lon <= v[3]]
    return min(hits, key=lambda kv: (kv[1][2] - kv[1][0]) * (kv[1][3] - kv[1][1]))[0] if hits else None


def adb_gps():
    out = subprocess.run(["adb", "shell", "dumpsys", "location"], capture_output=True, text=True).stdout
    m = re.search(r"Location\[(?:gps|fused|network)\s+(-?\d+\.\d+),\s*(-?\d+\.\d+)", out)
    return (float(m.group(1)), float(m.group(2))) if m else None


def ip_location():
    with urllib.request.urlopen(urllib.request.Request("http://ip-api.com/json/?fields=lat,lon", headers=UA), timeout=10) as r:
        j = json.load(r)
    return j["lat"], j["lon"]


def download(url, dest):
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    if os.path.exists(dest) and os.path.getsize(dest) > 0:
        print(f"  ✓ {os.path.basename(dest)} (ya existe)")
        return
    part = dest + ".part"
    start = os.path.getsize(part) if os.path.exists(part) else 0
    req = urllib.request.Request(url, headers=dict(UA, **({"Range": f"bytes={start}-"} if start else {})))
    with urllib.request.urlopen(req, timeout=60) as r:
        if r.status == 200:
            start = 0
        total = start + int(r.headers.get("Content-Length") or 0)
        with open(part, "ab" if start else "wb") as f:
            done = start
            while chunk := r.read(1 << 16):
                f.write(chunk); done += len(chunk)
                if total:
                    print(f"\r  ↓ {os.path.basename(dest)} {done * 100 // total:3d}% ({done >> 20}/{total >> 20} MB)", end="", flush=True)
    os.replace(part, dest)
    print()


def speed_cameras(dest):
    q = '[out:json][timeout:120];node["highway"="speed_camera"](14,-118.5,33,-86.5);out;'
    data = urllib.parse.urlencode({"data": q}).encode()
    with urllib.request.urlopen(urllib.request.Request(OVERPASS, data=data, headers=UA), timeout=180) as r:
        els = json.load(r)["elements"]
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    with open(dest, "w") as f:
        for e in els:
            f.write(f"{e['lat']},{e['lon']},{e.get('tags', {}).get('maxspeed', '')}\n")
    print(f"  ✓ {len(els)} radares OSM → {dest}")


def main():
    # Consolas de Windows usan cp1252: sin esto, la ayuda y los nombres con acento truenan.
    for stream in (sys.stdout, sys.stderr):
        if hasattr(stream, "reconfigure"):
            stream.reconfigure(encoding="utf-8", errors="replace")
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--out", default="CafeBooberNaver", help="carpeta destino local")
    ap.add_argument("--lat", type=float); ap.add_argument("--lon", type=float)
    ap.add_argument("--state"); ap.add_argument("--all", action="store_true")
    ap.add_argument("--adb-gps", action="store_true"); ap.add_argument("--auto-ip", action="store_true")
    ap.add_argument("--margin", type=float, default=2.0, help="grados extra alrededor de la zona (default 2)")
    ap.add_argument("--no-map", action="store_true", help="no bajar mexico.map (690 MB)")
    ap.add_argument("--no-poi", action="store_true"); ap.add_argument("--no-cameras", action="store_true")
    ap.add_argument("--adb-push", action="store_true", help="copiar a /sdcard/CafeBooberNaver del teléfono")
    ap.add_argument("--list", action="store_true", help="solo mostrar qué se bajaría")
    a = ap.parse_args()

    if a.all:
        tiles = sorted({t for b in STATES.values() for t in tiles_for(b)}); zone = "todo México"
    else:
        if a.state:
            key = next((k for k in STATES if fold(k) == fold(a.state)), None)
            if not key:
                sys.exit(f"Estado desconocido. Opciones: {', '.join(STATES)}")
            box, zone = STATES[key], key
        else:
            pos = (a.lat, a.lon) if a.lat is not None and a.lon is not None else (adb_gps() if a.adb_gps else (ip_location() if a.auto_ip else None))
            if not pos:
                sys.exit("Indica --lat/--lon, --state, --adb-gps, --auto-ip o --all")
            st = state_at(*pos)
            box, zone = (STATES[st] if st else (pos[0], pos[1], pos[0], pos[1])), f"{st or 'fuera de México'} {pos}"
        tiles = tiles_for(expand(box, a.margin))

    print(f"Zona: {zone}\nTiles BRouter ({len(tiles)}): {' '.join(tiles)}")
    if a.list:
        return
    out = a.out
    print("Perfiles:")
    for f in ("lookups.dat", "car-fast.brf", "trekking.brf"):
        download(PROFILES_URL + f, f"{out}/brouter/profiles2/{f}")
    here = os.path.dirname(os.path.abspath(__file__))
    shutil.copy(os.path.join(here, "..", "maps-data", "profiles", "motonav.brf"), f"{out}/brouter/profiles2/motonav.brf")
    print("Segmentos:")
    for t in tiles:
        download(SEG_URL + t, f"{out}/brouter/segments4/{t}")
    if not a.no_map:
        print("Mapa:"); download(MAP_URL, f"{out}/maps/mexico.map")
    if not a.no_poi:
        print("POIs:"); download(POI_URL, f"{out}/maps/mexico.poi")
    if not a.no_cameras:
        try:
            speed_cameras(f"{out}/osm/speed_cameras.csv")
        except Exception as e:  # Overpass a veces está saturado
            print(f"  ! radares: {e}")
    if a.adb_push:
        print("Subiendo al teléfono (adb push)…")
        subprocess.run(["adb", "push", out + "/.", "/sdcard/CafeBooberNaver/"], check=True)
    print("Listo.")


if __name__ == "__main__":
    main()
