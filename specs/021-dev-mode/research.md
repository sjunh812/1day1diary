# 개발자 도구를 찾는 흐름

- [Expo DevMenu](https://docs.expo.dev/versions/latest/sdk/dev-menu/)는 자주 쓰는 동작을 메뉴에 등록한다. 온보딩을 첫 줄에 둔다.
- [Hyperion Android](https://github.com/willowtreeapps/Hyperion-Android)는 검사 기능을 도구별로 분리한다. 상태를 바꾸는 기능과 화면만 보는 기능을 나눈다.
- [토스 ListRow](https://tossmini-docs.toss.im/tds-react-native/components/list-row/)와 [당근 SEED List](https://v3.seed-design.io/components/list)처럼 이름과 현재 값을 한 줄에서 확인하고 제목으로 묶는다. 배민의 개발자 메뉴 구성은 공개 자료에서 확인하지 못했다.
- [Apple 목록](https://developer.apple.com/design/human-interface-guidelines/lists-and-tables), [Material 3 ListItem](https://developer.android.com/reference/kotlin/androidx/compose/material3/ListItem.composable)을 참고해 앱의 설정 행 높이 56, 좌우 여백 20을 유지한다.
- [Compose 미리보기](https://developer.android.com/reference/kotlin/androidx/compose/ui/tooling/preview/PreviewFontScale)처럼 조건을 바꿔 같은 화면을 확인한다. 넓은 화면 소개를 휴대폰에서 고르면 장 구성만 바뀐다. 실제 두 칸 배치는 넓은 창에서 확인한다.
