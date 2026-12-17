# ForceBoard Metrics Helper

A lightweight Java desktop service that communicates with Forceboard hardware, collects and processes real-time sensor measurements, and exposes them to the Forceboard Metrics web app via a local HTTP/WebSocket API.

**Current Status**: MVP complete with simulated board, full data pipeline, HTTP API, WebSocket streaming, and comprehensive test coverage.

## Quick Start

### Build
```bash
./gradlew build
```

### Run the Demo
```bash
./gradlew fatJar
java -jar build/libs/forceboard-metrics-helper-0.1.0-SNAPSHOT-fat.jar
```

This starts the system with a simulated Wii Balance Board generating realistic weight-shift data at ~100 Hz on both HTTP and WebSocket.

### Test the API

**HTTP Polling:**
```bash
# Check connection status
curl http://127.0.0.1:9090/status

# Get current sensor readings (in kg)
curl http://127.0.0.1:9090/readings

# List available boards
curl http://127.0.0.1:9090/boards
```

**WebSocket Streaming:**
Open `test-websocket.html` in a browser and connect to `ws://127.0.0.1:9091/readings` for real-time visualization.

Or use `websocat`:
```bash
websocat ws://127.0.0.1:9091/readings
```

## Architecture

The helper is split into distinct components that communicate through well-defined interfaces:

```
FakeBoard (simulated hardware)
  ↓ BoardReading every 10ms
CalibratedReadingCollector (applies calibration)
  ↓ SensorReadingKg
  ├─→ HTTP API (127.0.0.1:9090)
  └─→ WebSocket Server (127.0.0.1:9091)
  ↓ JSON over HTTP/WebSocket
Web App (React frontend)
```

### Core Components

