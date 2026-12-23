import com.android.build.api.dsl.DynamicFeatureExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.sjhstudio.diary.buildlogic.diaryNamespace
import org.sjhstudio.diary.buildlogic.int
import org.sjhstudio.diary.buildlogic.libs
import org.sjhstudio.diary.buildlogic.useCatalog

// 글꼴 ID와 Play에서 받는 모듈 이름을 일치시킴
class AndroidFontConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.dynamic-feature")
        dependencies.add("implementation", dependencies.project(":composeApp"))

        extensions.configure<DynamicFeatureExtension> {
            namespace = diaryNamespace
            compileSdk { useCatalog(libs) }
            defaultConfig {
                minSdk = libs.int("androidMinSdk")
            }
            sourceSets.getByName("main").manifest.srcFile("../AndroidManifest.xml")
        }
    }
}
