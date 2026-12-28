# App Store 피처링 요청: 홈 화면 위젯

상태: 2026-12-28에 제출했다. 아래는 제출한 내용 그대로다. 유형과 관련 앱 말고는 제출한 뒤에도 고칠 수 있다.

위젯은 2026-12-29에 개발을 마쳤고 아직 출시 전이다. `docs/widget-plan.md`의 "정한 것"이 바뀌면 제출한 글도 고친다. 특히 아래 넷이 바뀌면 App Store Connect에서 반드시 고친다.

- 게시일 2027-01-11
- 첫 버전에 넣는 위젯 네 가지
- 네 가지 모두 무료
- 앱 잠금을 켜면 기분, 글, 사진 가리기

**App Store Connect에서 고칠 것(아직 안 고침, 사용자 확인 뒤):**

- 배포를 두 번에 나누기로 했다(2026-12-28). 홈 화면 위젯은 2027-01-04, 아이폰 잠금 화면 위젯과 제어 센터는 2027-01-11이다. 게시일 2027-01-11을 두려면 글에 2차 배포 내용을 넣고, 홈 화면 위젯만 말하려면 게시일을 2027-01-04로 바꾼다.
- "A photo or a few lines from a year ago."도 사실과 조금 다르다. 1년 전만이 아니라 가장 가까운 해의 오늘 쓴 일기를 보여준다(2026-12-28). "from this day in a past year"로 바꾼다.
- "도움이 될 내용"의 마지막 "send nothing anywhere"는 사실과 다르게 된다. 위젯의 종류와 크기를 통계로 세기로 했다(2026-12-28). "never send your diary anywhere"로 바꾼다.

## 칸에 넣을 값

| 칸 | 값 |
| --- | --- |
| 유형 | App Enhancements |
| 게시일 | 2027-01-11 |
| 플랫폼 | iOS (iPhone), iOS (iPad) |
| 나라·현지화 | 양식이 고른 그대로 |
| 일부 나라 먼저 출시, 새 앱 내 이벤트, 사전 주문 | 모두 No |
| 추가 자료 | `https://apps.apple.com/app/id6835116731`. 피처링 자료 그림은 공개 주소가 생기면 더한다 |

Apple 도움말은 [최소 2주 전](https://developer.apple.com/help/app-store-connect/manage-featuring-nominations/nominate-your-app-for-featuring/)에 내라고 하고, 제출 양식은 3주 전을 권한다. 이번에는 딱 2주 전에 냈다. Apple은 선정했을 때만 연락한다.

## 이름 (60자까지)

```text
Widgets that become the mood of your day
```

뜻: 그날의 기분이 되는 위젯

## 설명 (1,000자까지)

```text
Your Home Screen asks how your day was. Tap a face, and your diary is open.

1Day1Diary is getting its first Home Screen widgets.

TODAY
Five faces, one tap. A new entry opens with that mood already chosen. When you finish writing, the small widget takes on the color and expression of your day.

THIS MONTH
A calendar filled with the faces of your days.

ON THIS DAY
A photo or a few lines from a year ago.

STREAK
How many days in a row you have written. A missed day is simply left blank. No warnings, no guilt.

Private by design. Turn on app lock and the widgets hide moods, words and photos. There is no account to create, and diaries stay on the device and in the user's own backup.

All four widgets are free and carry no ads. They are designed for light, dark, tinted and clear Home Screens on iPhone and iPad, in 9 languages.
```

뜻: 홈 화면이 오늘 하루가 어땠는지 물어요. 얼굴을 누르면 일기장이 열려요. 1일 1일기에 첫 홈 화면 위젯이 생겨요. "오늘"은 얼굴 다섯 개 가운데 하나를 누르면 그 기분이 담긴 새 일기가 열려요. 다 쓰면 작은 위젯이 그날의 색과 표정으로 바뀌어요. "이번 달"은 하루하루의 얼굴로 채운 달력이에요. "지난 오늘"은 1년 전 사진이나 글 몇 줄을 보여줘요. "연속 기록"은 며칠째 썼는지 보여줘요. 빠진 날은 비워둘 뿐 경고하거나 탓하지 않아요. 앱 잠금을 켜면 위젯에서 기분, 글, 사진을 가려요. 계정을 만들 필요가 없고, 일기는 기기와 사용자 본인의 백업에만 있어요. 네 가지 모두 무료이고 광고가 없어요. 아이폰과 아이패드의 라이트, 다크, 색조, 투명 홈 화면에 맞춰 디자인했고 9개 언어로 쓸 수 있어요.

## 도움이 될 내용 (500자까지)

```text
1Day1Diary is made by one developer in Korea. It was rebuilt from scratch and came to the App Store in 2026.

January is when many people start a diary. Keeping it going is the hard part, so these widgets make day two as easy as day one.

They are built with SwiftUI and WidgetKit, read only a small on-device summary, and send nothing anywhere.
```

뜻: 1일 1일기는 한국의 개발자 한 명이 만들어요. 처음부터 다시 만들어 2026년에 App Store에 냈어요. 1월은 많은 사람이 일기를 시작하는 때예요. 어려운 것은 계속 쓰는 일이라, 둘째 날도 첫날만큼 쉽게 쓰도록 위젯을 만들었어요. SwiftUI와 WidgetKit으로 만들고, 기기 안의 작은 요약만 읽고, 어디로도 보내지 않아요.

## 왜 이렇게 썼나

Apple이 밝힌 [선정 기준](https://developer.apple.com/app-store/getting-featured/)에 맞춰 골랐다.

| 기준 | 글에서 보여준 것 |
| --- | --- |
| 사용자 경험 | 홈 화면에서 기분을 골라 바로 쓰기 시작 |
| 디자인 | 쓰고 나면 그날의 색과 표정으로 바뀌는 위젯 |
| 독창성 | 재촉하지 않는 연속 기록, 잠그면 가려지는 위젯 |
| 현지화 | 9개 언어 |
| 때 | 새해에 일기를 시작하는 사람 |

"가장 좋은", "처음"처럼 증명할 수 없는 말은 쓰지 않았다. 접근성은 큰 글자와 VoiceOver를 실제로 시험한 뒤에 한 줄 더한다.

## 피처링 자료 그림

Figma "프로토타입 · 시안" 페이지의 "시안 · 피처링 자료 · 위젯"에 1920×1080 두 장이 있다. 첫 장은 쓰기 전과 쓴 뒤 홈 화면, 둘째 장은 기분 여섯 가지와 원칙 세 가지다. 위젯을 만들면 실제 화면으로 바꾼다.