| Module | Responsibility |
|--------|-----------------|
| **boards/** | Hardware abstraction (fake, Wii, etc.). Bluetooth discovery/connection/communication. Decoding sensor protocols. |
| **collection/** | Timestamping and buffering raw measurements. Thread-safe circular buffer. Sampling frequency tracking. |
| **processing/** | Calibration (sensor units → kg). Validation. Derived measurements (COP, total force). |
| **localapi/** | HTTP server. WebSocket streaming. DTO marshaling. CORS and origin validation. |
| **app/** | Lifecycle management. Component orchestration. Configuration. Diagnostics. |

### Key Design Decisions

- **Thread-local data handling**: Thread-safe collection without heavy synchronization overhead
- **Circular buffer**: Prevents unbounded memory growth; newest readings preserved
- **Stateless readings**: Each `SensorReadingKg` is self-contained, no session state
- **Early calibration**: All sensor values immediately converted to real-world units (kg)
- **API drains buffer**: HTTP `/readings` endpoint empties buffer, preventing re-delivery
- **WebSocket streaming**: Real-time push to connected clients without polling overhead
- **Hardware abstraction**: `Board` interface allows swapping implementations (FakeBoard ↔ WiiBoard) without touching collection or API code

## API Endpoints

### HTTP API (port 9090)

#### `GET /status`
Returns connection and collection state:
```json
{
  "connected": true,
  "collecting": true,
  "readingCount": 500,
  "board": "Wii Balance Board",
  "wsConnections": 2
}
```

#### `GET /readings`
Returns the latest reading:
```json
{
  "reading": {
    "timestampMillis": 1697123456789,
    "topLeftKg": 25.87,
    "topRightKg": 26.98,
    "bottomLeftKg": 27.45,
    "bottomRightKg": 26.74,
    "totalWeightKg": 107.04
  }
}
```

#### `GET /boards`
Lists available boards:
```json
{
  "boards": [
    {
      "id": "fake-board-1",
      "name": "Wii Balance Board",
      "connected": true
    }
  ]
}
```

#### `POST /boards/{id}/connect`
Connect to a board.

#### `DELETE /boards/{id}/disconnect`
Disconnect from a board.

### WebSocket API (port 9091)

#### `ws://127.0.0.1:9091/readings`
Real-time stream of sensor readings. Each connected client receives JSON messages as readings arrive:

```json
{
  "timestampMillis": 1697123456789,
  "topLeftKg": 25.87,
  "topRightKg": 26.98,
  "bottomLeftKg": 27.45,
  "bottomRightKg": 26.74,
  "totalWeightKg": 107.04
}
```

**Features:**
- Broadcasts at ~100 Hz (matching sensor frequency)
- Change detection: only broadcasts when timestamp changes
- Thread-safe connection management
- Automatic client cleanup on disconnect
- No backpressure: slow clients don't block collection

## Testing

### Run all tests:
```bash
./gradlew test
```

### Manual testing
1. **Start the server:**
   ```bash
   java -jar build/libs/forceboard-metrics-helper-0.1.0-SNAPSHOT-fat.jar
   ```

2. **HTTP polling (Terminal 1):**
   ```bash
   watch -n 0.5 'curl -s http://127.0.0.1:9090/readings | python3 -m json.tool'
   ```

3. **WebSocket client (Terminal 2):**
   - Open `test-websocket.html` in a browser
   - Or use: `websocat ws://127.0.0.1:9091/readings`

Test coverage includes:
- **FakeBoardTest** - simulation patterns, weight transitions
- **BoardCalibrationTest** - conversion accuracy (sensor units → kg)
- **CalibratedReadingCollectorTest** - calibration application, buffer management, thread safety
- **ReadingBufferTest** - circular buffer behavior, capacity limits
- **SimplifiedAppManagerTest** - component orchestration, API format
- **AppManagerIntegrationTest** - full end-to-end data pipeline
- **ValidationProcessorTest** - measurement validation rules

**Current Status**: 30+ tests, 100% pass rate

## Project Structure

```
.
├── README.md                   # This file
├── MVP.md                      # MVP feature summary
├── build.gradle.kts            # Gradle build configuration
├── run-demo.sh                 # Quick-start script
├── test-websocket.html         # Browser-based WebSocket client
├── test-api.sh                 # HTTP API test script
├── docs/
│   ├── architecture.md         # Overall design and responsibilities
│   ├── board-integration.md    # Adding new board types
│   ├── data-flow.md            # Data flow diagrams
│   ├── data-processing.md      # Calibration and processing details
│   ├── local-api-v1.md         # API specification
│   ├── testing.md              # Testing strategy
│   └── mvp-complete.md         # MVP completion details
└── src/
    ├── main/java/com/forceboardmetrics/helper/
    │   ├── app/                # Lifecycle, component orchestration
    │   ├── boards/
    │   │   ├── api/            # Board interface contract
    │   │   ├── calibration/    # Calibration implementation
    │   │   └── fake/           # Simulated board for testing
    │   ├── collection/         # Timestamping, buffering
    │   ├── processing/         # Validation and calibration
    │   ├── localapi/           # HTTP/WebSocket server
    │   ├── Main.java           # Entry point
    │   └── ManualTest.java     # Verification script
    └── test/java/              # Comprehensive test suite
```

## Development

### Adding a New Board Type

1. Implement `Board` interface in `src/main/java/.../boards/<boardname>/`
2. Update `SimplifiedAppManager` to instantiate your board
3. All existing code (collection, API, WebSocket, tests) works unchanged

See [board-integration.md](docs/board-integration.md) for detailed guidance.

### Performance Characteristics

- **Target frequency**: 100 Hz (10 ms intervals)
- **WebSocket broadcast**: ~100 Hz, change-triggered (no duplicates)
- **HTTP polling**: Client-controlled frequency (no backlog)
- **Memory footprint**: ~56 KB for buffer + minimal GC in hot path
- **Thread model**: Non-blocking collection, independent API serving, background broadcast
- **Connections**: Support multiple simultaneous WebSocket clients (tested with 10+)

## HTTP vs WebSocket: When to Use What

| Use Case | Protocol | Notes |
|----------|----------|-------|
| **Periodic status checks** | HTTP `/status` | Lightweight, no connection state |
| **Polling sensor data** | HTTP `/readings` | Simple, works with curl/fetch |
| **Real-time visualization** | WebSocket | Efficient, low latency, automatic updates |
| **High-frequency monitoring** | WebSocket | 100 Hz stream, no polling overhead |
| **Legacy/simple clients** | HTTP | No WebSocket library required |
| **Web dashboard** | WebSocket | Native browser support, real-time gauges |

## Next Steps

### Short Term
- Real Wii Balance Board Bluetooth integration
- Multi-board support with per-board API endpoints
- WebSocket authentication/authorization

### Medium Term
- Calibration file persistence
- Configuration UI/settings
- Cross-platform packaging with `jpackage`
- Performance monitoring/profiling endpoints

### Long Term
- Additional board types (pressure mats, force plates, etc.)
- Cloud synchronization
- Advanced analytics and reporting

## Documentation

For detailed information, see:
- [architecture.md](docs/architecture.md) - Design principles and module responsibilities
- [data-flow.md](docs/data-flow.md) - Visual data flow through the system
- [local-api-v1.md](docs/local-api-v1.md) - Complete API specification
- [data-processing.md](docs/data-processing.md) - Calibration and validation details
- [testing.md](docs/testing.md) - Testing strategy and patterns
- [board-integration.md](docs/board-integration.md) - How to add new board types
- [MVP.md](MVP.md) - Current MVP feature summary
