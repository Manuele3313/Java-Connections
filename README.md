# Connections

Connections is a Java client-server implementation of the omonimous NYT game. The server manages games, player sessions, and user data; players connect through the command-line client to play. 

This was the final project for a University Course: the code is commented in italian and the client and server print messages in italian.

## Requirements

- JDK 11 or later, with `java`, `javac`, and `jar` available on `PATH`.
- Gson 2.14.0, downloaded into `lib/gson-2.14.0.jar` as described below. The JAR is not included in this repository.

### Download Gson

Create a `lib` folder in the project root and download Gson 2.14.0 from Maven Central into it. 

On Linux or macOS:

```sh
mkdir -p lib
curl -L "https://repo.maven.apache.org/maven2/com/google/code/gson/gson/2.14.0/gson-2.14.0.jar" -o lib/gson-2.14.0.jar
```

On Windows, run these commands in PowerShell from the project root:

```powershell
New-Item -ItemType Directory -Force lib | Out-Null
Invoke-WebRequest -Uri "https://repo.maven.apache.org/maven2/com/google/code/gson/gson/2.14.0/gson-2.14.0.jar" -OutFile "lib\gson-2.14.0.jar"
```

The run and build scripts expect the dependency at exactly `lib/gson-2.14.0.jar`, so that's where it should be placed.

## Run from source

Run the server before starting any clients. From the project root, use the script for your operating system:

| Action | Linux / macOS | Windows |
| --- | --- | --- |
| Start the server | `./run_server.sh` | `.\run_server.bat` |
| Start a client | `./run_client.sh` | `.\run_client.bat` |

On Linux or macOS, make the shell scripts executable if needed:

```sh
chmod +x run_server.sh run_client.sh build_jars.sh
```

The run scripts compile the Java sources into `out/` before launching the selected program. Start the server in one terminal, then launch one or more clients in other terminals.

## Configuration and data

- `config/server.json` configures the server port, thread pool, game duration, game dataset, and user persistence.
- `config/client.json` configures the server host and port, the client's UDP port, and its connection timeout. 
- `data/Connections_Data.json` contains the game dataset. The server stores user data in `data/users.json`.

The client and server load their configuration files relative to the project root, which the provided scripts select automatically.

## Build executable JARs

From the project root, run:

```sh
./build_jars.sh
```

On Windows, run:

```bat
.\build_jars.bat
```

The build scripts create `dist/ClientMain.jar` and `dist/ServerMain.jar`. These JARs include the Gson dependency and can be launched with:

```sh
java -jar dist/ServerMain.jar
java -jar dist/ClientMain.jar
```

Run the server command first. The generated JARs still expect the project's `config/` and `data/` directories to be available from the current working directory.
