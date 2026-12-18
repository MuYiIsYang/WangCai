package com.ai.wangcai.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import coil.compose.AsyncImage
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.ai.wangcai.R
import com.ai.wangcai.data.*
import com.ai.wangcai.viewmodel.PetViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import androidx.core.content.edit
import kotlin.time.Duration.Companion.milliseconds

// User Palette (mapped to WangCaiTheme)
val DeepGreen = WangCaiTheme.SagePrimary
val MediumGreen = WangCaiTheme.SageDark
val BgGreen = WangCaiTheme.SageSoft

// Requested Colors (mapped to WangCaiTheme)
val FoodColor = WangCaiTheme.FoodAmber
val WaterColor = WangCaiTheme.WaterBlue
val PoopColor = WangCaiTheme.PoopBrown
val PeeColor = WangCaiTheme.PeeBlue
val ChartBarColor = WangCaiTheme.SurfaceSubtle

@Composable
fun DashboardScreen(
    viewModel: PetViewModel,
    showFabMenu: Boolean = false,
    onShowFabMenuChange: (Boolean) -> Unit = {},
    onSupabaseConfigClick: () -> Unit
) {
    // 使用 rememberSaveable 保存日期（通过毫秒数转换）
    var selectedDateMillis by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    val selectedDate = remember(selectedDateMillis) { 
        Calendar.getInstance().apply { timeInMillis = selectedDateMillis } 
    }
    
    // 移除 LaunchedEffect(Unit) 重置逻辑，因为它会导致旋转时日期重置
    // 如果需要点击底部菜单重置，已由 MainActivity 的 dashboardKey 处理
    
    var activeFloatingInputMode by remember { mutableStateOf<FloatingInputMode?>(null) }
    
    // 新增: 记录主布局相对于窗口的偏移，用于校正 Popup 位置
    var layoutOffset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    
    // 记录点击位置、大小和父容器位置
    var popoverOffset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var popoverSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    var parentBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    var popoverDate by remember { mutableStateOf<Calendar?>(null) }
    val pendingConfirmRequest by viewModel.pendingConfirmRequest.collectAsState()
    
    // Dialog states
    var showFoodDialog by remember { mutableStateOf(false) }
    var showWaterDialog by remember { mutableStateOf(false) }
    var showWeightDialog by remember { mutableStateOf(false) }
    var showMedLogDialog by remember { mutableStateOf(false) }
    var showAddMedTypeDialog by remember { mutableStateOf(false) }
    var showDewormingDialog by remember { mutableStateOf(false) }
    var showExcretionDialog by remember { mutableStateOf(false) }
    var showSnackLogDialog by remember { mutableStateOf(false) }
    var showAddSnackTypeDialog by remember { mutableStateOf(false) }
    var showBackupDialog by rememberSaveable { mutableStateOf(false) }
    var showPetProfileDialog by rememberSaveable { mutableStateOf(false) }
    var showAccountMenu by rememberSaveable { mutableStateOf(false) }

    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    // 自动刷新逻辑：如果当前选中日期是“今天”，且 App 处于前台，
    // 则每隔 5 秒自动校准一次时间，确保界面显示的时间戳是实时的。
    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            val selected = Calendar.getInstance().apply { timeInMillis = selectedDateMillis }
            val current = Calendar.getInstance().apply { timeInMillis = now }
            
            // 只有当选中的日期确实是今天，且误差超过 5 秒时刷新
            if (isSameDay(selected, current) && Math.abs(now - selectedDateMillis) > 5000) {
                selectedDateMillis = now
            }
            kotlinx.coroutines.delay(5000.milliseconds)
        }
    }

    // 关键：使初始时间具备实时响应能力
    val additionInitialDate = remember(selectedDateMillis) {
        val now = Calendar.getInstance()
        if (isSameDay(selectedDate, now)) now else selectedDate
    }
    var fanEntryDateTime by remember(showFabMenu, additionInitialDate) {
        mutableStateOf(additionInitialDate.clone() as Calendar)
    }

    // 云同步启用状态 (持久化存储)
    val prefs = context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
    var cloudSyncEnabled by rememberSaveable { mutableStateOf(prefs.getBoolean("cloud_sync_enabled", true)) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) { uri ->
        uri?.let {
            scope.launch {
                // 通过专门的快照函数获取数据，确保不会因为 Flow 未激活而拿到空列表
                val snapshot = viewModel.getAllDataSnapshot()
                
                com.ai.wangcai.util.ExcelManager.exportData(
                    context, it,
                    snapshot.bowls,
                    snapshot.consumptionLogs,
                    snapshot.weightLogs,
                    snapshot.medications,
                    snapshot.medicationLogs,
                    snapshot.excretionLogs,
                    snapshot.snacks,
                    snapshot.snackLogs,
                    snapshot.petProfile,
                    null,
                    snapshot.dewormingLogs
                )
                android.widget.Toast.makeText(context, "备份成功", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            scope.launch {
                try {
                    com.ai.wangcai.util.ExcelManager.importData(context, it, PetDatabase.getDatabase(context).petDao())
                    android.widget.Toast.makeText(context, "导入成功 (部分数据可能重复)", android.widget.Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    android.widget.Toast.makeText(context, "导入失败: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }


    Box(modifier = Modifier.fillMaxSize().background(WangCaiTheme.BgApp).onGloballyPositioned { layoutOffset = it.localToWindow(androidx.compose.ui.geometry.Offset.Zero) }) {
        if (isLandscape) {
            val medsForFan by viewModel.medications.collectAsState()
            val snacksForFan by viewModel.snacks.collectAsState()
            Row(modifier = Modifier.fillMaxSize().background(WangCaiTheme.BgApp).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // 左侧常驻完整月历（5:5 布局，不被挤压或隐藏）
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight()
                        .onGloballyPositioned { parentBounds = it.boundsInWindow() }
                ) {
                    CollapsibleCalendarCard(
                        viewModel = viewModel,
                        selectedDate = selectedDate,
                        modifier = Modifier.fillMaxSize(),
                        cloudSyncEnabled = cloudSyncEnabled,
                        onCloudSyncToggle = { enabled ->
                            cloudSyncEnabled = enabled
                            prefs.edit { putBoolean("cloud_sync_enabled", enabled) }
                        },
                        onDateSelected = { cal -> selectedDateMillis = cal.timeInMillis },
                        onDateClicked = { date, offset, size ->
                            popoverDate = date
                            popoverOffset = offset
                            popoverSize = size
                        },
                        onAccountClick = { showAccountMenu = !showAccountMenu },
                        onPetProfileClick = { showPetProfileDialog = true }
                    )
                }

                // 右侧详情记录 + 悬浮「增加一条」遮罩层（5:5 布局）
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(WangCaiTheme.OuterCardRadius),
                        color = WangCaiTheme.CardWhite,
                        shadowElevation = 0.dp,
                        border = BorderStroke(1.dp, WangCaiTheme.HairlineBorder)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            DayDetailView(viewModel = viewModel, date = selectedDate)
                            if (isSyncing) {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).height(2.dp),
                                    color = WangCaiTheme.SagePrimary,
                                    trackColor = Color.Transparent
                                )
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showFabMenu,
                        enter = fadeIn(tween(durationMillis = 240, easing = LinearOutSlowInEasing)) +
                            slideInVertically(
                                initialOffsetY = { it / 8 },
                                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                            ),
                        exit = fadeOut(tween(durationMillis = 180, easing = FastOutLinearInEasing)) +
                            slideOutVertically(
                                targetOffsetY = { it / 8 },
                                animationSpec = tween(durationMillis = 180, easing = FastOutLinearInEasing)
                            )
                    ) {
                        FanEntrySidePanel(
                            medications = medsForFan,
                            snacks = snacksForFan,
                            selectedDateTime = fanEntryDateTime,
                            onDateTimeChange = { fanEntryDateTime = it },
                            onDismiss = { onShowFabMenuChange(false) },
                            onOpenInput = { mode -> activeFloatingInputMode = mode }
                        )
                    }
                }
            }
        } else {
            // 竖屏：可折叠日历 + 旅行时间轴流水账统一滚动流
            val foodLogs by viewModel.foodLogs.collectAsState()
            val waterLogs by viewModel.waterLogs.collectAsState()
            val weightLogs by viewModel.weightLogs.collectAsState()
            val medLogs by viewModel.medicationLogs.collectAsState()
            val excretionLogs by viewModel.excretionLogs.collectAsState()
            val dewormingLogs by viewModel.dewormingLogs.collectAsState()
            val snacks by viewModel.snacks.collectAsState()
            val snackLogs by viewModel.snackLogs.collectAsState()
            val medications by viewModel.medications.collectAsState()

            val dailyRecords = remember(
                selectedDate, foodLogs, waterLogs, weightLogs, medLogs,
                excretionLogs, dewormingLogs, snackLogs, medications, snacks
            ) {
                buildDailyRecordsList(
                    date = selectedDate,
                    foodLogs = foodLogs,
                    waterLogs = waterLogs,
                    weightLogs = weightLogs,
                    medLogs = medLogs,
                    excretionLogs = excretionLogs,
                    dewormingLogs = dewormingLogs,
                    snackLogs = snackLogs,
                    medications = medications,
                    snacks = snacks
                )
            }

            var expandedKey by remember(selectedDateMillis) { mutableStateOf<String?>(null) }
            var selectedRecordForAction by remember { mutableStateOf<RecordItem?>(null) }
            var showEditDialog by remember { mutableStateOf(false) }
            var showDeleteConfirmDialog by remember { mutableStateOf(false) }

            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().background(WangCaiTheme.BgApp),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "calendar_card") {
                        Box(modifier = Modifier.onGloballyPositioned { parentBounds = it.boundsInWindow() }) {
                            CollapsibleCalendarCard(
                                viewModel = viewModel,
                                selectedDate = selectedDate,
                                cloudSyncEnabled = cloudSyncEnabled,
                                onCloudSyncToggle = { enabled ->
                                    cloudSyncEnabled = enabled
                                    prefs.edit { putBoolean("cloud_sync_enabled", enabled) }
                                },
                                onDateSelected = { cal -> selectedDateMillis = cal.timeInMillis },
                                onDateClicked = { date, offset, size ->
                                    popoverDate = date
                                    popoverOffset = offset
                                    popoverSize = size
                                },
                                onAccountClick = { showAccountMenu = !showAccountMenu },
                                onPetProfileClick = { showPetProfileDialog = true }
                            )
                        }
                    }

                    item(key = "timeline_outer_card") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(WangCaiTheme.OuterCardRadius),
                            color = WangCaiTheme.CardWhite,
                            shadowElevation = 0.dp,
                            border = BorderStroke(1.dp, WangCaiTheme.HairlineBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(WangCaiTheme.OuterCardPadding),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TimelineDayHeader(date = selectedDate, records = dailyRecords)

                                if (dailyRecords.isEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 28.dp, horizontal = 16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            Icons.Default.Inbox,
                                            contentDescription = null,
                                            modifier = Modifier.size(40.dp),
                                            tint = WangCaiTheme.InkMuted.copy(alpha = 0.5f)
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "当天暂无记录，点击右下角 + 增加一条吧",
                                            fontSize = 12.sp,
                                            color = WangCaiTheme.InkMuted
                                        )
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                        dailyRecords.forEachIndexed { idx, record ->
                                            val rowKey = "${record.timestamp}_${record.title}_$idx"
                                            TimelineRecordCard(
                                                record = record,
                                                index = idx,
                                                isLast = idx == dailyRecords.lastIndex,
                                                isExpanded = expandedKey == rowKey,
                                                onToggleExpand = {
                                                    expandedKey = if (expandedKey == rowKey) null else rowKey
                                                },
                                                onEdit = {
                                                    selectedRecordForAction = record
                                                    showEditDialog = true
                                                },
                                                onDelete = {
                                                    selectedRecordForAction = record
                                                    showDeleteConfirmDialog = true
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (isSyncing) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).height(2.dp),
                        color = WangCaiTheme.SagePrimary,
                        trackColor = Color.Transparent
                    )
                }
            }

            if (showDeleteConfirmDialog && selectedRecordForAction != null) {
                AlertDialog(
                    onDismissRequest = { showDeleteConfirmDialog = false },
                    title = { Text("确认删除") },
                    text = { Text("确定要删除这条 ${selectedRecordForAction?.title} 记录吗？此操作不可撤销。") },
                    confirmButton = {
                        TextButton(onClick = {
                            when (val raw = selectedRecordForAction?.rawData) {
                                is ConsumptionLog -> viewModel.deleteConsumption(raw)
                                is WeightLog -> viewModel.deleteWeight(raw)
                                is MedicationLog -> viewModel.deleteMedicationLog(raw)
                                is ExcretionLog -> viewModel.deleteExcretion(raw)
                                is DewormingLog -> viewModel.deleteDewormingLog(raw)
                                is SnackLog -> viewModel.deleteSnackLog(raw)
                            }
                            showDeleteConfirmDialog = false
                            selectedRecordForAction = null
                            expandedKey = null
                        }) { Text("确认删除", color = Color.Red, fontWeight = FontWeight.Bold) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteConfirmDialog = false }) { Text("取消", color = Color.Gray) }
                    }
                )
            }

            if (showEditDialog && selectedRecordForAction != null) {
                EditRecordDialog(
                    record = selectedRecordForAction!!,
                    onConfirm = { updatedData ->
                        when (updatedData) {
                            is ConsumptionLog -> viewModel.updateConsumption(updatedData)
                            is WeightLog -> viewModel.updateWeightLog(updatedData)
                            is MedicationLog -> viewModel.updateMedicationLog(updatedData)
                            is ExcretionLog -> viewModel.updateExcretion(updatedData)
                            is DewormingLog -> viewModel.updateDewormingLog(updatedData)
                            is SnackLog -> viewModel.updateSnackLog(updatedData)
                        }
                        showEditDialog = false
                        selectedRecordForAction = null
                    },
                    onDismiss = { showEditDialog = false; selectedRecordForAction = null }
                )
            }
        }

        // --- 新增：透明点击拦截层，用于点击空白处自动关闭账户菜单 ---
        if (showAccountMenu) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Transparent)
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null
                    ) {
                        showAccountMenu = false
                    }
            )
        }

        // --- 账户菜单 (从 MonthCalendarView 移至此处，解决 z-index 遮挡问题) ---
        Box(
            modifier = if (isLandscape) Modifier.fillMaxWidth(0.6f).fillMaxHeight() else Modifier.fillMaxSize()
        ) {
            AnimatedVisibility(
                visible = showAccountMenu,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
                modifier = Modifier
                    .padding(top = 54.dp, end = if (isLandscape) 16.dp else 24.dp) // 适配全局坐标
                    .align(Alignment.TopEnd)
            ) {
                val config by viewModel.supabaseConfig.collectAsState()
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AvatarMenuItem(
                        label = if (config.isValid) "仓库信息" else "配置仓库",
                        icon = {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Cloud, 
                                    null, 
                                    tint = if (config.isValid) DeepGreen else Color.Gray,
                                    modifier = Modifier.size(20.dp)
                                )
                                Icon(
                                    imageVector = if (config.isValid) Icons.Default.Check else Icons.Default.Close,
                                    null,
                                    tint = if (config.isValid) Color.Green else Color.Red,
                                    modifier = Modifier.size(10.dp).align(Alignment.BottomEnd).background(Color.White, CircleShape)
                                )
                            }
                        },
                        onClick = { 
                            showAccountMenu = false
                            onSupabaseConfigClick() 
                        }
                    )

                    AvatarMenuItem(
                        label = "导入导出",
                        icon = {
                            Icon(Icons.Default.Share, null, tint = DeepGreen, modifier = Modifier.size(20.dp))
                        },
                        onClick = { 
                            showAccountMenu = false
                            showBackupDialog = true
                        }
                    )
                }
            }
        }

        // 悬浮放大已内置于 CollapsibleCalendarCard 中随选中日期弹性切换

        // 右下角 + 按钮已提升至 MainActivity 与首页/统计胶囊同层级渲染

        if (!isLandscape) {
            val medsForFan by viewModel.medications.collectAsState()
            val snacksForFan by viewModel.snacks.collectAsState()
            FanEntryOverlay(
                visible = showFabMenu,
                medications = medsForFan,
                snacks = snacksForFan,
                selectedDateTime = fanEntryDateTime,
                onDateTimeChange = { fanEntryDateTime = it },
                onDismiss = { onShowFabMenuChange(false) },
                onOpenInput = { mode ->
                    activeFloatingInputMode = mode
                }
            )
        }

        activeFloatingInputMode?.let { mode ->
            FloatingInputOverlay(
                mode = mode,
                viewModel = viewModel,
                initialDate = fanEntryDateTime,
                onDismiss = { activeFloatingInputMode = null },
                onTypeCreated = { /* 保持扇形浮层打开以便继续选择刚创建的种类 */ }
            )
        }
    }

    if (pendingConfirmRequest != null) {
        AlertDialog(
            onDismissRequest = { }, 
            title = { Text("云端同步失败", fontWeight = FontWeight.Bold, color = Color.Red) },
            text = { Text(pendingConfirmRequest!!.message) },
            confirmButton = {
                Button(
                    onClick = { pendingConfirmRequest!!.onResolve(true) },
                    colors = ButtonDefaults.buttonColors(containerColor = DeepGreen)
                ) { Text("添加到待办") }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingConfirmRequest!!.onResolve(false) }
                ) { Text("仅本地操作") }
            }
        )
    }

    // Dialogs
    if (showFoodDialog) {
        val bowl by viewModel.foodBowl.collectAsState()
        val logs by viewModel.foodLogs.collectAsState()
        val lastLog = logs.firstOrNull()
        val lastGross = lastLog?.grossWeight ?: 0f
        val tare = bowl?.tareWeight ?: 0f
        ConsumptionDialog(
            title = "吃吃",
            bowl = bowl,
            logs = logs,
            lastGrossWeight = if (lastGross > 0f) lastGross else tare,
            lastRecordTime = lastLog?.timestamp,
            initialDate = additionInitialDate,
            onConfirm = { gross, isFromEmpty, date -> viewModel.recordConsumption(gross, BowlType.FOOD, isFromEmpty, null, date) },
            onUpdateTare = { newTare -> viewModel.updateBowl(bowl?.name ?: "食盆", newTare, BowlType.FOOD, bowl?.id) },
            onDismiss = { showFoodDialog = false }
        )
    }

    if (showWaterDialog) {
        val bowl by viewModel.waterBowl.collectAsState()
        val logs by viewModel.waterLogs.collectAsState()
        val lastLog = logs.firstOrNull()
        val lastGross = lastLog?.grossWeight ?: 0f
        val tare = bowl?.tareWeight ?: 0f
        ConsumptionDialog(
            title = "喝喝",
            bowl = bowl,
            logs = logs,
            lastGrossWeight = if (lastGross > 0f) lastGross else tare,
            lastRecordTime = lastLog?.timestamp,
            initialDate = additionInitialDate,
            onConfirm = { gross, isFromEmpty, date -> viewModel.recordConsumption(gross, BowlType.WATER, isFromEmpty, null, date) },
            onUpdateTare = { newTare -> viewModel.updateBowl(bowl?.name ?: "水盆", newTare, BowlType.WATER, bowl?.id) },
            onDismiss = { showWaterDialog = false }
        )
    }

    if (showWeightDialog) UpdateWeightDialog("体重记录", "当前体重 (kg)", { weight, note, date -> viewModel.addWeightLog(weight, note, date) }, { showWeightDialog = false }, additionInitialDate)
    
    if (showMedLogDialog) {
        val meds by viewModel.medications.collectAsState()
        MedicationLogDialog(
            meds = meds,
            onConfirm = { id, dose, date -> viewModel.addMedicationLog(id, dose, date) },
            onAddMedType = { showAddMedTypeDialog = true },
            onDismiss = { showMedLogDialog = false },
            initialDate = additionInitialDate
        )
    }

    if (showAddMedTypeDialog) {
        AddMedTypeDialog(
            onConfirm = { name, unit -> viewModel.addMedication(name, unit) },
            onDismiss = { showAddMedTypeDialog = false }
        )
    }

    if (showDewormingDialog) {
        DewormingLogDialog(
            onConfirm = { type, date -> viewModel.addDewormingLog(type, date) },
            onDismiss = { showDewormingDialog = false },
            initialDate = additionInitialDate
        )
    }

    if (showExcretionDialog) {
        ExcretionLogDialog(
            onConfirm = { type, shape, date -> viewModel.addExcretionLog(type, shape, date) },
            onDismiss = { showExcretionDialog = false },
            initialDate = additionInitialDate
        )
    }

    if (showSnackLogDialog) {
        val snacks by viewModel.snacks.collectAsState()
        SnackLogDialog(
            snacks = snacks,
            onConfirm = { id, amount, date -> viewModel.addSnackLog(id, amount, date) },
            onAddSnackType = { showAddSnackTypeDialog = true },
            onDismiss = { showSnackLogDialog = false },
            initialDate = additionInitialDate
        )
    }

    if (showAddSnackTypeDialog) {
        AddSnackTypeDialog(
            onConfirm = { name, unit -> viewModel.addSnack(name, unit) },
            onDismiss = { showAddSnackTypeDialog = false }
        )
    }

    if (showPetProfileDialog) {
        val profile by viewModel.petProfile.collectAsState()
        val foodBowl by viewModel.foodBowl.collectAsState()
        val waterBowl by viewModel.waterBowl.collectAsState()
        EnhancedPetProfileDialog(
            profile = profile,
            foodBowl = foodBowl,
            waterBowl = waterBowl,
            onConfirm = { nickname, breed, birthday, avatarPath, foodTare, waterTare ->
                viewModel.updatePetProfile(nickname, breed, birthday, avatarPath)
                if (foodTare != null && foodTare != (foodBowl?.tareWeight ?: 0f)) {
                    viewModel.updateBowl(foodBowl?.name ?: "食盆", foodTare, BowlType.FOOD, foodBowl?.id)
                }
                if (waterTare != null && waterTare != (waterBowl?.tareWeight ?: 0f)) {
                    viewModel.updateBowl(waterBowl?.name ?: "水盆", waterTare, BowlType.WATER, waterBowl?.id)
                }
                showPetProfileDialog = false
            },
            onDismiss = { showPetProfileDialog = false }
        )
    }

    if (showBackupDialog) {
        val lastBackup = context.getSharedPreferences("backup_prefs", android.content.Context.MODE_PRIVATE)
            .getLong("last_auto_backup", 0L)
        val lastBackupStr = if (lastBackup == 0L) "暂无" else SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date(lastBackup))
        val lastFileName = if (lastBackup == 0L) "无" else "自动_${SimpleDateFormat("MMdd_HHmmss", Locale.CHINA).format(Date(lastBackup))}.xlsx"

        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            title = { Text("数据管理", color = DeepGreen, fontWeight = FontWeight.Bold) },
            text = { 
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { 
                                importLauncher.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                                showBackupDialog = false 
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = DeepGreen),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("导入数据")
                        }
                        Button(
                            onClick = { 
                                val fileName = "手动_${SimpleDateFormat("MMdd_HHmmss", Locale.CHINA).format(Date())}.xlsx"
                                exportLauncher.launch(fileName)
                                showBackupDialog = false 
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = DeepGreen),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("导出数据")
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    // 自动备份信息
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BgGreen.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("上次自动导出：$lastBackupStr", style = MaterialTheme.typography.labelSmall, color = DeepGreen)
                        Text("文件名：$lastFileName", style = MaterialTheme.typography.labelSmall, color = DeepGreen)
                        Text("存储路径：Download/WangCai", style = MaterialTheme.typography.labelSmall, color = DeepGreen)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBackupDialog = false }) { Text("关闭", color = Color.Gray) }
            }
        )
    }
}

