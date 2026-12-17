# ForceBoard Metrics Helper - MVP

## Overview

A Java desktop application that streams real-time force/weight sensor data to a web app via HTTP API. The current MVP focuses on demonstrating the complete pipeline with a simulated Wii Balance Board.

**Data Flow:** FakeBoard (simulated) → Calibration (sensor units → kg) → HTTP API → Web App

## Current Implementation

### Core Components

1. **FakeBoard** (`boards/fake/FakeBoard.java`)
   - Simulates a Wii Balance Board with realistic weight-shift patterns
   - Generates readings at ~10ms intervals (~100 Hz)
   - Supports manual test-data injection via `emit()` or automatic simulation via `startRealisticSimulation()`
   - Typical readings: 50-150 kg total weight distributed across four corners

2. **BoardCalibration** (`boards/calibration/BoardCalibration.java`)
   - Converts raw sensor values to kilograms using linear calibration
   - Per-board, per-corner calibration factors (accounts for manufacturing variance)
   - Wii Balance Board: sensor range 0-1023 raw units → 0-60 kg per corner

3. **CalibratedReadingCollector** (`collection/CalibratedReadingCollector.java`)
   - Collects raw board readings and applies calibration in real-time
   - Outputs `SensorReadingKg` objects with four corner values + total weight
   - Maintains a circular buffer (default 1000 readings)

4. **SensorReadingKg** (`boards/api/SensorReadingKg.java`)
   - Data transfer object: timestamp, four corner kg values, total weight
   - Includes `isReasonableWeight()` validation (0-200 kg range)

5. **SimplifiedAppManager** (`app/SimplifiedAppManager.java`)
   - Orchestrates the pipeline: board → calibration → HTTP API
   - Minimal surface area: connect/disconnect/collect operations
   - Exposes status and readings through HTTP API handler

6. **LocalApiServer** (`localapi/LocalApiServer.java`)
   - Lightweight HTTP server on localhost:9090
   - Endpoints:
     - `GET /status` - board connection status and collection stats
     - `GET /readings` - buffered sensor readings in kg (drains buffer)
     - `GET /boards` - list available boards
     - `POST /boards/{id}/connect` - connect to a board
     - `DELETE /boards/{id}/disconnect` - disconnect from board

## Running the MVP

### Quick Start
```bash
java -cp "build/libs/*:build/classes/java/main" com.forceboardmetrics.helper.ManualTest
```

This will:
1. Start a fake board with Wii Balance Board calibration
2. Begin simulating realistic weight shifts
3. Collect sensor data in kilograms for 5 seconds
4. Display sample readings showing realistic ~100 kg total weight

### HTTP API Test
```bash
# In a separate terminal, while ManualTest is running:

# Check status
curl http://127.0.0.1:9090/status

# Get current readings (in kg)
curl http://127.0.0.1:9090/readings

# List available boards
curl http://127.0.0.1:9090/boards
```

### Example API Response

**Status:**
```json
{
  "connected": true,
  "collecting": true,
  "readingCount": 500,
  "bufferSize": 50,
  "board": "Wii Balance Board"
}
```

**Readings:**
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
    },
    ...
  ]
}
```

## Testing

Run all tests:
```bash
./gradlew test
```

Key test suites:
- `CalibratedReadingCollectorTest` - calibration accuracy, buffer management
- `SimplifiedAppManagerTest` - API format, data pipeline
- `FakeBoardTest` - simulation patterns, light control
- `BoardCalibrationTest` - conversion accuracy

All 30+ tests passing ✓

## Architecture Decisions

### Why This MVP Design?

1. **Simplified Pipeline** - Removed validation layer entirely for minimal complexity
2. **Calibration First** - All sensor values immediately converted to real-world units (kg)
3. **Stateless Readings** - Each `SensorReadingKg` is self-contained, no session state
4. **Drain-on-Read** - HTTP `/readings` endpoint drains buffer, preventing re-delivery
5. **Circular Buffer** - Prevents unbounded memory growth; newest readings preserved

### Next Steps (Post-MVP)

1. **Real Board Support**
   - Implement actual Wii Balance Board Bluetooth communication
   - Replace FakeBoard with RealBoard in AppManager
   - Per-device calibration file storage

2. **WebSocket Streaming**
   - Real-time updates to web app (instead of polling HTTP)
   - Scaffolded in `localapi/WebSocketServer.java`

3. **Multi-Board Support**
   - Board management (connect/disconnect/list)
   - Per-board API endpoints: `/boards/{id}/readings`

4. **Configuration**
   - Calibration file loading from disk
   - Per-user board preferences

## Files Changed/Created

- ✅ `SensorReadingKg.java` - new, kg-based reading DTO
- ✅ `CalibratedReadingCollector.java` - new, calibration-aware collector
- ✅ `SimplifiedAppManager.java` - new, simplified orchestrator
- ✅ `BoardCalibration.java` - completed calibration implementation
- ✅ `Main.java` - MVP entry point
- ✅ `ManualTest.java` - detailed verification script
- ✅ `LocalApiServer.java` - enhanced with board management endpoints
- ✅ Tests for all new components (30+ passing tests)

## Notes for Web App Development

The web app can now:
- Poll `GET http://127.0.0.1:9090/status` for connection status
- Poll `GET http://127.0.0.1:9090/readings` for sensor data in kg
- Display four corner weights independently
- Show total body weight
- Display realistic weight shifts during stance changes

No complex data processing needed on the web app side—data is already calibrated and ready to visualize.
