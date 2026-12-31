# 조사와 결정: 홈 화면 위젯

조사일 2026-12-28. 다른 앱 조사는 [docs/widget-plan.md](../../docs/widget-plan.md)에 있고, 여기에는 만드는 방법만 적는다.

## R1 계산은 공유 코드 한 곳에서 한다

- **결정**: 위젯에 보일 숫자, 문구, 날짜, 기분을 공유 Kotlin에서 날짜별로 모두 정한다. Glance와 SwiftUI는 받은 값을 그리기만 한다.
- **까닭**: 앱을 열지 않으면 일기가 늘지 않으므로 앞으로 30일의 모습을 미리 정할 수 있다. 연속 일수와 달력을 Swift로 한 번 더 짜면 앱과 숫자가 어긋날 수 있다(SC-006). 복수형과 날짜 형식도 앱의 문자열 리소스와 `DiaryDateFormat`을 그대로 쓴다.
- **다른 안**: 날짜와 기분만 넘기고 플랫폼마다 계산하기. 파일은 작지만 규칙이 세 벌이 된다.

## R2 안드로이드는 그릴 때 만들고, 아이폰은 요약 파일을 둔다

- **결정**: 안드로이드 위젯은 앱과 같은 프로세스에서 돌아 저장소를 바로 읽는다. 파일을 남기지 않는다. 아이폰 위젯은 다른 프로세스라 앱이 App Group 폴더에 JSON, 작은 사진, 얼굴 그림을 쓴다.
- **까닭**: 일기 글의 사본이 적을수록 좋다. 일기 DB를 App Group으로 옮기면 헌법 I의 위험을 새로 만들고, 위젯이 DB를 함께 열면 잠금 충돌도 생긴다.
- **다른 안**: 두 쪽 모두 파일. 구조는 같아지지만 안드로이드에 필요 없는 사본이 생긴다.

## R3 기분 얼굴

- **결정**: 공유 코드가 얼굴을 비트맵으로 그린다. 기본 테마는 `DiaryMoodFace`의 경로를, 나머지는 지금 쓰는 webp 그림을 읽어 색을 입힌다. 고른 테마의 15종을 라이트와 다크로 한 벌씩 만든다. 아이폰은 색조·투명 모드용 선 얼굴을 한 벌 더 만든다.
- **까닭**: Glance는 `ImageVector`를 그리지 못하고 SwiftUI는 공유 그림을 쓰지 못한다(`specs/013-mood-themes/research.md` 9절). 테마 9벌과 클레이 조합을 앱마다 따로 담으면 용량이 늘고 앱과 어긋난다.
- **확인할 것**: 화면 없이 `CanvasDrawScope`로 그린 결과가 `MoodFace`와 같은지 그림 시험으로 견준다.
- **메모리**: 아이폰 위젯은 쓸 수 있는 메모리가 작다. 쓰는 크기(16·23·36·44)로 따로 그리고 큰 표정만 468px로 만든다. 큰 그림을 줄이면 선이 얇아진다.

## R4 안드로이드 라이브러리

