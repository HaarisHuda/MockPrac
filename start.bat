@echo off
setlocal
cd /d "%~dp0"
where javac >nul 2>nul
if errorlevel 1 (
  echo A Java Development Kit, version 17 or newer, is required.
  echo Install a JDK and ensure java and javac are on PATH, then run this file again.
  pause
  exit /b 1
)
if not exist build mkdir build
javac -encoding UTF-8 -sourcepath src -d build src\PracticeServer.java
if errorlevel 1 (
  echo Could not compile the local server. Please use JDK 17 or newer.
  pause
  exit /b 1
)
echo Open the localhost address shown in the ready message below.
java -cp build PracticeServer %*
if errorlevel 1 pause
