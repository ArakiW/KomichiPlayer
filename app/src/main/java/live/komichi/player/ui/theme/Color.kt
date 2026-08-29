package live.komichi.player.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * 真实对齐 komichi.live 的色板
 * (源自 https://komichi.live/_next/static/chunks/2o1a-33mssw9-.css 的 :root 自定义属性)
 *
 *   --red        : 品牌主色 (按钮 / 进度条 / 标题)
 *   --red-bright : 品牌高亮
 *   --blue       : 次色 (我的收藏 / 选中态)
 *   --blue-bright: 次色高亮 (播放指示)
 *   --blue-dark  : 卡片深底
 *   --ivory      : 卡片纸感色 (在暗色背景下使用非常柔和的奶白)
 *   --asphalt    : 主背景
 *   --yellow     : 强调色 (用于"小路电台"装饰徽章, 类似网站右上角 04:00 时刻牌)
 */
val Asphalt = Color(0xFF080B10)
val AsphaltDeep = Color(0xFF111020)
val AsphaltSurface = Color(0xFF1A1B2E)
val NavyDark = Color(0xFF25224F)            // = --blue-dark
val SurfaceDark = Color(0xFF1D1F33)
val CardDark = Color(0xFF2A2B45)

val KomichiRed = Color(0xFFDC3F51)          // = --red       ★ 品牌主色
val KomichiRedBright = Color(0xFFEF5265)    // = --red-bright
val KomichiBlue = Color(0xFF4A42A3)         // = --blue      ★ 次色
val KomichiBlueBright = Color(0xFF6258BF)   // = --blue-bright
val KomichiYellow = Color(0xFFDFBD5D)       // = --yellow

/** 向下兼容旧变量名 (PlayerScreen 还在引用) */
val AccentPink = KomichiRed
val AccentCyan = KomichiBlue

val TextPrimary = Color(0xFFF7F3EA)         // = --white
val TextSecondary = Color(0xFFAAA6A2)       // = --muted
val TextIvory = Color(0xFFF4EFDC)           // = --ivory

/* 仅在新代码里使用, 旧名留作颜色回退以便老 Screen 文件仍能编译 */
@Suppress("unused")
private val Pink80 = Color(0xFFF2A5B8)
