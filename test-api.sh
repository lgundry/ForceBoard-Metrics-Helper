#!/bin/bash
# Simple test client to fetch readings from the API

echo "Testing ForceBoard Metrics Helper API"
echo "====================================="
echo ""

# Start the server in background
echo "Starting server..."
cd "$(dirname "$0")" || exit 1

java -cp build/classes/main:build/resources/main:$(find ~/.gradle/caches/modules-2/files-2.1 -name "*.jar" | tr '\n' ':') \
    com.forceboardmetrics.helper.app.Main &
SERVER_PID=$!

# Give server time to start
sleep 2

# Function to fetch and display status
fetch_status() {
    echo -e "\n📊 Status:"
    curl -s http://127.0.0.1:9090/status | python3 -m json.tool
}

# Function to fetch and display readings
fetch_readings() {
    echo -e "\n📈 Readings (last batch):"
    curl -s http://127.0.0.1:9090/readings | python3 -m json.tool | head -30
}

# Main test loop
for i in {1..5}; do
    echo -e "\n--- Iteration $i ---"
    sleep 1
    fetch_status
    sleep 1
    fetch_readings
done

echo -e "\n\nStopping server..."
kill $SERVER_PID 2>/dev/null
wait $SERVER_PID 2>/dev/null

echo "Test complete!"
