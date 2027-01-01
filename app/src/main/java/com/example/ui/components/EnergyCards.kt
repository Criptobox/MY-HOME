package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalMyHomeColors

/**
 * Multi-layered frosted glass container with real background translucency,
 * diagonal light-catching sheen, top specular reflection line, and crisp glass rim.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    tintColor: Color? = null,
    cornerRadius: Dp = 24.dp,
    contentPadding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = LocalMyHomeColors.current
    val shape = RoundedCornerShape(cornerRadius)

    val glassFill = if (ext.isDark) {
        val topTint = tintColor?.copy(alpha = 0.22f) ?: Color(0x6E17342C)
        val midTint = tintColor?.copy(alpha = 0.11f) ?: Color(0x4D0D201B)
        val botTint = tintColor?.copy(alpha = 0.06f) ?: Color(0x6606130F)
        Brush.linearGradient(
            colors = listOf(topTint, midTint, botTint),
            start = Offset(0f, 0f),
            end = Offset(600f, 700f)
        )
    } else {
        val topTint = tintColor?.copy(alpha = 0.18f) ?: Color(0xD8FFFFFF)
        val botTint = tintColor?.copy(alpha = 0.06f) ?: Color(0xA6EEF8F3)
        Brush.linearGradient(
            colors = listOf(topTint, botTint),
            start = Offset(0f, 0f),
            end = Offset(500f, 600f)
        )
    }

    val specularRim = Brush.linearGradient(
        colors = listOf(
            if (ext.isDark) Color(0x66FFFFFF) else Color(0xEEFFFFFF),
            (borderColor ?: if (ext.isDark) Color(0x40A7F3D0) else Color(0x70FFFFFF)).copy(
                alpha = if (borderColor != null) 0.55f else 0.35f
            ),
            if (ext.isDark) Color(0x14FFFFFF) else Color(0x55CFE6DA),
            (borderColor ?: Color(0x28FFFFFF)).copy(
                alpha = if (borderColor != null) 0.32f else 0.20f
            )
        ),
        start = Offset(0f, 0f),
        end = Offset(800f, 800f)
    )

    Column(
        modifier = modifier
            .clip(shape)
            .background(glassFill)
            .drawBehind {
                // Inner soft glass refraction sheen sweeping across top-left corner
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (ext.isDark) 0.10f else 0.45f),
                            Color.White.copy(alpha = if (ext.isDark) 0.03f else 0.12f),
                            Color.Transparent
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(size.width * 0.72f, size.height * 0.58f)
                    )
                )
                // Crisp razor-thin specular light reflection hugging the top glass bevel
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (ext.isDark) 0.36f else 0.85f),
                            (borderColor ?: Color.White).copy(alpha = if (ext.isDark) 0.28f else 0.45f),
                            Color.Transparent
                        )
                    ),
                    start = Offset(size.width * 0.08f, 1.dp.toPx()),
                    end = Offset(size.width * 0.92f, 1.dp.toPx()),
                    strokeWidth = 1.2.dp.toPx()
                )
                // Optional colored inner glow halo when tinted
                if (tintColor != null) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                tintColor.copy(alpha = if (ext.isDark) 0.20f else 0.14f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.12f, size.height * 0.10f),
                            radius = size.width * 0.55f
                        ),
                        center = Offset(size.width * 0.12f, size.height * 0.10f),
                        radius = size.width * 0.55f
                    )
                }
            }
            .border(BorderStroke(1.dp, specularRim), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
        content = content
    )
}

/**
 * Luminous liquid-glass KPI tile with frosted translucency, glowing corner aura,
 * specular top bevel, frosted icon badge, and crisp live status pill.
 */
