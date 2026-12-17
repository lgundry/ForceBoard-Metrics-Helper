package com.forceboardmetrics.helper.localapi;

import com.forceboardmetrics.helper.processing.ProcessedReading;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * Simple WebSocket server for streaming processed readings to connected clients.
 * Uses a thread pool for connection management.
 * 
 * Note: This is a lightweight implementation. For production, consider
 * upgrading to Jetty or Tyrus for more robust WebSocket handling.
 */
public final class WebSocketServer {

    private volatile com.sun.net.httpserver.HttpServer server;
    private final int port;
    private final Set<WebSocketConnection> connections = new CopyOnWriteArraySet<>();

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

        server = com.sun.net.httpserver.HttpServer.create(new InetSocketAddress("127.0.0.1", port), 50);
        server.setExecutor(java.util.concurrent.Executors.newFixedThreadPool(4));

        server.createContext("/readings", exchange -> {
            String upgrade = exchange.getRequestHeaders().getFirst("Upgrade");
            if (upgrade != null && upgrade.equalsIgnoreCase("websocket")) {
                handleWebSocketUpgrade(exchange);
            } else {
                exchange.sendResponseHeaders(400, 0);
                exchange.close();
            }
        });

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
     * Broadcasts a processed reading to all connected clients as JSON.
     */
    public void broadcast(ProcessedReading reading) {
        String json = formatReadingAsJson(reading);
        connections.forEach(conn -> conn.send(json));
    }

    /**
     * Returns the number of connected clients.
     */
    public int getConnectionCount() {
        return connections.size();
    }

    private void handleWebSocketUpgrade(com.sun.net.httpserver.HttpExchange exchange) throws IOException {
        // This is a simplified version. In production, use a proper WebSocket library.
        // For now, we reject WebSocket upgrades and advise using the HTTP polling endpoints.
        exchange.getResponseHeaders().set("Content-Type", "text/plain");
        String msg = "WebSocket upgrade not yet implemented. Use HTTP polling: GET /status and GET /readings";
        exchange.sendResponseHeaders(400, msg.length());
        exchange.getResponseBody().write(msg.getBytes(StandardCharsets.UTF_8));
        exchange.close();
    }

    private String formatReadingAsJson(ProcessedReading reading) {
        return String.format(
                "{\"timestampMillis\":%d,\"topLeft\":%d,\"topRight\":%d,\"bottomLeft\":%d,\"bottomRight\":%d,\"valid\":%b,\"validationMessage\":\"%s\"}",
                reading.timestampMillis(),
                reading.topLeft(),
                reading.topRight(),
                reading.bottomLeft(),
                reading.bottomRight(),
                reading.valid(),
                reading.getValidationMessage().replace("\"", "\\\""));
    }
}

/**
 * Placeholder WebSocket connection class. Would be fully implemented with a WebSocket library.
 */
class WebSocketConnection {
    void send(String message) {
        // Implement actual WebSocket send
    }

    void close() {
        // Implement actual close
    }
}
