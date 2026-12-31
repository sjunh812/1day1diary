import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeTest

// docs/design.md의 토큰과 컴포넌트
// 화면 코드는 이 모듈의 DiaryTheme만 씀(헌법 V)
plugins {
    alias(libs.plugins.diary.kmp.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.compose.runtime)
            api(libs.compose.foundation)
            api(libs.compose.ui)
            implementation(libs.androidx.navigationevent.compose)
            api(libs.compose.resources)
            api(libs.compose.ui.toolingPreview)
            // 시트·대화상자 같은 Material 컴포넌트를 우리 토큰으로 감싸는 용도로만
            implementation(libs.compose.material3)
            // 상단 바 흐림과 유리 탭 바가 뒤 내용을 읽는 층
            api(libs.haze)
            implementation(libs.haze.blur)
            implementation(libs.haze.glass)
        }
        androidMain.dependencies {
            implementation(libs.compose.ui.tooling)
        }
    }
}

// iOS 탭 바가 받는 글꼴도 읽는지 봄(TabLabelFontTest)
tasks.withType<KotlinNativeTest>().configureEach {
    val fonts = rootDir.resolve("fonts")
    inputs.files(fileTree(fonts) { include("*/src/main/assets/**") }).withPathSensitivity(PathSensitivity.RELATIVE)
    environment("SIMCTL_CHILD_DIARY_FONTS", fonts.path)
}

compose.resources {
    publicResClass = true
    packageOfResClass = "org.sjhstudio.diary.core.designsystem.resources"
    generateResClass = always
}
