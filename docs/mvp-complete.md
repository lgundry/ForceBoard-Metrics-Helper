# ForceBoard Metrics Helper - MVP Complete

## Summary

The MVP is now complete! FakeBoard generates realistic weight-shift data that flows through a full data collection and local HTTP API pipeline. The system is ready for web app integration.

## What Was Built

### 1. Data Collection Layer (`collection/`)

**TimestampedReading**
- Wraps BoardReading with wall-clock timestamp
- Records exactly when each reading was received

**ReadingBuffer**
- Thread-safe, bounded rolling buffer (capacity-based, discards oldest when full)
- Prevents memory leaks during long sessions
- Lock-based thread safety (read/write locks)

**ReadingCollector**
- Subscribes to board's reading listener
- Timestamps readings and buffers them
- Tracks reading count and last reception time
- Drain operation clears buffer for transmission

### 2. Local API Server (`localapi/`)

**LocalApiServer**
- Built-in Java HTTP server (no external dependencies needed)
- Listens on `127.0.0.1:9090` by default
- Two endpoints:
  - `GET /status` → board state, collection status, buffer size
  - `GET /readings` → all buffered readings in JSON (drains buffer)
- CORS-enabled for web app access
- Thread-pooled executor (4 threads)

**LocalApiHandler Interface**
- Pluggable handler for data source
- Implementations provide status and readings JSON

### 3. Application Manager (`app/`)

**AppManager**
- Central coordinator for the entire system
- Manages board lifecycle: setup → connect → calibrate → collect
- Owns the API server and collector
- Implements LocalApiHandler
- Simple API: `start()`, `startCollecting()`, `stopCollecting()`, `stop()`

**Main Entry Point**
- Demo runner for development/testing
- Sets up FakeBoard with realistic simulation
- Starts API server and auto-connects
- Graceful shutdown on Ctrl+C

### 4. Enhanced FakeBoard Simulation

**Realistic Weight-Shift Patterns**
- Alternates between three phases (each has duration):
  1. **Centered** (3 seconds) - equal weight distribution
  2. **Left shift** (2 seconds) - smooth weight transfer to left side
  3. **Right shift** (2 seconds) - smooth weight transfer to right side
- 10 ms sampling interval (~100 Hz, as per architecture goals)
- Realistic noise/variation on sensor values
- Sensor values range 0-1023 (Wii Balance Board range)

**Example output:**
```
Centered:  TL=450±25, TR=450±25, BL=450±25, BR=450±25
Left:      TL=600, TR=550, BL=350, BR=350 (progresses over 2s)
Right:     TL=350, TR=350, BL=600, BR=550 (progresses over 2s)
```

## API Usage Examples

### Status Endpoint
```bash
$ curl http://127.0.0.1:9090/status
{
  "connected": true,
  "collecting": true,
  "readingCount": 1234,
  "bufferSize": 42
}
```

### Readings Endpoint
```bash
$ curl http://127.0.0.1:9090/readings
{
  "readings": [
    {
      "timestampMillis": 1702853400123,
      "sequence": 0,
      "topLeft": 445,
      "topRight": 452,
      "bottomLeft": 448,
      "bottomRight": 455
    },
    {
      "timestampMillis": 1702853400133,
      "sequence": 1,
      "topLeft": 448,
      "topRight": 455,
      "bottomLeft": 451,
      "bottomRight": 458
    }
  ]
}
```

## Test Coverage

**13 tests, 100% pass rate:**

1. **FakeBoardTest** (6 tests) - Board contract compliance
   - Starts disconnected
   - Setup→Connect flow
   - Calibration fails when disconnected
   - Disconnect is idempotent
   - Light control requires connection
   - Simulation lifecycle

2. **ReadingBufferTest** (4 tests) - Buffer behavior
   - Starts empty
   - Add and drain operations
   - Discards oldest when full (capacity respected)
   - Drain clears buffer

3. **AppManagerIntegrationTest** (3 tests) - Full system integration
   - Server starts and responds to status
   - Collecting populates buffer with readings
   - Status reflects collection state correctly

## Running the Demo

