package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.localization.LocalAppStrings
import com.example.model.FlixError
import com.example.ui.theme.OnWhiteButton
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ShimmerBase
import com.example.ui.theme.ShimmerHighlight

private val ShimmerColors = listOf(ShimmerBase, ShimmerHighlight, ShimmerBase)

/**
 * Shared animated shimmer X offset returned as a [State] so consumers read it strictly
 * inside the GPU draw phase ([shimmerBackground]) with **zero recompositions per frame**.
 */
@Composable
fun rememberShimmerOffset(): State<Float> {
    val transition = rememberInfiniteTransition(label = "shimmer")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_offset"
    )
}

/**
 * Draws the animated shimmer sweep in the GPU draw phase without triggering recomposition
 * or relayout on 60/120Hz displays.
 */
fun Modifier.shimmerBackground(offsetState: State<Float>): Modifier = drawBehind {
    val translate = offsetState.value
    drawRect(
        brush = Brush.linearGradient(
            colors = ShimmerColors,
            start = Offset(translate - 320f, 0f),
            end = Offset(translate, 320f)
        )
    )
}

@Composable
fun rememberShimmerBrush(): Brush {
    val translate by rememberShimmerOffset()
    return Brush.linearGradient(
        colors = ShimmerColors,
        start = Offset(translate - 320f, 0f),
        end = Offset(translate, 320f)
    )
}

/**
 * Crisp, GPU-friendly rotating open-arc ring anchored at its exact geometric center.
 * Avoids layout recomposition by reading the animation value inside the Canvas draw phase,
 * so it spins smoothly without wobbling, flashing from a dot, or drifting off-center.
 */
@Composable
fun SmoothSpinningRing(
    modifier: Modifier = Modifier,
    color: Color = Color(0xFFE0E0E0),
    size: Dp = 44.dp,
    strokeWidth: Dp = 3.4.dp
) {
    val transition = rememberInfiniteTransition(label = "smooth_ring_transition")
    val rotationAngle = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 840, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "smooth_ring_angle"
    )

    Canvas(modifier = modifier.size(size)) {
        val strokePx = strokeWidth.toPx()
        val inset = strokePx / 2f
        drawArc(
            color = color,
            startAngle = rotationAngle.value - 90f,
            sweepAngle = 276f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = Size(this.size.width - strokePx, this.size.height - strokePx),
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )
    }
}

/**
 * Full-screen solid pure black (#000000) loading & refresh overlay displaying ONLY the
 * centered spinning refresh ring.
 * - Renders synchronously at alpha = 1f on frame 0 when [visible] becomes true (zero first-click lag)
 * - Fades out exclusively in the GPU draw phase via graphicsLayer (zero recompositions)
 * - Immediately releases touch interception as the fade-out begins for snappy responsiveness
 */
@Composable
fun SolidBlackLoadingOverlay(
    visible: Boolean,
    ringTestTag: String,
    modifier: Modifier = Modifier,
    bottomClearance: Dp = 0.dp
) {
    val fadeAlpha = remember { Animatable(if (visible) 1f else 0f) }
    var keepComposed by remember { mutableStateOf(visible) }

    LaunchedEffect(visible) {
        if (visible) {
            keepComposed = true
            fadeAlpha.snapTo(1f)
        } else if (keepComposed) {
            fadeAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing)
            )
            keepComposed = false
        }
    }

    if (!visible && !keepComposed) return

    val touchBlocker = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = if (visible) 1f else fadeAlpha.value }
            .background(Color.Black)
            .then(
                if (visible) {
                    Modifier.clickable(
                        interactionSource = touchBlocker,
                        indication = null,
                        onClick = {}
                    )
                } else Modifier
            )
            .padding(bottom = bottomClearance),
        contentAlignment = Alignment.Center
    ) {
        SmoothSpinningRing(
            modifier = Modifier.testTag(ringTestTag)
        )
    }
}

