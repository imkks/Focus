package com.focus.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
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

@Composable
fun BentoCard(
    modifier: Modifier = Modifier,
    containerColor: Color = FocusPalette.CardSurface,
    borderColor: Color = FocusPalette.BorderHairline,
    cornerRadius: Dp = 22.dp,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun SilkAlabasterButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp),
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = FocusPalette.SilkAlabaster,
            contentColor = FocusPalette.SilkAlabasterInk,
            disabledContainerColor = FocusPalette.ElevatedSurface,
            disabledContentColor = FocusPalette.TextMuted,
        ),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 14.dp),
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
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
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
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(999.dp))
            .background(FocusPalette.CardSurface)
            .border(1.dp, FocusPalette.BorderHairline, RoundedCornerShape(999.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, title ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (selected) activeColor else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(vertical = 10.dp, horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = title,
                    color = if (selected) activeTextColor else FocusPalette.TextSecondary,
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
fun RegaMascotVector(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    mood: RegaMood = RegaMood.HAPPY,
    showHalo: Boolean = false,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f
        val cy = h * 0.56f
        val r = w * 0.31f

        // Soft ambient glow
        val glowColor = when (mood) {
            RegaMood.WORRIED -> FocusPalette.Coral.copy(alpha = 0.22f)
            RegaMood.CHEERING -> FocusPalette.Gold.copy(alpha = 0.24f)
            RegaMood.HAPPY -> FocusPalette.Mint.copy(alpha = 0.22f)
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

        // Optional Gold mindfulness halo
        if (showHalo) {
            drawOval(
                color = FocusPalette.Gold,
                topLeft = Offset(cx - r * 0.62f, h * 0.08f),
                size = Size(r * 1.24f, h * 0.11f),
                style = Stroke(width = w * 0.032f),
            )
        }

        // Sprout stem & leaf
        val stemPath = Path().apply {
            moveTo(cx, cy - r * 0.92f)
            quadraticTo(cx + r * 0.05f, cy - r * 1.28f, cx + r * 0.35f, cy - r * 1.32f)
        }
        drawPath(
            path = stemPath,
            color = FocusPalette.Mint,
            style = Stroke(width = w * 0.036f, cap = StrokeCap.Round),
        )
        drawOval(
            color = FocusPalette.MintBright,
            topLeft = Offset(cx + r * 0.12f, cy - r * 1.46f),
            size = Size(r * 0.42f, r * 0.26f),
        )

        // Head body
        drawCircle(
            brush = Brush.verticalGradient(
                colors = listOf(FocusPalette.MintBright, FocusPalette.Mint),
                startY = cy - r,
                endY = cy + r,
            ),
            radius = r,
            center = Offset(cx, cy),
        )

        val eyeY = cy - r * 0.08f
        val eyeOffset = r * 0.36f
        val eyeRadius = r * 0.11f

        if (mood == RegaMood.WORRIED) {
            // Squint/worried > < eyes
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
            drawPath(leftEye, color = FocusPalette.Canvas, style = Stroke(width = w * 0.03f, cap = StrokeCap.Round))
            drawPath(rightEye, color = FocusPalette.Canvas, style = Stroke(width = w * 0.03f, cap = StrokeCap.Round))

            // Wavy worried mouth
            val mouth = Path().apply {
                moveTo(cx - r * 0.24f, cy + r * 0.34f)
                quadraticTo(cx - r * 0.08f, cy + r * 0.22f, cx, cy + r * 0.34f)
                quadraticTo(cx + r * 0.08f, cy + r * 0.44f, cx + r * 0.24f, cy + r * 0.32f)
            }
            drawPath(mouth, color = FocusPalette.Canvas, style = Stroke(width = w * 0.03f, cap = StrokeCap.Round))
        } else {
            // Expressive eyes + sparkle catchlights
            drawCircle(color = FocusPalette.Canvas, radius = eyeRadius, center = Offset(cx - eyeOffset, eyeY))
            drawCircle(color = FocusPalette.Canvas, radius = eyeRadius, center = Offset(cx + eyeOffset, eyeY))
            drawCircle(
                color = Color.White,
                radius = eyeRadius * 0.36f,
                center = Offset(cx - eyeOffset - eyeRadius * 0.25f, eyeY - eyeRadius * 0.25f),
            )
            drawCircle(
                color = Color.White,
                radius = eyeRadius * 0.36f,
                center = Offset(cx + eyeOffset - eyeRadius * 0.25f, eyeY - eyeRadius * 0.25f),
            )

            // Rosy cheeks
            drawOval(
                color = FocusPalette.Coral.copy(alpha = 0.45f),
                topLeft = Offset(cx - r * 0.64f, cy + r * 0.08f),
                size = Size(r * 0.24f, r * 0.14f),
            )
            drawOval(
                color = FocusPalette.Coral.copy(alpha = 0.45f),
                topLeft = Offset(cx + r * 0.40f, cy + r * 0.08f),
                size = Size(r * 0.24f, r * 0.14f),
            )

            // Gentle smile
            val smile = Path().apply {
                moveTo(cx - r * 0.22f, cy + r * 0.22f)
                quadraticTo(cx, cy + r * 0.42f, cx + r * 0.22f, cy + r * 0.22f)
            }
            drawPath(
                path = smile,
                color = FocusPalette.Canvas,
                style = Stroke(width = w * 0.034f, cap = StrokeCap.Round),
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
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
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
