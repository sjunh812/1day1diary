package org.sjhstudio.diary

import android.app.Application
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration as SystemConfiguration
import android.util.Log
import androidx.work.Configuration
import com.google.android.play.core.splitcompat.SplitCompat
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.sjhstudio.diary.app.Startup
import org.sjhstudio.diary.app.di.initKoin
import org.sjhstudio.diary.widget.redrawWidgets
import org.sjhstudio.diary.widget.widgetModule

// 개발 빌드는 DebugApplication이 이어받아 시험용 훅을 끼움(src/debug)
open class DiaryApplication :
    Application(),
    Configuration.Provider {
    private lateinit var shown: SystemConfiguration

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        // 받은 글꼴 모듈(fonts/*)의 자산을 앱을 다시 켜지 않고 읽음
        SplitCompat.install(this)
    }

    override fun onCreate() {
        super.onCreate()
        initKoin(isDebug = BuildConfig.DEBUG) {
            androidContext(this@DiaryApplication)
            modules(widgetModule)
        }
        configureBuild()
        // 첫 화면 전에 설정과 잠금을 읽음(contracts/app-shell.md 시작 순서 1)
        // 화면 없이 깨도(부팅, 알림, 자동 백업) 지나는 자리라 화면 일은 MainActivity가 시작
        get<Startup>().start()
        shown = SystemConfiguration(resources.configuration)
    }

    /** 홈 화면은 받아 둔 위젯을 그대로 보임. 글자 크기, 언어, 화면 모드가 바뀌면 새로 그려 보냄 */
    override fun onConfigurationChanged(newConfig: SystemConfiguration) {
        super.onConfigurationChanged(newConfig)
        val changes = shown.updateFrom(newConfig)
        if (changes and WIDGET_CHANGES != 0) redrawWidgets(this)
    }

    /** 이전과 요금제 등 시작할 때 쓰는 의존성을 먼저 등록 */
    protected open fun configureBuild() = Unit

    /**
     * 공간이 차 작업 관리자가 제 기록을 못 열면 앱을 끄지 않고 이번 실행은 예약 작업만 쉼
     * 기본값은 앱을 끔(WorkManager ForceStopRunnable)
     */
    override val workManagerConfiguration: Configuration
        get() =
            Configuration.Builder()
                .setInitializationExceptionHandler { Log.w("DiaryApplication", "작업 관리자를 열지 못함", it) }
                .build()

    private companion object {
        const val WIDGET_CHANGES = ActivityInfo.CONFIG_FONT_SCALE or ActivityInfo.CONFIG_LOCALE or ActivityInfo.CONFIG_UI_MODE
    }
}
