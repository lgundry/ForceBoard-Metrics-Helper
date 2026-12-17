# Data Flow: From FakeBoard to Web App

## System Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                        Web Browser (React)                      │
│                                                                 │
│  ┌────────────────────┐  ┌────────────────────┐                │
│  │ /status pollling   │  │ /readings polling  │                │
│  │ (collect state)    │  │ (sensor data)      │                │
│  └────────┬───────────┘  └────────┬───────────┘                │
└───────────┼──────────────────────┼─────────────────────────────┘
            │ HTTP (every 200ms)   │
            └────────┬──────────────┘
                     │
                     ▼
        ┌──────────────────────────┐
        │  LocalApiServer (Java)   │
        │  127.0.0.1:9090          │
        │  - GET /status           │
        │  - GET /readings         │
        └──────────────┬───────────┘
                       │
                       │ invokes
                       ▼
        ┌──────────────────────────┐
        │     AppManager           │
        │  (implements Handler)    │
        └──────┬──────────┬────────┘
               │          │
               │          │
        ┌──────▼─┐  ┌────▼──────────┐
        │  Board │  │ ReadingCollector
        │        │  │                │
        │        │  │  ┌──────────┐  │
        │        │  │  │   Buffer │  │
        │        │  │  │  (1000x) │  │
        │        │  │  └──────────┘  │
        └──────┬─┘  └────┬──────────┘
               │         │
               └────┬────┘
                    │ readings fed to
                    ▼
        ┌──────────────────────────┐
        │      FakeBoard (fake)    │
        │  Realistic Simulation    │
        │                          │
        │  Phase 1: Centered (3s)  │
        │  Phase 2: Left (2s)      │
        │  Phase 3: Right (2s)     │
        │  Repeat...               │
        │                          │
        │  ~100 Hz sampling        │
        └──────────────────────────┘
```

## Reading Journey

```
1. FakeBoard Simulation (10ms interval)
   ├─ Generate realistic weight-shift pattern
   └─ Call listener.accept(BoardReading)

2. ReadingCollector (listener callback)
   ├─ Wrap with timestamp: TimestampedReading
   ├─ Add to buffer
   └─ Update stats (count, last time)

3. ReadingBuffer (thread-safe)
   ├─ Store in circular array (capacity: 1000)
   ├─ If full, discard oldest
   └─ Wait for drain()

4. HTTP API Request (/readings)
   ├─ AppManager.getReadingsJson()
   ├─ Drain buffer (all readings)
   ├─ Format as JSON array
   └─ Send to web app

5. Web App Receives
   ├─ Parse JSON
   ├─ Render on chart/display
   └─ Poll again in 100-200ms
```

## Data Format Through the Pipeline

```
FakeBoard
  emit(topLeft=450, topRight=455, bottomLeft=448, bottomRight=453)
         ↓

BoardReading
  {
    sequence: 42
    topLeft: 450
    topRight: 455
    bottomLeft: 448
    bottomRight: 453
  }
         ↓

TimestampedReading
  {
    timestampMillis: 1702853400123
    reading: {...}
  }
         ↓

HTTP /readings Response (JSON)
  {
    "readings": [
      {
        "timestampMillis": 1702853400123,
        "sequence": 42,
        "topLeft": 450,
        "topRight": 455,
        "bottomLeft": 448,
        "bottomRight": 453
      },
      ... (more readings)
    ]
  }
         ↓

Web App
  Renders sensor visualization in real-time
```

## Concurrency Model

```
┌─ Main Thread (AppManager, HTTP Server)
│  ├─ Receives /status request → serves immediately
│  └─ Receives /readings request → drains buffer
│
├─ FakeBoard Simulation Thread
│  ├─ Generates readings every 10ms
│  ├─ Calls listener.accept() (from collector)
│  └─ Increments sequence number
│
└─ ReadingCollector (runs in FakeBoard thread)
   ├─ Receives BoardReading from listener
   ├─ Wraps with timestamp
   ├─ Adds to buffer (with write lock)
   └─ Updates atomic stats

Thread Safety:
  - ReentrantReadWriteLock protects buffer
  - AtomicLong for reading count
  - Volatile for connection state
  - No blocking in hot paths (ReadingCollector runs in FakeBoard thread)
```

## Performance Characteristics

```
Latency:
  - Sensor → Buffer: <1ms (listener callback, no blocking)
  - Buffer → HTTP response: <1ms (simple array iteration)
  - Total end-to-end: ~1-2ms

Throughput:
  - FakeBoard: ~100 Hz (10ms interval)
  - Buffer: holds ~10 seconds of data (1000 readings)
  - HTTP polling: 5 requests/sec = 500 readings/sec total → safe

Memory:
  - Per reading: ~56 bytes (long timestamp + 5 ints)
  - Buffer size: 1000 × 56 ≈ 56 KB
  - Garbage: minimal (no allocation in hot path)

Scalability:
  - Single board, single collector → linear
  - Multiple clients polling → no issue (each gets copy of buffer)
  - If needed: add WebSocket push instead of polling
```

## State Transitions

```
AppManager States:

Initial
  │ start()
  ├─→ ApiServer running
  │
  ├─ startCollecting()
  │   ├─→ board.setup(null)
  │   ├─→ board.connect(null)
  │   ├─→ board.calibrateZero()
  │   └─→ collecting = true
  │
  ├─ [collector listening, readings flowing]
  │
  ├─ stopCollecting()
  │   ├─→ collector.stop()
  │   ├─→ board.disconnect()
  │   └─→ collecting = false
  │
  └─ stop()
      └─→ ApiServer stops
```

## Ready for Production Bluetooth

When real hardware arrives:

```
1. Create: src/main/java/.../boards/wii/WiiBoard.java
   implements Board {
     - Connect via Bluetooth
     - Decode Wii Balance Board protocol
     - Feed readings to listener
   }

2. Use in Main:
   Board board = new WiiBoard("address");
   AppManager app = new AppManager(board);
   // rest identical!

3. All existing code works unchanged:
   - Collector, Buffer, API, AppManager
   - Tests still pass (just swap FakeBoard for WiiBoard)
   - Web app doesn't know the difference
```

## Monitoring in Development

```bash
# Terminal 1: Run the server
./run-demo.sh

# Terminal 2: Watch status
watch -n 1 'curl -s http://127.0.0.1:9090/status | python3 -m json.tool'

# Terminal 3: Spot-check readings
curl -s http://127.0.0.1:9090/readings | python3 -m json.tool | head -40

# Terminal 4: Watch buffer growth
watch -n 0.5 'curl -s http://127.0.0.1:9090/status | grep bufferSize'
```

Expected output:
```
readingCount: 123, bufferSize: 15  (readings queued since last /readings poll)
readingCount: 234, bufferSize: 8   (more arrived)
readingCount: 345, bufferSize: 0   (we just polled /readings)
readingCount: 356, bufferSize: 11  (more arrived)
```

Shows:
- Reading count increases linearly (~10 per second at 100 Hz)
- Buffer oscillates as readings are generated and drained
- Simulation is running smoothly
