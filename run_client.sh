#!/bin/bash

# Crea la cartella di destinazione per le classi compilate
mkdir -p out

# Compila tutti i file Java nella cartella src, includendo le dipendenze in lib/
javac -cp "lib/*" -d out $(find ./src -name "*.java")

# Avvia ClientMain, aggiungendo al classpath out e i JAR nella cartella lib/
java -cp "out:lib/*" connections.client.ClientMain
