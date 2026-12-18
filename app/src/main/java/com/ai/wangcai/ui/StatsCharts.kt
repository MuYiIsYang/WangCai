package com.ai.wangcai.ui

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.zIndex
import androidx.core.content.edit
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ai.wangcai.data.*
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

enum class StatPeriod(val label: String) {
    WEEK("周"), MONTH("月"), YEAR("年")
}

enum class CyclePeriod(val label: String) {
    DAY("天"), MONTH("月"), YEAR("年")
}

private fun fmtStatNum(v: Double): String {
    val rounded = (v * 10.0).roundToInt() / 10.0
    return if (rounded % 1.0 == 0.0) "${rounded.toInt()}" else "%.1f".format(rounded)
}

@Composable
private fun FingerFollowingTooltip(
    visible: Boolean,
    activeIndex: Int,
    itemCount: Int,
    containerWidth: Dp,
    text: String,
    color: Color,
    offsetY: Dp = (-6).dp
) {
    val density = LocalDensity.current
    var bubbleWidthPx by remember { mutableIntStateOf(0) }
    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(180)),
        modifier = Modifier.zIndex(5f)
    ) {
        val safeCount = itemCount.coerceAtLeast(1)
        val safeIdx = activeIndex.coerceIn(0, safeCount - 1)
        val colW = containerWidth / safeCount
        val bubbleW = with(density) { bubbleWidthPx.toDp() }
        val rawX = colW * (safeIdx + 0.5f) - bubbleW / 2f
        val clampedX = rawX.coerceIn(0.dp, (containerWidth - bubbleW).coerceAtLeast(0.dp))
        val animBubbleX by animateDpAsState(
            targetValue = clampedX,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
            label = "fingerTipX"
        )
        Surface(
            shape = CircleShape,
            color = color,
            modifier = Modifier
                .offset(x = animBubbleX, y = offsetY)
                .onSizeChanged { bubbleWidthPx = it.width }
        ) {
            Text(
                text = text,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                style = LocalTextStyle.current.tnum(),
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
            )
        }
    }
}

/**
 * 通用弹簧分段滑块（外轨道 14dp / 滑块 11dp）
 */
@Composable
fun SpringSegmentSwitcher(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    accentColor: Color? = null
) {
    val haptic = LocalHapticFeedback.current
    val trackPadding = 3.dp
    val itemWidth = if (compact) 28.dp else 36.dp
    val itemHeight = if (compact) 22.dp else 26.dp
    val thumbOffset by animateDpAsState(
        targetValue = itemWidth * selectedIndex,
        animationSpec = spring(
            dampingRatio = 0.62f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "segmentThumbOffset"
    )
    val trackBg = accentColor?.copy(alpha = 0.11f) ?: WangCaiTheme.SurfaceSubtle

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(trackBg)
            .padding(trackPadding)
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .width(itemWidth)
                .height(itemHeight)
                .clip(CircleShape)
                .background(WangCaiTheme.CardWhite)
        )
        Row {
            options.forEachIndexed { idx, label ->
                val isSelected = idx == selectedIndex
                val targetTextColor = when {
                    accentColor != null && isSelected -> accentColor
                    accentColor != null && !isSelected -> accentColor.copy(alpha = 0.58f)
                    isSelected -> WangCaiTheme.InkPrimary
                    else -> WangCaiTheme.InkMuted
                }
                val textColor by animateColorAsState(
                    targetValue = targetTextColor,
                    animationSpec = tween(durationMillis = 200),
                    label = "segmentTextColor"
                )
                val labelScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.05f else 0.96f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "segmentTextScale"
                )
                Box(
                    modifier = Modifier
                        .width(itemWidth)
                        .height(itemHeight)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (!isSelected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(idx)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = if (compact) 10.sp else 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = textColor,
                        modifier = Modifier.graphicsLayer {
                            scaleX = labelScale
                            scaleY = labelScale
                        }
                    )
                }
            }
        }
    }
}

/**
 * 卡片 1 & 2：饮水消耗 (ml) / 吃粮消耗 (g)
 * - 周 / 月 / 年 弹簧滑块 + 滚动汇总数字
 * - 圆角微渐变柱状图 + 均值虚线 + 左右拖拽/点击跟手高亮查值 + HapticFeedback
 */
