@echo off
setlocal
rem Si sposta nella cartella del progetto, indipendentemente da quella corrente.
cd /d "%~dp0"
if errorlevel 1 exit /b %ERRORLEVEL%

set "BUILD_DIR=build\classes"
set "DIST_DIR=dist"
set "SOURCE_LIST=%TEMP%\connections-build-%RANDOM%-%RANDOM%.txt"

echo === Pulizia e creazione delle cartelle ===
if exist "%BUILD_DIR%" rmdir /s /q "%BUILD_DIR%"
if errorlevel 1 goto :error
if not exist "%BUILD_DIR%" mkdir "%BUILD_DIR%"
if errorlevel 1 goto :error
if not exist "%DIST_DIR%" mkdir "%DIST_DIR%"
if errorlevel 1 goto :error

rem Crea un elenco temporaneo con tutti i file sorgente Java.
(for /r "src" %%F in (*.java) do echo "%%F") > "%SOURCE_LIST%"

echo === Compilazione dei sorgenti Java ===
javac -cp "lib/*" -d "%BUILD_DIR%" @"%SOURCE_LIST%"
if errorlevel 1 goto :error
del "%SOURCE_LIST%"

echo === Estrazione delle dipendenze nei JAR autonomi ===
pushd "%BUILD_DIR%"
if errorlevel 1 goto :error
jar -xf "%~dp0lib\gson-2.14.0.jar"
if errorlevel 1 (
    popd
    goto :error
)
popd

rem Rimuove eventuali file di firma dai JAR di terze parti.
for %%E in (SF DSA RSA) do for %%F in ("%BUILD_DIR%\META-INF\*.%%E") do if exist "%%~fF" del /q "%%~fF"
if errorlevel 1 goto :error

echo === Creazione di dist\ClientMain.jar ===
jar --create --file "%DIST_DIR%\ClientMain.jar" --main-class connections.client.ClientMain -C "%BUILD_DIR%" .
if errorlevel 1 goto :error

echo === Creazione di dist\ServerMain.jar ===
jar --create --file "%DIST_DIR%\ServerMain.jar" --main-class connections.server.ServerMain -C "%BUILD_DIR%" .
if errorlevel 1 goto :error

echo === Completato: JAR generati in %DIST_DIR% ===
dir /b "%DIST_DIR%\*.jar"
exit /b 0

:error
set "EXIT_CODE=%ERRORLEVEL%"
if exist "%SOURCE_LIST%" del "%SOURCE_LIST%"
echo Errore durante la compilazione o la creazione dei JAR.
exit /b %EXIT_CODE%
