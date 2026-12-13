# CafeBooberNaver 🏍️

Navegador **100 % offline** para moto en México (mapa + ruteo + voz), con tráfico opcional
cuando hay internet. Corre en hardware débil (**1 GB RAM, armv7, Android 8**) y escala a
tablets de 6 GB+ activando funciones según el equipo.

* Mapa 2D: **Mapsforge VTM** (OpenGL ES 2) con tema oscuro *Tronrender*.
* Ruteo: **BRouter 1.7.10** embebido como librería (sin instalar la app BRouter), perfil
  propio [`motonav.brf`](maps-data/profiles/motonav.brf).
* Voz: Android TTS en **español de México**; baja el volumen de la música mientras habla.
* Música: **MediaSession** del sistema → Spotify, YouTube Music, Deezer, podcasts, cualquier
  app que publique una sesión. Sin SDKs propietarios.
* UI: Jetpack Compose, landscape forzado, 70 % mapa / 30 % panel (maniobra + música),
  textos ≥ 24 sp, botones ≥ 64 dp (usables con guantes), botón grande **DESVÍO**.

---

## Arquitectura

```
CafeBooberNaver/
├── app/                    Orquestador: MainActivity, MainViewModel, DataManager (descargas), UI moto
├── core/
│   ├── capability/         CapabilityDetector, FeatureFlag, detectFeatures(), AppPaths, LatLon
│   ├── routing/            BRouterEngine, ManeuverBuilder, RoutingTiles, puente btools.router.BRouterBridge
│   ├── maps/               MapController (VTM), VtmMap (Compose), long-press → destino
│   ├── tts/                VoiceGuide (es-MX, foco de audio "duck"), SpanishDistance
│   └── media/              MediaSessionController + NotificationListener (requisito de Android)
├── feature/
│   ├── navigation/         NavigationSession (proyección, avisos 3 niveles, fuera de ruta), ManeuverPanel
│   ├── search/             PoiSearch (SQLite del .poi), coordenadas, categorías rápidas
│   ├── speed-alerts/       Límite (maxspeed OSM vía BRouter / defaults MX), radares OSM, SpeedBadge
│   ├── waypoints/          Favoritos (JSON), GPX 1.1 import/export
│   ├── media-panel/        Panel de música (play/pause/skip/volumen/carátula)
│   ├── 3d-render/          Edificios extruidos + cámara inclinada (gated)
│   ├── traffic/            TrafficProvider (TomTom opcional) + badge (gated)
│   └── elevation/          Perfil de elevación de la ruta (gated)
├── maps-data/              Perfil motonav.brf + instrucciones de datos de México
└── scripts/                download_data.py/.sh (detecta zona), validate_brf.py
```

Dependencias entre módulos: `feature → core`, `app → todo`. Ningún `core` depende de un
`feature`. Los features "gated" **se compilan siempre** (el APK sigue < 30 MB) pero sus
clases solo se instancian si el `FeatureFlag` está activo, así que en un equipo de 1 GB no
ocupan RAM.

### CapabilityDetector → FeatureFlags

Al arrancar se mide RAM total/disponible, `memoryClass`, ABI (armv7/arm64), GPU (estimada por
versión GLES + RAM + ABI, sin crear contexto GL), GPS, internet validado y espacio libre.
`detectFeatures()` es una función pura con tests (`core/capability/src/test`).

| Feature | 1 GB | 2 GB | 4 GB | 6 GB+ |
|---|:-:|:-:|:-:|:-:|
| Turn-by-turn + voz | ✅ | ✅ | ✅ | ✅ |
| Búsqueda offline | ✅ | ✅ | ✅ | ✅ |
| Alertas de velocidad | ✅ | ✅ | ✅ | ✅ |
| Radares (OSM) | ✅ | ✅ | ✅ | ✅ |
| Waypoints / favoritos | ✅ | ✅ | ✅ | ✅ |
| Media panel | ✅ | ✅ | ✅ | ✅ |
| Multi-perfil (moto/auto/bici) | ✅ | ✅ | ✅ | ✅ |
| POIs por categoría (gasolineras…) | ❌ | ✅ | ✅ | ✅ |
| GPX export/import (+ ≥ 500 MB libres) | ❌ | ✅ | ✅ | ✅ |
| Perfil de elevación (≥ 3 GB) | ❌ | ❌ | ✅ | ✅ |
| Mapa 3D (≥ 4 GB y GPU ≥ 2) | ❌ | ❌ | ✅ | ✅ |
| Tráfico en tiempo real | ✅* | ✅* | ✅* | ✅* |

