# 조사: 일기 PDF·글 내보내기

**작성**: 2026-12-08

## R1 PDF를 그리는 법

- **정함**: 공통 쪽 문서 모델 + 플랫폼 글자 엔진. Android `android.graphics.pdf.PdfDocument`에 `StaticLayout`(Spannable 서식), iOS `CGPDFContextCreateWithURL`에 Core Text `CTFramesetter`(CFAttributedString). `UIGraphicsPDFRenderer`는 UIGraphics 문맥 묶음이 스레드에 묶여, 코루틴이 쉬었다 다른 스레드에서 잇는 흐름과 맞지 않아 쓰지 않는다(개발 2026-12-08).
- **까닭**: 둘 다 OS에 들어 있어 새 의존성과 비용이 없고, 글자가 벡터로 들어가 찾기·복사가 된다. 글꼴은 쓴 글자만 넣는다(두 엔진 기본). 시스템 글꼴 대체가 자동이라 한중일·다른 글자가 빠지지 않는다(FR-004).
- **견준 것**:
  - Skiko(Compose 그리기 엔진)의 PDF: Skia에 `SkPDF`가 있지만 skiko 0.150.2 klib에 Kotlin API가 없다(패키지 목록 확인). 쓰려면 직접 바인딩해야 해 뺌.
  - Compose 화면을 그림으로 찍어 PDF에 붙이기: 글자가 그림이 되어 찾기·복사가 안 되고 파일이 크다. 1만 편에서 메모리도 위험해 뺌.
  - HTML → `WebView`/`WKWebView` 인쇄: 쪽 나눔을 제어하기 어렵고 화면 스레드가 필요해 1만 편에서 멈출 위험. 뺌.
  - 유료 라이브러리(iText 등): AGPL이나 상용 라이선스라 뺌.
