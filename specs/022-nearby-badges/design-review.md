# 곧 받을 수 있는 배지 · 디자인 점검

2026-12-22 · 확정 B안과 화면 페이지의 홈 상태, 배지 모음 상태를 비교했다. 기존 라이트·다크, 넓은 화면 규격을 따른다.

| 항목 | 화면 수치와 공식 근거 | 판단 |
| --- | --- | --- |
| 모음 | 메달 칸 48, 중심 간격 20, 카드 76 이상, 좌우 20. [SEED Page Banner](https://seed-design.io/components/page-banner)는 아이콘과 화살표를 지원한다. | 확정한 중립색 카드 한 장, 글이 길면 높이를 늘린다. |
| 시트 | [TDS](https://tossmini-docs.toss.im/tds-mobile/components/bottom-sheet/), [SEED](https://seed-design.io/components/bottom-sheet), [Apple](https://developer.apple.com/design/human-interface-guidelines/sheets), [Material](https://developer.android.com/reference/kotlin/androidx/compose/material3/BottomSheet.composable)의 보조 화면을 참고했다. | 기존 P2 시트처럼 좌우와 아래 10, 반경 34, 닫기 44에 터치 48. 바깥을 눌러 닫는다. |
| 진행 | 그림 60, 행 68, 제목 20/28, 이름 15/22, 잔여 수 13/18. [TDS 진행 막대](https://tossmini-docs.toss.im/tds-mobile/components/progress-bar/)와 앱의 상태 상자 규격을 대조했다. | B안의 4 높이와 accentText, 숫자는 별도 표기한다. |
| 홈 | 80 이상, 모서리 16, 메달 48, 닫기 48 | 기존 목록 안내와 같은 자리다. |
| 비교 | 라이트와 다크 시안의 배지 단계가 달랐다. | 49편 예시의 받은 단계는 10편, 다음 단계는 50편으로 맞췄다. |
| 모음에서 문구 강조 | [TDS ListRow](https://tossmini-docs.toss.im/tds-mobile/components/ListRow/list-row-components/), [Apple 글자 위계](https://developer.apple.com/design/human-interface-guidelines/typography), [SEED Avatar](https://v3.seed-design.io/components/avatar) 참고 | 390 폭에서 기존과 글자 굵기만 낮춘 안, 여백까지 늘린 안을 비교했다. 15/22 SemiBold → 14/20 Medium, 그림 56 → 48, 간격 23 → 20으로 조정했다. 그림의 투명 여백을 포함하면 좌우 약 20씩 남는다. 흐름과 배치는 같다. |
| 후보 수 | 카드 그림 최대 3개, 시트 높이 최대 90% | 2026-12-22 사용자 확정. 문구와 시트에는 모든 후보를 반영한다. 제목과 닫기는 고정하고 기존 DiaryBottomSheet 안에서 목록만 스크롤한다. |
| 홈 상세 열기 | [SEED 배너](https://seed-design.io/components/page-banner)와 [TDS 목록](https://tossmini-docs.toss.im/tds-mobile/components/ListRow/list-row-components/)을 참고해 제목 뒤 화살표 16 유무를 비교했다. | 2026-12-22 사용자가 화살표 없는 안으로 확정했다. 메달과 글을 눌러 상세로 가고 오른쪽 닫기 48은 안내만 닫는다. |
| 시트 메달 간격 | [Material 3 목록 소스](https://raw.githubusercontent.com/androidx/androidx/androidx-main/compose/material3/material3/src/commonMain/kotlin/androidx/compose/material3/ListItem.kt)는 앞 요소 뒤 16dp, [SEED 목록](https://seed-design.io/components/list)은 일관된 행 정렬을 권한다. | Android에서 투명 여백을 제외한 간격이 9~12dp로 측정됐다. 그림 칸을 24에서 원안의 16으로 옮기고 글과 막대는 84에 유지한다. |
| 홈 문장 간격 | 제목 15/22, 설명 13/18 사이의 간격 4·2·0 비교 | 사용자가 준 토스 지원금 카드의 작은 그림과 두 줄 비율을 비교했다. 2026-12-22 B3 확정. 두 줄은 글자 스타일의 줄 높이만 사용한다. 별도 보기 버튼 없이 기존 동작을 유지한다. |
| 홈 여백 | 높이 72·80·88을 390·320 폭에서 비교했다. 앱의 DiaryStatusBox 안쪽은 20, [Android 터치 기준](https://developer.android.com/develop/ui/compose/accessibility/api-defaults)은 48 이상이다. | 높이 80일 때 보이는 여백은 메달 왼쪽 약 20, 닫기 오른쪽 약 19다. 문구가 길어지면 위아래 최소 16으로 높이를 늘린다. |
| 시트 누름 면 | 기존 DiarySheetAction과 같은 양옆 12, 반경 12, 행 높이 68 이상 | 화면에 보이는 내용은 고정하고 메달과 막대 바깥까지 누를 수 있게 했다. 분류 칩은 상세에서만 보여준다. |
| 진행량과 목표 | [HabitKit](https://apps.apple.com/gb/app/habit-tracker-habitkit/id6443918070)의 기록 시각화와 [Gentler Streak](https://developer.apple.com/design/awards/2024/)의 절제된 강조를 참고했다. | 2026-12-22 사용자 선택 C안. 이름 옆 8 간격에 진행량을 13/18로 표시한다. 진행량과 남은 수는 같은 보조색으로 두고 막대만 강조한다. |
| 홈 320dp · 200% | 일기가 9편이에요 전체를 묶으면 끝의 ‘에요’만 다음 줄로 밀렸다. | 홈 배지 안내에서만 숫자 앞 공백을 줄바꿈 후보로 두고 ‘9편이에요’가 온전히 보이는지 다시 확인했다. 제목과 설명의 줄 높이, 닫기 영역은 그대로다. |
| [홈 문구 최종안](https://www.figma.com/design/HQOqmp9kJv5EEpQH2mXMj9/?node-id=4477-146408) | 사용자가 고른 ‘즐겨찾기에 9편을 담았어요’, ‘서로 다른 9곳을 기록했어요’ | 1편·2편 모두 ‘담으면’으로 통일했다. 320dp에서 즐겨찾기 제목과 설명이 기본 글자 3줄, 200% 5줄이며 닫기와 겹치지 않는다. |
