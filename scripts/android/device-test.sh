#!/bin/sh
# 켜 둔 에뮬레이터에 개발 빌드를 깔고 계측 시험 실행
# connectedDebugAndroidTest는 APK를 기기로 바로 흘려보내며 설치하는데,
# API 24 기기가 큰 APK의 끝을 받지 못하고 자주 멈춤. 파일을 먼저 옮긴 뒤 설치
set -eu
cd "$(dirname "$0")/../.."
APKS=composeApp/build/outputs/apk
REPORTS=composeApp/build/reports/androidTests
RESULT=$REPORTS/instrument.txt

./gradlew :composeApp:assembleDebug :composeApp:assembleDebugAndroidTest
adb install --no-streaming -r "$APKS/debug/composeApp-debug.apk"
adb install --no-streaming -r -t "$APKS/androidTest/debug/composeApp-debug-androidTest.apk"

mkdir -p "$REPORTS"
adb shell am instrument -w org.sjhstudio.diary.test/androidx.test.runner.AndroidJUnitRunner | tee "$RESULT"
# am instrument는 시험이 실패해도 0으로 끝남
grep -Eq '^OK \([1-9][0-9]* tests?\)' "$RESULT"
