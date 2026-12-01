package com.sujanix.wallet.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sujanix.wallet.R
import com.sujanix.wallet.ui.theme.SxColors

val ScreenPadding = 22.dp

/**
 * A column that fills the screen (so weighted spacers work) but scrolls when the
 * content is taller than the viewport, e.g. on small phones or with large fonts.
 */
@Composable
fun FillScrollColumn(
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(modifier) {
        val minHeight = maxHeight
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(min = minHeight),
                horizontalAlignment = horizontalAlignment,
                content = content,
            )
        }
    }
}

// ------------------------------------------------------------------ Brand

@Composable
fun SujanixLogo(modifier: Modifier = Modifier, height: Dp = 120.dp) {
    Image(
        painter = painterResource(R.drawable.logo_full),
        contentDescription = "Sujanix — Expertise & Beyond",
        modifier = modifier.height(height),
    )
}

@Composable
fun Eyebrow(text: String, color: Color = SxColors.OrangeText, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 13.sp, letterSpacing = 0.16.sp * 10),
        color = color,
        modifier = modifier,
    )
}

// ------------------------------------------------------------------ Buttons

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    container: Color = SxColors.Magenta,
    content: Color = Color.White,
    leadingIcon: ImageVector? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    Button(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        enabled = enabled && !loading,
        interactionSource = interaction,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .scale(if (pressed) 0.985f else 1f),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = content,
            disabledContainerColor = if (loading) container else SxColors.Disabled,
            disabledContentColor = if (loading) content else SxColors.DisabledText,
        ),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(color = content, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
        } else {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge.copy(fontSize = 17.sp))
        }
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = SxColors.Ink,
    borderColor: Color = SxColors.Border,
    height: Dp = 56.dp,
    leadingIcon: ImageVector? = null,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(height),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor, containerColor = Color.Transparent),
        contentPadding = PaddingValues(horizontal = 12.dp),
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge.copy(fontSize = 17.sp))
    }
}

@Composable
fun TextAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = SxColors.Magenta) {
    Text(
        text = text,
        color = color,
        style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
    )
}

// ------------------------------------------------------------------ Headers

@Composable
fun BackButton(onBack: () -> Unit, tint: Color = SxColors.Ink) {
    IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
        Icon(
            Icons.AutoMirrored.Rounded.ArrowBackIos,
            contentDescription = "Back",
            tint = tint,
            modifier = Modifier.size(20.dp).padding(start = 4.dp),
        )
    }
}

@Composable
fun StepHeader(step: Int, total: Int, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 10.dp, top = 8.dp)) {
            BackButton(onBack)
            Spacer(Modifier.width(6.dp))
            Text(
                "Step $step of $total",
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = SxColors.TextSecondary,
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 14.dp),
        ) {
            repeat(total) { i ->
                val color by animateColorAsState(
                    if (i < step) SxColors.Magenta else SxColors.BorderSubtle,
                    animationSpec = tween(450),
                    label = "step",
                )
                Box(
                    Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(color),
                )
            }
        }
    }
}

@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().height(56.dp).padding(start = if (onBack != null) 10.dp else ScreenPadding, end = 10.dp),
    ) {
        if (onBack != null) {
            BackButton(onBack)
            Spacer(Modifier.width(6.dp))
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = SxColors.Ink, modifier = Modifier.weight(1f))
        actions()
    }
}

@Composable
fun ScreenTitle(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.headlineMedium.copy(fontSize = 27.sp, lineHeight = 33.sp), color = SxColors.Ink)
        if (subtitle != null) {
            Spacer(Modifier.height(8.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = SxColors.TextSecondary)
        }
    }
}

// ------------------------------------------------------------------ Inputs

@Composable
fun FieldLabel(text: String, optional: Boolean = false) {
    Row {
        Text(text, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), color = SxColors.Ink)
        if (optional) {
            Text(" (optional)", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp), color = SxColors.TextSecondary)
        }
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
fun sxFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = SxColors.Magenta,
    unfocusedBorderColor = SxColors.Border,
    errorBorderColor = SxColors.Error,
    focusedContainerColor = Color.White,
    unfocusedContainerColor = Color.White,
    errorContainerColor = Color.White,
    disabledContainerColor = SxColors.Background,
    disabledBorderColor = SxColors.Border,
    disabledTextColor = SxColors.Ink,
    cursorColor = SxColors.Magenta,
    focusedTextColor = SxColors.Ink,
    unfocusedTextColor = SxColors.Ink,
    focusedPlaceholderColor = SxColors.TextTertiary,
    unfocusedPlaceholderColor = SxColors.TextTertiary,
)

@Composable
fun SxTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    optional: Boolean = false,
    placeholder: String? = null,
    helper: String? = null,
    error: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: androidx.compose.ui.text.input.ImeAction = androidx.compose.ui.text.input.ImeAction.Next,
    capitalization: androidx.compose.ui.text.input.KeyboardCapitalization = androidx.compose.ui.text.input.KeyboardCapitalization.None,
    singleLine: Boolean = true,
    minLines: Int = 1,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column(modifier) {
        if (label != null) FieldLabel(label, optional)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().semantics { if (label != null) contentDescription = label },
            placeholder = placeholder?.let { { Text(it, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp)) } },
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, color = SxColors.Ink),
            isError = error != null,
            singleLine = singleLine,
            minLines = minLines,
            enabled = enabled,
            readOnly = readOnly,
            shape = RoundedCornerShape(12.dp),
            colors = sxFieldColors(),
            visualTransformation = visualTransformation,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction, capitalization = capitalization),
            keyboardActions = keyboardActions,
            leadingIcon = leading,
            trailingIcon = trailing,
        )
        when {
            error != null -> HelperText(error, SxColors.Error)
            helper != null -> HelperText(helper, SxColors.TextSecondary)
        }
    }
}

