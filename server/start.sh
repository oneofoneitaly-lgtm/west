#!/bin/sh
cd "$(dirname "$0")" || exit 1
RAM=4G
# Il server riparte da solo solo dopo /riavvio o un riavvio programmato
# (WestExtra lascia il file riavvia.flag). Con /stop si ferma come sempre.
while true; do
  rm -f riavvia.flag
  java -Xms$RAM -Xmx$RAM -XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=200 -XX:+UnlockExperimentalVMOptions -XX:+DisableExplicitGC -XX:+AlwaysPreTouch -XX:G1NewSizePercent=30 -XX:G1MaxNewSizePercent=40 -XX:G1HeapRegionSize=8M -XX:G1ReservePercent=20 -XX:G1HeapWastePercent=5 -XX:G1MixedGCCountTarget=4 -XX:InitiatingHeapOccupancyPercent=15 -XX:G1MixedGCLiveThresholdPercent=90 -XX:G1RSetUpdatingPauseTimePercent=5 -XX:SurvivorRatio=32 -XX:+PerfDisableSharedMem -XX:MaxTenuringThreshold=1 -Dfile.encoding=UTF-8 -jar paper.jar nogui
  [ -f riavvia.flag ] || break
  echo "Riavvio fra 5 secondi... (Ctrl+C per fermare)"
  sleep 5
done