@Composable
fun MetricGlowCard(
    title: String,
    value: String,
    unit: String,
    icon: ImageVector,
    accentColor: Color,
    gradientTop: Color,
    gradientBottom: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    testTag: String? = null,
    onClick: (() -> Unit)? = null
) {
    val ext = LocalMyHomeColors.current
    val shape = RoundedCornerShape(26.dp)

    val bgBrush = if (ext.isDark) {
        Brush.linearGradient(
            colors = listOf(
                gradientTop.copy(alpha = 0.62f),
                gradientBottom.copy(alpha = 0.48f),
                Color(0x5506120E)
            ),
            start = Offset(0f, 0f),
            end = Offset(450f, 520f)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.20f),
                Color(0xCCFFFFFF),
                Color(0xB3F4FBF7)
            ),
            start = Offset(0f, 0f),
            end = Offset(450f, 520f)
        )
    }

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (ext.isDark) 0.58f else 0.95f),
            accentColor.copy(alpha = if (ext.isDark) 0.72f else 0.55f),
            borderColor.copy(alpha = if (ext.isDark) 0.28f else 0.25f)
        ),
        start = Offset(0f, 0f),
        end = Offset(500f, 520f)
    )

    Box(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(shape)
            .background(bgBrush)
            .drawBehind {
                // Luminous corner orb inside the glass tile
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (ext.isDark) 0.34f else 0.22f),
                            accentColor.copy(alpha = if (ext.isDark) 0.08f else 0.05f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.18f, size.height * 0.14f),
                        radius = size.width * 0.85f
                    ),
                    center = Offset(size.width * 0.18f, size.height * 0.14f),
                    radius = size.width * 0.85f
                )
                // Diagonal glass sheen reflection
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (ext.isDark) 0.14f else 0.50f),
                            Color.White.copy(alpha = if (ext.isDark) 0.02f else 0.10f),
                            Color.Transparent
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(size.width * 0.75f, size.height * 0.55f)
                    )
                )
                // Top specular glass highlight
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (ext.isDark) 0.45f else 0.90f),
                            accentColor.copy(alpha = 0.55f),
                            Color.Transparent
                        )
                    ),
                    start = Offset(size.width * 0.1f, 1.dp.toPx()),
                    end = Offset(size.width * 0.9f, 1.dp.toPx()),
                    strokeWidth = 1.2.dp.toPx()
                )
            }
            .border(BorderStroke(1.1.dp, borderBrush), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(15.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    accentColor.copy(alpha = if (ext.isDark) 0.32f else 0.24f),
                                    accentColor.copy(alpha = if (ext.isDark) 0.10f else 0.08f)
                                )
                            )
                        )
                        .border(
                            1.dp,
                            Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = if (ext.isDark) 0.55f else 0.85f),
                                    accentColor.copy(alpha = 0.45f)
                                )
                            ),
                            RoundedCornerShape(14.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (ext.isDark) Color.White.copy(alpha = 0.92f) else accentColor,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = if (ext.isDark) 0.24f else 0.16f))
                            .border(
                                0.8.dp,
                                accentColor.copy(alpha = 0.55f),
                                CircleShape
                            )
                            .padding(horizontal = 8.dp, vertical = 3.5.dp)
                    )
                }
            }

            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.1.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(3.dp))

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontSize = 30.sp,
                            lineHeight = 32.sp,
                            letterSpacing = (-0.8).sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    if (unit.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = unit,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (unit == "%") accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 3.dp),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatusPillBadge(
    text: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
    pulseDot: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val ext = LocalMyHomeColors.current
    val pulseTransition = rememberInfiniteTransition(label = "status_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (pulseDot) 1.75f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_scale"
    )
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = if (pulseDot) 0.6f else 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_alpha"
    )

    Surface(
        modifier = modifier
            .clip(CircleShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = CircleShape,
        color = if (ext.isDark) Color(0x66102A22) else Color(0xCCFFFFFF),
        border = BorderStroke(
            1.dp,
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = if (ext.isDark) 0.50f else 0.9f),
                    dotColor.copy(alpha = 0.68f)
                )
            )
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(14.dp)) {
                if (pulseDot) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .scale(pulseScale)
                            .alpha(pulseAlpha)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(8.5.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun <T> SegmentedEmeraldTabs(
    items: List<T>,
    selected: T,
    labelProvider: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalMyHomeColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(
                if (ext.isDark) Color(0x5A0E241E) else Color(0xAAE6F3EC)
            )
            .border(
                BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (ext.isDark) 0.34f else 0.85f),
                            Color.White.copy(alpha = if (ext.isDark) 0.08f else 0.35f)
                        )
                    )
                ),
                CircleShape
            )
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEach { item ->
            val isSelected = item == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) {
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF1BF58A),
                                    MaterialTheme.colorScheme.primary,
                                    Color(0xFF00B85A)
                                )
                            )
                        } else {
                            Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                        }
                    )
                    .then(
                        if (isSelected) {
                            Modifier.border(
                                1.dp,
                                Color.White.copy(alpha = 0.45f),
                                CircleShape
                            )
                        } else Modifier
                    )
                    .clickable { onSelect(item) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = labelProvider(item),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

