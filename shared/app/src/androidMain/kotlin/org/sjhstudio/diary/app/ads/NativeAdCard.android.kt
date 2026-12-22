package org.sjhstudio.diary.app.ads

import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.sjhstudio.diary.app.resources.Res
import org.sjhstudio.diary.app.resources.ad_label
import org.sjhstudio.diary.core.data.AdPlayer
import org.sjhstudio.diary.core.designsystem.component.shrinkToFit
import org.sjhstudio.diary.core.designsystem.theme.DiaryAdSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

@Composable
internal actual fun AskConsentWhileShown(key: String) {
    (koinInject<AdPlayer>() as? AdMobPlayer)?.consent?.gate?.AskWhileShown(key)
}

/**
 * 일기 줄과 구별되게 `sunken` 면과 "광고" 표시를 둠(AdMob 네이티브 정책)
 * 받기 전이나 못 받으면 그리지 않음
 * 글은 앱 글꼴과 토큰으로 그려 다크 모드와 고른 글꼴을 그대로 따름
 */
@Composable
internal actual fun NativeAdCard(key: String, shape: AdShape, covered: Boolean, frame: @Composable (ad: @Composable () -> Unit) -> Unit) {
    val player = koinInject<AdPlayer>() as? AdMobPlayer ?: return
    val allowed by player.consent.adsAllowed.collectAsStateWithLifecycle()
    // 시트가 덮고 있으면 새 요청은 닫은 뒤에 보냄. 이미 받은 광고는 목록에 그대로 둠
    if (!covered) {
        player.consent.gate.AskWhileShown(key)
        LaunchedEffect(key, allowed) { player.loadNative(key) }
    }
    val ad = player.natives[key] ?: return
    // 그려진 동안은 치우지 않게 알림
    DisposableEffect(key) {
        player.onScreen += key
        onDispose { player.onScreen -= key }
    }
    val card = shape == AdShape.Card
    val minHeight = if (card) DiaryAdSize.media else DiaryAdSize.icon + DiaryAdSize.adChoices * 2
    frame {
        Box(
            // 오른쪽은 앱의 × 자리. 광고 뷰가 그 밑까지 오면 ×가 광고를 덮음(AdMob: 앱 콘텐츠가 네이티브 광고와 겹치면 안 됨)
            Modifier
                .fillMaxWidth()
                .clip(DiaryShapes.r16)
                .background(DiaryTheme.colors.sunken)
                .padding(start = DiarySpacing.x4, end = DiarySpacing.minTouchTarget)
                .then(if (card) Modifier.padding(vertical = DiarySpacing.x4) else Modifier)
        ) {
            // 광고가 바뀌면 그림과 눌림을 새 광고로 다시 등록
            key(ad) {
                NativeAdFrame(ad, minHeight) { adView ->
                    if (card) AdCard(ad, adView) else AdRow(ad, adView)
                }
            }
        }
    }
}

/**
 * [NativeAdView] 안에 Compose로 그린 광고를 담음
 * 요소가 모두 등록된 뒤에 광고를 붙여야 눌림이 이어져 안쪽이 두 프레임 그려진 뒤에 붙임
 * 안쪽 ComposeView는 첫 측정에 높이가 덜 나와 [minHeight]만큼 자리를 잡아 둠. 없으면 돌아온 화면의 스크롤이 줄어든 높이에 맞춰 밀림
 */
@Composable
private fun NativeAdFrame(ad: NativeAd, minHeight: Dp, content: @Composable (NativeAdView) -> Unit) {
    val context = LocalContext.current
    val adView = remember { NativeAdView(context) }
    AndroidView(
        factory = {
            adView.apply {
                addView(
                    ComposeView(context).apply { setContent { content(adView) } },
                    ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                )
            }
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = minHeight)
    )
    LaunchedEffect(ad) {
        withFrameNanos { }
        withFrameNanos { }
        adView.setNativeAd(ad)
    }
    DisposableEffect(adView) { onDispose { adView.destroy() } }
}

/**
 * 광고 요소 하나를 안드로이드 뷰로 감싸 [register]로 [NativeAdView]에 등록
 * AdMob은 등록된 뷰의 눌림만 집계. 바탕까지 눌리게 하면 정책 위반이라 요소마다 따로 등록
 */
@Composable
private fun AdAsset(adView: NativeAdView, register: NativeAdView.(View) -> Unit, content: @Composable () -> Unit) {
    AndroidView(
        factory = { context ->
            ComposeView(context).apply {
                setContent(content)
                adView.register(this)
            }
        }
    )
}

