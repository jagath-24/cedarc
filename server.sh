#!/usr/bin/env bash
set -e
mkdir -p build
javac -d build src/CedarC.java
javac -cp build -d build src/CedarCServer.java
java -cp build CedarCServer "$@"
