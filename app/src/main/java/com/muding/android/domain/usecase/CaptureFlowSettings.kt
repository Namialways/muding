package com.muding.android.domain.usecase

import android.content.Context
import android.content.SharedPreferences
import com.muding.android.data.settings.CloudTranslationProvider
import java.util.Locale

enum class CaptureResultAction(val value: String) {
    PIN_DIRECTLY("pin_directly"),
    OPEN_EDITOR("open_editor");

    companion object {
        fun fromValue(value: String?): CaptureResultAction? {
            return entries.firstOrNull { it.value == value }
        }
    }
}

enum class FloatingBallClickAction(val value: String) {
    SCREENSHOT("screenshot"),
    OCR("ocr"),
    TRANSLATE("translate"),
    GALLERY_PIN("gallery_pin"),
    CLIPBOARD_TEXT_PIN("clipboard_text_pin");

    companion object {
        fun fromValue(value: String?): FloatingBallClickAction {
            return entries.firstOrNull { it.value == value } ?: SCREENSHOT
        }
    }
}

enum class PinScaleMode(val value: String) {
    LOCK_ASPECT("lock_aspect"),
    FREE_SCALE("free_scale")
}

enum class FloatingBallTheme(val value: String) {
    BLUE_PURPLE("blue_purple"),
    SUNSET("sunset"),
    EMERALD("emerald")
}

data class FloatingBallLastPosition(
    val x: Int,
    val y: Int
)

