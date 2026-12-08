// 일기 내보내기 화면(스펙 017)
plugins {
    alias(libs.plugins.diary.kmp.feature)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.shared.core.export)
            implementation(projects.shared.core.platform)
            implementation(libs.kotlinx.datetime)
            implementation(libs.compose.ui.backhandler)
            implementation(libs.filekit.dialogs.compose)
        }
        commonTest.dependencies {
            implementation(projects.shared.core.testing)
        }
    }
}
