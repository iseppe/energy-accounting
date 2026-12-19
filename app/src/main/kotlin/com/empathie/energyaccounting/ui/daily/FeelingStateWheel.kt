package com.empathie.energyaccounting.ui.daily

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.empathie.energyaccounting.R
import com.empathie.energyaccounting.domain.model.FeelingStateCatalog
import com.empathie.energyaccounting.domain.model.FeelingStateSpec
import com.empathie.energyaccounting.ui.common.LocalAppHaptics
import com.empathie.energyaccounting.ui.common.feelingEmotionSubtitle
import com.empathie.energyaccounting.ui.common.feelingStateColor
import com.empathie.energyaccounting.ui.common.feelingStateName
import com.empathie.energyaccounting.ui.theme.LocalEmpathieColors
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private const val WHEEL_INNER_RADIUS_FRACTION = 0.60f
private const val WHEEL_DIAMETER_DP = 248
private const val WHEEL_TARGET_DP = 48

/**
 * Small 12-segment ring used on the Feeling State trigger card.
 *
 * All segments are drawn at [0.85f] alpha when no state is active; otherwise
 * the active state is full opacity and the rest dim to [0.22f].
 */
@Composable
internal fun MiniFeelingWheel(
    activeStateId: String?,
    modifier: Modifier = Modifier,
) {
    val colors = LocalEmpathieColors.current
    val states = FeelingStateCatalog.states
    Canvas(modifier = modifier.size(28.dp)) {
        val strokeWidth = size.minDimension * 0.24f
        val radius = (size.minDimension - strokeWidth) / 2f
        val topLeft = Offset(center.x - radius, center.y - radius)
        val arcSize = Size(radius * 2f, radius * 2f)
        val sweep = 360f / states.size
        val gap = 4f
        states.forEachIndexed { index, state ->
            val alpha = when {
                activeStateId == null -> 0.85f
                state.id == activeStateId -> 1f
                else -> 0.22f
            }
            drawArc(
                color = feelingStateColor(colors, state.id).copy(alpha = alpha),
                startAngle = -90f + index * sweep + gap / 2f,
                sweepAngle = sweep - gap,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
            )
        }
    }
}

/**
 * Pure geometry helper for the 12-wedge ring.
 *
 * Coordinates are relative to the wheel center with screen-space Y down.
 * Angle 0 is 12 o'clock and increases clockwise. Returns `null` outside the
 * donut band, otherwise the wedge index in `0 until segmentCount`.
 */
internal fun hitTestWheelSegment(
    dx: Float,
    dy: Float,
    innerRadius: Float,
    outerRadius: Float,
    segmentCount: Int,
): Int? {
    if (segmentCount <= 0) return null
    val radius = hypot(dx.toDouble(), dy.toDouble()).toFloat()
    if (radius < innerRadius || radius > outerRadius) return null
    val angleDegrees = Math.toDegrees(atan2(dx.toDouble(), -dy.toDouble())).toFloat()
    val normalized = ((angleDegrees % 360f) + 360f) % 360f
    val segment = (normalized / (360f / segmentCount)).toInt()
    return segment.coerceIn(0, segmentCount - 1)
}

/**
 * Tangent rotation for a wedge label centered at [angleDegrees] on the wheel.
 *
 * [angleDegrees] uses screen coordinates (0° = 3 o'clock, clockwise positive).
 * The returned rotation is normalized to `[0, 360)` and flipped by 180° when
 * the base tangent rotation would put the text upside down, keeping every
 * label within ±90° of horizontal.
 */
internal fun wheelLabelRotation(angleDegrees: Float): Float {
    val rotation0 = ((angleDegrees + 90f) % 360f + 360f) % 360f
    val upright = if (rotation0 > 90f && rotation0 < 270f) rotation0 + 180f else rotation0
    return ((upright % 360f) + 360f) % 360f
}

/**
 * One-ring interactive Feeling State wheel with a centered state/emotion disc.
 *
 * Taps on a wedge select that state and tick haptics. Each wedge also gets an
 * invisible, focusable 48dp overlay target with a semantic [onClick] action so
 * TalkBack can traverse and activate all states in order without geometrically
 * guessing at the ring.
 */
