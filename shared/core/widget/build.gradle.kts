// 홈 화면 위젯이 보여줄 내용
// 숫자, 문구, 기분을 여기서 모두 정하고 Glance와 SwiftUI는 그리기만 함
plugins {
    alias(libs.plugins.diary.kmp.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // 기분 얼굴 그림, 날짜 형식, 기분 테마와 테마 색
            api(projects.shared.core.ui)
            implementation(projects.shared.core.data)
            implementation(projects.shared.core.database)
            implementation(projects.shared.core.platform)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.okio)
        }
        commonTest.dependencies {
            implementation(projects.shared.core.testing)
            implementation(libs.okio.fakefilesystem)
        }
    }
}

compose.resources {
    publicResClass = false
    packageOfResClass = "org.sjhstudio.diary.core.widget.resources"
    generateResClass = always
}
