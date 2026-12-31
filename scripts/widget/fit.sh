#!/bin/sh
# 위젯 네 가지를 언어·크기·글자 크기마다 그려 잘린 글과 얼굴을 찾음(WidgetFitTest)
# 위젯 모양이나 문구를 바꾸면 돌림. Android 13 이상 에뮬레이터에 개발 빌드와 시험 앱을 먼저 설치
#   ANDROID_SERIAL=emulator-5554 sh scripts/widget/fit.sh
set -eu

case "${ANDROID_SERIAL:-}" in
  emulator-*) ;;
  *) echo "ANDROID_SERIAL에 에뮬레이터를 지정하세요" >&2; exit 1 ;;
esac

ADB="${ADB:-adb}"
APP=org.sjhstudio.diary

before=$("$ADB" shell cmd locale get-app-locales "$APP" --user 0 | sed 's/.*\[\(.*\)\].*/\1/' | tr -d '\r')
trap '"$ADB" shell cmd locale set-app-locales "$APP" --user 0 --locales "$before"' EXIT

failed=0
for locale in ${LOCALES:-ko-KR en-US ja-JP zh-Hant-TW zh-Hans-CN es-ES pt-BR de-DE fr-FR}; do
  "$ADB" shell cmd locale set-app-locales "$APP" --user 0 --locales "$locale"
  result=$("$ADB" shell am instrument -w -e class org.sjhstudio.diary.widget.WidgetFitTest#nothing_is_cut "$APP.test/androidx.test.runner.AndroidJUnitRunner")
  if echo "$result" | grep -q "^OK (1 test)"; then echo "$locale 이상 없음"; else echo "$locale"; echo "$result"; failed=1; fi
done
exit $failed
