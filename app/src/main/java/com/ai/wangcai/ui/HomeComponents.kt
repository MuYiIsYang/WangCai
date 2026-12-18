package com.ai.wangcai.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.ai.wangcai.R
import com.ai.wangcai.data.*
import com.ai.wangcai.viewmodel.PetViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

/**
 * 计算宠物年龄文案（如 "4岁7个月" 或 "8个月"），无法解析时返回 null
 */
fun formatPetAgeText(birthdayStr: String?): String? {
    if (birthdayStr.isNullOrBlank()) return null
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA)
        val bday = sdf.parse(birthdayStr.trim()) ?: return null
        val bCal = Calendar.getInstance().apply { time = bday }
        val now = Calendar.getInstance()
        var years = now.get(Calendar.YEAR) - bCal.get(Calendar.YEAR)
        var months = now.get(Calendar.MONTH) - bCal.get(Calendar.MONTH)
        if (now.get(Calendar.DAY_OF_MONTH) < bCal.get(Calendar.DAY_OF_MONTH)) {
            months -= 1
        }
        if (months < 0) {
            years -= 1
            months += 12
        }
        when {
            years < 0 -> null
            years == 0 -> "${months.coerceAtLeast(0)}月"
            months == 0 -> "${years}岁"
            else -> "${years}岁${months}月"
        }
    } catch (_: Exception) {
        null
    }
}

/**
 * 模块 1：可折叠日历卡片（含宠物档案入口、云同步/账户入口、月/周切换与 Spring 滑行高亮框）
 */