@Composable
fun HelperText(text: String, color: Color) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
        color = color,
        modifier = Modifier.padding(top = 7.dp),
    )
}

// ------------------------------------------------------------------ PIN / OTP

@Composable
fun PinBoxes(
    length: Int,
    value: String,
    modifier: Modifier = Modifier,
    masked: Boolean = false,
    active: Boolean = true,
    error: Boolean = false,
    boxHeight: Dp = 64.dp,
    spacing: Dp = 12.dp,
    onClick: (() -> Unit)? = null,
) {
    val shake = remember { Animatable(0f) }
    LaunchedEffect(error) {
        if (error) {
            for (offset in listOf(14f, -12f, 9f, -6f, 3f, 0f)) {
                shake.animateTo(offset, spring(stiffness = Spring.StiffnessHigh))
            }
        }
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(spacing),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { translationX = shake.value * density }
            .then(if (onClick != null) Modifier.clickable(interactionSource = null, indication = null, onClick = onClick) else Modifier),
    ) {
        repeat(length) { i ->
            val focused = active && i == value.length.coerceAtMost(length - 1) && value.length < length
            val border by animateColorAsState(
                when {
                    error -> SxColors.Error
                    focused -> SxColors.Magenta
                    else -> SxColors.Border
                },
                label = "pinBorder",
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(boxHeight)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .border(if (focused || error) 2.dp else 1.5.dp, border, RoundedCornerShape(12.dp)),
            ) {
                val ch = value.getOrNull(i)
                if (ch != null) {
                    if (masked) {
                        Box(Modifier.size(13.dp).clip(CircleShape).background(SxColors.Ink))
                    } else {
                        Text(ch.toString(), style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Medium), color = SxColors.Ink)
                    }
                }
            }
        }
    }
}

/** On-screen numeric keypad used by OTP, MPIN and login screens. */
@Composable
fun NumericKeypad(
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .background(SxColors.KeypadBg)
            .padding(horizontal = 10.dp)
            .padding(top = 10.dp, bottom = 8.dp)
            .navigationBarsPadding(),
    ) {
        val rows = listOf("123", "456", "789", " 0<")
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    Box(Modifier.weight(1f).height(58.dp)) {
                        when (key) {
                            ' ' -> Unit
                            '<' -> KeypadKey(
                                enabled = enabled,
                                onClick = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onBackspace() },
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Delete", tint = SxColors.Ink, modifier = Modifier.size(24.dp))
                            }
                            else -> KeypadKey(
                                enabled = enabled,
                                onClick = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onDigit(key) },
                            ) {
                                Text(key.toString(), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Normal, fontSize = 26.sp), color = SxColors.Ink)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeypadKey(enabled: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val bg by animateColorAsState(if (pressed) SxColors.BorderSubtle else SxColors.KeypadKey, label = "key")
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, onClick = onClick),
    ) { content() }
}

// ------------------------------------------------------------------ Surfaces

@Composable
fun SxCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    background: Color = Color.White,
    border: Color = SxColors.BorderSubtle,
    radius: Dp = 18.dp,
    padding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(radius))
            .background(background)
            .border(1.5.dp, border, RoundedCornerShape(radius))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        content = content,
    )
}

@Composable
fun IconBadge(icon: ImageVector, tint: Color, background: Color, size: Dp = 44.dp, iconSize: Dp = 22.dp, radius: Dp = 12.dp) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(size).clip(RoundedCornerShape(radius)).background(background),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

@Composable
fun Avatar(initials: String, size: Dp = 52.dp, onClick: (() -> Unit)? = null) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(SxColors.MagentaTint)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Text(initials, color = SxColors.Magenta, style = MaterialTheme.typography.titleMedium.copy(fontSize = (size.value * 0.36f).sp, fontWeight = FontWeight.Bold))
    }
}

@Composable
fun StatusDot(color: Color, size: Dp = 10.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

enum class BannerTone { Info, Warning, Error, Success }

@Composable
fun Banner(text: String, tone: BannerTone = BannerTone.Warning, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    val (bg, fg, icon) = when (tone) {
        BannerTone.Warning -> Triple(SxColors.WarningTint, SxColors.OrangeText, Icons.Rounded.Info)
        BannerTone.Error -> Triple(SxColors.ErrorTint, SxColors.Error, Icons.Rounded.Info)
        BannerTone.Success -> Triple(SxColors.SuccessTint, SxColors.SuccessText, Icons.Rounded.CheckCircle)
        BannerTone.Info -> Triple(SxColors.MagentaTint, SxColors.Magenta, Icons.Rounded.Info)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp).padding(top = 1.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp, lineHeight = 21.sp), color = fg)
            if (action != null) {
                Spacer(Modifier.height(6.dp))
                action()
            }
        }
    }
}

@Composable
fun KeyValueRow(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = SxColors.Ink, emphasize: Boolean = false) {
    Row(modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.Top) {
        Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp), color = SxColors.TextSecondary, modifier = Modifier.weight(0.45f))
        Text(
            value,
            style = if (emphasize) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Medium),
            color = valueColor,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.55f),
        )
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, message: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        IconBadge(icon, SxColors.Magenta, SxColors.MagentaTint, size = 56.dp, iconSize = 28.dp, radius = 18.dp)
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = SxColors.Ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = SxColors.TextSecondary, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            action()
        }
    }
}
