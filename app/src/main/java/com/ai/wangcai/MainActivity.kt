package com.ai.wangcai

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.ai.wangcai.ui.DashboardScreen
import com.ai.wangcai.ui.DeepGreen
import com.ai.wangcai.ui.SelectAllOutlinedTextField
import com.ai.wangcai.ui.StatsScreen
import com.ai.wangcai.ui.SupabaseManagerScreen
import com.ai.wangcai.util.BackupWorker
import com.ai.wangcai.viewmodel.PetViewModel
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import android.content.ClipData
import android.os.Environment
import java.io.File

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Ensure /Download/WangCai directory exists
        val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val wangCaiDir = File(downloadsDir, "WangCai")
        if (!wangCaiDir.exists()) {
            wangCaiDir.mkdirs()
        }

        // Schedule Auto-Backup
        val backupRequest = PeriodicWorkRequestBuilder<BackupWorker>(2, TimeUnit.HOURS).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "auto_backup",
            ExistingPeriodicWorkPolicy.REPLACE,
            backupRequest
        )

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT, 
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT, 
                android.graphics.Color.TRANSPARENT
            )
        )

        val colorDeep = com.ai.wangcai.ui.WangCaiTheme.SagePrimary
        val colorLight = com.ai.wangcai.ui.WangCaiTheme.SageSoft
        val colorBackground = com.ai.wangcai.ui.WangCaiTheme.BgApp

        setContent {
            MaterialTheme {
                val viewModel: PetViewModel = viewModel()
                val configuration = androidx.compose.ui.platform.LocalConfiguration.current
                val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                
                var currentTab by rememberSaveable { mutableIntStateOf(0) }
                var dashboardKey by rememberSaveable { mutableLongStateOf(0L) }
                var showSupabaseManager by rememberSaveable { mutableStateOf(false) }
                var showAddEntry by rememberSaveable { mutableStateOf(false) }
                val haptic = LocalHapticFeedback.current
                val pagerState = rememberPagerState(initialPage = currentTab) { 2 }

                LaunchedEffect(currentTab) {
                    if (pagerState.currentPage != currentTab) {
                        pagerState.animateScrollToPage(
                            page = currentTab,
                            animationSpec = spring(
                                dampingRatio = 0.66f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    }
                }

                // 全局 Supabase 配置弹窗状态
                var showSupabaseConfigDialog by rememberSaveable { mutableStateOf(false) }

                // 监听全局重定向事件 (自动弹出配置)
                LaunchedEffect(Unit) {
                    viewModel.redirectionEvent.collect { reason ->
                        if (reason == "CONFIG_NEEDED") {
                            showSupabaseConfigDialog = true
                        }
                    }
                }

                if (showSupabaseManager) {
                    BackHandler {
                        showSupabaseManager = false
                    }
                }
                
                if (showSupabaseConfigDialog) {
                    GlobalSupabaseConfigDialog(
                        viewModel = viewModel,
                        onDismiss = { showSupabaseConfigDialog = false }
                    )
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = colorBackground,
                    contentColor = Color.Black
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            // 主内容区（保留双页实例，切换首页/统计页带物理弹簧滑动）
                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                if (showSupabaseManager) {
                                    SupabaseManagerScreen(viewModel)
                                } else if (isLandscape) {
                                    VerticalPager(
                                        state = pagerState,
                                        beyondViewportPageCount = 1,
                                        userScrollEnabled = false,
                                        modifier = Modifier.fillMaxSize()
                                    ) { page ->
                                        when (page) {
                                            0 -> key(dashboardKey) {
                                                DashboardScreen(
                                                    viewModel = viewModel,
                                                    showFabMenu = showAddEntry,
                                                    onShowFabMenuChange = { showAddEntry = it },
                                                    onSupabaseConfigClick = { showSupabaseConfigDialog = true }
                                                )
                                            }
                                            else -> StatsScreen(viewModel)
                                        }
                                    }
                                } else {
                                    HorizontalPager(
                                        state = pagerState,
                                        beyondViewportPageCount = 1,
                                        userScrollEnabled = false,
                                        modifier = Modifier.fillMaxSize()
                                    ) { page ->
                                        when (page) {
                                            0 -> key(dashboardKey) {
                                                DashboardScreen(
                                                    viewModel = viewModel,
                                                    showFabMenu = showAddEntry,
                                                    onShowFabMenuChange = { showAddEntry = it },
                                                    onSupabaseConfigClick = { showSupabaseConfigDialog = true }
                                                )
                                            }
                                            else -> StatsScreen(viewModel)
                                        }
                                    }
                                }
                            }

                            // 横屏下：右侧独立悬浮胶囊列常驻占位（点击 + 时不收缩占位空间，仅让 + 按钮消失）
                            if (isLandscape && !showSupabaseManager) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .padding(end = 10.dp, bottom = 14.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.align(Alignment.Center),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        FloatingNavCapsule(
                                            label = "首页",
                                            icon = Icons.Default.Home,
                                            selected = currentTab == 0,
                                            activeBg = colorLight,
                                            activeInk = colorDeep,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                if (currentTab == 0) dashboardKey = System.currentTimeMillis()
                                                currentTab = 0
                                            }
                                        )
                                        FloatingNavCapsule(
                                            label = "统计",
                                            icon = Icons.Default.BarChart,
                                            selected = currentTab == 1,
                                            activeBg = colorLight,
                                            activeInk = colorDeep,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                showAddEntry = false
                                                currentTab = 1
                                            }
                                        )
                                    }

                                    // 横屏：与首页/统计同层级的 + 按钮（保留占位，仅选中首页且未展开增加卡片时显示）
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .size(50.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        androidx.compose.animation.AnimatedVisibility(
                                            visible = currentTab == 0 && !showAddEntry,
                                            enter = fadeIn(tween(180)) + scaleIn(
                                                initialScale = 0.8f,
                                                animationSpec = com.ai.wangcai.ui.WangCaiTheme.studioSpring()
                                            ),
                                            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.8f)
                                        ) {
                                            FloatingActionButton(
                                                onClick = { showAddEntry = true },
                                                shape = CircleShape,
                                                containerColor = colorDeep,
                                                contentColor = Color.White,
                                                elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
                                                modifier = Modifier.size(50.dp)
                                            ) {
                                                Icon(Icons.Default.Add, "增加一条", modifier = Modifier.size(26.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 竖屏：两个独立的底部悬浮胶囊（打开增加卡片时隐藏，避免遮挡滑动卡片）
                        AnimatedVisibility(
                            visible = !isLandscape && !showSupabaseManager && !showAddEntry,
                            enter = fadeIn(tween(180)) + slideInVertically(initialOffsetY = { it / 2 }, animationSpec = com.ai.wangcai.ui.WangCaiTheme.studioSpring()),
                            exit = fadeOut(tween(140)) + slideOutVertically(targetOffsetY = { it / 2 }),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 14.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FloatingNavCapsule(
                                    label = "首页",
                                    icon = Icons.Default.Home,
                                    selected = currentTab == 0,
                                    activeBg = colorLight,
                                    activeInk = colorDeep,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (currentTab == 0) dashboardKey = System.currentTimeMillis()
                                        currentTab = 0
                                    }
                                )
                                FloatingNavCapsule(
                                    label = "统计",
                                    icon = Icons.Default.BarChart,
                                    selected = currentTab == 1,
                                    activeBg = colorLight,
                                    activeInk = colorDeep,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        showAddEntry = false
                                        currentTab = 1
                                    }
                                )
                            }
                        }

                        // 竖屏：与首页/统计同层级的右下角 + 按钮（选中首页显示，选中统计或弹出滑动卡片时隐藏）
                        AnimatedVisibility(
                            visible = !isLandscape && !showSupabaseManager && currentTab == 0 && !showAddEntry,
                            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.8f, animationSpec = com.ai.wangcai.ui.WangCaiTheme.studioSpring()),
                            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.8f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 18.dp, bottom = 14.dp)
                        ) {
                            FloatingActionButton(
                                onClick = { showAddEntry = true },
                                shape = CircleShape,
                                containerColor = colorDeep,
                                contentColor = Color.White,
                                elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp)
                            ) {
                                Icon(Icons.Default.Add, "增加一条", modifier = Modifier.size(28.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingNavCapsule(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    activeBg: Color,
    activeInk: Color,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.04f else 0.96f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "navCapsuleScale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) activeBg else com.ai.wangcai.ui.WangCaiTheme.CardWhite,
        animationSpec = tween(durationMillis = 200),
        label = "navCapsuleBg"
    )
    val inkColor by animateColorAsState(
        targetValue = if (selected) com.ai.wangcai.ui.WangCaiTheme.SageDark else com.ai.wangcai.ui.WangCaiTheme.InkMuted,
        animationSpec = tween(durationMillis = 200),
        label = "navCapsuleInk"
    )
    val borderColor = if (selected) activeInk.copy(alpha = 0.28f) else com.ai.wangcai.ui.WangCaiTheme.HairlineBorder

    Surface(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        shape = CircleShape,
        color = bgColor,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) activeInk else inkColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = inkColor
            )
        }
    }
}

