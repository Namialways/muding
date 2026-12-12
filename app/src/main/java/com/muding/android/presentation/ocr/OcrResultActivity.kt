package com.muding.android.presentation.ocr

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.muding.android.app.AppGraph
import com.muding.android.core.model.PinSourceType
import com.muding.android.data.settings.AppSettingsRepository
import com.muding.android.data.settings.CloudTranslationProvider
import com.muding.android.data.settings.TranslationSettings
import com.muding.android.domain.usecase.CaptureResultAction
import com.muding.android.feature.pin.creation.PinCreationCoordinator
import com.muding.android.feature.translation.LocalTranslationModelManager
import com.muding.android.feature.translation.TranslationEngine
import com.muding.android.feature.translation.TranslationErrorMessages
import com.muding.android.feature.translation.TranslationException
import com.muding.android.feature.translation.TranslationFailureType
import com.muding.android.feature.translation.TranslationLanguageCatalog
import com.muding.android.feature.translation.TranslationLanguageOption
import com.muding.android.feature.translation.TranslationResult
import com.muding.android.presentation.theme.MudingTheme
import com.muding.android.presentation.translation.TranslationSettingsActivity
import com.muding.android.service.FloatingBallService
import kotlinx.coroutines.launch

internal sealed interface OcrTranslationFeedback {
    data object Idle : OcrTranslationFeedback
    data class Translating(val label: String = "正在翻译...") : OcrTranslationFeedback
    data class MissingLocalModels(
        val missingLanguageTags: List<String>,
        val detailMessage: String
    ) : OcrTranslationFeedback
    data class DownloadingModels(val statusLabel: String) : OcrTranslationFeedback
    data class Error(val message: String) : OcrTranslationFeedback
}

class OcrResultActivity : ComponentActivity() {

