#!/bin/bash
# Build D: same code, new applicationId suffix, new label, NEW signing key (keys/reclone-new3.jks)
source /downloads/qs/env.sh
export RECLONE_KS=/downloads/qs/keys/reclone-new3.jks
export RECLONE_KS_PASS=$(cat /downloads/qs/keys/reclone-new3.jks.password.txt)
export RECLONE_ID_SUFFIX=".apiaudioreclone.d"
export RECLONE_APP_LABEL="Quran Memorization Online D"
cd /downloads/qs/src
LOG=/downloads/qs/logs/buildD-$(date +%H%M%S).log
echo "LOG=$LOG"
gradle --no-daemon -Pkotlin.compiler.execution.strategy=in-process :app:assembleOnlineRelease \
  -x lintVitalOnlineRelease -x lintVitalAnalyzeOnlineRelease -x lintVitalReportOnlineRelease > "$LOG" 2>&1
echo "EXIT=$?" >> "$LOG"
