package com.qingzhang.ledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.qingzhang.ledger.data.AppTheme

/** 一套完整的界面配色；所有页面统一通过下方的动态取色读取，切换后立即全局生效 */
data class ThemePalette(
    val theme: AppTheme,
    val isLight: Boolean,
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val surface3: Color,
    val line: Color,
    val lineSoft: Color,
    val primary: Color,
    val onPrimary: Color,
    val green: Color,
    val red: Color,
    val onRed: Color,
    val amber: Color,
    val textMain: Color,
    val textDim: Color,
    val textFaint: Color,
    val glowIndigo: Color,
    val glowTeal: Color,
    val glowWarm: Color,
    val glowNavy: Color,
    val editorGlow: Color,
    val keyCellBg: Color,
    val keyCellPressed: Color,
    val keyPrimary: Color,
    val onKeyPrimary: Color,
    val keyPrimaryPressed: Color,
    val fabStart: Color,
    val fabEnd: Color,
    val onFab: Color,
    val summaryStart: Color,
    val summaryEnd: Color,
    val heroA: Color,
    val heroB: Color,
    val heroC: Color,
    val bannerBg: Color,
    val barStart: Color,
    val barEnd: Color,
    val overStart: Color,
    val overEnd: Color,
    val pillSelectedBg: Color,
    val pillSelectedText: Color,
)

/** 纯白文字常量：只用于始终为深色底板的卡片（账单汇总、预算横幅、深色弹窗等） */
val WhiteC = Color(0xFFF4F4FA)

private val MidnightPalette = ThemePalette(
    theme = AppTheme.MIDNIGHT,
    isLight = false,
    bg = Color(0xFF0A0A12),
    surface = Color(0xFF16161F),
    surface2 = Color(0xFF1F1F2B),
    surface3 = Color(0xFF2B2B3A),
    line = Color(0xFF262634),
    lineSoft = Color(0xFF2C2D3D),
    primary = Color(0xFF7C83F8),
    onPrimary = Color.White,
    green = Color(0xFF3DD68C),
    red = Color(0xFFF87171),
    onRed = Color(0xFF241013),
    amber = Color(0xFFF5A524),
    textMain = Color(0xFFF5F5FA),
    textDim = Color(0xFF9A9AAD),
    textFaint = Color(0xFF69697C),
    glowIndigo = Color(0xFF362C7A),
    glowTeal = Color(0xFF0E4444),
    glowWarm = Color(0xFF3A2414),
    glowNavy = Color(0xFF1E2A5A),
    editorGlow = Color(0xFF126B3B),
    keyCellBg = Color(0xFF1B1C27),
    keyCellPressed = Color(0xFF2A2B3A),
    keyPrimary = Color(0xFFF4F4FA),
    onKeyPrimary = Color(0xFF11121A),
    keyPrimaryPressed = Color(0xFFDADBE8),
    fabStart = Color(0xFF9EA4FF),
    fabEnd = Color(0xFF6C73F2),
    onFab = Color.White,
    summaryStart = Color(0xFF403C96),
    summaryEnd = Color(0xFF25244D),
    heroA = Color(0xFF23244A),
    heroB = Color(0xFF1A1B2C),
    heroC = Color(0xFF2A2440),
    bannerBg = Color(0xFF1F1F2B),
    barStart = Color(0xFF8087FA),
    barEnd = Color(0xFF6A71EE),
    overStart = Color(0xFFD25F5F),
    overEnd = Color(0xFFA93F3F),
    pillSelectedBg = Color(0xFFF4F4FA),
    pillSelectedText = Color(0xFF0A0A12),
)

