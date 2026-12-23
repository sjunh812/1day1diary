# 처음 소개 디자인 점검 · 2026-12-19

[확정 시안](https://www.figma.com/design/HQOqmp9kJv5EEpQH2mXMj9/?node-id=4342-65714)과 [화면 W2·W3](https://www.figma.com/design/HQOqmp9kJv5EEpQH2mXMj9/?node-id=2207-50002)를 비교한다. 기존 앱은 Android 에뮬레이터에서 한국어로 새 설치 경로를 확인했다.

| 항목 | 기준과 출처 | 적용 |
|---|---|---|
| 순서 | [Apple 온보딩](https://developer.apple.com/design/human-interface-guidelines/onboarding), [Material](https://m1.material.io/growth-communications/onboarding.html)의 짧은 혜택 소개 | 신규 4장, 이전 5장이다. 이전 사용자에게는 사진 백업과 휴지통까지 알려주고 중간에 건너뛸 수 있다. 넓은 화면에서만 1장을 더한다. |
| 기분과 달력 | [Daylio](https://daylio.net/)의 달력과 목록, [토스 UX 라이팅](https://toss.tech/article/1st_uxwriter) | 예시 그림은 웃는 날을 보여준다. 글에서는 원하는 기분을 고를 수 있다고 설명한다. 배민에서 같은 사례는 확인하지 못했다. |
| 글자 | [앱 글자 규격](../../docs/design.md)의 TDS t3 22/31, t6 15/22.5와 [SEED](https://v3.seed-design.io/react/components/typography/text) t8 22/30 | 제목 22/30 Bold, 설명 15/22 Regular 유지. 그림 아래 간격은 기본 24이며 화면이 낮으면 16까지 줄인다. 제목 아래는 8, 점과 버튼 사이는 24로 유지한다. |
| 터치와 대비 | [Android 접근성](https://developer.android.com/guide/topics/ui/accessibility/apps) 48dp, [WCAG](https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum.html) 4.5:1 | 건너뛰기 48, 다음 56. 설명은 밝은 화면 6.6:1, 어두운 화면 13:1, 기본 강조색 버튼 글자 5.4:1로 기존 토큰 유지. |
| 움직임 | [Apple 동작 줄이기](https://developer.apple.com/help/app-store-connect/manage-app-accessibility/reduced-motion-evaluation-criteria), [SEED 모션](https://seed-design.io/foundations/motion) | 30fps로 3.2~3.7초 재생하고 멈춘다. 줄이기를 켜면 마지막 그림을 표시한다. |

## 확정안 대조

2026-12-19 화면 페이지 W2·W3의 폰 라이트 9장, 다크 9장, 넓은 화면 11장을 확정 시안과 대조했다. 제목·설명, 그림 위치, 버튼 위치, 건너뛰기 표시와 요소 수가 일치했다. 프레임 겹침 0건, scripts/figma/audit.js 지적 0건이다. 당시에는 흐름과 배치를 유지했다.

## 2026-12-23 세로 배치 재검토

첫 장에서는 기분만 골라도 일기가 된다는 점을 보여준다. 다음 장을 보거나 소개를 건너뛰는 선택은 바로 할 수 있어야 한다.

| 화면 | 확인한 점 | 결정 |
|---|---|---|
| 첫 실행과 기록 이전 | 첫 장에서 실제 그림 아래와 제목 사이가 갤럭시 S25에서 약 74dp, iPhone 16 Plus에서 약 74pt였다. | 그림 칸과 제목의 최대 간격을 24로 좁힌다. 묶음을 본문 중심보다 12 올려 첫 장의 보이는 간격을 약 58로 맞춘다. |
| 넓은 창 | Figma의 마지막 장에서 한 줄짜리 설명 때문에 제목이 11 내려갔다. | 앱처럼 두 줄 높이를 기준으로 계산한다. |
| 큰 글자와 낮은 창 | 버튼이 본문을 가리지 않아야 한다. | 그림 축소와 본문 스크롤을 유지한다. |

### 참고한 자료 (2026-12-23)

- [토스 TDS 문단](https://tossmini-docs.toss.im/tds-mobile/components/paragraph/)과 [당근 SEED 글자 단계](https://seed-design.io/react/components/typography/text)를 참고해 제목과 설명의 구분은 글자 규격으로 유지한다. [Material 3 간격](https://m3.material.io/m3/pages/grids-spacing)과 앱의 간격 단계를 확인했다. 24와 12는 실기기 비교 후 고른 앱 고유 값이다.
- [Apple 온보딩](https://developer.apple.com/design/human-interface-guidelines/onboarding)과 [Day One 첫 기록 안내](https://dayoneapp.com/guides/getting-started-with-day-one/creating-entries/)를 참고해 처음 할 수 있는 행동에 집중한다. 건너뛰기와 다음 버튼을 고정하고 별도 단계는 추가하지 않는다.
- [2026년 Google Play 국내 수상작](https://blog.google/intl/ko-kr/products/android-play-hardware/googleplay-best-of-2026-kr/) 중 [몽글하루](https://play.google.com/store/apps/details?hl=ko&id=com.mongle.diary)와 [Daylio](https://daylio.net/)에서 기분을 그림으로 고르는 흐름을 확인했다. 첫 장의 기분 그림을 유지하고 스티커 꾸미기는 넣지 않는다. [Tiimo의 시작 안내](https://www.tiimoapp.com/resource-hub/how-to-start-planning)는 단계별 안내 형식만 참고했다. 타사 화면에서 간격을 추정하지 않았다.

### 반영 후 대조

- 수정 전에는 새 배치 시험 3개 중 2개가 실패했다. 그림 칸과 제목 간격을 40에서 24로 좁히고 묶음을 12 올린 뒤에는 3개 모두 통과했다.
- Figma의 화면 29장, 첫 실행과 기록 이전 시안 20장, 개발자 모드에서 보여주는 전체 화면 44장을 수정했다. 휴대폰 71장과 넓은 화면 22장의 그림·제목·설명 위치를 다시 읽어 확인했다.
- 390×844에서 그림 칸과 제목, 설명의 시작 위치는 위에서 각각 247, 479, 517이다. 1024×720에서는 185, 417, 455다. 마지막 장도 같다.
- 변경 전후에 페이지 점과 버튼의 위치, 문구와 화면 연결이 같았다. Figma 규격 검사에서 지적된 항목은 없었다. [실기기 점검 기록](quickstart.md#2026-12-23-온보딩-배치)을 함께 본다.
