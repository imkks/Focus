package com.focus.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.focus.app.ui.theme.FocusPalette

enum class RegaMood {
    HAPPY,
    CHEERING,
    WORRIED,
}

/**
 * Tactile spring press micro-physics for quiet, intentional responsiveness.
 */
fun Modifier.bouncyClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.975f,
    haptic: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val hapticFeedback = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "bouncyScale",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = {
                if (haptic) {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            },
        )
}

@Composable
fun BentoCard(
    modifier: Modifier = Modifier,
    containerColor: Color = FocusPalette.CardSurface,
    borderColor: Color = FocusPalette.BorderHairline,
    cornerRadius: Dp = 24.dp,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    ambientGlowColor: Color? = null,
    ambientGlowAlignment: Alignment = Alignment.TopCenter,
    topAccentBrush: Brush? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val specularBorder = remember(borderColor) {
        if (borderColor == FocusPalette.BorderHairline) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.08f),
                    Color.White.copy(alpha = 0.035f),
                ),
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(borderColor.copy(alpha = 0.85f), borderColor.copy(alpha = 0.45f)),
            )
        }
    }

    val interactiveModifier = if (onClick != null) {
        Modifier.bouncyClickable(pressedScale = 0.985f, onClick = onClick)
    } else {
        Modifier
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(interactiveModifier),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, specularBorder),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (ambientGlowColor != null) {
                        Modifier.drawBehind {
                            val center = when (ambientGlowAlignment) {
                                Alignment.TopEnd -> Offset(size.width * 0.88f, size.height * 0.12f)
                                Alignment.TopStart -> Offset(size.width * 0.12f, size.height * 0.12f)
                                Alignment.BottomEnd -> Offset(size.width * 0.88f, size.height * 0.88f)
                                Alignment.Center -> Offset(size.width * 0.5f, size.height * 0.45f)
                                else -> Offset(size.width * 0.5f, 0f)
                            }
                            // Restrained 9% max atmospheric bloom (Calm Technology discipline)
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(ambientGlowColor.copy(alpha = 0.09f), Color.Transparent),
                                    center = center,
                                    radius = size.maxDimension * 0.82f,
                                ),
                            )
                        }
                    } else {
                        Modifier
                    },
                ),
        ) {
            if (topAccentBrush != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .align(Alignment.TopCenter)
                        .background(topAccentBrush),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content,
            )
        }
    }
}

