package com.vibeledger.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibeledger.R
import com.vibeledger.data.displayLabel
import com.vibeledger.ui.CategoryBreakdownItem
import com.vibeledger.ui.Formatters
import com.vibeledger.ui.theme.LocalFinanceColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private data class PieSliceAngle(
    val item: CategoryBreakdownItem,
    val startAngle: Float,
    val sweepAngle: Float,
)

private data class PieCalloutLayout(
    val categoryKey: String,
    val isSelected: Boolean,
    val sliceColor: Color,
    val anchor: Offset,
    val knee: Offset,
    val shelfEnd: Offset,
    val textTopLeft: Offset,
    val textLayout: TextLayoutResult,
    val hitRect: Rect,
)

/**
 * Resolves vertical positions for pie chart callout labels on one side (left or right)
 * so labels remain as close as possible to their natural slice angle without overlapping
 * and stay clamped inside [minY, maxY].
 */
internal fun resolveVerticalCalloutPositions(
    naturalYs: List<Float>,
    minY: Float,
    maxY: Float,
    preferredGap: Float,
): List<Float> {
    if (naturalYs.isEmpty()) return emptyList()
    if (naturalYs.size == 1) {
        return listOf(naturalYs[0].coerceIn(minY, maxY))
    }

    val span = (maxY - minY).coerceAtLeast(1f)
    val effectiveGap = min(preferredGap, span / (naturalYs.size - 1))
    val resolved = naturalYs.map { it.coerceIn(minY, maxY) }.toMutableList()

    // Forward pass: push overlapping labels downward
    for (i in 1 until resolved.size) {
        val minAllowed = resolved[i - 1] + effectiveGap
        if (resolved[i] < minAllowed) {
            resolved[i] = minAllowed
        }
    }

    // Clamp bottom and push upward if we overflowed maxY
    if (resolved.last() > maxY) {
        resolved[resolved.lastIndex] = maxY
        for (i in resolved.lastIndex - 1 downTo 0) {
            val maxAllowed = resolved[i + 1] - effectiveGap
            if (resolved[i] > maxAllowed) {
                resolved[i] = maxAllowed
            }
        }
    }

    // Final safety clamp
    if (resolved.first() < minY) {
        resolved[0] = minY
        for (i in 1 until resolved.size) {
            resolved[i] = max(resolved[i], resolved[i - 1] + effectiveGap).coerceAtMost(maxY)
        }
    }

    return resolved
}

