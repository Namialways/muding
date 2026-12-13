package com.muding.android.service

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.muding.android.domain.usecase.FloatingBallAppearanceMode
import com.muding.android.domain.usecase.FloatingBallTheme
import com.muding.android.presentation.theme.floatingBallThemeColors

internal data class FloatingBallAppearance(
    val sizeDp: Int,
    val opacity: Float,
    val iconSizeDp: Int,
    val dragBoundPx: Int,
    val theme: FloatingBallTheme,
    val appearanceMode: FloatingBallAppearanceMode,
    val customImageUri: String?
)

@Composable
internal fun FloatingBallContent(
    appearance: FloatingBallAppearance,
    isExpanded: Boolean,
    isHalfHidden: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onClickAction: () -> Unit,
    onInteraction: () -> Unit,
    onPositionChange: (Float, Float) -> Unit,
    onDragEnd: () -> Unit
) {
    Box(
        modifier = Modifier.pointerInput(Unit) {
            detectDragGestures(
                onDragStart = {
                    onInteraction()
                    onExpandedChange(false)
                },
                onDragEnd = { onDragEnd() },
                onDragCancel = { onDragEnd() },
                onDrag = { change, dragAmount ->
                    change.consume()
                    onPositionChange(dragAmount.x, dragAmount.y)
                }
            )
        }
    ) {
        FloatingBall(
            appearance = appearance,
            isHalfHidden = isHalfHidden,
            onLongClick = {
                onInteraction()
                onExpandedChange(!isExpanded)
            },
            onClick = {
                onInteraction()
                if (isExpanded) {
                    onExpandedChange(false)
                } else {
                    onClickAction()
                }
            }
        )
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun FloatingBall(
    appearance: FloatingBallAppearance,
    isHalfHidden: Boolean,
    onLongClick: () -> Unit,
    onClick: () -> Unit
) {
    val colors = floatingBallThemeColors(appearance.theme)
    val context = LocalContext.current
    var imageFailed by remember(appearance.appearanceMode, appearance.customImageUri) {
        mutableStateOf(false)
    }
    val showCustomImage = appearance.appearanceMode == FloatingBallAppearanceMode.CUSTOM_IMAGE &&
        !appearance.customImageUri.isNullOrBlank() &&
        !imageFailed
    val animatedAlpha by animateFloatAsState(
        targetValue = FloatingBallInitialPositioning.resolveDockedOpacity(
            baseOpacity = appearance.opacity,
            isHalfHidden = isHalfHidden
        ),
        animationSpec = tween(durationMillis = 260),
        label = "floating_ball_dock_alpha"
    )
    Surface(
        modifier = Modifier
            .size(appearance.sizeDp.dp)
            .clip(CircleShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = CircleShape,
        color = Color.Transparent,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .alpha(animatedAlpha),
            contentAlignment = Alignment.Center
        ) {
            if (showCustomImage) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(appearance.customImageUri)
                        .crossfade(false)
                        .build(),
                    contentDescription = "自定义悬浮球图片",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    onSuccess = { imageFailed = false },
                    onError = { imageFailed = true }
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(colors.start, colors.end)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Camera,
                        contentDescription = "截图",
                        tint = Color.White,
                        modifier = Modifier.size(appearance.iconSizeDp.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun FloatingMenu(
    modifier: Modifier = Modifier,
    activePinCount: Int = 0,
    onScreenshot: () -> Unit,
    onManagePins: () -> Unit,
    onGallery: () -> Unit,
    onClipboardText: () -> Unit,
    onOpenApp: () -> Unit,
    onDismissMenu: () -> Unit
) {
    Card(
        modifier = modifier
            .width(204.dp)
            .padding(4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            MenuButton(
                icon = Icons.Default.Camera,
                text = "截图",
                onClick = onScreenshot
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            MenuButton(
                icon = Icons.AutoMirrored.Filled.ViewList,
                text = if (activePinCount > 0) "贴图管理 ($activePinCount)" else "贴图管理",
                onClick = onManagePins
            )
            MenuButton(
                icon = Icons.Default.PhotoLibrary,
                text = "相册贴图",
                onClick = onGallery
            )
            MenuButton(
                icon = Icons.Default.ContentPaste,
                text = "剪贴板贴图",
                onClick = onClipboardText
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(
                    onClick = onOpenApp,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "打开幕钉",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("幕钉")
                }
                TextButton(
                    onClick = onDismissMenu,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "关闭菜单",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("关闭")
                }
            }
        }
    }
}

@Composable
private fun MenuButton(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = text, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Text(text)
        }
    }
}
