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
            api(libs.okio)
        }
        androidMain.dependencies {
            // PdfDocument는 저장할 때까지 모든 쪽을 메모리에 둠. 묶음마다 따로 쓰고 이어 붙임
            // 암호 걸린 PDF에만 쓰는 bouncycastle은 뺌. 우리 묶음은 암호가 없음
            implementation(libs.pdfbox.android.get().toString()) { exclude(group = "org.bouncycastle") }
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.okio.fakefilesystem)
        }
    }
}