// 정사각이 아닌 그림은 자르지 않고 칸 안에 맞춤(AdMob: 그림을 자르지 말 것). 남는 자리는 면보다 밝게
@Composable
private fun AdMedia(ad: NativeAd, adView: NativeAdView) {
    AndroidView(
        factory = { context ->
            MediaView(context).also {
                it.setImageScaleType(ImageView.ScaleType.FIT_CENTER)
                it.mediaContent = ad.mediaContent
                adView.mediaView = it
            }
        },
        modifier = Modifier.size(DiaryAdSize.media).clip(DiaryShapes.r12).background(DiaryTheme.colors.surface)
    )
}

// 아이콘이 없는 광고는 글만
@Composable
private fun AdIcon(ad: NativeAd, adView: NativeAdView) {
    val drawable = ad.icon?.drawable ?: return
    AndroidView(
        factory = { context ->
            ImageView(context).also {
                it.scaleType = ImageView.ScaleType.CENTER_CROP
                it.setImageDrawable(drawable)
                adView.iconView = it
            }
        },
        modifier = Modifier.size(DiaryAdSize.icon).clip(DiaryShapes.r8)
    )
}

/**
 * 얇은 줄: 아이콘, 제목과 "광고", 행동 버튼을 한 줄에 세로 가운데로 둠
 * 앱 목록 줄과 같은 꼴이라 일기 사이에서 튀지 않음
 * 오른쪽 아래 AdChoices는 버튼 아래 여백에 둬 제목 폭을 확보
 * 큰 글자에서는 버튼을 제목 아래로 내림. 옆에 두면 제목이 한두 글자만 남음
 */
@Composable
private fun AdRow(ad: NativeAd, adView: NativeAdView) {
    val stacked = LocalDensity.current.fontScale >= STACKED_SCALE
    Row(
        // 버튼 위치와 너비를 각각 dp로 반올림해도 광고 영역을 넘지 않게 끝에 여백을 둠
        Modifier.padding(top = DiaryAdSize.adChoices, end = DiarySpacing.x0_5, bottom = DiaryAdSize.adChoices),
        horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x3),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AdIcon(ad, adView)
        Column(Modifier.weight(1f)) {
            AdHeadline(ad, adView)
            AdLabel()
            if (stacked) {
                Spacer(Modifier.height(DiarySpacing.x2))
                AdCallToAction(ad, adView)
            }
        }
        if (!stacked) AdCallToAction(ad, adView)
    }
}

/** 카드: 그림 옆에 제목과 "광고"를 위에, 행동 버튼을 그림 아래 끝선에 맞춤 */
@Composable
private fun AdCard(ad: NativeAd, adView: NativeAdView) {
    Row(horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x3)) {
        AdMedia(ad, adView)
        Column(Modifier.weight(1f).heightIn(min = DiaryAdSize.media), verticalArrangement = Arrangement.SpaceBetween) {
            Column {
                AdHeadline(ad, adView)
                AdLabel()
            }
            AdCallToAction(ad, adView)
        }
    }
}

// AdMob이 제목 앞부분을 자르지 말라고 해 두 줄까지 둠
// 줄 끝에 걸리는 긴 낱말은 음절에서 하이픈으로 끊음. 줄이기는 말줄임이 늘 붙어 최소 크기까지 줄어듦
@Composable
private fun AdHeadline(ad: NativeAd, adView: NativeAdView) {
    val style = DiaryTheme.typography.bodyStrong.copy(color = DiaryTheme.colors.textPrimary, hyphens = Hyphens.Auto)
    AdAsset(adView, register = { headlineView = it }) {
        BasicText(ad.headline.orEmpty(), style = style, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

// 일기 줄의 시각·날씨처럼 보조 글자로 둠. 칩으로 두면 면 위에 떠 보임
@Composable
private fun AdLabel() {
    BasicText(
        stringResource(Res.string.ad_label),
        style = DiaryTheme.typography.caption.copy(color = DiaryTheme.colors.textSecondary),
        maxLines = 1
    )
}

/**
 * 행동 버튼. 앱의 작은 연보라 버튼과 같은 모양
 * 눌림은 AdMob이 세야 해서 버튼 부품을 쓰지 않고 모양만 맞춤
 * 행동 문구가 없는 광고는 두지 않음. 칸이 모자라면 글을 줄임
 */
@Composable
private fun AdCallToAction(ad: NativeAd, adView: NativeAdView) {
    val action = ad.callToAction ?: return
    val style = DiaryTheme.typography.captionStrong.copy(color = DiaryTheme.colors.accentText)
    val fill = DiaryTheme.colors.selected
    AdAsset(adView, register = { callToActionView = it }) {
        Box(
            Modifier.heightIn(min = DiarySpacing.x8).clip(DiaryShapes.r8).background(fill).padding(horizontal = DiarySpacing.x3),
            contentAlignment = Alignment.Center
        ) { BasicText(action, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = shrinkToFit(style)) }
    }
}

/** 이 배율부터 얇은 줄의 버튼을 제목 아래에 둠 */
private const val STACKED_SCALE = 1.5f
