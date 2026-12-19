# 처음 소개 로띠 · 기능별 장면

구성은 [장면 기획](scene-plan.md)에서 정했다. 각 장은 독립적으로 시작하고 사용자가 넘길 때까지 마지막 그림을 유지한다. 좌표는 288×208, 시간은 초당 30프레임이다. 기분은 동그란 얼굴로만 표현한다. 색은 기존 앱의 자리표시자를 쓴다.

| 장면과 파일 | 첫 화면 | 동작과 마무리 | 재생 시간 |
|---|---|---|---|
| 신규 1 [기분 일기](../../shared/feature/welcome/src/commonMain/composeResources/files/onboarding_journal.json) | 동그란 기분 네 가지 | 26~33프레임에 노란 눈웃음이 살짝 눌린다. 33~67프레임에 같은 그림이 곡선을 그리며 펼친 일기장 오른쪽 페이지에 내려앉는다. 74~91프레임에 표정 옆에 저장 표시가 그려진다. | 3.70초 |
| 신규 2·이전 2 [여러 사진](../../shared/feature/welcome/src/commonMain/composeResources/files/onboarding_album.json) | 가로로 이어지는 사진첩. 양쪽 끝에는 다음 사진 일부가 보인다 | 배와 나무 사진을 고른 뒤 31~49프레임에 한 칸 밀어 노을 사진도 고른다. 68~93프레임에 선택한 사진들이 부채꼴로 포개진다. | 3.67초 |
| 신규 3 [기분 달력](../../shared/feature/welcome/src/commonMain/composeResources/files/onboarding_month.json) | 고리 두 개와 일곱 열, 다섯 주가 보이는 달력 | 6프레임부터 기분을 고른 날짜에만 표정이 들어온다. 빈 날과 표정이 섞인 채 한 달 전체가 남는다. | 3.53초 |
| 신규 4·이전 1 [사진 백업](../../shared/feature/welcome/src/commonMain/composeResources/files/onboarding_backup.json) | 기분, 사진, 본문 순으로 배치한 휴대폰과 구름 | 글과 사진 사본이 호를 그리며 날아간다. 원본은 남기고 백업 완료 표시는 생략한다. | 3.20초 |
| 이전 3 [날씨와 장소](../../shared/feature/welcome/src/commonMain/composeResources/files/onboarding_weather.json) | 해와 구름, 위치 핀과 두 입력칸 | 구름은 밝은 화면에서 흰색, 다크 모드에서 밝은 회청색으로 채운다. 날씨가 먼저 들어가고 40프레임부터 위치 핀이 아래 칸으로 이동한다. 두 칸이 차례로 채워진다. 실제 위치는 읽지 않는다. | 3.30초 |
| 이전 4 [기분별 일기](../../shared/feature/welcome/src/commonMain/composeResources/files/onboarding_insight.json) | 기분별 막대그래프 | 가운데 웃는 표정이 선택되면 나머지 막대가 옅어진다. 48~68프레임에 그래프가 왼쪽으로 이동하며 오른쪽에 웃는 날의 일기만 나타난다. | 3.63초 |
| 이전 5 [휴지통](../../shared/feature/welcome/src/commonMain/composeResources/files/onboarding_trash.json) | 작은 일기와 휴지통 | 뚜껑이 열리며 일기가 들어간다. 53프레임부터 원래 자리로 돌아온다. | 3.47초 |
| 넓은 창 마지막 [두 칸 보기](../../shared/feature/welcome/src/commonMain/composeResources/files/onboarding_tablet.json) | 세로로 긴 기기와 목록 | 9~39프레임에 폭이 넓어진다. 오른쪽에 기분(35프레임), 노을 사진(42프레임), 본문(49프레임)이 차례로 7씩 올라오며 나타난다. 68프레임에 멈춘다. | 3.33초 |

## 검토 기준

- 문구를 가리고 첫 그림과 마지막 그림을 각각 비교한다. 사진은 한도를 암시하는 숫자나 고정된 칸을 넣지 않는다.
- 실제 사용자 데이터, 글자, 외부 이미지 없이 벡터만 사용한다. 마지막 프레임만 보여도 장면을 구별할 수 있어야 한다.
- 재생 중에도 이동할 수 있다. 화면을 빠르게 넘기거나 그림이 손상돼도 탐색이 막히지 않아야 한다. 앱에서 추가로 확인할 항목은 [점검 순서](quickstart.md)에 둔다.

## 색과 움직임 점검

- 달력의 예시 18일은 살구 7일, 노랑 5일, 민트 3일, 하늘 3일이다. 눈웃음에는 앱의 웃음 색을 쓴다. 그래프에서 고른 막대와 해당 목록에도 같은 색을 쓴다. 첫 장은 달력과 같은 노란 눈웃음으로 고르는 순간부터 저장까지 연결한다.
- 백업은 양쪽에 여백을 남기고 사진이 닿을 때 구름을 4%만 키운다. 휴지통 뚜껑과 일기가 다른 속도로 움직이며 확인 표시는 일기가 돌아온 다음 나타난다.
- 태블릿 사진은 가로형으로 따로 그렸다. 화면이 넓어지는 중에도 해는 둥글게 유지한다.
