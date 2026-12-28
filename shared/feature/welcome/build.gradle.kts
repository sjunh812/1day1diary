// 개발자의 편지, 온보딩, 새 소식
plugins {
    alias(libs.plugins.diary.kmp.feature)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.shared.core.platform)
            // 새 기능 안내의 위젯 그림
            implementation(projects.shared.core.widget)
        }
    }
}