- **근거**: [PdfDocument](https://developer.android.com/reference/android/graphics/pdf/PdfDocument), [StaticLayout.Builder](https://developer.android.com/reference/android/text/StaticLayout.Builder), [CGPDFContext](https://developer.apple.com/documentation/coregraphics/cgpdfcontext), [CTFramesetter](https://developer.apple.com/documentation/coretext/ctframesetter).

## R2 쪽 크기

- **정함**: A4(595×842pt). 기기 지역이 미국·캐나다·멕시코·칠레·콜롬비아·베네수엘라·필리핀·푸에르토리코면 Letter(612×792pt).
- **까닭**: 두 플랫폼 모두 "기본 용지"를 앱에 알려 주는 공개 API가 없다. Letter를 쓰는 나라는 정해져 있어 목록으로 둔다. 여백은 사방 48pt(약 17mm)로 두 크기에서 같은 글줄 폭을 낸다.

## R3 글꼴

- **정함**: 기본 PDF는 앱에 든 Pretendard, 꾸민 PDF는 사용자가 고른 일기 글꼴로 본문을 그린다. 받은 글꼴은 `FontInstaller.installedPath`의 `.ttf`, 앱에 든 글꼴은 Compose 리소스 바이트를 캐시 `export-fonts/`에 한 번 써 둔다. Android `Typeface.createFromFile`, iOS `CTFontManagerCreateFontDescriptorFromData`.
- **까닭**: 고른 글꼴은 꾸민 PDF(Plus)의 몫이다(FR-010, 2026-12-08 사용자 결정). 고른 글꼴을 받지 않았으면 Pretendard로 그리고 막지 않는다. 쓴 글자가 글꼴에 없으면 두 엔진이 시스템 글꼴로 채운다.

## R4 많은 일기

- **정함**: 200편씩 끊어 읽고, 한 편을 블록으로 바꿔 바로 그린 뒤 버린다. 끊어 읽기는 `(date, time, created_at, id)` 다음부터 읽는 키 방식이다(`EntryDao.entriesAfter`). 만드는 중에 일기를 지워도 뒤 일기가 밀려 빠지지 않는다. 사진은 쪽 너비(최대 1,000px 긴 변)로 줄여 읽는다. 쪽 수는 미리 세지 않고 편 단위 진행률(n/전체)을 보인다.
- **Android**: `PdfDocument`는 저장할 때까지 닫은 쪽과 그림을 모두 메모리에 둔다(AOSP `PdfDocument.cpp`). 그래서 그림 128MB나 200쪽마다 묶음 파일로 써 두고, 끝에 `PdfConcat`이 객체를 하나씩 번호만 바꿔 한 파일로 옮긴다. 쪽 나무만 새로 만들어 메모리가 쪽 수와 무관하다. 처음 쓴 pdfbox-android는 합친 문서와 묶음의 객체를 끝까지 메모리에 둬, 1만 편(객체 4만 개)에서 자바 힙이 200MB를 넘어 2026-12-09에 바꿨다.
- **글꼴은 TTF**: Android PDF 엔진(Skia)은 OTF(CFF) 글꼴을 쓴 글자마다 Type3 그림으로 넣는다. 묶음마다 다시 들어가 116쪽에 글자 그림 1만 3천여 개가 됐고, pdfbox는 이어 붙일 때 그림 하나마다 4KB 버퍼를 메모리에 둬 Android 7(힙 112MB)에서 앱이 꺼졌다. Pretendard를 같은 버전(1.3.9)의 공식 TTF로 바꾸자 글꼴째(Type0) 들어가 같은 404편이 10초에 끝났다(232쪽, 사진 403장, 객체 1,996개, 힙 48MB에서도 통과). 글자를 검색·복사할 수 있고 파일도 작다.
- **Android 7 이하 묶음 크기**: 그림 픽셀이 자바 힙에 있어 묶음은 힙의 1/4까지만 그림을 담는다. 그린 그림은 묶음을 쓴 뒤에 풀어 준다. 쪽은 그림을 기록만 하고 쓸 때 그려서, 먼저 풀면 사진이 빈칸이 된다.
- **남은 것**: 앱에 넣은 OTF 글꼴(창원단감둥근체, 학교안심 받아쓰기, 수박양체)을 고르거나, 일본어·중국어처럼 시스템 글꼴(CFF)로 그리는 글자가 많으면 여전히 Type3다. Android 7에서 꾸민 PDF 404편 + 창원단감둥근체는 메모리가 부족해 꺼졌다. 세 글꼴의 공식 TTF로 바꾸는 것은 사용자 확인 뒤에 한다.
- **iOS**: `CGPDFContext`는 쪽을 닫을 때마다 파일에 쓴다. 쓰기 실패를 알리지 않아 닫은 뒤 다시 열어 쪽 수를 견준다.
- **측정(2026-12-08, Pixel Tablet 에뮬레이터 API 35, 1만 편·사진 4,083장, 꾸민 PDF)**: 160초, 최대 PSS 349MB, 파일 157MB(사진 155MB). 1만 편 기본 PDF(사진 적음) 100초, 최대 PSS 377MB.

## R5 임시 파일과 공유

- **정함**: 내보내기마다 캐시 `share/export/<무작위 이름>/` 폴더를 만들어 `export.tmp`에 쓰고, 끝나면 `1일1일기_2026-11.pdf`로 이름을 바꾼다. 글꼴·사진 같은 재료도 그 폴더에 둔다. 완료 화면이 떠 있는 폴더는 쥐고 있고, 다음 내보내기를 시작할 때 쥐지 않은 폴더만 지운다. 취소·실패면 그 폴더를 바로 지운다. 공유하지 않고 닫으면 바로 지우고, 공유했으면 받는 앱이 읽을 수 있게 다음 내보내기까지 둔다.
- **까닭**: 공유 창 뒤 받는 앱이 언제 다 읽었는지 알 수 없다. 사진·DB가 아니라 사용자가 꺼내는 사본이라 캐시에 둬도 헌법 I에 닿지 않는다. 공유 이미지(`share/image`)와 폴더를 나눠 서로 지우지 않는다.
- 공간 부족: Android `IOException`의 `ENOSPC`, iOS `NSFileWriteOutOfSpaceError`만 "저장 공간이 부족해요."로 알린다. 그 밖은 원인을 짐작하지 않는 공통 실패 문구(`failure-copy-only-known-cause`).

## R6 파일 이름

- **정함**: `1일1일기_<기간>.pdf|txt`. 한 달은 `2026-11`, 한 해는 `2026`, 직접 고른 기간은 `2026-11-03_2026-12-02`, 한 편은 `2026-11-03`. 앞머리는 `shared/feature/export` 문자열 `export_file_prefix`(한국어 "1일1일기", 영어 "1Day1Diary", 일본어 "1日1日記"처럼 스토어 이름)로 두고 파일 이름에 못 쓰는 글자는 뺀다. `app_name`은 `composeApp` 안드로이드 리소스라 공통 코드에서 못 읽는다.
- **까닭**: 날짜를 숫자 ISO 꼴로 두면 파일 앱에서 순서대로 놓인다. 화면에 보이는 날짜는 플랫폼 형식(FR-009)이고, 파일 이름만 ISO다.

## R7 이미 있는 것

- 상세 더보기의 "공유하기"는 이미 글을 공유한다(`EntryShare.kt` `rememberEntryShareText`). US3 "글로"는 이것을 그대로 쓰고, US4 글 파일도 같은 함수로 일기마다 만든다.
- 앱 잠금은 앱 전체를 덮어 FR-007은 따로 할 일이 없다.
- 이 앱에는 사용 통계 도구가 없다. 스펙 "지켜야 할 선 II"의 사용 통계 줄은 넣을 곳이 없어 하지 않는다.
- 일기에는 제목 칸이 없다(`Entry`). 스펙의 "제목"을 지웠다(2026-12-08).
