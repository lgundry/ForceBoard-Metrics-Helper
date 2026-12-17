package com.forceboardmetrics.helper.localapi;

import com.forceboardmetrics.helper.collection.TimestampedReading;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Executors;

/**
 * Lightweight HTTP API server exposing board status and readings.
 * Binds to localhost:9090 by default.
 */
public final class LocalApiServer {

    private final int port;
    private volatile HttpServer server;
    private volatile LocalApiHandler handler;

    public LocalApiServer(int port) {
        this.port = port;
    }

    public LocalApiServer() {
        this(9090);
    }

    /**
     * Starts the HTTP server. Must call {@link #setHandler} before starting.
     */
    public void start() throws IOException {
        if (server != null) {
            throw new IllegalStateException("Server already started");
        }

        server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 50);
        server.setExecutor(Executors.newFixedThreadPool(4));

        server.createContext("/status", exchange -> {
            if (!exchange.getRequestMethod().equals("GET")) {
                exchange.sendResponseHeaders(405, 0);
                exchange.close();
                return;
            }

            if (handler == null) {
                sendJson(exchange, 503, "{\"error\":\"Handler not configured\"}");
                return;
            }

            String status = handler.getStatusJson();
            sendJson(exchange, 200, status);
        });

        server.createContext("/readings", exchange -> {
            if (!exchange.getRequestMethod().equals("GET")) {
                exchange.sendResponseHeaders(405, 0);
                exchange.close();
                return;
            }

            if (handler == null) {
                sendJson(exchange, 503, "{\"error\":\"Handler not configured\"}");
                return;
            }

            String readings = handler.getReadingsJson();
            sendJson(exchange, 200, readings);
        });

        server.start();
    }

    /**
     * Stops the server gracefully.
     */
    public void stop() {
        if (server != null) {
            server.stop(1);
            server = null;
        }
    }

    /**
     * Sets the handler that provides status and readings data.
     */
    public void setHandler(LocalApiHandler handler) {
        this.handler = handler;
    }

    private void sendJson(com.sun.net.httpserver.HttpExchange exchange, int status, String json) throws IOException {
        byte[] responseBody = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.sendResponseHeaders(status, responseBody.length);
        exchange.getResponseBody().write(responseBody);
        exchange.close();
    }
}
