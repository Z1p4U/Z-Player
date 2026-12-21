package com.zplayer.offline.ui.screens.player

import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val playerAccent = Color(0xFF8CC9FF)
private val labelShadow = Shadow(Color.Black, Offset(0f, 1f), 5f)

private fun View.pulseButtonHint() {
    // The touch usage below lets Android apply the user's haptic preference.
    if (!isHapticFeedbackEnabled) return
    val vibrator = context.getSystemService(Vibrator::class.java) ?: return
    if (!vibrator.hasVibrator()) return
    val pulse = VibrationEffect.createOneShot(1L, 96)
    if (Build.VERSION.SDK_INT >= 33) {
        vibrator.vibrate(pulse, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
    } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(pulse, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).build())
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlayerHintButton(
    label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
    onHold: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val state = rememberTooltipState(isPersistent = true)
    val pressed by interaction.collectIsPressedAsState()
    LaunchedEffect(pressed, state.isVisible) {
        if (!pressed && state.isVisible) {
            delay(800)
            state.dismiss()
        }
    }
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    Box(modifier) {
        TooltipBox(
            positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
            tooltip = { PlainTooltip { Text(label) } },
            state = state, enableUserInput = false, focusable = false,
        ) {
            Box(Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .combinedClickable(
                    enabled = enabled, interactionSource = interaction, indication = ripple(),
                    role = Role.Button, hapticFeedbackEnabled = false,
                    onClick = onClick, onLongClickLabel = if (onHold == null) "Show button name" else "Choose playback order",
                    onLongClick = {
                        view.pulseButtonHint()
                        if (onHold != null) onHold() else scope.launch { state.show() }
                    },
                ), contentAlignment = Alignment.Center) { content() }
        }
    }
}

@Composable
internal fun PlayerControlButton(icon: ImageVector, label: String, onClick: () -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true, iconSize: Dp = 26.dp, onHold: (() -> Unit)? = null) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .85f else 1f, tween(if (pressed) 65 else 130), label = "Control press")
    PlayerHintButton(label, onClick, modifier, enabled, interaction, onHold) {
        Box(Modifier.size(48.dp).background(if (pressed) playerAccent.copy(alpha = .28f) else Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center) {
            Icon(icon, label, Modifier.size(iconSize).scale(scale),
                tint = when { !enabled -> Color.White.copy(alpha = .38f); pressed -> playerAccent; else -> Color.White })
        }
    }
}

@Composable
internal fun PlayerMenuText(text: String, style: TextStyle = MaterialTheme.typography.bodyLarge) {
    Text(text, style = style.copy(shadow = labelShadow), color = Color.White)
}

@Composable
internal fun PlayerMenuRow(label: String, checked: Boolean? = null, icon: ImageVector? = null,
    detail: String? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val selection = if (checked == null) Modifier else Modifier.semantics { selected = checked }
    Row(Modifier.fillMaxWidth().then(selection).clickable(enabled = enabled, onClick = onClick)
        .heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(22.dp), tint = Color.White)
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge.copy(shadow = labelShadow),
                color = Color.White.copy(alpha = if (enabled) 1f else .52f))
            if (detail != null) PlayerMenuText(detail, MaterialTheme.typography.bodySmall)
        }
        if (checked == true) Icon(Icons.Default.Check, "Selected", tint = playerAccent)
    }
}

@Composable
internal fun PlayerSideMenu(menu: PlayerTool?, dismiss: () -> Unit, content: @Composable ColumnScope.(PlayerTool) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.CenterRight) {
        if (menu != null) Box(Modifier.fillMaxSize()
            .clickable(
            interactionSource = remember { MutableInteractionSource() }, indication = null,
            onClickLabel = "Dismiss player menu", onClick = dismiss))
        val width = (maxWidth * .44f).coerceIn(320.dp.coerceAtMost(maxWidth), 440.dp)
        AnimatedContent(menu, modifier = Modifier.width(width).fillMaxHeight(), transitionSpec = {
            (slideInHorizontally(tween(220)) { it } + fadeIn(tween(100))) togetherWith
                (slideOutHorizontally(tween(160)) { it } + fadeOut(tween(140)))
        }, contentAlignment = AbsoluteAlignment.CenterRight, label = "Player side menu") { displayed ->
            if (displayed != null) {
                Surface(Modifier.width(width).fillMaxHeight().semantics { paneTitle = displayed.label },
                    color = Color.Black.copy(alpha = .20f), contentColor = Color.White) {
                    Column(Modifier.background(androidx.compose.ui.graphics.Brush.horizontalGradient(
                        0f to Color.Transparent, .38f to Color.Black.copy(.22f), 1f to Color.Black.copy(.34f)))
                        .windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 8.dp)) {
                        Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(displayed.label, Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.titleLarge.copy(shadow = labelShadow))
                            PlayerHintButton("Close player menu", dismiss) { Icon(Icons.Default.Close, "Close player menu") }
                        }
                        HorizontalDivider(color = Color.White.copy(.16f))
                        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) { content(displayed) }
                    }
                }
            }
        }
    }
}
