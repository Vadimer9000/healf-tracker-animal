package com.petpulse.tracker.core.monetization

import com.petpulse.tracker.BuildConfig

/**
 * Placements designed to satisfy Yandex Advertising Network (РСЯ / Yandex Mobile Ads SDK)
 * UX & policy rules:
 * - Strictly non-intrusive inline/native slots, never blocking medication entry, emergency cards,
 *   breathing counter, or critical weight/temperature alerts.
 * - Never shown to active Premium subscribers.
 * - Clear "Реклама" / "Промо" label and spacing away from navigation/action buttons.
 */
enum class AdPlacement(
    val debugLabel: String,
    val yandexAdUnitIdEnv: String
) {
    TODAY_FEED_INLINE(
        debugLabel = "РСЯ Native/Banner · Лента «Сегодня»",
        yandexAdUnitIdEnv = "YANDEX_AD_UNIT_TODAY_INLINE"
    ),
    MEDCARD_BOTTOM(
        debugLabel = "РСЯ Adaptive Banner · Низ медкарты",
        yandexAdUnitIdEnv = "YANDEX_AD_UNIT_MEDCARD_BOTTOM"
    )
}

object AdConfig {
    /**
     * Master switch for real third-party ads.
     * Keep false until Yandex Mobile Ads SDK is added, app is approved in РСЯ,
     * privacy policy is updated, and real Block IDs are configured via CI BuildConfig.
     */
    val realAdsEnabled: Boolean = false

    /**
     * Shows a subtle design placeholder card in debug builds so layouts, spacing,
     * and Premium suppression can be verified before integrating the ad SDK.
     */
    val showDebugPlaceholder: Boolean = BuildConfig.DEBUG

    /** Minimum cooldown after user dismisses the Premium welcome banner (7 days). */
    const val PROMO_BANNER_DISMISS_MS: Long = 7L * 24L * 60L * 60L * 1000L

    fun shouldShowAdSlot(isPremium: Boolean): Boolean {
        if (isPremium) return false
        return realAdsEnabled || showDebugPlaceholder
    }

    fun shouldShowPromoBanner(
        isPremium: Boolean,
        dismissedUntilMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (isPremium) return false
        return nowMs >= dismissedUntilMs
    }
}

/**
 * Contract for plugging in Yandex Mobile Ads SDK (РСЯ) later without touching UI screens.
 */
interface AdSdkAdapter {
    val providerName: String
    fun isInitialized(): Boolean
    fun initializeIfNeeded()
    fun adUnitIdFor(placement: AdPlacement): String?
}

object NoOpAdSdkAdapter : AdSdkAdapter {
    override val providerName: String = "Yandex Mobile Ads (not connected)"
    override fun isInitialized(): Boolean = false
    override fun initializeIfNeeded() = Unit
    override fun adUnitIdFor(placement: AdPlacement): String? = null
}
