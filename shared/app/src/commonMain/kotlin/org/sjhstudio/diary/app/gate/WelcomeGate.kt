package org.sjhstudio.diary.app.gate

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.WelcomeStep
import org.sjhstudio.diary.feature.welcome.LetterScreen
import org.sjhstudio.diary.feature.welcome.OnboardingScreen
import org.sjhstudio.diary.feature.welcome.WelcomeViewModel

/**
 * 이전 관문을 지난 뒤의 편지와 온보딩
 * 끝나면 [content]로 감
 * 광고, 가격, 권한 요청이 없는 구간
 */
@Composable
fun WelcomeGate(onFirstScreen: () -> Unit, modifier: Modifier = Modifier, content: @Composable (Modifier) -> Unit) {
    val viewModel = koinViewModel<WelcomeViewModel>()
    val step by viewModel.step.collectAsStateWithLifecycle()
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    // 어디까지 봤는지 읽는 동안은 바탕뿐
    if (step != null) SideEffect(onFirstScreen)
    when (step) {
        null -> Box(modifier.fillMaxSize().background(DiaryTheme.colors.canvas))

        WelcomeStep.DONE -> content(modifier)

        WelcomeStep.LETTER -> LetterScreen(entries, viewModel::letterRead, modifier)

        WelcomeStep.ONBOARDING_UPDATED, WelcomeStep.ONBOARDING_NEW ->
            OnboardingScreen(step == WelcomeStep.ONBOARDING_UPDATED, viewModel::finish, modifier)
    }
}