@Composable
fun SilkAlabasterButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "ctaScale",
    )

    Button(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = FocusPalette.SilkAlabaster,
            contentColor = FocusPalette.SilkAlabasterInk,
            disabledContainerColor = FocusPalette.ElevatedSurface,
            disabledContentColor = FocusPalette.TextMuted,
        ),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailingIcon != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun StatusPillBadge(
    text: String,
    modifier: Modifier = Modifier,
    accentColor: Color = FocusPalette.Mint,
    containerColor: Color = FocusPalette.MintContainer,
    borderColor: Color = FocusPalette.MintBorder,
    leadingIcon: ImageVector? = null,
    showDot: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(999.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.bouncyClickable(pressedScale = 0.95f, onClick = onClick)
                } else {
                    Modifier
                },
            ),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accentColor),
                )
            }
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = text,
                color = accentColor,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun SegmentedPillTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = FocusPalette.SilkAlabaster,
    activeTextColor: Color = FocusPalette.SilkAlabasterInk,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(999.dp))
            .background(FocusPalette.CardSurface)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(999.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, title ->
            val selected = index == selectedIndex
            val bgColor by animateColorAsState(
                targetValue = if (selected) activeColor else Color.Transparent,
                animationSpec = tween(220, easing = FastOutSlowInEasing),
                label = "segBg",
            )
            val txtColor by animateColorAsState(
                targetValue = if (selected) activeTextColor else FocusPalette.TextSecondary,
                animationSpec = tween(220, easing = FastOutSlowInEasing),
                label = "segText",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(999.dp))
                    .background(bgColor)
                    .clickable {
                        if (!selected) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(index)
                        }
                    }
                    .padding(vertical = 10.dp, horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = title,
                    color = txtColor,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun TintedAppIconBox(
    icon: ImageVector,
    tint: Color = FocusPalette.TextSecondary,
    containerColor: Color = FocusPalette.ElevatedSurface,
    borderColor: Color = Color.White.copy(alpha = 0.07f),
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    cornerRadius: Dp = 14.dp,
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
fun FocusTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    leadingIcon: ImageVector? = null,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 4,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    accentColor: Color = FocusPalette.Mint,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = label?.let { { Text(it) } },
        placeholder = { Text(placeholder, color = FocusPalette.TextMuted) },
        leadingIcon = leadingIcon?.let {
            {
                Icon(
                    imageVector = it,
                    contentDescription = null,
                    tint = FocusPalette.TextMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
        },
        singleLine = singleLine,
        maxLines = maxLines,
        keyboardOptions = keyboardOptions,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = accentColor,
            unfocusedBorderColor = FocusPalette.BorderHairline,
            focusedContainerColor = FocusPalette.CardSurfaceElevated,
            unfocusedContainerColor = FocusPalette.CardSurface,
            focusedTextColor = FocusPalette.TextPrimary,
            unfocusedTextColor = FocusPalette.TextPrimary,
            focusedLabelColor = accentColor,
            unfocusedLabelColor = FocusPalette.TextMuted,
            cursorColor = accentColor,
        ),
        modifier = modifier,
    )
}

/**
 * V2 Frameless Luminous Geometric Focus Emblem (After-Focus Dopamine Anchor).
 * Zero square image box artifacts — concentric Sage & Warm Amber precision rings.
 */
@Composable
fun LuminousFocusEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
) {
    val infinite = rememberInfiniteTransition(label = "emblemGlow")
    val pulse by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "emblemPulse",
    )

    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val outerR = this.size.minDimension * 0.44f
        val innerR = this.size.minDimension * 0.33f

        // Soft feathered radial glow (no square edges)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    FocusPalette.Mint.copy(alpha = 0.22f * pulse),
                    FocusPalette.Gold.copy(alpha = 0.08f),
                    Color.Transparent,
                ),
                center = Offset(cx, cy),
                radius = this.size.minDimension * 0.56f,
            ),
            radius = this.size.minDimension * 0.56f,
            center = Offset(cx, cy),
        )

        // Outer fine dashed precision orbit
        drawCircle(
            color = FocusPalette.BorderSpecular.copy(alpha = 0.85f),
            radius = outerR,
            center = Offset(cx, cy),
            style = Stroke(
                width = 1.2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 7f), 0f),
            ),
        )

        // Inner Sage-to-Amber luminous ring
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(FocusPalette.Mint, FocusPalette.Gold, FocusPalette.Mint),
                center = Offset(cx, cy),
            ),
            radius = innerR,
            center = Offset(cx, cy),
            style = Stroke(width = 1.8.dp.toPx()),
        )

        // Crisp central checkmark
        val check = Path().apply {
            moveTo(cx - innerR * 0.34f, cy + innerR * 0.02f)
            lineTo(cx - innerR * 0.08f, cy + innerR * 0.28f)
            lineTo(cx + innerR * 0.36f, cy - innerR * 0.24f)
        }
        drawPath(
            path = check,
            color = FocusPalette.Mint,
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Subtle Warm Amber sparkle star top-right of checkmark
        val sx = cx + innerR * 0.42f
        val sy = cy - innerR * 0.34f
        val sr = 3.dp.toPx()
        drawLine(FocusPalette.Gold, Offset(sx - sr, sy), Offset(sx + sr, sy), strokeWidth = 1.3.dp.toPx(), cap = StrokeCap.Round)
        drawLine(FocusPalette.Gold, Offset(sx, sy - sr), Offset(sx, sy + sr), strokeWidth = 1.3.dp.toPx(), cap = StrokeCap.Round)
    }
}

