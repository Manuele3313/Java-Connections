@echo off
setlocal
rem Si sposta nella cartella del progetto, indipendentemente da quella corrente.
cd /d "%~dp0"
if errorlevel 1 exit /b %ERRORLEVEL%

rem Crea la cartella di destinazione per le classi compilate, se necessario.
if not exist "out" mkdir "out"
if errorlevel 1 exit /b %ERRORLEVEL%

rem Crea un elenco temporaneo con tutti i file sorgente Java.
set "SOURCE_LIST=%TEMP%\connections-server-%RANDOM%-%RANDOM%.txt"
(for /r "src" %%F in (*.java) do echo "%%F") > "%SOURCE_LIST%"

rem Compila i sorgenti includendo le dipendenze presenti in lib.
javac -cp "lib/*" -d "out" @"%SOURCE_LIST%"
if errorlevel 1 goto :compile_error
del "%SOURCE_LIST%"

rem Avvia il server con le classi compilate e i JAR delle dipendenze.
java -cp "out;lib/*" connections.server.ServerMain
exit /b %ERRORLEVEL%

:compile_error
set "EXIT_CODE=%ERRORLEVEL%"
if exist "%SOURCE_LIST%" del "%SOURCE_LIST%"
exit /b %EXIT_CODE%
