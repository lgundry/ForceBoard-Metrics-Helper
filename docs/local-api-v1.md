# Local API (v1, draft)

The helper exposes an HTTP API and a WebSocket server on localhost for the web app. This is a draft; the final schema must reflect the Forceboard's available sensor data.

## Connection

- Bind to `127.0.0.1` by default; never the whole network.
- Example WebSocket endpoint: `ws://127.0.0.1:8080/forceboard`.
- The web app detects whether the helper is installed and running by checking the local service. If unavailable, the site should tell the user to install or start the Forceboard desktop application.
- The helper collects measurements without requiring the website to be open.

## Authorization

- Control operations require authorization via an explicit pairing or token-based mechanism.
- Validate incoming requests and restrict browsers to authorized website origins (CORS and WebSocket origin validation).
- Do not expose Bluetooth controls to arbitrary websites.
- Never expose user credentials or cloud authentication tokens.
- Account for HTTPS mixed-content rules and local-network access permissions.

## HTTP API

Used for:

- Checking that the helper is running.
- Retrieving application and device status.
- Connecting and disconnecting hardware.
- Starting and stopping data collection.
- Retrieving application information.

Endpoint paths are to be defined.

## WebSocket

Used for:

- Streaming live sensor measurements.
- Broadcasting device connection changes.
- Broadcasting collection status.
- Reporting errors and warnings.

Measurements may be batched (e.g. five every 50 ms). Collection and transmission frequencies are independently configurable. Slow clients must not block collection.

## Message format

Messages use a consistent, documented JSON structure and are versioned so format changes do not unnecessarily break the web app. Every measurement includes a timestamp and, where possible, a sequence number.

Illustrative example (the version field and final fields are to be decided):

```json
{
  "type": "measurement",
  "timestamp": 1734350000000,
  "sequence": 1042,
  "leftForce": 425.5,
  "rightForce": 438.2,
  "totalForce": 863.7
}
```
