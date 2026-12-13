package com.muding.android.data.settings

import android.content.Context
import com.muding.android.domain.usecase.CaptureFlowSettings
import com.muding.android.domain.usecase.FloatingBallAppearanceMode
import com.muding.android.domain.usecase.CaptureResultAction
import com.muding.android.domain.usecase.FloatingBallClickAction
import com.muding.android.domain.usecase.FloatingBallTheme
import com.muding.android.domain.usecase.PinScaleMode
import com.muding.android.feature.translation.AndroidKeystoreSecretStore
import com.muding.android.feature.translation.LegacyTranslationSecretSource
import com.muding.android.feature.translation.TranslationCredentialStore

class SharedPreferencesAppSettingsRepository(context: Context) : AppSettingsRepository {

    private val appContext = context.applicationContext
    private val settings = CaptureFlowSettings(context)
    private val credentialStore = TranslationCredentialStore(
        AndroidKeystoreSecretStore(context.applicationContext)
    )

    init {
        credentialStore.migrateFromLegacy(
            object : LegacyTranslationSecretSource {
                override fun readBaiduAppId(): String = settings.getBaiduTranslationAppId()
                override fun readBaiduSecretKey(): String = settings.getBaiduTranslationSecretKey()
                override fun readYoudaoAppKey(): String = settings.getYoudaoTranslationAppKey()
                override fun readYoudaoAppSecret(): String = settings.getYoudaoTranslationAppSecret()
                override fun clearLegacySecrets() {
                    settings.clearLegacyTranslationCredentials()
                }
            }
        )
    }

    override fun getCaptureResultAction(): CaptureResultAction = settings.getResultAction()

    override fun setCaptureResultAction(action: CaptureResultAction) {
        settings.setResultAction(action)
    }

    override fun getFloatingBallClickAction(): FloatingBallClickAction {
        return settings.getFloatingBallClickAction()
    }

    override fun setFloatingBallClickAction(action: FloatingBallClickAction) {
        settings.setFloatingBallClickAction(action)
    }

    override fun getFavoriteEditorColors(): List<Int> = settings.getFavoriteEditorColors()

    override fun setFavoriteEditorColors(colors: List<Int>) {
        settings.setFavoriteEditorColors(colors)
    }

    override fun getRecentEditorColors(): List<Int> = settings.getRecentEditorColors()

    override fun setRecentEditorColors(colors: List<Int>) {
        settings.setRecentEditorColors(colors)
    }

    override fun getPinScaleMode(): PinScaleMode = settings.getPinScaleMode()

    override fun setPinScaleMode(mode: PinScaleMode) {
        settings.setPinScaleMode(mode)
    }

    override fun getProjectRecordSettings(): ProjectRecordSettings {
        return ProjectRecordSettings(
            maxSessionCount = settings.getMaxSessionCount(),
            retainDays = settings.getRetainDays()
        )
    }

    override fun setMaxSessionCount(count: Int) {
        settings.setMaxSessionCount(count)
    }

    override fun setRetainDays(days: Int) {
        settings.setRetainDays(days)
    }

    override fun getPinAppearanceSettings(): PinAppearanceSettings {
        return PinAppearanceSettings(
            shadowEnabled = settings.isPinShadowEnabledByDefault(),
            cornerRadiusDp = settings.getDefaultPinCornerRadiusDp()
        )
    }

    override fun isPinShadowEnabledByDefault(): Boolean {
        return settings.isPinShadowEnabledByDefault()
    }

    override fun setPinShadowEnabledByDefault(enabled: Boolean) {
        settings.setPinShadowEnabledByDefault(enabled)
    }

    override fun getDefaultPinCornerRadiusDp(): Float {
        return settings.getDefaultPinCornerRadiusDp()
    }

    override fun setDefaultPinCornerRadiusDp(radiusDp: Float) {
        settings.setDefaultPinCornerRadiusDp(radiusDp)
    }

    override fun isFloatingBallEnabled(): Boolean {
        return settings.isFloatingBallEnabled()
    }

    override fun setFloatingBallEnabled(enabled: Boolean) {
        settings.setFloatingBallEnabled(enabled)
    }

    override fun getFloatingBallSettings(): FloatingBallSettings {
        return FloatingBallSettings(
            sizeDp = settings.getFloatingBallSizeDp(),
            opacity = settings.getFloatingBallOpacity(),
            theme = settings.getFloatingBallTheme(),
            lastPosition = settings.getFloatingBallLastPosition(),
            appearanceMode = settings.getFloatingBallAppearanceMode(),
            customImageUri = settings.getFloatingBallCustomImageUri()
        )
    }

    override fun setFloatingBallSizeDp(sizeDp: Int) {
        settings.setFloatingBallSizeDp(sizeDp)
    }

    override fun setFloatingBallOpacity(opacity: Float) {
        settings.setFloatingBallOpacity(opacity)
    }

