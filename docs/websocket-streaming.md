# WebSocket Streaming

The ForceBoard Metrics Helper provides real-time sensor data streaming via WebSocket for high-frequency visualization and monitoring.

## Overview

- **Endpoint**: `ws://127.0.0.1:9091/readings`
- **Frequency**: ~100 Hz (broadcasts only when reading timestamp changes)
- **Message Format**: JSON-serialized `SensorReadingKg`
- **Connection Model**: Pub/sub (server broadcasts, clients listen)
- **Clients**: Unlimited concurrent connections supported

## Message Format

Each message contains a complete sensor reading:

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

| Field | Type | Description |
|-------|------|-------------|
| `timestampMillis` | long | Wall-clock time when reading was received (ms since epoch) |
| `topLeftKg` | double | Top-left corner sensor value in kilograms |
| `topRightKg` | double | Top-right corner sensor value in kilograms |
| `bottomLeftKg` | double | Bottom-left corner sensor value in kilograms |
| `bottomRightKg` | double | Bottom-right corner sensor value in kilograms |
| `totalWeightKg` | double | Sum of all four corners (total body weight) |

## Connection Lifecycle

### 1. Handshake
Client initiates HTTP upgrade request:
```
GET /readings HTTP/1.1
Host: 127.0.0.1:9091
Upgrade: websocket
Connection: Upgrade
Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==
Sec-WebSocket-Version: 13
```

Server responds with 101 Switching Protocols:
```
HTTP/1.1 101 Switching Protocols
Upgrade: websocket
Connection: Upgrade
Sec-WebSocket-Accept: s3pPLMBiTxaQ9kYGzzhZRbK+xOo=
```

### 2. Streaming
Server sends text frames (RFC 6455) containing JSON readings at ~100 Hz (or when readings change).

### 3. Disconnection
Client or server closes the connection (send close frame or just drop).

## Client Implementation Examples

### JavaScript (Browser)

```javascript
const ws = new WebSocket('ws://127.0.0.1:9091/readings');

ws.onopen = () => {
    console.log('Connected to ForceBoard');
};

ws.onmessage = (event) => {
    const reading = JSON.parse(event.data);
    console.log(`Total weight: ${reading.totalWeightKg.toFixed(1)} kg`);
    console.log(`TL: ${reading.topLeftKg.toFixed(2)}, TR: ${reading.topRightKg.toFixed(2)}`);
    console.log(`BL: ${reading.bottomLeftKg.toFixed(2)}, BR: ${reading.bottomRightKg.toFixed(2)}`);
};

ws.onerror = (error) => {
    console.error('WebSocket error:', error);
};

ws.onclose = () => {
    console.log('Disconnected from ForceBoard');
};
```

### Python

```python
import asyncio
import json
import websockets

async def listen():
    async with websockets.connect('ws://127.0.0.1:9091/readings') as ws:
        async for message in ws:
            reading = json.loads(message)
            print(f"Total weight: {reading['totalWeightKg']:.1f} kg")
            print(f"TL: {reading['topLeftKg']:.2f}, TR: {reading['topRightKg']:.2f}")
            print(f"BL: {reading['bottomLeftKg']:.2f}, BR: {reading['bottomRightKg']:.2f}")

asyncio.run(listen())
```

### Command Line (websocat)

```bash
websocat ws://127.0.0.1:9091/readings
```

Output:
```json
{"timestampMillis":1697123456789,"topLeftKg":25.87,"topRightKg":26.98,"bottomLeftKg":27.45,"bottomRightKg":26.74,"totalWeightKg":107.04}
{"timestampMillis":1697123456799,"topLeftKg":26.01,"topRightKg":27.12,"bottomLeftKg":27.33,"bottomRightKg":26.84,"totalWeightKg":107.3}
...
```

## Performance Characteristics

### Throughput
- **Nominal**: ~100 messages/second (at 100 Hz sensor frequency)
- **Peak**: Can handle burst traffic during weight transitions
- **Backpressure**: Slow clients don't block the broadcast (async sends)

### Latency
- **End-to-end**: <10 ms (sensor → WebSocket client)
- **Network**: Typically <2 ms on localhost
- **Serialization**: GSON uses ~1-2 ms for SensorReadingKg