@Composable
fun ConsumptionStatCard(
    title: String,
    unit: String,
    logs: List<ConsumptionLog>,
    gradTop: Color,
    gradBottom: Color,
    accentTextColor: Color
) {
    var period by remember { mutableStateOf(StatPeriod.WEEK) }
    val haptic = LocalHapticFeedback.current

    val (labels, values) = remember(logs, period) {
        val now = Calendar.getInstance()
        when (period) {
            StatPeriod.WEEK -> {
                val lbls = mutableListOf<String>()
                val vals = mutableListOf<Double>()
                val sdf = SimpleDateFormat("M/d", Locale.CHINA)
                for (i in 6 downTo 0) {
                    val d = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -i) }
                    val v = logs.filter { isSameDay(it.timestamp, d) }.sumOf { -it.amount.toDouble() }.coerceAtLeast(0.0)
                    lbls.add(sdf.format(d.time))
                    vals.add(v)
                }
                lbls to vals
            }
            StatPeriod.MONTH -> {
                val lbls = listOf("第1周", "第2周", "第3周", "第4周")
                val vals = DoubleArray(4)
                for (i in 27 downTo 0) {
                    val d = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -i) }
                    val bucket = ((27 - i) / 7).coerceIn(0, 3)
                    vals[bucket] += logs.filter { isSameDay(it.timestamp, d) }.sumOf { -it.amount.toDouble() }.coerceAtLeast(0.0)
                }
                lbls to vals.toList()
            }
            StatPeriod.YEAR -> {
                val lbls = mutableListOf<String>()
                val vals = mutableListOf<Double>()
                for (i in 11 downTo 0) {
                    val d = (now.clone() as Calendar).apply { add(Calendar.MONTH, -i) }
                    val y = d.get(Calendar.YEAR)
                    val m = d.get(Calendar.MONTH)
                    val v = logs.filter {
                        val c = Calendar.getInstance().apply { timeInMillis = it.timestamp }
                        c.get(Calendar.YEAR) == y && c.get(Calendar.MONTH) == m
                    }.sumOf { -it.amount.toDouble() }.coerceAtLeast(0.0)
                    lbls.add("${m + 1}月")
                    vals.add(v)
                }
                lbls to vals
            }
        }
    }

    val totalValue = remember(values) { values.sum() }
    val avgValue = remember(values) { if (values.isEmpty()) 0.0 else totalValue / values.size }
    val animatedTotal by animateFloatAsState(
        targetValue = totalValue.toFloat(),
        animationSpec = tween(durationMillis = 420),
        label = "consumptionOdometer"
    )
    var activeIndex by remember(period) { mutableStateOf<Int?>(null) }

    LaunchedEffect(activeIndex) {
        if (activeIndex != null) {
            kotlinx.coroutines.delay(3000L)
            activeIndex = null
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(WangCaiTheme.OuterCardRadius),
        color = WangCaiTheme.CardWhite,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, WangCaiTheme.HairlineBorder)
    ) {
        Column(modifier = Modifier.padding(WangCaiTheme.OuterCardPadding)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(gradTop)
                        )
                        Text(
                            text = title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = WangCaiTheme.InkPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = fmtStatNum(animatedTotal.toDouble()),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentTextColor,
                            style = LocalTextStyle.current.tnum()
                        )
                        Text(
                            text = unit,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WangCaiTheme.InkMuted,
                            modifier = Modifier.padding(bottom = 3.dp)
                        )
                        Text(
                            text = "· 均值 ${fmtStatNum(avgValue)}$unit",
                            fontSize = 11.sp,
                            color = WangCaiTheme.InkMuted,
                            style = LocalTextStyle.current.tnum(),
                            modifier = Modifier.padding(bottom = 3.dp)
                        )
                    }
                }

                SpringSegmentSwitcher(
                    options = StatPeriod.entries.map { it.label },
                    selectedIndex = period.ordinal,
                    onSelect = { period = StatPeriod.entries[it] },
                    accentColor = gradTop
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 柱状图 + 均值参考虚线 + 跟手胶囊查值
            val maxVal = remember(values) { (values.maxOrNull() ?: 1.0).coerceAtLeast(1.0) }
            val avgRatio = (avgValue / maxVal).toFloat().coerceIn(0f, 1f)

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val containerWidth = maxWidth
                Column(modifier = Modifier.fillMaxWidth()) {
                    // 柱状图上方统一高度数值行
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        values.forEachIndexed { idx, v ->
                            val isCurrent = activeIndex == idx
                            Text(
                                text = fmtStatNum(v),
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                fontSize = if (values.size > 8) 8.sp else 9.5.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isCurrent) accentTextColor else WangCaiTheme.InkMuted,
                                style = LocalTextStyle.current.tnum(),
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(126.dp)
                            .pointerInput(values, period) {
                                detectTapGestures { offset ->
                                    if (values.isNotEmpty()) {
                                        val idx = ((offset.x / size.width) * values.size).toInt().coerceIn(0, values.lastIndex)
                                        activeIndex = if (activeIndex == idx) null else idx
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            }
                            .pointerInput(values, period) {
                                detectHorizontalDragGestures(
                                    onDragCancel = { activeIndex = null },
                                    onHorizontalDrag = { change, _ ->
                                        change.consume()
                                        if (values.isNotEmpty()) {
                                            val idx = ((change.position.x / size.width) * values.size).toInt().coerceIn(0, values.lastIndex)
                                            if (activeIndex != idx) {
                                                activeIndex = idx
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        }
                                    }
                                )
                            }
                    ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val count = values.size.coerceAtLeast(1)
                    val colW = size.width / count
                    val chartBottom = size.height - 20.dp.toPx()
                    val chartH = chartBottom - 6.dp.toPx()
                    val barW = (colW * 0.48f).coerceIn(10.dp.toPx(), 26.dp.toPx())

                    // 底线
                    drawLine(
                        color = Color(0xFFECEFED),
                        start = Offset(0f, chartBottom),
                        end = Offset(size.width, chartBottom),
                        strokeWidth = 1.dp.toPx()
                    )

                    // 均值参考虚线
                    if (avgValue > 0.0) {
                        val avgY = chartBottom - (chartH * avgRatio)
                        drawLine(
                            color = gradTop.copy(alpha = 0.45f),
                            start = Offset(0f, avgY),
                            end = Offset(size.width, avgY),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        )
                    }

                    values.forEachIndexed { idx, v ->
                        val isAnyActive = activeIndex != null
                        val isCurrent = activeIndex == idx
                        val alphaMul = if (!isAnyActive || isCurrent) 1f else 0.35f
                        val scaleW = if (isCurrent) 1.15f else 1f
                        val ratio = (v / maxVal).toFloat().coerceIn(0f, 1f)
                        val barH = if (v > 0.0) (chartH * ratio).coerceAtLeast(6.dp.toPx()) else 3.dp.toPx()
                        val w = barW * scaleW
                        val left = idx * colW + (colW - w) / 2f
                        val top = chartBottom - barH

                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(gradTop.copy(alpha = alphaMul), gradBottom.copy(alpha = alphaMul)),
                                startY = top,
                                endY = chartBottom
                            ),
                            topLeft = Offset(left, top),
                            size = Size(w, barH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                }

                // X轴标签
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                ) {
                    labels.forEachIndexed { idx, lbl ->
                        val isCurrent = activeIndex == idx
                        Text(
                            text = lbl,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            fontSize = 9.5.sp,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                            color = if (isCurrent) WangCaiTheme.InkPrimary else WangCaiTheme.InkMuted,
                            style = LocalTextStyle.current.tnum(),
                            maxLines = 1
                        )
                    }
                }
            }
            }

            val tipIdx = (activeIndex ?: 0).coerceIn(0, (values.size - 1).coerceAtLeast(0))
            FingerFollowingTooltip(
                visible = activeIndex != null && tipIdx in values.indices,
                activeIndex = tipIdx,
                itemCount = values.size,
                containerWidth = containerWidth,
                text = if (tipIdx in values.indices) "${labels[tipIdx]} · ${fmtStatNum(values[tipIdx])}$unit" else "",
                color = gradTop,
                offsetY = (-12).dp
            )
            }
        }
    }
}