@Composable
fun HomeShimmerView(modifier: Modifier = Modifier) {
    val shimmerOffset = rememberShimmerOffset()
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("home_shimmer")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(450.dp)
                .shimmerBackground(shimmerOffset)
        )
        Spacer(modifier = Modifier.height(22.dp))
        repeat(2) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 14.dp)
                    .width(150.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .shimmerBackground(shimmerOffset)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                repeat(3) {
                    Column(modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(3.dp))
                                .shimmerBackground(shimmerOffset)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .height(12.dp)
                                .align(Alignment.CenterHorizontally)
                                .clip(RoundedCornerShape(3.dp))
                                .shimmerBackground(shimmerOffset)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun PosterGridShimmer(
    modifier: Modifier = Modifier,
    columns: Int = 3,
    rows: Int = 4
) {
    val shimmerOffset = rememberShimmerOffset()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        repeat(rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                repeat(columns) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(3.dp))
                                .shimmerBackground(shimmerOffset)
                        )
                        Spacer(modifier = Modifier.height(7.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.7f)
                                .height(12.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .shimmerBackground(shimmerOffset)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DetailShimmerView(modifier: Modifier = Modifier) {
    val shimmerOffset = rememberShimmerOffset()
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .width(188.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(4.dp))
                .shimmerBackground(shimmerOffset)
        )
        Spacer(modifier = Modifier.height(20.dp))
        Box(
            modifier = Modifier
                .width(210.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(4.dp))
                .shimmerBackground(shimmerOffset)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .width(170.dp)
                .height(16.dp)
                .clip(RoundedCornerShape(4.dp))
                .shimmerBackground(shimmerOffset)
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                modifier = Modifier
                    .width(132.dp)
                    .height(42.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .shimmerBackground(shimmerOffset)
            )
            Box(
                modifier = Modifier
                    .width(104.dp)
                    .height(42.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .shimmerBackground(shimmerOffset)
            )
        }
        Spacer(modifier = Modifier.height(26.dp))
        repeat(4) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(if (it == 3) 0.65f else 1f)
                    .height(14.dp)
                    .align(Alignment.Start)
                    .clip(RoundedCornerShape(3.dp))
                    .shimmerBackground(shimmerOffset)
            )
            Spacer(modifier = Modifier.height(9.dp))
        }
    }
}

@Composable
fun PersonShimmerView(modifier: Modifier = Modifier) {
    val shimmerOffset = rememberShimmerOffset()
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(116.dp)
                .clip(CircleShape)
                .shimmerBackground(shimmerOffset)
        )
        Spacer(modifier = Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .width(190.dp)
                .height(26.dp)
                .clip(RoundedCornerShape(4.dp))
                .shimmerBackground(shimmerOffset)
        )
        Spacer(modifier = Modifier.height(26.dp))
        repeat(5) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(if (it == 4) 0.6f else 1f)
                    .height(14.dp)
                    .align(Alignment.Start)
                    .clip(RoundedCornerShape(3.dp))
                    .shimmerBackground(shimmerOffset)
            )
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
fun ErrorRetryView(
    error: FlixError,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val isKeyError = error is FlixError.MissingApiKey || error is FlixError.Unauthorized
    val icon = if (isKeyError) Icons.Filled.Key else Icons.Filled.CloudOff
    val title = if (isKeyError) strings.missingKeyTitle else strings.networkErrorTitle
    val message = when (error) {
        is FlixError.MissingApiKey -> strings.missingKeyMessage
        is FlixError.Unauthorized -> strings.invalidKeyMessage
        is FlixError.Network -> error.message?.takeIf { it.isNotBlank() } ?: strings.networkErrorFallback
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        val colors = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceVariant)
                .padding(horizontal = 24.dp, vertical = 28.dp)
                .testTag("error_retry_view"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(colors.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PureWhite,
                    contentColor = OnWhiteButton
                ),
                contentPadding = PaddingValues(horizontal = 26.dp, vertical = 10.dp),
                modifier = Modifier
                    .height(44.dp)
                    .testTag("retry_button")
            ) {
                Text(
                    text = strings.retry,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        val colors = MaterialTheme.colorScheme
        Column(
            modifier = Modifier.widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PureWhite,
                        contentColor = OnWhiteButton
                    ),
                    modifier = Modifier.height(44.dp)
                ) {
                    Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
