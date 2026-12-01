#!/bin/bash
set -e

# Assicura che lo script venga eseguito dalla cartella principale del progetto
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

BUILD_DIR="build/classes"
DIST_DIR="dist"

echo "=== Cleaning and creating directories ==="
rm -rf "$BUILD_DIR"
mkdir -p "$BUILD_DIR"
mkdir -p "$DIST_DIR"

echo "=== Compiling source files with javac ==="
javac -cp "lib/*" -d "$BUILD_DIR" $(find src/ -name "*.java")

echo "=== Unpacking dependencies for self-contained JARs ==="
(cd "$BUILD_DIR" && jar -xf "$SCRIPT_DIR/lib/gson-2.14.0.jar")

# Rimuove eventuali file di firma dai JAR di terze parti
rm -f "$BUILD_DIR/META-INF"/*.SF "$BUILD_DIR/META-INF"/*.DSA "$BUILD_DIR/META-INF"/*.RSA 2>/dev/null || true

echo "=== Packaging dist/ClientMain.jar ==="
jar --create --file "$DIST_DIR/ClientMain.jar" \
    --main-class connections.client.ClientMain \
    -C "$BUILD_DIR" .

echo "=== Packaging dist/ServerMain.jar ==="
jar --create --file "$DIST_DIR/ServerMain.jar" \
    --main-class connections.server.ServerMain \
    -C "$BUILD_DIR" .

echo "=== Done! JARs successfully generated in $DIST_DIR/ ==="
ls -lh "$DIST_DIR"/*.jar
