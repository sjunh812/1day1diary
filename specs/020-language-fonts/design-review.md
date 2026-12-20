# 글꼴 화면 디자인 점검 · 2026-12-19

사용자가 한국어 글꼴을 학교안심 그림일기로 정하고 다음 단계 진행을 요청했다. 프로토타입의 받기 예시도 같은 글꼴로 맞췄다. [G1](https://www.figma.com/design/HQOqmp9kJv5EEpQH2mXMj9/?node-id=2064-28233)과 [프로토타입](https://www.figma.com/design/HQOqmp9kJv5EEpQH2mXMj9/?node-id=4345-68860)의 폰과 두 칸 화면을 비교했다.

| 항목 | 현재와 근거 | 판단 |
|---|---|---|
| 선택 영역 | 한 줄 56, 뒤로 48. [Material 기본 터치 크기](https://developer.android.com/develop/ui/compose/accessibility/api-defaults) 48dp, [Apple](https://developer.apple.com/design/human-interface-guidelines/buttons) 44pt | 줄 전체를 눌러 받고 선택한다. |
| 정보 배치 | [SEED List](https://seed-design.io/components/list)의 제목과 끝 요소. 폰 가로 여백 20, 태블릿 24 | 이름, 용량 또는 체크를 한 줄로 유지한다. 시스템 행과 한국어 12종을 스크롤로 표시한다. |
| 글꼴 적용 | [10年日記](https://apps.apple.com/jp/app/id6746846382) 설정의 글꼴 선택 | 기존의 미리보기, 다운로드, 적용 경로를 유지하고 별도 언어 전환 화면을 두지 않는다. |
| 실패와 진행 | 기존 받기 진행률과 인터넷 없음 토스트. TDS ListRow 공식 수치는 확인하지 못했다. | 실패하면 다시 받는다. 사용 중인 글꼴을 바꾸지 않는다. |
| 기기별 비교 | G1 라이트·다크 390×844, 태블릿 1194×834와 프로토타입 1024×720 | 두 칸과 480 폭 상세 화면을 유지한다. 설정에서 고른 글꼴을 앱 전체에 적용한다. 실제 한자와 큰 글자 줄바꿈은 기기에서 확인한다. |

2026-12-19 Figma 감사에서 G1 경고는 없었다. 기존 S2 태블릿 쓰기 도구 모음에서 좌우 여백 19 경고가 4건 나왔다. 글꼴 변경과 무관해 이번 작업에서 그대로 두었다.

Android 36 폰에서 G1과 같은 순서로 미리보기, 시스템 글꼴, 글꼴별 받기와 선택 표시가 보였다. 한국어 라이트·다크와 150% 글자 크기에서 학교안심 그림일기 행의 선택 표시를 확인했다. 일본어 Klee One을 받은 뒤 선택 표시가 바뀌고 한국어로 돌아왔을 때 기존 선택이 남았다.

Android 태블릿에서 왼쪽 설정과 오른쪽 글꼴 목록을 나란히 확인했다. 최종 점검 시 최신 develop의 scripts/figma/audit.js로 Figma를 다시 검사했고 경고는 0건이었다.

iPhone 17 시뮬레이터에서도 학교안심 그림일기와 Klee One을 받기 전과 적용한 뒤를 비교했다. 일본어 미리보기가 두 줄로 자연스럽게 늘어나고 두 언어 모두 선택한 줄에 체크가 보였다.