/**
 * V2 Frameless Botanical-Ring Rhythm Emblem (Streaks Hero Card).
 */
@Composable
fun BotanicalRingEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension * 0.36f

        drawCircle(
            color = FocusPalette.BorderSpecular.copy(alpha = 0.7f),
            radius = r * 1.24f,
            center = Offset(cx, cy),
            style = Stroke(
                width = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 5f), 0f),
            ),
        )
        drawCircle(
            brush = Brush.verticalGradient(listOf(FocusPalette.Mint.copy(alpha = 0.7f), FocusPalette.Gold.copy(alpha = 0.7f))),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 1.4.dp.toPx()),
        )
        // Minimal 3-petal botanical leaf inside ring
        val topLeaf = Path().apply {
            moveTo(cx, cy + r * 0.1f)
            quadraticTo(cx - r * 0.3f, cy - r * 0.35f, cx, cy - r * 0.62f)
            quadraticTo(cx + r * 0.3f, cy - r * 0.35f, cx, cy + r * 0.1f)
        }
        val leftLeaf = Path().apply {
            moveTo(cx, cy + r * 0.15f)
            quadraticTo(cx - r * 0.45f, cy - r * 0.1f, cx - r * 0.56f, cy + r * 0.18f)
            quadraticTo(cx - r * 0.3f, cy + r * 0.4f, cx, cy + r * 0.15f)
        }
        val rightLeaf = Path().apply {
            moveTo(cx, cy + r * 0.15f)
            quadraticTo(cx + r * 0.45f, cy - r * 0.1f, cx + r * 0.56f, cy + r * 0.18f)
            quadraticTo(cx + r * 0.3f, cy + r * 0.4f, cx, cy + r * 0.15f)
        }
        drawPath(topLeaf, color = FocusPalette.Mint, style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round))
        drawPath(leftLeaf, color = FocusPalette.Cyan, style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round))
        drawPath(rightLeaf, color = FocusPalette.Gold, style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
fun RegaMascotVector(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    mood: RegaMood = RegaMood.HAPPY,
    showHalo: Boolean = false,
    animateFloat: Boolean = true,
) {
    val infinite = rememberInfiniteTransition(label = "regaBreath")
    val floatOffset by infinite.animateFloat(
        initialValue = -2.2f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "regaY",
    )
    val yShift = if (animateFloat) floatOffset else 0f

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer { translationY = yShift },
    ) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f
        val cy = h * 0.55f
        val r = w * 0.31f

        val glowColor = when (mood) {
            RegaMood.WORRIED -> FocusPalette.Coral.copy(alpha = 0.18f)
            RegaMood.CHEERING -> FocusPalette.Gold.copy(alpha = 0.20f)
            RegaMood.HAPPY -> FocusPalette.Mint.copy(alpha = 0.18f)
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glowColor, Color.Transparent),
                center = Offset(cx, cy),
                radius = w * 0.5f,
            ),
            radius = w * 0.5f,
            center = Offset(cx, cy),
        )

        if (showHalo) {
            drawOval(
                color = FocusPalette.Gold,
                topLeft = Offset(cx - r * 0.66f, h * 0.06f),
                size = Size(r * 1.32f, h * 0.12f),
                style = Stroke(width = w * 0.036f),
            )
        }

        val stemPath = Path().apply {
            moveTo(cx, cy - r * 0.92f)
            quadraticTo(cx + r * 0.05f, cy - r * 1.28f, cx + r * 0.36f, cy - r * 1.32f)
        }
        drawPath(
            path = stemPath,
            color = FocusPalette.Mint,
            style = Stroke(width = w * 0.038f, cap = StrokeCap.Round),
        )
        drawOval(
            color = FocusPalette.MintBright,
            topLeft = Offset(cx + r * 0.12f, cy - r * 1.48f),
            size = Size(r * 0.44f, r * 0.27f),
        )

        drawCircle(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF7BF1A8), FocusPalette.Mint, Color(0xFF10B981)),
                startY = cy - r,
                endY = cy + r,
            ),
            radius = r,
            center = Offset(cx, cy),
        )

        drawOval(
            color = Color.White.copy(alpha = 0.22f),
            topLeft = Offset(cx - r * 0.58f, cy - r * 0.72f),
            size = Size(r * 0.54f, r * 0.28f),
        )

        val eyeY = cy - r * 0.06f
        val eyeOffset = r * 0.36f
        val eyeRadius = r * 0.115f

        if (mood == RegaMood.WORRIED) {
            val leftEye = Path().apply {
                moveTo(cx - eyeOffset - eyeRadius, eyeY - eyeRadius)
                lineTo(cx - eyeOffset + eyeRadius * 0.6f, eyeY)
                lineTo(cx - eyeOffset - eyeRadius, eyeY + eyeRadius)
            }
            val rightEye = Path().apply {
                moveTo(cx + eyeOffset + eyeRadius, eyeY - eyeRadius)
                lineTo(cx + eyeOffset - eyeRadius * 0.6f, eyeY)
                lineTo(cx + eyeOffset + eyeRadius, eyeY + eyeRadius)
            }
            drawPath(leftEye, color = FocusPalette.Canvas, style = Stroke(width = w * 0.032f, cap = StrokeCap.Round))
            drawPath(rightEye, color = FocusPalette.Canvas, style = Stroke(width = w * 0.032f, cap = StrokeCap.Round))

            val mouth = Path().apply {
                moveTo(cx - r * 0.24f, cy + r * 0.34f)
                quadraticTo(cx - r * 0.08f, cy + r * 0.22f, cx, cy + r * 0.34f)
                quadraticTo(cx + r * 0.08f, cy + r * 0.44f, cx + r * 0.24f, cy + r * 0.32f)
            }
            drawPath(mouth, color = FocusPalette.Canvas, style = Stroke(width = w * 0.032f, cap = StrokeCap.Round))
        } else {
            drawCircle(color = FocusPalette.Canvas, radius = eyeRadius, center = Offset(cx - eyeOffset, eyeY))
            drawCircle(color = FocusPalette.Canvas, radius = eyeRadius, center = Offset(cx + eyeOffset, eyeY))
            drawCircle(
                color = Color.White,
                radius = eyeRadius * 0.38f,
                center = Offset(cx - eyeOffset - eyeRadius * 0.25f, eyeY - eyeRadius * 0.25f),
            )
            drawCircle(
                color = Color.White,
                radius = eyeRadius * 0.38f,
                center = Offset(cx + eyeOffset - eyeRadius * 0.25f, eyeY - eyeRadius * 0.25f),
            )
            drawOval(
                color = FocusPalette.Coral.copy(alpha = 0.45f),
                topLeft = Offset(cx - r * 0.66f, cy + r * 0.09f),
                size = Size(r * 0.25f, r * 0.14f),
            )
            drawOval(
                color = FocusPalette.Coral.copy(alpha = 0.45f),
                topLeft = Offset(cx + r * 0.41f, cy + r * 0.09f),
                size = Size(r * 0.25f, r * 0.14f),
            )
            val smile = Path().apply {
                moveTo(cx - r * 0.23f, cy + r * 0.22f)
                quadraticTo(cx, cy + r * 0.44f, cx + r * 0.23f, cy + r * 0.22f)
            }
            drawPath(
                path = smile,
                color = FocusPalette.Canvas,
                style = Stroke(width = w * 0.036f, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
fun NocturnalSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = FocusPalette.Mint,
) {
    val haptic = LocalHapticFeedback.current
    Switch(
        checked = checked,
        onCheckedChange = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onCheckedChange(it)
        },
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = FocusPalette.SilkAlabaster,
            checkedTrackColor = accentColor,
            checkedBorderColor = accentColor,
            uncheckedThumbColor = FocusPalette.TextSecondary,
            uncheckedTrackColor = FocusPalette.ElevatedSurface,
            uncheckedBorderColor = FocusPalette.BorderHairline,
        ),
    )
}
