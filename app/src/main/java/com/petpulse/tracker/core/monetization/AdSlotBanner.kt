package com.petpulse.tracker.core.monetization

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme

/**
 * Non-intrusive ad slot container ready for Yandex Mobile Ads SDK (BannerAdView / NativeAd).
 *
 * Rules baked in:
 * - Renders nothing for Premium subscribers.
 * - Fixed minHeight avoids layout jumps when an ad finishes loading.
 * - Always carries an explicit "Реклама" badge to satisfy Russian ad-labeling / РСЯ rules.
 * - Separated visually from interactive pet-care buttons to prevent accidental clicks.
 */
@Composable
fun AdBannerSlot(
    placement: AdPlacement,
    isPremium: Boolean,
    modifier: Modifier = Modifier,
    onRemoveAdsClick: (() -> Unit)? = null
) {
    if (!AdConfig.shouldShowAdSlot(isPremium)) return

    val colors = PetPulseTheme.colors
    // When realAdsEnabled becomes true and Yandex Mobile Ads SDK is added to build.gradle.kts,
    // replace this debug block with AndroidView wrapping BannerAdView / NativeAdView
    // using AdSdkAdapter.adUnitIdFor(placement).
    if (!AdConfig.realAdsEnabled && AdConfig.showDebugPlaceholder) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .clip(RoundedCornerShape(PetPulseRadii.Card))
                .background(colors.secondarySurface.copy(alpha = 0.72f))
                .border(
                    width = 1.dp,
                    color = colors.glassBorder,
                    shape = RoundedCornerShape(PetPulseRadii.Card)
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Реклама · Задел",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.surfaceLevel3)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
                if (onRemoveAdsClick != null) {
                    Text(
                        text = "Убрать в Premium",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.primary,
                        modifier = Modifier.clickable(onClick = onRemoveAdsClick)
                    )
                }
            }
            Text(
                text = placement.debugLabel,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textPrimary
            )
            Text(
                text = "Показывается только в debug. В release включится после подключения Yandex Mobile Ads SDK и Block ID.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
        }
    }
}
