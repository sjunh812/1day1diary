import dev.detekt.gradle.Detekt
import dev.detekt.gradle.extensions.DetektExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.sjhstudio.diary.buildlogic.library
import org.sjhstudio.diary.buildlogic.libs

// 앱과 공유 모듈, 벤치마크를 루트에서 한 번에 검사한다.
// 포맷은 spotless(ktlint) 담당, 겹치는 규칙은 detekt.yml에서 끔
class DetektConventionPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        check(this == rootProject) { "diary.detekt는 루트 프로젝트에만 쓴다" }
        pluginManager.apply("dev.detekt")

        val configFile = layout.projectDirectory.file("config/detekt/detekt.yml")
        val sourceTree =
            fileTree(layout.projectDirectory) {
                include("shared/**/src/**/*.kt", "composeApp/src/**/*.kt", "benchmarks/src/**/*.kt")
                exclude("**/build/**", "**/generated/**")
            }

        extensions.configure<DetektExtension> {
            buildUponDefaultConfig.set(true)
            parallel.set(true)
            config.setFrom(configFile)
            source.setFrom(sourceTree)
            basePath.set(layout.projectDirectory)
        }

        dependencies.add("detektPlugins", libs.library("compose-rules-detekt"))

        tasks.withType<Detekt>().configureEach {
            jvmTarget.set("17")
        }
    }
}
