package com.ai.wangcai.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 原型定稿视觉与动效规范（Design Tokens）
 */
object WangCaiTheme {
    // 页面与容器底色
    val BgApp = Color(0xFFF7F8F6)
    val CardWhite = Color(0xFFFFFFFF)
    val SurfaceSubtle = Color(0xFFF4F6F5)
    val SurfaceSubtleAlt = Color(0xFFF6F7F5)
    val HairlineBorder = Color(0x0A1F2623) // rgba(31, 38, 35, 0.04)

    // 主色：鼠尾草绿
    val SagePrimary = Color(0xFF5E8073)
    val SageDark = Color(0xFF436156)
    val SageSoft = Color(0xFFE6EDE9)
    val SageTint = Color(0xFFF0F4F2)

    // 文字层级
    val InkPrimary = Color(0xFF1F2623)
    val InkSecondary = Color(0xFF5C6661)
    val InkMuted = Color(0xFF939E98)

    // 7 大分类语义色
    val WaterBlue = Color(0xFF56A8E5)
    val FoodAmber = Color(0xFFD9822B)
    val PoopBrown = Color(0xFF8C6D5E)
    val PeeBlue = Color(0xFF56A8E5)
    val MedSage = Color(0xFF5E8073)
    val SnackApricot = Color(0xFFD99B4E)
    val WeightIndigo = Color(0xFF6C7696)
    val DewormTeal = Color(0xFF4E8C7D)

    // 提醒 / 警告色
    val OverdueAmberBg = Color(0xFFFFF3E0)
    val OverdueAmberText = Color(0xFFB8650B)
    val OverdueAmberBorder = Color(0xFFF5D3A6)
    val DangerRed = Color(0xFFD9534F)

    // 同心圆角与内边距规范
    val OuterCardRadius = 24.dp
    val OuterCardPadding = 16.dp
    val InnerTrackRadius = 14.dp
    val ThumbRadius = 11.dp

    val TimelineCardRadius = 22.dp
    val TimelineCardPadding = 8.dp
    val TimelineTileRadius = 14.dp

    // 列表/图表入场交错延迟
    const val StaggerDelayMs = 32L

    // 原生弹簧物理动效
    fun <T> studioSpring() = spring<T>(
        dampingRatio = 0.78f,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> snappySpring() = spring<T>(
        dampingRatio = 0.82f,
        stiffness = Spring.StiffnessMedium
    )

    val CalendarHighlightSpring = spring<Dp>(
        dampingRatio = 0.76f,
        stiffness = Spring.StiffnessMediumLow
    )
}

/**
 * 为数字文本统一开启等宽数字（Tabular Numerals），防止数字变化时左右抖动
 */
fun TextStyle.tnum(): TextStyle = copy(fontFeatureSettings = "tnum")

/**
 * 按药品名称匹配对应图标资源
 */
fun resolveMedicationIconRes(name: String): Int {
    val n = name.trim()
    return when {
        n.contains("化毛") -> com.ai.wangcai.R.drawable.ic_med_huamaopian
        n.contains("卵磷脂") -> com.ai.wangcai.R.drawable.ic_med_luanlinzhi
        n.contains("牛磺") -> com.ai.wangcai.R.drawable.ic_med_niuhuangsuan
        n.contains("多维") -> com.ai.wangcai.R.drawable.ic_med_maoduowei
        n.contains("尿通") -> com.ai.wangcai.R.drawable.ic_med_maoniaotong
        n.contains("微量") -> com.ai.wangcai.R.drawable.ic_med_maoweiliang
        n.contains("益生菌") -> com.ai.wangcai.R.drawable.ic_med_yishengjun
        n.contains("赖氨") -> com.ai.wangcai.R.drawable.ic_med_laiansuan
        else -> com.ai.wangcai.R.drawable.ic_medicine
    }
}

/**
 * 按药品名称匹配对应主色（取自药品图标中心主色并兼顾白底可读性）
 */
fun resolveMedicationColor(name: String): Color {
    val n = name.trim()
    return when {
        n.contains("赖氨") -> Color(0xFFD99B00) // 金黄
        n.contains("微量") -> Color(0xFF7CA618) // 青柠绿
        n.contains("益生菌") -> Color(0xFFD98A1E) // 暖琥珀
        n.contains("卵磷脂") -> Color(0xFF8C6CD6) // 淡紫罗兰
        n.contains("化毛") -> Color(0xFF6B58B8) // 靛紫
        n.contains("牛磺") -> Color(0xFF5D6FD4) // 蓝紫
        n.contains("多维") -> Color(0xFF9A5BB8) // 梅紫
        n.contains("尿通") -> Color(0xFF4E8C7D) // 鼠尾草青
        else -> WangCaiTheme.MedSage
    }
}

/**
 * 按零食名称匹配对应图标资源
 */
fun resolveSnackIconRes(name: String): Int {
    val n = name.trim()
    return when {
        n.contains("猫条") -> com.ai.wangcai.R.drawable.ic_snack_maotiao
        n.contains("小鱼干") || n.contains("鱼干") -> com.ai.wangcai.R.drawable.ic_snack_xiaoyugan
        else -> com.ai.wangcai.R.drawable.ic_snack
    }
}

/**
 * 统计页 14 天积木视图中，若零食有专属小图标则返回对应资源 ID，否则返回 null（继续使用色块）
 */
fun resolveSnackBrickIconRes(name: String): Int? {
    val n = name.trim()
    return when {
        n.contains("猫条") -> com.ai.wangcai.R.drawable.ic_snack_maotiao
        n.contains("小鱼干") || n.contains("鱼干") -> com.ai.wangcai.R.drawable.ic_snack_xiaoyugan
        else -> null
    }
}
