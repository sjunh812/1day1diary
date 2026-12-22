# 기분 테마 디자인 점검
2026-12-22 · [확정 프로토타입](https://www.figma.com/design/HQOqmp9kJv5EEpQH2mXMj9/?node-id=4453-69185) · [G5 상태](https://www.figma.com/design/HQOqmp9kJv5EEpQH2mXMj9/?node-id=3275-479115)

기존 Android 개발 빌드의 한국어 목록과 잠긴 말랑 낙서 친구 시트를 직접 열어봤다. 목록 순서와 대표 그림은 유지한다. [Day One 설정](https://dayoneapp.com/guides/day-one-ios/accessing-the-settings-in-day-one-for-ios/)과 [Apple 배경화면 변경](https://support.apple.com/guide/iphone/change-the-wallpaper-iph3d267104/ios)을 참고했다. 설정 안에서 그림을 확인한 뒤 적용을 확정한다. 배민과 국내 일기 앱에서 같은 동작을 설명한 공식 자료는 찾지 못했다.

|항목|G5에서 잰 값|근거와 결정|
|---|---|---|
|구조|제목과 닫기, 그림, 주요 버튼 최대 1개|[토스 시트](https://tossmini-docs.toss.im/tds-mobile/components/bottom-sheet/)와 [당근 SEED](https://seed-design.io/components/bottom-sheet)의 헤더와 본문 구분을 따른다. [Apple 시트](https://developer.apple.com/design/human-interface-guidelines/sheets)처럼 결제 안내와 겹치지 않게 한다.|
|간격|좌우 24, 헤더 아래 10, 제목과 칩 8, 그림 아래 24|[SEED 현행](https://seed-design.io/components/bottom-sheet)의 헤더 간격 x2와 [구판 수치](https://v0.seed-design.io/component/bottom-sheet/style/)의 헤더와 본문 간격 16pt를 구분했다. 첫 그림 칸은 아래 추가 점검에 따라 공통 시트 간격 10을 따른다.|
|글자와 그림|제목 20/28 Bold, 안내 15/22 Regular, 버튼 17/24 SemiBold. 그림 44, 간격 12, 5열 3행|docs/design.md와 대조했다. 그림은 눌러 고르는 항목이 아니다. 사용 중은 이름 옆에 둔다.|
|버튼|높이 48, 양끝은 반원, 닫기 48×48, 시트 모서리 34|[토스 버튼](https://tossmini-docs.toss.im/tds-mobile/components/button/)의 크기 구분과 앱의 Large를 대조했다. [Apple HIG](https://developer.apple.com/design/human-interface-guidelines/accessibility) 44pt, [Material](https://developer.android.com/develop/ui/compose/accessibility/api-defaults) 48dp를 충족한다.|
|대비|라벤더 테마 버튼 5.39:1, 안내 라이트 6.07:1, 다크 11.51:1, Plus 칩 5.02:1과 7.34:1|[Android 본문 기준](https://developer.android.com/guide/topics/ui/accessibility/apps) 4.5:1 이상이다. Figma의 전경과 배경에서 상대 휘도를 계산했다.|
|화면별 상태|폰 390×844, 태블릿 1024×720|폰은 아래, 태블릿은 가운데다. 닫으면 목록으로 돌아간다. 잠금과 적용의 차이는 칩, 안내, 버튼 문구로 알린다.|

## 확정안과 대조
2026-12-22 적용, 사용 중, 잠긴 테마와 태블릿의 배치와 행동은 확정안과 같다. 클레이는 기존 꾸미기 꼬리표도 유지한다. 다크 닫기 버튼을 다크 변형으로 교체했다. 상태 설명, 흐름 지도와 진행 현황에 반영했다. 실제 구현의 큰 글자, 회전, 번역, 권한 변경, 저장 실패, 시트 전환은 개발 뒤 기기에서 검증한다.

## 규격 검사
scripts/figma/audit.js 전체 검사에서 다크 시트 닫기 버튼 1건을 수정한 뒤 재검사 결과 0건이다. 세 페이지 최상위 섹션의 겹침과 섹션 밖 요소가 없고 기분 테마 상태의 아홉 프레임 모두 설명이 두 줄 안에 들어간다. 한국어 맞춤법 검사 서비스가 HTTP 403을 반환해 화면 문구는 직접 검토했다.

## 2026-12-22 추가 점검
색상 직접 선택(G3)과 기간 직접 선택(G7)은 닫기 터치 영역이 위에서 60에 끝나고 첫 내용이 70에서 시작한다. G5는 그림 칸이 76에서 시작했다. 그림 자체에 여백이 있어 첫 칸도 70에서 시작하도록 맞췄다. 프로토타입 21개와 화면 5개를 다시 쟀다. 구현에서는 맞춤 헤더의 기본 여백 8에 2를 더했다.
클레이 안내 아래 꼬리표는 공통 컴포넌트 ‘시트 꼬리표’를 사용한다. 유리 시트에서는 raised를 쓰며 라이트는 흰색, 다크는 #393D46이다. 불투명 시트에서는 기존 sunken을 유지한다. 자동 검사만으로는 배경에 따른 색상 전환 누락을 찾지 못해 DiaryBottomSheet의 sheetColors와 대조했다.
