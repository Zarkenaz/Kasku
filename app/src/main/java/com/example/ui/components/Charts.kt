package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.CategoryBreakdown
import com.example.ui.DailySpendingPoint
import com.example.ui.MonthlyTrendPoint
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.SpaceGrotesk
import com.example.util.Formatters

@Composable
fun ExpenseDonutChart(
    breakdowns: List<CategoryBreakdown>,
    totalExpense: Long,
    selectedIndex: Int?,
    modifier: Modifier = Modifier
) {
    var played by remember { mutableStateOf(false) }
    LaunchedEffect(breakdowns) { played = true }
    val sweepFraction by animateFloatAsState(
        targetValue = if (played) 1f else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "donut_sweep"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val activeItem = selectedIndex?.let { breakdowns.getOrNull(it) }

    Box(
        modifier = modifier.size(210.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val baseStroke = 26.dp.toPx()
            val activeStroke = 32.dp.toPx()
            val inset = activeStroke / 2f + 2.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)

            if (breakdowns.isEmpty() || totalExpense <= 0L) {
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = baseStroke, cap = StrokeCap.Butt)
                )
                return@Canvas
            }

            val gapDegrees = if (breakdowns.size > 1) 2.5f else 0f
            var currentAngle = -90f
            breakdowns.forEachIndexed { idx, item ->
                val rawSweep = item.percentage * 360f * sweepFraction
                val sweep = (rawSweep - gapDegrees).coerceAtLeast(1.5f)
                val isSelected = selectedIndex == null || selectedIndex == idx
                drawArc(
                    color = item.category.color.copy(alpha = if (isSelected) 1f else 0.28f),
                    startAngle = currentAngle + gapDegrees / 2f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(
                        width = if (selectedIndex == idx) activeStroke else baseStroke,
                        cap = StrokeCap.Butt
                    )
                )
                currentAngle += rawSweep
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = activeItem?.category?.label?.substringBefore(" &") ?: "Total Keluar",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Text(
                text = Formatters.formatRupiahCompact(activeItem?.amount ?: totalExpense),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            if (activeItem != null) {
                Text(
                    text = "${(activeItem.percentage * 100).toInt()}% • ${activeItem.count}x",
                    style = MaterialTheme.typography.labelSmall,
                    color = activeItem.category.color,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun SixMonthBarChart(
    points: List<MonthlyTrendPoint>,
    modifier: Modifier = Modifier
) {
    val financeColors = LocalFinanceColors.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val maxVal = points.maxOfOrNull { maxOf(it.income, it.expense) }?.coerceAtLeast(1L) ?: 1L

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = financeColors.income, label = "Pemasukan")
            LegendDot(color = financeColors.expense, label = "Pengeluaran")
        }
        Spacer(modifier = Modifier.height(14.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            val h = size.height
            val w = size.width
            // Horizontal guide lines
            for (i in 0..3) {
                val y = h * (i / 3f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx()
                )
            }
            if (points.isEmpty()) return@Canvas
            val groupWidth = w / points.size
            val barWidth = (groupWidth * 0.28f).coerceAtMost(18.dp.toPx())
            val barGap = 4.dp.toPx()
            val radius = CornerRadius(6.dp.toPx(), 6.dp.toPx())

            points.forEachIndexed { index, pt ->
                val centerX = groupWidth * index + groupWidth / 2f
                val incomeHeight = (pt.income.toFloat() / maxVal.toFloat()) * (h - 8.dp.toPx())
                val expenseHeight = (pt.expense.toFloat() / maxVal.toFloat()) * (h - 8.dp.toPx())

                if (pt.income > 0L) {
                    val ih = incomeHeight.coerceAtLeast(4.dp.toPx())
                    drawRoundRect(
                        color = financeColors.income,
                        topLeft = Offset(centerX - barWidth - barGap / 2f, h - ih),
                        size = Size(barWidth, ih),
                        cornerRadius = radius
                    )
                }
                if (pt.expense > 0L) {
                    val eh = expenseHeight.coerceAtLeast(4.dp.toPx())
                    drawRoundRect(
                        color = financeColors.expense,
                        topLeft = Offset(centerX + barGap / 2f, h - eh),
                        size = Size(barWidth, eh),
                        cornerRadius = radius
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEachIndexed { idx, pt ->
                Text(
                    text = pt.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (idx == points.lastIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (idx == points.lastIndex) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun DailySpendingChart(
    points: List<DailySpendingPoint>,
    modifier: Modifier = Modifier
) {
    val barColor = MaterialTheme.colorScheme.primary
    val emptyBarColor = MaterialTheme.colorScheme.surfaceVariant
    val maxVal = points.maxOfOrNull { it.amount }?.coerceAtLeast(1L) ?: 1L

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
        ) {
            if (points.isEmpty()) return@Canvas
            val slot = size.width / points.size
            val barW = (slot * 0.62f).coerceAtLeast(2.dp.toPx())
            val radius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            points.forEachIndexed { idx, pt ->
                val x = idx * slot + (slot - barW) / 2f
                val h = if (pt.amount > 0L) {
                    ((pt.amount.toFloat() / maxVal.toFloat()) * (size.height - 4.dp.toPx()))
                        .coerceAtLeast(6.dp.toPx())
                } else {
                    4.dp.toPx()
                }
                drawRoundRect(
                    color = if (pt.amount > 0L) barColor else emptyBarColor,
                    topLeft = Offset(x, size.height - h),
                    size = Size(barW, h),
                    cornerRadius = radius
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Tgl 1",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Tgl ${(points.size / 2).coerceAtLeast(1)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Tgl ${points.size}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