@Composable
fun GlobalSupabaseConfigDialog(viewModel: PetViewModel, onDismiss: () -> Unit) {
    var rawText by remember { mutableStateOf("") }
    var parseError by remember { mutableStateOf(false) }
    var showTutorial by remember { mutableStateOf(false) }
    val currentConfig by viewModel.supabaseConfig.collectAsState()

    if (showTutorial) {
        SupabaseTutorialDialog(onDismiss = { showTutorial = false })
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { 
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "粘贴 Supabase 配置", 
                        fontSize = 13.sp, 
                        fontWeight = FontWeight.Bold, 
                        color = DeepGreen
                    )
                    if (currentConfig.isValid) {
                        Text(
                            text = "当前已连接: ${currentConfig.url.take(25)}...", 
                            fontSize = 9.sp, 
                            color = Color.Gray,
                            fontWeight = FontWeight.Normal
                        )
                    }
                }
                if (currentConfig.isValid) {
                    Button(
                        onClick = { viewModel.clearSupabaseConfig(); onDismiss() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF44336)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(28.dp),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(6.dp)
                    ) {
                        Text("断开连接", color = Color.White, fontSize = 11.sp)
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("请直接粘贴完整的配置内容块:", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    TextButton(
                        onClick = { showTutorial = true },
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("查看配置教程", fontSize = 11.sp, color = DeepGreen, fontWeight = FontWeight.Bold)
                    }
                }
                // 重要：不要在 TextField 外面包裹 SelectionContainer，防止小米系统长按闪退
                SelectAllOutlinedTextField(
                    value = rawText, 
                    onValueChange = { rawText = it; parseError = false }, 
                    placeholder = { Text("SUPABASE_URL=...\nSUPABASE_PUBLISHABLE_KEY=...") },
                    modifier = Modifier.fillMaxWidth().height(160.dp),
                    isError = parseError,
                    supportingText = { if (parseError) Text("解析失败，请检查格式是否正确", color = Color.Red) }
                )
                Text("格式要求: 每行一个 KEY=VALUE", fontSize = 10.sp, color = Color.LightGray)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (viewModel.parseAndSaveConfig(rawText)) {
                        onDismiss()
                    } else {
                        parseError = true
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = DeepGreen)
            ) {
                Text("解析并保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
fun SupabaseTutorialDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()

    val sqlCode = remember {
        """
-- 1. 宠物档案
CREATE TABLE IF NOT EXISTS "public"."宠物档案" (
    "编号" bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    "昵称" text NOT NULL,
    "品种" text,
    "生日" date,
    "创建时间" timestamp with time zone DEFAULT now()
);

-- 2. 体重记录
CREATE TABLE IF NOT EXISTS "public"."体重记录" (
    "编号" bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    "体重" numeric NOT NULL,
    "备注" text,
    "记录时间" timestamp with time zone NOT NULL DEFAULT now()
);

-- 3. 拉撒记录
CREATE TABLE IF NOT EXISTS "public"."拉撒记录" (
    "编号" bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    "拉撒类型" text NOT NULL,
    "拉撒形态" text,
    "记录时间" timestamp with time zone NOT NULL DEFAULT now()
);

-- 4. 药品库
CREATE TABLE IF NOT EXISTS "public"."药品库" (
    "编号" bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    "药品名称" text NOT NULL,
    "剂量单位" text NOT NULL
);

-- 5. 用药打卡记录
CREATE TABLE IF NOT EXISTS "public"."用药打卡记录" (
    "编号" bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    "药品名称" text NOT NULL,
    "用药剂量" numeric NOT NULL,
    "用药时间" timestamp with time zone NOT NULL DEFAULT now(),
    "药品编号" bigint
);

-- 6. 零食库
CREATE TABLE IF NOT EXISTS "public"."零食库" (
    "编号" bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    "零食名称" text NOT NULL,
    "计量单位" text NOT NULL
);

-- 7. 零食打卡记录
CREATE TABLE IF NOT EXISTS "public"."零食打卡记录" (
    "编号" bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    "零食名称" text NOT NULL,
    "喂食数量" numeric NOT NULL,
    "喂食时间" timestamp with time zone NOT NULL DEFAULT now(),
    "零食编号" bigint
);

-- 8. 食具配置
CREATE TABLE IF NOT EXISTS "public"."食具配置" (
    "编号" bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    "吃喝碗" text NOT NULL,
    "净重" numeric
);

-- 9. 饮食饮水记录
CREATE TABLE IF NOT EXISTS "public"."饮食饮水记录" (
    "编号" bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    "吃喝方式" text NOT NULL,
    "动作" text NOT NULL,
    "变动数值" numeric NOT NULL,
    "记录时间" timestamp with time zone NOT NULL DEFAULT now()
);
        """.trimIndent()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Supabase 创建教程",
                    color = DeepGreen,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                TextButton(onClick = {
                    scope.launch {
                        // 使用 ClipData.newPlainText 创建 ClipEntry
                        val clipEntry = ClipEntry(ClipData.newPlainText("SQL Code", sqlCode))
                        clipboard.setClipEntry(clipEntry)
                        Toast.makeText(context, "SQL 代码已复制", Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text("点击一键复制", fontSize = 12.sp, color = DeepGreen)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 450.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "步骤说明：\n1. 登录 Supabase 后创建一个新项目。\n2. 进入 SQL Editor 页面。\n3. 点击 'New query'，将下方代码粘贴并运行 (Run)。\n4. 在 Project Settings -> API 页面获取 URL 和 Key。",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.DarkGray,
                    lineHeight = 18.sp
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF5F5F5), RoundedCornerShape(8.dp))
                        .padding(8.dp)
                ) {
                    SelectionContainer {
                        Text(
                            text = sqlCode,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = Color(0xFF333333)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭", color = DeepGreen, fontWeight = FontWeight.Bold)
            }
        }
    )
}



