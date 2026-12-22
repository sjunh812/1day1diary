# 화면과 동작을 정한 근거

2026-12-22 공식 자료 확인. 인기 순위나 전환율을 근거로 삼지 않았다.

| 확인한 사례 | 적용할 점 |
| --- | --- |
| [Apple WWDC26 디자인](https://developer.apple.com/wwdc26/guides/design/)과 [SwiftUI의 새 디자인](https://developer.apple.com/videos/play/wwdc2025/323/) | 유리 효과는 기존 탐색 버튼에 유지한다. 목록 속 안내는 종이처럼 차분한 면을 쓴다. |
| [Material 3 Expressive 연구](https://design.google/library/expressive-material-design-google-research) | 시선이 먼저 닿을 곳을 하나 고른다. 개성은 기존 입체 메달에 맡기고 배경 그라데이션과 움직이는 숫자는 뺀다. |
| [Apple TipKit](https://developer.apple.com/forums/thread/833405)과 [당근 SEED Page Banner](https://seed-design.io/components/page-banner) | 목록과 같이 움직이는 안내에 그림과 닫기를 둔다. 상세 열기와 닫기를 구분한다. |
| [토스 문구 원칙](https://toss.tech/article/Marketing_Writing) | 불안을 자극하지 않고 이미 쓴 편수를 먼저 말한다. |
| [Fitness 요약과 어워드](https://support.apple.com/en-euro/guide/iphone/iph4c34a8a95/27/ios/27)와 [듀오링고 배지](https://blog.duolingo.com/achievement-badges/) | 요약에서 개별 상세로 바로 간다. 모음은 단계별 진행을 보여준다. |
| [하루콩](https://apps.apple.com/kr/app/id1553223828)과 [Day One](https://dayoneapp.com/guides/tips-and-tutorials/journal-streaks/) | 기록을 가볍게 돌아보는 흐름을 살린다. 연속 기록은 이미 홈에 있으므로 반복하지 않는다. |
| [배민의 가격 표시 배지](https://www.woowahan.com/report/detail/585) | 정보 표시용이다. 획득 임박 안내의 근거로 쓰지 않았다. |

비교 앱에서 같은 기능의 실패·빈 상태와 유료 경계는 확인하지 못했다. 우리 앱은 기존 무료 판정을 쓰고 후보가 없거나 계산할 수 없으면 새 영역을 숨긴다. 새 라이브러리나 서버는 필요 없다.

## 모음 상단을 다듬은 근거

[토스 TDS 진행 막대](https://tossmini-docs.toss.im/tds-mobile/components/progress-bar/)는 완료 비율을 표시한다. [Google Play 업적](https://developer.android.com/games/pgs/achievements)은 단계가 쌓이는 업적을 따로 다룬다. [당근 SEED 로딩](https://seed-design.io/patterns/loading)에서도 진행 막대를 쓰므로 불러오는 중으로 오해하지 않게 자동으로 움직이지 않고 남은 수를 함께 쓴다. 막대 높이는 앱의 상태 상자 규격을 따른다. 49/50과 9/10은 모두 ‘1편 남음’이다. 남은 수를 오른쪽에 맞추면 두 기록을 바로 비교할 수 있다.

안내 카드에서 그림, 문구, 이동 화살표의 역할은 [TDS 목록](https://tossmini-docs.toss.im/tds-mobile/components/ListRow/list-row-components/)과 [Material 목록](https://developer.android.com/reference/kotlin/androidx/compose/material3/ListItem.composable)을 참고했다. 실제 그림의 여백과 글자 폭은 세 가지 시안을 같은 화면에 놓고 비교해 정했다. 배지는 그림 안에 투명 여백이 있어 칸의 너비보다 작게 보인다.

## 홈 안내와 수량 표현

[SEED Page Banner](https://seed-design.io/components/page-banner)는 이동과 닫기 동작을 구분하고 [TDS ListRow](https://tossmini-docs.toss.im/tds-mobile/components/ListRow/list-row-components/)는 화살표를 이동 단서로 쓴다. [Apple의 도움말 원칙](https://developer.apple.com/design/human-interface-guidelines/offering-help)에 맞춰 방금 한 행동에 관련된 안내만 둔다. 홈에서 메달과 글은 하나의 상세 진입 영역이다. 닫기는 별도 48 크기로 둔다.

[Android 수량 문자열](https://developer.android.com/guide/topics/resources/string-resource#Plurals)에 따라 문법상 단수와 복수는 수량 리소스로 선택한다. 한국어의 ‘한 편’과 ‘두 편’처럼 숫자 자체를 다르게 읽는 홈 문장은 각각 번역한다. 시트의 편과 곳도 분리한다.
