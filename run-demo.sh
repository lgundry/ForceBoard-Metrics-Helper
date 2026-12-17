#!/bin/bash

# Build the project
./gradlew build -q

# Get the classpath from gradle
CLASSPATH=$(./gradlew -q printClasspath 2>/dev/null || echo "")

if [ -z "$CLASSPATH" ]; then
    # Fallback: manually construct classpath
    CLASSPATH="build/classes/java/main:build/resources/main:$(./gradlew -q dependencies --configuration runtimeClasspath 2>/dev/null | grep -oP '(?<=> )[^ ]+' | while read dep; do find ~/.gradle/caches/modules-2/files-2.1 -name "*${dep##*:}*.jar" 2>/dev/null; done | tr '\n' ':')"
fi

echo "Starting ForceBoard Metrics Helper Demo..."
echo "HTTP API: http://127.0.0.1:9090"
echo "WebSocket: ws://127.0.0.1:9091/readings"
echo ""
java -cp "build/libs/*:build/classes/java/main" com.forceboardmetrics.helper.app.Main
