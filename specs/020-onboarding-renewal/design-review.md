# 처음 소개 디자인 점검 · 2026-12-19

[확정 시안](https://www.figma.com/design/HQOqmp9kJv5EEpQH2mXMj9/?node-id=4342-65714)과 [화면 W2·W3](https://www.figma.com/design/HQOqmp9kJv5EEpQH2mXMj9/?node-id=2207-50002)를 비교한다. 기존 앱은 Android 에뮬레이터에서 한국어로 새 설치 경로를 확인했다.

| 항목 | 기준과 출처 | 적용 |
|---|---|---|
| 순서 | [Apple 온보딩](https://developer.apple.com/design/human-interface-guidelines/onboarding), [Material](https://m1.material.io/growth-communications/onboarding.html)의 짧은 혜택 소개 | 신규 4장, 이전 5장이다. 이전 사용자에게는 사진 백업과 휴지통까지 알려주고 중간에 건너뛸 수 있다. 넓은 화면에서만 1장을 더한다. |
| 기분과 달력 | [Daylio](https://daylio.net/)의 달력과 목록, [토스 UX 라이팅](https://toss.tech/article/1st_uxwriter) | 예시 그림은 웃는 날을 보여준다. 글에서는 원하는 기분을 고를 수 있다고 설명한다. 배민에서 같은 사례는 확인하지 못했다. |
| 글자 | [앱 글자 규격](../../docs/design.md)의 TDS t3 22/31, t6 15/22.5와 [SEED](https://v3.seed-design.io/react/components/typography/text) t8 22/30 | 제목 22/30 Bold, 설명 15/22 Regular 유지. 그림 아래 간격은 기본 40이며 화면이 낮으면 16까지 줄인다. 제목 아래는 8, 점과 버튼 사이는 24로 유지한다. |
| 터치와 대비 | [Android 접근성](https://developer.android.com/guide/topics/ui/accessibility/apps) 48dp, [WCAG](https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum.html) 4.5:1 | 건너뛰기 48, 다음 56. 설명은 밝은 화면 6.6:1, 어두운 화면 13:1, 기본 강조색 버튼 글자 5.4:1로 기존 토큰 유지. |
| 움직임 | [Apple 동작 줄이기](https://developer.apple.com/help/app-store-connect/manage-app-accessibility/reduced-motion-evaluation-criteria), [SEED 모션](https://seed-design.io/foundations/motion) | 30fps로 3.2~3.7초 재생하고 멈춘다. 줄이기를 켜면 마지막 그림을 표시한다. |

## 확정안 대조

2026-12-19 화면 페이지 W2·W3의 폰 라이트 9장, 다크 9장, 넓은 화면 11장을 확정 시안과 대조했다. 제목·설명, 그림 위치, 버튼 위치, 건너뛰기 표시와 요소 수가 일치했다. 프레임 겹침 0건, scripts/figma/audit.js 지적 0건이다. 흐름과 배치는 그대로 유지한다.