### Memory
- Per-connection: ~1-2 KB overhead
- 10 clients: ~20 KB additional memory
- No buffering: clients that can't keep up drop messages (non-blocking sends)

### Connections
- **Tested**: 10+ simultaneous clients
- **Thread pool**: 8 threads (configurable)
- **Scaling**: Limited primarily by OS socket limits

## Broadcasting Algorithm

The WebSocket server uses a background broadcast thread to push readings:

```
while (collecting) {
    sleep(10 ms)  // ~100 Hz
    reading = collector.getLatestReading()
    
    if (reading != lastBroadcast) {
        for (connection : connections) {
            connection.send(toJson(reading))  // async, non-blocking
        }
        lastBroadcast = reading
    }
}
```

**Key properties:**
- **Change detection**: Only broadcasts on timestamp change (avoids duplicates)
- **Async sends**: Each client send is non-blocking; slow clients don't affect others
- **Daemon thread**: Automatically stops when main application shuts down
- **Thread-safe**: Uses `CopyOnWriteArraySet` for concurrent connection management

## Comparison: HTTP vs WebSocket

| Aspect | HTTP | WebSocket |
|--------|------|-----------|
| **Latency** | Variable (polling interval) | <10 ms (push-based) |
| **Throughput** | Client-limited (polling rate) | 100 Hz (server-driven) |
| **Overhead** | High (HTTP headers, re-handshake) | Low (binary frames only) |
| **Connection** | Stateless (request/response) | Stateful (persistent) |
| **Backpressure** | Implicit (buffer drains) | Explicit (slow clients handled) |
| **Complexity** | Simple (standard HTTP) | Medium (frame handling) |
| **Browser support** | Excellent | Excellent (modern browsers) |
| **Polling** | Natural | Unnatural (server-initiated) |
| **Real-time** | Approximate | True |

## Troubleshooting

### "Connection refused"
- Check server is running: `curl http://127.0.0.1:9090/status`
- Ensure WebSocket port 9091 is not blocked by firewall
- Verify localhost resolution: `ping 127.0.0.1`

### "Messages not arriving"
- Verify server status: `curl http://127.0.0.1:9090/status`
- Check `wsConnections` count is > 0
- Ensure board is connected and collecting (`collecting: true`)

### "Connection closes unexpectedly"
- Check server logs for errors
- Ensure no firewall idle-connection timeout
- Try sending ping/pong frames (browser WebSocket API does this automatically)

### "High message loss"
- Check client CPU usage; may not be processing fast enough
- Increase client buffer size for messages
- Use larger HTTP polling interval instead (more reliable)

## Security Considerations

### Current Implementation
- **Binding**: Localhost only (127.0.0.1)
- **Authentication**: None (assumed secure network)
- **Origin validation**: Not implemented
- **TLS/WSS**: Not implemented

### For Production
- Use `wss://` (WebSocket over TLS) for remote connections
- Add origin validation for browser clients
- Implement token-based authentication
- Consider rate limiting per connection
- Add connection idle timeout

## Extending WebSocket Functionality

### Broadcasting Other Data Types
Modify `SimplifiedAppManager.getWebSocketServer().broadcast()` or add new endpoints:

```java
// Add a new WebSocket endpoint for metrics
server.createContext("/metrics", new MetricsWebSocketHandler(this));

// Broadcast calibration data
wsServer.broadcast(calibrationData);
```

### Adding Binary Frame Support
Extend `WebSocketConnection.createTextFrame()`:

```java
// Support binary frames for more efficient transmission
byte[] createBinaryFrame(byte[] payload) { ... }
```

### Compression
Implement per-message deflate (RFC 7692) for bandwidth savings:

```java
// Compress large payloads
byte[] compressed = compress(json.getBytes());
connection.send(compressed);
```

## References

- [RFC 6455: WebSocket Protocol](https://tools.ietf.org/html/rfc6455)
- [MDN: WebSocket API](https://developer.mozilla.org/en-US/docs/Web/API/WebSocket)
- [WebSocket Best Practices](https://www.ably.io/topic/websockets)