class CaptureFlowSettings private constructor(
    private val prefs: SharedPreferences
) {

    constructor(context: Context) : this(
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    fun getResultAction(): CaptureResultAction {
        return when (prefs.getString(KEY_RESULT_ACTION, CaptureResultAction.PIN_DIRECTLY.value)) {
            CaptureResultAction.PIN_DIRECTLY.value -> CaptureResultAction.PIN_DIRECTLY
            else -> CaptureResultAction.OPEN_EDITOR
        }
    }

    fun setResultAction(action: CaptureResultAction) {
        prefs.edit().putString(KEY_RESULT_ACTION, action.value).apply()
    }

    fun getFloatingBallClickAction(): FloatingBallClickAction {
        return FloatingBallClickAction.fromValue(
            prefs.getString(KEY_FLOATING_BALL_CLICK_ACTION, FloatingBallClickAction.SCREENSHOT.value)
        )
    }

    fun setFloatingBallClickAction(action: FloatingBallClickAction) {
        prefs.edit().putString(KEY_FLOATING_BALL_CLICK_ACTION, action.value).apply()
    }

    fun getFavoriteEditorColors(): List<Int> {
        return getStoredColorList(KEY_FAVORITE_EDITOR_COLORS)
    }

    fun setFavoriteEditorColors(colors: List<Int>) {
        setStoredColorList(KEY_FAVORITE_EDITOR_COLORS, colors)
    }

    fun getRecentEditorColors(): List<Int> {
        return getStoredColorList(KEY_RECENT_EDITOR_COLORS)
    }

    fun setRecentEditorColors(colors: List<Int>) {
        setStoredColorList(KEY_RECENT_EDITOR_COLORS, colors)
    }

    fun getPinScaleMode(): PinScaleMode {
        return when (prefs.getString(KEY_PIN_SCALE_MODE, PinScaleMode.LOCK_ASPECT.value)) {
            PinScaleMode.FREE_SCALE.value -> PinScaleMode.FREE_SCALE
            else -> PinScaleMode.LOCK_ASPECT
        }
    }

    fun setPinScaleMode(mode: PinScaleMode) {
        prefs.edit().putString(KEY_PIN_SCALE_MODE, mode.value).apply()
    }

    fun getMaxSessionCount(): Int {
        return prefs.getInt(KEY_MAX_SESSION_COUNT, 50).coerceIn(1, 500)
    }

    fun setMaxSessionCount(count: Int) {
        prefs.edit().putInt(KEY_MAX_SESSION_COUNT, count.coerceIn(1, 500)).apply()
    }

    fun getRetainDays(): Int {
        return prefs.getInt(KEY_RETAIN_DAYS, 7).coerceIn(1, 365)
    }

    fun setRetainDays(days: Int) {
        prefs.edit().putInt(KEY_RETAIN_DAYS, days.coerceIn(1, 365)).apply()
    }

    fun isPinShadowEnabledByDefault(): Boolean {
        return prefs.getBoolean(KEY_PIN_SHADOW_ENABLED, true)
    }

    fun setPinShadowEnabledByDefault(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PIN_SHADOW_ENABLED, enabled).apply()
    }

    fun getDefaultPinCornerRadiusDp(): Float {
        return prefs.getFloat(KEY_PIN_CORNER_RADIUS_DP, 0f).coerceIn(0f, 48f)
    }

    fun setDefaultPinCornerRadiusDp(radiusDp: Float) {
        prefs.edit().putFloat(KEY_PIN_CORNER_RADIUS_DP, radiusDp.coerceIn(0f, 48f)).apply()
    }

    fun isPinHistoryEnabled(): Boolean {
        return prefs.getBoolean(KEY_PIN_HISTORY_ENABLED, true)
    }

    fun setPinHistoryEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PIN_HISTORY_ENABLED, enabled).apply()
    }

    fun getMaxPinHistoryCount(): Int {
        return prefs.getInt(KEY_MAX_PIN_HISTORY_COUNT, 50).coerceIn(1, 500)
    }

    fun setMaxPinHistoryCount(count: Int) {
        prefs.edit().putInt(KEY_MAX_PIN_HISTORY_COUNT, count.coerceIn(1, 500)).apply()
    }

    fun getPinHistoryRetainDays(): Int {
        return prefs.getInt(KEY_PIN_HISTORY_RETAIN_DAYS, 14).coerceIn(1, 365)
    }

    fun setPinHistoryRetainDays(days: Int) {
        prefs.edit().putInt(KEY_PIN_HISTORY_RETAIN_DAYS, days.coerceIn(1, 365)).apply()
    }

    fun isFloatingBallEnabled(): Boolean {
        return prefs.getBoolean(KEY_FLOATING_BALL_ENABLED, true)
    }

    fun setFloatingBallEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FLOATING_BALL_ENABLED, enabled).apply()
    }

    fun getFloatingBallSizeDp(): Int {
        return prefs.getInt(KEY_FLOATING_BALL_SIZE_DP, 46).coerceIn(
            FLOATING_BALL_MIN_SIZE_DP,
            FLOATING_BALL_MAX_SIZE_DP
        )
    }

    fun setFloatingBallSizeDp(sizeDp: Int) {
        prefs.edit().putInt(
            KEY_FLOATING_BALL_SIZE_DP,
            sizeDp.coerceIn(FLOATING_BALL_MIN_SIZE_DP, FLOATING_BALL_MAX_SIZE_DP)
        ).apply()
    }

    fun getFloatingBallOpacity(): Float {
        return prefs.getFloat(KEY_FLOATING_BALL_OPACITY, 0.92f).coerceIn(
            FLOATING_BALL_MIN_OPACITY,
            FLOATING_BALL_MAX_OPACITY
        )
    }

    fun setFloatingBallOpacity(opacity: Float) {
        prefs.edit().putFloat(
            KEY_FLOATING_BALL_OPACITY,
            opacity.coerceIn(FLOATING_BALL_MIN_OPACITY, FLOATING_BALL_MAX_OPACITY)
        ).apply()
    }

    fun getFloatingBallTheme(): FloatingBallTheme {
        return when (prefs.getString(KEY_FLOATING_BALL_THEME, FloatingBallTheme.BLUE_PURPLE.value)) {
            FloatingBallTheme.SUNSET.value -> FloatingBallTheme.SUNSET
            FloatingBallTheme.EMERALD.value -> FloatingBallTheme.EMERALD
            else -> FloatingBallTheme.BLUE_PURPLE
        }
    }

    fun setFloatingBallTheme(theme: FloatingBallTheme) {
        prefs.edit().putString(KEY_FLOATING_BALL_THEME, theme.value).apply()
    }

    fun getFloatingBallLastPosition(): FloatingBallLastPosition? {
        if (!prefs.contains(KEY_FLOATING_BALL_LAST_X) || !prefs.contains(KEY_FLOATING_BALL_LAST_Y)) {
            return null
        }
        return FloatingBallLastPosition(
            x = prefs.getInt(KEY_FLOATING_BALL_LAST_X, 0),
            y = prefs.getInt(KEY_FLOATING_BALL_LAST_Y, 0)
        )
    }

    fun setFloatingBallLastPosition(x: Int, y: Int) {
        prefs.edit()
            .putInt(KEY_FLOATING_BALL_LAST_X, x.coerceAtLeast(0))
            .putInt(KEY_FLOATING_BALL_LAST_Y, y.coerceAtLeast(0))
            .apply()
    }

    fun getFloatingBallAppearanceMode(): FloatingBallAppearanceMode {
        return FloatingBallAppearanceMode.fromValue(
            prefs.getString(KEY_FLOATING_BALL_APPEARANCE_MODE, FloatingBallAppearanceMode.THEME.value)
        )
    }

    fun setFloatingBallAppearanceMode(mode: FloatingBallAppearanceMode) {
        prefs.edit().putString(KEY_FLOATING_BALL_APPEARANCE_MODE, mode.value).apply()
    }

    fun getFloatingBallCustomImageUri(): String? {
        return prefs.getString(KEY_FLOATING_BALL_CUSTOM_IMAGE_URI, null)
            ?.takeIf { it.isNotBlank() }
    }

    fun setFloatingBallCustomImageUri(uri: String?) {
        prefs.edit().putString(KEY_FLOATING_BALL_CUSTOM_IMAGE_URI, uri?.takeIf { it.isNotBlank() }).apply()
    }

    fun hasSeenHomeOnboardingGuide(): Boolean {
        return prefs.getBoolean(KEY_ONBOARDING_HOME_GUIDE_SEEN, false)
    }

    fun setHomeOnboardingGuideSeen(seen: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDING_HOME_GUIDE_SEEN, seen).apply()
    }

    fun hasSeenFloatingBallHint(): Boolean {
        return prefs.getBoolean(KEY_ONBOARDING_FLOATING_BALL_HINT_SEEN, false)
    }

    fun setFloatingBallHintSeen(seen: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDING_FLOATING_BALL_HINT_SEEN, seen).apply()
    }

    fun hasSeenPinOverlayHint(): Boolean {
        return prefs.getBoolean(KEY_ONBOARDING_PIN_OVERLAY_HINT_SEEN, false)
    }

    fun setPinOverlayHintSeen(seen: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDING_PIN_OVERLAY_HINT_SEEN, seen).apply()
    }

    fun hasSeenEditorHint(): Boolean {
        return prefs.getBoolean(KEY_ONBOARDING_EDITOR_HINT_SEEN, false)
    }

    fun setEditorHintSeen(seen: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDING_EDITOR_HINT_SEEN, seen).apply()
    }

    fun getLocalTranslationTargetLanguageTag(): String {
        return prefs.getString(KEY_LOCAL_TRANSLATION_TARGET_LANGUAGE, "en") ?: "en"
    }

    fun setLocalTranslationTargetLanguageTag(languageTag: String) {
        prefs.edit().putString(KEY_LOCAL_TRANSLATION_TARGET_LANGUAGE, languageTag.ifBlank { "en" }).apply()
    }

    fun isLocalTranslationDownloadOnWifiOnly(): Boolean {
        return prefs.getBoolean(KEY_LOCAL_TRANSLATION_WIFI_ONLY, true)
    }

    fun setLocalTranslationDownloadOnWifiOnly(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LOCAL_TRANSLATION_WIFI_ONLY, enabled).apply()
    }

    fun getCloudTranslationProvider(): CloudTranslationProvider {
        return when (prefs.getString(KEY_CLOUD_TRANSLATION_PROVIDER, CloudTranslationProvider.NONE.name)) {
            CloudTranslationProvider.BAIDU.name -> CloudTranslationProvider.BAIDU
            CloudTranslationProvider.YOUDAO.name -> CloudTranslationProvider.YOUDAO
            else -> CloudTranslationProvider.NONE
        }
    }

    fun setCloudTranslationProvider(provider: CloudTranslationProvider) {
        prefs.edit().putString(KEY_CLOUD_TRANSLATION_PROVIDER, provider.name).apply()
    }

    fun getBaiduTranslationAppId(): String {
        return prefs.getString(KEY_BAIDU_TRANSLATION_APP_ID, "") ?: ""
    }

    fun getBaiduTranslationSecretKey(): String {
        return prefs.getString(KEY_BAIDU_TRANSLATION_SECRET_KEY, "") ?: ""
    }

    fun setBaiduTranslationCredentials(appId: String, secretKey: String) {
        prefs.edit()
            .putString(KEY_BAIDU_TRANSLATION_APP_ID, appId.trim())
            .putString(KEY_BAIDU_TRANSLATION_SECRET_KEY, secretKey.trim())
            .apply()
    }

    fun getYoudaoTranslationAppKey(): String {
        return prefs.getString(KEY_YOUDAO_TRANSLATION_APP_KEY, "") ?: ""
    }

    fun getYoudaoTranslationAppSecret(): String {
        return prefs.getString(KEY_YOUDAO_TRANSLATION_APP_SECRET, "") ?: ""
    }

    fun setYoudaoTranslationCredentials(appKey: String, appSecret: String) {
        prefs.edit()
            .putString(KEY_YOUDAO_TRANSLATION_APP_KEY, appKey.trim())
            .putString(KEY_YOUDAO_TRANSLATION_APP_SECRET, appSecret.trim())
            .apply()
    }

    fun clearLegacyTranslationCredentials() {
        prefs.edit()
            .remove(KEY_BAIDU_TRANSLATION_APP_ID)
            .remove(KEY_BAIDU_TRANSLATION_SECRET_KEY)
            .remove(KEY_YOUDAO_TRANSLATION_APP_KEY)
            .remove(KEY_YOUDAO_TRANSLATION_APP_SECRET)
            .apply()
    }

    fun getLastAutoUpdateCheckAtMs(): Long {
        return prefs.getLong(KEY_LAST_AUTO_UPDATE_CHECK_AT_MS, 0L)
    }

    fun setLastAutoUpdateCheckAtMs(timestampMs: Long) {
        prefs.edit().putLong(KEY_LAST_AUTO_UPDATE_CHECK_AT_MS, timestampMs.coerceAtLeast(0L)).apply()
    }

    fun getIgnoredUpdateVersionTag(): String? {
        return prefs.getString(KEY_IGNORED_UPDATE_VERSION_TAG, null)?.trim()?.takeIf { it.isNotBlank() }
    }

    fun setIgnoredUpdateVersionTag(versionTag: String?) {
        val clean = versionTag?.trim()?.takeIf { it.isNotBlank() }
        prefs.edit().apply {
            if (clean == null) {
                remove(KEY_IGNORED_UPDATE_VERSION_TAG)
            } else {
                putString(KEY_IGNORED_UPDATE_VERSION_TAG, clean)
            }
        }.apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    private fun getStoredColorList(key: String): List<Int> {
        val raw = prefs.getString(key, "") ?: ""
        return raw.split(',')
            .mapNotNull { value ->
                value.trim()
                    .takeIf { it.isNotEmpty() }
                    ?.toLongOrNull(16)
                    ?.toInt()
            }
            .take(MAX_EDITOR_COLOR_SWATCHES)
    }

    private fun setStoredColorList(key: String, colors: List<Int>) {
        val serialized = colors
            .distinct()
            .take(MAX_EDITOR_COLOR_SWATCHES)
            .joinToString(",") { color ->
                String.format(Locale.US, "%08X", color)
            }
        prefs.edit().putString(key, serialized).apply()
    }

    companion object {
        internal fun forPreferences(prefs: SharedPreferences): CaptureFlowSettings {
            return CaptureFlowSettings(prefs)
        }

        private const val PREFS_NAME = "muding_capture_flow"
        private const val KEY_RESULT_ACTION = "result_action"
        private const val KEY_FLOATING_BALL_CLICK_ACTION = "floating_ball_click_action"
        private const val KEY_FAVORITE_EDITOR_COLORS = "favorite_editor_colors"
        private const val KEY_RECENT_EDITOR_COLORS = "recent_editor_colors"
        private const val KEY_PIN_SCALE_MODE = "pin_scale_mode"
        private const val KEY_MAX_SESSION_COUNT = "max_session_count"
        private const val KEY_RETAIN_DAYS = "retain_days"
        private const val KEY_PIN_SHADOW_ENABLED = "pin_shadow_enabled"
        private const val KEY_PIN_CORNER_RADIUS_DP = "pin_corner_radius_dp"
        private const val KEY_PIN_HISTORY_ENABLED = "pin_history_enabled"
        private const val KEY_MAX_PIN_HISTORY_COUNT = "max_pin_history_count"
        private const val KEY_PIN_HISTORY_RETAIN_DAYS = "pin_history_retain_days"
        private const val KEY_FLOATING_BALL_ENABLED = "floating_ball_enabled"
        private const val KEY_FLOATING_BALL_SIZE_DP = "floating_ball_size_dp"
        private const val KEY_FLOATING_BALL_OPACITY = "floating_ball_opacity"
        private const val KEY_FLOATING_BALL_THEME = "floating_ball_theme"
        private const val KEY_FLOATING_BALL_LAST_X = "floating_ball_last_x"
        private const val KEY_FLOATING_BALL_LAST_Y = "floating_ball_last_y"
        private const val KEY_FLOATING_BALL_APPEARANCE_MODE = "floating_ball_appearance_mode"
        private const val KEY_FLOATING_BALL_CUSTOM_IMAGE_URI = "floating_ball_custom_image_uri"
        private const val KEY_ONBOARDING_HOME_GUIDE_SEEN = "onboarding_home_guide_seen"
        private const val KEY_ONBOARDING_FLOATING_BALL_HINT_SEEN = "onboarding_floating_ball_hint_seen"
        private const val KEY_ONBOARDING_PIN_OVERLAY_HINT_SEEN = "onboarding_pin_overlay_hint_seen"
        private const val KEY_ONBOARDING_EDITOR_HINT_SEEN = "onboarding_editor_hint_seen"
        private const val KEY_LOCAL_TRANSLATION_TARGET_LANGUAGE = "local_translation_target_language"
        private const val KEY_LOCAL_TRANSLATION_WIFI_ONLY = "local_translation_wifi_only"
        private const val KEY_CLOUD_TRANSLATION_PROVIDER = "cloud_translation_provider"
        private const val KEY_BAIDU_TRANSLATION_APP_ID = "baidu_translation_app_id"
        private const val KEY_BAIDU_TRANSLATION_SECRET_KEY = "baidu_translation_secret_key"
        private const val KEY_YOUDAO_TRANSLATION_APP_KEY = "youdao_translation_app_key"
        private const val KEY_YOUDAO_TRANSLATION_APP_SECRET = "youdao_translation_app_secret"
        private const val KEY_LAST_AUTO_UPDATE_CHECK_AT_MS = "last_auto_update_check_at_ms"
        private const val KEY_IGNORED_UPDATE_VERSION_TAG = "ignored_update_version_tag"
        private const val MAX_EDITOR_COLOR_SWATCHES = 3
    }
}