/** 暖夜护眼：暖棕黑底 + 柔和琥珀主色 + 米色文字，降低蓝光与刺眼高光 */
private val WarmNightPalette = ThemePalette(
    theme = AppTheme.WARM_NIGHT,
    isLight = false,
    bg = Color(0xFF15110D),
    surface = Color(0xFF1F1914),
    surface2 = Color(0xFF29221B),
    surface3 = Color(0xFF342B22),
    line = Color(0xFF2E261E),
    lineSoft = Color(0xFF3A3026),
    primary = Color(0xFFD9A05B),
    onPrimary = Color(0xFF1E140B),
    green = Color(0xFF7CC49A),
    red = Color(0xFFE07A6E),
    onRed = Color(0xFF2A100D),
    amber = Color(0xFFE0AE5C),
    textMain = Color(0xFFEDE4D6),
    textDim = Color(0xFFA89C8B),
    textFaint = Color(0xFF7E7365),
    glowIndigo = Color(0xFF3D2918),
    glowTeal = Color(0xFF2A3525),
    glowWarm = Color(0xFF3B2412),
    glowNavy = Color(0xFF2C2A22),
    editorGlow = Color(0xFF344026),
    keyCellBg = Color(0xFF1C1712),
    keyCellPressed = Color(0xFF2B231B),
    keyPrimary = Color(0xFFE8D4B8),
    onKeyPrimary = Color(0xFF2A1B0E),
    keyPrimaryPressed = Color(0xFFD4BE9F),
    fabStart = Color(0xFFE3B577),
    fabEnd = Color(0xFFC28845),
    onFab = Color(0xFF1F1307),
    summaryStart = Color(0xFF4A3420),
    summaryEnd = Color(0xFF2B1E14),
    heroA = Color(0xFF2B2118),
    heroB = Color(0xFF1F1914),
    heroC = Color(0xFF30251A),
    bannerBg = Color(0xFF2A211A),
    barStart = Color(0xFFB57942),
    barEnd = Color(0xFF8E582B),
    overStart = Color(0xFFB95148),
    overEnd = Color(0xFF8F3B34),
    pillSelectedBg = Color(0xFFE8D4B8),
    pillSelectedText = Color(0xFF1E140B),
)

/** 森绿护眼：深墨绿灰底 + 柔和青绿，低饱和耐看 */
private val ForestPalette = ThemePalette(
    theme = AppTheme.FOREST,
    isLight = false,
    bg = Color(0xFF0D1310),
    surface = Color(0xFF151D18),
    surface2 = Color(0xFF1D2822),
    surface3 = Color(0xFF27352D),
    line = Color(0xFF232F28),
    lineSoft = Color(0xFF2D3C33),
    primary = Color(0xFF7FB89A),
    onPrimary = Color(0xFF0C1711),
    green = Color(0xFF6FCB9A),
    red = Color(0xFFE07B72),
    onRed = Color(0xFF2A0F0D),
    amber = Color(0xFFD9AB5C),
    textMain = Color(0xFFE4EBE4),
    textDim = Color(0xFF98A89D),
    textFaint = Color(0xFF68786D),
    glowIndigo = Color(0xFF1E3A2E),
    glowTeal = Color(0xFF123B34),
    glowWarm = Color(0xFF2C2C1C),
    glowNavy = Color(0xFF162F2A),
    editorGlow = Color(0xFF1C4D37),
    keyCellBg = Color(0xFF141C17),
    keyCellPressed = Color(0xFF213029),
    keyPrimary = Color(0xFFD7E6DA),
    onKeyPrimary = Color(0xFF122018),
    keyPrimaryPressed = Color(0xFFBDD3C4),
    fabStart = Color(0xFF9BD0B3),
    fabEnd = Color(0xFF5E9C7E),
    onFab = Color(0xFF0B1710),
    summaryStart = Color(0xFF24473A),
    summaryEnd = Color(0xFF152D24),
    heroA = Color(0xFF1C2D24),
    heroB = Color(0xFF151D18),
    heroC = Color(0xFF22342B),
    bannerBg = Color(0xFF1D2C25),
    barStart = Color(0xFF4C8B6E),
    barEnd = Color(0xFF366B53),
    overStart = Color(0xFFB95148),
    overEnd = Color(0xFF8F3B34),
    pillSelectedBg = Color(0xFFD7E6DA),
    pillSelectedText = Color(0xFF0C1711),
)