\* Solo con internet **y** una API key de TomTom (gratis en developer.tomtom.com) en ⚙ Ajustes.
No existe una fuente abierta de tráfico en vivo para México, por eso es enchufable
(`TrafficProvider`).

Los umbrales llevan ~12 % de tolerancia: un equipo "de 2 GB" reporta ~1.8 GB al sistema.

### Ruteo y maniobras

`BRouterEngine` llama a `btools.router.RoutingEngine` directamente. Las maniobras salen de
las *voice hints* de BRouter (saben qué es un cruce real y qué es solo una curva de la
sierra), leídas por `btools.router.BRouterBridge`, una clase Java que vive en el paquete de
BRouter para acceder a sus campos package-private sin reflexión. Si se actualiza BRouter,
revisar ese archivo. Respaldo geométrico en `ManeuverBuilder.fromGeometry`.

Los límites de velocidad vienen de los tags de vía que BRouter adjunta a cada nodo
(`maxspeed=60`); si OSM no tiene el dato se usa el default mexicano por tipo de vía.

### Navegación

* Proyección del GPS sobre la ruta en una ventana local (O(300) por fix, no O(n)).
* Avisos según velocidad: lejos (400–1500 m), cerca (120–500 m) y "ahora" (~4 s antes).
* Fuera de ruta: 3 fixes seguidos a > 40 m + precisión → recalcula solo (máx. 1 cada 10 s).
* **DESVÍO**: recalcula desde tu posición y rumbo actual cuando quieras.

## Perfil `motonav.brf`

Basado en `car-fast.brf` (la URL `profiles2/car.brf` del spec ya no existe), modelo cinemático
de BRouter (ETAs realistas), afinado para moto (280 kg moto + piloto, aerodinámica naked):

| Pedido | Implementación |
|---|---|
| `surface_paving_penalty` | `avoid_unpaved=true` por defecto; terracería/grava/tierra a 5 km/h + costo extra 15; empedrado a 25 km/h |
| `width_penalty` (< 5 m) | `lookups.dat` oficial **no trae** `width` ni `narrow` (agregarlos obligaría a regenerar todos los `.rd5`). Se usan proxies: `lanes=1`, `highway=service`, residencial con `smoothness` mala → 30 km/h + costo extra |
| `turn_penalty` (> 90°) | El modelo cinemático frena antes de cada giro según su ángulo (fuerte desde 40°, casi alto total a 140°+); ese tiempo es la penalización. Además vías residenciales/servicio cuestan más |
| `highway_priority` | Velocidades implícitas 130/110/90/75 + costo por clase 0/0/0.5/1 → motorway > trunk > primary > secondary |
| Sin senderos | `footway, path, track, steps, pedestrian, cycleway, bridleway…` = sin acceso |
| Acceso moto | `motorcycle=` tiene prioridad sobre `motor_vehicle=`; cuotas con `toll:motorcycle=no` no cuentan |
| Topes | `traffic_calming=*` en nodos → 10 km/h |

Validado con BRouter 1.7.10 real: Reforma → Estadio Azteca 19.2 km (car-fast: 18.7 km);
CDMX → Cuernavaca 90 km por autopista con 24 maniobras (car-fast: 77 km por atajos, 37).
`scripts/validate_brf.py` comprueba en CI que cada `tag=valor` exista en `lookups.dat`.

## Datos

