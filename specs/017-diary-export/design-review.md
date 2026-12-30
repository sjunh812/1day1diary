# 디자인 점검: 일기 PDF·텍스트 내보내기

2026-12-08. Figma "화면" > "6 설정"의 "내보내기 (G7)"(라이트·다크·태블릿), "내보내기 상태"(텍스트 고름, 꾸미기 켬, 표지 시트, 일기 없음, 만드는 중, 저장 공간 부족, 공유 창, 한 편, 기간 직접 선택)와 디자인 시스템의 "쪽 견본"·"표지 견본". 규격 검사(`scripts/figma/audit.js`)는 표지 시트를 다시 그린 뒤 글자 스타일 없음 10곳이 나왔고, 글자 스타일을 이어 0이 됐다. 디자인 시스템의 라이트·다크 짝은 같은 날 모두 맞췄다(`docs/DECISIONS.md` 2026-12-08).

## 화면

| 항목 | 지금 값 | 레퍼런스 | 판단 |
| --- | --- | --- | --- |
| 들어가는 곳 | 여러 편은 설정 > 일기 > 내보내기, 한 편은 상세 더보기 > [파일로 내보내기] | Day One(iOS 한 편은 ··· > Export, 여러 편은 내보내기 창), Apple 저널(한 편은 More > Print, 여러 편은 오른쪽 위 More > Print) | 그대로 |
| 한 화면에 고를 것 | 형식 두 칸, 기간 칩 다섯, 책처럼 꾸미기 한 줄, 버튼 하나 | Daylio(기간·표 넣기만), Apple 저널(전체·기간만, 모양은 시스템 인쇄 창) | 그대로. 쪽 크기·글꼴 고르기는 두지 않음(Daylio·Apple 저널도 없음) |
| 기간 칩 | 이번 달·지난달·올해·전체·직접 선택 | Daylio(지난 7일·30일·지난주·지난달·전체), Apple 저널(전체·기간), Day One iOS(내보내기 창에서 기간) | 그대로. 일기는 달 단위로 묶어 보는 앱이라 달·해 단위 |
| 쓰는 순서 | 오래된 순 고정 | Journey(쪽 순서를 고름), Day One(작성일·수정일 정렬만) | 그대로. 책처럼 앞에서 뒤로 읽게(스펙 FR-002) |
| 미리보기 | 상자 350×278, 모서리 16, `sunken`, 안쪽 16·20, 왼쪽 위 "미리보기"(일기가 없으면 "예시") `captionStrong` `textSecondary`, 견본은 그 아래 12(2026-12-09: 360dp·큰 글자에서 표지와 겹쳐 내림) | 목록 보기·글꼴 미리보기 상자(같은 앱) | 그대로. "예시"는 칩보다 글자로(2026-12-08 사용자 결정) |
| "예시" 대비 | `sunken` 위 `textSecondary` 6.0:1(다크 10.1:1) | WCAG 본문 4.5:1 | 그대로 |
| 상단 바 제목 | 왼쪽으로 16.5 치우침(가운데 178.5) | 다른 화면 상단 바(백업·편의 기능, 가운데 195), HIG 가운데 제목 | 고침: 내보내기 폰 화면 20개(프로토타입·화면)를 가운데 195로. 같은 꼴을 전체에서 찾아 복원하기(B7 라이트·다크)·글꼴 전문(I2)도 고침(2026-12-08 사용자 지적). 코드는 상단 바 부품이 가운데에 둠 |
| 형식 두 칸 | 폭 171씩(태블릿 216), 높이 76, 안쪽 16, 제목·설명 사이 4, 모서리 16, 테두리 1(고르면 `accent` 2), 칸 사이 8 | SEED Select Box(모서리 12, 테두리 1·고르면 2, 안쪽 16~20, 제목 16/22·설명 13/18, 칸 사이 12) | 고침: 채우기로 두니 171·170으로 갈라져 두 칸을 같은 폭으로 고정. 모서리 16은 이 앱 카드 단계라 그대로 |
| 기간 칩 크기 | 높이 32, 좌우 12, 칩 사이 8, full, `label` 14/20, 터치 높이 48 | SEED Chip Small(높이 32, 글자까지 12, 14/19 Medium, full), M3 터치 48 | 그대로. `DiaryChip`이 이미 터치 높이 48 |
| 책처럼 꾸미기 줄 | 높이 76, 위아래 14·좌우 20, Plus 칩 34×18, 스위치 | 설정 스위치 줄(같은 앱), HIG 토글 | 그대로 |
| 아래 버튼 | 350×56, 모서리 16, 좌우 20, 아래 34(홈 표시줄) | TDS BottomCTA(56, 17, 모서리 16, 좌우·아래 20, 안전 영역이 있으면 그 값) | 그대로 |
| 일기 없음 | 버튼 꺼짐 + "이 기간에 쓴 일기가 없어요" | HIG(할 수 없는 일은 꺼 두고 까닭을 알림) | 그대로 |
| 만드는 중 | 0.5초 넘으면 띄우고 떴으면 0.5초 이상, 결과 배지 56, 제목 `title2`, 진행 막대 8(모서리 4), "일기 · 5 / 12편" 줄, [취소] | M3(200ms 안이면 표시 없이, 5초 넘으면 진행률), HIG(진행 정도가 보이게, 막연한 "로딩" 말 피함, 부작용 없으면 취소) | 그대로. 편 수로 진행 정도를 보이고, 취소하면 만들던 파일만 지워 잃는 것이 없음 |
| 저장 공간 부족 | 토스트 "저장 공간이 부족해요." 공간 부족만, 그 밖은 공통 실패 | `failure-copy-only-known-cause`(아는 원인만) | 그대로 |
| 공유 | 시스템 공유 창만, 앱 안 인쇄·저장 단추 없음 | HIG Activity views(공유 창에 있는 동작을 따로 만들지 않음), Android Sharesheet(`ACTION_SEND` + `EXTRA_STREAM`, MIME) | 그대로. 개발(T012)에서 PDF는 `application/pdf`, 텍스트는 `text/plain` |
| 표지 시트 | 떠 있는 시트 370, 모서리 28, 좌우 24, 표지 견본 108×153, 제목 칸, 그림 줄(칸 64, 80 간격, 고름 고리 74·모서리 17·`accent` 2), [완료] | `docs/design.md` 시트(P2 광고 제거 시트 규격), 테마 견본 고름 고리 | 고침: 상태 화면의 시트가 빠져 있어 다시 그림. 제목 칸은 프로토타입의 52·`reading` 17/28 대신 장소 칸과 같은 입력 칸(48, 모서리 12, `body` 15/22)으로 맞춤. 그림 칸은 표지 견본을 비율대로 줄여 그림이 보이게. 프로토타입 칸의 고른 테두리(안쪽 2)에 고름 고리를 겹쳐 두 겹이던 것을 고리 하나로, [사진 고르기]의 + 아이콘은 4씩 오른쪽 아래로 밀려 있어 가운데로(2026-12-08 사용자 지적) |
| 다크 | 같은 이름의 다크 변수, 부품 다크 변형 | `docs/design.md` 다크 | 그대로. 쪽·표지 견본은 종이라 다크에서도 흰 종이 |
| 태블릿 | 왼쪽 설정, 오른쪽 내보내기 480 | 설정 두 칸(같은 앱), 헌법 VI | 그대로 |

