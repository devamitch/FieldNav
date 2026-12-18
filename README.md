# FieldNav Mini

**Native Kotlin & Jetpack Compose Agricultural Navigation & Precision Guidance Application**

Inspired by precision tractor guidance systems such as **TAFE TERRA LATITUDE** and **FieldBee**, FieldNav Mini demonstrates end-to-end agricultural navigation engineering: GeoJSON field loading, MapLibre Native rendering (with offline fallback), tractor/implement geometry, AB straight parallel swath generation, live cross-track error telemetry, simulated & real foreground device GPS, Room track recording, and a Dijkstra vs. A* Route Lab.

---

## Table of Contents
1. [Architecture Overview](#architecture-overview)
2. [React Native to Kotlin/Android Mental Model](#react-native-to-kotlinandroid-mental-model)
3. [Milestone-by-Milestone Learning Guide](#milestone-by-milestone-learning-guide)
4. [GeoJSON Deep Dive](#geojson-deep-dive)
5. [MapLibre Rendering & Tile Service Requirements](#maplibre-rendering--tile-service-requirements)
6. [AB Parallel Guidance vs. Dijkstra / A*](#ab-parallel-guidance-vs-dijkstra--a)
7. [Emulator & Physical Device Setup / ADB Commands](#emulator--physical-device-setup--adb-commands)
8. [Future Python FastAPI Backend Integration Plan](#future-python-fastapi-backend-integration-plan)
9. [Known Limitations & Next Steps](#known-limitations--next-steps)

---

## Architecture Overview

FieldNav Mini follows **MVVM + Clean Repository Interfaces + Atomic UI Design**:

```text
Compose UI (4 Floating Tabs + @Serializable Nested NavHost)
   ├── Tab 1: Cockpit      -> Full-bleed MapLibre + Top Capsule + Expandable 2-Detent Sheet
   ├── Tab 2: Fields       -> Fields List -> Field Detail
   ├── Tab 3: Tracks       -> Tracks List -> Track Detail
   └── Tab 4: Workspace    -> Hub -> Tractor & Implement | Route Lab | Settings & 3 Themes | Field Guide
   │
   ├── Atomic UI: atoms/ (AtomicPrimitives) -> molecules/ (FloatingPillTabBar, LedLightbarGauge, Thumbnails) -> organisms/
   └── Core: core/constants/AppConstants.kt & core/utils/Formatters.kt
   ▲  StateFlow<NavigationUiState>           │  User intents
   │                                         ▼
FieldNavViewModel
   ├── Geo Engine: GeoJsonParser, CoordinateConverter, GuidanceGenerator, CrossTrackCalculator
   ├── Route Lab: RoutePlanner, Dijkstra, AStar
   ├── Location: LocationSimulator, DeviceLocationManager (FusedLocationProviderClient)
   ├── Tracking: TrackRecorder
   ├── Mapping: MapLibreMapView + MapStyleConfig (OpenGL ES + 3-Theme Adaptive GeoJSON Layers)
   └── Repositories:
        ├── FieldRepository   ──► AssetFieldRepository (now) / ApiFieldRepository (future FastAPI)
        ├── TrackRepository   ──► RoomTrackRepository (SQLite)
        └── VehicleRepository ──► RoomVehicleRepository (SQLite)
```

---

## React Native to Kotlin/Android Mental Model

| Concept | React Native / TypeScript | Native Android / Kotlin |
|---|---|---|
| UI Rendering | JSX components + `StyleSheet` | `@Composable` functions + `Modifier` (`atoms/`, `molecules/`, `organisms/`) |
| State | `useState` / Zustand / Redux | `MutableStateFlow` in `ViewModel` + `collectAsStateWithLifecycle()` |
| Async Work | `async/await` + Promises | Kotlin `suspend` functions + `Coroutines` (`viewModelScope`, `Dispatchers.IO`) |
| Observable Streams | RxJS / EventEmitters | `Flow<T>` / `StateFlow<T>` |
| Local Persistence | `expo-sqlite` / AsyncStorage | **Room Database** (`@Entity`, `@Dao`, `@Database`) + **DataStore** |
| Navigation | React Navigation (Tab + Stack) | **Navigation Compose `@Serializable` Nested Graphs** (`FloatingPillTabBar` / `NavigationRail`) |
| Location Listeners | `watchPositionAsync` | `FusedLocationProviderClient.requestLocationUpdates` + `LocationCallback` |

---

## Milestone-by-Milestone Learning Guide

### Milestone 1: iOS-Inspired Cockpit Shell, Atomic UI & 3 Themes
- **What**: Configured Gradle (`minSdk = 24`), unique `applicationId`, bundled Google Fonts (`Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono`), adaptive launcher icon, **3 live-switchable iOS themes** (`iOS Daylight`, `CarPlay Obsidian`, `Warm Titanium Sage`), and a clean **4-tab Floating Pill navigation shell** (`Cockpit`, `Fields`, `Tracks`, `Workspace`) with type-safe `@Serializable` nested screens (`FieldDetail`, `TrackDetail`, `VehiclesConfig`, `RouteLab`, `Settings`, `FieldGuide`).
- **Why**: Keeps the cab map uncluttered (`4 tabs max`) with spring-eased glass HUD surfaces, nested drill-down stacks, and adaptive tablet `NavigationRail` support.
- **TAFE Relevance**: Tractor cab displays must remain legible in both bright sun (`iOS Daylight`, `Titanium Sage`) and night operations (`CarPlay Obsidian`) with `48.dp+` touch targets.

### Milestone 2: GeoJSON Loading & Parsing
- **What**: Bundled synthetic rectangular field (`demo-field.geojson`) and secondary field (`devanahalli-terrace.geojson`) near Bengaluru, India (`13.14° N, 77.60° E`), parsed by `GeoJsonParser` and loaded via `AssetFieldRepository`.
- **Input -> Output**: Raw JSON text from `assets/fields/` -> validated `GeoJsonFeatureDto` -> domain `FieldBoundary` -> `NavigationUiState.activeField`.
- **TAFE Relevance**: Farms import paddock boundaries from standard GIS exports (QGIS, tractors, government cadastres).

### Milestone 3: MapLibre Native Rendering
- **What**: Embedded MapLibre OpenGL ES (`org.maplibre.gl:android-sdk-opengl`) via `AndroidView` with lifecycle forwarding and dedicated `GeoJsonSource` + `Layer` stacks (`FillLayer` for field polygon, `LineLayer` for boundary/swaths/tracks/routes, `CircleLayer`/`SymbolLayer` for A/B markers & rotating tractor icon).
- **Offline Fallback**: `MapStyleConfig` defaults to configurable OpenStreetMap raster tiles and automatically switches to an offline background-only style if network tiles fail.
- **TAFE Relevance**: Precision guidance must never disappear when cellular connectivity drops in rural fields.

### Milestone 4: Tractor GPS Simulator
- **What**: `LocationSimulator` drives a continuous multi-pass path inside the active field (or along generated AB swaths) at `~2.4 m/s` (`8.6 km/h`) with Start, Pause, and Reset.
- **Input -> Output**: Field polygon / swaths -> `StateFlow<TractorLocationState>` -> HUD + rotating MapLibre tractor marker.

### Milestone 5: Foreground Device GPS
- **What**: `DeviceLocationManager` uses `FusedLocationProviderClient` with runtime `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` checks (never requesting `ACCESS_BACKGROUND_LOCATION`), accuracy & timestamp validation, and clean `removeLocationUpdates()` teardown.
- **Off-field Honesty**: If your physical phone is outside Bengaluru, FieldNav Mini displays your real coordinates and an "outside active field" badge rather than warping you into the demo plot.

### Milestone 6: Implement Config & AB Parallel Guidance
- **What**: Editable tractor & implement dimensions (`workingWidthMeters = 4.0`, `overlapMeters = 0.10` -> `3.90 m` effective spacing), dual AB placement (tap map OR drop at tractor position), and `GuidanceGenerator`.
- **How**: `CoordinateConverter` projects WGS84 degrees into local East/North metres relative to the field centroid, computes unit vector `u` and perpendicular normal `n`, shifts lines by `k * spacing`, clips infinite lines against polygon edges, and projects endpoints back to WGS84.

### Milestone 7: Cross-Track Error (XTE)
- **What**: `CrossTrackCalculator` projects the tractor onto the nearest swath in local metres, supporting both forward (`A -> B`) and return (`B -> A`) passes, returning perpendicular distance, `ON_LINE` (`<= 0.15 m`) / `STEER_LEFT` / `STEER_RIGHT`, and current vs. desired heading.
- **TAFE Relevance**: Drives the cab lightbar so an operator stays aligned within centimetres (no autonomous steering actuation).

### Milestone 8: Route Lab (Dijkstra & A*)
- **What**: Interactive 7-node weighted headland/access graph (`Gate`, `W-Head`, `Pump`, `Culvert`, `N-Track`, `Wet Spot`, `Depot`) with terrain cost multipliers (`1.0x` firm bund vs. `2.1x` damp furrow).
- **Algorithms**: `Dijkstra` expands purely by cumulative cost `g(n)`; `AStar` adds an admissible straight-line metric heuristic `h(n)` scaled by minimum edge multiplier (`f(n) = g(n) + h(n)`), exploring fewer or equal nodes for the same optimal path.

### Milestone 9: Track Recording & Room Persistence
- **What**: `TrackRecorder` captures jitter-filtered (`>= 0.5 m`) GPS points with Start/Pause/Resume/Save, computes total distance, serializes to a GeoJSON `LineString`, and persists via `RoomTrackRepository` into SQLite (`FieldNavDatabase`).

### Milestones 10 & 11: Verification, Offline Operation & FastAPI Blueprint
- **What**: Pure-JVM unit tests verify geometry, cross-track, Dijkstra/A*, GeoJSON parsing, repository loading, and track recording. Repository interfaces prepare clean FastAPI integration.

---

## GeoJSON Deep Dive

- **What GeoJSON Means**: RFC 7946 open standard JSON format for encoding geographic geometries (`Point`, `LineString`, `Polygon`) and feature metadata (`properties`).
- **Why Longitude Comes Before Latitude**: GeoJSON follows mathematical Cartesian `(X, Y)` order (`[east-west longitude, north-south latitude]`), whereas `LatLng` / `GeoPoint` APIs often use `(latitude, longitude)`. `GeoJsonParser` translates `[lon, lat]` into `GeoPoint(latitude, longitude)` at the boundary so domain math never mixes them up.
- **Geometry Types Used**:
  - `Polygon`: Closed ring of coordinates (`first == last`) representing field boundaries.
  - `LineString`: Ordered coordinate sequence representing AB lines, parallel swaths, recorded tracks, and calculated routes.
  - `Point`: Single coordinate representing tractor position, A/B markers, and graph nodes.

---

## MapLibre Rendering & Tile Service Requirements

- **SDK**: `org.maplibre.gl:android-sdk-opengl:11.8.0` (OpenGL ES backend chosen for broad emulator & physical device compatibility, zero paid API keys).
- **Online Tile Service**: Defaults to OpenStreetMap raster tiles (`https://tile.openstreetmap.org/{z}/{x}/{y}.png`). Internet connectivity is required for basemap tiles; production deployments with heavy traffic should point **Settings → Raster Tile URL Template** to a dedicated tile server compliant with OSM's Tile Usage Policy.
- **Offline Fallback**: Bundled fields, Room tracks, AB guidance, and Route Lab work 100% offline. If tiles are unreachable, MapLibre renders a local background style so all GeoJSON overlays remain visible and interactive. (Full offline basemap tiles are not claimed since offline `.pmtiles`/`.mbtiles` packs are not bundled.)

---

## AB Parallel Guidance vs. Dijkstra / A*

- **AB Parallel Guidance (Coverage-Path Geometry)**: Generates evenly spaced work lines across an area at `effectiveSpacing = workingWidth - overlap` by offsetting perpendicularly in local metres and clipping against the field boundary polygon.
- **Dijkstra & A* (Graph Pathfinding)**: Finds the lowest-cost path between discrete waypoints along permitted headland/access edges. They are **not** used to generate parallel work swaths.

---

## Emulator & Physical Device Setup / ADB Commands

### 1. List Connected Emulators / Phones
```bash
adb devices
```

### 2. Build & Install Debug APK
```bash
./gradlew assembleDebug
./gradlew installDebug
# Or target a specific device serial from `adb devices`:
adb -s <DEVICE_SERIAL> install -r app/build/outputs/apk/debug/app-debug.apk
```

### 3. Run Unit Tests
```bash
./gradlew :app:testDebugUnitTest
```

### 4. Set Simulated Location on Android Emulator
- **Option A (Android Studio GUI)**: Click `...` (Extended Controls) on the emulator sidebar -> **Location** -> search `13.1400, 77.5999` (Bengaluru demo field) -> **Set Location**.
- **Option B (ADB / Telnet Console)**:
```bash
adb emu geo fix 77.5995 13.1398
```
*(Note: `adb emu geo fix` takes `<longitude> <latitude>` order!)*

---

## Future Python FastAPI Backend Integration Plan & Senior Navigation Architecture

FieldNav Mini defines `FieldRepository`, `TrackRepository`, and `VehicleRepository` interfaces alongside real **OkHttp WebSocket**, **Retrofit REST**, **gRPC `.proto`**, and **ISOBUS-GEO** modules:

### 1. Big-Farm Scalable Mapping (`SpatialFieldIndex.kt`)
- **Viewport Bounding-Box Culling (`GeoBoundingBox.intersects`)**: Filters fields and hundreds of parallel swaths to only geometries overlapping the visible map camera.
- **Douglas-Peucker Simplification (`simplifyRing`)**: Compresses multi-hundred-vertex commercial estate boundaries (`assets/fields/big-estate-farm.geojson`, ~24 ha) cleanly so MapLibre OpenGL renders smoothly without thermal throttling.
- **Diffed MapLibre Updates (`SourceRenderCache`)**: Only updates changed `GeoJsonSource` layers on GPS ticks so static field boundaries and parallel swaths are never re-serialized 3×/sec.

### 2. Virtual Line Models & Waypoint Generation Framework (`WaypointFramework.kt`)
- Converts straight AB parallel swaths into sequenced **Boustrophedon** ("ox-turning") passes (`PASS_ENTRY`, `PASS_EXIT`, `HEADLAND_TURN`).
- Generates smooth quadratic Bezier headland U-turn arcs sized by `TractorConfig.minTurningRadiusMeters`, toggleable live in **Route Lab → Show Curved Headland Turns on Map**.

### 3. ISOBUS-GEO (`ISO 11783-10 TASKDATA.XML` — `IsobusTaskXmlCodec.kt`)
- Exports and parses standard ISOXML tractor terminal files (`<PFD>` Partfield, `<PLN>` Exterior Polygon, `<GPN>` Guidance Pattern with swath width in millimetres, `<TSK>`/`<TLG>` Task Logs).
- Inspect and run a live round-trip XML export/import verification inside **Fields → Field Detail → ISOBUS-GEO**.

### 4. Real-Time WebSockets, REST & gRPC Cloud Sync (`FieldCloudSync.kt` + `docs/proto/fieldnav_sync.proto`)
- **OkHttp WebSocket (`TelemetryWebSocketClient`)**: Streams live `TractorTelemetryPacket` JSON packets over `ws://.../ws/telemetry` or `wss://.../ws/telemetry`, controllable from **Workspace → Settings → WebSocket Telemetry**.
- **Retrofit REST (`FieldCloudApi`)**: Declares `@GET("api/v1/fields")` and `@POST("api/v1/tracks/sync")` endpoints for FastAPI.
- **gRPC Contract (`docs/proto/fieldnav_sync.proto`)**: Defines `FieldNavSyncService` (`StreamTelemetry`, `SyncFieldBoundaries`, `UploadRecordedTrack`).

### 5. Python Algorithm Prototyping & CI/CD
- **Python Sandbox (`docs/python_prototypes/fieldnav_algorithms.py`)**: Mirrors tangent-plane projection, Haversine distance, Dijkstra, and A* in pure Python for rapid algorithm prototyping (`python3 docs/python_prototypes/fieldnav_algorithms.py`).
- **CI/CD Workflow (`docs/ci_cd_pipeline.yml`)**: GitHub Actions pipeline running `:app:testDebugUnitTest`, Python algorithm verification, and `:app:assembleDebug`.

### Local Development Networking
- Bind FastAPI to all interfaces: `uvicorn app.main:app --host 0.0.0.0 --port 8000`
- **Android Emulator**: connect to `http://10.0.2.2:8000` (configured in **Settings**).
- **Physical Phone**: ensure phone and dev computer share the same Wi-Fi network and configure the computer's LAN IP (e.g., `http://<LAN_IP>:8000`) in **Settings**.
- **Security**: Debug builds include a debug-only `network_security_config.xml` permitting HTTP for local development; release builds enforce HTTPS.

---

## Known Limitations & Next Steps

- **Local Projection**: Tangent-plane cosine-latitude approximation is exact for agricultural estates (<10 km), not continental spans.
- **AB Mode**: Currently implements AB Straight parallel swaths + curved headland turns; future milestones can add A+ heading and Curved AB contours.
- **Offline Basemap**: Fallback mode displays field/guidance vectors cleanly without tiles; adding bundled `.pmtiles` or MapLibre `OfflineManager` packs is a straightforward next step.
