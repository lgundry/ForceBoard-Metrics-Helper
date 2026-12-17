# Testing

Tests are split between fast, deterministic automated tests and opt-in tests that require a physical board.

```text
src/test/
├── java/com/forceboardmetrics/helper/
│   ├── boards/
│   │   ├── api/          # Shared board-contract tests
│   │   └── wii/          # Protocol decoding and calibration tests
│   ├── collection/       # Timestamping, buffering, concurrency, sampling
│   ├── processing/       # Validation and derived-measurement tests
│   ├── localapi/         # HTTP/WebSocket, auth, and message-format tests
│   └── integration/      # End-to-end tests using a fake board
└── resources/
    └── boards/wii/       # Captured or constructed protocol packet fixtures

src/hardwareTest/
└── java/com/forceboardmetrics/helper/boards/
    └── wii/              # Opt-in checks requiring a physical board
```

## Approach

- Planned framework: JUnit 5 with Gradle. Dependency checks are pending before it is added.
- The normal test task must be hardware-independent and deterministic.
- Physical-device tests are explicitly opt-in.
- Initial priorities: protocol fixtures, a reusable board-contract test, collector/buffer behavior, and API authorization and streaming tests.
- Sampling-rate and long-session integrity must also be verified on real hardware.
