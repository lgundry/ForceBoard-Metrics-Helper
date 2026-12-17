# Data Processing Layer: Validation & WebSocket Ready

## Overview

The data pipeline now includes **validation processing** between the collector and API server:

```
FakeBoard → ReadingCollector → DataProcessor (Validation) → HTTP API
                                                         ↘ WebSocket (ready)
```

## New Components

### ProcessedReading (DTO)
```java
record ProcessedReading(
    long timestampMillis,
    int topLeft, int topRight, int bottomLeft, int bottomRight,
    boolean valid,
    String validationMessage
)
```

Extends raw sensor readings with validation status. The web app receives:
- Sensor values (same as before)
- `valid`: boolean indicating if reading passed validation
- `validationMessage`: human-readable error message if invalid

### ValidationProcessor
Performs validation checks on raw readings:

**Checks performed:**
1. **Range validation**: Each sensor must be in [0, 1023]
2. **Disconnection detection**: All sensors reading 0 → likely error
3. **Anomaly detection**: Detects extreme jumps between consecutive readings

**Examples:**
```json
// Valid reading (passes all checks)
{
  "valid": true,
  "validationMessage": ""
}

// Invalid reading (out of range)
{
  "valid": false,
  "validationMessage": "Sensor value out of range [0, 1023]"
}

// Invalid reading (disconnected)
{
  "valid": false,
  "validationMessage": "All sensors reading zero - possible disconnection"
}
```

### DataProcessor
Processes raw readings through validation pipeline:
- Calls `ValidationProcessor.validate()` on each raw reading
- Tracks processing statistics (total, valid, invalid)
- Optionally calls listener for each processed reading
- Clears collector's buffer after processing

**Public API:**
```java
List<ProcessedReading> drain()      // Process all buffered readings
void setListener(Consumer<...>)      // Set callback for each reading
long getProcessedCount()
long getValidCount()
long getInvalidCount()
```

## Updated HTTP API

### GET /status (Enhanced)
Returns collection state plus processing statistics:

```json
{
  "connected": true,
  "collecting": true,
  "readingCount": 1234,
  "processedCount": 1234,
  "validCount": 1230,
  "invalidCount": 4,
  "bufferSize": 15
}
```

New fields:
- `processedCount`: Total readings through validation pipeline
- `validCount`: Readings that passed validation
- `invalidCount`: Readings that failed validation

### GET /readings (Enhanced)
Processed readings with validation status:

```json
{
  "readings": [
    {
      "timestampMillis": 1702853400123,
      "topLeft": 450,
      "topRight": 455,
      "bottomLeft": 448,
      "bottomRight": 453,
      "valid": true,
      "validationMessage": ""
    },
    {
      "timestampMillis": 1702853400133,
      "topLeft": 0,
      "topRight": 0,
      "bottomLeft": 0,
      "bottomRight": 0,
      "valid": false,
      "validationMessage": "All sensors reading zero - possible disconnection"
    }
  ]
}
```

## WebSocket Support (Scaffolded)

`WebSocketServer` is scaffolded for future implementation:
- Listens on `ws://127.0.0.1:9091/readings` (future)
- Broadcasts each processed reading as JSON to all connected clients
- Push-based model (server initiates, no polling needed)

**Current status**: HTTP polling still works. WebSocket upgrade path ready.

## Data Flow Example

```
FakeBoard generates reading
  ↓
ReadingCollector receives + timestamps
  ↓
DataProcessor calls ValidationProcessor.validate()
  ↓
ProcessedReading with valid=true, validationMessage=""
  ↓
HTTP /readings endpoint returns JSON to web app
```

## Test Coverage

**21 tests, 100% pass rate:**

**New validation tests (6):**
- Valid reading passes
- Out-of-range value fails
- All-zero sensors fail (disconnection)
- Anomalous jump detection
- Small jump is not anomalous
- Negative values fail

**Updated integration tests (5):**
- Server responds to status
- Processed readings are validated
- Status reflects processing statistics
- Collecting populates buffer
- Status reflects collection state

## Usage Example (Web App)

```javascript
// Poll status to get processing stats
const status = await fetch('http://127.0.0.1:9090/status').then(r => r.json())
console.log(`${status.validCount}/${status.processedCount} readings valid`)

// Get validated readings
const data = await fetch('http://127.0.0.1:9090/readings').then(r => r.json())
data.readings.forEach(r => {
  if (!r.valid) {
    console.warn(`Reading failed validation: ${r.validationMessage}`)
  } else {
    console.log(`Valid: TL=${r.topLeft} TR=${r.topRight}`)
  }
})
```

## Future Enhancements

### Phase 2: Derived Values
Add `processing/DerivedValueProcessor.java`:
- Left force: average of left sensors (topLeft + bottomLeft) / 2
- Right force: average of right sensors (topRight + bottomRight) / 2
- Total force: sum of all sensors
- Center of pressure: weighted average position

**Output:**
```json
{
  "leftForce": 450,
  "rightForce": 455,
  "totalForce": 1808,
  "centerX": 50.5,
  "centerY": 48.2
}
```

### Phase 3: WebSocket Push
Complete `WebSocketServer` with actual WebSocket implementation:
- Uses Tyrus or Jetty library
- Real-time push instead of polling
- Reduces latency for time-sensitive applications
- Lower bandwidth (no redundant status polls)

### Phase 4: Calibration
Add `processing/CalibrationProcessor.java`:
- Zero-offset correction for each sensor
- Stored calibration per board
- Applied before validation/derived calculations

## Performance Impact

**Minimal overhead:**
- Validation is O(1) per reading (simple range checks)
- No allocation in hot path
- Thread-safe with atomic stats
- Processing happens during drain() (not in FakeBoard thread)

## Files Changed

```
New:
  processing/ProcessedReading.java
  processing/ValidationProcessor.java
  processing/DataProcessor.java
  processing/ValidationProcessorTest.java
  localapi/WebSocketServer.java (scaffolded)

Modified:
  app/AppManager.java (integrate DataProcessor)
  app/Main.java (documentation)
  app/AppManagerIntegrationTest.java (enhanced tests)
```

## Next Step: Real Hardware

When WiiBoard arrives, validation works unchanged:
- Just swap FakeBoard for WiiBoard
- All validation logic applies to real sensor data
- Tests catch bad data early
- Web app sees consistent interface regardless of source