@Composable
internal fun FeelingStateWheel(
    states: List<FeelingStateSpec>,
    selectedStateId: String?,
    onSelectState: (FeelingStateSpec) -> Unit,
    modifier: Modifier = Modifier,
    sheetSurface: Color = MaterialTheme.colorScheme.surface,
) {
    val colors = LocalEmpathieColors.current
    val context = LocalContext.current
    val haptics = LocalAppHaptics.current
    val currentOnSelectState by rememberUpdatedState(onSelectState)
    val selectedState = states.firstOrNull { it.id == selectedStateId }
    val activeStateId = selectedState?.id
    val segmentCount = states.size.coerceAtLeast(1)
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val labelPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = android.graphics.Typeface.create(
                android.graphics.Typeface.DEFAULT,
                android.graphics.Typeface.BOLD,
            )
        }
    }

    Box(
        modifier = modifier.size(WHEEL_DIAMETER_DP.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .matchParentSize()
                .pointerInput(states) {
                    detectTapGestures { offset ->
                        val wheelCenter = Offset(size.width / 2f, size.height / 2f)
                        val outerRadius = min(size.width, size.height) / 2f
                        val innerRadius = outerRadius * WHEEL_INNER_RADIUS_FRACTION
                        val hit = hitTestWheelSegment(
                            dx = offset.x - wheelCenter.x,
                            dy = offset.y - wheelCenter.y,
                            innerRadius = innerRadius,
                            outerRadius = outerRadius,
                            segmentCount = segmentCount,
                        )
                        val state = hit?.let { states.getOrNull(it) }
                        if (state != null) {
                            haptics.tick()
                            currentOnSelectState(state)
                        }
                    }
                },
        ) {
            val centerX = size.width / 2f
            val centerY = size.height / 2f
            val outerRadius = size.minDimension / 2f - 1.dp.toPx()
            val innerRadius = outerRadius * WHEEL_INNER_RADIUS_FRACTION
            val sweep = 360f / segmentCount
            val gapDegrees = 1.6f
            val center = Offset(centerX, centerY)

            states.forEachIndexed { index, state ->
                val alpha = when {
                    activeStateId == null -> 0.92f
                    state.id == activeStateId -> 1f
                    else -> 0.34f
                }
                val stateColor = feelingStateColor(colors, state.id)
                val renderedColor = stateColor.copy(alpha = alpha).compositeOver(sheetSurface)
                val path = wedgePath(
                    centerX = centerX,
                    centerY = centerY,
                    innerRadius = innerRadius,
                    outerRadius = outerRadius,
                    startAngleDegrees = -90f + index * sweep + gapDegrees / 2f,
                    sweepDegrees = sweep - gapDegrees,
                )
                drawPath(path = path, color = renderedColor)
                if (state.id == activeStateId) {
                    drawPath(
                        path = path,
                        color = onSurfaceColor.copy(alpha = 0.85f),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            }

            val discRadius = innerRadius - 4.dp.toPx()
            drawCircle(color = colors.surfaceRaised, radius = discRadius, center = center)
            drawCircle(
                color = colors.border,
                radius = discRadius,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )

            val midRadius = (innerRadius + outerRadius) / 2f
            val maxLabelWidth = (outerRadius - innerRadius) * 0.82f
            labelPaint.textSize = 9.sp.toPx()
            val baselineOffset = -(labelPaint.ascent() + labelPaint.descent()) / 2f
            states.forEachIndexed { index, state ->
                val angleDegrees = -90f + (index + 0.5f) * sweep
                val angleRadians = Math.toRadians(angleDegrees.toDouble())
                val label = feelingStateName(context, state.id)
                val alpha = when {
                    activeStateId == null -> 0.92f
                    state.id == activeStateId -> 1f
                    else -> 0.34f
                }
                val renderedColor = feelingStateColor(colors, state.id)
                    .copy(alpha = alpha)
                    .compositeOver(sheetSurface)
                labelPaint.color = (
                    if (renderedColor.luminance() > 0.4f) Color(0xFF1B1F27) else Color.White
                    ).toArgb()
                labelPaint.textScaleX = 1f
                val measuredWidth = labelPaint.measureText(label)
                labelPaint.textScaleX = if (measuredWidth > maxLabelWidth && measuredWidth > 0f) {
                    maxLabelWidth / measuredWidth
                } else {
                    1f
                }
                val centroidX = centerX + midRadius * cos(angleRadians).toFloat()
                val centroidY = centerY + midRadius * sin(angleRadians).toFloat()
                val rotation = wheelLabelRotation(angleDegrees)
                drawContext.canvas.nativeCanvas.save()
                drawContext.canvas.nativeCanvas.translate(centroidX, centroidY)
                drawContext.canvas.nativeCanvas.rotate(rotation)
                drawContext.canvas.nativeCanvas.drawText(label, 0f, baselineOffset, labelPaint)
                drawContext.canvas.nativeCanvas.restore()
            }
        }

        if (selectedState == null) {
            Column(
                modifier = Modifier.widthIn(max = 132.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.feeling_state_wheel_center_top),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.feeling_state_wheel_center_bottom),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            val stateColor = feelingStateColor(colors, selectedState.id)
            Column(
                modifier = Modifier.widthIn(max = 136.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(stateColor),
                )
                Text(
                    text = feelingStateName(context, selectedState.id),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = feelingEmotionSubtitle(context, selectedState.id),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Layout(
            modifier = Modifier.matchParentSize(),
            content = {
                states.forEach { state ->
                    val name = feelingStateName(context, state.id)
                    val emotion = feelingEmotionSubtitle(context, state.id)
                    val description = "$name, $emotion"
                    val isSelected = state.id == activeStateId
                    Box(
                        modifier = Modifier
                            .size(WHEEL_TARGET_DP.dp)
                            .focusable()
                            .semantics {
                                contentDescription = description
                                role = Role.RadioButton
                                selected = isSelected
                                onClick(label = name) {
                                    haptics.tick()
                                    currentOnSelectState(state)
                                    true
                                }
                            },
                    )
                }
            },
        ) { measurables, constraints ->
            val targetSize = WHEEL_TARGET_DP.dp.roundToPx()
            val placeables = measurables.map {
                it.measure(Constraints.fixed(targetSize, targetSize))
            }
            val centerX = constraints.maxWidth / 2f
            val centerY = constraints.maxHeight / 2f
            val outerRadius = min(constraints.maxWidth, constraints.maxHeight) / 2f
            val midRadius = outerRadius * ((WHEEL_INNER_RADIUS_FRACTION + 1f) / 2f)
            layout(constraints.maxWidth, constraints.maxHeight) {
                placeables.forEachIndexed { index, placeable ->
                    val angle = Math.toRadians(-90.0 + (index + 0.5) * 360.0 / segmentCount)
                    val x = centerX + midRadius * cos(angle).toFloat() - placeable.width / 2f
                    val y = centerY + midRadius * sin(angle).toFloat() - placeable.height / 2f
                    placeable.place(x.roundToInt(), y.roundToInt())
                }
            }
        }
    }
}

private fun wedgePath(
    centerX: Float,
    centerY: Float,
    innerRadius: Float,
    outerRadius: Float,
    startAngleDegrees: Float,
    sweepDegrees: Float,
): Path {
    val startRadians = Math.toRadians(startAngleDegrees.toDouble())
    val endAngleDegrees = startAngleDegrees + sweepDegrees
    val endRadians = Math.toRadians(endAngleDegrees.toDouble())
    val outerRect = Rect(
        left = centerX - outerRadius,
        top = centerY - outerRadius,
        right = centerX + outerRadius,
        bottom = centerY + outerRadius,
    )
    val innerRect = Rect(
        left = centerX - innerRadius,
        top = centerY - innerRadius,
        right = centerX + innerRadius,
        bottom = centerY + innerRadius,
    )
    return Path().apply {
        moveTo(
            centerX + outerRadius * cos(startRadians).toFloat(),
            centerY + outerRadius * sin(startRadians).toFloat(),
        )
        arcTo(outerRect, startAngleDegrees, sweepDegrees, false)
        lineTo(
            centerX + innerRadius * cos(endRadians).toFloat(),
            centerY + innerRadius * sin(endRadians).toFloat(),
        )
        arcTo(innerRect, endAngleDegrees, -sweepDegrees, false)
        close()
    }
}