    private lateinit var pinCreationCoordinator: PinCreationCoordinator
    private lateinit var settingsRepository: AppSettingsRepository
    private lateinit var localTranslationEngine: TranslationEngine
    private lateinit var cloudTranslationEngine: TranslationEngine
    private lateinit var localTranslationModelManager: LocalTranslationModelManager
    private val finishToBackground: Boolean
        get() = intent.getBooleanExtra(EXTRA_FINISH_TO_BACKGROUND, false)
    private val restoreFloatingBall: Boolean
        get() = intent.getBooleanExtra(EXTRA_RESTORE_FLOATING_BALL, false)
    private val floatingBallRestorePolicy by lazy {
        OcrResultFloatingBallRestorePolicy(
            shouldRestoreFloatingBall = restoreFloatingBall,
            restoreFloatingBall = {
                startService(FloatingBallService.createRestoreVisibilityIntent(this))
            }
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pinCreationCoordinator = AppGraph.pinCreationCoordinator(this)
        settingsRepository = AppGraph.appSettingsRepository(this)
        localTranslationEngine = AppGraph.localTranslationEngine()
        cloudTranslationEngine = AppGraph.cloudTranslationEngine(this)
        localTranslationModelManager = AppGraph.localTranslationModelManager()
        val initialText = intent.getStringExtra(EXTRA_RECOGNIZED_TEXT).orEmpty()
        val initialTargetLanguageTag = settingsRepository.getTranslationSettings().localTargetLanguageTag
        val initialAutoTranslate = intent.getBooleanExtra(EXTRA_AUTO_TRANSLATE, false)

        if (initialText.isBlank()) {
            Toast.makeText(this, "OCR 结果为空", Toast.LENGTH_SHORT).show()
            finishFlow()
            return
        }

        setContent {
            MudingTheme {
                OcrResultScreen(
                    initialText = initialText,
                    initialTargetLanguageTag = initialTargetLanguageTag,
                    initialAutoTranslate = initialAutoTranslate,
                    onCreateTextPin = { text -> createTextPin(text) },
                    onCopyText = { text, message -> copyText(text, message) },
                    onTranslate = { text, targetLanguageTag, onFeedback, onSuccess ->
                        executeTranslation(
                            text = text,
                            targetLanguageTag = targetLanguageTag,
                            onFeedback = onFeedback,
                            onSuccess = onSuccess
                        )
                    },
                    onDownloadModelsAndTranslate = { text, targetLanguageTag, missingTags, onFeedback, onSuccess ->
                        downloadMissingModelsAndTranslate(
                            text = text,
                            targetLanguageTag = targetLanguageTag,
                            missingTags = missingTags,
                            onFeedback = onFeedback,
                            onSuccess = onSuccess
                        )
                    },
                    onOpenTranslationSettings = {
                        startActivity(Intent(this, TranslationSettingsActivity::class.java))
                    },
                    onClose = { finishFlow() }
                )
            }
        }
    }

    private fun createTextPin(text: String) {
        lifecycleScope.launch {
            try {
                pinCreationCoordinator.launchFromSource(
                    context = this@OcrResultActivity,
                    source = pinCreationCoordinator.createTextSource(
                        sourceType = PinSourceType.OCR_TEXT,
                        text = text
                    ),
                    forcedResultAction = CaptureResultAction.PIN_DIRECTLY
                )
                finishFlow()
            } catch (e: Exception) {
                Toast.makeText(
                    this@OcrResultActivity,
                    "创建文字贴图失败：${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun copyText(text: String, toastMessage: String = "已复制文本") {
        val clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboardManager.setPrimaryClip(ClipData.newPlainText("ocr_text", text))
        Toast.makeText(this, toastMessage, Toast.LENGTH_SHORT).show()
    }

    private fun executeTranslation(
        text: String,
        targetLanguageTag: String,
        onFeedback: (OcrTranslationFeedback) -> Unit,
        onSuccess: (String) -> Unit
    ) {
        val normalizedText = text.trim()
        if (normalizedText.isBlank()) {
            onFeedback(OcrTranslationFeedback.Error("没有可翻译的文本"))
            return
        }
        val settings = settingsRepository.getTranslationSettings()
        val translationEngine = resolveOcrTranslationEngine(
            settings = settings,
            localEngine = localTranslationEngine,
            cloudEngine = cloudTranslationEngine
        )
        onFeedback(OcrTranslationFeedback.Translating())
        lifecycleScope.launch {
            try {
                val result = translateOcrTextWithTarget(normalizedText, targetLanguageTag, translationEngine)
                onSuccess(result.translatedText)
                onFeedback(OcrTranslationFeedback.Idle)
            } catch (e: TranslationException) {
                if (e.type == TranslationFailureType.LOCAL_MODEL_MISSING &&
                    e.missingLanguageTags.isNotEmpty()
                ) {
                    onFeedback(
                        OcrTranslationFeedback.MissingLocalModels(
                            missingLanguageTags = e.missingLanguageTags,
                            detailMessage = formatMissingModelPrompt(e.missingLanguageTags)
                        )
                    )
                } else {
                    val message = TranslationErrorMessages.resolve(e)
                    onFeedback(OcrTranslationFeedback.Error(message))
                }
            } catch (e: Exception) {
                val message = TranslationErrorMessages.resolve(e)
                onFeedback(OcrTranslationFeedback.Error(message))
            }
        }
    }

    private fun downloadMissingModelsAndTranslate(
        text: String,
        targetLanguageTag: String,
        missingTags: List<String>,
        onFeedback: (OcrTranslationFeedback) -> Unit,
        onSuccess: (String) -> Unit
    ) {
        if (missingTags.isEmpty()) {
            executeTranslation(text, targetLanguageTag, onFeedback, onSuccess)
            return
        }
        lifecycleScope.launch {
            try {
                missingTags.forEach { tag ->
                    val langName = TranslationLanguageCatalog.findByAppTag(tag).displayName
                    onFeedback(
                        OcrTranslationFeedback.DownloadingModels("正在下载 $langName 离线模型（约 30MB）...")
                    )
                    // 用户在结果页主动点击下载并翻译，直接允许当前网络下载，避免因“仅 Wi-Fi”无声卡住
                    localTranslationModelManager.download(languageTag = tag, wifiOnly = false)
                }
                executeTranslation(text, targetLanguageTag, onFeedback, onSuccess)
            } catch (e: Exception) {
                val errorMessage = TranslationErrorMessages.resolve(e)
                onFeedback(OcrTranslationFeedback.Error("模型下载失败：$errorMessage"))
            }
        }
    }

    override fun onStop() {
        super.onStop()
        floatingBallRestorePolicy.onStop(isChangingConfigurations)
    }

    private fun finishFlow() {
        floatingBallRestorePolicy.restoreNow()
        if (finishToBackground) {
            moveTaskToBack(true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                finishAndRemoveTask()
            } else {
                finish()
            }
            return
        }
        finish()
    }

    companion object {
        const val EXTRA_RECOGNIZED_TEXT = "extra_recognized_text"
        const val EXTRA_AUTO_TRANSLATE = "extra_auto_translate"
        const val EXTRA_FINISH_TO_BACKGROUND = "extra_finish_to_background"
        const val EXTRA_RESTORE_FLOATING_BALL = "extra_restore_floating_ball"
    }
}

internal fun resolveOcrTranslationEngine(
    settings: TranslationSettings,
    localEngine: TranslationEngine,
    cloudEngine: TranslationEngine
): TranslationEngine {
    return if (settings.cloudProvider == CloudTranslationProvider.NONE) {
        localEngine
    } else {
        cloudEngine
    }
}

internal suspend fun translateOcrTextWithTarget(
    text: String,
    targetLanguageTag: String,
    engine: TranslationEngine
): TranslationResult {
    return engine.translate(text.trim(), targetLanguageTag)
}

internal fun shouldStartInitialAutoTranslate(
    initialAutoTranslate: Boolean,
    autoTranslateStarted: Boolean,
    text: String
): Boolean {
    return initialAutoTranslate && !autoTranslateStarted && text.isNotBlank()
}

internal fun canStartTranslation(
    sourceText: String,
    isTranslating: Boolean
): Boolean {
    return sourceText.isNotBlank() && !isTranslating
}

internal fun canActOnTranslatedText(
    translatedText: String,
    isTranslating: Boolean
): Boolean {
    return translatedText.isNotBlank() && !isTranslating
}

internal fun formatMissingModelPrompt(missingTags: List<String>): String {
    val names = missingTags
        .distinct()
        .map { TranslationLanguageCatalog.findByAppTag(it).displayName }
    if (names.isEmpty()) {
        return "缺少离线翻译模型（约 30MB）"
    }
    return "需要下载 ${names.joinToString("、")} 离线模型（约 30MB / 语言）"
}

internal class OcrResultFloatingBallRestorePolicy(
    private val shouldRestoreFloatingBall: Boolean,
    private val restoreFloatingBall: () -> Unit
) {
    private var hasRestored = false

    fun onStop(isChangingConfigurations: Boolean) {
        if (!isChangingConfigurations) {
            restoreNow()
        }
    }

    fun restoreNow() {
        if (!shouldRestoreFloatingBall || hasRestored) {
            return
        }
        hasRestored = true
        restoreFloatingBall()
    }
}

@Composable
private fun OcrResultScreen(
    initialText: String,
    initialTargetLanguageTag: String,
    initialAutoTranslate: Boolean,
    onCreateTextPin: (String) -> Unit,
    onCopyText: (String, String) -> Unit,
    onTranslate: (String, String, (OcrTranslationFeedback) -> Unit, (String) -> Unit) -> Unit,
    onDownloadModelsAndTranslate: (String, String, List<String>, (OcrTranslationFeedback) -> Unit, (String) -> Unit) -> Unit,
    onOpenTranslationSettings: () -> Unit,
    onClose: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var text by remember(initialText) { mutableStateOf(initialText) }
    var translatedText by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<OcrTranslationFeedback>(OcrTranslationFeedback.Idle) }
    var targetLanguageTag by remember(initialTargetLanguageTag) {
        mutableStateOf(TranslationLanguageCatalog.findByAppTag(initialTargetLanguageTag).appTag)
    }
    var autoTranslateStarted by remember(initialText, initialAutoTranslate) {
        mutableStateOf(false)
    }
    val targetLanguage = TranslationLanguageCatalog.findByAppTag(targetLanguageTag)
    val isBusy = feedback is OcrTranslationFeedback.Translating ||
        feedback is OcrTranslationFeedback.DownloadingModels

    fun triggerTranslate(sourceText: String, targetTag: String = targetLanguageTag) {
        if (!canStartTranslation(sourceText, isBusy)) {
            return
        }
        onTranslate(
            sourceText.trim(),
            targetTag,
            { nextFeedback -> feedback = nextFeedback },
            { resultText -> translatedText = resultText }
        )
    }

    LaunchedEffect(initialAutoTranslate, autoTranslateStarted, text, targetLanguageTag) {
        if (shouldStartInitialAutoTranslate(initialAutoTranslate, autoTranslateStarted, text)) {
            autoTranslateStarted = true
            triggerTranslate(text, targetLanguageTag)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // 极简顶栏：左关闭 + 标题 + 右设置
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose),
                shape = CircleShape,
                color = colorScheme.surface,
                border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.55f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "关闭",
                        tint = colorScheme.onSurface,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Text(
                text = "文字识别",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface
            )

            IconButton(onClick = onOpenTranslationSettings) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "翻译设置",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 原文卡片（无硬边框输入框，操作内嵌卡片右上角）
            OcrTextCard(
                label = "识别原文",
                value = text,
                onValueChange = { text = it },
                placeholder = "点击修正识别文字",
                actionsEnabled = text.isNotBlank(),
                onCopy = { onCopyText(text.trim(), "已复制原文") },
                onPin = { onCreateTextPin(text.trim()) }
            )

            // 翻译控制条（选语言 + 翻译合为极简一行）
            TranslationActionRow(
                selectedLanguage = targetLanguage,
                isBusy = isBusy,
                canTranslate = canStartTranslation(text, isBusy),
                onLanguageSelected = { option ->
                    targetLanguageTag = option.appTag
                    if (feedback is OcrTranslationFeedback.MissingLocalModels ||
                        feedback is OcrTranslationFeedback.Error
                    ) {
                        feedback = OcrTranslationFeedback.Idle
                    }
                    if (translatedText.isNotBlank() && !isBusy) {
                        triggerTranslate(text, option.appTag)
                    }
                },
                onTranslateClick = { triggerTranslate(text, targetLanguageTag) }
            )

            // 译文卡片（集成加载态、原地下载缺失模型、错误重试与译文编辑/复制/贴图）
            TranslationResultCard(
                translatedText = translatedText,
                onTranslatedTextChange = { translatedText = it },
                feedback = feedback,
                canActOnOutput = canActOnTranslatedText(translatedText, isBusy),
                onCopy = { onCopyText(translatedText.trim(), "已复制译文") },
                onPin = { onCreateTextPin(translatedText.trim()) },
                onDownloadMissingModels = { missingTags ->
                    onDownloadModelsAndTranslate(
                        text.trim(),
                        targetLanguageTag,
                        missingTags,
                        { nextFeedback -> feedback = nextFeedback },
                        { resultText -> translatedText = resultText }
                    )
                },
                onRetryTranslate = { triggerTranslate(text, targetLanguageTag) },
                onOpenTranslationSettings = onOpenTranslationSettings
            )
        }
    }
}

@Composable
private fun OcrTextCard(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    actionsEnabled: Boolean,
    onCopy: () -> Unit,
    onPin: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colorScheme.surface,
        border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CardHeaderBar(
                title = label,
                actionsEnabled = actionsEnabled,
                onCopy = onCopy,
                onPin = onPin
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp),
                color = colorScheme.outline.copy(alpha = 0.35f)
            )
            MinimalCardTextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = placeholder,
                minHeightDp = 128
            )
        }
    }
}

