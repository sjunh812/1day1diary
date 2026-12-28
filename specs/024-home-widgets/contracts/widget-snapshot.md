# 위젯 요약 형식 (아이폰)

앱(Kotlin)이 쓰고 위젯 확장(Swift)이 읽는다. 한쪽만 바꾸면 위젯이 요약을 읽지 못해 "앱을 한 번 열어주세요"만 나온다. 꼴을 바꿀 때는 `WidgetSnapshot.kt`와 `Snapshot.swift`를 함께 고치고 `version`을 올린다. 확장에는 따로 돌리는 시험이 없어 실기기 시험 `WidgetFlow`로 확인한다.

```json
{
  "version": 1,
  "locked": false,
  "faces": "faces/<모양 값>",
  "faceSizes": [16, 23, 36, 44],
  "moods": [{ "id": "good", "label": "좋음" }, { "id": "laugh", "label": "웃음" }],
  "more": "더보기",
  "written": "오늘 하루를 기록했어요",
  "light": { "background": "#FFFFFF", "text": "#…", "secondary": "#…", "accent": "#…", "accentSoft": "#…", "empty": "#…", "ring": "#…",
    "moods": { "good": { "background": "#…", "content": "#1A1C20" } } },
  "dark": {},
  "days": [
    {
      "date": "2027-01-11",
      "today": { "kind": "before", "title": "오늘 하루는 어땠나요?", "date": "1월 11일 월요일", "question": "오늘 기분은 어땠나요?", "speech": "…" },
      "streak": {
        "headline": "4일째", "lit": false, "caption": "오늘 쓰면 5일째", "speech": "…",
        "days": [{ "label": "월", "state": "mood", "mood": "good" }, { "label": "오늘", "state": "today" }]
      },
      "month": {
        "title": "1월", "shortTitle": "1월", "count": "21편", "top": { "mood": "good", "name": "좋음", "count": "6편" },
        "weekdays": ["일", "월"], "leading": 5, "days": [], "speech": "…"
      },
      "memory": { "kind": "entry", "title": "1년 전 오늘", "date": "2026년 1월 11일", "shortDate": "1월 11일", "entry": "…", "mood": "good", "text": "…", "photo": "photos/….jpg", "speech": "…" }
    }
  ],
  "sample": {}
}
```

- `today`의 `kind`가 `written`이면 `title`, `date`, `shortDate`, `sentence`(기분 문장), `mood`, `days`(최근 7일)가 온다.
- `memory`의 `kind`는 `entry`(일기 있음), `hidden`(앱 잠금), `none`(어느 해에도 일기 없음)이다. 뒤의 둘은 안내 글 `note`를 담는다.
- `month`의 `note`는 이번 달 첫 일기 전의 안내 글이다. 이때 `count`가 없다.
- `written`은 기기가 잠겨 오늘 기분을 가릴 때 쓰는 제목이다.
- `sample`은 위젯을 고르는 화면에 보일 견본 하루다. 내 일기를 넣지 않는다.
- `moods`는 고르는 순서대로 15개다(견본은 둘만 적음). 다섯 개씩 끊어 보여준다. 앱 잠금 때도 같다.
- `days`는 만든 날의 하루 전부터 32개다. 시간대가 바뀌어 날짜가 되돌아가도 보일 칸이 있다. 위젯은 오늘 날짜와 같은 칸을 고른다. 없으면 "앱을 한 번 열어주세요"를 그린다.
- `version`이 아는 값과 다르거나 읽지 못해도 같은 안내를 그린다.
- `state`: `empty`, `today`, `mood`, `written`(기분 없이 쓴 날, 앱 잠금 때 쓴 날).
- `locked`가 참이면 `mood`, `top`, `entry`, `photo`, 글이 없다.
- "앱을 한 번 열어주세요"와 위젯 이름, 설명은 요약이 없을 때도 필요해 확장의 언어 파일에 둔다.

# 위젯이 앱을 여는 요청

| 누른 곳 | 요청 | 앱이 하는 일 |
| --- | --- | --- |
| 오늘(중)의 기분 | 오늘, 기분 | 오늘 일기가 있으면 상세, 없으면 기분이 담긴 쓰기. 쓰기 화면이 열려 있으면 그 화면으로 돌아가고, 아직 아무것도 안 쓴 오늘 새 글일 때만 누른 기분을 담는다 |
| 오늘(중)의 [더보기] | 없음 | 앱을 열지 않는다. 위젯이 다음 다섯 개를 그린다 |
| 오늘, 연속 기록, 지난 일기가 없는 지난 오늘 | 오늘 | 오늘 일기가 있으면 상세, 없으면 쓰기 |
| 지난 오늘 | 일기 id | 그 일기 상세. 지웠으면 홈 |
| 이번 달 | 캘린더 | 캘린더 탭의 이번 달 |
| "앱을 한 번 열어주세요" | 없음 | 앱 첫 화면 |

- 안드로이드는 `MainActivity`를 이름으로 가리킨 인텐트, 아이폰은 `diary-widget://` 주소다. 요청마다 위젯 종류와 크기를 함께 넘겨 통계에만 쓴다.
- 모르는 요청이나 모르는 기분이 오면 앱만 연다.
- 다른 화면을 열 때는 앱 위에 떠 있던 시트와 첫 광고 안내를 먼저 닫는다. 새로 열린 화면을 가리거나 쓰기 화면 위에 광고가 뜨면 안 된다. 닫지 않은 기념일·배지 카드는 홈에서, 답하지 않은 광고 안내는 다음 저장에 다시 뜬다. 쓰기 알림도 같다.
- 앱 잠금 때는 지난 오늘에 일기 id가 없다. 요청은 "지난 오늘"로 보내고, 잠금을 푼 뒤 앱이 찾아 연다.
