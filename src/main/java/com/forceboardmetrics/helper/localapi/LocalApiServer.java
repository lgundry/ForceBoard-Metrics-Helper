package com.forceboardmetrics.helper.localapi;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;

/**
 * Lightweight HTTP API server exposing board status and readings.
 * Binds to localhost:9090 by default.
 * 
 * Endpoints:
 *   GET /status          - board status and collection stats
 *   GET /readings        - buffered sensor readings in kg
 *   GET /boards          - list available boards
 *   POST /boards/{id}/connect       - connect to a board
 *   DELETE /boards/{id}/disconnect  - disconnect from a board
 */
public final class LocalApiServer {

    private final int port;
    private volatile HttpServer server;
    private volatile LocalApiHandler handler;
    private volatile BiConsumer<String, String> boardCommand;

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

        server.createContext("/boards", exchange -> {
            if (exchange.getRequestMethod().equals("GET")) {
                // List boards endpoint
                sendJson(exchange, 200, "{\"boards\":[{\"id\":\"fake-board-1\",\"name\":\"Fake Board\",\"type\":\"simulated\"}]}");
            } else {
                exchange.sendResponseHeaders(405, 0);
                exchange.close();
            }
        });

        server.createContext("/boards/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            String[] parts = path.split("/");
            if (parts.length < 3) {
                exchange.sendResponseHeaders(404, 0);
                exchange.close();
                return;
            }

            String boardId = parts[2];
            String method = exchange.getRequestMethod();

            if (method.equals("POST") && parts.length > 3 && parts[3].equals("connect")) {
                if (boardCommand != null) {
                    boardCommand.accept(boardId, "connect");
                }
                sendJson(exchange, 200, "{\"status\":\"connected\",\"board\":\"" + boardId + "\"}");
            } else if (method.equals("DELETE") && parts.length > 3 && parts[3].equals("disconnect")) {
                if (boardCommand != null) {
                    boardCommand.accept(boardId, "disconnect");
                }
                sendJson(exchange, 200, "{\"status\":\"disconnected\",\"board\":\"" + boardId + "\"}");
            } else {
                exchange.sendResponseHeaders(405, 0);
                exchange.close();
            }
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

    /**
     * Sets an optional board command handler for connect/disconnect operations.
     * The handler receives (boardId, command) where command is "connect" or "disconnect".
     */
    public void setBoardCommandHandler(BiConsumer<String, String> handler) {
        this.boardCommand = handler;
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