@Composable
fun MonthCalendarView(
    viewModel: PetViewModel,
    selectedDate: Calendar,
    modifier: Modifier = Modifier,
    cloudSyncEnabled: Boolean,
    onCloudSyncToggle: (Boolean) -> Unit,
    onDateSelected: (Calendar) -> Unit,
    onDateClicked: (Calendar, androidx.compose.ui.geometry.Offset, androidx.compose.ui.unit.IntSize) -> Unit,
    onAccountClick: () -> Unit,
    // 新增：专门触发配置弹窗
    onPetProfileClick: () -> Unit
) {
    // 使用 rememberSaveable 保存当前显示的月份（通过毫秒数转换）
    var currentMonthMillis by rememberSaveable { mutableLongStateOf(selectedDate.timeInMillis) }
    val currentMonth = remember(currentMonthMillis) { 
        Calendar.getInstance().apply { timeInMillis = currentMonthMillis } 
    }
    
    val foodLogs by viewModel.foodLogs.collectAsState()
    val waterLogs by viewModel.waterLogs.collectAsState()
    val excretionLogs by viewModel.excretionLogs.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val petProfile by viewModel.petProfile.collectAsState()

    var showSyncTypeDialog by remember { mutableStateOf(false) }
    var pendingSyncIsUpload by remember { mutableStateOf(true) }

    val daysInMonth = remember(currentMonth) {
        val list = mutableListOf<Calendar?>()
        val temp = currentMonth.clone() as Calendar
        temp.set(Calendar.DAY_OF_MONTH, 1)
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

    Box(modifier = modifier.fillMaxWidth().background(Color.White)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Toolbar
            Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 8.dp).clickable { onPetProfileClick() }) {
                    Box(
                        modifier = Modifier.size(32.dp).clip(CircleShape).background(DeepGreen.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        val avatarPath = petProfile?.avatarPath
                        if (avatarPath != null) {
                            AsyncImage(model = avatarPath, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else {
                            Icon(Icons.Default.Pets, null, tint = DeepGreen, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { 
                        val prev = (currentMonth.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
                        currentMonthMillis = prev.timeInMillis
                    }) { 
                        Icon(Icons.Default.ChevronLeft, null, tint = DeepGreen) 
                    }
                    Text(
                        text = SimpleDateFormat("yyyy年MM月", Locale.CHINA).format(currentMonth.time),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.DarkGray
                    )
                    IconButton(onClick = { 
                        val next = (currentMonth.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
                        currentMonthMillis = next.timeInMillis
                    }) { 
                        Icon(Icons.Default.ChevronRight, null, tint = DeepGreen) 
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // 修改 2: 云同步状态切换
                    IconButton(onClick = { onCloudSyncToggle(!cloudSyncEnabled) }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = if (cloudSyncEnabled) Icons.Default.CloudQueue else Icons.Default.CloudOff, 
                            contentDescription = "同步切换", 
                            tint = DeepGreen, 
                            modifier = Modifier.size(20.dp)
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
                            modifier = Modifier.size(32.dp), 
                            enabled = !isSyncing
                        ) {
                            Icon(Icons.Default.CloudUpload, "上传", tint = if (isSyncing) Color.Gray else DeepGreen, modifier = Modifier.size(20.dp))
                        }
                        IconButton(
                            onClick = { 
                                if (config.isValid) {
                                    pendingSyncIsUpload = false
                                    showSyncTypeDialog = true
                                } else onAccountClick() 
                            }, 
                            modifier = Modifier.size(32.dp), 
                            enabled = !isSyncing
                        ) {
                            Icon(Icons.Default.CloudDownload, "下载", tint = if (isSyncing) Color.Gray else DeepGreen, modifier = Modifier.size(20.dp))
                        }
                    }
                    
                    IconButton(onClick = onAccountClick, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.AccountCircle, "账户", tint = DeepGreen, modifier = Modifier.size(22.dp))
                    }
                }
            }

            // Days Header
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                listOf("日", "一", "二", "三", "四", "五", "六").forEach { day ->
                    Text(text = day, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }
            }

            // Calendar Grid
            val rows = daysInMonth.chunked(7)
            Column(modifier = Modifier.weight(1f)) {
                rows.forEach { week ->
                    Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        week.forEach { date ->
                            val cellModifier = Modifier.weight(1f).fillMaxHeight().padding(1.dp)
                            Box(modifier = cellModifier, contentAlignment = Alignment.Center) {
                                if (date != null) {
                                    val isSelected = isSameDay(date, selectedDate)
                                    val isToday = isSameDay(date, Calendar.getInstance())
                                    
                                    val totalFood = foodLogs.filter { isSameDay(it.timestamp, date) && it.type == ConsumptionType.EAT }.sumOf { -it.amount.toDouble() }
                                    val totalWater = waterLogs.filter { isSameDay(it.timestamp, date) && it.type == ConsumptionType.EAT }.sumOf { -it.amount.toDouble() }
                                    val totalPoop = excretionLogs.count { isSameDay(it.timestamp, date) && it.type == ExcretionType.POOP }
                                    val totalPee = excretionLogs.count { isSameDay(it.timestamp, date) && it.type == ExcretionType.PEE }

                                    var cellOffset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
                                    var cellSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
                                            .background(if (isSelected) DeepGreen.copy(alpha = 0.15f) else Color.Transparent)
                                            .onGloballyPositioned { 
                                                cellOffset = it.localToWindow(androidx.compose.ui.geometry.Offset(it.size.width / 2f, it.size.height / 2f))
                                                cellSize = it.size
                                            }
                                            .clickable { 
                                                onDateSelected(date)
                                                onDateClicked(date, cellOffset, cellSize) 
                                            }.padding(top = 1.dp)
                                    ) {
                                        val isBday = isBirthday(date, petProfile?.birthday)
                                        val age = if (isBday) calculateAge(petProfile?.birthday, date) else 0

                                        Box(
                                            modifier = Modifier
                                                .height(16.dp) 
                                                .let { if (!isBday) it.width(16.dp) else it.wrapContentWidth() } 
                                                .clip(CircleShape)
                                                .background(if (isSelected) DeepGreen else Color.Transparent),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isBday) {
                                                Text(
                                                    text = "🎂   $age", 
                                                    color = if (isSelected) Color.White else FoodColor, 
                                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp),
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 4.dp)
                                                )
                                            } else {
                                                Text(
                                                    text = date.get(Calendar.DAY_OF_MONTH).toString(), 
                                                    color = if (isSelected) Color.White else if (isToday) DeepGreen else Color.DarkGray, 
                                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp), 
                                                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal
                                                )
                                            }
                                        }
                                        
                                        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(0.dp)) {
                                            if (totalFood > 0) CalendarDataRow(R.drawable.ic_food, "${"%.0f".format(totalFood)}g", FoodColor)
                                            if (totalWater > 0) CalendarDataRow(R.drawable.ic_water, "${"%.0f".format(totalWater)}ml", WaterColor)
                                            if (totalPoop > 0) CalendarDataRow(R.drawable.ic_poop, "${totalPoop}次", PoopColor)
                                            if (totalPee > 0) CalendarDataRow(R.drawable.ic_pee, "${totalPee}次", PeeColor)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = Color.LightGray.copy(alpha = 0.3f), thickness = 0.5.dp)
        }

        if (showSyncTypeDialog) {
            AlertDialog(
                onDismissRequest = { showSyncTypeDialog = false },
                title = { Text(if (pendingSyncIsUpload) "同步数据到云端" else "从云端下载数据", fontWeight = FontWeight.Bold, color = DeepGreen) },
                text = { Text(if (pendingSyncIsUpload) "选择同步范围：\n“当前月份”将覆盖云端本月记录，用于修复同步异常；\n“全部数据”将强制上传本地所有记录。" 
                            else "选择下载范围：\n“当前月份”仅拉取本月云端记录；\n“全部数据”将尝试恢复历史所有记录。") },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { 
                            if (pendingSyncIsUpload) viewModel.syncToCloud(false, currentMonth)
                            else viewModel.syncFromCloud(false, currentMonth)
                            showSyncTypeDialog = false 
                        }) { Text("当前月份") }
                        Button(
                            onClick = { 
                                if (pendingSyncIsUpload) viewModel.syncToCloud(true, currentMonth)
                                else viewModel.syncFromCloud(true, currentMonth)
                                showSyncTypeDialog = false 
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DeepGreen)
                        ) { Text("全部数据") }
                    }
                },
                dismissButton = { TextButton(onClick = { showSyncTypeDialog = false }) { Text("取消") } }
            )
        }
    }
}