/** 雾灰低饱和：中性炭灰，去掉蓝紫倾向，适合长时间看账 */
private val GraphitePalette = ThemePalette(
    theme = AppTheme.GRAPHITE,
    isLight = false,
    bg = Color(0xFF121214),
    surface = Color(0xFF1B1B1E),
    surface2 = Color(0xFF242428),
    surface3 = Color(0xFF303036),
    line = Color(0xFF2A2A2F),
    lineSoft = Color(0xFF36363C),
    primary = Color(0xFFA9B4C2),
    onPrimary = Color(0xFF14161A),
    green = Color(0xFF86C7A3),
    red = Color(0xFFE1847C),
    onRed = Color(0xFF2A1110),
    amber = Color(0xFFD6AB68),
    textMain = Color(0xFFE8E8EC),
    textDim = Color(0xFFA3A3AC),
    textFaint = Color(0xFF73737D),
    glowIndigo = Color(0xFF2E3038),
    glowTeal = Color(0xFF243236),
    glowWarm = Color(0xFF2B2C30),
    glowNavy = Color(0xFF262C35),
    editorGlow = Color(0xFF2E4740),
    keyCellBg = Color(0xFF19191C),
    keyCellPressed = Color(0xFF28282D),
    keyPrimary = Color(0xFFDFDFE3),
    onKeyPrimary = Color(0xFF1A1A1D),
    keyPrimaryPressed = Color(0xFFC7C7CD),
    fabStart = Color(0xFFC4CCD6),
    fabEnd = Color(0xFF8F9BAA),
    onFab = Color(0xFF15181C),
    summaryStart = Color(0xFF3B4552),
    summaryEnd = Color(0xFF242A32),
    heroA = Color(0xFF26272B),
    heroB = Color(0xFF1C1C1F),
    heroC = Color(0xFF2C2D32),
    bannerBg = Color(0xFF232428),
    barStart = Color(0xFF6F7D8D),
    barEnd = Color(0xFF51606F),
    overStart = Color(0xFFB95148),
    overEnd = Color(0xFF8F3B34),
    pillSelectedBg = Color(0xFFDFDFE3),
    pillSelectedText = Color(0xFF15181C),
)

/** 素纸浅色：暖白纸感底色 + 墨褐文字 + 茶褐主色，白天或明亮环境下更轻松 */
private val PaperPalette = ThemePalette(
    theme = AppTheme.PAPER,
    isLight = true,
    bg = Color(0xFFF3EEE3),
    surface = Color(0xFFFBF8F0),
    surface2 = Color(0xFFEAE3D5),
    surface3 = Color(0xFFDDD5C5),
    line = Color(0xFFD8CEBD),
    lineSoft = Color(0xFFCFC4B1),
    primary = Color(0xFF6B5238),
    onPrimary = Color.White,
    green = Color(0xFF237A55),
    red = Color(0xFFB84B45),
    onRed = Color.White,
    amber = Color(0xFFA86E1E),
    textMain = Color(0xFF2B2924),
    textDim = Color(0xFF655F54),
    textFaint = Color(0xFF776F62),
    glowIndigo = Color(0xFFD9E2D2),
    glowTeal = Color(0xFFD3E3DA),
    glowWarm = Color(0xFFEBD9BF),
    glowNavy = Color(0xFFD6E0DA),
    editorGlow = Color(0xFFC7D6C1),
    keyCellBg = Color(0xFFFBF8F0),
    keyCellPressed = Color(0xFFE7DFD0),
    keyPrimary = Color(0xFF6B5238),
    onKeyPrimary = Color.White,
    keyPrimaryPressed = Color(0xFF54402B),
    fabStart = Color(0xFF86694B),
    fabEnd = Color(0xFF6B5238),
    onFab = Color.White,
    summaryStart = Color(0xFF3F6758),
    summaryEnd = Color(0xFF2A4A3E),
    heroA = Color(0xFFEFE9DC),
    heroB = Color(0xFFFBF7EF),
    heroC = Color(0xFFE6EDE5),
    bannerBg = Color(0xFF40584D),
    barStart = Color(0xFF587A6A),
    barEnd = Color(0xFF426152),
    overStart = Color(0xFFA84943),
    overEnd = Color(0xFF853733),
    pillSelectedBg = Color(0xFF6B5238),
    pillSelectedText = Color.White,
)

fun paletteOf(theme: AppTheme): ThemePalette = when (theme) {
    AppTheme.MIDNIGHT -> MidnightPalette
    AppTheme.WARM_NIGHT -> WarmNightPalette
    AppTheme.FOREST -> ForestPalette
    AppTheme.GRAPHITE -> GraphitePalette
    AppTheme.PAPER -> PaperPalette
}

private val paletteState = mutableStateOf(MidnightPalette)

/** 切换全局配色：所有读取下面取色器的页面会立即重组 */
fun applyAppTheme(theme: AppTheme) {
    val p = paletteOf(theme)
    if (paletteState.value != p) paletteState.value = p
}

private val currentPalette: ThemePalette
    get() = paletteState.value

