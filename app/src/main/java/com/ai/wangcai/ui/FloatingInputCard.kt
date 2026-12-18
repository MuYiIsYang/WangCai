package com.ai.wangcai.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ai.wangcai.R
import com.ai.wangcai.data.*
import com.ai.wangcai.viewmodel.PetViewModel
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 模块 4：统一悬浮输入卡片模式定义
 */
sealed interface FloatingInputMode {
    data object Food : FloatingInputMode
    data object Water : FloatingInputMode
    data object Weight : FloatingInputMode
    data class Medication(val medication: com.ai.wangcai.data.Medication) : FloatingInputMode
    data class Snack(val snack: com.ai.wangcai.data.Snack) : FloatingInputMode
    data class Excretion(val type: ExcretionType, val shape: String) : FloatingInputMode
    data class Deworming(val type: DewormingType) : FloatingInputMode
    data object AddMedType : FloatingInputMode
    data object AddSnackType : FloatingInputMode
}

private data class InputMeta(
    val title: String,
    val accent: Color,
    val unit: String,
    val iconRes: Int,
    val isNumeric: Boolean
)

private fun resolveInputMeta(mode: FloatingInputMode): InputMeta = when (mode) {
    FloatingInputMode.Food -> InputMeta("吃吃", WangCaiTheme.FoodAmber, "g", R.drawable.ic_food, true)
    FloatingInputMode.Water -> InputMeta("喝喝", WangCaiTheme.WaterBlue, "ml", R.drawable.ic_water, true)
    FloatingInputMode.Weight -> InputMeta("体重记录", WangCaiTheme.WeightIndigo, "kg", R.drawable.ic_weight, true)
    is FloatingInputMode.Medication -> InputMeta("用药 · ${mode.medication.name}", resolveMedicationColor(mode.medication.name), mode.medication.unit, resolveMedicationIconRes(mode.medication.name), true)
    is FloatingInputMode.Snack -> InputMeta("零食 · ${mode.snack.name}", WangCaiTheme.SnackApricot, mode.snack.unit, resolveSnackIconRes(mode.snack.name), true)
    is FloatingInputMode.Excretion -> {
        val label = if (mode.type == ExcretionType.POOP) "拉屎 · ${mode.shape}" else "撒尿 · ${mode.shape}"
        val color = if (mode.type == ExcretionType.POOP) WangCaiTheme.PoopBrown else WangCaiTheme.PeeBlue
        val res = if (mode.type == ExcretionType.POOP) R.drawable.ic_poop else R.drawable.ic_pee
        InputMeta(label, color, "", res, false)
    }
    is FloatingInputMode.Deworming -> {
        val label = if (mode.type == DewormingType.INTERNAL) "驱虫 · 内驱" else "驱虫 · 外驱"
        val res = if (mode.type == DewormingType.INTERNAL) R.drawable.ic_deworm_internal else R.drawable.ic_deworm_external
        InputMeta(label, WangCaiTheme.DewormTeal, "", res, false)
    }
    FloatingInputMode.AddMedType -> InputMeta("新增药品", WangCaiTheme.MedSage, "", R.drawable.ic_medicine, false)
    FloatingInputMode.AddSnackType -> InputMeta("新增零食", WangCaiTheme.SnackApricot, "", R.drawable.ic_snack, false)
}

/**
 * 模块 4：统一居中悬浮输入卡片 + 定制九键数字键盘（无快捷预设数字）
 */
