#!/bin/bash

# Build the project
./gradlew build -q

# Get the classpath
CLASSPATH="build/classes/main:build/resources/main:$(find ~/.gradle/caches/modules-2/files-2.1 -name 'gson*.jar' 2>/dev/null | tr '\n' ':')"

echo "Starting ForceBoard Metrics Helper Demo..."
java -cp "$CLASSPATH" com.forceboardmetrics.helper.app.Main
