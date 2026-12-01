#!/bin/sh
set -eu

APP_DIR="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
cd "$APP_DIR"

mvn -DskipTests package
mkdir -p packaging/input dist
cp target/InventarioPI.jar packaging/input/InventarioPI.jar
rm -rf dist/InventarioPI

jpackage \
  --type app-image \
  --name InventarioPI \
  --app-version 1.0.0 \
  --description "Sistema de inventario" \
  --input packaging/input \
  --main-jar InventarioPI.jar \
  --main-class com.inventario_pi.App \
  --icon packaging/inventario-anchor.png \
  --dest dist
