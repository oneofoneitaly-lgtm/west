@echo off
title WestSMP
cd /d "%~dp0"
set RAM=4G

rem Cerca Java 21 nelle cartelle di installazione piu comuni
set "JAVA="
for /d %%D in ("%ProgramFiles%\Eclipse Adoptium\j*-21*") do if exist "%%D\bin\java.exe" set "JAVA=%%D\bin\java.exe"
for /d %%D in ("%ProgramFiles%\Java\j*-21*") do if exist "%%D\bin\java.exe" set "JAVA=%%D\bin\java.exe"
for /d %%D in ("%ProgramFiles%\Microsoft\jdk-21*") do if exist "%%D\bin\java.exe" set "JAVA=%%D\bin\java.exe"
for /d %%D in ("%ProgramFiles%\Zulu\zulu-21*") do if exist "%%D\bin\java.exe" set "JAVA=%%D\bin\java.exe"
for /d %%D in ("%ProgramFiles%\Amazon Corretto\jdk21*") do if exist "%%D\bin\java.exe" set "JAVA=%%D\bin\java.exe"
for /d %%D in ("%ProgramFiles%\BellSoft\*JDK-21*") do if exist "%%D\bin\java.exe" set "JAVA=%%D\bin\java.exe"
if not defined JAVA echo Java 21 non trovato nelle cartelle comuni, provo quello di Windows.
if not defined JAVA set "JAVA=java"
echo Uso: %JAVA%
"%JAVA%" -version

if not exist paper.jar (
  echo Manca paper.jar. Esegui prima SCARICA-TUTTO.bat oppure usa lo zip creato da GitHub.
  pause
  exit /b 1
)
rem Il server riparte da solo solo dopo /riavvio o un riavvio programmato
rem (WestExtra lascia il file riavvia.flag). Con /stop si ferma come sempre.
:avvio
if exist riavvia.flag del riavvia.flag
"%JAVA%" -Xms%RAM% -Xmx%RAM% -XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=200 -XX:+UnlockExperimentalVMOptions -XX:+DisableExplicitGC -XX:+AlwaysPreTouch -XX:G1NewSizePercent=30 -XX:G1MaxNewSizePercent=40 -XX:G1HeapRegionSize=8M -XX:G1ReservePercent=20 -XX:G1HeapWastePercent=5 -XX:G1MixedGCCountTarget=4 -XX:InitiatingHeapOccupancyPercent=15 -XX:G1MixedGCLiveThresholdPercent=90 -XX:G1RSetUpdatingPauseTimePercent=5 -XX:SurvivorRatio=32 -XX:+PerfDisableSharedMem -XX:MaxTenuringThreshold=1 -Dfile.encoding=UTF-8 -jar paper.jar nogui
if not exist riavvia.flag goto fine
echo Riavvio fra 5 secondi... Chiudi la finestra per fermare.
timeout /t 5 /nobreak >nul
goto avvio
:fine
pause
