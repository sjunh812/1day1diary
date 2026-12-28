# 라이브러리가 함께 주는 규칙(consumer rules)으로 충분하면 여기에 더하지 않는다.

# Play 리뷰 ktx가 컴파일 때만 쓰는 주석을 가리킴. 실행에는 없어도 됨(R8 missing_rules)
-dontwarn com.google.android.gms.common.annotation.NoNullnessRewrite

# 잡은 예외를 보고할 때 종류 이름만 남김(`FirebaseTelemetrySink`). 이름이 바뀌면 무슨 실패인지 알 수 없음
-keepnames class * extends java.lang.Throwable

# 위젯을 누르면 Glance가 이름으로 클래스를 찾아 인자 없이 만듦
-keep class * implements androidx.glance.appwidget.action.ActionCallback { public <init>(); }

# 위젯을 추가하거나 견본을 넘길 때 Glance가 클래스 이름으로 위젯을 가림. R8이 비슷한 클래스를 합치면 섞임
-keep class * extends androidx.glance.appwidget.GlanceAppWidget
