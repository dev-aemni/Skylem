package com.example.ui.components

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NeuShadowDark
import com.example.ui.theme.NeuShadowDarkSoft
import com.example.ui.theme.NeuShadowLight
import com.example.ui.theme.SkyCanvas
import com.example.ui.theme.SkyPrimary
import com.example.ui.theme.SkyPrimaryDeep
import com.example.ui.theme.SkyPrimaryLight
import com.example.ui.theme.SkySurfaceInset
import com.example.ui.theme.SkySurfacePure
import com.example.ui.theme.SkySurfaceRaised

/**
 * Draws dual soft neumorphic shadows (crisp white top-left highlight + cool sky-blue bottom-right shadow).
 */
fun Modifier.neumorphicRaised(
    cornerRadius: Dp = 22.dp,
    elevation: Dp = 8.dp,
    surfaceColor: Color = SkySurfaceRaised,
    highlightColor: Color = NeuShadowLight,
    shadowColor: Color = NeuShadowDark,
    subtleBorder: Boolean = true,
): Modifier = this
    .drawBehind {
        val radiusPx = cornerRadius.toPx()
        val offsetPx = (elevation * 0.58f).toPx()
        val blurPx = (elevation * 1.45f).toPx()

        drawIntoCanvas { canvas ->
            val lightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = highlightColor.copy(alpha = 0.92f).toArgb()
                maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
            }
            val darkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = shadowColor.copy(alpha = 0.55f).toArgb()
                maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
            }

            val lightRect = RectF(
                -offsetPx * 0.85f,
                -offsetPx * 0.85f,
                size.width - offsetPx * 0.85f,
                size.height - offsetPx * 0.85f,
            )
            val darkRect = RectF(
                offsetPx,
                offsetPx,
                size.width + offsetPx,
                size.height + offsetPx,
            )

            canvas.nativeCanvas.drawRoundRect(darkRect, radiusPx, radiusPx, darkPaint)
            canvas.nativeCanvas.drawRoundRect(lightRect, radiusPx, radiusPx, lightPaint)
        }
    }
    .clip(RoundedCornerShape(cornerRadius))
    .background(
        brush = Brush.linearGradient(
            colors = listOf(
                SkySurfacePure.copy(alpha = 0.88f),
                surfaceColor,
            ),
            start = Offset.Zero,
            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
        ),
    )
    .then(
        if (subtleBorder) {
            Modifier.border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.95f),
                        NeuShadowDarkSoft.copy(alpha = 0.35f),
                    ),
                ),
                shape = RoundedCornerShape(cornerRadius),
            )
        } else {
            Modifier
        },
    )

/**
 * Draws a sculpted recessed/inset neumorphic well for inputs, tracks, and code viewports.
 */
fun Modifier.neumorphicInset(
    cornerRadius: Dp = 18.dp,
    surfaceColor: Color = SkySurfaceInset,
    borderWidth: Dp = 1.dp,
): Modifier = this
    .clip(RoundedCornerShape(cornerRadius))
    .background(surfaceColor)
    .drawWithContent {
        drawContent()
        val r = cornerRadius.toPx()
        val stroke = 2.6.dp.toPx()
        // Subtle inner top-left shadow
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    NeuShadowDark.copy(alpha = 0.55f),
                    Color.Transparent,
                    Color.White.copy(alpha = 0.82f),
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            ),
            cornerRadius = CornerRadius(r, r),
            style = Stroke(width = stroke),
        )
    }
    .border(
        width = borderWidth,
        color = Color.White.copy(alpha = 0.55f),
        shape = RoundedCornerShape(cornerRadius),
    )

@Composable
fun NeuCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    elevation: Dp = 7.dp,
    surfaceColor: Color = SkySurfaceRaised,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val clickableModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = ripple(color = SkyPrimary.copy(alpha = 0.22f)),
            onClick = onClick,
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .neumorphicRaised(
                cornerRadius = cornerRadius,
                elevation = elevation,
                surfaceColor = surfaceColor,
            )
            .then(clickableModifier)
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun NeuInsetWell(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    surfaceColor: Color = SkySurfaceInset,
    contentPadding: PaddingValues = PaddingValues(12.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .neumorphicInset(cornerRadius = cornerRadius, surfaceColor = surfaceColor)
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun NeuSkyButton(
    text: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .drawBehind {
                if (enabled) {
                    val radiusPx = 16.dp.toPx()
                    drawIntoCanvas { canvas ->
                        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = SkyPrimary.copy(alpha = 0.36f).toArgb()
                            maskFilter = BlurMaskFilter(14.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                        }
                        canvas.nativeCanvas.drawRoundRect(
                            RectF(2f, 6.dp.toPx(), size.width - 2f, size.height + 6.dp.toPx()),
                            radiusPx,
                            radiusPx,
                            glowPaint,
                        )
                    }
                }
            }
            .clip(shape)
            .background(
                if (enabled) {
                    Brush.linearGradient(listOf(SkyPrimaryLight, SkyPrimary, SkyPrimaryDeep))
                } else {
                    Brush.linearGradient(listOf(NeuShadowDarkSoft, NeuShadowDarkSoft))
                },
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = if (enabled) 0.45f else 0.2f),
                shape = shape,
            )
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = Color.White.copy(alpha = 0.35f)),
                onClick = onClick,
            )
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) InkOnAccent else InkMuted,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) InkOnAccent else InkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun NeuSoftButton(
    text: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = InkPrimary,
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .neumorphicRaised(cornerRadius = 16.dp, elevation = 5.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = SkyPrimary.copy(alpha = 0.22f)),
                onClick = onClick,
            )
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun NeuIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = InkPrimary,
    active: Boolean = false,
    visualSize: Dp = 40.dp,
) {
    // Always preserve >= 48.dp touch target around the sculpted visual pill
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 24.dp, color = SkyPrimary.copy(alpha = 0.28f)),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(visualSize)
                .then(
                    if (active) {
                        Modifier
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(SkyPrimaryLight, SkyPrimary)))
                            .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                    } else {
                        Modifier.neumorphicRaised(cornerRadius = visualSize / 2, elevation = 5.dp)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) Color.White else tint,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun NeuProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 10.dp,
    accentStart: Color = SkyPrimaryLight,
    accentEnd: Color = SkyPrimaryDeep,
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .neumorphicInset(cornerRadius = height / 2, surfaceColor = SkySurfaceInset, borderWidth = 0.5.dp)
            .padding(1.5.dp),
    ) {
        if (clamped > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(height / 2))
                    .background(Brush.horizontalGradient(listOf(accentStart, accentEnd))),
            )
        }
    }
}

@Composable
fun NeuPillBadge(
    text: String,
    tint: Color = SkyPrimaryDeep,
    containerColor: Color = SkyPrimary.copy(alpha = 0.12f),
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(containerColor)
            .border(0.8.dp, tint.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(12.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun SkylemBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFF1F7FD),
                        SkyCanvas,
                        Color(0xFFE4EEF8),
                    ),
                ),
            ),
        content = content,
    )
}

/**
 * Helper to draw a subtle frosted decorative wave arc behind headers.
 */
fun Modifier.skyWaveDecoration(): Modifier = drawBehind {
    val path = Path().apply {
        moveTo(0f, size.height * 0.55f)
        cubicTo(
            size.width * 0.3f, size.height * 0.25f,
            size.width * 0.65f, size.height * 0.85f,
            size.width, size.height * 0.35f,
        )
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    }
    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.24f), Color.Transparent),
        ),
    )
}