@Composable
fun AvatarMenuItem(label: String, icon: @Composable () -> Unit, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .padding(4.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color.White,
            shadowElevation = 2.dp,
            modifier = Modifier.padding(end = 8.dp)
        ) {
            Text(
                text = label,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = Color.DarkGray
            )
        }
        Surface(
            modifier = Modifier.size(40.dp),
            shape = CircleShape,
            color = Color.White,
            shadowElevation = 2.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                icon()
            }
        }
    }
}

@Composable
fun CalendarDataRow(resId: Int, text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Start, modifier = Modifier.fillMaxWidth().height(9.dp).padding(start = 8.dp)) {
        Image(painterResource(resId), null, modifier = Modifier.size(7.dp), contentScale = ContentScale.Fit)
        Text(text = " $text", fontSize = 7.sp, lineHeight = 7.sp, color = color, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
}

fun buildDailyRecordsList(
    date: Calendar,
    foodLogs: List<ConsumptionLog>,
    waterLogs: List<ConsumptionLog>,
    weightLogs: List<WeightLog>,
    medLogs: List<MedicationLog>,
    excretionLogs: List<ExcretionLog>,
    dewormingLogs: List<DewormingLog>,
    snackLogs: List<SnackLog>,
    medications: List<Medication>,
    snacks: List<Snack>
): List<RecordItem> {
    val list = mutableListOf<RecordItem>()
    foodLogs.filter { isSameDay(it.timestamp, date) }.forEach {
        val (typeStr, resId, color) = when (it.type) {
            ConsumptionType.ADD -> Triple("添加饮食", R.drawable.ic_food, DeepGreen)
            ConsumptionType.EAT -> Triple("吃吃", R.drawable.ic_food, FoodColor)
            ConsumptionType.CLEAR -> Triple("清空碗", R.drawable.ic_food, DeepGreen)
        }
        list.add(RecordItem(it.timestamp, typeStr, "${if (it.amount > 0) "+" else ""}${"%.1f".format(it.amount)}g", resId, color, it, subtitle = it.changeDetail))
    }
    waterLogs.filter { isSameDay(it.timestamp, date) }.forEach {
        val (typeStr, resId, color) = when (it.type) {
            ConsumptionType.ADD -> Triple("添加饮水", R.drawable.ic_water, DeepGreen)
            ConsumptionType.EAT -> Triple("喝喝", R.drawable.ic_water, WaterColor)
            ConsumptionType.CLEAR -> Triple("清空碗", R.drawable.ic_water, DeepGreen)
        }
        list.add(RecordItem(it.timestamp, typeStr, "${if (it.amount > 0) "+" else ""}${"%.1f".format(it.amount)}ml", resId, color, it, subtitle = it.changeDetail))
    }
    weightLogs.filter { isSameDay(it.timestamp, date) }.forEach {
        list.add(RecordItem(it.timestamp, "体重记录", "${it.weight}kg", R.drawable.ic_weight, WangCaiTheme.WeightIndigo, it))
    }
    medLogs.filter { isSameDay(it.timestamp, date) }.forEach { log ->
        val med = medications.find { it.id == log.medicationId || (it.name == log.medicationName && it.name.isNotBlank()) }
        val medName = med?.name?.takeIf { it.isNotBlank() } ?: log.medicationName.ifBlank { "未知药品" }
        val unit = med?.unit ?: ""
        list.add(RecordItem(log.timestamp, "用药 · $medName", "${log.dosage}$unit", resolveMedicationIconRes(medName), resolveMedicationColor(medName), log))
    }
    excretionLogs.filter { isSameDay(it.timestamp, date) }.forEach {
        val (typeStr, resId, color) = if (it.type == ExcretionType.POOP) Triple("拉屎", R.drawable.ic_poop, PoopColor) else Triple("撒尿", R.drawable.ic_pee, PeeColor)
        list.add(RecordItem(it.timestamp, typeStr, it.shape ?: "记录", resId, color, it))
    }
    dewormingLogs.filter { isSameDay(it.timestamp, date) }.forEach {
        val typeStr = if (it.type == DewormingType.INTERNAL) "内驱" else "外驱"
        val resId = if (it.type == DewormingType.INTERNAL) R.drawable.ic_deworm_internal else R.drawable.ic_deworm_external
        list.add(RecordItem(it.timestamp, "驱虫", typeStr, resId, WangCaiTheme.DewormTeal, it))
    }
    snackLogs.filter { isSameDay(it.timestamp, date) }.forEach { log ->
        val snack = snacks.find { it.id == log.snackId || (it.name == log.snackName && it.name.isNotBlank()) }
        val snackName = snack?.name?.takeIf { it.isNotBlank() } ?: log.snackName.ifBlank { "未知零食" }
        val unit = snack?.unit ?: ""
        list.add(RecordItem(log.timestamp, "零食 · $snackName", "${log.amount}$unit", resolveSnackIconRes(snackName), WangCaiTheme.SnackApricot, log))
    }
    list.sortByDescending { it.timestamp }
    return list
}

@Composable
fun DayDetailView(viewModel: PetViewModel, date: Calendar) {
    val foodLogs by viewModel.foodLogs.collectAsState()
    val waterLogs by viewModel.waterLogs.collectAsState()
    val weightLogs by viewModel.weightLogs.collectAsState()
    val medLogs by viewModel.medicationLogs.collectAsState()
    val excretionLogs by viewModel.excretionLogs.collectAsState()
    val dewormingLogs by viewModel.dewormingLogs.collectAsState()
    val snacks by viewModel.snacks.collectAsState()
    val snackLogs by viewModel.snackLogs.collectAsState()
    val medications by viewModel.medications.collectAsState()

    val dailyRecords = remember(
        date, foodLogs, waterLogs, weightLogs, medLogs,
        excretionLogs, dewormingLogs, snackLogs, medications, snacks
    ) {
        buildDailyRecordsList(
            date = date,
            foodLogs = foodLogs,
            waterLogs = waterLogs,
            weightLogs = weightLogs,
            medLogs = medLogs,
            excretionLogs = excretionLogs,
            dewormingLogs = dewormingLogs,
            snackLogs = snackLogs,
            medications = medications,
            snacks = snacks
        )
    }

    var expandedKey by remember(date.timeInMillis) { mutableStateOf<String?>(null) }
    var selectedRecord by remember { mutableStateOf<RecordItem?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color.Transparent),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        item(key = "landscape_timeline_header") {
            TimelineDayHeader(date = date, records = dailyRecords)
        }
        if (dailyRecords.isEmpty()) {
            item(key = "landscape_timeline_empty") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(WangCaiTheme.TimelineCardRadius),
                    color = WangCaiTheme.CardWhite,
                    border = BorderStroke(1.dp, WangCaiTheme.HairlineBorder)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.Inbox, null, modifier = Modifier.size(44.dp), tint = WangCaiTheme.InkMuted.copy(alpha = 0.5f))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("当天暂无记录", fontSize = 12.sp, color = WangCaiTheme.InkMuted)
                    }
                }
            }
        } else {
            itemsIndexed(
                items = dailyRecords,
                key = { idx, item -> "${item.timestamp}_${item.title}_$idx" }
            ) { idx, record ->
                val rowKey = "${record.timestamp}_${record.title}_$idx"
                TimelineRecordCard(
                    record = record,
                    index = idx,
                    isLast = idx == dailyRecords.lastIndex,
                    isExpanded = expandedKey == rowKey,
                    onToggleExpand = { expandedKey = if (expandedKey == rowKey) null else rowKey },
                    onEdit = { selectedRecord = record; showEditDialog = true },
                    onDelete = { selectedRecord = record; showDeleteConfirmDialog = true }
                )
            }
        }
    }

    if (showDeleteConfirmDialog && selectedRecord != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("确认删除") },
            text = { Text("确定要删除这条 ${selectedRecord?.title} 记录吗？此操作不可撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    when (val raw = selectedRecord?.rawData) {
                        is ConsumptionLog -> viewModel.deleteConsumption(raw)
                        is WeightLog -> viewModel.deleteWeight(raw)
                        is MedicationLog -> viewModel.deleteMedicationLog(raw)
                        is ExcretionLog -> viewModel.deleteExcretion(raw)
                        is DewormingLog -> viewModel.deleteDewormingLog(raw)
                        is SnackLog -> viewModel.deleteSnackLog(raw)
                    }
                    showDeleteConfirmDialog = false
                    selectedRecord = null
                    expandedKey = null
                }) { Text("确认删除", color = Color.Red, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) { Text("取消", color = Color.Gray) }
            }
        )
    }

    if (showEditDialog && selectedRecord != null) {
        EditRecordDialog(record = selectedRecord!!, onConfirm = { updatedData ->
            when (updatedData) {
                is ConsumptionLog -> viewModel.updateConsumption(updatedData)
                is WeightLog -> viewModel.updateWeightLog(updatedData)
                is MedicationLog -> viewModel.updateMedicationLog(updatedData)
                is ExcretionLog -> viewModel.updateExcretion(updatedData)
                is DewormingLog -> viewModel.updateDewormingLog(updatedData)
                is SnackLog -> viewModel.updateSnackLog(updatedData)
            }
            showEditDialog = false; selectedRecord = null
        }, onDismiss = { showEditDialog = false; selectedRecord = null })
    }
}

