# 라이브러리가 함께 주는 규칙(consumer rules)으로 충분하면 여기에 더하지 않는다.

# Play 리뷰 ktx가 컴파일 때만 쓰는 주석을 가리킴. 실행에는 없어도 됨(R8 missing_rules)
-dontwarn com.google.android.gms.common.annotation.NoNullnessRewrite

# pdfbox-android의 암호 처리 클래스가 가리킴. bouncycastle은 빼서 없음(암호 없는 PDF만 이어 붙임)
-dontwarn org.bouncycastle.**
# pdfbox-android의 JPEG 2000 읽기가 가리키는 선택 라이브러리. 앱 PDF는 JPEG 2000을 쓰지 않아 넣지 않음
-dontwarn com.gemalto.jp2.**