## PDF 쪽(인쇄 기준)

실제 PDF는 A4 세로(595×842pt), Letter 지역은 Letter(612×792pt)다(스펙 FR-003). 쪽 견본(120×170)은 비율만 같은 그림이고, 작은 미리보기에서 읽히게 글자를 실제보다 키워 그렸다. 그래서 PDF 값은 견본을 늘려 정하지 않고 인쇄 기준으로 따로 정한다. 견본의 간격 비율은 본문 3.6이 11pt가 되게 바꿨다(1단위 약 3pt).

| 항목 | 견본 값 | PDF 값 | 레퍼런스 | 판단 |
| --- | --- | --- | --- | --- |
| 쪽 크기 | 120×170 | A4 595×842pt, Letter 612×792pt | Day One(Letter, A4, 5.5×8.5in), Journey Cloud Print(A4, Letter, A3 등) | 그대로. 집에서 바로 인쇄할 수 있는 크기 |
| 여백 | 좌우 14 | 좌우·위 48pt(17mm), 아래 56pt(쪽 꼬리 자리) | PrintNinja 바깥 12.7~19.1mm, KDP 최소 6.4mm | 그대로. 묶어 인쇄하는 책이 아니라 안쪽 여백을 따로 두지 않음 |
| 기간 머리 | - | 18pt Bold, 아래 선 0.5pt 뒤 18pt | 제목은 본문의 1.5~2배 | 정함 |
| 날짜 | 6/8 | 15pt SemiBold / 20pt, 뒤 3pt(꾸민 PDF에서 기분 얼굴이 있으면 6pt, 견본 2, 2026-12-30) | 본문보다 크게, 머리보다 작게 | 정함 |
| 시각·기분·날씨·장소 줄 | 3.2/4.5 | 9pt / 13pt, 뒤 8pt | 본문보다 한 단계 작게 | 정함 |
| 본문 | 3.6/5.6 | 11pt / 17.6pt(160%) | Butterick 인쇄 본문 10~12pt·줄 간격 120~145%, PrintNinja 11pt가 흔함 | 정함. 줄 간격은 한글 획이 라틴 글자보다 빽빽해 앱 본문(17/28, 165%)에 가깝게 둠 |
| 한 줄 글자 수 | 본문 폭 92 | 499pt(176mm), 한글 약 45자 | Pixartprinting 한 줄 55~70자(라틴) | 그대로. 한글 한 자는 라틴 두 자쯤 폭이라 넉넉한 편 |
| 사진·목록·일기 사이 | 4 · 2.4 · 10 | 12pt · 7pt · 36pt | 견본 비율, 일기 사이는 본문 두 줄 남짓(2026-12-09 30→36) | 정함 |
| 쪽 꼬리 | 3/4.5 | 앱 아이콘 9.6pt + 앱 이름 8pt, 아래 가운데 | 쪽 머리·꼬리는 본문보다 작게 | 정함 |
| 표지 | 책등 음영은 미리보기에만 | PDF 표지는 평면 | 인쇄하면 음영이 줄로 찍힘 | 그대로(2026-12-08 사용자 결정) |
| 휴대폰에서 볼 때 | - | A4를 폭 390에 맞추면 약 0.66배라 본문이 7pt쯤으로 보임 | Day One·Apple 저널도 인쇄 크기 PDF | 그대로. 확대해 읽고, 휴대폰에서 바로 읽기는 텍스트와 글 공유가 맡음 |

