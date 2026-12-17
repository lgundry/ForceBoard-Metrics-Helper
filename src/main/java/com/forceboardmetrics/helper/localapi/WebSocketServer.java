package com.forceboardmetrics.helper.localapi;

import com.forceboardmetrics.helper.boards.api.SensorReadingKg;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.CopyOnWriteArraySet;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import java.util.Set;

/**
 * WebSocket server for streaming live sensor readings to connected clients.
 * 
 * WebSocket endpoint: ws://127.0.0.1:{port}/readings
 * 
 * Each client receives real-time SensorReadingKg updates as JSON:
 * {"timestampMillis":1234567890,"topLeftKg":25.5,"topRightKg":26.3,...}
 */
public final class WebSocketServer {

    private volatile HttpServer server;
    private final int port;
    private final Set<WebSocketConnection> connections = new CopyOnWriteArraySet<>();
    private final Gson gson = new GsonBuilder().serializeSpecialFloatingPointValues().create();

    public WebSocketServer(int port) {
        this.port = port;
    }

    public WebSocketServer() {
        this(9091);
    }

    /**
     * Starts the WebSocket server on the configured port.
     * WebSocket endpoint is ws://127.0.0.1:{port}/readings
     */
    public void start() throws IOException {
        if (server != null) {
            throw new IllegalStateException("Server already started");
        }

        server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 50);
        server.setExecutor(java.util.concurrent.Executors.newFixedThreadPool(8));

        server.createContext("/readings", new WebSocketHandler(this));
        server.start();
    }

    /**
     * Stops the WebSocket server and closes all connections.
     */
    public void stop() {
        if (server != null) {
            connections.forEach(WebSocketConnection::close);
            connections.clear();
            server.stop(1);
            server = null;
        }
    }

    /**
     * Broadcasts a sensor reading to all connected clients as JSON.
     */
    public void broadcast(SensorReadingKg reading) {
        String json = gson.toJson(reading);
        connections.forEach(conn -> conn.send(json));
    }

    /**
     * Returns the number of connected clients.
     */
    public int getConnectionCount() {
        return connections.size();
    }

    void addConnection(WebSocketConnection conn) {
        connections.add(conn);
    }

    void removeConnection(WebSocketConnection conn) {
        connections.remove(conn);
    }

    /**
     * HTTP handler that upgrades connections to WebSocket.
     */
    private static class WebSocketHandler implements HttpHandler {
        private final WebSocketServer server;

        WebSocketHandler(WebSocketServer server) {
            this.server = server;
        }

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String upgrade = exchange.getRequestHeaders().getFirst("Upgrade");
            String connection = exchange.getRequestHeaders().getFirst("Connection");
            String key = exchange.getRequestHeaders().getFirst("Sec-WebSocket-Key");
            String version = exchange.getRequestHeaders().getFirst("Sec-WebSocket-Version");

            // Validate WebSocket upgrade request
            if (!("websocket".equalsIgnoreCase(upgrade) &&
                  "Upgrade".equalsIgnoreCase(connection) &&
                  key != null && key.length() > 0 &&
                  "13".equals(version))) {
                exchange.sendResponseHeaders(400, 0);
                exchange.close();
                return;
            }

            // Calculate accept key
            String acceptKey = calculateAcceptKey(key);

            // Send upgrade response
            exchange.getResponseHeaders().set("Upgrade", "websocket");
            exchange.getResponseHeaders().set("Connection", "Upgrade");
            exchange.getResponseHeaders().set("Sec-WebSocket-Accept", acceptKey);
            exchange.sendResponseHeaders(101, 0);

            // Create WebSocket connection
            WebSocketConnection conn = new WebSocketConnection(exchange);
            server.addConnection(conn);

            // Handle incoming frames from this connection
            try {
                conn.listen();
            } finally {
                server.removeConnection(conn);
                conn.close();
            }
        }

        private String calculateAcceptKey(String key) {
            String magicString = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";
            String toHash = key + magicString;
            try {
                java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-1");
                byte[] hash = md.digest(toHash.getBytes(StandardCharsets.UTF_8));
                return Base64.getEncoder().encodeToString(hash);
            } catch (java.security.NoSuchAlgorithmException e) {
                throw new RuntimeException(e);
            }
        }
    }
}

/**
 * Represents a single WebSocket connection.
 * Handles reading frames from the client and sending frames to the client.
 */
class WebSocketConnection {
    private final HttpExchange exchange;
    private volatile boolean connected = true;

    WebSocketConnection(HttpExchange exchange) {
        this.exchange = exchange;
    }

    /**
     * Listen for incoming WebSocket frames (blocking).
     * Most clients will only send ping frames or connection closes.
     */
    void listen() throws IOException {
        try (var input = exchange.getRequestBody()) {
            byte[] buffer = new byte[1024];
            int bytesRead;
            while (connected && (bytesRead = input.read(buffer)) != -1) {
                // Parse WebSocket frames
                // For now, we just listen for close frames
                // Client is primarily receiving broadcasts, not sending data
                if (bytesRead > 0 && buffer[0] == (byte) 0x88) {
                    // Connection close frame
                    connected = false;
                }
            }
        }
    }

    /**
     * Send a text message to this client as a WebSocket frame.
     */
    void send(String message) {
        if (!connected) {
            return;
        }

        try {
            var output = exchange.getResponseBody();
            byte[] payload = message.getBytes(StandardCharsets.UTF_8);
            byte[] frame = createTextFrame(payload);
            output.write(frame);
            output.flush();
        } catch (IOException e) {
            connected = false;
        }
    }

    /**
     * Close this WebSocket connection.
     */
    void close() {
        connected = false;
        try {
            exchange.close();
        } catch (Exception e) {
            // Ignore any exception during close
        }
    }

    /**
     * Create a WebSocket text frame (unmasked, used for server-to-client).
     * Frame format:
     *   - FIN (1 bit) + RSV (3 bits) + Opcode (4 bits) = 1 byte (0x81 for text)
     *   - MASK (1 bit) + Payload length (7 bits) = 1+ bytes
     *   - Payload
     */
    private byte[] createTextFrame(byte[] payload) {
        ByteBuffer buffer = ByteBuffer.allocate(payload.length + 10);

        // Frame header: FIN=1, Opcode=1 (text)
        buffer.put((byte) 0x81);

        // Payload length
        if (payload.length < 126) {
            // 7-bit length (no mask)
            buffer.put((byte) payload.length);
        } else if (payload.length < 65536) {
            // 16-bit length
            buffer.put((byte) 126);
            buffer.putShort((short) payload.length);
        } else {
            // 64-bit length
            buffer.put((byte) 127);
            buffer.putLong(payload.length);
        }

        buffer.put(payload);
        buffer.flip();

        byte[] result = new byte[buffer.remaining()];
        buffer.get(result);
        return result;
    }
}
