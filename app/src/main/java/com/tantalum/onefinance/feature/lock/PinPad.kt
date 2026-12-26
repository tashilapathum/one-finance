package com.tantalum.onefinance.feature.lock

import androidx.compose.ui.graphics.Color
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tantalum.onefinance.R
import com.tantalum.onefinance.core.designsystem.AmountStyles
import com.tantalum.onefinance.core.designsystem.Motion
import com.tantalum.onefinance.core.designsystem.pressScale

const val PIN_LENGTH = 4

/** Dots that fill as digits are typed and shake when [errorTick] changes. */
@Composable
fun PinDots(length: Int, errorTick: Int) {
    val shake = remember { Animatable(0f) }
    LaunchedEffect(errorTick) {
        if (errorTick > 0) for (x in listOf(-16f, 14f, -10f, 6f, 0f)) shake.animateTo(x, tween(60))
    }
    Row(Modifier.graphicsLayer { translationX = shake.value }, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        repeat(PIN_LENGTH) { i ->
            val filled = i < length
            val scale by animateFloatAsState(if (filled) 1.15f else 1f, Motion.pressSpring(), label = "dot")
            val color by animateColorAsState(
                if (errorTick > 0 && length == 0) MaterialTheme.colorScheme.error
                else if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, Motion.standard(Motion.QUICK), label = "dotc")
            Box(Modifier.size(14.dp).graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape).background(color))
        }
    }
}

@Composable
fun PinPad(onDigit: (Char) -> Unit, onDelete: () -> Unit, onBiometric: (() -> Unit)? = null) {
    val haptic = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        listOf("123", "456", "789").forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                row.forEach { d -> PadKey({ haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap); onDigit(d) }) { Text(d.toString(), style = AmountStyles.large) } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            if (onBiometric != null) PadKey(onBiometric, plain = true) { Icon(Icons.Rounded.Fingerprint, stringResource(R.string.use_biometric), Modifier.size(28.dp)) }
            else Spacer(Modifier.size(76.dp))
            PadKey({ haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap); onDigit('0') }) { Text("0", style = AmountStyles.large) }
            PadKey(onDelete, plain = true) { Icon(Icons.AutoMirrored.Rounded.Backspace, stringResource(R.string.delete), Modifier.size(24.dp)) }
        }
    }
}

@Composable
private fun PadKey(onClick: () -> Unit, plain: Boolean = false, content: @Composable () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Surface(onClick = onClick, shape = CircleShape, interactionSource = interaction,
        color = if (plain) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.size(76.dp).pressScale(interaction, 0.92f)) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}
