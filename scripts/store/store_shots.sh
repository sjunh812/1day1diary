#!/bin/sh
# 스토어 스크린샷용 캡처를 찍는다. 견본만 쓰는 시뮬레이터에서만 돌린다(그 기기의 일기와 사진을 모두 지움)
#   sh scripts/store/store_shots.sh <phone|ipad> <기기 UDID> <ko|en|ja|zh-Hant|zh-Hans|es|pt|de|fr> [land] <결과 폴더>
# 새 시뮬레이터는 앱을 한 번 켜서 일기장(diary.db)을 만든 뒤 돌린다
# phone: iPhone 17 Pro Max, ipad: iPad Pro 13"(land를 주면 가로). 개발 빌드를 먼저 깐다(-diaryPlan PLUS로 Plus 테마를 엶)
# 시험 프로젝트는 cd iosApp && xcodegen generate --spec uitest.yml 로 만든다
set -eu
kind=$1; udid=$2; lang=$3
if [ "${4:-}" = land ]; then land=1; out=$5; else land=0; out=$4; fi
# 기기 언어, 지역, 견본 27일 장소(seed_ios.py PLACES 세 번째)
case "$lang" in
  ko) device=ko; locale=ko_KR; place="한강공원" ;;
  en) device=en; locale=en_US; place="Riverside park" ;;
  ja) device=ja; locale=ja_JP; place="川沿いの公園" ;;
  zh-Hant) device=zh-Hant-TW; locale=zh_TW; place="河濱公園" ;;
  zh-Hans) device=zh-Hans-CN; locale=zh_CN; place="河滨公园" ;;
  es) device=es-MX; locale=es_MX; place="Parque junto al río" ;;
  pt) device=pt-BR; locale=pt_BR; place="Parque à beira do rio" ;;
  de) device=de-DE; locale=de_DE; place="Park am Fluss" ;;
  fr) device=fr-FR; locale=fr_FR; place="Parc au bord de la rivière" ;;
esac
root=$(cd "$(dirname "$0")/../.." && pwd)
work=$(mktemp -d)

echo "$lang" > /tmp/diary-store-lang.txt
if [ "$land" = 1 ]; then touch /tmp/diary-store-land; else rm -f /tmp/diary-store-land; fi

xcrun simctl boot "$udid" 2>/dev/null || true
xcrun simctl terminate "$udid" org.sjhstudio.diary 2>/dev/null || true
xcrun simctl spawn "$udid" defaults write -g AppleLanguages -array "$device"
xcrun simctl spawn "$udid" defaults write -g AppleLocale "$locale"
xcrun simctl shutdown "$udid" 2>/dev/null || true
xcrun simctl boot "$udid"

mkdir -p "$work/art"; swift "$root/scripts/store/make_photos.swift" "$work/art"
python3 -I "$root/scripts/store/seed_ios.py" "$udid" "$lang" "$work/art" mood
container=$(xcrun simctl get_app_container "$udid" org.sjhstudio.diary data)
python3 -I "$root/scripts/store/seed_extra.py" "$container/Library/Application Support/diary.db" "$place"
# 백업 설정은 기기 전용 자리(device/)에서 읽음. 지난 실행의 백업 시각·연결 실패가 남지 않게 매번 새로 씀
support="$container/Library/Application Support"
# 지난 촬영에서 남은 배지와 연속 기록은 새 견본으로 다시 계산
for key in backup badges streak lock; do
  rm -f "$support/datastore/$key.preferences_pb"
done
python3 -I "$root/scripts/store/seed_prefs.py" settings "$support/datastore/settings.preferences_pb"
python3 -I "$root/scripts/store/seed_prefs.py" backup "$support/device/backup.preferences_pb"
# 맥락 팁은 본 것으로 둠. 찍는 날에 따라 안내 줄이 끼지 않게
python3 -I "$root/scripts/store/seed_prefs.py" welcome "$support/datastore/welcome.preferences_pb"

# 잠금 비밀번호는 키체인에 두어 서명 없는 빌드로는 저장되지 않음. 임시 서명(ad-hoc)으로 만든다
# testExtra: 맞춤 페이지 장(비눗방울 달력, 사진 격자, 잠금)
# TESTS로 시험을 고를 수 있음(예: TESTS="StoreShots/testPromo")
if [ -n "${TESTS:-}" ]; then tests=$TESTS; elif [ "$kind" = ipad ]; then tests="StoreShots/testIPad"; else tests="StoreShots/testCapture StoreShots/testExtra"; fi
# 여러 언어를 이어 찍을 때는 build-for-testing 결과를 재사용
action=test
if [ -n "${PREBUILT:-}" ]; then action=test-without-building; fi
mkdir -p "$out"

# 새 배지 점과 "새 배지 n개" 줄이 찍히지 않게, 한 번 켜서 배지를 센 뒤 새 표시만 지움
xcrun simctl launch "$udid" org.sjhstudio.diary -diaryPlan PLUS >/dev/null; sleep 12
for t in $tests; do
  xcrun simctl terminate "$udid" org.sjhstudio.diary 2>/dev/null || true
  python3 -I "$root/scripts/store/seed_prefs.py" badges_seen "$support/datastore/badges.preferences_pb"
  rm -rf "$work/r.xcresult"
  (cd "$root" && xcodebuild "$action" -project iosApp/iosAppUITest.xcodeproj -scheme DiaryUITests -destination "id=$udid" \
    -derivedDataPath "${PREBUILT:-iosApp/build}" -only-testing:"DiaryUITests/$t" -resultBundlePath "$work/r.xcresult" \
    CODE_SIGN_IDENTITY=- CODE_SIGN_STYLE=Manual DEVELOPMENT_TEAM= PROVISIONING_PROFILE_SPECIFIER= >"$work/test.log" 2>&1) || true
  grep -E "Test Case .*(passed|failed)|failed - " "$work/test.log" || true
  rm -rf "$work/raw"; xcrun xcresulttool export attachments --path "$work/r.xcresult" --output-path "$work/raw" >/dev/null 2>&1
  python3 -I - "$work/raw" "$out" <<'PY'
import json, os, re, shutil, sys
raw, out = sys.argv[1], sys.argv[2]
for t in json.load(open(os.path.join(raw, "manifest.json"))):
    for a in t.get("attachments", []):
        m = re.match(r"\d\d-([^_]+)_", a.get("suggestedHumanReadableName", ""))
        if m and a["exportedFileName"].endswith(".png") and not m.group(1).startswith("missing"):
            shutil.copy(os.path.join(raw, a["exportedFileName"]), os.path.join(out, m.group(1) + ".png"))
PY
done
ls "$out"