@Composable
fun CategoryPieChartCard(
    title: String,
    subtitle: String,
    totalLabel: String,
    totalCents: Long,
    items: List<CategoryBreakdownItem>,
    modifier: Modifier = Modifier,
) {
    val financeColors = LocalFinanceColors.current
    var selectedCategoryKey by remember(items) {
        mutableStateOf(items.firstOrNull()?.category?.key)
    }

    LaunchedEffect(items) {
        if (items.none { it.category.key == selectedCategoryKey }) {
            selectedCategoryKey = items.firstOrNull()?.category?.key
        }
    }

    val slices = remember(items) {
        var cursor = -90f
        items.map { item ->
            val sweep = (item.percentage * 360f).coerceAtLeast(if (items.size == 1) 360f else 2f)
            PieSliceAngle(
                item = item,
                startAngle = cursor,
                sweepAngle = sweep,
            ).also {
                cursor += sweep
            }
        }
    }

    val selectedItem = items.firstOrNull { it.category.key == selectedCategoryKey }
    val surfaceColor = MaterialTheme.colorScheme.surface
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val leaderLineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
    val baseLabelStyle = MaterialTheme.typography.labelMedium.copy(
        fontSize = 12.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
    )
    val selectedLabelStyle = baseLabelStyle.copy(
        fontWeight = FontWeight.Bold,
    )
    val textMeasurer = rememberTextMeasurer()

    val entranceProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "pie_entrance",
    )

    Surface(
        color = surfaceColor,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, financeColors.cardBorder),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = onSurfaceColor,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = totalLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = Formatters.formatCurrency(totalCents),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = onSurfaceColor,
                    )
                }
            }

            // Interactive Filled Pie Chart with External Callout Leader Lines & Category Labels
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                val density = LocalDensity.current
                val chartHeightDp = 256.dp
                val canvasWidthPx = with(density) { maxWidth.toPx() }
                val canvasHeightPx = with(density) { chartHeightDp.toPx() }
                val center = Offset(canvasWidthPx / 2f, canvasHeightPx / 2f)

                val maxRadiusByHeight = (canvasHeightPx / 2f) - with(density) { 42.dp.toPx() }
                val maxRadiusByWidth = (canvasWidthPx / 2f) - with(density) { 86.dp.toPx() }
                val baseRadius = min(maxRadiusByHeight, maxRadiusByWidth)
                    .coerceAtLeast(with(density) { 46.dp.toPx() })
                val baseDiameter = baseRadius * 2f
                val popDistancePx = with(density) { 6.dp.toPx() }
                val kneeOffsetPx = with(density) { 12.dp.toPx() }
                val tickLengthPx = with(density) { 10.dp.toPx() }
                val textGapPx = with(density) { 4.dp.toPx() }
                val edgePadPx = with(density) { 2.dp.toPx() }
                val verticalPadPx = with(density) { 14.dp.toPx() }
                val preferredGapPx = with(density) { 20.dp.toPx() }
                val safeRimRadius = baseRadius + with(density) { 10.dp.toPx() }

                val categoryLabels = slices.map { it.item.category.displayLabel() }

                val calloutLayouts = remember(
                    slices,
                    categoryLabels,
                    selectedCategoryKey,
                    canvasWidthPx,
                    canvasHeightPx,
                    onSurfaceColor,
                ) {
                    data class RawCallout(
                        val slice: PieSliceAngle,
                        val label: String,
                        val isSelected: Boolean,
                        val isRight: Boolean,
                        val anchor: Offset,
                        val rawKneeX: Float,
                        val rawKneeY: Float,
                    )

                    val rawItems = slices.mapIndexed { index, slice ->
                        val isSelected = slice.item.category.key == selectedCategoryKey
                        val popDist = if (isSelected && slices.size > 1) popDistancePx else 0f
                        val midAngleDeg = if (slices.size == 1) {
                            -45f
                        } else {
                            slice.startAngle + slice.sweepAngle / 2f
                        }
                        val midAngleRad = midAngleDeg * PI / 180.0
                        val cosA = cos(midAngleRad).toFloat()
                        val sinA = sin(midAngleRad).toFloat()
                        val popOffsetX = cosA * popDist
                        val popOffsetY = sinA * popDist
                        val anchorRadius = baseRadius * 0.80f

                        val anchor = Offset(
                            x = center.x + popOffsetX + cosA * anchorRadius,
                            y = center.y + popOffsetY + sinA * anchorRadius,
                        )
                        val kneeR = baseRadius + kneeOffsetPx + popDist * 0.5f
                        RawCallout(
                            slice = slice,
                            label = categoryLabels[index],
                            isSelected = isSelected,
                            isRight = cosA >= -0.001f,
                            anchor = anchor,
                            rawKneeX = center.x + cosA * kneeR,
                            rawKneeY = center.y + sinA * kneeR,
                        )
                    }

                    val result = mutableListOf<PieCalloutLayout>()
                    listOf(true, false).forEach { rightSide ->
                        val sideItems = rawItems
                            .filter { it.isRight == rightSide }
                            .sortedBy { it.rawKneeY }
                        val resolvedYs = resolveVerticalCalloutPositions(
                            naturalYs = sideItems.map { it.rawKneeY },
                            minY = verticalPadPx,
                            maxY = canvasHeightPx - verticalPadPx,
                            preferredGap = preferredGapPx,
                        )
                        sideItems.forEachIndexed { idx, raw ->
                            val y = resolvedYs[idx]
                            val dy = y - center.y
                            val minDxFromCenter = if (abs(dy) < safeRimRadius) {
                                sqrt((safeRimRadius * safeRimRadius - dy * dy).coerceAtLeast(0f))
                            } else {
                                0f
                            }
                            val kneeX = if (rightSide) {
                                max(raw.rawKneeX, center.x + minDxFromCenter)
                            } else {
                                min(raw.rawKneeX, center.x - minDxFromCenter)
                            }
                            val shelfEndX = if (rightSide) {
                                (kneeX + tickLengthPx).coerceAtMost(canvasWidthPx - edgePadPx - 28f)
                            } else {
                                (kneeX - tickLengthPx).coerceAtLeast(edgePadPx + 28f)
                            }
                            val availableTextWidth = if (rightSide) {
                                (canvasWidthPx - edgePadPx - (shelfEndX + textGapPx))
                            } else {
                                ((shelfEndX - textGapPx) - edgePadPx)
                            }.roundToInt().coerceAtLeast(1)

                            val style = (if (raw.isSelected) selectedLabelStyle else baseLabelStyle).copy(
                                color = if (raw.isSelected) onSurfaceColor else onSurfaceColor.copy(alpha = 0.86f),
                            )
                            val measured = textMeasurer.measure(
                                text = AnnotatedString(raw.label),
                                style = style,
                                overflow = TextOverflow.Ellipsis,
                                maxLines = 1,
                                constraints = Constraints(maxWidth = availableTextWidth),
                            )
                            val textX = if (rightSide) {
                                shelfEndX + textGapPx
                            } else {
                                (shelfEndX - textGapPx - measured.size.width).coerceAtLeast(edgePadPx)
                            }
                            val textY = (y - measured.size.height / 2f)
                                .coerceIn(0f, (canvasHeightPx - measured.size.height).coerceAtLeast(0f))

                            val hitPad = 8f
                            val hitRect = Rect(
                                left = (textX - hitPad).coerceAtLeast(0f),
                                top = (textY - hitPad).coerceAtLeast(0f),
                                right = (textX + measured.size.width + hitPad).coerceAtMost(canvasWidthPx),
                                bottom = (textY + measured.size.height + hitPad).coerceAtMost(canvasHeightPx),
                            )

                            result += PieCalloutLayout(
                                categoryKey = raw.slice.item.category.key,
                                isSelected = raw.isSelected,
                                sliceColor = raw.slice.item.category.color,
                                anchor = raw.anchor,
                                knee = Offset(kneeX, y),
                                shelfEnd = Offset(shelfEndX, y),
                                textTopLeft = Offset(textX, textY),
                                textLayout = measured,
                                hitRect = hitRect,
                            )
                        }
                    }
                    result
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeightDp)
                        .testTag("category_pie_chart_canvas")
                        .pointerInput(slices, calloutLayouts, center, baseRadius) {
                            detectTapGestures { tapOffset ->
                                val dx = tapOffset.x - center.x
                                val dy = tapOffset.y - center.y
                                val distance = hypot(dx, dy)
                                if (distance <= baseRadius + popDistancePx) {
                                    var angle = (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat()
                                    if (angle < -90f) angle += 360f
                                    val hit = slices.firstOrNull { slice ->
                                        val end = slice.startAngle + slice.sweepAngle
                                        angle >= slice.startAngle && angle <= end
                                    }
                                    if (hit != null) {
                                        selectedCategoryKey = hit.item.category.key
                                    }
                                } else {
                                    val labelHit = calloutLayouts.firstOrNull { it.hitRect.contains(tapOffset) }
                                    if (labelHit != null) {
                                        selectedCategoryKey = labelHit.categoryKey
                                    }
                                }
                            }
                        },
                ) {
                    slices.forEach { slice ->
                        val isSelected = slice.item.category.key == selectedCategoryKey
                        val popDistance = if (isSelected && slices.size > 1) popDistancePx else 0f
                        val midAngleRad = ((slice.startAngle + slice.sweepAngle / 2f) * PI / 180.0)
                        val offsetX = (cos(midAngleRad) * popDistance).toFloat()
                        val offsetY = (sin(midAngleRad) * popDistance).toFloat()

                        val sliceTopLeft = Offset(
                            x = center.x - baseRadius + offsetX,
                            y = center.y - baseRadius + offsetY,
                        )
                        val sliceSize = Size(baseDiameter, baseDiameter)
                        val animatedSweep = slice.sweepAngle * entranceProgress

                        drawArc(
                            color = slice.item.category.color,
                            startAngle = slice.startAngle,
                            sweepAngle = animatedSweep,
                            useCenter = true,
                            topLeft = sliceTopLeft,
                            size = sliceSize,
                        )

                        if (slices.size > 1) {
                            drawArc(
                                color = surfaceColor,
                                startAngle = slice.startAngle,
                                sweepAngle = animatedSweep,
                                useCenter = true,
                                topLeft = sliceTopLeft,
                                size = sliceSize,
                                style = Stroke(width = 2.dp.toPx()),
                            )
                        }
                    }

                    // Crisp subtle inner pivot disc for refined editorial look
                    drawCircle(
                        color = surfaceColor,
                        radius = baseRadius * 0.22f,
                        center = center,
                    )
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.05f),
                        radius = baseRadius * 0.22f,
                        center = center,
                        style = Stroke(width = 1.dp.toPx()),
                    )

                    // External callout leader lines and category labels around slices
                    calloutLayouts.forEach { callout ->
                        val linePath = Path().apply {
                            moveTo(callout.anchor.x, callout.anchor.y)
                            lineTo(callout.knee.x, callout.knee.y)
                            lineTo(callout.shelfEnd.x, callout.shelfEnd.y)
                        }
                        drawPath(
                            path = linePath,
                            color = if (callout.isSelected) callout.sliceColor else leaderLineColor,
                            style = Stroke(
                                width = if (callout.isSelected) 1.5.dp.toPx() else 1.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                        drawText(
                            textLayoutResult = callout.textLayout,
                            topLeft = callout.textTopLeft,
                        )
                    }
                }
            }

            // Selected Category Callout Card
            if (selectedItem != null) {
                AnimatedContent(
                    targetState = selectedItem,
                    label = "selected_slice_callout",
                ) { current ->
                    val label = current.category.displayLabel()
                    Surface(
                        color = current.category.color.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, current.category.color.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pie_selected_callout"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(current.category.color.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = current.category.icon,
                                    contentDescription = label,
                                    tint = current.category.color,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = onSurfaceColor,
                                )
                                Text(
                                    text = "${stringResource(R.string.entries_count, current.count)} · ${Formatters.formatCategoryPercentage(current.percentage, current.totalCents)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = Formatters.formatCurrency(current.totalCents),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = current.category.color,
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.charts_tap_slice_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Interactive Category Legend List
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items.forEach { item ->
                    val isSelected = item.category.key == selectedCategoryKey
                    val categoryLabel = item.category.displayLabel()
                    Surface(
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        } else {
                            Color.Transparent
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedCategoryKey = item.category.key }
                            .testTag("pie_legend_${item.category.key}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(item.category.color),
                            )
                            Text(
                                text = categoryLabel,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = onSurfaceColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = Formatters.formatCategoryPercentage(item.percentage, item.totalCents),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = Formatters.formatCurrency(item.totalCents),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = onSurfaceColor,
                            )
                        }
                    }
                }
            }
        }
    }
}
