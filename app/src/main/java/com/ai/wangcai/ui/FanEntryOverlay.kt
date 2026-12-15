package com.ai.wangcai.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.ai.wangcai.R
import com.ai.wangcai.data.*
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class Level1Category(
    val id: String,
    val title: String,
    val subtitle: String,
    val accent: Color,
    val bgTint: Color,
    val iconRes: Int,
    val hasLevel2: Boolean
) {
    WATER("water", "喝喝", "记录饮水与加水", WangCaiTheme.WaterBlue, Color(0xFFEAF5FD), R.drawable.ic_water, false),
    FOOD("food", "吃吃", "记录吃粮与添粮", WangCaiTheme.FoodAmber, Color(0xFFFDF2E6), R.drawable.ic_food, false),
    MED("med", "用药", "选择药品打卡", WangCaiTheme.MedSage, Color(0xFFEAF2EE), R.drawable.ic_medicine, true),
    SNACK("snack", "零食", "选择零食投喂", WangCaiTheme.SnackApricot, Color(0xFFFDF5E8), R.drawable.ic_snack, true),
    PEE("pee", "撒尿", "选择排尿状态", WangCaiTheme.PeeBlue, Color(0xFFEAF5FD), R.drawable.ic_pee, true),
    POOP("poop", "拉屎", "选择便便形态", WangCaiTheme.PoopBrown, Color(0xFFF4EFEA), R.drawable.ic_poop, true),
    WEIGHT("weight", "体重", "记录当前体重", WangCaiTheme.WeightIndigo, Color(0xFFEEF0F7), R.drawable.ic_weight, false),
    DEWORM("deworm", "驱虫", "选择内驱或外驱", WangCaiTheme.DewormTeal, Color(0xFFE9F4F0), R.drawable.ic_deworm_internal, true)
}

private data class FanCardItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val accent: Color,
    val bgTint: Color,
    val iconRes: Int,
    val isAddNew: Boolean = false,
    val drillCategory: Level1Category? = null,
    val inputMode: FloatingInputMode? = null
)

/**
 * 模块 3：「记一笔」二级扇形滑动卡片浮层
 */