/**
 * 卡片 3：排便与排尿
 * - 周视图（按天）：1:1 正方形无数字积木柱状图（1 次 = 1 块，0 次画浅灰小圆点）
 * - 月视图（按周）& 年视图（按月）：分组圆角渐变柱状图，支持左右滑动查值
 */
@Composable
fun ToiletStatCard(excretionLogs: List<ExcretionLog>) {
    var period by remember { mutableStateOf(StatPeriod.WEEK) }
    val haptic = LocalHapticFeedback.current

    val poopLogs = remember(excretionLogs) { excretionLogs.filter { it.type == ExcretionType.POOP } }
    val peeLogs = remember(excretionLogs) { excretionLogs.filter { it.type == ExcretionType.PEE } }

    val (labels, poopVals, peeVals) = remember(poopLogs, peeLogs, period) {
        val now = Calendar.getInstance()
        when (period) {
            StatPeriod.WEEK -> {
                val lbls = mutableListOf<String>()
                val pVals = mutableListOf<Int>()
                val uVals = mutableListOf<Int>()
                val sdf = SimpleDateFormat("M/d", Locale.CHINA)
                for (i in 6 downTo 0) {
                    val d = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -i) }
                    lbls.add(sdf.format(d.time))
                    pVals.add(poopLogs.count { isSameDay(it.timestamp, d) })
                    uVals.add(peeLogs.count { isSameDay(it.timestamp, d) })
                }
                Triple(lbls, pVals, uVals)
            }
            StatPeriod.MONTH -> {
                val lbls = listOf("第1周", "第2周", "第3周", "第4周")
                val pArr = IntArray(4)
                val uArr = IntArray(4)
                for (i in 27 downTo 0) {
                    val d = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -i) }
                    val bucket = ((27 - i) / 7).coerceIn(0, 3)
                    pArr[bucket] += poopLogs.count { isSameDay(it.timestamp, d) }
                    uArr[bucket] += peeLogs.count { isSameDay(it.timestamp, d) }
                }
                Triple(lbls, pArr.toList(), uArr.toList())
            }
            StatPeriod.YEAR -> {
                val lbls = mutableListOf<String>()
                val pVals = mutableListOf<Int>()
                val uVals = mutableListOf<Int>()
                for (i in 11 downTo 0) {
                    val d = (now.clone() as Calendar).apply { add(Calendar.MONTH, -i) }
                    val y = d.get(Calendar.YEAR)
                    val m = d.get(Calendar.MONTH)
                    lbls.add("${m + 1}月")
                    pVals.add(poopLogs.count {
                        val c = Calendar.getInstance().apply { timeInMillis = it.timestamp }
                        c.get(Calendar.YEAR) == y && c.get(Calendar.MONTH) == m
                    })
                    uVals.add(peeLogs.count {
                        val c = Calendar.getInstance().apply { timeInMillis = it.timestamp }
                        c.get(Calendar.YEAR) == y && c.get(Calendar.MONTH) == m
                    })
                }
                Triple(lbls, pVals, uVals)
            }
        }
    }

    var activeIndex by remember(period) { mutableStateOf<Int?>(null) }

    LaunchedEffect(activeIndex) {
        if (activeIndex != null) {
            kotlinx.coroutines.delay(3000L)
            activeIndex = null
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(WangCaiTheme.OuterCardRadius),
        color = WangCaiTheme.CardWhite,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, WangCaiTheme.HairlineBorder)
    ) {
        Column(modifier = Modifier.padding(WangCaiTheme.OuterCardPadding)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "拉撒",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = WangCaiTheme.InkPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(WangCaiTheme.PoopBrown))
                            Text(
                                text = "拉${poopVals.sum()}次",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = WangCaiTheme.PoopBrown,
                                style = LocalTextStyle.current.tnum()
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(WangCaiTheme.PeeBlue))
                            Text(
                                text = "撒${peeVals.sum()}次",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = WangCaiTheme.PeeBlue,
                                style = LocalTextStyle.current.tnum()
                            )
                        }
                    }
                }

                SpringSegmentSwitcher(
                    options = StatPeriod.entries.map { it.label },
                    selectedIndex = period.ordinal,
                    onSelect = { period = StatPeriod.entries[it] },
                    accentColor = WangCaiTheme.SagePrimary
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val containerWidth = maxWidth

                AnimatedContent(
                    targetState = period,
                    transitionSpec = {
                        val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                        (fadeIn(tween(220)) + slideInHorizontally(animationSpec = WangCaiTheme.studioSpring()) { it / 6 * dir })
                            .togetherWith(fadeOut(tween(150)) + slideOutHorizontally(tween(150)) { -it / 6 * dir })
                            .using(SizeTransform(clip = false))
                    },
                    label = "toiletPeriodContent"
                ) { targetPeriod ->
                if (targetPeriod == StatPeriod.WEEK) {
                    val maxDayCount = maxOf(poopVals.maxOrNull() ?: 0, peeVals.maxOrNull() ?: 0, 2).coerceAtMost(6)
                    val brickAreaHeight = ((maxDayCount * 13 + 8) * 2).dp
                    // 周视图：1:1 正方形无数字积木柱状图（预留充足高度，支持跟手滑动查值）
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(poopVals, peeVals) {
                                detectHorizontalDragGestures(
                                    onDragCancel = { activeIndex = null },
                                    onHorizontalDrag = { change, _ ->
                                        change.consume()
                                        val idx = ((change.position.x / size.width) * labels.size).toInt().coerceIn(0, labels.lastIndex)
                                        if (activeIndex != idx) {
                                            activeIndex = idx
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                )
                            },
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                    labels.forEachIndexed { idx, lbl ->
                        val p = poopVals[idx]
                        val u = peeVals[idx]
                        val isCurrent = activeIndex == idx
                        val alpha = if (activeIndex == null || isCurrent) 1f else 0.4f

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .graphicsLayer { this.alpha = alpha }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    activeIndex = if (activeIndex == idx) null else idx
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(brickAreaHeight)
                                    .padding(bottom = 4.dp),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    // 拉屎积木柱
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        if (p <= 0) {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFFDCE3DF))
                                            )
                                        } else {
                                            repeat(p.coerceAtMost(6)) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(11.dp)
                                                        .clip(RoundedCornerShape(3.dp))
                                                        .background(WangCaiTheme.PoopBrown)
                                                )
                                            }
                                        }
                                    }
                                    // 撒尿积木柱
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        if (u <= 0) {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFFDCE3DF))
                                            )
                                        } else {
                                            repeat(u.coerceAtMost(6)) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(11.dp)
                                                        .clip(RoundedCornerShape(3.dp))
                                                        .background(WangCaiTheme.PeeBlue)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = Color(0xFFECEFED), thickness = 1.dp)
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = lbl,
                                fontSize = 9.5.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                color = if (isCurrent) WangCaiTheme.InkPrimary else WangCaiTheme.InkMuted,
                                style = LocalTextStyle.current.tnum(),
                                maxLines = 1
                            )
                        }
                    }
                }
            } else {
                // 月视图 & 年视图：分组圆角渐变柱状图（使用 Column 纵向排布，避免数值行与柱状图重叠）
                val maxPair = remember(poopVals, peeVals) {
                    maxOf(poopVals.maxOrNull() ?: 1, peeVals.maxOrNull() ?: 1, 1)
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    // 柱状图上方统一高度数值行（便便/尿尿）
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        labels.indices.forEach { idx ->
                            val isCurrent = activeIndex == idx
                            Text(
                                text = "${poopVals[idx]}/${peeVals[idx]}",
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                fontSize = if (labels.size > 8) 7.5.sp else 9.5.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isCurrent) WangCaiTheme.InkPrimary else WangCaiTheme.InkMuted,
                                style = LocalTextStyle.current.tnum(),
                                maxLines = 1
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                        .pointerInput(poopVals, peeVals, period) {
                            detectTapGestures { offset ->
                                val idx = ((offset.x / size.width) * labels.size).toInt().coerceIn(0, labels.lastIndex)
                                activeIndex = if (activeIndex == idx) null else idx
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        .pointerInput(poopVals, peeVals, period) {
                            detectHorizontalDragGestures(
                                onDragCancel = { activeIndex = null },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    val idx = ((change.position.x / size.width) * labels.size).toInt().coerceIn(0, labels.lastIndex)
                                    if (activeIndex != idx) {
                                        activeIndex = idx
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val count = labels.size.coerceAtLeast(1)
                        val colW = size.width / count
                        val chartBottom = size.height - 20.dp.toPx()
                        val chartH = chartBottom - 6.dp.toPx()
                        val singleW = if (count <= 4) 16.dp.toPx() else 9.dp.toPx()
                        val pairGap = 3.dp.toPx()

                        drawLine(
                            color = Color(0xFFECEFED),
                            start = Offset(0f, chartBottom),
                            end = Offset(size.width, chartBottom),
                            strokeWidth = 1.dp.toPx()
                        )

                        for (i in 0 until count) {
                            val isAnyActive = activeIndex != null
                            val isCurrent = activeIndex == i
                            val alphaMul = if (!isAnyActive || isCurrent) 1f else 0.35f
                            val groupW = singleW * 2 + pairGap
                            val startX = i * colW + (colW - groupW) / 2f

                            val pH = if (poopVals[i] > 0) (chartH * (poopVals[i].toFloat() / maxPair)).coerceAtLeast(6.dp.toPx()) else 3.dp.toPx()
                            val uH = if (peeVals[i] > 0) (chartH * (peeVals[i].toFloat() / maxPair)).coerceAtLeast(6.dp.toPx()) else 3.dp.toPx()

                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        WangCaiTheme.PoopBrown.copy(alpha = alphaMul),
                                        Color(0xFFB59B8E).copy(alpha = alphaMul)
                                    ),
                                    startY = chartBottom - pH,
                                    endY = chartBottom
                                ),
                                topLeft = Offset(startX, chartBottom - pH),
                                size = Size(singleW, pH),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )

                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        WangCaiTheme.PeeBlue.copy(alpha = alphaMul),
                                        Color(0xFF8EC7F0).copy(alpha = alphaMul)
                                    ),
                                    startY = chartBottom - uH,
                                    endY = chartBottom
                                ),
                                topLeft = Offset(startX + singleW + pairGap, chartBottom - uH),
                                size = Size(singleW, uH),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                    ) {
                        labels.forEachIndexed { idx, lbl ->
                            val isCurrent = activeIndex == idx
                            Text(
                                text = lbl,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                fontSize = 9.5.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                color = if (isCurrent) WangCaiTheme.InkPrimary else WangCaiTheme.InkMuted,
                                style = LocalTextStyle.current.tnum(),
                                maxLines = 1
                            )
                        }
                    }
                }
                }
            }
            }

            val tipIdx = (activeIndex ?: 0).coerceIn(0, (labels.size - 1).coerceAtLeast(0))
            FingerFollowingTooltip(
                visible = activeIndex != null && tipIdx in labels.indices,
                activeIndex = tipIdx,
                itemCount = labels.size,
                containerWidth = containerWidth,
                text = if (tipIdx in labels.indices) "${labels[tipIdx]} · 拉${poopVals[tipIdx]}次 撒${peeVals[tipIdx]}次" else "",
                color = WangCaiTheme.SagePrimary,
                offsetY = (-10).dp
            )
            }
        }
    }
}