@Composable
fun FloatingInputOverlay(
    mode: FloatingInputMode,
    viewModel: PetViewModel,
    initialDate: Calendar,
    onDismiss: () -> Unit,
    onTypeCreated: (() -> Unit)? = null
) {
    val meta = remember(mode) { resolveInputMeta(mode) }
    val haptic = LocalHapticFeedback.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    var selectedDateTime by remember(mode) { mutableStateOf(initialDate.clone() as Calendar) }
    var showDateTimePicker by remember { mutableStateOf(false) }

    // 数值输入状态（九键直接维护字符串，不弹系统键盘）
    var numericInput by remember(mode) { mutableStateOf("") }
    var isFromEmpty by remember(mode) { mutableStateOf(false) }
    var weightNote by remember(mode) { mutableStateOf("") }
    var showTareEditDialog by remember { mutableStateOf(false) }

    // 新增种类表单状态
    var newTypeName by remember(mode) { mutableStateOf("") }
    var newTypeUnit by remember(mode) {
        mutableStateOf(if (mode == FloatingInputMode.AddMedType) "粒" else "g")
    }

    val foodBowl by viewModel.foodBowl.collectAsState()
    val waterBowl by viewModel.waterBowl.collectAsState()
    val foodLogs by viewModel.foodLogs.collectAsState()
    val waterLogs by viewModel.waterLogs.collectAsState()

    val currentBowl = when (mode) {
        FloatingInputMode.Food -> foodBowl
        FloatingInputMode.Water -> waterBowl
        else -> null
    }
    val currentLogs = when (mode) {
        FloatingInputMode.Food -> foodLogs
        FloatingInputMode.Water -> waterLogs
        else -> emptyList()
    }
    val tareWeight = currentBowl?.tareWeight ?: 0f
    val lastGross = remember(currentLogs, selectedDateTime, tareWeight) {
        val ts = selectedDateTime.timeInMillis
        val prior = currentLogs.filter { it.timestamp <= ts }.maxByOrNull { it.timestamp } ?: currentLogs.firstOrNull()
        if ((prior?.grossWeight ?: 0f) > 0f) prior!!.grossWeight else tareWeight
    }
    val baseGross = if (isFromEmpty) tareWeight else lastGross

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x521F2623))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDismiss() },
            contentAlignment = if (isLandscape) Alignment.CenterEnd else Alignment.Center
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isLandscape) {
                    Spacer(modifier = Modifier.weight(1f))
                }
                Box(
                    modifier = if (isLandscape) {
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    } else {
                        Modifier.fillMaxWidth()
                    },
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = true,
                        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = WangCaiTheme.studioSpring()),
                        exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.94f)
                    ) {
                        Surface(
                            modifier = Modifier
                                .then(
                                    if (isLandscape) Modifier.fillMaxWidth()
                                    else Modifier.fillMaxWidth(0.9f).widthIn(max = 368.dp)
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { /* 拦截卡片内点击，不触发遮罩关闭 */ },
                            shape = RoundedCornerShape(WangCaiTheme.OuterCardRadius),
                            color = WangCaiTheme.CardWhite,
                            shadowElevation = 0.dp,
                            border = BorderStroke(1.dp, WangCaiTheme.HairlineBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(
                                        horizontal = if (isLandscape) 12.dp else 18.dp,
                                        vertical = if (isLandscape) 10.dp else 18.dp
                                    ),
                                verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 12.dp)
                            ) {
                        // 1. 头部：图标 + 标题 + 吃喝未空/空碗切换 + 关闭按钮
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(meta.accent.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(meta.iconRes),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        contentScale = ContentScale.Fit
                                    )
                                }
                                Text(
                                    text = meta.title,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WangCaiTheme.InkPrimary,
                                    maxLines = 1
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (mode == FloatingInputMode.Food || mode == FloatingInputMode.Water) {
                                    val tareLabel = if (tareWeight > 0f) {
                                        val tareStr = if (tareWeight % 1f == 0f) "${tareWeight.toInt()}" else "%.1f".format(tareWeight)
                                        "碗重 ${tareStr}g"
                                    } else {
                                        "设置碗重"
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = meta.accent.copy(alpha = 0.12f),
                                        modifier = Modifier.clickable { showTareEditDialog = true }
                                    ) {
                                        Text(
                                            text = tareLabel,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = meta.accent,
                                            style = LocalTextStyle.current.tnum(),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(WangCaiTheme.SurfaceSubtle)
                                        .clickable { onDismiss() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "关闭",
                                        tint = WangCaiTheme.InkSecondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }

                        // 2. 记录日期与时间（新增种类除外）
                        if (mode !is FloatingInputMode.AddMedType && mode !is FloatingInputMode.AddSnackType) {
                            val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA)
                            val timeFmt = SimpleDateFormat("HH:mm", Locale.CHINA)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = WangCaiTheme.SurfaceSubtle,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showDateTimePicker = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(
                                        horizontal = 12.dp,
                                        vertical = if (isLandscape) 6.dp else 9.dp
                                    ),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Schedule,
                                            contentDescription = null,
                                            tint = WangCaiTheme.SagePrimary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "记录时间",
                                            fontSize = 12.sp,
                                            color = WangCaiTheme.InkSecondary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    Text(
                                        text = "${dateFmt.format(selectedDateTime.time)}  ${timeFmt.format(selectedDateTime.time)}",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = WangCaiTheme.InkPrimary,
                                        style = LocalTextStyle.current.tnum()
                                    )
                                }
                            }
                        }

                        // 3. 按类型展示主体输入区
                        when {
                            meta.isNumeric -> {
                                // 吃吃/喝喝实时基准与差值（仅计算结果使用彩色放大胶囊）
                                if (mode == FloatingInputMode.Food || mode == FloatingInputMode.Water) {
                                    val unit = meta.unit
                                    val fmt: (Float) -> String = { v ->
                                        if (v % 1f == 0f) "${v.toInt()}" else "%.1f".format(v)
                                    }
                                    val typedGross = numericInput.toFloatOrNull()
                                    val resultBadge = if (typedGross != null) {
                                        val diff = ((typedGross - baseGross) * 10f).roundToInt() / 10f
                                        when {
                                            diff > 0f -> "记录 +${fmt(diff)}$unit"
                                            diff < 0f -> "记录 减少${fmt(abs(diff))}$unit"
                                            else -> "无变化"
                                        }
                                    } else {
                                        "等待输入"
                                    }
                                    val baseLabel = if (isFromEmpty) "空碗基准" else "基准"
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "$baseLabel ${fmt(baseGross)}$unit  →  ",
                                            fontSize = if (isLandscape) 12.sp else 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = WangCaiTheme.InkSecondary,
                                            style = LocalTextStyle.current.tnum()
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = meta.accent.copy(alpha = 0.16f),
                                            border = BorderStroke(1.dp, meta.accent.copy(alpha = 0.35f))
                                        ) {
                                            Text(
                                                text = resultBadge,
                                                fontSize = if (isLandscape) 13.5.sp else 15.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = meta.accent,
                                                style = LocalTextStyle.current.tnum(),
                                                modifier = Modifier.padding(
                                                    horizontal = 10.dp,
                                                    vertical = if (isLandscape) 3.dp else 5.dp
                                                )
                                            )
                                        }
                                    }
                                }

                                // 单一数字输入框
                                Surface(
                                    shape = RoundedCornerShape(WangCaiTheme.InnerTrackRadius),
                                    color = WangCaiTheme.SurfaceSubtle,
                                    border = BorderStroke(1.2.dp, meta.accent.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(
                                                horizontal = 14.dp,
                                                vertical = if (isLandscape) 6.dp else 12.dp
                                            ),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = numericInput.ifEmpty { "0" },
                                            fontSize = if (isLandscape) 22.sp else 28.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (numericInput.isEmpty()) WangCaiTheme.InkMuted else WangCaiTheme.InkPrimary,
                                            style = LocalTextStyle.current.tnum()
                                        )
                                        Text(
                                            text = meta.unit,
                                            fontSize = if (isLandscape) 12.sp else 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = meta.accent
                                        )
                                    }
                                }

                                if (mode == FloatingInputMode.Weight) {
                                    OutlinedTextField(
                                        value = weightNote,
                                        onValueChange = { weightNote = it },
                                        placeholder = { Text("备注（选填）", fontSize = 12.sp) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                }

                                // 定制九键数字键盘
                                NineKeyNumpad(
                                    isCompact = isLandscape,
                                    onKey = { key ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        numericInput = applyNineKeyInput(numericInput, key)
                                    }
                                )

                                val parsed = numericInput.toFloatOrNull()
                                val canSubmit = parsed != null && (
                                    if (mode == FloatingInputMode.Food || mode == FloatingInputMode.Water) {
                                        abs(parsed - baseGross) >= 0.05f
                                    } else {
                                        parsed > 0f
                                    }
                                )

                                if (mode == FloatingInputMode.Food || mode == FloatingInputMode.Water) {
                                    val actionHeight = if (isLandscape) 38.dp else 46.dp
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val notEmptySelected = !isFromEmpty
                                        Surface(
                                            modifier = Modifier
                                                .height(actionHeight)
                                                .clickable { isFromEmpty = false },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (notEmptySelected) meta.accent.copy(alpha = 0.16f) else WangCaiTheme.SurfaceSubtle,
                                            border = if (notEmptySelected) BorderStroke(1.2.dp, meta.accent) else null
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 14.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "未空",
                                                    fontSize = 13.sp,
                                                    fontWeight = if (notEmptySelected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (notEmptySelected) meta.accent else WangCaiTheme.InkMuted
                                                )
                                            }
                                        }

                                        Button(
                                            onClick = {
                                                val valFloat = parsed ?: return@Button
                                                if (mode == FloatingInputMode.Food) {
                                                    viewModel.recordConsumption(valFloat, BowlType.FOOD, isFromEmpty, null, selectedDateTime)
                                                } else {
                                                    viewModel.recordConsumption(valFloat, BowlType.WATER, isFromEmpty, null, selectedDateTime)
                                                }
                                                onDismiss()
                                            },
                                            enabled = canSubmit,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(actionHeight),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = meta.accent)
                                        ) {
                                            Text("确认记录", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        }

                                        val emptySelected = isFromEmpty
                                        Surface(
                                            modifier = Modifier
                                                .height(actionHeight)
                                                .clickable { isFromEmpty = true },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (emptySelected) meta.accent.copy(alpha = 0.16f) else WangCaiTheme.SurfaceSubtle,
                                            border = if (emptySelected) BorderStroke(1.2.dp, meta.accent) else null
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 14.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "空碗",
                                                    fontSize = 13.sp,
                                                    fontWeight = if (emptySelected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (emptySelected) meta.accent else WangCaiTheme.InkMuted
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            val valFloat = parsed ?: return@Button
                                            when (mode) {
                                                FloatingInputMode.Weight -> viewModel.addWeightLog(valFloat, weightNote.ifBlank { null }, selectedDateTime)
                                                is FloatingInputMode.Medication -> viewModel.addMedicationLog(mode.medication.id, valFloat, selectedDateTime)
                                                is FloatingInputMode.Snack -> viewModel.addSnackLog(mode.snack.id, valFloat, selectedDateTime)
                                                else -> {}
                                            }
                                            onDismiss()
                                        },
                                        enabled = canSubmit,
                                        modifier = Modifier.fillMaxWidth().height(46.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = meta.accent)
                                    ) {
                                        Text("确认记录", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    }
                                }
                            }

                            mode is FloatingInputMode.Excretion || mode is FloatingInputMode.Deworming -> {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = meta.accent.copy(alpha = 0.08f),
                                    border = BorderStroke(1.dp, meta.accent.copy(alpha = 0.2f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 22.dp, horizontal = 16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(meta.iconRes),
                                            contentDescription = null,
                                            modifier = Modifier.size(44.dp),
                                            contentScale = ContentScale.Fit
                                        )
                                        Text(
                                            text = "已选择：${meta.title}",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = meta.accent
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        when (mode) {
                                            is FloatingInputMode.Excretion -> viewModel.addExcretionLog(mode.type, mode.shape, selectedDateTime)
                                            is FloatingInputMode.Deworming -> viewModel.addDewormingLog(mode.type, selectedDateTime)
                                            else -> {}
                                        }
                                        onDismiss()
                                    },
                                    modifier = Modifier.fillMaxWidth().height(46.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = meta.accent)
                                ) {
                                    Text("确认打卡", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                            }

                            mode is FloatingInputMode.AddMedType || mode is FloatingInputMode.AddSnackType -> {
                                val isMed = mode is FloatingInputMode.AddMedType
                                OutlinedTextField(
                                    value = newTypeName,
                                    onValueChange = { newTypeName = it },
                                    label = { Text(if (isMed) "药品名称" else "零食名称") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                OutlinedTextField(
                                    value = newTypeUnit,
                                    onValueChange = { newTypeUnit = it },
                                    label = { Text("计量单位（如 粒 / g / ml / 根）") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                Button(
                                    onClick = {
                                        val cleanName = newTypeName.trim()
                                        val cleanUnit = newTypeUnit.trim().ifEmpty { if (isMed) "粒" else "g" }
                                        if (cleanName.isNotEmpty()) {
                                            if (isMed) viewModel.addMedication(cleanName, cleanUnit)
                                            else viewModel.addSnack(cleanName, cleanUnit)
                                            onTypeCreated?.invoke()
                                            onDismiss()
                                        }
                                    },
                                    enabled = newTypeName.isNotBlank(),
                                    modifier = Modifier.fillMaxWidth().height(46.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = meta.accent)
                                ) {
                                    Text("保存种类", fontWeight = FontWeight.Bold, fontSize = 14.sp)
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

    if (showDateTimePicker) {
        WheelDateTimePickerDialog(
            initialDateTime = selectedDateTime,
            onConfirm = { newCal ->
                selectedDateTime = newCal
                showDateTimePicker = false
            },
            onDismiss = { showDateTimePicker = false }
        )
    }

    if (showTareEditDialog && (mode == FloatingInputMode.Food || mode == FloatingInputMode.Water)) {
        val isFood = mode == FloatingInputMode.Food
        val unit = if (isFood) "g" else "ml"
        var tareText by remember(tareWeight) {
            mutableStateOf(if (tareWeight % 1f == 0f) tareWeight.toInt().toString() else tareWeight.toString())
        }
        AlertDialog(
            onDismissRequest = { showTareEditDialog = false },
            containerColor = WangCaiTheme.CardWhite,
            shape = RoundedCornerShape(WangCaiTheme.OuterCardRadius),
            title = {
                Text(
                    text = if (isFood) "设置食碗皮重" else "设置水碗皮重",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = WangCaiTheme.InkPrimary
                )
            },
            text = {
                OutlinedTextField(
                    value = tareText,
                    onValueChange = { v -> if (v.isEmpty() || v.matches(Regex("^\\d*\\.?\\d*$"))) tareText = v },
                    label = { Text("碗皮重 ($unit)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val newTare = tareText.toFloatOrNull() ?: 0f
                        val bowlType = if (isFood) BowlType.FOOD else BowlType.WATER
                        val defaultName = if (isFood) "食盆" else "水盆"
                        viewModel.updateBowl(currentBowl?.name ?: defaultName, newTare, bowlType, currentBowl?.id)
                        showTareEditDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = meta.accent),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("保存")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTareEditDialog = false }) {
                    Text("取消", color = WangCaiTheme.InkMuted)
                }
            }
        )
    }
}

private fun applyNineKeyInput(current: String, key: String): String {
    return when (key) {
        "DEL" -> if (current.isNotEmpty()) current.dropLast(1) else ""
        "." -> when {
            current.contains(".") -> current
            current.isEmpty() -> "0."
            else -> "$current."
        }
        else -> {
            if (current == "0") key
            else if (current.length >= 7) current
            else {
                val dotIdx = current.indexOf('.')
                if (dotIdx != -1 && current.length - dotIdx > 2) current
                else current + key
            }
        }
    }
}

@Composable
private fun NineKeyNumpad(isCompact: Boolean = false, onKey: (String) -> Unit) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf(".", "0", "DEL")
    )
    val gap = if (isCompact) 4.dp else 8.dp
    val keyHeight = if (isCompact) 34.dp else 46.dp
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                row.forEach { key ->
                    val isDel = key == "DEL"
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(keyHeight),
                        shape = RoundedCornerShape(if (isCompact) 10.dp else 12.dp),
                        color = if (isDel) WangCaiTheme.SageSoft else WangCaiTheme.SurfaceSubtleAlt,
                        onClick = { onKey(key) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isDel) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                                    contentDescription = "删除",
                                    tint = WangCaiTheme.SageDark,
                                    modifier = Modifier.size(if (isCompact) 16.dp else 18.dp)
                                )
                            } else {
                                Text(
                                    text = key,
                                    fontSize = if (isCompact) 15.sp else 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WangCaiTheme.InkPrimary,
                                    textAlign = TextAlign.Center,
                                    style = LocalTextStyle.current.tnum()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
