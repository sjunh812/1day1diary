// 일기를 PDF·텍스트 파일로 만듦(스펙 017)
// 쪽 문서 모델은 공통, 그리기는 플랫폼 글자 엔진(Android PdfDocument, iOS Core Graphics PDF)
plugins {
    alias(libs.plugins.diary.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.shared.core.model)
            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.datetime)
            implementation(projects.shared.core.database)
            implementation(projects.shared.core.platform)
            implementation(libs.okio)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.okio.fakefilesystem)
        }
    }
}
