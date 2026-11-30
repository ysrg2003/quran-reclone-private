#!/bin/bash
# usage: build-lang.sh KEYNAME(reclone-new2|reclone-new3) ID_SUFFIX LABEL OUTNAME
source /downloads/qs/env.sh
export RECLONE_KS=/downloads/qs/keys/$1.jks
export RECLONE_KS_PASS=$(cat /downloads/qs/keys/$1.jks.password.txt)
export RECLONE_ID_SUFFIX="$2"
export RECLONE_APP_LABEL="$3"
cd /downloads/qs/src
LOG=/downloads/qs/logs/buildLang-$4.log
gradle --no-daemon -Pkotlin.compiler.execution.strategy=in-process :app:assembleOnlineRelease \
  -x lintVitalOnlineRelease -x lintVitalAnalyzeOnlineRelease -x lintVitalReportOnlineRelease > "$LOG" 2>&1
echo "EXIT=$?" >> "$LOG"