    override fun setFloatingBallTheme(theme: FloatingBallTheme) {
        settings.setFloatingBallTheme(theme)
    }

    override fun setFloatingBallLastPosition(x: Int, y: Int) {
        settings.setFloatingBallLastPosition(x, y)
    }

    override fun setFloatingBallAppearanceMode(mode: FloatingBallAppearanceMode) {
        settings.setFloatingBallAppearanceMode(mode)
    }

    override fun setFloatingBallCustomImageUri(uri: String?) {
        settings.setFloatingBallCustomImageUri(uri)
    }

    override fun getOnboardingGuideProgress(): OnboardingGuideProgress {
        return OnboardingGuideProgress(
            hasSeenHomeGuide = settings.hasSeenHomeOnboardingGuide(),
            hasSeenFloatingBallHint = settings.hasSeenFloatingBallHint(),
            hasSeenPinOverlayHint = settings.hasSeenPinOverlayHint(),
            hasSeenEditorHint = settings.hasSeenEditorHint()
        )
    }

    override fun setHomeOnboardingGuideSeen(seen: Boolean) {
        settings.setHomeOnboardingGuideSeen(seen)
    }

    override fun setFloatingBallHintSeen(seen: Boolean) {
        settings.setFloatingBallHintSeen(seen)
    }

    override fun setPinOverlayHintSeen(seen: Boolean) {
        settings.setPinOverlayHintSeen(seen)
    }

    override fun setEditorHintSeen(seen: Boolean) {
        settings.setEditorHintSeen(seen)
    }

    override fun getPinHistorySettings(): PinHistorySettings {
        return PinHistorySettings(
            enabled = settings.isPinHistoryEnabled(),
            maxCount = settings.getMaxPinHistoryCount(),
            retainDays = settings.getPinHistoryRetainDays()
        )
    }

    override fun setPinHistoryEnabled(enabled: Boolean) {
        settings.setPinHistoryEnabled(enabled)
    }

    override fun setMaxPinHistoryCount(count: Int) {
        settings.setMaxPinHistoryCount(count)
    }

    override fun setPinHistoryRetainDays(days: Int) {
        settings.setPinHistoryRetainDays(days)
    }

    override fun getTranslationSettings(): TranslationSettings {
        val credentials = credentialStore.getCredentials()
        return TranslationSettings(
            localTargetLanguageTag = settings.getLocalTranslationTargetLanguageTag(),
            localDownloadOnWifiOnly = settings.isLocalTranslationDownloadOnWifiOnly(),
            cloudProvider = settings.getCloudTranslationProvider(),
            baiduAppId = credentials.baiduAppId,
            baiduSecretKey = credentials.baiduSecretKey,
            youdaoAppKey = credentials.youdaoAppKey,
            youdaoAppSecret = credentials.youdaoAppSecret
        )
    }

    override fun setLocalTranslationTargetLanguageTag(languageTag: String) {
        settings.setLocalTranslationTargetLanguageTag(languageTag)
    }

    override fun setLocalTranslationDownloadOnWifiOnly(enabled: Boolean) {
        settings.setLocalTranslationDownloadOnWifiOnly(enabled)
    }

    override fun setCloudTranslationProvider(provider: CloudTranslationProvider) {
        settings.setCloudTranslationProvider(provider)
    }

    override fun setBaiduTranslationCredentials(appId: String, secretKey: String) {
        credentialStore.saveBaiduCredentials(appId, secretKey)
        settings.clearLegacyTranslationCredentials()
    }

    override fun setYoudaoTranslationCredentials(appKey: String, appSecret: String) {
        credentialStore.saveYoudaoCredentials(appKey, appSecret)
        settings.clearLegacyTranslationCredentials()
    }

    override fun getLastAutoUpdateCheckAtMs(): Long {
        return settings.getLastAutoUpdateCheckAtMs()
    }

    override fun setLastAutoUpdateCheckAtMs(timestampMs: Long) {
        settings.setLastAutoUpdateCheckAtMs(timestampMs)
    }

    override fun getIgnoredUpdateVersionTag(): String? {
        return settings.getIgnoredUpdateVersionTag()
    }

    override fun setIgnoredUpdateVersionTag(versionTag: String?) {
        settings.setIgnoredUpdateVersionTag(versionTag)
    }

    override fun isAccessibilityPromptDismissed(): Boolean {
        return appContext.getSharedPreferences("muding_settings", Context.MODE_PRIVATE)
            .getBoolean("accessibility_prompt_dismissed", false)
    }

    override fun setAccessibilityPromptDismissed(dismissed: Boolean) {
        appContext.getSharedPreferences("muding_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("accessibility_prompt_dismissed", dismissed)
            .apply()
    }

    override fun resetAllSettings() {
        credentialStore.clearAllCredentials()
        settings.clearAll()
        setAccessibilityPromptDismissed(false)
    }
}