### Quick start:
```bash
./run-demo.sh
```

The app will:
1. Build the project
2. Start HTTP server on `127.0.0.1:9090`
3. Connect to FakeBoard
4. Begin realistic simulation
5. Wait for client requests

### In another terminal:
```bash
# Check status
curl http://127.0.0.1:9090/status | python3 -m json.tool

# Get readings (this drains the buffer)
curl http://127.0.0.1:9090/readings | python3 -m json.tool

# Monitor in a loop
watch -n 1 'curl -s http://127.0.0.1:9090/status | python3 -m json.tool'
```

### Stop the server:
Press Ctrl+C in the main terminal.

## Directory Structure

```
src/main/java/com/forceboardmetrics/helper/
├── app/
│   ├── Main.java           # Demo entry point
│   └── AppManager.java     # Coordinator
├── boards/
│   ├── api/                # (existing) Board contract
│   └── fake/               # (enhanced) Realistic simulation
├── collection/             # NEW
│   ├── TimestampedReading.java
│   ├── ReadingBuffer.java
│   └── ReadingCollector.java
└── localapi/               # NEW
    ├── LocalApiServer.java
    └── LocalApiHandler.java
```

## Next Steps (Post-MVP)

1. **Real Bluetooth Integration**
   - Implement WiiBoard or other hardware
   - Follow existing Board interface
   - Run existing tests to verify contract compliance

2. **Data Processing Layer**
   - Calibration support
   - Derived values (left/right force, center of pressure)
   - Invalid data detection

3. **WebSocket Support** (optional for real-time performance)
   - Consider Tyrus or Jetty if HTTP polling is insufficient
   - Push model instead of pull

4. **Platform Packaging**
   - `jpackage` configuration for Windows, macOS, Linux
   - Bundled JVM, single-click installers

5. **Web App Integration**
   - React component to fetch from `/status` and `/readings`
   - Display live sensor readings
   - Connection status indicators

## Technical Decisions

- **Thread Safety**: ReentrantReadWriteLock for buffer (read-heavy workload)
- **HTTP Server**: Built-in Java HttpServer (no external web framework needed for MVP)
- **JSON**: Manual String concatenation for now (lightweight, no extra deps); can migrate to Gson if schema gets complex
- **Simulation**: Deterministic patterns (not random) to aid debugging; can extend with parametrized scenarios
- **Port**: Hardcoded 9090 for now; can make configurable in AppManager constructor
- **Buffer Size**: 1000 readings (~10 seconds at 100 Hz); tunable via constructor

## Known Limitations

- HTTP polling only (no WebSocket push)
- No authentication yet (localhost-only binding mitigates risk for MVP)
- Status/readings endpoints don't support filtering or pagination
- Calibration is stubbed (always succeeds)
- No error recovery if Bluetooth fails (Phase 1: implement real hardware)

## Files Changed

```
Modified:
  build.gradle.kts (added Gson dependency, main class)
  src/main/java/com/forceboardmetrics/helper/boards/fake/FakeBoard.java (enhanced simulation)

Added:
  src/main/java/com/forceboardmetrics/helper/app/Main.java
  src/main/java/com/forceboardmetrics/helper/app/AppManager.java
  src/main/java/com/forceboardmetrics/helper/collection/TimestampedReading.java
  src/main/java/com/forceboardmetrics/helper/collection/ReadingBuffer.java
  src/main/java/com/forceboardmetrics/helper/collection/ReadingCollector.java
  src/main/java/com/forceboardmetrics/helper/localapi/LocalApiServer.java
  src/main/java/com/forceboardmetrics/helper/localapi/LocalApiHandler.java
  src/test/java/com/forceboardmetrics/helper/app/AppManagerIntegrationTest.java
  src/test/java/com/forceboardmetrics/helper/collection/ReadingBufferTest.java
  run-demo.sh
```

## Commit Hash

See: `git log --oneline | head -1`

## Ready for Web App

The web app can now:
- Poll `/status` for connection and collection state
- Poll `/readings` every 100-200ms to retrieve buffered sensor data
- Render real-time force measurements from FakeBoard
- Verify performance and integration before real hardware
