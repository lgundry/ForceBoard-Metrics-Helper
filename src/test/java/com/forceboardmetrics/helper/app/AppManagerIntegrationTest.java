package com.forceboardmetrics.helper.app;

import static org.junit.jupiter.api.Assertions.*;

import com.forceboardmetrics.helper.boards.fake.FakeBoard;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;

class AppManagerIntegrationTest {

    private AppManager app;
    private FakeBoard board;
    private HttpClient httpClient;
    private static final String API_BASE = "http://127.0.0.1:9090";

    @BeforeEach
    void setUp() throws IOException {
        board = new FakeBoard();
        app = new AppManager(board, 9090);
        app.start();
        httpClient = HttpClient.newHttpClient();
    }

    @AfterEach
    void tearDown() {
        app.stopCollecting();
        app.stop();
    }

    @Test
    void serverStartsAndRespondsToStatus() throws Exception {
        Thread.sleep(100);
        HttpResponse<String> response = fetchStatus();
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("connected"));
    }

    @Test
    void processedReadingsAreValidated() throws Exception {
        app.startCollecting();
        board.startRealisticSimulation();
        Thread.sleep(100);

        // Emit some manual readings while simulation runs
        assertTrue(board.emit(400, 500, 300, 450));

        Thread.sleep(50);
        HttpResponse<String> response = fetchReadings();
        assertEquals(200, response.statusCode());

        String body = response.body();
        assertTrue(body.contains("readings"), "Response should contain readings array");
        assertTrue(body.contains("valid"), "Should have validation status");
        assertTrue(body.contains("validationMessage"), "Should have validation message");
        assertTrue(body.contains("\"valid\":true"), "FakeBoard readings should be valid");
    }

    @Test
    void statusReflectsProcessingStats() throws Exception {
        HttpResponse<String> beforeStatus = fetchStatus();
        assertTrue(beforeStatus.body().contains("\"processedCount\":0"));

        app.startCollecting();
        board.startRealisticSimulation();
        Thread.sleep(100);

        HttpResponse<String> afterStatus = fetchStatus();
        String body = afterStatus.body();
        assertTrue(body.contains("\"processedCount\":"), "Should track processed count");
        assertTrue(body.contains("\"validCount\":"), "Should track valid count");
        assertTrue(body.contains("\"invalidCount\":"), "Should track invalid count");

        app.stopCollecting();
    }

    @Test
    void collectingReadsingsPopulatesBuffer() throws Exception {
        app.startCollecting();
        board.startRealisticSimulation();
        Thread.sleep(100);

        // Emit some manual readings while simulation runs
        assertTrue(board.emit(400, 500, 300, 450));

        Thread.sleep(50);
        HttpResponse<String> response = fetchReadings();
        assertEquals(200, response.statusCode());

        String body = response.body();
        assertTrue(body.contains("readings"), "Response should contain readings array");
        assertTrue(body.contains("timestampMillis"), "Should have timestamp");
        assertTrue(body.contains("topLeft"), "Should have sensor readings");
    }

    @Test
    void statusReflectsCollectionState() throws Exception {
        HttpResponse<String> beforeStatus = fetchStatus();
        assertTrue(beforeStatus.body().contains("\"collecting\":false"));

        app.startCollecting();
        Thread.sleep(50);

        HttpResponse<String> afterStatus = fetchStatus();
        assertTrue(afterStatus.body().contains("\"collecting\":true"));

        app.stopCollecting();
        Thread.sleep(50);

        HttpResponse<String> stoppedStatus = fetchStatus();
        assertTrue(stoppedStatus.body().contains("\"collecting\":false"));
    }

    private HttpResponse<String> fetchStatus() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(API_BASE + "/status"))
                .GET()
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> fetchReadings() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(API_BASE + "/readings"))
                .GET()
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
