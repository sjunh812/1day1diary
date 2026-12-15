# 디자인 점검: 배지 모으기

2026-12-13. Figma "화면" > "2 일기"의 다섯 줄을 봤다.

| 줄 | 섹션 |
| --- | --- |
| S5-a | "돌아보기 · 배지 카드", "돌아보기 · 배지 카드 상태" |
| S5-b | "배지 모음", "배지 모음 상태" |
| S5-c | "배지 상세", "배지 상세 상태" |
| S5-d | "배지 · 받는 카드", "배지 · 받는 카드 상태" |
| S5-e | "배지 공유", "배지 공유 상태" |

줄마다 라이트·다크·태블릿을 둔다. 배지 그림과 안내 그림은 "프로토타입 · 시안" 페이지의 "시안 · 배지 그림과 쓰는 그림"에 있다.

규격 검사(`scripts/figma/audit.js`를 배지 섹션에 맞춰 돌림) 결과는 손으로 찍은 토스트 하나와 변수 없는 색 170개였다. 색은 스티커 미리보기 체크무늬 168개와 설명 번호 표시(검사 예외)다. 토스트는 시스템 부품으로 바꿨고, 체크무늬는 `canvas`·`line`에 묶었다. 고친 뒤에는 글자 규격, 글자 스타일, 모서리, 안쪽 여백, 테마가 다른 부품이 하나도 나오지 않는다. 불 이모지만 기존 예외로 남는다.

## 레퍼런스 (공식 자료에서 확인한 것)

