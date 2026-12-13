# maps-data — datos de México para CafeBooberNaver

Nada de esto va dentro del APK. Todo se descarga (desde la app en el primer arranque,
o con `scripts/download_data.py`) a:

```
/sdcard/CafeBooberNaver/
├── maps/mexico.map                  ← Mapsforge v5 (render)          ~690 MB
├── maps/mexico.poi                  ← Mapsforge POI (búsqueda)       ~125 MB
├── brouter/segments4/W100_N15.rd5…  ← BRouter (ruteo + elevación)    20–60 MB c/u
├── brouter/profiles2/lookups.dat    ← tabla de tags de BRouter
├── brouter/profiles2/motonav.brf    ← perfil de moto (este repo)
├── brouter/profiles2/car-fast.brf   ← perfil auto (oficial)
├── brouter/profiles2/trekking.brf   ← perfil bici (oficial)
└── osm/speed_cameras.csv            ← radares OSM vía Overpass (lat,lon,maxspeed)
```

## Fuentes

| Dato | URL |
|---|---|
| Mapa | https://download.mapsforge.org/maps/v5/north-america/mexico.map |
| POIs | https://download.mapsforge.org/pois/north-america/mexico.poi (formato con `poi_index(lat,lon)`, legible por el SQLite de Android 8; el de `pois/v5/` usa FTS5 trigram y R-Tree, que Android 8 no trae) |
| Ruteo | https://brouter.de/brouter/segments4/ `W{lon}_N{lat}.rd5` (esquina SO, tiles de 5°) |
| Perfiles | https://brouter.de/brouter/profiles2/ (`car.brf` ya no existe; el de auto es `car-fast.brf`) |
| OSM crudo | https://download.geofabrik.de/north-america/mexico/mexico-latest.osm.pbf (solo para regenerar) |
| DEM | https://download.mapsforge.org/maps/dem/ (opcional; el perfil de elevación usa la elevación SRTM que ya traen los `.rd5`) |

## Tiles de México (corregidos)

La lista original (W115…W85 × N15…N30) tenía tres problemas: le faltaba **Tijuana/Ensenada**
(lon −117, tile `W120_N30`), **Los Cabos/Pacífico de BCS** (`W120_N20`, `W120_N25`) y **Tapachula/
costa de Chiapas** (lat 14.5–15, tile `W95_N10`), y la columna `W85_*` es solo mar y Cuba.
Los 22 tiles que tocan algún estado son:

```
W120_N20 W120_N25 W120_N30
W115_N20 W115_N25 W115_N30
W110_N15 W110_N20 W110_N25 W110_N30
W105_N15 W105_N20 W105_N25 W105_N30
W100_N15 W100_N20 W100_N25
W95_N10  W95_N15  W95_N20
W90_N15  W90_N20
```

`python scripts/download_data.py --all --list` imprime esta lista desde el código.

## Regla de tamaño (equipos de 1–2 GB)

* < 4 GB RAM → solo los tiles de **tu estado + 2°** (típicamente 2–6 tiles, 100–300 MB).
* Si el espacio no alcanza para todo, la app baja solo lo indispensable y muestra
  *"Descargando mapa de tu zona…"*.
* El `.map` es uno solo para todo el país (Mapsforge no publica mapas por estado). Si
  necesitas uno más chico, ver "Regenerar el .map" abajo.

## Regenerar el .map con capas propias (opcional)

Requiere Java 17 y [Osmosis](https://github.com/openstreetmap/osmosis) con el plugin
`mapsforge-map-writer` (https://github.com/mapsforge/mapsforge/blob/master/docs/Getting-Started-Map-Writer.md).

```bash
# 1) OSM crudo de México (~620 MB)
curl -LO https://download.geofabrik.de/north-america/mexico/mexico-latest.osm.pbf

# 2) (opcional) recortar a un estado, ej. Jalisco + margen
osmosis --rb mexico-latest.osm.pbf --bounding-box top=24.8 left=-107.7 bottom=16.9 right=-99.5 \
        --wb jalisco.osm.pbf

# 3) escribir el .map (v5), con tag-mapping propio si quieres más/menos capas
osmosis --rb jalisco.osm.pbf --mapfile-writer file=jalisco.map type=hd \
        tag-conf-file=tag-mapping.xml preferred-languages=es

# 4) copiarlo como mexico.map (la app busca ese nombre)
adb push jalisco.map /sdcard/CafeBooberNaver/maps/mexico.map
```

Los `.rd5` de BRouter **no** se regeneran (se bajan ya procesados de brouter.de, que los
actualiza semanalmente). Si se cambia `lookups.dat` hay que regenerar segmentos con
`brouter-map-creator`; por eso `motonav.brf` usa solo tags que ya existen en el
`lookups.dat` oficial (validado por `scripts/validate_brf.py` en CI).
