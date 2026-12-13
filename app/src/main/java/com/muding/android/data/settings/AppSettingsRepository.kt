package com.muding.android.data.settings

import com.muding.android.domain.usecase.CaptureResultAction
import com.muding.android.domain.usecase.FloatingBallAppearanceMode
import com.muding.android.domain.usecase.FloatingBallClickAction
import com.muding.android.domain.usecase.FloatingBallLastPosition
import com.muding.android.domain.usecase.FloatingBallTheme
import com.muding.android.domain.usecase.PinScaleMode

data class FloatingBallSettings(
    val sizeDp: Int,
    val opacity: Float,
    val theme: FloatingBallTheme,
    val lastPosition: FloatingBallLastPosition?,
    val appearanceMode: FloatingBallAppearanceMode,
    val customImageUri: String?
)

data class ProjectRecordSettings(
    val maxSessionCount: Int,
    val retainDays: Int
)

data class PinHistorySettings(
    val enabled: Boolean,
    val maxCount: Int,
    val retainDays: Int
)

data class PinAppearanceSettings(
    val shadowEnabled: Boolean,
    val cornerRadiusDp: Float
)

enum class CloudTranslationProvider {
    NONE,
    BAIDU,
    YOUDAO
}

data class TranslationSettings(
    val localTargetLanguageTag: String,
    val localDownloadOnWifiOnly: Boolean,
    val cloudProvider: CloudTranslationProvider,
    val baiduAppId: String,
    val baiduSecretKey: String,
    val youdaoAppKey: String,
    val youdaoAppSecret: String
)

interface AppSettingsRepository {
    fun getCaptureResultAction(): CaptureResultAction
    fun setCaptureResultAction(action: CaptureResultAction)

    fun getFloatingBallClickAction(): FloatingBallClickAction
    fun setFloatingBallClickAction(action: FloatingBallClickAction)

    fun getFavoriteEditorColors(): List<Int>
    fun setFavoriteEditorColors(colors: List<Int>)

    fun getRecentEditorColors(): List<Int>
    fun setRecentEditorColors(colors: List<Int>)

    fun getPinScaleMode(): PinScaleMode
    fun setPinScaleMode(mode: PinScaleMode)

    fun getProjectRecordSettings(): ProjectRecordSettings
    fun setMaxSessionCount(count: Int)
    fun setRetainDays(days: Int)

    fun getPinAppearanceSettings(): PinAppearanceSettings
    fun isPinShadowEnabledByDefault(): Boolean
    fun setPinShadowEnabledByDefault(enabled: Boolean)
    fun getDefaultPinCornerRadiusDp(): Float
    fun setDefaultPinCornerRadiusDp(radiusDp: Float)

    fun isFloatingBallEnabled(): Boolean = true
    fun setFloatingBallEnabled(enabled: Boolean) = Unit

    fun getFloatingBallSettings(): FloatingBallSettings
    fun setFloatingBallSizeDp(sizeDp: Int)
    fun setFloatingBallOpacity(opacity: Float)
    fun setFloatingBallTheme(theme: FloatingBallTheme)
    fun setFloatingBallLastPosition(x: Int, y: Int)
    fun setFloatingBallAppearanceMode(mode: FloatingBallAppearanceMode)
    fun setFloatingBallCustomImageUri(uri: String?)
    fun getOnboardingGuideProgress(): OnboardingGuideProgress
    fun setHomeOnboardingGuideSeen(seen: Boolean)
    fun setFloatingBallHintSeen(seen: Boolean)
    fun setPinOverlayHintSeen(seen: Boolean)
    fun setEditorHintSeen(seen: Boolean)

    fun getPinHistorySettings(): PinHistorySettings
    fun setPinHistoryEnabled(enabled: Boolean)
    fun setMaxPinHistoryCount(count: Int)
    fun setPinHistoryRetainDays(days: Int)

    fun getTranslationSettings(): TranslationSettings
    fun setLocalTranslationTargetLanguageTag(languageTag: String)
    fun setLocalTranslationDownloadOnWifiOnly(enabled: Boolean)
    fun setCloudTranslationProvider(provider: CloudTranslationProvider)
    fun setBaiduTranslationCredentials(appId: String, secretKey: String)
    fun setYoudaoTranslationCredentials(appKey: String, appSecret: String)
    fun getLastAutoUpdateCheckAtMs(): Long = 0L
    fun setLastAutoUpdateCheckAtMs(timestampMs: Long) = Unit
    fun getIgnoredUpdateVersionTag(): String? = null
    fun setIgnoredUpdateVersionTag(versionTag: String?) = Unit
    fun isAccessibilityPromptDismissed(): Boolean = false
    fun setAccessibilityPromptDismissed(dismissed: Boolean) = Unit

    fun resetAllSettings()
}