@Composable
fun RecordRow(record: RecordItem, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable { onClick() }
            .padding(vertical = 2.dp, horizontal = 4.dp), // 进一步缩小纵向间距
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.width(38.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = SimpleDateFormat("MM/dd", Locale.CHINA).format(Date(record.timestamp)), 
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp, 
                color = Color.LightGray
            )
            Text(
                text = SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(record.timestamp)), 
                style = MaterialTheme.typography.bodySmall,
                fontSize = 11.sp, 
                color = Color.Gray
            )
        }
        Spacer(modifier = Modifier.width(6.dp)) 
        Box(
            modifier = Modifier
                .size(28.dp) // 缩小背景圆圈
                .clip(CircleShape)
                .background(record.color.copy(alpha = 0.2f)), 
            contentAlignment = Alignment.Center
        ) {
            Image(painterResource(record.resId), null, modifier = Modifier.size(16.dp), contentScale = ContentScale.Fit) // 缩小图标
        }
        Spacer(modifier = Modifier.width(10.dp)) 
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = record.title, 
                style = MaterialTheme.typography.bodyMedium, // 降低字号等级
                fontSize = 13.sp, // 显式设置
                fontWeight = FontWeight.Medium,
                color = Color.DarkGray
            )
            if (!record.subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = record.subtitle, 
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 10.sp,
                    color = Color.Gray,
                    lineHeight = 13.sp
                )
            }
        }
        Text(
            text = record.value, 
            style = MaterialTheme.typography.bodyMedium, 
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold, 
            color = record.color
        )
        Icon(Icons.Default.ChevronRight, null, tint = Color.LightGray, modifier = Modifier.size(12.dp)) // 缩小箭头
    }
}

