# Board Integration

Each supported board model (e.g. Wii Fit Balance Board, or a homebrew/open-source design) is implemented as a board object behind a shared Java interface. Every board must provide the required information, but how it is obtained, calculated, or communicated may differ per model. Transport, protocol decoding, and board-specific behavior live in the board's own package (`boards/<model>`); the shared contract lives in `boards/api`.

## Prototype reference

The Python prototype (`lgundry/forceboardmetrics-linux`, `develop` branch, `src/boards`) defines `BoardInterface` with these operations. The Java contract should cover the same responsibilities:

| Operation | Purpose |
| --- | --- |
| `setup_device(address?)` | Discover, pair, or otherwise prepare the device. Returns success. |
| `connect(address)` | Establish the connection. Returns success. |
| `calibrate_zero()` | Calibrate the zero baseline. Returns success. |
| `disconnect()` | Disconnect and release resources. |
| `read_data()` | Return current sensor values, or nothing if no valid data. |
| `set_light(on)` | Control the indicator light, if available. |

The prototype's `read_data()` returns `top_right`, `bottom_right`, `top_left`, `bottom_left`, and `total_weight`.

## Design guidance for the Java contract

- Expose connection status and capabilities (e.g. whether an indicator light, left/right force, or center of pressure is supported) so optional features do not require model-specific checks elsewhere.
- Preserve raw sensor readings; calibration and derived values are produced by the processing layer.
- Avoid blocking the receiving thread; deliver readings to the collector without long-running work.
- Keep the Bluetooth library behind an interface so it can be replaced without changing board logic outside the transport.
- Prefer a structured, typed result over a loosely typed map, and distinguish "no data" from errors.
- Use one reusable contract test that every board implementation (including a fake board) must pass.

## Wii Fit Balance Board (first target)

Notes from the prototype, to be ported behind the Java contract:

- Bluetooth name: `Nintendo RVL-WBC-01`.
- Pairing required `bluetoothctl` on Linux; platform-specific setup must sit behind an interface.
- Two L2CAP channels: data on `0x13` and control on `0x11`.
- Setup sequence: register the extension, enable continuous reporting (extension 8-byte report `0x32`), request calibration data, then turn on the LED.
- Each report carries four 16-bit big-endian sensors (order in the report: bottom-left, top-right, bottom-right, top-left).
- Calibration data provides per-sensor values at 0 kg, 17 kg, and 34 kg; the prototype used simple linear scaling to 34 kg with a zero-baseline subtraction and low-weight thresholds.
- Prototype issues to avoid in the port: blocking sleeps in command sending, swallowing errors silently, and process-exiting on socket creation failure.

These details are from the prototype and must be verified against real hardware.
