# ForceBoard Metrics Helper

A lightweight Java desktop service that communicates with Forceboard hardware, collects and processes real-time sensor measurements, and exposes them to the Forceboard Metrics web app via a local HTTP/WebSocket API.

**Current Status**: MVP complete with simulated board, full data pipeline, HTTP API, and comprehensive test coverage.

## Quick Start

### Build
```bash
./gradlew build
```

### Run the Demo
```bash
./run-demo.sh
```

This starts the system with a simulated Wii Balance Board generating realistic weight-shift data at ~100 Hz.

### Test the API
In another terminal:
```bash
# Check connection status
curl http://127.0.0.1:9090/status

# Get current sensor readings (in kg)
curl http://127.0.0.1:9090/readings

# List available boards
curl http://127.0.0.1:9090/boards
```

## Architecture

The helper is split into distinct components that communicate through well-defined interfaces:

```
FakeBoard (simulated hardware)
  ↓ BoardReading every 10ms
CalibratedReadingCollector (applies calibration)
  ↓ SensorReadingKg
ReadingBuffer (circular 1000-reading buffer)
  ↓ HTTP request
LocalApiServer (127.0.0.1:9090)
  ↓ JSON over HTTP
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
- **Hardware abstraction**: `Board` interface allows swapping implementations (FakeBoard ↔ WiiBoard) without touching collection or API code

## API Endpoints

### `GET /status`
Returns connection and collection state:
```json
{
  "connected": true,
  "collecting": true,
  "readingCount": 500,
  "bufferSize": 50,
  "board": "Wii Balance Board"
}
```

### `GET /readings`
Returns all buffered readings (drains buffer):
```json
{
  "readings": [
    {
      "timestampMillis": 1697123456789,
      "topLeftKg": 25.87,
      "topRightKg": 26.98,
      "bottomLeftKg": 27.45,
      "bottomRightKg": 26.74,
      "totalWeightKg": 107.04
    }
  ]
}
```

### `GET /boards`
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

### `POST /boards/{id}/connect`
Connect to a board.

### `DELETE /boards/{id}/disconnect`
Disconnect from a board.

## Testing

Run all tests:
```bash
./gradlew test
```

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
3. All existing code (collection, API, tests) works unchanged

See [board-integration.md](docs/board-integration.md) for detailed guidance.

### Performance Characteristics

- **Target frequency**: 100 Hz (10 ms intervals)
- **Buffer size**: 1000 readings (~10 seconds at 100 Hz)
- **Latency**: <2 ms from sensor receipt to HTTP response
- **Memory footprint**: ~56 KB for buffer + minimal GC in hot path
- **Thread model**: Non-blocking collection, independent API serving

## Next Steps

### Short Term
- Real Wii Balance Board Bluetooth integration
- WebSocket streaming for real-time updates
- Multi-board support with per-board API endpoints

### Medium Term
- Calibration file persistence
- Configuration UI/settings
- Cross-platform packaging with `jpackage`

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