@Composable
fun FanEntryOverlay(
    visible: Boolean,
    medications: List<Medication>,
    snacks: List<Snack>,
    onDismiss: () -> Unit,
    onOpenInput: (FloatingInputMode) -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    var level2Category by remember(visible) { mutableStateOf<Level1Category?>(null) }
    val deckPosition = remember { Animatable(0f) }
    var lastHapticIndex by remember { mutableIntStateOf(0) }

    val activeDeck: List<FanCardItem> = remember(level2Category, medications, snacks) {
        when (level2Category) {
            null -> Level1Category.entries.map { cat ->
                val directMode = when (cat) {
                    Level1Category.WATER -> FloatingInputMode.Water
                    Level1Category.FOOD -> FloatingInputMode.Food
                    Level1Category.WEIGHT -> FloatingInputMode.Weight
                    else -> null
                }
                FanCardItem(
                    id = cat.id,
                    title = cat.title,
                    subtitle = cat.subtitle,
                    accent = cat.accent,
                    bgTint = cat.bgTint,
                    iconRes = cat.iconRes,
                    drillCategory = if (cat.hasLevel2) cat else null,
                    inputMode = directMode
                )
            }
            Level1Category.MED -> {
                medications.map { med ->
                    val medColor = resolveMedicationColor(med.name)
                    FanCardItem(
                        id = "med_${med.id}",
                        title = med.name,
                        subtitle = "单位：${med.unit}",
                        accent = medColor,
                        bgTint = medColor.copy(alpha = 0.12f),
                        iconRes = resolveMedicationIconRes(med.name),
                        inputMode = FloatingInputMode.Medication(med)
                    )
                } + FanCardItem(
                    id = "add_med_type",
                    title = "新增药品",
                    subtitle = "先建名称与单位",
                    accent = WangCaiTheme.MedSage,
                    bgTint = WangCaiTheme.SageSoft,
                    iconRes = R.drawable.ic_medicine,
                    isAddNew = true,
                    inputMode = FloatingInputMode.AddMedType
                )
            }
            Level1Category.SNACK -> {
                snacks.map { snack ->
                    FanCardItem(
                        id = "snack_${snack.id}",
                        title = snack.name,
                        subtitle = "单位：${snack.unit}",
                        accent = WangCaiTheme.SnackApricot,
                        bgTint = Color(0xFFFDF5E8),
                        iconRes = resolveSnackIconRes(snack.name),
                        inputMode = FloatingInputMode.Snack(snack)
                    )
                } + FanCardItem(
                    id = "add_snack_type",
                    title = "新增零食",
                    subtitle = "先建名称与单位",
                    accent = WangCaiTheme.SnackApricot,
                    bgTint = Color(0xFFFDF5E8),
                    iconRes = R.drawable.ic_snack,
                    isAddNew = true,
                    inputMode = FloatingInputMode.AddSnackType
                )
            }
            Level1Category.PEE -> listOf(
                FanCardItem("pee_normal", "正常", "排尿正常", WangCaiTheme.PeeBlue, Color(0xFFEAF5FD), R.drawable.ic_pee, inputMode = FloatingInputMode.Excretion(ExcretionType.PEE, "正常")),
                FanCardItem("pee_heavy", "尿多", "排尿量偏多", WangCaiTheme.PeeBlue, Color(0xFFEAF5FD), R.drawable.ic_pee_heavy, inputMode = FloatingInputMode.Excretion(ExcretionType.PEE, "尿多")),
                FanCardItem("pee_light", "尿少", "排尿量偏少", WangCaiTheme.PeeBlue, Color(0xFFEAF5FD), R.drawable.ic_pee_light, inputMode = FloatingInputMode.Excretion(ExcretionType.PEE, "尿少"))
            )
            Level1Category.POOP -> listOf(
                FanCardItem("poop_normal", "正常", "便便成形正常", WangCaiTheme.PoopBrown, Color(0xFFF4EFEA), R.drawable.ic_poop, inputMode = FloatingInputMode.Excretion(ExcretionType.POOP, "正常")),
                FanCardItem("poop_soft", "软便", "偏软未完全成形", WangCaiTheme.PoopBrown, Color(0xFFF4EFEA), R.drawable.ic_poop_soft, inputMode = FloatingInputMode.Excretion(ExcretionType.POOP, "软便")),
                FanCardItem("poop_watery", "稀便", "水样或稀糊状", WangCaiTheme.PoopBrown, Color(0xFFF4EFEA), R.drawable.ic_poop_watery, inputMode = FloatingInputMode.Excretion(ExcretionType.POOP, "稀便"))
            )
            Level1Category.DEWORM -> listOf(
                FanCardItem("deworm_in", "内驱", "体内驱虫记录", WangCaiTheme.DewormTeal, Color(0xFFE9F4F0), R.drawable.ic_deworm_internal, inputMode = FloatingInputMode.Deworming(DewormingType.INTERNAL)),
                FanCardItem("deworm_out", "外驱", "体外驱虫记录", WangCaiTheme.DewormTeal, Color(0xFFE9F4F0), R.drawable.ic_deworm_external, inputMode = FloatingInputMode.Deworming(DewormingType.EXTERNAL))
            )
            else -> emptyList()
        }
    }

    fun snapToIndex(targetIdx: Int) {
        val clamped = targetIdx.coerceIn(0, (activeDeck.size - 1).coerceAtLeast(0))
        scope.launch {
            deckPosition.animateTo(clamped.toFloat(), animationSpec = WangCaiTheme.studioSpring())
        }
    }

    fun enterLevel2(cat: Level1Category) {
        level2Category = cat
        lastHapticIndex = 0
        scope.launch { deckPosition.snapTo(0f) }
    }

    fun returnToLevel1() {
        val backIndex = level2Category?.let { Level1Category.entries.indexOf(it) }?.coerceAtLeast(0) ?: 0
        level2Category = null
        lastHapticIndex = backIndex
        scope.launch { deckPosition.snapTo(backIndex.toFloat()) }
    }

    fun activateCard(item: FanCardItem) {
        if (item.drillCategory != null) {
            enterLevel2(item.drillCategory)
        } else if (item.inputMode != null) {
            onOpenInput(item.inputMode)
        }
    }

    if (visible) {
        BackHandler {
            if (level2Category != null) returnToLevel1() else onDismiss()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(150))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x521F2623))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    // 二级卡片时点击空白遮罩直接退回一级，不关闭弹窗
                    if (level2Category != null) returnToLevel1() else onDismiss()
                },
            contentAlignment = Alignment.BottomCenter
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(initialOffsetY = { it / 2 }, animationSpec = WangCaiTheme.studioSpring()),
                exit = slideOutVertically(targetOffsetY = { it / 2 })
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            // 卡片区外点击：若处于二级也退回一级
                            if (level2Category != null) returnToLevel1()
                        },
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = WangCaiTheme.BgApp,
                    shadowElevation = 16.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp, bottom = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // 顶部标题 / 二级返回面包屑
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (level2Category != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(WangCaiTheme.SageSoft)
                                        .clickable { returnToLevel1() }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "返回一级",
                                        tint = WangCaiTheme.SageDark,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "返回 · ${level2Category!!.title}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = WangCaiTheme.SageDark
                                    )
                                }
                            } else {
                                Text(
                                    text = "增加一条",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = WangCaiTheme.InkPrimary
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(WangCaiTheme.SurfaceSubtle)
                                    .clickable { onDismiss() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "关闭",
                                    tint = WangCaiTheme.InkSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // 扇形舞台
                        val maxIdx = (activeDeck.size - 1).coerceAtLeast(0)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(208.dp)
                                .pointerInput(activeDeck) {
                                    val tracker = VelocityTracker()
                                    detectHorizontalDragGestures(
                                        onDragStart = { tracker.resetTracking() },
                                        onHorizontalDrag = { change, dragAmount ->
                                            change.consume()
                                            tracker.addPosition(change.uptimeMillis, change.position)
                                            val deltaCards = -dragAmount / 240f
                                            val nextPos = (deckPosition.value + deltaCards).coerceIn(-0.35f, maxIdx + 0.35f)
                                            scope.launch { deckPosition.snapTo(nextPos) }
                                            val nearest = nextPos.roundToInt().coerceIn(0, maxIdx)
                                            if (nearest != lastHapticIndex) {
                                                lastHapticIndex = nearest
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        },
                                        onDragEnd = {
                                            val vx = tracker.calculateVelocity().x
                                            val inertiaOffset = (-vx / 2200f).coerceIn(-1.5f, 1.5f)
                                            val target = (deckPosition.value + inertiaOffset).roundToInt().coerceIn(0, maxIdx)
                                            snapToIndex(target)
                                        },
                                        onDragCancel = {
                                            snapToIndex(deckPosition.value.roundToInt())
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            val currentPos = deckPosition.value
                            activeDeck.forEachIndexed { idx, card ->
                                val offset = idx - currentPos
                                if (abs(offset) <= 2.6f) {
                                    val isCentered = abs(offset) < 0.35f
                                    val translateX = offset * 126f
                                    val translateY = abs(offset) * 16f
                                    val rotation = offset * 7.5f
                                    val scale = (1f - abs(offset) * 0.13f).coerceAtLeast(0.68f)
                                    val alpha = (1f - abs(offset) * 0.28f).coerceAtLeast(0.32f)

                                    val cardShape = RoundedCornerShape(WangCaiTheme.OuterCardRadius)
                                    Surface(
                                        modifier = Modifier
                                            .width(156.dp)
                                            .height(178.dp)
                                            .zIndex(10f - abs(offset))
                                            .graphicsLayer {
                                                translationX = translateX.dp.toPx()
                                                translationY = translateY.dp.toPx()
                                                rotationZ = rotation
                                                scaleX = scale
                                                scaleY = scale
                                                this.alpha = alpha
                                                shape = cardShape
                                                clip = true
                                            }
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) {
                                                if (isCentered) activateCard(card) else snapToIndex(idx)
                                            },
                                        shape = cardShape,
                                        color = WangCaiTheme.CardWhite,
                                        shadowElevation = 0.dp,
                                        border = BorderStroke(
                                            width = if (isCentered) 1.5.dp else 1.dp,
                                            color = if (isCentered) card.accent.copy(alpha = 0.55f) else WangCaiTheme.HairlineBorder
                                        )
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(14.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(56.dp)
                                                    .clip(CircleShape)
                                                    .background(card.bgTint),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (card.isAddNew) {
                                                    Icon(
                                                        Icons.Default.Add,
                                                        contentDescription = card.title,
                                                        tint = card.accent,
                                                        modifier = Modifier.size(28.dp)
                                                    )
                                                } else {
                                                    Image(
                                                        painter = painterResource(card.iconRes),
                                                        contentDescription = card.title,
                                                        modifier = Modifier.size(38.dp),
                                                        contentScale = ContentScale.Fit
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(14.dp))
                                            Text(
                                                text = card.title,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = WangCaiTheme.InkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = card.subtitle,
                                                fontSize = 11.sp,
                                                color = WangCaiTheme.InkMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // 底部 < 名称 01/08 > 切换器
                        val activeIdx = deckPosition.value.roundToInt().coerceIn(0, maxIdx)
                        val activeCard = activeDeck.getOrNull(activeIdx)
                        val countStr = "${(activeIdx + 1).toString().padStart(2, '0')} / ${activeDeck.size.toString().padStart(2, '0')}"

                        Surface(
                            shape = CircleShape,
                            color = WangCaiTheme.CardWhite,
                            border = BorderStroke(1.dp, WangCaiTheme.HairlineBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                IconButton(
                                    onClick = { snapToIndex(activeIdx - 1) },
                                    enabled = activeIdx > 0,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Default.ChevronLeft,
                                        contentDescription = "上一张",
                                        tint = if (activeIdx > 0) WangCaiTheme.InkPrimary else WangCaiTheme.InkMuted.copy(alpha = 0.4f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Text(
                                    text = "${activeCard?.title ?: ""}  $countStr",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WangCaiTheme.InkPrimary,
                                    style = LocalTextStyle.current.tnum()
                                )

                                IconButton(
                                    onClick = { snapToIndex(activeIdx + 1) },
                                    enabled = activeIdx < maxIdx,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Default.ChevronRight,
                                        contentDescription = "下一张",
                                        tint = if (activeIdx < maxIdx) WangCaiTheme.InkPrimary else WangCaiTheme.InkMuted.copy(alpha = 0.4f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // 扇形下方仅保留一枚触发按钮
                        if (activeCard != null) {
                            val triggerLabel = when {
                                activeCard.drillCategory != null -> "选择${activeCard.title}"
                                activeCard.isAddNew -> activeCard.title
                                else -> "增加一条 · ${activeCard.title}"
                            }
                            Button(
                                onClick = { activateCard(activeCard) },
                                modifier = Modifier
                                    .fillMaxWidth(0.72f)
                                    .height(46.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = activeCard.accent)
                            ) {
                                Text(
                                    text = triggerLabel,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
