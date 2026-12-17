# Architecture

The helper is a lightweight, cross-platform Java desktop service that communicates with Forceboard hardware, collects and processes measurements, and exposes them to the Forceboard Metrics web app over localhost.

It is the authoritative hardware interface and measurement collector. The web app owns the UI, athlete management, analytics, and accounts. The helper and web app are maintained independently and communicate only through the documented, versioned [local API](local-api-v1.md); neither depends on the other's internals.

ForceBoard Metrics is split into three repositories: this helper, the web app front end, and a cloud/backend server. The helper hosts the localhost HTTP/WebSocket API; the server handles cloud/backend responsibilities.

## Responsibilities

1. **Bluetooth management:** discover, connect to, and communicate with boards.
2. **Data collection:** record raw sensor measurements at the highest reliable rate, targeting 100 Hz.
3. **Data processing:** validate, timestamp, organize, and process measurements.
4. **Local communication:** expose measurements through a local WebSocket server and HTTP API.
5. **Application management:** manage connection state, errors, logging, and lifecycle.

## Modules

### Bluetooth Manager
Handles all board communication: discovery, connect/disconnect, channel setup, receiving sensor data, detecting interruptions, reconnecting when appropriate, and reporting connection status. Bluetooth details are isolated so the underlying library can be replaced without touching processing or communication code. See [board integration](board-integration.md).

### Data Collector
- Receives measurements from the board and timestamps them as close to receipt as possible.
- Preserves original values and tracks sequence numbers when available.
- Detects missing, duplicated, or invalid measurements.
- Maintains a thread-safe rolling buffer and tracks the actual sampling frequency.

Collection runs independently of the web app. Browser disconnections, slow clients, and rendering delays must never block Bluetooth collection.

### Data Processor
- Decodes raw sensor values and applies calibration when appropriate.
- Calculates derived values: left/right force, total force, and center of pressure, when the hardware supports them.
- Flags invalid or incomplete measurements.

Raw measurements are preserved independently of calculated values; processing must not discard information useful for future analysis.

### Local Communication Server
Provides an HTTP API (status, connect/disconnect, start/stop collection, app info) and a WebSocket server (live measurements, connection and collection status, errors and warnings). Binds to localhost only by default and requires authorization. See [local API v1](local-api-v1.md).

### Application Manager
Initializes components, starts and stops services, manages application state and active collection sessions, coordinates Bluetooth connections, handles shutdown, and maintains diagnostic logs.

## Performance and reliability

- Target 100 Hz (one measurement every 10 ms).
- No blocking operations in the Bluetooth receiving thread; use thread-safe buffers or queues.
- Avoid unnecessary allocation in high-frequency paths.
- Separate collection from WebSocket transmission; support batching (e.g. five measurements every 50 ms). Collection and transmission frequencies are independently configurable.
- Slow or disconnected WebSocket clients must not block collection.
- Handle gracefully: device unavailable, connection interrupted, invalid data, measurement gaps, client disconnects or slow clients, and shutdown during an active session. A failure in one subsystem should not crash the application, and meaningful status is exposed to the web app.

## Security

- Bind to localhost by default.
- Require authorization for control operations, using explicit pairing or token-based authorization.
- Validate incoming requests and restrict browser connections to authorized website origins.
- Do not expose Bluetooth controls to arbitrary websites.
- Never expose user credentials or cloud authentication tokens through the local API.
- Account for CORS, WebSocket origin validation, HTTPS mixed-content rules, and local-network access permissions.

## Cross-platform and packaging

- Single shared Java codebase for Windows, macOS, and Linux; platform-specific code sits behind interfaces.
- Package with its own Java runtime using `jpackage` so users need not install Java.

## Repository layout

A single Gradle project with clear package boundaries. Split into modules only if parts later need independent builds, release lifecycles, or dependency isolation. Replace the placeholder package name below with the one actually used.

```text
.
├── README.md
├── build.gradle.kts
├── settings.gradle.kts
├── docs/
├── packaging/
│   └── jpackage/
└── src/
    ├── main/
    │   ├── java/com/forceboardmetrics/helper/
    │   │   ├── app/             # Startup, lifecycle, coordination
    │   │   ├── boards/
    │   │   │   ├── api/         # Shared board contract and common types
    │   │   │   └── wii/         # Wii-specific Bluetooth, protocol, decoding
    │   │   ├── collection/      # Timestamping, buffers, sampling metrics
    │   │   ├── processing/      # Calibration and derived measurements
    │   │   ├── localapi/
    │   │   │   ├── http/
    │   │   │   ├── websocket/
    │   │   │   ├── security/
    │   │   │   └── dto/         # Versioned API message types
    │   │   ├── config/
    │   │   └── diagnostics/
    │   └── resources/
    ├── test/                    # See testing.md
    └── hardwareTest/            # Opt-in physical-board tests
```

Keep API DTOs separate from internal measurement types so the wire format can evolve independently.

## Development phases

1. **Bluetooth integration:** connect to the board, decode measurements, verify the actual sampling rate.
2. **Data collection:** timestamping, buffering, frequency tracking, integrity over extended sessions.
3. **Local API:** HTTP endpoints, WebSocket streaming to a test client, device and app status.
4. **Web integration:** connect the React app, show status and live data, verify performance at 100 Hz.
5. **Packaging:** platform installers; test installation, startup, and Bluetooth on each OS.

The first milestone targets the Wii Fit Balance Board, based on the Python prototype (`lgundry/forceboardmetrics-linux`, `develop` branch).
