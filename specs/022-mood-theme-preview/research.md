# 선택 흐름을 정한 근거
2026-12-22 확인

- [토스 TDS](https://tossmini-docs.toss.im/tds-mobile/components/bottom-sheet/)와 [당근 SEED](https://seed-design.io/components/bottom-sheet)는 제목, 닫기, 하단 행동을 나눠 둔다. 테마 이름과 닫기를 한 줄에 두고 적용할 때만 아래에 적용 버튼을 둔다.
- [Apple HIG](https://developer.apple.com/design/human-interface-guidelines/sheets)와 [Material 3](https://developer.android.com/develop/ui/compose/components/bottom-sheets)를 참고해 한 번에 시트 하나만 열고 닫으면 목록으로 돌아간다. 구매 화면을 열기 전에 시트를 닫는다.
- [Daylio](https://daylio.net/faq/docs/daylio-faq/tutorials/create-and-manage-moods/)는 기분을 묶음으로 관리한다. 여기서는 기분 종류가 그대로임을 알 수 있도록 쓰기 화면 순서를 유지한다. 배민과 국내 일기 앱에서 같은 테마 선택 흐름을 설명한 공식 자료는 확인하지 못했다.
- 목록에서 펼치면 다음 줄이 밀리고 둘러보는 동안 설정이 바뀐다. 시트를 쓰면 한 번 더 눌러야 하지만 저장 전에 비교할 수 있다. 기존 Plus 시트처럼 그림 칸은 44, 칸 사이는 12로 둔다. 닫기 영역과 첫 줄 사이는 기분 고르기 시트와 같은 10으로 맞춘다.
- SettingsEntries.kt는 결제 화면에 혜택 종류만 넘긴다. 스펙 013 US3의 구매 후 자동 적용 설명은 현재 동작과 다르다. 구매 자체로 선택을 바꾸지 않는다.