@Composable
fun CollapsibleCalendarCard(
    viewModel: PetViewModel,
    selectedDate: Calendar,
    modifier: Modifier = Modifier,
    cloudSyncEnabled: Boolean,
    onCloudSyncToggle: (Boolean) -> Unit,
    onDateSelected: (Calendar) -> Unit,
    onDateClicked: (Calendar, Offset, IntSize) -> Unit,
    onAccountClick: () -> Unit,
    onPetProfileClick: () -> Unit
) {
    var currentMonthMillis by rememberSaveable { mutableLongStateOf(selectedDate.timeInMillis) }
    val currentMonth = remember(currentMonthMillis) {
        Calendar.getInstance().apply { timeInMillis = currentMonthMillis }
    }

    val foodLogs by viewModel.foodLogs.collectAsState()
    val waterLogs by viewModel.waterLogs.collectAsState()
    val excretionLogs by viewModel.excretionLogs.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val petProfile by viewModel.petProfile.collectAsState()
    val haptic = LocalHapticFeedback.current

    var showSyncTypeDialog by remember { mutableStateOf(false) }
    var pendingSyncIsUpload by remember { mutableStateOf(true) }

    // 当选中日期切到其他月份时，同步切换当前展示月份
    LaunchedEffect(selectedDate.get(Calendar.YEAR), selectedDate.get(Calendar.MONTH)) {
        if (currentMonth.get(Calendar.YEAR) != selectedDate.get(Calendar.YEAR) ||
            currentMonth.get(Calendar.MONTH) != selectedDate.get(Calendar.MONTH)
        ) {
            currentMonthMillis = selectedDate.timeInMillis
        }
    }

    val daysInMonth = remember(currentMonthMillis) {
        val list = mutableListOf<Calendar?>()
        val temp = (currentMonth.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
        val firstDayOfWeek = temp.get(Calendar.DAY_OF_WEEK) - 1
        repeat(firstDayOfWeek) { list.add(null) }
        val maxDays = temp.getActualMaximum(Calendar.DAY_OF_MONTH)
        repeat(maxDays) {
            list.add(temp.clone() as Calendar)
            temp.add(Calendar.DAY_OF_MONTH, 1)
        }
        while (list.size % 7 != 0) { list.add(null) }
        list
    }
    val weekRows = remember(daysInMonth) { daysInMonth.chunked(7) }

    // 计算当前选中日期在月网格中的行/列索引，用于单周锚定与 Spring 滑行高亮
    val selectedRowIndex = remember(weekRows, selectedDate) {
        weekRows.indexOfFirst { row -> row.any { it != null && isSameDay(it, selectedDate) } }
            .coerceAtLeast(0)
    }
    val selectedColIndex = remember(weekRows, selectedRowIndex, selectedDate) {
        weekRows.getOrNull(selectedRowIndex)
            ?.indexOfFirst { it != null && isSameDay(it, selectedDate) }
            ?.coerceAtLeast(0) ?: 0
    }
    val hasSelectedInMonth = remember(daysInMonth, selectedDate) {
        daysInMonth.any { it != null && isSameDay(it, selectedDate) }
    }

    val profileSubtitle = remember(petProfile) {
        val name = petProfile?.nickname?.takeIf { it.isNotBlank() } ?: "咪咪"
        val age = formatPetAgeText(petProfile?.birthday)
        listOfNotNull(name, age).joinToString(" · ")
    }

    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(WangCaiTheme.OuterCardRadius),
        color = WangCaiTheme.CardWhite,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, WangCaiTheme.HairlineBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .let { if (isLandscape) it.fillMaxHeight() else it }
                .padding(
                    horizontal = if (isLandscape) 12.dp else WangCaiTheme.OuterCardPadding,
                    vertical = if (isLandscape) 8.dp else WangCaiTheme.OuterCardPadding
                )
        ) {
            // 顶部栏：宠物头像 + 月份切换 + 宠物档案副标题 + 右侧操作区
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(WangCaiTheme.SageSoft)
                            .clickable { onPetProfileClick() },
                        contentAlignment = Alignment.Center
                    ) {
                        val avatarPath = petProfile?.avatarPath
                        if (avatarPath != null) {
                            AsyncImage(
                                model = avatarPath,
                                contentDescription = "宠物头像",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Pets,
                                contentDescription = "宠物档案",
                                tint = WangCaiTheme.SagePrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = SimpleDateFormat("yy/MM", Locale.CHINA).format(currentMonth.time),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                ).tnum(),
                                color = WangCaiTheme.InkPrimary,
                                maxLines = 1
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = WangCaiTheme.SageSoft,
                                modifier = Modifier.clickable {
                                    val today = Calendar.getInstance()
                                    currentMonthMillis = today.timeInMillis
                                    onDateSelected(today)
                                }
                            ) {
                                Text(
                                    text = "本月",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WangCaiTheme.SageDark,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onPetProfileClick() }
                                .padding(horizontal = 2.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = profileSubtitle,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp).tnum(),
                                color = WangCaiTheme.InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = "›",
                                fontSize = 12.sp,
                                color = WangCaiTheme.InkMuted
                            )
                        }
                    }
                }

                // 右侧：云同步与账户图标
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {

                    IconButton(
                        onClick = { onCloudSyncToggle(!cloudSyncEnabled) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = if (cloudSyncEnabled) Icons.Default.CloudQueue else Icons.Default.CloudOff,
                            contentDescription = "同步切换",
                            tint = WangCaiTheme.SagePrimary,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    if (cloudSyncEnabled) {
                        val config by viewModel.supabaseConfig.collectAsState()
                        IconButton(
                            onClick = {
                                if (config.isValid) {
                                    pendingSyncIsUpload = true
                                    showSyncTypeDialog = true
                                } else onAccountClick()
                            },
                            modifier = Modifier.size(28.dp),
                            enabled = !isSyncing
                        ) {
                            Icon(
                                Icons.Default.CloudUpload,
                                contentDescription = "上传",
                                tint = if (isSyncing) WangCaiTheme.InkMuted else WangCaiTheme.SagePrimary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                if (config.isValid) {
                                    pendingSyncIsUpload = false
                                    showSyncTypeDialog = true
                                } else onAccountClick()
                            },
                            modifier = Modifier.size(28.dp),
                            enabled = !isSyncing
                        ) {
                            Icon(
                                Icons.Default.CloudDownload,
                                contentDescription = "下载",
                                tint = if (isSyncing) WangCaiTheme.InkMuted else WangCaiTheme.SagePrimary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onAccountClick,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Default.AccountCircle,
                            contentDescription = "账户与备份",
                            tint = WangCaiTheme.SagePrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (isLandscape) 4.dp else 10.dp))

            // 星期表头
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = if (isLandscape) 2.dp else 4.dp)) {
                listOf("日", "一", "二", "三", "四", "五", "六").forEach { day ->
                    Text(
                        text = day,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontSize = if (isLandscape) 10.sp else 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = WangCaiTheme.InkMuted
                    )
                }
            }

            // 日历网格 + Spring 平滑滑行高亮框 + 默认悬浮放大当前选中日期卡片
            val rowGap = if (isLandscape) 2.dp else 3.dp
            val rowCount = weekRows.size.coerceAtLeast(1)
            val portraitGridHeight = (56.dp * rowCount) + (rowGap * (rowCount - 1).coerceAtLeast(0))

            var dragAccum by remember { mutableFloatStateOf(0f) }
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .let { if (isLandscape) it.weight(1f) else it.height(portraitGridHeight) }
                    .clip(RoundedCornerShape(14.dp))
                    .pointerInput(currentMonthMillis) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragAccum = 0f },
                            onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount },
                            onDragEnd = {
                                if (dragAccum > 70f) {
                                    val prev = (currentMonth.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
                                    currentMonthMillis = prev.timeInMillis
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                } else if (dragAccum < -70f) {
                                    val next = (currentMonth.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
                                    currentMonthMillis = next.timeInMillis
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                dragAccum = 0f
                            },
                            onDragCancel = { dragAccum = 0f }
                        )
                    }
            ) {
                val cellWidth = maxWidth / 7f
                val rowHeight = if (isLandscape) {
                    ((maxHeight - rowGap * (rowCount - 1).coerceAtLeast(0)) / rowCount).coerceAtLeast(36.dp)
                } else {
                    56.dp
                }
                val actualGridHeight = (rowHeight * rowCount) + (rowGap * (rowCount - 1).coerceAtLeast(0))
                val isCompactCell = rowHeight < 50.dp || cellWidth < 42.dp

                val highlightX by animateDpAsState(
                    targetValue = cellWidth * selectedColIndex,
                    animationSpec = WangCaiTheme.CalendarHighlightSpring,
                    label = "highlightX"
                )
                val highlightY by animateDpAsState(
                    targetValue = (rowHeight + rowGap) * selectedRowIndex,
                    animationSpec = WangCaiTheme.CalendarHighlightSpring,
                    label = "highlightY"
                )

                if (hasSelectedInMonth) {
                    Box(
                        modifier = Modifier
                            .offset(x = highlightX, y = highlightY)
                            .width(cellWidth)
                            .height(rowHeight)
                            .padding(1.5.dp)
                            .clip(RoundedCornerShape(WangCaiTheme.InnerTrackRadius))
                            .background(WangCaiTheme.SageSoft)
                            .border(
                                width = 1.dp,
                                color = WangCaiTheme.SagePrimary.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(WangCaiTheme.InnerTrackRadius)
                            )
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(rowGap)
                ) {
                    weekRows.forEach { week ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(rowHeight)
                        ) {
                            week.forEach { date ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .padding(if (isCompactCell) 1.dp else 1.5.dp),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    if (date != null) {
                                        val isSelected = isSameDay(date, selectedDate)
                                        val isToday = isSameDay(date, Calendar.getInstance())
                                        val totalFood = foodLogs
                                            .filter { isSameDay(it.timestamp, date) && it.type == ConsumptionType.EAT }
                                            .sumOf { -it.amount.toDouble() }
                                        val totalWater = waterLogs
                                            .filter { isSameDay(it.timestamp, date) && it.type == ConsumptionType.EAT }
                                            .sumOf { -it.amount.toDouble() }
                                        val totalPoop = excretionLogs.count { isSameDay(it.timestamp, date) && it.type == ExcretionType.POOP }
                                        val totalPee = excretionLogs.count { isSameDay(it.timestamp, date) && it.type == ExcretionType.PEE }

                                        var cellOffset by remember { mutableStateOf(Offset.Zero) }
                                        var cellSize by remember { mutableStateOf(IntSize.Zero) }

                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(WangCaiTheme.InnerTrackRadius))
                                                .onGloballyPositioned {
                                                    cellOffset = it.localToWindow(Offset(it.size.width / 2f, it.size.height / 2f))
                                                    cellSize = it.size
                                                }
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null
                                                ) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onDateSelected(date)
                                                    onDateClicked(date, cellOffset, cellSize)
                                                }
                                                .padding(
                                                    top = if (isCompactCell) 1.5.dp else 4.dp,
                                                    bottom = if (isCompactCell) 1.dp else 2.dp,
                                                    start = 1.dp,
                                                    end = 1.dp
                                                )
                                        ) {
                                            val isBday = isBirthday(date, petProfile?.birthday)
                                            val age = if (isBday) calculateAge(petProfile?.birthday, date) else 0

                                            if (isBday) {
                                                Text(
                                                    text = "🎂$age",
                                                    fontSize = if (isCompactCell) 8.5.sp else 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isSelected) WangCaiTheme.SageDark else WangCaiTheme.FoodAmber,
                                                    style = LocalTextStyle.current.tnum(),
                                                    lineHeight = if (isCompactCell) 9.5.sp else 13.sp,
                                                    maxLines = 1
                                                )
                                            } else {
                                                Text(
                                                    text = date.get(Calendar.DAY_OF_MONTH).toString(),
                                                    fontSize = if (isCompactCell) 9.5.sp else 12.sp,
                                                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                                    color = when {
                                                        isSelected -> WangCaiTheme.SageDark
                                                        isToday -> WangCaiTheme.SagePrimary
                                                        else -> WangCaiTheme.InkPrimary
                                                    },
                                                    style = LocalTextStyle.current.tnum(),
                                                    lineHeight = if (isCompactCell) 10.sp else 14.sp,
                                                    maxLines = 1
                                                )
                                            }

                                            if (!isCompactCell) Spacer(modifier = Modifier.height(2.dp))

                                            if (totalFood > 0) {
                                                Text(
                                                    text = "${"%.0f".format(totalFood)}g",
                                                    fontSize = if (isCompactCell) 7.5.sp else 8.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = WangCaiTheme.FoodAmber,
                                                    style = LocalTextStyle.current.tnum(),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Clip,
                                                    lineHeight = if (isCompactCell) 8.5.sp else 10.sp
                                                )
                                            }
                                            if (totalWater > 0) {
                                                Text(
                                                    text = "${"%.0f".format(totalWater)}ml",
                                                    fontSize = if (isCompactCell) 7.5.sp else 8.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = WangCaiTheme.WaterBlue,
                                                    style = LocalTextStyle.current.tnum(),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Clip,
                                                    lineHeight = if (isCompactCell) 8.5.sp else 10.sp
                                                )
                                            }
                                            if (totalPoop > 0 || totalPee > 0) {
                                                Spacer(modifier = Modifier.height(if (isCompactCell) 1.dp else 2.dp))
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(if (isCompactCell) 1.5.dp else 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    val dotSize = if (isCompactCell) 3.8.dp else 4.5.dp
                                                    repeat(totalPoop.coerceAtMost(3)) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(dotSize)
                                                                .clip(CircleShape)
                                                                .background(WangCaiTheme.PoopBrown)
                                                        )
                                                    }
                                                    repeat(totalPee.coerceAtMost(3)) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(dotSize)
                                                                .clip(CircleShape)
                                                                .background(WangCaiTheme.PeeBlue)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 默认开启的选中日期悬浮放大卡片（点其他日期直接弹性切换过去，不遮挡点击）
                if (hasSelectedInMonth) {
                    val popWidth = (cellWidth * 1.44f).coerceIn(70.dp, 94.dp)
                    val popHeight = (rowHeight * 1.85f).coerceIn(88.dp, 108.dp)
                    val targetPopX = (cellWidth * selectedColIndex + cellWidth / 2f - popWidth / 2f)
                        .coerceIn(0.dp, (maxWidth - popWidth).coerceAtLeast(0.dp))
                    val targetPopY = ((rowHeight + rowGap) * selectedRowIndex + rowHeight / 2f - popHeight / 2f)
                        .coerceIn(0.dp, (actualGridHeight - popHeight).coerceAtLeast(0.dp))

                    val animPopX by animateDpAsState(
                        targetValue = targetPopX,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                        label = "magnifiedPopX"
                    )
                    val animPopY by animateDpAsState(
                        targetValue = targetPopY,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                        label = "magnifiedPopY"
                    )

                    val selFood = foodLogs
                        .filter { isSameDay(it.timestamp, selectedDate) && it.type == ConsumptionType.EAT }
                        .sumOf { -it.amount.toDouble() }
                    val selWater = waterLogs
                        .filter { isSameDay(it.timestamp, selectedDate) && it.type == ConsumptionType.EAT }
                        .sumOf { -it.amount.toDouble() }
                    val selPoop = excretionLogs.count { isSameDay(it.timestamp, selectedDate) && it.type == ExcretionType.POOP }
                    val selPee = excretionLogs.count { isSameDay(it.timestamp, selectedDate) && it.type == ExcretionType.PEE }
                    val selIsBday = isBirthday(selectedDate, petProfile?.birthday)
                    val selAge = if (selIsBday) calculateAge(petProfile?.birthday, selectedDate) else 0

                    Surface(
                        modifier = Modifier
                            .zIndex(5f)
                            .offset(x = animPopX, y = animPopY)
                            .width(popWidth)
                            .height(popHeight),
                        shape = RoundedCornerShape(14.dp),
                        color = WangCaiTheme.CardWhite,
                        shadowElevation = 0.dp,
                        border = BorderStroke(1.2.dp, WangCaiTheme.SagePrimary.copy(alpha = 0.35f))
                    ) {
                        AnimatedContent(
                            targetState = selectedDate.timeInMillis,
                            transitionSpec = {
                                fadeIn(tween(180)) togetherWith fadeOut(tween(120)) using SizeTransform(clip = false)
                            },
                            label = "magnifiedContent"
                        ) { _ ->
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 5.dp, vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(WangCaiTheme.SageSoft)
                                        .padding(horizontal = 7.dp, vertical = 1.5.dp)
                                ) {
                                    Text(
                                        text = if (selIsBday) "🎂$selAge"
                                        else SimpleDateFormat("MM/dd", Locale.CHINA).format(selectedDate.time),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = WangCaiTheme.SageDark,
                                        style = LocalTextStyle.current.tnum(),
                                        maxLines = 1
                                    )
                                }

                                Spacer(modifier = Modifier.height(2.dp))

                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    if (selFood > 0) {
                                        MagnifiedMetricRow(
                                            resId = R.drawable.ic_food,
                                            text = "${"%.0f".format(selFood)}g",
                                            color = WangCaiTheme.FoodAmber
                                        )
                                    }
                                    if (selWater > 0) {
                                        MagnifiedMetricRow(
                                            resId = R.drawable.ic_water,
                                            text = "${"%.0f".format(selWater)}ml",
                                            color = WangCaiTheme.WaterBlue
                                        )
                                    }
                                    if (selPoop > 0) {
                                        MagnifiedMetricRow(
                                            resId = R.drawable.ic_poop,
                                            text = "拉${selPoop}次",
                                            color = WangCaiTheme.PoopBrown
                                        )
                                    }
                                    if (selPee > 0) {
                                        MagnifiedMetricRow(
                                            resId = R.drawable.ic_pee,
                                            text = "撒${selPee}次",
                                            color = WangCaiTheme.PeeBlue
                                        )
                                    }
                                    if (selFood <= 0 && selWater <= 0 && selPoop == 0 && selPee == 0) {
                                        Text(
                                            text = "暂无记录",
                                            fontSize = 8.5.sp,
                                            color = WangCaiTheme.InkMuted,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSyncTypeDialog) {
        AlertDialog(
            onDismissRequest = { showSyncTypeDialog = false },
            title = {
                Text(
                    if (pendingSyncIsUpload) "同步数据到云端" else "从云端下载数据",
                    fontWeight = FontWeight.Bold,
                    color = WangCaiTheme.SagePrimary
                )
            },
            text = {
                Text(
                    if (pendingSyncIsUpload)
                        "选择同步范围：\n“当前月份”将覆盖云端本月记录，用于修复同步异常；\n“全部数据”将强制上传本地所有记录。"
                    else
                        "选择下载范围：\n“当前月份”仅拉取本月云端记录；\n“全部数据”将尝试恢复历史所有记录。"
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        if (pendingSyncIsUpload) viewModel.syncToCloud(false, currentMonth)
                        else viewModel.syncFromCloud(false, currentMonth)
                        showSyncTypeDialog = false
                    }) { Text("当前月份", color = WangCaiTheme.SagePrimary) }
                    Button(
                        onClick = {
                            if (pendingSyncIsUpload) viewModel.syncToCloud(true, currentMonth)
                            else viewModel.syncFromCloud(true, currentMonth)
                            showSyncTypeDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WangCaiTheme.SagePrimary)
                    ) { Text("全部数据") }
                }
            },
            dismissButton = {
                TextButton(onClick = { showSyncTypeDialog = false }) {
                    Text("取消", color = WangCaiTheme.InkMuted)
                }
            }
        )
    }
}

@Composable
private fun MagnifiedMetricRow(
    resId: Int,
    text: String,
    color: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth()
    ) {
        Image(
            painter = painterResource(resId),
            contentDescription = null,
            modifier = Modifier.size(9.dp),
            contentScale = ContentScale.Fit
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = text,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            style = LocalTextStyle.current.tnum(),
            maxLines = 1,
            lineHeight = 10.sp
        )
    }
}

/**
 * 旅行时间轴头部（日期标题 + 两行当日全维度汇总 + 记录条数胶囊）
 */
@Composable
fun TimelineDayHeader(
    date: Calendar,
    records: List<RecordItem>
) {
    val dateTitle = SimpleDateFormat("M月d日 · 记录", Locale.CHINA).format(date.time)
    val totalFood = records
        .mapNotNull { it.rawData as? ConsumptionLog }
        .filter { it.bowlType == BowlType.FOOD && it.type == ConsumptionType.EAT }
        .sumOf { -it.amount.toDouble() }
        .coerceAtLeast(0.0)
    val totalWater = records
        .mapNotNull { it.rawData as? ConsumptionLog }
        .filter { it.bowlType == BowlType.WATER && it.type == ConsumptionType.EAT }
        .sumOf { -it.amount.toDouble() }
        .coerceAtLeast(0.0)
    val poopCount = records.count { (it.rawData as? ExcretionLog)?.type == ExcretionType.POOP }
    val peeCount = records.count { (it.rawData as? ExcretionLog)?.type == ExcretionType.PEE }

    val fmtNum: (Double) -> String = { v ->
        val rounded = kotlin.math.round(v * 10.0) / 10.0
        if (rounded % 1.0 == 0.0) "${rounded.toInt()}" else "%.1f".format(rounded)
    }

    val medTotals = linkedMapOf<String, Double>()
    val snackTotals = linkedMapOf<String, Double>()
    records.forEach { item ->
        when (val raw = item.rawData) {
            is MedicationLog -> {
                val medName = item.title.removePrefix("用药 · ").ifBlank {
                    raw.medicationName.ifBlank { "未知药品" }
                }
                medTotals[medName] = (medTotals[medName] ?: 0.0) + raw.dosage.toDouble().coerceAtLeast(0.0)
            }
            is SnackLog -> {
                val snackName = item.title.removePrefix("零食 · ").ifBlank {
                    raw.snackName.ifBlank { "未知零食" }
                }
                snackTotals[snackName] = (snackTotals[snackName] ?: 0.0) + raw.amount.toDouble().coerceAtLeast(0.0)
            }
        }
    }

    val line1Parts = buildList {
        if ((kotlin.math.round(totalFood * 10.0) / 10.0) > 0.0) add("吃吃${fmtNum(totalFood)}")
        if ((kotlin.math.round(totalWater * 10.0) / 10.0) > 0.0) add("喝喝${fmtNum(totalWater)}")
        if (poopCount > 0) add("拉$poopCount")
        if (peeCount > 0) add("撒$peeCount")
    }
    val line2Parts = buildList {
        medTotals.forEach { (name, qty) ->
            if ((kotlin.math.round(qty * 10.0) / 10.0) > 0.0) {
                add("$name${fmtNum(qty)}")
            }
        }
        snackTotals.forEach { (name, qty) ->
            if ((kotlin.math.round(qty * 10.0) / 10.0) > 0.0) {
                add("$name${fmtNum(qty)}")
            }
        }
    }

    val line1Text = when {
        records.isEmpty() -> "暂无记录"
        line1Parts.isNotEmpty() -> line1Parts.joinToString(" · ")
        line2Parts.isNotEmpty() -> ""
        else -> "其他记录 ${records.size} 条"
    }
    val line2Text = line2Parts.joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        ) {
            Text(
                text = dateTitle,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = WangCaiTheme.InkPrimary,
                style = LocalTextStyle.current.tnum()
            )
            if (line1Text.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = line1Text,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = WangCaiTheme.InkMuted,
                    style = LocalTextStyle.current.tnum()
                )
            }
            if (line2Text.isNotEmpty()) {
                Spacer(modifier = Modifier.height(if (line1Text.isNotEmpty()) 1.dp else 2.dp))
                Text(
                    text = line2Text,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = WangCaiTheme.InkMuted,
                    style = LocalTextStyle.current.tnum()
                )
            }
        }
        Surface(
            shape = CircleShape,
            color = WangCaiTheme.SageSoft
        ) {
            Text(
                text = "${records.size} 条",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = WangCaiTheme.SageDark,
                style = LocalTextStyle.current.tnum(),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

private data class TimelinePalette(
    val circleBg: Color,
    val circleInk: Color,
    val tileBg: Color,
    val valueColor: Color
)

private fun resolveTimelinePalette(record: RecordItem): TimelinePalette {
    return when (val raw = record.rawData) {
        is ConsumptionLog -> if (raw.bowlType == BowlType.WATER) {
            TimelinePalette(Color(0xFFE6F1FA), Color(0xFF366E9C), Color(0xFFF2F8FD), Color(0xFF4B79A1))
        } else {
            TimelinePalette(Color(0xFFFDECE0), Color(0xFFB86214), Color(0xFFFDF6EE), WangCaiTheme.FoodAmber)
        }
        is ExcretionLog -> if (raw.type == ExcretionType.PEE) {
            TimelinePalette(Color(0xFFE3F2FD), Color(0xFF2B7BB9), Color(0xFFF0F8FF), Color(0xFF3B9EC7))
        } else {
            TimelinePalette(Color(0xFFEFE7E1), Color(0xFF6E5244), Color(0xFFF8F4F1), WangCaiTheme.PoopBrown)
        }
        is MedicationLog -> TimelinePalette(
            circleBg = record.color.copy(alpha = 0.14f),
            circleInk = record.color,
            tileBg = record.color.copy(alpha = 0.08f),
            valueColor = record.color
        )
        is SnackLog -> TimelinePalette(Color(0xFFFBF0DC), Color(0xFFA36619), Color(0xFFFDF8EE), WangCaiTheme.SnackApricot)
        is WeightLog -> TimelinePalette(Color(0xFFEBEEF7), Color(0xFF4F5A7B), Color(0xFFF4F6FB), WangCaiTheme.WeightIndigo)
        is DewormingLog -> TimelinePalette(Color(0xFFE3F1EC), Color(0xFF346E60), Color(0xFFF0F8F5), WangCaiTheme.DewormTeal)
        else -> TimelinePalette(WangCaiTheme.SageSoft, WangCaiTheme.SageDark, WangCaiTheme.SageTint, WangCaiTheme.SagePrimary)
    }
}

private fun extractProcessPill(record: RecordItem): String? {
    return when (val raw = record.rawData) {
        is ConsumptionLog -> {
            val firstLine = raw.changeDetail?.lineSequence()?.firstOrNull()?.trim()
            if (!firstLine.isNullOrBlank()) firstLine
            else if (raw.grossWeight > 0f) "总重 ${if (raw.grossWeight % 1f == 0f) raw.grossWeight.toInt() else raw.grossWeight}"
            else null
        }
        is WeightLog -> raw.note?.takeIf { it.isNotBlank() } ?: "称重记录"
        is ExcretionLog -> raw.shape ?: "已记录"
        is DewormingLog -> if (raw.type == DewormingType.INTERNAL) "体内驱虫" else "体外驱虫"
        is MedicationLog -> "用药打卡"
        is SnackLog -> "零食投喂"
        else -> record.subtitle?.lineSequence()?.firstOrNull()?.takeIf { it.isNotBlank() }
    }
}

private fun extractAddedAtText(record: RecordItem): String {
    val detail = record.subtitle
    if (!detail.isNullOrBlank()) {
        val addedLine = detail.lineSequence().firstOrNull { it.contains("实际添加") }
        if (addedLine != null) {
            return addedLine.replace("实际添加:", "").replace("实际添加：", "").trim()
        }
    }
    return SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.CHINA).format(Date(record.timestamp))
}

/**
 * 模块 1：旅行时间轴单行卡片（48dp 3行时间圆标 + 22dp 浮空卡片 + 14dp 瓷片 + 平滑展开修改/删除）
 */
@Composable
fun TimelineRecordCard(
    record: RecordItem,
    index: Int,
    isLast: Boolean,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = remember(record) { resolveTimelinePalette(record) }
    val hourStr = remember(record.timestamp) { SimpleDateFormat("HH", Locale.CHINA).format(Date(record.timestamp)) }
    val minStr = remember(record.timestamp) { SimpleDateFormat("mm", Locale.CHINA).format(Date(record.timestamp)) }
    val processPill = remember(record) { extractProcessPill(record) }
    val addedAtText = remember(record) { extractAddedAtText(record) }

    var appeared by remember(record.timestamp, record.title) { mutableStateOf(false) }
    LaunchedEffect(record.timestamp, record.title) {
        delay((index.coerceAtMost(12)) * WangCaiTheme.StaggerDelayMs)
        appeared = true
    }
    val enterAlpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(durationMillis = 240),
        label = "timelineAlpha"
    )
    val enterOffsetY by animateDpAsState(
        targetValue = if (appeared) 0.dp else 8.dp,
        animationSpec = WangCaiTheme.studioSpring(),
        label = "timelineOffset"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = enterAlpha }
            .offset(y = enterOffsetY)
    ) {
        // 右侧独立浮空卡片（由它直接决定整行高度，避免 IntrinsicSize.Min 导致的折叠延迟）
        val cardShape = RoundedCornerShape(WangCaiTheme.TimelineCardRadius)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 58.dp)
                .clip(cardShape)
                .clickable { onToggleExpand() },
            shape = cardShape,
            color = WangCaiTheme.BgApp,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, WangCaiTheme.HairlineBorder)
        ) {
            Column(modifier = Modifier.padding(WangCaiTheme.TimelineCardPadding)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)
                    ) {
                        Text(
                            text = record.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = WangCaiTheme.InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!processPill.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(5.dp))
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = WangCaiTheme.SurfaceSubtle
                            ) {
                                Text(
                                    text = processPill,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = WangCaiTheme.InkSecondary,
                                    style = LocalTextStyle.current.tnum(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    // 右侧固定大小圆角瓷片
                    Box(
                        modifier = Modifier
                            .width(78.dp)
                            .height(48.dp)
                            .clip(RoundedCornerShape(WangCaiTheme.TimelineTileRadius))
                            .background(palette.tileBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            Image(
                                painter = painterResource(record.resId),
                                contentDescription = record.title,
                                modifier = Modifier.size(18.dp),
                                contentScale = ContentScale.Fit
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = record.value,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.valueColor,
                                style = LocalTextStyle.current.tnum(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = isExpanded,
                    enter = fadeIn(tween(durationMillis = 200, easing = FastOutSlowInEasing)) +
                        expandVertically(
                            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                        ),
                    exit = fadeOut(tween(durationMillis = 150, easing = FastOutSlowInEasing)) +
                        shrinkVertically(
                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, start = 8.dp, end = 4.dp, bottom = 4.dp)
                    ) {
                        HorizontalDivider(color = WangCaiTheme.SurfaceSubtle, thickness = 1.dp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "实际添加：$addedAtText",
                                fontSize = 11.sp,
                                color = WangCaiTheme.InkMuted,
                                style = LocalTextStyle.current.tnum(),
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = WangCaiTheme.SageSoft,
                                    modifier = Modifier.clickable { onEdit() }
                                ) {
                                    Text(
                                        text = "修改",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = WangCaiTheme.SageDark,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFFDF2F2),
                                    modifier = Modifier.clickable { onDelete() }
                                ) {
                                    Text(
                                        text = "删除",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFC95B5B),
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 左侧 48dp 时间圆形徽章 + 纵向连接细线（使用 matchParentSize 跟随右侧高度变化）
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .width(48.dp)
                .matchParentSize()
                .padding(top = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(palette.circleBg),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = hourStr,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.circleInk,
                        lineHeight = 14.sp,
                        style = LocalTextStyle.current.tnum()
                    )
                    Row(
                        modifier = Modifier.padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(2.5.dp)
                                .clip(CircleShape)
                                .background(palette.circleInk.copy(alpha = 0.55f))
                        )
                        Box(
                            modifier = Modifier
                                .size(2.5.dp)
                                .clip(CircleShape)
                                .background(palette.circleInk.copy(alpha = 0.55f))
                        )
                    }
                    Text(
                        text = minStr,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.circleInk.copy(alpha = 0.8f),
                        lineHeight = 11.sp,
                        style = LocalTextStyle.current.tnum()
                    )
                }
            }

            if (!isLast) {
                Box(
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .width(1.5.dp)
                        .weight(1f)
                        .clip(CircleShape)
                        .background(Color(0xFFDCE3DF))
                )
            }
        }
    }
}

/**
 * 宠物档案与默认碗皮重设置弹窗
 */
@Composable
fun EnhancedPetProfileDialog(
    profile: PetProfile?,
    foodBowl: Bowl?,
    waterBowl: Bowl?,
    onConfirm: (
        nickname: String,
        breed: String?,
        birthday: String?,
        avatarPath: String?,
        foodTare: Float?,
        waterTare: Float?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var nickname by remember { mutableStateOf(profile?.nickname ?: "咪咪") }
    var breed by remember { mutableStateOf(profile?.breed ?: "") }
    var birthday by remember { mutableStateOf(profile?.birthday ?: "") }
    var foodTareStr by remember {
        mutableStateOf(
            foodBowl?.tareWeight?.let { if (it % 1f == 0f) it.toInt().toString() else it.toString() } ?: ""
        )
    }
    var waterTareStr by remember {
        mutableStateOf(
            waterBowl?.tareWeight?.let { if (it % 1f == 0f) it.toInt().toString() else it.toString() } ?: ""
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WangCaiTheme.CardWhite,
        shape = RoundedCornerShape(WangCaiTheme.OuterCardRadius),
        title = {
            Text(
                "宠物档案与碗皮重",
                color = WangCaiTheme.InkPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SelectAllOutlinedTextField(
                        value = nickname,
                        onValueChange = { nickname = it },
                        label = { Text("名字") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    SelectAllOutlinedTextField(
                        value = breed,
                        onValueChange = { breed = it },
                        label = { Text("品种") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }

                Box(modifier = Modifier.fillMaxWidth().clickable { showDatePicker = true }) {
                    OutlinedTextField(
                        value = birthday,
                        onValueChange = { },
                        label = { Text("生日") },
                        placeholder = { Text("选择生日") },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = false,
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledTextColor = WangCaiTheme.InkPrimary,
                            disabledBorderColor = MaterialTheme.colorScheme.outline,
                            disabledLabelColor = WangCaiTheme.InkSecondary,
                            disabledPlaceholderColor = WangCaiTheme.InkMuted
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SelectAllOutlinedTextField(
                        value = foodTareStr,
                        onValueChange = { v -> if (v.isEmpty() || v.matches(Regex("^\\d*\\.?\\d*$"))) foodTareStr = v },
                        label = { Text("食碗皮重 (g)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    SelectAllOutlinedTextField(
                        value = waterTareStr,
                        onValueChange = { v -> if (v.isEmpty() || v.matches(Regex("^\\d*\\.?\\d*$"))) waterTareStr = v },
                        label = { Text("水碗皮重 (g)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        nickname,
                        breed.ifBlank { null },
                        birthday.ifBlank { null },
                        profile?.avatarPath,
                        foodTareStr.toFloatOrNull(),
                        waterTareStr.toFloatOrNull()
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = WangCaiTheme.SagePrimary),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("保存并同步")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = WangCaiTheme.InkMuted)
            }
        }
    )

    if (showDatePicker) {
        WheelDatePickerDialog(
            initialDate = birthday,
            onConfirm = {
                birthday = it
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }
}