- **결정**: Jetpack Glance 1.2.0(`glance-appwidget`). 정식판이고 minSdk가 23이라 우리 앱의 24에서 쓸 수 있다(배포 묶음의 매니페스트로 확인).
- **크기**: `SizeMode.Exact`로 받은 칸 크기에서 바로 배치를 정한다. 홈 화면마다 칸 높이가 158에서 220까지 달라 정해 둔 크기 두세 개로는 간격이 벌어지거나 잘렸다. 그림은 `provideContent` 앞에서 한 번만 읽는다.
- **[더보기]**: 넘긴 자리는 Glance 위젯마다의 상태에 날짜와 함께 두고 `ActionCallback`으로 바꾼다. 클래스를 이름으로 만들어 쓰므로 인자 없는 생성자를 두고 R8이 지우지 않게 한다. 옆으로 미는 움직임은 `ViewFlipper`로 해보고, 홈 화면 앱마다 어색하면 바로 바꾼다. 양옆은 카드 바탕색 그라데이션 그림을 위에 얹어 푼다. 위젯은 [위아래 스크롤만](https://developer.android.com/develop/ui/views/appwidgets/collections) 된다.
- **크기 고르기**: 추가 창을 띄우는 [`requestPinAppWidget`](https://developer.android.com/reference/android/appwidget/AppWidgetManager#requestPinAppWidget(android.content.ComponentName,%20android.os.Bundle,%20android.app.PendingIntent))에는 크기를 넘길 수 없다. 그래서 크기마다 따로 등록한다. 토스, 카카오페이, X, 파파고도 크기마다 위젯을 따로 등록해 둔다(설치된 앱의 위젯 목록에서 확인). 이름이 바뀌면 놓은 위젯이 사라지므로 처음 만든 수신기 네 개의 이름은 그대로 4×2로 쓴다.
- **R8**: Glance는 놓인 위젯을 클래스 이름으로 찾는다. R8이 네 위젯 클래스를 하나로 합치면 앱을 다시 열 때 모두 "오늘"로 바뀐다. `proguard-rules.pro`에서 위젯 클래스를 남긴다. 디버그 빌드에서는 나오지 않아 위젯은 릴리스 빌드로도 확인한다.
- **비트맵 한도**: 한 번에 넘기는 그림이 화면 크기에 따른 한도를 넘으면 위젯이 그려지지 않는다. 사진은 원본을 긴 변 1,280px로 읽어 위젯 칸 크기로 자른 것만 넘기고, 얼굴은 같은 그림을 나눠 쓴다.
- **미리보기**: 안드로이드 15부터는 `providePreview`, 그 아래는 언어별 그림 파일(`scripts/widget/previews.sh`가 실제 위젯을 그려 만든다). 둘 다 견본만 쓴다(FR-032). 운영체제는 칸 크기를 미리 알려주지 않고, 넘겨둔 견본 가운데 칸에 들어가는 가장 가까운 것을 고른다. 실제 칸은 갤럭시 S25가 146×170·304×165dp, 큰 폰의 4×4가 약 367×423dp라 견본보다 넓거나 길 수 있다. 그래서 달력처럼 폭이 정해진 내용은 위의 글과 한 폭으로 묶어 가운데에 놓고, 사진은 칸 높이를 채운다. `WidgetPreviewFitTest`가 여러 칸 크기로 그려 확인한다.
- **잠금 화면 빼기**: `xml-v36` 폴더의 위젯 정보에 `not_keyguard`를 더한다([Google FAQ](https://android-developers.googleblog.com/2025/03/widgets-on-lock-screen-faq.html)).
- 작업 관리자는 지금처럼 처음 쓸 때 연다(`DiaryApplication`의 `Configuration.Provider`). Glance가 이 설정으로 잘 도는지 가장 먼저 본다.

## R5 아이폰

- **결정**: WidgetKit 확장 타깃 `DiaryWidgets`. 배포 대상은 앱과 같은 iOS 17. `Shared` 프레임워크는 붙이지 않고 JSON만 읽는다.
- **타임라인**: 자정마다 한 칸씩 7일을 만들고, 다음 자정에 요약 파일을 다시 읽어 새로 만든다. 미리 만든 자정은 만들 때의 시간대 기준이라, 앱이 꺼진 동안 시간대가 바뀌어도 하루 안에 맞춘다. 앱이 떠 있으면 바로 다시 그린다. 앱이 앞에 있을 때 다시 그리는 것은 하루 한도에 들지 않는다([Apple](https://developer.apple.com/documentation/widgetkit/keeping-a-widget-up-to-date)).
- **잠긴 기기**: 기분, 글, 사진에 `privacySensitive()`를 붙인다. 잠긴 기기에서 보일지는 사용자가 정한다([Apple](https://developer.apple.com/documentation/widgetkit/creating-a-widget-extension)).
- **권하지 않는 자리**: `disfavoredLocations`로 스탠바이, 아이폰 위젯을 보여주는 Mac, 카플레이(iOS 26부터)를 추천에서 뺀다. 사용자가 놓을 수는 있어서 바탕이 빠진 자리에서도 글과 표정이 보이게 그린다([Apple](https://developer.apple.com/documentation/swiftui/widgetconfiguration/disfavoredlocations(_:for:))).
- **누르기**: 소는 위젯 전체가 한 곳(`widgetURL`), 중과 대는 `Link`. 주소는 앱만 아는 꼴이고 앱에 URL 스킴으로 등록하지 않아 다른 앱이 열 수 없다. 구글 로그인 주소를 받는 `onOpenURL`에서 먼저 가른다.

- **[더보기]**: `Button(intent:)`로 App Group의 넘긴 자리(날짜와 함께)를 바꾼다. 누르면 [타임라인을 꼭 다시 읽는다](https://developer.apple.com/documentation/widgetkit/adding-interactivity-to-widgets-and-live-activities). 움직임은 [`push(from:)`](https://developer.apple.com/documentation/widgetkit/animating-data-updates-in-widgets-and-live-activities)이다. 양옆은 `mask`로 풀어 투명 모드에서도 자국이 남지 않게 한다. [스크롤 목록은 지원하지 않는다](https://developer.apple.com/documentation/widgetkit/creating-a-widget-extension). 빠르게 연달아 누르면 앱이 열린다는 [개발자 포럼 글](https://developer.apple.com/forums/thread/739243)이 있어 실기기에서 본다.

## R6 언제 다시 만드나

- **결정**: 앱 범위의 `WidgetUpdater`가 일기 표, 기분 테마와 테마 색, 확정된 요금제, 앱 잠금, 오늘(`Today`)을 함께 지켜본다. 바뀌면 0.3초 모았다가 한 번 만든다.
- **까닭**: 저장, 휴지통, 복원, 되돌리기가 모두 일기 표를 바꾸므로 화면마다 부르지 않아도 빠지는 곳이 없다.
- **자정**: 안드로이드는 지금 알림과 같은 방식으로 다음 자정에 깨운다. 정확한 알람 권한은 쓰지 않는다. 부팅, 앱 업데이트, 시각·시간대가 바뀔 때도 다시 건다. 아이폰은 타임라인이 맡는다.
- **요금제를 모를 때**: 재설치 직후처럼 요금제가 확정되지 않았으면 앱 화면과 같은 규칙으로 보이는 테마를 정한다.
- **이전 전**: `LegacyMigration.needsMigration()`이 참이면 일기 DB를 열지 않고 "앱을 한 번 열어주세요"를 그린다.

## R7 누르면 갈 곳

- **결정**: `AppLaunch`가 참·거짓 대신 요청 하나(`LaunchRequest`)를 담는다. 쓰기, 오늘, 일기 하나, 캘린더 네 가지다. "오늘"은 누른 순간 일기가 있는지 다시 보고 상세나 쓰기를 고른다.
- **까닭**: 위젯이 늦게 바뀌었어도 틀린 곳을 열지 않는다. 지운 일기를 누르면 홈으로 간다.
- **담긴 기분**: `WriteKey`와 `WriteTarget.New`에 기분을 더한다. 담긴 기분은 자동 입력과 같이 다루어, 손대지 않고 나가면 초안으로 남기지 않는다(FR-012a).

## R8 통계

- **결정**: 고정 표에 이벤트 둘을 더한다. `widget_placed`(`widget`, `size`)는 앱을 열 때 지난번에 없던 종류와 크기가 있으면 한 번, `widget_opened`(`widget`, `size`)는 위젯으로 앱을 열 때마다 보낸다.
- 화면 키 `WidgetSettingsKey`와 안내 id `widgets`도 표에 더한다.
- 지운 것은 세지 않는다. 사용자가 종류와 크기만 세기로 정했다(2026-12-28).

## R9 iOS 배포

- **결정**: `project.yml`에 타깃, 앱과 확장의 App Group 엔타이틀먼트를 더한다. 1차는 지금처럼 Mac의 Xcode 자동 서명으로 아카이브해 올린다.
- CI의 iOS 서명 값은 아직 넣지 않아 이 경로는 한 번도 돌지 않았다(2026-12-28 비밀값 목록 확인). 그래도 `release.yml`은 확장에 맞춰 고친다. 명령줄로 넘긴 `PROVISIONING_PROFILE_SPECIFIER`는 모든 타깃에 걸려 확장까지 앱 프로필로 서명하려다 실패한다. 그래서 타깃마다 `DIARY_APP_PROFILE`과 `DIARY_WIDGETS_PROFILE`을 읽게 했다.
- App Group, 위젯용 앱 ID, 프로필은 Xcode 자동 서명이 등록하고 만든다. 앱 ID `org.sjhstudio.diary`도 이렇게 만들었다. 개발을 시작할 때 실제로 등록되는지 먼저 확인하고, 안 되면 개발자 계정에서 직접 등록한다.

## R10 안드로이드는 앱이 바로 그려 보낸다

- **결정**: Glance의 `update()`를 쓰지 않는다. 공식으로 열려 있는 `GlanceAppWidget.compose()`로 그 자리에서 그려 `AppWidgetManager`에 넘긴다(`WidgetPainter`).
- **까닭**: 앱에서 추가한 위젯을 바로 줄이면 새 크기로 바뀌지 않았다(사용자 지적 2026-12-29). `update()`는 그리는 일을 WorkManager에 맡긴다. 앱에서 홈으로 나오는 순간 삼성 휴대폰이 그 일을 멈추는데, Glance는 아직 도는 줄 알고 바뀐 크기를 거기로 보낸다. 앱이 꺼져 있을 때는 새로 시작해서 문제가 없었다. 일기를 쓴 뒤의 갱신과 [더보기]도 같은 길을 지났다.
- **지키는 것**: 같은 위젯을 겹쳐 그리면 앞선 그리기가 실패하므로 한 번에 하나씩 그린다. 크기는 차례가 왔을 때 읽는다. 그리지 못하면 안내를 보여준다.
- **칸 다시 쓰기**: `compose()`는 첫 결과를 받으면 바로 끝나서 Glance가 배치 번호를 저장하지 못한다. 그러면 홈 화면은 배치가 바뀌어도 앞서 그린 칸을 다시 쓰고, 새로 정하지 않은 색과 누름이 그대로 남는다. 일기를 쓴 뒤 오늘 얼굴이 회색 원으로 보여 찾았다(에뮬레이터 API 36). 내용, 크기, 글자 크기가 같을 때만 칸을 다시 쓰도록 배치마다 번호를 따로 준다(`KeptViews`). 늘 새로 만들면 [더보기]가 옆으로 밀리지 않는다.
- Glance 1.3.0-alpha02까지의 출시 노트에 이 문제를 고친 기록은 없다.

## R11 위젯은 앱에서 고른 글꼴을 따르지 않는다

- **결정**: 휴대폰 기본 글꼴을 그대로 쓴다(2026-12-29).
- **안드로이드**: 위젯은 홈 화면 앱이 그린다. 안드로이드는 이때 다른 앱의 글꼴 파일을 읽지 못하게 막는다(AOSP `RemoteViews`의 `CONTEXT_RESTRICTED`, `TextView`의 `isRestricted`). 글자를 모두 그림으로 바꿔 넘기는 방법은 있다. 크기를 바꾸는 동안 글자가 흐려지거나 늘어나고, 넘기는 그림이 늘어난다.
- **아이폰**: 글꼴 파일을 위젯과 나눠 쓸 수는 있다. 앱 글꼴은 큰 것이 26MB이고, 위젯이 쓸 수 있는 메모리는 30MB쯤으로 알려져 있다. 개발자 포럼에 글꼴 때문에 위젯이 꺼졌다는 글이 있으나 원문은 열지 못했다.
- **레퍼런스**: [Apple](https://developer.apple.com/design/human-interface-guidelines/widgets)은 시스템 글꼴을 먼저 쓰고 다른 글꼴은 아껴 쓰라고 한다. 앱의 글꼴 설정을 위젯까지 따르는 일기 앱은 찾지 못했다.
- **다시 볼 때**: 안드로이드가 위젯에서 앱 글꼴을 쓰게 열어 주면 다시 정한다.

## 열어 두었던 것

| 무엇 | 결과(2026-12-28) |
| --- | --- |
| [더보기]의 반응 속도와 움직임 | S25와 iPhone 16 Plus에서 눌러 확인. 앱을 열지 않고 넘어가며 움직임 값은 `docs/design.md`에 둔다 |
| 삼성·픽셀의 가장 작은 칸에서 줄일 내용 | 칸 높이를 재서 들어가는 것만 보여준다. 줄이는 차례는 `docs/design.md`에 둔다 |
| 일기가 많을 때 읽는 시간 | iOS 시뮬레이터 시험 빌드에서 3,000편을 넣고 31일치 0.16초, 하루치 0.04초. 시험을 시작하고 첫 읽기만 일기 한 편으로도 5.2초라 일기 수 때문이 아니다 |
| 앱 시작과 저장이 느려지는지 | S25 릴리스 빌드에서 앱을 끄고 15번씩 열어 가운데값을 견줬다. 위젯을 놓은 채 139ms, 위젯을 넣기 전 157ms, 위젯 빌드를 다시 깔고 156ms로 느려지지 않았다. 저장할 때 화면이 끊기는지는 일기 1,047편인 S25에서 여섯 번씩 저장해 견줬다. 끊긴 프레임이 2.8.1은 5~8개, 이번 판은 4~5개로 늘지 않았다. 저장 코드는 그대로이고, 위젯은 저장이 끝난 뒤 따로 읽는다 |
| 위젯이 앱 크기에 더하는 양 | 릴리스 APK가 1.7MB 커졌다(184.2MB → 185.9MB). 추가 창의 견본 그림 0.8MB, Glance 배치 파일 0.3MB, 코드 0.2MB, 리소스 표 0.2MB다. 스토어에서 받는 크기는 기기에 맞는 것만 담겨 이보다 작다 |