고침: 처음에는 견본을 A5로 보고 PDF 값을 셌다. 스펙은 A4라 위처럼 다시 정하고, `docs/design.md`의 "A5 비율"을 "A판 비율(√2), 글자는 미리보기용으로 키움"으로 바꿨다.

확인하지 못한 것: Day One PDF의 사진 크기와 정렬, Journey 쪽 순서 값, Apple 저널의 종이 크기, TDS의 칩·선택 카드(문서에 없음). 한국 출판 기준 문서는 찾지 못했다.

## 완료 화면 (2026-12-08 덧붙임)

다 만들면 공유 창 대신 완료 화면을 띄우기로 바뀌어(사용자 지적, `docs/DECISIONS.md`) 새로 견줬다.

| 항목 | 지금 값 | 레퍼런스 | 판단 |
| --- | --- | --- | --- |
| 흐름 | 완료 화면 → [기기에 저장] 주 버튼, [공유하기] 둘째 버튼 | Day One Android(기기에 저장·공유 두 버튼, "Day One" 폴더), 삼성 노트(파일로 저장 + 폴더 고르기), Daylio(공유만) | 고침. 저장이 앞, 공유가 뒤 |
| 머리 | `DiaryResultHeader`(체크 배지, `title2`) | 백업·복원 완료 화면과 같은 부품, SEED Result Section | 그대로 |
| 파일 안내 | `DiaryNoteBox` 한 줄(파일 이름 · "N편", 저장하면 저장한 곳) | 백업 완료의 안내 상자 | 그대로. 저장 알림은 토스트 없이 이 줄만 바꿈(두 번 알리지 않음) |
| 버튼 | XL 두 개 세로, 사이 8(`x2`), 저장하면 주 버튼이 "저장했어요"로 막힘 | TDS BottomCTA Double, HIG 버튼(한 화면 주 버튼 하나) | 그대로 |
| 저장 자리 | Android 다운로드 › 1일1일기(권한 없음), iOS 파일 앱 › 나의 iPhone › 1일 1일기 | Android MediaStore Downloads, Apple `UIFileSharingEnabled` | 정함 |

- Android MediaStore: https://developer.android.com/training/data-storage/shared/media
- iOS 문서 폴더 공개: https://developer.apple.com/documentation/bundleresources/information-property-list/uifilesharingenabled

## 출처

- Day One 내보내기: https://dayoneapp.com/guides/tips-and-tutorials/exporting-entries/
- Daylio PDF 내보내기: https://daylio.net/faq/docs/daylio-faq/tutorials/pdf-export/
- Journey PDF·Cloud Print: https://support.journey.cloud/en/categories/import-export-publish/articles/export-journal-entries-to-pdf , https://support.journey.cloud/en/categories/import-export-publish/articles/cloud-print-to-pdf
- Apple 저널 인쇄·내보내기: https://support.apple.com/guide/iphone/print-and-export-entries-iph4cad323fe/ios
- M3 진행 표시: https://m3.material.io/components/progress-indicators/guidelines
- HIG 진행 표시·공유 창: https://developer.apple.com/design/human-interface-guidelines/progress-indicators , https://developer.apple.com/design/human-interface-guidelines/activity-views
- Android 공유: https://developer.android.com/training/sharing/send
- SEED Chip·Select Box: https://seed-design.io/components/chip , https://seed-design.io/components/select-box
- TDS BottomCTA: https://tossmini-docs.toss.im/tds-mobile/components/BottomCTA/Single/
- 인쇄 글자·여백: https://practicaltypography.com/point-size.html , https://printninja.com/design-a-novel/ , https://www.pixartprinting.co.uk/blog/typesetting-book-guide , https://kdp.amazon.com/en_US/help/topic/GVBQ3CMEQW3W2VL6

## 프로토타입과 견줌

2026-12-08. 최종 화면(내보내기 라이트·다크·태블릿과 상태 아홉, 상세 더보기 줄)을 확정한 프로토타입(2026-12-08)과 견줬다. 흐름과 배치는 같다. 바뀐 것은 형식 두 칸을 같은 폭으로 고정한 것, 표지 시트 제목 칸을 앱의 입력 칸 규격으로 맞춘 것, 그림 칸을 표지 견본 부품으로 바꾼 것이다. 모두 흐름이 아니라 규격이라 다시 확인받지 않고 개발로 간다. 바뀐 표지 시트는 사용자에게 캡처로 보인다.