@Composable
private fun TranslationActionRow(
    selectedLanguage: TranslationLanguageOption,
    isBusy: Boolean,
    canTranslate: Boolean,
    onLanguageSelected: (TranslationLanguageOption) -> Unit,
    onTranslateClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "翻译至",
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant
            )
            Box {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { menuExpanded = true },
                    shape = RoundedCornerShape(999.dp),
                    color = colorScheme.surface,
                    border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = selectedLanguage.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            color = colorScheme.onSurface
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "选择目标语言",
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    TranslationLanguageCatalog.options.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option.displayName,
                                    color = if (option.appTag == selectedLanguage.appTag) {
                                        colorScheme.primary
                                    } else {
                                        colorScheme.onSurface
                                    }
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onLanguageSelected(option)
                            }
                        )
                    }
                }
            }
        }

        Button(
            onClick = onTranslateClick,
            enabled = canTranslate,
            shape = RoundedCornerShape(999.dp),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 9.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Translate,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (isBusy) "处理中..." else "翻译")
        }
    }
}

@Composable
private fun TranslationResultCard(
    translatedText: String,
    onTranslatedTextChange: (String) -> Unit,
    feedback: OcrTranslationFeedback,
    canActOnOutput: Boolean,
    onCopy: () -> Unit,
    onPin: () -> Unit,
    onDownloadMissingModels: (List<String>) -> Unit,
    onRetryTranslate: () -> Unit,
    onOpenTranslationSettings: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colorScheme.surface,
        border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CardHeaderBar(
                title = "译文",
                actionsEnabled = canActOnOutput,
                onCopy = onCopy,
                onPin = onPin
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp),
                color = colorScheme.outline.copy(alpha = 0.35f)
            )

            when (feedback) {
                is OcrTranslationFeedback.Translating -> {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = feedback.label,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                }

                is OcrTranslationFeedback.DownloadingModels -> {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = feedback.statusLabel,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                }

                is OcrTranslationFeedback.MissingLocalModels -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = feedback.detailMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onDownloadMissingModels(feedback.missingLanguageTags) },
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("下载并翻译")
                            }
                            TextButton(onClick = onOpenTranslationSettings) {
                                Text("改用云翻译")
                            }
                        }
                    }
                }

                is OcrTranslationFeedback.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = feedback.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.error
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = onRetryTranslate) {
                                Text("重试")
                            }
                            TextButton(onClick = onOpenTranslationSettings) {
                                Text("翻译设置")
                            }
                        }
                    }
                }

                OcrTranslationFeedback.Idle -> {
                    MinimalCardTextField(
                        value = translatedText,
                        onValueChange = onTranslatedTextChange,
                        placeholder = "点击上方「翻译」生成译文，可继续编辑",
                        minHeightDp = 128
                    )
                }
            }
        }
    }
}

@Composable
private fun CardHeaderBar(
    title: String,
    actionsEnabled: Boolean,
    onCopy: () -> Unit,
    onPin: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = colorScheme.onSurfaceVariant
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                modifier = Modifier
                    .alpha(if (actionsEnabled) 1f else 0.38f)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(enabled = actionsEnabled, onClick = onCopy),
                shape = RoundedCornerShape(999.dp),
                color = colorScheme.surfaceVariant.copy(alpha = 0.65f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "复制",
                        tint = colorScheme.onSurface,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "复制",
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onSurface
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .alpha(if (actionsEnabled) 1f else 0.38f)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(enabled = actionsEnabled, onClick = onPin),
                shape = RoundedCornerShape(999.dp),
                color = colorScheme.primaryContainer.copy(alpha = 0.85f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = "贴图",
                        tint = colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "贴图",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun MinimalCardTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    minHeightDp: Int
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minHeightDp.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = colorScheme.onSurface
            ),
            cursorBrush = SolidColor(colorScheme.primary)
        )
    }
}