// ---------- 全 App 动态取色（读取 snapshot state，切换配色立即生效） ----------
val Bg: Color get() = currentPalette.bg
val SurfaceC: Color get() = currentPalette.surface
val Surface2C: Color get() = currentPalette.surface2
val Surface3C: Color get() = currentPalette.surface3
val LineC: Color get() = currentPalette.line
val LineSoftC: Color get() = currentPalette.lineSoft
val PrimaryC: Color get() = currentPalette.primary
val OnPrimaryC: Color get() = currentPalette.onPrimary
val GreenC: Color get() = currentPalette.green
val RedC: Color get() = currentPalette.red
val OnDangerC: Color get() = currentPalette.onRed
val AmberC: Color get() = currentPalette.amber
val TextMainC: Color get() = currentPalette.textMain
val TextDimC: Color get() = currentPalette.textDim
val TextFaintC: Color get() = currentPalette.textFaint

// 各页面顶部氛围光
val GlowIndigo: Color get() = currentPalette.glowIndigo
val GlowTeal: Color get() = currentPalette.glowTeal
val GlowWarm: Color get() = currentPalette.glowWarm
val GlowNavy: Color get() = currentPalette.glowNavy

// 记一笔页 / 底部悬浮按钮专用取色
val EditorGlowC: Color get() = currentPalette.editorGlow
val KeyBgC: Color get() = currentPalette.keyCellBg
val KeyPressedC: Color get() = currentPalette.keyCellPressed
val KeyPrimaryC: Color get() = currentPalette.keyPrimary
val OnKeyPrimaryC: Color get() = currentPalette.onKeyPrimary
val KeyPrimaryPressedC: Color get() = currentPalette.keyPrimaryPressed
val FabStartC: Color get() = currentPalette.fabStart
val FabEndC: Color get() = currentPalette.fabEnd
val OnFabC: Color get() = currentPalette.onFab

// 始终为深色底板的卡片（账单汇总 / 预算横幅）与资产总览卡
val SummaryStartC: Color get() = currentPalette.summaryStart
val SummaryEndC: Color get() = currentPalette.summaryEnd
val HeroAC: Color get() = currentPalette.heroA
val HeroBC: Color get() = currentPalette.heroB
val HeroCC: Color get() = currentPalette.heroC
val BannerBgC: Color get() = currentPalette.bannerBg
val BarStartC: Color get() = currentPalette.barStart
val BarEndC: Color get() = currentPalette.barEnd
val OverStartC: Color get() = currentPalette.overStart
val OverEndC: Color get() = currentPalette.overEnd

// 胶囊分段选择
val PillSelectedBgC: Color get() = currentPalette.pillSelectedBg
val PillSelectedTextC: Color get() = currentPalette.pillSelectedText
val IsLightTheme: Boolean get() = currentPalette.isLight

@Composable
fun QingZhangTheme(theme: AppTheme = AppTheme.MIDNIGHT, content: @Composable () -> Unit) {
    val palette = paletteOf(theme)
    SideEffect { applyAppTheme(theme) }
    val scheme = if (palette.isLight) {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            secondary = palette.green,
            onSecondary = Color.White,
            background = palette.bg,
            onBackground = palette.textMain,
            surface = palette.surface,
            onSurface = palette.textMain,
            surfaceVariant = palette.surface2,
            onSurfaceVariant = palette.textDim,
            outline = palette.line,
            error = palette.red,
            onError = palette.onRed,
        )
    } else {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            secondary = palette.green,
            onSecondary = Color.Black,
            background = palette.bg,
            onBackground = palette.textMain,
            surface = palette.surface,
            onSurface = palette.textMain,
            surfaceVariant = palette.surface2,
            onSurfaceVariant = palette.textDim,
            outline = palette.line,
            error = palette.red,
            onError = palette.onRed,
        )
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = Typography(
            bodyMedium = TextStyle(fontSize = 14.sp, color = palette.textMain),
            bodySmall = TextStyle(fontSize = 12.sp, color = palette.textDim),
            titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = palette.textMain),
            titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = palette.textMain),
        ),
        content = content,
    )
}

fun Long.toComposeColor(): Color = Color(this.toULong() shl 32) // 0xFFRRGGBB -> opaque

/** 页面背景：底色 + 顶部一抹渐变氛围光（随配色变化） */
@Composable
fun ScreenGlow(accent: Color, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Bg)
            .background(
                Brush.verticalGradient(
                    0f to accent.copy(alpha = 0.60f),
                    0.36f to accent.copy(alpha = 0.12f),
                    0.55f to Bg.copy(alpha = 0f),
                    1f to Bg.copy(alpha = 0f),
                )
            ),
        content = content,
    )
}