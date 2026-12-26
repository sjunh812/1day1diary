# 계약: 백업 매니페스트의 배지 필드

`specs/003-backup-v2/contracts/backup-format.md`에 더하는 선택 필드다. `formatVersion`은 그대로다.

```json
{
  "badges": {
    "earned": [
      { "id": "daily_streak", "tier": 3, "earnedAt": ["2026-01-07", "2026-01-30", "2026-04-09"] },
      { "id": "first_entry", "tier": 1, "earnedAt": ["2025-12-01"] }
    ],
    "progress": {
      "searchOpenDays": 4,
      "themeColorsUsed": ["lavender", "rose"],
      "editSaves": 7,
      "abroad": false
    }
  }
}
```

- 없으면 배지 없는 옛 백업이다. 복원 뒤 일기로 다시 센다.
- 옛 앱은 `ignoreUnknownKeys`로 이 필드를 건너뛰고 일기·사진을 복원한다.
- 합치기: `earned`는 id로 합집합, 단계는 높은 쪽, 단계별 날짜는 이른 쪽. `progress`는 집합 합집합, 횟수는 큰 쪽, `abroad`는 둘 중 하나라도 참.
- `fresh`, `noticed`, `retroDone`, `pastPending`은 기기 것이라 넣지 않는다. 복원으로 새로 생긴 배지는 카드·토스트 없이 새 배지 점만 붙는다.
- 일기 내용, 장소, 나라 코드, 좌표는 넣지 않는다.