| 항목 | 앱·문서 | 사실 | 출처 |
| --- | --- | --- | --- |
| 들어가는 길 | Apple 피트니스 | 요약 탭 어워드 칸 → 더 보기 → 누르면 상세 | [아이폰 사용 설명서](https://support.apple.com/en-lamr/guide/iphone/iph4c34a8a95/16.0/ios) |
| 못 받은 배지 | Apple 피트니스 | 받는 중인 어워드도 함께 보인다. 생김새는 문서에 없다 | 같은 곳 |
| 묶음 | Apple Watch | 어워드를 묶음(월간 도전 등)으로 나눠 보인다 | [Apple Watch 사용 설명서](https://support.apple.com/guide/watch/apd9c3cfe913/watchos) |
| 순서·개수 | Strava | 받은 날 차례로 놓이고 프로필에는 최근 4개만 보인다 | [Strava 트로피](https://support.strava.com/en-us/articles/15402068-the-strava-trophy-case) |
| 단계·숨은 배지 | Duolingo | 여러 단계 업적, 개인 기록, 숨은 업적이 있다 | [Duolingo 업적 배지](https://blog.duolingo.com/achievement-badges/) |
| 투명 스티커 | Strava | 활동을 투명 스티커로 인스타그램 스토리에 공유한다 | [Strava 투명 스티커](https://support.strava.com/en-us/articles/17718841-how-do-i-share-my-strava-activity-to-instagram-stories-as-a-transparent-sticker) |
| 알림 | Apple HIG | 같은 일로 여러 번 끼어들지 않는다 | [HIG 알림](https://developer.apple.com/design/human-interface-guidelines/notifications) |
| 터치 영역 | Apple HIG | 44×44pt | [HIG 접근성](https://developer.apple.com/design/human-interface-guidelines/accessibility) |
| 모서리 | M3 토큰 | 카드 12, 대화상자 28, 큰 면 16 | androidx `ShapeTokens.kt`, `DialogTokens.kt` |
| 대화상자 | M3 | 안쪽 24, 넘치면 내용만 스크롤 | [M3 대화상자](https://m3.material.io/components/dialogs/guidelines) |

확인하지 못한 것이 있다. 격자 한 줄의 칸 수, 못 받은 배지를 흐리게 그리는지 잠금으로 그리는지, 상세의 메달 크기, 받는 순간을 대화상자로 띄우는지 토스트로 띄우는지, 공유 이미지 로고 크기는 공식 자료에서 찾지 못했다. 이 값들은 우리 디자인 시스템 규칙(간격 단계, 상자 여백, 기념일 카드)으로 정했다.

## 점검 결과

| 항목 | 지금 값 | 레퍼런스 | 판단 |
| --- | --- | --- | --- |
| 돌아보기 배지 카드 안쪽 | 왼쪽 16, 위 12, 높이 72 | `docs/design.md` 상자 여백(모서리 16 상자는 안쪽 20), 2026-11-04 사용자 지적(가장자리에 붙어 보임) | 고침. 안쪽 20, 높이 84, 배지와 화살표를 세로 가운데로(라이트·다크·태블릿·배지 없음) |
| 배지 카드 글자 | "모은 배지" `captionStrong` `textSecondary`, 숫자 `headline` | TDS 숫자 강조(값이 가장 큼), 강조 한두 곳 | 그대로 |
| 새 배지 점 | 6(카드)·8(모음) `accent` | DECISIONS 2026-12-13(점은 테마 색) | 고침. 카드의 점이 `danger`였던 것을 `accent`로 |
| 모음 격자 | 폰 3칸, 배지 88, 이름 `captionStrong`, 받은 날 `micro` | Apple 피트니스·Strava(칸 수는 확인 못 함), M3 터치 48 | 그대로. 태블릿은 632 칸에 5칸으로 새로 그림 |
| 묶음 간격 | 묶음 머리 위 16과 36이 섞임 | `docs/design.md` 설정 묶음 머리(위 24·아래 8)와 같은 꼴 | 고침. 위 36·아래 8로 맞춤("계절" 묶음이 16이었음) |
| 못 받은 배지 | 채도 0, 40%, 이름 `textSecondary` | Apple 피트니스(받는 중인 것도 보임) | 그대로 |
| 상세 단계 | 진행 막대와 "N일 남았어요"가 상자 밖 | 상자 하나에 한 묶음(상자 여백), 강조 한두 곳 | 고침. 막대를 빼고 남은 날을 상자 안 `caption` `textTertiary`로 |
| 상세 관련 배지 | 다듬는 중 한때 줄을 뺐음 | DECISIONS 2026-12-13(머리말 "관련 배지", 카드 밖 `label`, 위 24·아래 8) | 되살림. 같은 묶음의 다른 배지 일곱을 배지 44 네 칸 두 줄로, 자기 배지는 뺌 |
| 상세 꺾쇠 | 글자 "›" 20 Medium | `docs/design.md` 아이콘(한 벌) | 고침. `icon/chevD` 인스턴스로 |
| 상세 위 번짐 | 배지 색을 섞은 불투명 색 | 다크 모드(테마마다 톤을 따로 봄) | 고침. 배지 색 40% → 투명으로 바꿔 라이트·다크 모두 같은 값 |
| 받는 카드 | 기념일 카드 부품(폭 342, 모서리 28, 안쪽 24) | M3 대화상자 28·24, 스펙 016 기념일 카드 | 그대로 |
| 여러 배지 설명 | 셋은 "·", 일곱은 ", "로 이음 | 같은 꼴은 같은 문장부호 | 고침. "첫 일기 · 쌓인 일기 외 N개" |
| "+N" 글자 | `accent` | `docs/design.md` 색(글자에는 `accentText`) | 고침 |
| 저장 밖 토스트 | 배지 그림을 넣은 손으로 만든 토스트 | `docs/design.md` 토스트(한 줄, 앞 그림 없음), M3 스낵바 | 고침. 시스템 토스트(글과 동작) 인스턴스로 바꾸고 그림을 뺌 |
| 공유 화면 | 시안 A(카드)·B(스티커) 따로 | 스펙 016 공유 화면(배경 일곱, 비율 칩), 탭 한 줄 | 고침. 연속 기록 공유 화면 틀에 [카드 \| 스티커] 탭만 더함 |
| 공유 이미지 글자 | 글자가 그림만큼 크고 조건·날짜가 같은 색 | Apple HIG 글자 단계(주인공 하나, 나머지는 한 단계씩 조용히) | 고침(2026-12-13 사용자 지적). 이름 `headline`, 조건 `caption` `textSecondary`, 받은 날 `micro` `textTertiary` |
| 공유 이미지 앱 표시 | 아이콘 18, `caption` | 사용자 지적("더 작게") | 고침. 아이콘 10, 사이 3, `shareMark` 10/14. 연속 기록 공유 이미지도 같이(T059) |
| 받은 날 | 숫자만 쓴 짧은 날짜 | 사용자 결정 2026-12-13 | 고침. 운영체제 긴 날짜("2025년 12월 1일") |
| 모음 격자 받은 날 | 긴 날짜가 칸 폭의 76~94%(영어)를 채워 옆 칸과 붙음. 칸 사이 간격은 없음 | 사용자 지적 2026-12-14, 국립국어원 문장 부호(숫자 날짜는 마침표) | 고침. 격자만 운영체제 숫자 날짜("2026. 11. 14.", 칸 폭의 약 60%). 간격을 넓히면 칸이 좁아져 긴 언어 날짜가 잘려 고르지 않음 |
| 무료 공유 | 옛 프로토타입 시트 복제 | 스펙 016 보상형 광고 안내 시트 | 고침. 연속 기록 시트를 그대로 복제 |
| 배지 그림 | 방패 아래가 각짐, 겨울 그림 미정 | 사용자 지적(각진 아래) | 고침. 방패 일곱의 아래를 부드럽게, 겨울은 눈사람(공개 저작물) |
| 다크 | 같은 이름의 다크 변수, 부품 다크 변형 | `docs/design.md` 다크 | 그대로. 공유 미리보기는 테마를 따르지 않아 라이트 그대로 |
| 태블릿 | 레일 + 가운데 칸 | `docs/design.md` 넓은 화면, 헌법 VI | 그대로. 상세는 번짐을 칸 전체에, 받는 카드는 화면 가운데 |

## 다시 점검 (2026-12-13, 토스·당근·Material·Apple 대조)

사용자 지적 13가지를 받고 토스 TDS 모바일, 당근 SEED, Material 3, Apple HIG의 공식 문서와 공식 소스 저장소에 다시 대어 봤다. 숫자는 문서나 소스에서 확인한 것만 적었다.

| 항목 | 레퍼런스 | 사실 | 출처 |
| --- | --- | --- | --- |
| 새 소식 점 | 당근 SEED Notification Badge | 점 6px, 원, 테두리 없음(문서·CSS 모두). 글자 옆 간격 2px. 위치·크기는 바꾸지 않음 | [SEED](https://seed-design.io/components/notification-badge) · [CSS](https://github.com/daangn/seed-design/blob/dev/packages/css/recipes/notification-badge.css) |
| 새 소식 점 | Material 3 Badge | 점 6dp, 원, `Badge()`에 테두리 매개변수 없음 | [BadgeTokens.kt](https://github.com/androidx/androidx/blob/androidx-main/compose/material3/material3/src/commonMain/kotlin/androidx/compose/material3/tokens/BadgeTokens.kt) |
| 토스트 앞 그림 | 토스 TDS Toast | `leftAddon`에 아이콘이나 로띠, 기본 24×24. 버튼은 아래 토스트에만, 버튼이 있으면 5초 | [TDS Toast](https://tossmini-docs.toss.im/tds-mobile/components/toast/) |
| 토스트 개수 | 당근 SEED Snackbar, Material 3 | 한 번에 하나만 띄우고 나머지는 차례로 | [SEED Snackbar](https://seed-design.io/components/snackbar) · [SnackbarHostState](https://developer.android.com/reference/kotlin/androidx/compose/material3/SnackbarHostState) |
| 탭 | 당근 SEED Segmented Control | "탭은 탐색, 세그먼트는 조작". 2~4개 | [SEED](https://seed-design.io/components/segmented-control) |
| 투명 스티커 | Strava | 투명 스티커는 체크무늬 바탕으로 보이고, 저장해 인스타그램 스토리에 사진으로 붙임 | [Strava 지원](https://support.strava.com/en-us/articles/17718841) |
| 목록 중간 광고 | AdMob 정책·플레이북 | 콘텐츠와 분명히 구분, "광고" 표시 15px 이상, 흐름 안에 넣되 구분되게. 몇 칸마다 넣으라는 숫자는 없음 | [AdMob 정책](https://support.google.com/admob/answer/6329638) · [플레이북](https://admob.google.com/home/resources/native-ads-playbook/) |
| 어워드 돌려 보기 | Apple Watch 활동 | "드래그해서 어워드를 돌릴 수 있다". 뒷면 내용은 공식 자료에 없음 | [Apple 지원](https://support.apple.com/guide/watch/track-daily-activity-with-apple-watch-apd3bf6d85a6/watchos) |

확인하지 못한 것: TDS 배지·토스트의 높이와 모서리 숫자(문서에 없음), Apple 어워드 뒷면에 새기는 내용, AdMob 목록 광고 간격 숫자.

| 지적 | 고치기 전 | 고친 것 |
| --- | --- | --- |
| 1 점 둘레 흰 원 | 점 6에 흰 테두리 1.5 | 테두리 없앰(SEED·M3 모두 없음). 카드에서는 "모은 배지" 오른쪽 2 |
| 2 배지 없는 카드 | 오른쪽이 비어 있음 | 첫 일기 배지 48을 흐리게 |
| 3 모음 가로 스크롤 | 세로로만 내림(가로 스크롤 없음) | 묶음 머리 옆 받은 수 "3/8" `textTertiary` |
| 4 모음 광고 | 맨 아래 | 계절과 기록 묶음 사이(사용자 제안, 2026-12-13 확정) |
| 5 뒷면 | 받은 날만 적음, 그림 없음 | 같은 모양 금속 뒷면에 이름과 받은 날 새김 |
| 6 다 모았을 때 | 없음 | 61개 다 모음, 숨은 배지 14/14, 마지막 단계 세 상태 |
| 7 어색한 이름 | 밤 일기, 쌓인 날 등 | "밤에 쓴 일기" 등 아홉 개 바꿈, "1월 1일에만" |
| 8 토스트 그림·여럿 | 그림 없음, 여럿 없음 | 토스트 "배지" 변형(그림 28), 여럿은 하나에 "배지 N개를 받았어요" |
| 9 바탕 | 연속 기록과 같은 배경 일곱 고르기 | 배지마다 정해진 바탕, 고르기 없음 |
| 10 받았다는 말·날짜 굵기 | 말 없음, 날짜 `micro`(12 Medium) | "배지를 받았어요" 되살림, 날짜 `caption`(13 Regular) |
| 11 스티커 | 흰 카드 | 흰 테두리로 오린 배지와 흰 이름표 |
| 12 스티커 설명 | 두 줄 | 한 줄 "바탕이 투명해 사진 위에 붙일 수 있어요." |
| 13 공유 화면 | 미리보기 216, 배경·비율 고르기 | 미리보기 288×512, 탭과 [공유하기]만(비율도 뺌, 사용자 2026-12-13) |

사용자 2차 지적(같은 날)에서 더 고친 것: 안내 시트 설명, 모음 묶음을 실제 개수대로, 묶음 사이 36, 단계별 금속 그림, 뒷면 글자 `micro`, "+N"을 작은 꼬리표로, 공유 받은 날 `shareDate`, 스티커 앱 표시, 공유 앱 이름 `textSecondary`, 스티커 이름표 간격 12. 모음에 칩은 넣지 않았다: SEED·TDS 모두 칩은 고르기·거르기에 쓰고, 모음에는 고를 것이 없다.

검사: 배지 구역 규격 검사(글자·모서리·안쪽 여백·색 변수·테마 짝) 어긋남 0.

## 프로토타입과 견줌

2026-12-13. 최종 화면을 확정한 프로토타입(2026-12-13, `prototype.md`)과 나란히 견줬다. 범위는 S5-a~S5-e의 라이트·다크·태블릿과 상태 15장이다.

흐름은 그대로다. 저장 → 광고 → 카드 → 돌아보기·모음·상세, 저장 밖 토스트, 업데이트 안내, 공유 → 광고 안내 모두 프로토타입과 같은 순서이고 같은 곳으로 간다.

배치가 달라진 곳은 아래와 같다. 사용자에게 다시 확인받는다.

- 공유 화면을 연속 기록 공유 화면과 같은 틀로 합침(프로토타입 S1은 따로 만든 화면)
- 저장 밖 토스트에서 배지 그림을 뺌(시스템 토스트와 같은 꼴)
- 단계 배지 상세에서 진행 막대를 빼고 남은 날만 둠
- 방패 배지 일곱의 아래 모양을 부드럽게 바꿈

다시 점검에서 더 달라진 곳:

- 공유 화면은 연속 기록과 다른 틀이 됨: 탭, 큰 미리보기, [공유하기]만
- 토스트에 배지 그림을 다시 넣음(위 "그림을 뺌"을 되돌림)
- 배지 모음 광고가 맨 아래에서 묶음 사이로
- 상세에 뒷면, 모음·상세에 다 모았을 때 상태

결과: 프로토타입과 견줘 다시 확인받음. 2026-12-13 사용자 확정(광고 묶음 사이, 숨은 배지 힌트 포함), 개발로.