/**
 * 卡片 4：用药与零食周期（合并大卡）
 * - 每项独立配备 天 / 月 / 年 切换及「X天前 · 打卡」按钮（用药超 7 天未记录高亮暖琥珀提醒）
 * - 天视图（近 14 天）：1:1 无数字积木柱，点击某天弹轻提示看真实用量
 * - 月/年视图：原色圆角渐变柱状图
 */
private data class CycleFilterOption(
    val key: String,
    val name: String,
    val color: Color,
    val daysSince: Int?
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedSnackCycleCard(
    medications: List<Medication>,
    medicationLogs: List<MedicationLog>,
    snacks: List<Snack>,
    snackLogs: List<SnackLog>,
    onCheckinMed: (Medication) -> Unit,
    onCheckinSnack: (Snack) -> Unit
) {
    var showFilterPanel by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val prefs = remember(context) { context.getSharedPreferences("stats_prefs", Context.MODE_PRIVATE) }
    var hiddenIds by remember {
        mutableStateOf(prefs.getStringSet("hidden_cycle_ids", emptySet())?.toSet() ?: emptySet())
    }

    fun updateHiddenIds(next: Set<String>) {
        hiddenIds = next
        prefs.edit { putStringSet("hidden_cycle_ids", next) }
    }

    val now = remember { System.currentTimeMillis() }
    val filterOptions = remember(medications, medicationLogs, snacks, snackLogs, now) {
        val medOpts = medications.map { med ->
            val logs = medicationLogs.filter {
                it.medicationId == med.id || (it.medicationName == med.name && it.medicationName.isNotBlank())
            }
            val latestTs = logs.maxOfOrNull { it.timestamp }
            val days = latestTs?.let { TimeUnit.MILLISECONDS.toDays((now - it).coerceAtLeast(0L)).toInt() }
            CycleFilterOption("med_${med.id}", med.name, resolveMedicationColor(med.name), days)
        }
        val snackOpts = snacks.map { snack ->
            val logs = snackLogs.filter {
                it.snackId == snack.id || (it.snackName == snack.name && it.snackName.isNotBlank())
            }
            val latestTs = logs.maxOfOrNull { it.timestamp }
            val days = latestTs?.let { TimeUnit.MILLISECONDS.toDays((now - it).coerceAtLeast(0L)).toInt() }
            CycleFilterOption("snack_${snack.id}", snack.name, WangCaiTheme.SnackApricot, days)
        }
        medOpts + snackOpts
    }

    val visibleMeds = remember(medications, hiddenIds) {
        medications.filter { "med_${it.id}" !in hiddenIds }
    }
    val visibleSnacks = remember(snacks, hiddenIds) {
        snacks.filter { "snack_${it.id}" !in hiddenIds }
    }
    val totalCount = filterOptions.size
    val visibleCount = filterOptions.count { it.key !in hiddenIds }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(WangCaiTheme.OuterCardRadius),
        color = WangCaiTheme.CardWhite,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, WangCaiTheme.HairlineBorder)
    ) {
        Column(modifier = Modifier.padding(WangCaiTheme.OuterCardPadding)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (medications.isEmpty()) "零食" else "用药与零食",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = WangCaiTheme.InkPrimary
                )
                if (totalCount > 0) {
                    val filterBg = if (showFilterPanel) WangCaiTheme.SagePrimary else WangCaiTheme.SageSoft
                    val filterInk = if (showFilterPanel) Color.White else WangCaiTheme.SageDark
                    Surface(
                        shape = CircleShape,
                        color = filterBg,
                        modifier = Modifier
                            .height(26.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showFilterPanel = !showFilterPanel
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "显示筛选",
                                tint = filterInk,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (visibleCount == totalCount) "显示项" else "$visibleCount/$totalCount",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = filterInk,
                                style = LocalTextStyle.current.tnum()
                            )
                        }
                    }
                }
            }

            // 展开复选面板：支持单独勾选展示某一项，隐藏长期未更新的旧项目
            AnimatedVisibility(
                visible = showFilterPanel && totalCount > 0,
                enter = fadeIn(tween(180)) + expandVertically(animationSpec = WangCaiTheme.studioSpring()),
                exit = fadeOut(tween(140)) + shrinkVertically(animationSpec = WangCaiTheme.studioSpring())
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = WangCaiTheme.BgApp,
                    border = BorderStroke(1.dp, WangCaiTheme.HairlineBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "勾选显示项目",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = WangCaiTheme.InkSecondary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    shape = CircleShape,
                                    color = WangCaiTheme.CardWhite,
                                    border = BorderStroke(1.dp, WangCaiTheme.HairlineBorder),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            val staleKeys = filterOptions
                                                .filter { it.daysSince == null || it.daysSince > 30 }
                                                .map { it.key }
                                                .toSet()
                                            updateHiddenIds(staleKeys)
                                        }
                                ) {
                                    Text(
                                        text = "仅近30天",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = WangCaiTheme.SageDark,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = WangCaiTheme.CardWhite,
                                    border = BorderStroke(1.dp, WangCaiTheme.HairlineBorder),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { updateHiddenIds(emptySet()) }
                                ) {
                                    Text(
                                        text = "全选",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = WangCaiTheme.SageDark,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            filterOptions.forEach { opt ->
                                val isChecked = opt.key !in hiddenIds
                                val chipBg = if (isChecked) opt.color.copy(alpha = 0.13f) else WangCaiTheme.CardWhite
                                val chipBorder = if (isChecked) opt.color.copy(alpha = 0.32f) else WangCaiTheme.HairlineBorder
                                val chipText = if (isChecked) opt.color else WangCaiTheme.InkMuted

                                Surface(
                                    shape = CircleShape,
                                    color = chipBg,
                                    border = BorderStroke(1.dp, chipBorder),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            val next = if (isChecked) hiddenIds + opt.key else hiddenIds - opt.key
                                            updateHiddenIds(next)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(if (isChecked) opt.color else WangCaiTheme.InkMuted.copy(alpha = 0.4f))
                                        )
                                        Text(
                                            text = opt.name,
                                            fontSize = 11.sp,
                                            fontWeight = if (isChecked) FontWeight.Bold else FontWeight.Medium,
                                            color = chipText
                                        )
                                        if (opt.daysSince != null && opt.daysSince >= 30) {
                                            Text(
                                                text = "${opt.daysSince}天前",
                                                fontSize = 9.5.sp,
                                                color = WangCaiTheme.InkMuted,
                                                style = LocalTextStyle.current.tnum()
                                            )
                                        }
                                        if (isChecked) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "已选中",
                                                tint = opt.color,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (medications.isEmpty() && snacks.isEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "暂未添加药品或零食，可在首页右下角 + 中新增",
                    fontSize = 12.sp,
                    color = WangCaiTheme.InkMuted
                )
            } else if (visibleMeds.isEmpty() && visibleSnacks.isEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "已隐藏全部项目，点击右上角「$visibleCount/$totalCount」勾选需要展示的药品或零食",
                    fontSize = 11.5.sp,
                    color = WangCaiTheme.InkMuted,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    visibleMeds.forEachIndexed { idx, med ->
                        if (idx > 0) HorizontalDivider(color = WangCaiTheme.SurfaceSubtle)
                        val logs = remember(medicationLogs, med) {
                            medicationLogs.filter {
                                it.medicationId == med.id || (it.medicationName == med.name && it.medicationName.isNotBlank())
                            }
                        }
                        val medColor = resolveMedicationColor(med.name)
                        CycleItemRow(
                            name = med.name,
                            unit = med.unit,
                            isMedication = true,
                            baseColor = medColor,
                            lightColor = medColor.copy(alpha = 0.55f),
                            brickIconRes = null,
                            timestampsAndAmounts = logs.map { it.timestamp to it.dosage.toDouble() },
                            onCheckin = { onCheckinMed(med) }
                        )
                    }

                    visibleSnacks.forEachIndexed { idx, snack ->
                        if (visibleMeds.isNotEmpty() || idx > 0) HorizontalDivider(color = WangCaiTheme.SurfaceSubtle)
                        val logs = remember(snackLogs, snack) {
                            snackLogs.filter {
                                it.snackId == snack.id || (it.snackName == snack.name && it.snackName.isNotBlank())
                            }
                        }
                        CycleItemRow(
                            name = snack.name,
                            unit = snack.unit,
                            isMedication = false,
                            baseColor = WangCaiTheme.SnackApricot,
                            lightColor = Color(0xFFF0C78E),
                            brickIconRes = resolveSnackBrickIconRes(snack.name),
                            timestampsAndAmounts = logs.map { it.timestamp to it.amount.toDouble() },
                            onCheckin = { onCheckinSnack(snack) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CycleItemRow(
    name: String,
    unit: String,
    isMedication: Boolean,
    baseColor: Color,
    lightColor: Color,
    brickIconRes: Int? = null,
    timestampsAndAmounts: List<Pair<Long, Double>>,
    onCheckin: () -> Unit
) {
    var period by remember { mutableStateOf(CyclePeriod.DAY) }
    val haptic = LocalHapticFeedback.current
    val now = remember { System.currentTimeMillis() }

    var activeIdx by remember(period) { mutableStateOf<Int?>(null) }
    LaunchedEffect(activeIdx) {
        if (activeIdx != null) {
            kotlinx.coroutines.delay(3000L)
            activeIdx = null
        }
    }

    val latestTs = remember(timestampsAndAmounts) { timestampsAndAmounts.maxOfOrNull { it.first } }
    val daysSince = remember(latestTs, now) {
        if (latestTs == null) null
        else TimeUnit.MILLISECONDS.toDays((now - latestTs).coerceAtLeast(0L)).toInt()
    }
    val isOverdue = isMedication && (daysSince == null || daysSince >= 7)

    val (labels, values, rawDates) = remember(timestampsAndAmounts, period) {
        val calNow = Calendar.getInstance()
        when (period) {
            CyclePeriod.DAY -> {
                val lbls = mutableListOf<String>()
                val vals = mutableListOf<Double>()
                val dates = mutableListOf<String>()
                val tipFmt = SimpleDateFormat("M月d日", Locale.CHINA)
                for (i in 13 downTo 0) {
                    val d = (calNow.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -i) }
                    val v = timestampsAndAmounts.filter { isSameDay(it.first, d) }.sumOf { it.second }
                    lbls.add(d.get(Calendar.DAY_OF_MONTH).toString())
                    vals.add(v)
                    dates.add(tipFmt.format(d.time))
                }
                Triple(lbls, vals, dates)
            }
            CyclePeriod.MONTH -> {
                val lbls = listOf("第1周", "第2周", "第3周", "第4周")
                val arr = DoubleArray(4)
                for (i in 27 downTo 0) {
                    val d = (calNow.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -i) }
                    val bucket = ((27 - i) / 7).coerceIn(0, 3)
                    arr[bucket] += timestampsAndAmounts.filter { isSameDay(it.first, d) }.sumOf { it.second }
                }
                Triple(lbls, arr.toList(), lbls)
            }
            CyclePeriod.YEAR -> {
                val lbls = mutableListOf<String>()
                val vals = mutableListOf<Double>()
                for (i in 11 downTo 0) {
                    val d = (calNow.clone() as Calendar).apply { add(Calendar.MONTH, -i) }
                    val y = d.get(Calendar.YEAR)
                    val m = d.get(Calendar.MONTH)
                    val v = timestampsAndAmounts.filter {
                        val c = Calendar.getInstance().apply { timeInMillis = it.first }
                        c.get(Calendar.YEAR) == y && c.get(Calendar.MONTH) == m
                    }.sumOf { it.second }
                    lbls.add("${m + 1}")
                    vals.add(v)
                }
                Triple(lbls, vals, lbls.map { "${it}月" })
            }
        }
    }

    val periodSum = remember(values) { values.sum() }
    val periodLabel = when (period) {
        CyclePeriod.DAY -> "近14天"
        CyclePeriod.MONTH -> "本月"
        CyclePeriod.YEAR -> "今年"
    }

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(baseColor))
                Text(
                    text = name,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = WangCaiTheme.InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$periodLabel ${fmtStatNum(periodSum)}$unit",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = WangCaiTheme.InkMuted,
                    style = LocalTextStyle.current.tnum(),
                    maxLines = 1
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SpringSegmentSwitcher(
                    options = CyclePeriod.entries.map { it.label },
                    selectedIndex = period.ordinal,
                    onSelect = { period = CyclePeriod.entries[it] },
                    compact = true,
                    accentColor = baseColor
                )

                val badgeBg = baseColor.copy(alpha = 0.12f)
                val badgeBorder = BorderStroke(
                    width = 1.dp,
                    color = if (isOverdue) WangCaiTheme.OverdueAmberBorder else baseColor.copy(alpha = 0.24f)
                )
                val checkinLabel = when (daysSince) {
                    null -> "暂无 · 打卡"
                    0 -> "今日 · +打卡"
                    else -> "${daysSince}天前 · 打卡"
                }

                Surface(
                    shape = CircleShape,
                    color = badgeBg,
                    border = badgeBorder,
                    modifier = Modifier
                        .height(28.dp)
                        .clip(CircleShape)
                        .clickable { onCheckin() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isOverdue) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(WangCaiTheme.OverdueAmberText)
                            )
                        }
                        Text(
                            text = checkinLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = baseColor,
                            style = LocalTextStyle.current.tnum()
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        AnimatedContent(
            targetState = period,
            transitionSpec = {
                val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                (fadeIn(tween(220)) + slideInHorizontally(
                    animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow)
                ) { it / 5 * dir })
                    .togetherWith(fadeOut(tween(150)) + slideOutHorizontally(tween(150)) { -it / 5 * dir })
                    .using(SizeTransform(clip = false))
            },
            label = "cyclePeriodContent"
        ) { targetPeriod ->
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val containerWidth = maxWidth

            val chartInteractModifier = Modifier
                .fillMaxWidth()
                .pointerInput(values, targetPeriod) {
                    detectTapGestures { offset ->
                        if (values.isNotEmpty()) {
                            val idx = ((offset.x / size.width) * values.size).toInt().coerceIn(0, values.lastIndex)
                            activeIdx = if (activeIdx == idx) null else idx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                }
                .pointerInput(values, targetPeriod) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            if (values.isNotEmpty()) {
                                val idx = ((change.position.x / size.width) * values.size).toInt().coerceIn(0, values.lastIndex)
                                if (activeIdx != idx) {
                                    activeIdx = idx
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        }
                    )
                }

            Box(modifier = Modifier.fillMaxWidth()) {
                if (targetPeriod == CyclePeriod.DAY) {
                    // 14 天 1:1 无数字积木柱（支持点按与横向滑动跟手查值）
                    Row(
                        modifier = chartInteractModifier.padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        values.forEachIndexed { idx, v ->
                            val blocks = if (v <= 0.0) 0 else kotlin.math.ceil(v).toInt().coerceIn(1, 4)
                            val colAlpha = if (activeIdx == null || activeIdx == idx) 1f else 0.38f
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .graphicsLayer { alpha = colAlpha },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier.height(48.dp),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    if (blocks == 0) {
                                        Box(
                                            modifier = Modifier
                                                .padding(bottom = 3.dp)
                                                .size(4.5.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFDCE3DF))
                                        )
                                    } else {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            repeat(blocks) {
                                                if (brickIconRes != null) {
                                                    Image(
                                                        painter = painterResource(brickIconRes),
                                                        contentDescription = name,
                                                        modifier = Modifier.size(13.dp),
                                                        contentScale = ContentScale.Fit
                                                    )
                                                } else {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .clip(RoundedCornerShape(2.5.dp))
                                                            .background(baseColor)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = labels[idx],
                                    fontSize = 8.5.sp,
                                    fontWeight = if (activeIdx == idx) FontWeight.Bold else FontWeight.Normal,
                                    color = if (activeIdx == idx) baseColor else WangCaiTheme.InkMuted,
                                    style = LocalTextStyle.current.tnum(),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                } else {
                    // 月/年 原色圆角渐变柱状图（支持点按与横向滑动跟手查值）
                    val maxVal = remember(values) { (values.maxOrNull() ?: 1.0).coerceAtLeast(1.0) }
                    Column(modifier = chartInteractModifier) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            values.forEachIndexed { idx, v ->
                                val isCurrent = activeIdx == idx
                                Text(
                                    text = fmtStatNum(v),
                                    modifier = Modifier.weight(1f),
                                    textAlign = TextAlign.Center,
                                    fontSize = if (values.size > 8) 8.sp else 9.5.sp,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (isCurrent) baseColor else WangCaiTheme.InkMuted,
                                    style = LocalTextStyle.current.tnum(),
                                    maxLines = 1
                                )
                            }
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(76.dp)) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val count = values.size.coerceAtLeast(1)
                                val colW = size.width / count
                                val chartBottom = size.height - 18.dp.toPx()
                                val chartH = chartBottom - 4.dp.toPx()
                                val barW = if (count <= 4) 22.dp.toPx() else 10.dp.toPx()

                                drawLine(
                                    color = Color(0xFFECEFED),
                                    start = Offset(0f, chartBottom),
                                    end = Offset(size.width, chartBottom),
                                    strokeWidth = 1.dp.toPx()
                                )

                                values.forEachIndexed { idx, v ->
                                    val isAnyActive = activeIdx != null
                                    val isCurrent = activeIdx == idx
                                    val alphaMul = if (!isAnyActive || isCurrent) 1f else 0.35f
                                    val ratio = (v / maxVal).toFloat().coerceIn(0f, 1f)
                                    val barH = if (v > 0.0) (chartH * ratio).coerceAtLeast(5.dp.toPx()) else 2.5.dp.toPx()
                                    val left = idx * colW + (colW - barW) / 2f
                                    val top = chartBottom - barH
                                    drawRoundRect(
                                        brush = Brush.verticalGradient(
                                            colors = listOf(baseColor.copy(alpha = alphaMul), lightColor.copy(alpha = alphaMul)),
                                            startY = top,
                                            endY = chartBottom
                                        ),
                                        topLeft = Offset(left, top),
                                        size = Size(barW, barH),
                                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                    )
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter)) {
                                labels.forEachIndexed { idx, lbl ->
                                    val isCurrent = activeIdx == idx
                                    Text(
                                        text = lbl,
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.Center,
                                        fontSize = 8.5.sp,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isCurrent) baseColor else WangCaiTheme.InkMuted,
                                        style = LocalTextStyle.current.tnum(),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // 跟随手指点击/滑动柱子的彩色悬浮胶囊（仅显示日期 · 数值，3秒自动消失）
                val tipIdx = (activeIdx ?: 0).coerceIn(0, (values.size - 1).coerceAtLeast(0))
                val v = values.getOrElse(tipIdx) { 0.0 }
                val dateTxt = rawDates.getOrElse(tipIdx) { labels.getOrElse(tipIdx) { "" } }
                val tipText = if (v > 0.0) "$dateTxt · ${fmtStatNum(v)}$unit" else "$dateTxt · 未记录"
                FingerFollowingTooltip(
                    visible = activeIdx != null && tipIdx in values.indices,
                    activeIndex = tipIdx,
                    itemCount = values.size,
                    containerWidth = containerWidth,
                    text = tipText,
                    color = baseColor,
                    offsetY = (-6).dp
                )
            }
        }
        }
    }
}

/**
 * 卡片 5：体重与驱虫概览（双列小卡）
 */
@Composable
fun WeightDewormOverviewCard(
    weightLogs: List<WeightLog>,
    dewormingLogs: List<DewormingLog>
) {
    val sortedWeights = remember(weightLogs) { weightLogs.sortedByDescending { it.timestamp } }
    val latestWeight = sortedWeights.firstOrNull()
    val prevWeight = sortedWeights.getOrNull(1)
    val delta = remember(latestWeight, prevWeight) {
        if (latestWeight != null && prevWeight != null) {
            ((latestWeight.weight - prevWeight.weight) * 100f).roundToInt() / 100f
        } else null
    }

    val now = remember { System.currentTimeMillis() }
    val lastInternal = remember(dewormingLogs) {
        dewormingLogs.filter { it.type == DewormingType.INTERNAL }.maxByOrNull { it.timestamp }
    }
    val lastExternal = remember(dewormingLogs) {
        dewormingLogs.filter { it.type == DewormingType.EXTERNAL }.maxByOrNull { it.timestamp }
    }
    val internalDays = lastInternal?.let { TimeUnit.MILLISECONDS.toDays((now - it.timestamp).coerceAtLeast(0L)).toInt() }
    val externalDays = lastExternal?.let { TimeUnit.MILLISECONDS.toDays((now - it.timestamp).coerceAtLeast(0L)).toInt() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 左列：体重概览
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            shape = RoundedCornerShape(WangCaiTheme.OuterCardRadius),
            color = WangCaiTheme.CardWhite,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, WangCaiTheme.HairlineBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(WangCaiTheme.WeightIndigo))
                    Text("最新体重", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = WangCaiTheme.InkSecondary)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = latestWeight?.let { "${it.weight}" } ?: "--",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WangCaiTheme.WeightIndigo,
                        style = LocalTextStyle.current.tnum()
                    )
                    Text("kg", fontSize = 11.sp, color = WangCaiTheme.InkMuted, modifier = Modifier.padding(bottom = 3.dp))
                }
                Spacer(modifier = Modifier.height(4.dp))
                val deltaStr = when {
                    delta == null -> "暂无对比"
                    delta > 0f -> "较上次 +${delta}kg"
                    delta < 0f -> "较上次 ${delta}kg"
                    else -> "较上次持平"
                }
                Text(
                    text = deltaStr,
                    fontSize = 10.5.sp,
                    color = WangCaiTheme.InkSecondary,
                    style = LocalTextStyle.current.tnum()
                )
                latestWeight?.note?.takeIf { it.isNotBlank() }?.let { note ->
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = note,
                        fontSize = 10.sp,
                        color = WangCaiTheme.InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 右列：驱虫概览（内驱/外驱左右布局，天数在对应下方）
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            shape = RoundedCornerShape(WangCaiTheme.OuterCardRadius),
            color = WangCaiTheme.CardWhite,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, WangCaiTheme.HairlineBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(WangCaiTheme.DewormTeal))
                    Text("驱虫距上次", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = WangCaiTheme.InkSecondary)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "内驱",
                            fontSize = 11.sp,
                            color = WangCaiTheme.InkSecondary,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = internalDays?.let { if (it == 0) "今天" else "${it}天" } ?: "暂无",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = WangCaiTheme.DewormTeal,
                            style = LocalTextStyle.current.tnum(),
                            maxLines = 1
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "外驱",
                            fontSize = 11.sp,
                            color = WangCaiTheme.InkSecondary,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = externalDays?.let { if (it == 0) "今天" else "${it}天" } ?: "暂无",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = WangCaiTheme.DewormTeal,
                            style = LocalTextStyle.current.tnum(),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