@Composable
fun DateTimePickerButton(
    currentDateTime: Calendar,
    onDateTimeSelected: (Calendar) -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }
    
    val isToday = isSameDay(currentDateTime, Calendar.getInstance())
    val displayText = SimpleDateFormat("MM/dd HH:mm", Locale.CHINA).format(currentDateTime.time)

    // 优雅样式: 今天高亮显示 (深绿色调)，非今天显示普通样式 (灰色调)
    OutlinedButton(
        onClick = { showPicker = true },
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (isToday) DeepGreen.copy(alpha = 0.1f) else Color.Transparent,
            contentColor = if (isToday) DeepGreen else Color.Gray
        ),
        border = BorderStroke(1.dp, if (isToday) DeepGreen.copy(alpha = 0.3f) else Color.LightGray.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(8.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
        modifier = Modifier.height(30.dp)
    ) {
        Icon(Icons.Default.Schedule, null, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = displayText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }

    if (showPicker) {
        WheelDateTimePickerDialog(
            initialDateTime = currentDateTime,
            onConfirm = { 
                onDateTimeSelected(it)
                showPicker = false 
            },
            onDismiss = { showPicker = false }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun <T> WheelPicker(
    items: List<T>,
    initialIndex: Int,
    onItemSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    label: (T) -> String = { it.toString() }
) {
    val itemHeight = 35.dp
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val snapFlingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    
    // 使用 derivedStateOf 实时计算中心项索引
    val centerIndex by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visibleItems = layoutInfo.visibleItemsInfo
            if (visibleItems.isEmpty()) initialIndex
            else {
                val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
                visibleItems.minByOrNull { 
                    Math.abs((it.offset + it.size / 2) - viewportCenter) 
                }?.index ?: initialIndex
            }
        }
    }

    // 只有当索引真正变化且不再滚动时才回调，避免初始化时的冲突
    LaunchedEffect(centerIndex, listState.isScrollInProgress) {
        if (!listState.isScrollInProgress && centerIndex in items.indices) {
            onItemSelected(items[centerIndex])
        }
    }

    Box(modifier = modifier.height(itemHeight * 3), contentAlignment = Alignment.Center) {
        // 选中区域高亮
        Surface(
            modifier = Modifier.fillMaxWidth().height(itemHeight),
            color = DeepGreen.copy(alpha = 0.05f),
            shape = RoundedCornerShape(4.dp)
        ) {}
        
        LazyColumn(
            state = listState,
            flingBehavior = snapFlingBehavior,
            contentPadding = PaddingValues(vertical = itemHeight),
            modifier = Modifier.fillMaxSize()
        ) {
            items(items.size) { index ->
                Box(
                    modifier = Modifier.fillMaxWidth().height(itemHeight),
                    contentAlignment = Alignment.Center
                ) {
                    val isSelected by remember { derivedStateOf { centerIndex == index } }
                    Text(
                        text = label(items[index]),
                        fontSize = if (isSelected) 15.sp else 13.sp,
                        color = if (isSelected) DeepGreen else Color.Gray.copy(alpha = 0.6f),
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
fun WheelDateTimePickerDialog(
    initialDateTime: Calendar,
    onConfirm: (Calendar) -> Unit,
    onDismiss: () -> Unit
) {
    // 生成最近30天和未来7天
    val dates = remember {
        val list = mutableListOf<Calendar>()
        val start = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -30) }
        repeat(38) {
            list.add(start.clone() as Calendar)
            start.add(Calendar.DAY_OF_YEAR, 1)
        }
        list
    }
    
    val hours = (0..23).toList()
    val minutes = (0..59).toList()
    
    var selectedDate by remember { mutableStateOf(dates.find { isSameDay(it, initialDateTime) } ?: dates[30]) }
    var selectedHour by remember { mutableIntStateOf(initialDateTime.get(Calendar.HOUR_OF_DAY)) }
    var selectedMinute by remember { mutableIntStateOf(initialDateTime.get(Calendar.MINUTE)) }
    
    // 新增：用于强制刷新滚轮位置的 key
    var pickerKey by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择记录时间", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = DeepGreen) },
        text = {
            key(pickerKey) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(120.dp), 
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WheelPicker(
                        items = dates,
                        initialIndex = dates.indexOfFirst { isSameDay(it, selectedDate) }.coerceAtLeast(0),
                        onItemSelected = { selectedDate = it },
                        modifier = Modifier.weight(2.5f),
                        label = { cal ->
                            val today = Calendar.getInstance()
                            val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
                            when {
                                isSameDay(cal, today) -> "今天"
                                isSameDay(cal, yesterday) -> "昨天"
                                else -> SimpleDateFormat("MM月dd日", Locale.CHINA).format(cal.time)
                            }
                        }
                    )
                    WheelPicker(
                        items = hours,
                        initialIndex = hours.indexOf(selectedHour).coerceAtLeast(0),
                        onItemSelected = { selectedHour = it },
                        modifier = Modifier.weight(1f),
                        label = { "%02d".format(it) }
                    )
                    Text(":", fontWeight = FontWeight.Bold, color = DeepGreen)
                    WheelPicker(
                        items = minutes,
                        initialIndex = minutes.indexOf(selectedMinute).coerceAtLeast(0),
                        onItemSelected = { selectedMinute = it },
                        modifier = Modifier.weight(1f),
                        label = { "%02d".format(it) }
                    )
                }
            }
        },
        confirmButton = {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = {
                    val now = Calendar.getInstance()
                    selectedDate = dates.find { isSameDay(it, now) } ?: dates[30]
                    selectedHour = now.get(Calendar.HOUR_OF_DAY)
                    selectedMinute = now.get(Calendar.MINUTE)
                    pickerKey++ // 触发 key 变化，让滚轮重置到“此刻”
                }) { Text("此刻", color = DeepGreen) }
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    val result = (selectedDate.clone() as Calendar).apply {
                        set(Calendar.HOUR_OF_DAY, selectedHour)
                        set(Calendar.MINUTE, selectedMinute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    onConfirm(result)
                }) { Text("确定", color = DeepGreen) }
            }
        }
    )
}

@Composable
fun WheelDatePickerDialog(
    initialDate: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val initialCal = Calendar.getInstance()
    if (initialDate.isNotBlank()) {
        try {
            val parts = initialDate.split("-")
            initialCal.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
        } catch (_: Exception) {}
    }

    val currentYear = Calendar.getInstance().get(Calendar.YEAR)
    val years = (2000..currentYear).toList()
    val months = (1..12).toList()
    
    var selectedYear by remember { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var selectedMonth by remember { mutableIntStateOf(initialCal.get(Calendar.MONTH) + 1) }
    
    // 动态计算该月天数
    val days by remember(selectedYear, selectedMonth) {
        derivedStateOf {
            val cal = Calendar.getInstance()
            cal.set(selectedYear, selectedMonth - 1, 1)
            val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            (1..maxDay).toList()
        }
    }
    var selectedDay by remember { mutableIntStateOf(initialCal.get(Calendar.DAY_OF_MONTH).coerceAtMost(days.last())) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择生日", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = DeepGreen) },
        text = {
            Row(
                modifier = Modifier.fillMaxWidth().height(120.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WheelPicker(
                    items = years,
                    initialIndex = years.indexOf(selectedYear).coerceAtLeast(0),
                    onItemSelected = { selectedYear = it },
                    modifier = Modifier.weight(1.5f),
                    label = { "${it}年" }
                )
                WheelPicker(
                    items = months,
                    initialIndex = months.indexOf(selectedMonth).coerceAtLeast(0),
                    onItemSelected = { selectedMonth = it },
                    modifier = Modifier.weight(1f),
                    label = { "${it}月" }
                )
                WheelPicker(
                    items = days,
                    initialIndex = days.indexOf(selectedDay.coerceAtMost(days.last())).coerceAtLeast(0),
                    onItemSelected = { selectedDay = it },
                    modifier = Modifier.weight(1f),
                    label = { "${it}日" }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm("%04d-%02d-%02d".format(selectedYear, selectedMonth, selectedDay))
            }) { Text("确定", color = DeepGreen) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun EditRecordDialog(record: RecordItem, onConfirm: (Any) -> Unit, onDismiss: () -> Unit) {
    val raw = record.rawData
    val isNumericRecord = raw !is ExcretionLog && raw !is DewormingLog
    var valueInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf(if (raw is WeightLog) raw.note ?: "" else "") }
    var excretionType by remember { mutableStateOf(if (raw is ExcretionLog) raw.type else ExcretionType.POOP) }
    var excretionShape by remember { mutableStateOf(if (raw is ExcretionLog) raw.shape ?: "正常" else "正常") }
    var dewormingType by remember { mutableStateOf(if (raw is DewormingLog) raw.type else DewormingType.INTERNAL) }
    var selectedDateTime by remember { mutableStateOf(Calendar.getInstance().apply { timeInMillis = record.timestamp }) }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    var showNumericKeyboard by remember { mutableStateOf(isNumericRecord) }
    var isFirstInput by remember { mutableStateOf(true) }

    LaunchedEffect(raw) {
        valueInput = when(raw) {
            is ConsumptionLog -> raw.amount.toString()
            is WeightLog -> raw.weight.toString()
            is MedicationLog -> raw.dosage.toString()
            is SnackLog -> raw.amount.toString()
            else -> ""
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = if (isLandscape) Alignment.Center else Alignment.TopCenter
        ) {
            val dialogContent: @Composable () -> Unit = {
                Surface(
                    modifier = if (isLandscape) {
                        Modifier
                            .widthIn(min = 320.dp, max = 400.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                    } else {
                        Modifier
                            .padding(top = 48.dp)
                            .padding(horizontal = 24.dp)
                            .widthIn(max = 380.dp)
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                    },
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                            .fillMaxWidth()
                    ) {
                        Text("修改记录", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DeepGreen)
                        Spacer(modifier = Modifier.height(10.dp))

                        if (raw is ExcretionLog) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = excretionType == ExcretionType.POOP, onClick = { excretionType = ExcretionType.POOP })
                                    Text("拉屎")
                                    Spacer(modifier = Modifier.width(16.dp))
                                    RadioButton(selected = excretionType == ExcretionType.PEE, onClick = { excretionType = ExcretionType.PEE })
                                    Text("撒尿")
                                }
                                val shapes = if (excretionType == ExcretionType.POOP) listOf("正常", "软便", "稀便") else listOf("正常", "尿多", "尿少")
                                Text("状态:", style = MaterialTheme.typography.labelMedium)
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                    shapes.forEach { s ->
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { excretionShape = s }) {
                                            RadioButton(selected = excretionShape == s, onClick = { excretionShape = s })
                                            Text(s, fontSize = 14.sp)
                                        }
                                    }
                                }
                            }
                        } else if (raw is DewormingLog) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("驱虫类型:", style = MaterialTheme.typography.labelMedium)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = dewormingType == DewormingType.INTERNAL, onClick = { dewormingType = DewormingType.INTERNAL })
                                    Text("内驱")
                                    Spacer(modifier = Modifier.width(16.dp))
                                    RadioButton(selected = dewormingType == DewormingType.EXTERNAL, onClick = { dewormingType = DewormingType.EXTERNAL })
                                    Text("外驱")
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                NumericInputField(
                                    value = valueInput,
                                    label = { Text("数值") },
                                    isActive = showNumericKeyboard,
                                    onClick = {
                                        showNumericKeyboard = true
                                        isFirstInput = true
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (raw is WeightLog) {
                                    SelectAllOutlinedTextField(
                                        value = noteInput,
                                        onValueChange = { noteInput = it },
                                        label = { Text("备注") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onFocusChanged { if (it.isFocused) showNumericKeyboard = false }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            DateTimePickerButton(selectedDateTime) { selectedDateTime = it }
                            Spacer(modifier = Modifier.weight(1f))
                            TextButton(onClick = onDismiss) { Text("取消", color = Color.Gray) }
                            Spacer(modifier = Modifier.width(4.dp))
                            TextButton(onClick = {
                                val newVal = valueInput.toFloatOrNull() ?: 0f
                                val newTs = selectedDateTime.timeInMillis
                                val updated: Any? = when(raw) {
                                    is ConsumptionLog -> raw.copy(amount = newVal, timestamp = newTs, recordTime = newTs.toDbTime())
                                    is WeightLog -> raw.copy(weight = newVal, note = noteInput.ifBlank { null }, timestamp = newTs, recordTime = newTs.toDbTime())
                                    is MedicationLog -> raw.copy(dosage = newVal, timestamp = newTs, recordTime = newTs.toDbTime())
                                    is ExcretionLog -> raw.copy(type = excretionType, shape = excretionShape, timestamp = newTs, recordTime = newTs.toDbTime())
                                    is DewormingLog -> raw.copy(type = dewormingType, timestamp = newTs, recordTime = newTs.toDbTime())
                                    is SnackLog -> raw.copy(amount = newVal, timestamp = newTs, recordTime = newTs.toDbTime())
                                    else -> null
                                }
                                updated?.let { onConfirm(it) }
                            }) { Text("保存", color = DeepGreen) }
                        }
                    }
                }
            }

            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dialogContent()
                    if (isNumericRecord && showNumericKeyboard) {
                        Spacer(modifier = Modifier.width(16.dp))
                        CustomNumericKeyboard(
                            onKeyPress = { key ->
                                valueInput = handleNumericInput(valueInput, key, isFirstInput)
                                isFirstInput = false
                            },
                            onCollapse = { showNumericKeyboard = false },
                            isLandscape = true,
                            modifier = Modifier.widthIn(min = 240.dp, max = 280.dp)
                        )
                    }
                }
            } else {
                dialogContent()
                if (isNumericRecord && showNumericKeyboard) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 12.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        CustomNumericKeyboard(
                            onKeyPress = { key ->
                                valueInput = handleNumericInput(valueInput, key, isFirstInput)
                                isFirstInput = false
                            },
                            onCollapse = { showNumericKeyboard = false },
                            isLandscape = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ConsumptionDialog(
    title: String,
    bowl: Bowl?,
    onConfirm: (Float, Boolean, Calendar) -> Unit,
    onUpdateTare: (Float) -> Unit,
    onDismiss: () -> Unit,
    logs: List<ConsumptionLog> = emptyList(),
    lastGrossWeight: Float = 0f,
    lastRecordTime: Long? = null,
    initialDate: Calendar
) {
    var grossInput by remember { mutableStateOf("") }
    var showTareEdit by remember { mutableStateOf(false) }
    var mode by remember { mutableIntStateOf(0) } 
    var selectedDateTime by remember { mutableStateOf(initialDate.clone() as Calendar) }
    var isManualTime by remember { mutableStateOf(false) }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    var showKeyboard by remember { mutableStateOf(true) }
    var isFirstInput by remember { mutableStateOf(true) }

    LaunchedEffect(initialDate) {
        if (!isManualTime) {
            selectedDateTime = initialDate.clone() as Calendar
        }
    }

    val currentTare = bowl?.tareWeight ?: 0f
    var errorText by remember { mutableStateOf<String?>(null) }
    
    // 优先基于 selectedDateTime 计算对应的最近历史基准记录
    val relevantLog = remember(selectedDateTime, logs) {
        if (logs.isNotEmpty()) {
            logs.filter { it.timestamp <= selectedDateTime.timeInMillis }
                .maxByOrNull { it.timestamp } ?: logs.firstOrNull()
        } else null
    }
    val baselineGross = remember(relevantLog, lastGrossWeight, currentTare) {
        if (relevantLog != null) {
            if (relevantLog.grossWeight > 0f) relevantLog.grossWeight else currentTare
        } else {
            if (lastGrossWeight > 0f) lastGrossWeight else currentTare
        }
    }
    val baselineTime = remember(relevantLog, lastRecordTime) {
        relevantLog?.timestamp ?: lastRecordTime
    }

    val diffAmount = remember(grossInput, mode, baselineGross, currentTare) {
        val input = grossInput.toFloatOrNull() ?: return@remember null
        if (mode == 1) {
            input - currentTare
        } else {
            input - baselineGross
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = if (isLandscape) Alignment.Center else Alignment.TopCenter
        ) {
            val dialogContent: @Composable () -> Unit = {
                Surface(
                    modifier = if (isLandscape) {
                        Modifier
                            .widthIn(min = 320.dp, max = 380.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                    } else {
                        Modifier
                            .padding(top = 48.dp)
                            .padding(horizontal = 24.dp)
                            .widthIn(max = 380.dp)
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                    },
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = if (isLandscape) 12.dp else 16.dp)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(if (isLandscape) 8.dp else 10.dp)
                    ) {
                        Column {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(title, color = DeepGreen, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { showTareEdit = true }) {
                                    Icon(Icons.Default.Kitchen, null, modifier = Modifier.size(14.dp), tint = Color.Gray)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(text = if (currentTare == 0f) "碗重:未设置" else "碗重:${currentTare}g", fontSize = 12.sp, color = if (currentTare == 0f) Color.Red else Color.Gray)
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                val lastTimeStr = remember(baselineTime) {
                                    if (baselineTime != null && baselineTime > 0) {
                                        SimpleDateFormat("MM/dd HH:mm", Locale.CHINA).format(Date(baselineTime))
                                    } else null
                                }
                                val grossStr = if (baselineGross % 1 == 0f) "${baselineGross.toInt()}" else "%.1f".format(baselineGross)
                                val baselineText = if (mode == 1) {
                                    "基准: 碗重(${currentTare}g)"
                                } else {
                                    if (lastTimeStr != null) {
                                        "基准: 上次总重(${grossStr}g $lastTimeStr)"
                                    } else {
                                        "基准: 上次总重(${grossStr}g)"
                                    }
                                }
                                Text(text = baselineText, fontSize = 11.sp, color = Color.Gray)
                                if (diffAmount != null && diffAmount != 0f) {
                                    Text(
                                        text = if (diffAmount > 0) "增加: +${"%.1f".format(diffAmount)}g" else "减少: ${"%.1f".format(diffAmount)}g",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (diffAmount > 0) Color(0xFF4CAF50) else Color(0xFFF44336)
                                    )
                                }
                            }
                        }

                        NumericInputField(
                            value = grossInput,
                            label = { Text("当前总重 (碗+内容)") },
                            placeholder = { Text("请输入电子秤数值") },
                            isError = errorText != null,
                            supportingText = { errorText?.let { Text(it, color = Color.Red) } },
                            isActive = showKeyboard,
                            onClick = {
                                showKeyboard = true
                                isFirstInput = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = mode == 0, onClick = { mode = 0 }, colors = RadioButtonDefaults.colors(selectedColor = DeepGreen))
                            Text("未空记录", modifier = Modifier.clickable { mode = 0 }, fontSize = if (isLandscape) 13.sp else 14.sp)
                            Spacer(modifier = Modifier.width(if (isLandscape) 10.dp else 16.dp))
                            RadioButton(selected = mode == 1, onClick = { mode = 1 }, colors = RadioButtonDefaults.colors(selectedColor = DeepGreen))
                            Text("空碗记录", modifier = Modifier.clickable { mode = 1 }, fontSize = if (isLandscape) 13.sp else 14.sp)
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            DateTimePickerButton(selectedDateTime) {
                                selectedDateTime = it
                                isManualTime = true
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            TextButton(onClick = onDismiss) { Text("取消", color = Color.Gray) }
                            Spacer(modifier = Modifier.width(4.dp))
                            TextButton(onClick = {
                                val g = grossInput.toFloatOrNull() ?: 0f;
                                if (g < currentTare) errorText = "重量不能小于碗重 (${currentTare}g)"
                                else { onConfirm(g, mode == 1, selectedDateTime); onDismiss() }
                            }) { Text("确定", color = DeepGreen) }
                        }
                    }
                }
            }

            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dialogContent()
                    if (showKeyboard) {
                        Spacer(modifier = Modifier.width(16.dp))
                        CustomNumericKeyboard(
                            onKeyPress = { key ->
                                grossInput = handleNumericInput(grossInput, key, isFirstInput)
                                isFirstInput = false
                                errorText = null
                            },
                            onCollapse = { showKeyboard = false },
                            isLandscape = true,
                            modifier = Modifier.widthIn(min = 240.dp, max = 280.dp)
                        )
                    }
                }
            } else {
                dialogContent()
                if (showKeyboard) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 12.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        CustomNumericKeyboard(
                            onKeyPress = { key ->
                                grossInput = handleNumericInput(grossInput, key, isFirstInput)
                                isFirstInput = false
                                errorText = null
                            },
                            onCollapse = { showKeyboard = false },
                            isLandscape = false
                        )
                    }
                }
            }
        }
    }

    if (showTareEdit) {
        var newTare by remember { mutableStateOf(currentTare.toString()) }
        var isFirstTareInput by remember { mutableStateOf(true) }
        var showTareKeyboard by remember { mutableStateOf(true) }

        Dialog(
            onDismissRequest = { showTareEdit = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { showTareEdit = false }
                    ),
                contentAlignment = if (isLandscape) Alignment.Center else Alignment.TopCenter
            ) {
                val tareContent: @Composable () -> Unit = {
                    Surface(
                        modifier = if (isLandscape) {
                            Modifier
                                .widthIn(min = 280.dp, max = 340.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {}
                                )
                        } else {
                            Modifier
                                .padding(top = 64.dp)
                                .padding(horizontal = 24.dp)
                                .widthIn(max = 360.dp)
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {}
                                )
                        },
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 6.dp,
                        shadowElevation = 8.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("设置碗重", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DeepGreen)
                            NumericInputField(
                                value = newTare,
                                label = { Text("皮重 (g)") },
                                isActive = showTareKeyboard,
                                onClick = { showTareKeyboard = true; isFirstTareInput = true },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { showTareEdit = false }) { Text("取消", color = Color.Gray) }
                                Spacer(modifier = Modifier.width(8.dp))
                                TextButton(onClick = {
                                    newTare.toFloatOrNull()?.let { onUpdateTare(it) }
                                    showTareEdit = false
                                }) {
                                    Text("保存", color = DeepGreen)
                                }
                            }
                        }
                    }
                }

                if (isLandscape) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tareContent()
                        if (showTareKeyboard) {
                            Spacer(modifier = Modifier.width(16.dp))
                            CustomNumericKeyboard(
                                onKeyPress = { key ->
                                    newTare = handleNumericInput(newTare, key, isFirstTareInput)
                                    isFirstTareInput = false
                                },
                                onCollapse = { showTareKeyboard = false },
                                isLandscape = true,
                                modifier = Modifier.widthIn(min = 240.dp, max = 280.dp)
                            )
                        }
                    }
                } else {
                    tareContent()
                    if (showTareKeyboard) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 12.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            CustomNumericKeyboard(
                                onKeyPress = { key ->
                                    newTare = handleNumericInput(newTare, key, isFirstTareInput)
                                    isFirstTareInput = false
                                },
                                onCollapse = { showTareKeyboard = false },
                                isLandscape = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicationLogDialog(meds: List<Medication>, onConfirm: (String, Float, Calendar) -> Unit, onAddMedType: () -> Unit, onDismiss: () -> Unit, initialDate: Calendar) {
    var selectedId by remember { mutableStateOf(meds.firstOrNull()?.id ?: "") }
    var dose by remember { mutableStateOf("") }
    var selectedDateTime by remember { mutableStateOf(initialDate.clone() as Calendar) }
    var isManualTime by remember { mutableStateOf(false) }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    var showKeyboard by remember { mutableStateOf(meds.isNotEmpty()) }
    var isFirstInput by remember { mutableStateOf(true) }

    LaunchedEffect(initialDate) {
        if (!isManualTime) selectedDateTime = initialDate.clone() as Calendar
    }

    LaunchedEffect(meds) {
        if (selectedId.isEmpty() || meds.none { it.id == selectedId }) {
            selectedId = meds.firstOrNull()?.id ?: ""
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = if (isLandscape) Alignment.Center else Alignment.TopCenter
        ) {
            val dialogContent: @Composable () -> Unit = {
                Surface(
                    modifier = if (isLandscape) {
                        Modifier
                            .widthIn(min = 320.dp, max = 380.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                    } else {
                        Modifier
                            .padding(top = 48.dp)
                            .padding(horizontal = 24.dp)
                            .widthIn(max = 380.dp)
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                    },
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = if (isLandscape) 12.dp else 16.dp)
                            .fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "记录用药",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = DeepGreen
                            )
                            IconButton(
                                onClick = onAddMedType,
                                modifier = Modifier.size(if (isLandscape) 32.dp else 36.dp)
                            ) {
                                Icon(Icons.Default.AddCircle, contentDescription = "添加", tint = DeepGreen)
                            }
                        }

                        Spacer(modifier = Modifier.height(if (isLandscape) 6.dp else 10.dp))

                        if (meds.isEmpty()) {
                            Text(
                                text = "暂无药品，请点击右上角添加",
                                color = Color.Red,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = if (isLandscape) 110.dp else 190.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                meds.forEach { med ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(if (isLandscape) 34.dp else 38.dp)
                                            .clickable { selectedId = med.id }
                                    ) {
                                        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                                            RadioButton(
                                                selected = selectedId == med.id,
                                                onClick = { selectedId = med.id },
                                                colors = RadioButtonDefaults.colors(selectedColor = DeepGreen),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "${med.name} (${med.unit})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(if (isLandscape) 8.dp else 12.dp))

                            NumericInputField(
                                value = dose,
                                label = { Text("剂量") },
                                isActive = showKeyboard,
                                onClick = {
                                    showKeyboard = true
                                    isFirstInput = true
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(modifier = Modifier.height(if (isLandscape) 8.dp else 14.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            DateTimePickerButton(selectedDateTime) {
                                selectedDateTime = it
                                isManualTime = true
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            TextButton(onClick = onDismiss) {
                                Text("取消", color = Color.Gray)
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            TextButton(
                                enabled = meds.isNotEmpty(),
                                onClick = {
                                    dose.toFloatOrNull()?.let { onConfirm(selectedId, it, selectedDateTime) }
                                    onDismiss()
                                }
                            ) {
                                Text("确定", color = DeepGreen)
                            }
                        }
                    }
                }
            }

            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dialogContent()
                    if (meds.isNotEmpty() && showKeyboard) {
                        Spacer(modifier = Modifier.width(16.dp))
                        CustomNumericKeyboard(
                            onKeyPress = { key ->
                                dose = handleNumericInput(dose, key, isFirstInput)
                                isFirstInput = false
                            },
                            onCollapse = { showKeyboard = false },
                            isLandscape = true,
                            modifier = Modifier.widthIn(min = 240.dp, max = 280.dp)
                        )
                    }
                }
            } else {
                dialogContent()
                if (meds.isNotEmpty() && showKeyboard) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 12.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        CustomNumericKeyboard(
                            onKeyPress = { key ->
                                dose = handleNumericInput(dose, key, isFirstInput)
                                isFirstInput = false
                            },
                            onCollapse = { showKeyboard = false },
                            isLandscape = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AddMedTypeDialog(onConfirm: (String, String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("粒") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("新增药品种类") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { SelectAllOutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("名称") }); SelectAllOutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("单位") }) } }, confirmButton = { TextButton(onClick = { onConfirm(name, unit); onDismiss() }) { Text("添加", color = DeepGreen) } })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SnackLogDialog(snacks: List<Snack>, onConfirm: (String, Float, Calendar) -> Unit, onAddSnackType: () -> Unit, onDismiss: () -> Unit, initialDate: Calendar) {
    var selectedId by remember { mutableStateOf(snacks.firstOrNull()?.id ?: "") }
    var amount by remember { mutableStateOf("") }
    var selectedDateTime by remember { mutableStateOf(initialDate.clone() as Calendar) }
    var isManualTime by remember { mutableStateOf(false) }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    var showKeyboard by remember { mutableStateOf(snacks.isNotEmpty()) }
    var isFirstInput by remember { mutableStateOf(true) }

    LaunchedEffect(initialDate) {
        if (!isManualTime) selectedDateTime = initialDate.clone() as Calendar
    }

    LaunchedEffect(snacks) {
        if (selectedId.isEmpty() || snacks.none { it.id == selectedId }) {
            selectedId = snacks.firstOrNull()?.id ?: ""
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = if (isLandscape) Alignment.Center else Alignment.TopCenter
        ) {
            val dialogContent: @Composable () -> Unit = {
                Surface(
                    modifier = if (isLandscape) {
                        Modifier
                            .widthIn(min = 320.dp, max = 380.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                    } else {
                        Modifier
                            .padding(top = 48.dp)
                            .padding(horizontal = 24.dp)
                            .widthIn(max = 380.dp)
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                    },
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = if (isLandscape) 12.dp else 16.dp)
                            .fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "啥好吃的?",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = DeepGreen
                            )
                            IconButton(
                                onClick = onAddSnackType,
                                modifier = Modifier.size(if (isLandscape) 32.dp else 36.dp)
                            ) {
                                Icon(Icons.Default.AddCircle, contentDescription = "添加", tint = DeepGreen)
                            }
                        }

                        Spacer(modifier = Modifier.height(if (isLandscape) 6.dp else 10.dp))

                        if (snacks.isEmpty()) {
                            Text(
                                text = "暂无零食，请点击右上角添加",
                                color = Color.Red,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = if (isLandscape) 110.dp else 190.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                snacks.forEach { snack ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(if (isLandscape) 34.dp else 38.dp)
                                            .clickable { selectedId = snack.id }
                                    ) {
                                        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                                            RadioButton(
                                                selected = selectedId == snack.id,
                                                onClick = { selectedId = snack.id },
                                                colors = RadioButtonDefaults.colors(selectedColor = DeepGreen),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "${snack.name} (${snack.unit})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(if (isLandscape) 8.dp else 12.dp))

                            NumericInputField(
                                value = amount,
                                label = { Text("份量") },
                                isActive = showKeyboard,
                                onClick = {
                                    showKeyboard = true
                                    isFirstInput = true
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(modifier = Modifier.height(if (isLandscape) 8.dp else 14.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            DateTimePickerButton(selectedDateTime) {
                                selectedDateTime = it
                                isManualTime = true
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            TextButton(onClick = onDismiss) {
                                Text("取消", color = Color.Gray)
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            TextButton(
                                enabled = snacks.isNotEmpty(),
                                onClick = {
                                    amount.toFloatOrNull()?.let { onConfirm(selectedId, it, selectedDateTime) }
                                    onDismiss()
                                }
                            ) {
                                Text("确定", color = DeepGreen)
                            }
                        }
                    }
                }
            }

            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dialogContent()
                    if (snacks.isNotEmpty() && showKeyboard) {
                        Spacer(modifier = Modifier.width(16.dp))
                        CustomNumericKeyboard(
                            onKeyPress = { key ->
                                amount = handleNumericInput(amount, key, isFirstInput)
                                isFirstInput = false
                            },
                            onCollapse = { showKeyboard = false },
                            isLandscape = true,
                            modifier = Modifier.widthIn(min = 240.dp, max = 280.dp)
                        )
                    }
                }
            } else {
                dialogContent()
                if (snacks.isNotEmpty() && showKeyboard) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 12.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        CustomNumericKeyboard(
                            onKeyPress = { key ->
                                amount = handleNumericInput(amount, key, isFirstInput)
                                isFirstInput = false
                            },
                            onCollapse = { showKeyboard = false },
                            isLandscape = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AddSnackTypeDialog(onConfirm: (String, String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("g") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("新增零食种类") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { SelectAllOutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("名称") }); SelectAllOutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("单位") }) } }, confirmButton = { TextButton(onClick = { onConfirm(name, unit); onDismiss() }) { Text("添加", color = DeepGreen) } })
}

@Composable
fun UpdateWeightDialog(title: String, label: String, onConfirm: (Float, String?, Calendar) -> Unit, onDismiss: () -> Unit, initialDate: Calendar) {
    var input by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var selectedDateTime by remember { mutableStateOf(initialDate.clone() as Calendar) }
    var isManualTime by remember { mutableStateOf(false) }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    var showKeyboard by remember { mutableStateOf(true) }
    var isFirstInput by remember { mutableStateOf(true) }

    LaunchedEffect(initialDate) {
        if (!isManualTime) selectedDateTime = initialDate.clone() as Calendar
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = if (isLandscape) Alignment.Center else Alignment.TopCenter
        ) {
            val dialogContent: @Composable () -> Unit = {
                Surface(
                    modifier = if (isLandscape) {
                        Modifier
                            .widthIn(min = 320.dp, max = 380.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                    } else {
                        Modifier
                            .padding(top = 48.dp)
                            .padding(horizontal = 24.dp)
                            .widthIn(max = 380.dp)
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                    },
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = if (isLandscape) 12.dp else 16.dp)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(if (isLandscape) 8.dp else 10.dp)
                    ) {
                        Text(title, color = MediumGreen, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)

                        NumericInputField(
                            value = input,
                            label = { Text(label) },
                            isActive = showKeyboard,
                            onClick = {
                                showKeyboard = true
                                isFirstInput = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        SelectAllOutlinedTextField(
                            value = note,
                            onValueChange = { note = it },
                            label = { Text("备注 (可选)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { if (it.isFocused) showKeyboard = false }
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            DateTimePickerButton(selectedDateTime) {
                                selectedDateTime = it
                                isManualTime = true
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            TextButton(onClick = onDismiss) { Text("取消", color = Color.Gray) }
                            Spacer(modifier = Modifier.width(4.dp))
                            TextButton(onClick = {
                                input.toFloatOrNull()?.let { onConfirm(it, note.ifBlank { null }, selectedDateTime) }
                                onDismiss()
                            }) { Text("确定", color = MediumGreen) }
                        }
                    }
                }
            }

            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dialogContent()
                    if (showKeyboard) {
                        Spacer(modifier = Modifier.width(16.dp))
                        CustomNumericKeyboard(
                            onKeyPress = { key ->
                                input = handleNumericInput(input, key, isFirstInput)
                                isFirstInput = false
                            },
                            onCollapse = { showKeyboard = false },
                            isLandscape = true,
                            modifier = Modifier.widthIn(min = 240.dp, max = 280.dp)
                        )
                    }
                }
            } else {
                dialogContent()
                if (showKeyboard) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 12.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        CustomNumericKeyboard(
                            onKeyPress = { key ->
                                input = handleNumericInput(input, key, isFirstInput)
                                isFirstInput = false
                            },
                            onCollapse = { showKeyboard = false },
                            isLandscape = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FabMenuItem(label: String, painter: Painter, isLandscape: Boolean = false, onClick: () -> Unit) {
    if (isLandscape) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onClick() }) {
            FloatingActionButton(onClick = onClick, modifier = Modifier.size(40.dp), containerColor = Color.White, contentColor = DeepGreen) { Image(painter, null, modifier = Modifier.size(20.dp), contentScale = ContentScale.Fit) }
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = Color.Gray, fontSize = 9.sp)
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onClick() }) {
            Surface(shape = MaterialTheme.shapes.small, color = Color.White, shadowElevation = 2.dp, modifier = Modifier.padding(end = 8.dp)) { Text(text = label, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.bodyMedium, color = Color.DarkGray) }
            FloatingActionButton(onClick = onClick, modifier = Modifier.size(48.dp), containerColor = Color.White, contentColor = DeepGreen) { Image(painter, null, modifier = Modifier.size(24.dp), contentScale = ContentScale.Fit) }
        }
    }
}

@Composable
fun PetProfileDialog(
    profile: PetProfile?, 
    onConfirm: (String, String?, String?, String?) -> Unit, 
    onDismiss: () -> Unit
) {
    var nickname by remember { mutableStateOf(profile?.nickname ?: "咪咪") }
    var breed by remember { mutableStateOf(profile?.breed ?: "") }
    var birthday by remember { mutableStateOf(profile?.birthday ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss, 
        title = { Text("宠物档案", color = DeepGreen, fontWeight = FontWeight.Bold) }, 
        text = { 
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp), 
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.verticalScroll(rememberScrollState()) // 允许横屏下滚动
            ) { 
                // 名字和品种在同一行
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
                
                // 生日选择框 (点击触发滚动选择)
                Box(modifier = Modifier.fillMaxWidth().clickable { showDatePicker = true }) {
                    OutlinedTextField(
                        value = birthday, 
                        onValueChange = { }, 
                        label = { Text("生日") }, 
                        placeholder = { Text("选择生日") }, 
                        modifier = Modifier.fillMaxWidth(),
                        enabled = false, // 禁用手动输入
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledTextColor = MaterialTheme.colorScheme.onSurface,
                            disabledBorderColor = MaterialTheme.colorScheme.outline,
                            disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            disabledPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            } 
        }, 
        confirmButton = { 
            Button(
                onClick = { onConfirm(nickname, breed.ifBlank { null }, birthday.ifBlank { null }, profile?.avatarPath) }, 
                colors = ButtonDefaults.buttonColors(containerColor = DeepGreen)
            ) { 
                Text("保存并同步") 
            } 
        }, 
        dismissButton = { 
            TextButton(onClick = onDismiss) { Text("取消") } 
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

@Composable
fun DewormingLogDialog(onConfirm: (DewormingType, Calendar) -> Unit, onDismiss: () -> Unit, initialDate: Calendar) {
    var selectedType by remember { mutableStateOf(DewormingType.INTERNAL) }
    var selectedDateTime by remember { mutableStateOf(initialDate.clone() as Calendar) }
    var isManualTime by remember { mutableStateOf(false) }

    LaunchedEffect(initialDate) {
        if (!isManualTime) selectedDateTime = initialDate.clone() as Calendar
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("驱虫记录", fontWeight = FontWeight.Bold, color = DeepGreen)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("选择驱虫类型", style = MaterialTheme.typography.labelMedium, color = Color.Gray)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selectedType == DewormingType.INTERNAL) DeepGreen.copy(alpha = 0.15f) else Color.Transparent)
                            .clickable { selectedType = DewormingType.INTERNAL }
                            .padding(16.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_deworm_internal),
                            contentDescription = "内驱",
                            modifier = Modifier.size(52.dp),
                            contentScale = ContentScale.Fit
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "内驱",
                            color = if (selectedType == DewormingType.INTERNAL) DeepGreen else Color.Gray,
                            fontWeight = if (selectedType == DewormingType.INTERNAL) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 15.sp
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selectedType == DewormingType.EXTERNAL) DeepGreen.copy(alpha = 0.15f) else Color.Transparent)
                            .clickable { selectedType = DewormingType.EXTERNAL }
                            .padding(16.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_deworm_external),
                            contentDescription = "外驱",
                            modifier = Modifier.size(52.dp),
                            contentScale = ContentScale.Fit
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "外驱",
                            color = if (selectedType == DewormingType.EXTERNAL) DeepGreen else Color.Gray,
                            fontWeight = if (selectedType == DewormingType.EXTERNAL) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                DateTimePickerButton(selectedDateTime) {
                    selectedDateTime = it
                    isManualTime = true
                }
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("取消", color = Color.Gray) }
                TextButton(onClick = {
                    onConfirm(selectedType, selectedDateTime)
                    onDismiss()
                }) {
                    Text("确定", color = DeepGreen, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = null
    )
}

@Composable
fun ExcretionLogDialog(onConfirm: (ExcretionType, String?, Calendar) -> Unit, onDismiss: () -> Unit, initialDate: Calendar) {
    var selectedType by remember { mutableStateOf(ExcretionType.POOP) }
    var selectedDateTime by remember { mutableStateOf(initialDate.clone() as Calendar) }
    var isManualTime by remember { mutableStateOf(false) }

    val poopOptions = listOf(
        Triple("正常", R.drawable.ic_poop, PoopColor),
        Triple("软便", R.drawable.ic_poop_soft, PoopColor),
        Triple("稀便", R.drawable.ic_poop_watery, PoopColor)
    )
    val peeOptions = listOf(
        Triple("正常", R.drawable.ic_pee, PeeColor),
        Triple("尿多", R.drawable.ic_pee_heavy, PeeColor),
        Triple("尿少", R.drawable.ic_pee_light, PeeColor)
    )
    val currentOptions = if (selectedType == ExcretionType.POOP) poopOptions else peeOptions
    
    LaunchedEffect(initialDate) {
        if (!isManualTime) selectedDateTime = initialDate.clone() as Calendar
    }

    AlertDialog(
        onDismissRequest = onDismiss, 
        title = { 
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("拉了?撒了?", fontWeight = FontWeight.Bold, color = DeepGreen)
            }
        },
        text = { 
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // 类型选择层
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally, 
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selectedType == ExcretionType.POOP) PoopColor.copy(alpha = 0.15f) else Color.Transparent)
                            .clickable { selectedType = ExcretionType.POOP }
                            .padding(8.dp)
                    ) {
                        Image(painterResource(R.drawable.ic_poop), null, modifier = Modifier.size(52.dp), contentScale = ContentScale.Fit)
                        Text("拉屎", color = if (selectedType == ExcretionType.POOP) PoopColor else Color.Gray, fontWeight = if (selectedType == ExcretionType.POOP) FontWeight.Bold else FontWeight.Normal)
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally, 
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selectedType == ExcretionType.PEE) PeeColor.copy(alpha = 0.15f) else Color.Transparent)
                            .clickable { selectedType = ExcretionType.PEE }
                            .padding(8.dp)
                    ) {
                        Image(painterResource(R.drawable.ic_pee), null, modifier = Modifier.size(52.dp), contentScale = ContentScale.Fit)
                        Text("撒尿", color = if (selectedType == ExcretionType.PEE) PeeColor else Color.Gray, fontWeight = if (selectedType == ExcretionType.PEE) FontWeight.Bold else FontWeight.Normal)
                    }
                }

                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.3f))

                // 状况选择层 (图片 + 文字 纵向排列)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("状况如何?", style = MaterialTheme.typography.labelMedium, color = Color.Gray)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        currentOptions.forEach { (label, resId, color) ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(color.copy(alpha = 0.1f))
                                    .clickable { onConfirm(selectedType, label, selectedDateTime); onDismiss() }
                                    .padding(vertical = 8.dp)
                            ) {
                                Image(
                                    painter = painterResource(resId),
                                    contentDescription = label,
                                    modifier = Modifier.size(40.dp),
                                    contentScale = ContentScale.Fit
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = label,
                                    color = color,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                DateTimePickerButton(selectedDateTime) { 
                    selectedDateTime = it
                    isManualTime = true
                }
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("取消", color = Color.Gray) }
            }
        }, 
        dismissButton = null
    )
}

@Composable
fun DaySummaryPopover(
    viewModel: PetViewModel, 
    date: Calendar, 
    anchorOffset: androidx.compose.ui.geometry.Offset,
    anchorSize: androidx.compose.ui.unit.IntSize,
    parentBounds: androidx.compose.ui.geometry.Rect,
    layoutOffset: androidx.compose.ui.geometry.Offset,
    onDismiss: () -> Unit
) {
    val foodLogs by viewModel.foodLogs.collectAsState()
    val waterLogs by viewModel.waterLogs.collectAsState()
    val excretionLogs by viewModel.excretionLogs.collectAsState()
    val petProfile by viewModel.petProfile.collectAsState()

    val totalFood = foodLogs.filter { isSameDay(it.timestamp, date) && it.type == ConsumptionType.EAT }.sumOf { -it.amount.toDouble() }
    val totalWater = waterLogs.filter { isSameDay(it.timestamp, date) && it.type == ConsumptionType.EAT }.sumOf { -it.amount.toDouble() }
    val totalPoop = excretionLogs.count { isSameDay(it.timestamp, date) && it.type == ExcretionType.POOP }
    val totalPee = excretionLogs.count { isSameDay(it.timestamp, date) && it.type == ExcretionType.PEE }

    val density = androidx.compose.ui.platform.LocalDensity.current
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val heightFactor = if (isLandscape) 2.0f else 1.6f
    
    val popWidthDp = (anchorSize.width / density.density * 1.4f).dp
    val popHeightDp = (anchorSize.height / density.density * heightFactor).dp

    androidx.compose.ui.window.Popup(
        alignment = Alignment.TopStart,
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.PopupProperties(focusable = true)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null
                ) { onDismiss() }
        ) {
            Surface(
                modifier = Modifier
                    .offset {
                        val popWidthPx = anchorSize.width * 1.4f
                        val popHeightPx = anchorSize.height * heightFactor
                        
                        // anchorOffset 是 cell 的中心坐标 (Window 坐标系)
                        val targetX = anchorOffset.x - (popWidthPx / 2f)
                        val targetY = anchorOffset.y - (popHeightPx / 2f)
                        
                        // 严格约束在日历卡片内部
                        // 修正：确保 bottom - popHeightPx 计算出的起始坐标能让底部刚好贴合 parentBounds.bottom
                        val constrainedX = targetX.coerceIn(parentBounds.left, parentBounds.right - popWidthPx)
                        val constrainedY = targetY.coerceIn(parentBounds.top, parentBounds.bottom - popHeightPx)
                        
                        androidx.compose.ui.unit.IntOffset(
                            (constrainedX - layoutOffset.x).toInt(),
                            (constrainedY - layoutOffset.y).toInt()
                        )
                    }
                    .size(width = popWidthDp, height = popHeightDp),
                shape = RoundedCornerShape(12.dp),
                color = Color.White, // 修改：改为完全不透明
                shadowElevation = 6.dp, 
                border = BorderStroke(1.dp, DeepGreen.copy(alpha = 0.2f)) // 恢复边框
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top // 切换为顶部对齐，实现固定位置
                ) {
                    // 压缩顶部间距，从 10dp 减小到 6dp
                    Spacer(modifier = Modifier.height(6.dp))
                    
                    val isBday = isBirthday(date, petProfile?.birthday)
                    val age = if (isBday) calculateAge(petProfile?.birthday, date) else 0

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(DeepGreen.copy(alpha = 0.1f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (isBday) "🎂   $age" else SimpleDateFormat("MM/dd", Locale.CHINA).format(date.time),
                            style = MaterialTheme.typography.labelSmall,
                            color = DeepGreen,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp
                        )
                    }
                    
                    // 压缩日期与内容之间的间距，从 4dp 减小到 2dp
                    Spacer(modifier = Modifier.height(2.dp))
                    
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        if (totalFood > 0) PopoverItem(R.drawable.ic_food, "${"%.0f".format(totalFood)}g", FoodColor, 8.sp)
                        if (totalWater > 0) PopoverItem(R.drawable.ic_water, "${"%.0f".format(totalWater)}ml", WaterColor, 8.sp)
                        if (totalPoop > 0) PopoverItem(R.drawable.ic_poop, "${totalPoop}次", PoopColor, 8.sp)
                        if (totalPee > 0) PopoverItem(R.drawable.ic_pee, "${totalPee}次", PeeColor, 8.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun PopoverItem(resId: Int, value: String, color: Color, fontSize: androidx.compose.ui.unit.TextUnit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
        modifier = Modifier
            .fillMaxWidth()
            .height(11.dp) // 强制固定较小行高，压缩行间距
            .padding(start = 10.dp)
    ) {
        Image(painterResource(resId), null, modifier = Modifier.size(9.dp), contentScale = ContentScale.Fit)
        Text(
            text = "  $value", 
            color = color, 
            fontWeight = FontWeight.Bold, 
            fontSize = fontSize, 
            maxLines = 1,
            lineHeight = 10.sp // 显式压缩行高
        )
    }
}

fun isBirthday(date: Calendar, birthdayStr: String?): Boolean {
    if (birthdayStr.isNullOrBlank()) return false
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA)
        val bDate = sdf.parse(birthdayStr)
        val bCal = Calendar.getInstance().apply { time = bDate!! }
        date.get(Calendar.MONTH) == bCal.get(Calendar.MONTH) && 
        date.get(Calendar.DAY_OF_MONTH) == bCal.get(Calendar.DAY_OF_MONTH)
    } catch (_: Exception) {
        false
    }
}

fun calculateAge(birthdayStr: String?, currentDate: Calendar): Int {
    if (birthdayStr.isNullOrBlank()) return 0
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA)
        val bDate = sdf.parse(birthdayStr)
        val bCal = Calendar.getInstance().apply { time = bDate!! }
        var age = currentDate.get(Calendar.YEAR) - bCal.get(Calendar.YEAR)
        // 还没过生日月日，则减 1
        if (currentDate.get(Calendar.MONTH) < bCal.get(Calendar.MONTH) || 
            (currentDate.get(Calendar.MONTH) == bCal.get(Calendar.MONTH) && currentDate.get(Calendar.DAY_OF_MONTH) < bCal.get(Calendar.DAY_OF_MONTH))) {
            age--
        }
        if (age < 0) 0 else age
    } catch (_: Exception) {
        0
    }
}

data class RecordItem(val timestamp: Long, val title: String, val value: String, val resId: Int, val color: Color, val rawData: Any, val subtitle: String? = null)
fun isSameDay(cal1: Calendar, cal2: Calendar): Boolean = cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) && cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
fun isSameDay(millis: Long, cal: Calendar): Boolean = isSameDay(Calendar.getInstance().apply { timeInMillis = millis }, cal)