Nada de datos en el APK. En el primer arranque la app muestra el hardware detectado y
descarga a `/sdcard/CafeBooberNaver/` (o a la carpeta propia de la app si no se concede
"acceso a todos los archivos"):

* `< 4 GB RAM` → tiles de ruteo de **tu estado + 2°**; `≥ 4 GB` → opción "todo México".
* Si no cabe, baja solo lo indispensable: *"Descargando mapa de tu zona…"*.
* Descargas reanudables (HTTP Range).

Desde la PC (más rápido, sin datos móviles):

```bash
python scripts/download_data.py --state "Jalisco" --adb-push     # tu estado
python scripts/download_data.py --adb-gps --adb-push              # zona por GPS del teléfono
python scripts/download_data.py --all --out D:/CafeBooberNaver    # todo México
python scripts/download_data.py --lat 19.43 --lon -99.13 --list   # solo ver qué bajaría
```

`--auto-ip` (geolocalización por IP con ip-api.com) es opt-in porque envía tu IP a un tercero.

Detalles de fuentes, tiles corregidos y cómo regenerar el `.map`: [maps-data/README.md](maps-data/README.md).

## Build

Requisitos: JDK 17 o más nuevo (Android Studio trae su propio JBR), Android SDK 37.
Cadena: Gradle 9.6.0 · AGP 9.5.3 (Kotlin integrado, 2.2.10) · compileSdk/targetSdk 37 · minSdk 26.

Para abrirlo en Android Studio: *File → Open* y elige la carpeta raíz del repo (la que tiene `settings.gradle.kts`).

```bash
./gradlew assembleDebug          # → app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # tests de FeatureFlags y tiles
./gradlew assembleRelease        # minificado (R8); firmado con la llave debug si no hay keystore
```

Solo se empaquetan ABIs ARM (`armeabi-v7a`, `arm64-v8a`); en emuladores x86 el mapa no carga.

### CI/CD

`.github/workflows/android.yml`: tests → validación del perfil → APK debug + release →
revisa que pesen < 30 MB → artefactos. Con un tag `v*` publica los APK y `motonav.brf` en
**Releases**:

```bash
git tag v0.1.0 && git push origin v0.1.0
```

Nota: el release de CI se firma con una llave debug generada en cada corrida. Para updates
sin desinstalar, agrega un keystore propio como secret y un `signingConfig` de release.

## Permisos

| Permiso | Para qué |
|---|---|
| Ubicación precisa | GPS |
| Acceso a notificaciones | Android lo exige para leer las MediaSessions de otras apps. No se leen ni guardan notificaciones |
| Acceso a todos los archivos (opcional, Android 11+) | Usar `/sdcard/CafeBooberNaver` compartido con la PC |
| Internet | Descarga inicial, radares (Overpass), tráfico opcional |

## Pendiente / limitaciones conocidas

* Sin nombres de calle en las instrucciones: `lookups.dat` de BRouter no incluye `name`.
* Búsqueda por texto en el `.poi`: `LIKE` sobre ventanas crecientes alrededor de ti; en
  equipos lentos una búsqueda nacional puede tardar unos segundos.
* La medición de RAM < 100 MB y APK < 30 MB se verifica en CI (APK); la RAM se debe medir en
  equipo real con `adb shell dumpsys meminfo com.cafeboober.naver`.

## Referencias

| Repo | Uso | Licencia |
|---|---|---|
| https://github.com/abrensch/brouter | Motor de ruteo (jar `brouter-1.7.10-ro.jar` en `core/routing/libs`) | MIT |
| https://github.com/mapsforge/vtm | Render de mapas (Maven Central `org.mapsforge:vtm*`) | LGPL v3 |
| https://github.com/mapsforge/mapsforge | Formato .map / .poi | LGPL v3 |
| https://github.com/Salman0x01/PakMap | Referencia de arquitectura | GPL v3 |
| https://github.com/organicmaps/organicmaps | Referencia de UI y búsqueda | Apache 2.0 |

Datos © colaboradores de OpenStreetMap (ODbL).

## Licencia

GPL v3 — ver [LICENSE](LICENSE).
