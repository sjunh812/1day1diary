#!/bin/sh
# 안드로이드 14까지 위젯을 고르는 화면에 보일 그림을 언어별로 만들고, 15부터 쓰는 견본이 칸 크기마다 바르게 놓이는지 확인
# 위젯 모양이나 견본 문구를 바꾸면 다시 돌림. API 35 이상 에뮬레이터에 개발 빌드와 시험 앱을 먼저 설치
#   ANDROID_SERIAL=emulator-5554 sh scripts/widget/previews.sh
set -eu

case "${ANDROID_SERIAL:-}" in
  emulator-*) ;;
  *) echo "ANDROID_SERIAL에 에뮬레이터를 지정하세요" >&2; exit 1 ;;
esac

ADB="${ADB:-adb}"
APP=org.sjhstudio.diary
RES="$(cd "$(dirname "$0")/../.." && pwd)/composeApp/src/main/res"
LIMIT=generated_preview_api_max_calls_per_interval

before=$("$ADB" shell cmd locale get-app-locales "$APP" --user 0 | sed 's/.*\[\(.*\)\].*/\1/' | tr -d '\r')
limit=$("$ADB" shell device_config get systemui "$LIMIT" | tr -d '\r')
restore() {
  "$ADB" shell wm density reset
  "$ADB" shell cmd locale set-app-locales "$APP" --user 0 --locales "$before"
  if [ "$limit" = null ]; then "$ADB" shell device_config delete systemui "$LIMIT"; else "$ADB" shell device_config put systemui "$LIMIT" "$limit"; fi
}
trap restore EXIT

# 한 시간에 몇 번만 받는 한도
"$ADB" shell device_config put systemui "$LIMIT" 100

# 그림을 3배로 담으므로 얼굴도 3배로 그리게
"$ADB" shell wm density 480

copy() { "$ADB" exec-out run-as "$APP" cat "cache/widget_previews/widget_preview_$1.webp" > "$2/widget_preview_$1.webp"; }

for pair in en-US: ko-KR:-ko ja-JP:-ja zh-Hant-TW:-b+zh+Hant zh-Hans-CN:-b+zh+Hans es-ES:-es pt-BR:-pt de-DE:-de fr-FR:-fr; do
  locale=${pair%%:*}
  folder="$RES/drawable${pair#*:}-nodpi"
  "$ADB" shell cmd locale set-app-locales "$APP" --user 0 --locales "$locale"
  "$ADB" shell am instrument -w -e widgetPreviews true -e class org.sjhstudio.diary.widget.WidgetPreviewFitTest,org.sjhstudio.diary.widget.WidgetPreviewImages \
    "$APP.test/androidx.test.runner.AndroidJUnitRunner" | grep -q "^OK (2 tests)" || { echo "$locale 실패" >&2; exit 1; }
  mkdir -p "$folder"
  for kind in today today_small streak streak_small month month_small month_large memory memory_small; do
    copy "$kind" "$folder"
  done
  echo "$locale 완료"
done

# 글자가 없어 언어마다 같음
copy today_row "$RES/drawable-nodpi"
