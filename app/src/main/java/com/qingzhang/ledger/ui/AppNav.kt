package com.qingzhang.ledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.qingzhang.ledger.AppViewModel
import java.time.YearMonth

private data class TabItem(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    TabItem("overview", "概览", Icons.Filled.Home),
    TabItem("bills", "流水", Icons.AutoMirrored.Filled.List),
    TabItem("bill", "账单", Icons.Outlined.PieChart),
    TabItem("settings", "设置", Icons.Outlined.Settings),
)

@Composable
fun AppNav(vm: AppViewModel) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = tabs.any { it.route == route }

    // 底部 Tab 切换：始终回到概览根节点后再进入目标 Tab，
    // 不使用 saveState / restoreState，避免从概览跳入账单/设置后点「概览」仍停留在子页面。
    val selectTab: (String) -> Unit = { target ->
        if (route != target) {
            if (target == "overview") {
                if (!nav.popBackStack("overview", inclusive = false)) {
                    nav.navigate("overview") { launchSingleTop = true }
                }
            } else {
                nav.navigate(target) {
                    popUpTo("overview") { inclusive = false }
                    launchSingleTop = true
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg),
        containerColor = Bg,
        bottomBar = {
            if (showBar) {
                // 底部功能栏：贴底通栏（缩减上下留白），中间大号圆形「记一笔」按钮上凸突出
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                ) {
                    // 通栏横条：高 60dp，顶部一条细分隔线；拦截空白区域点击，避免点到底部被遮住的列表
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(60.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            )
                            .background(Surface2C),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(LineC),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            tabs.take(2).forEach { tab ->
                                TabNavItem(
                                    tab = tab,
                                    selected = route == tab.route,
                                    onClick = { selectTab(tab.route) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            // 中间给「记一笔」大按钮留出位置（按钮本体在下方叠放）
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(60.dp),
                            )
                            tabs.drop(2).forEach { tab ->
                                TabNavItem(
                                    tab = tab,
                                    selected = route == tab.route,
                                    onClick = { selectTab(tab.route) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    // 居中的「记一笔」大号圆形主按钮：凸出栏顶约 22dp，紫蓝渐变 + 光晕
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .width(86.dp)
                            .height(88.dp)
                            .clickable { nav.navigate("editor") { launchSingleTop = true } },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .shadow(
                                    elevation = 10.dp,
                                    shape = CircleShape,
                                    clip = false,
                                    ambientColor = PrimaryC,
                                    spotColor = PrimaryC,
                                )
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(FabStartC, FabEndC)
                                    )
                                )
                                .border(2.dp, Surface2C, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Outlined.Add,
                                contentDescription = "记一笔",
                                tint = OnFabC,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "记一笔",
                            color = PrimaryC,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        },
    ) { inner ->
        // 带底部栏的页面不再由 Scaffold 预留底部空白：内容绘制到底栏下方，
        // 悬浮「记一笔」按钮上方的 28dp 区域透出列表内容；各页面用 bottomInset 自行补足滚动留白。
        val bottomBarInset = inner.calculateBottomPadding()
        Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = nav,
            startDestination = "overview",
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (showBar) {
                        Modifier.padding(top = inner.calculateTopPadding())
                    } else {
                        Modifier.padding(inner)
                    }
                ),
        ) {
            composable("overview") {
                OverviewScreen(
                    vm = vm,
                    onOpenTxn = { id -> nav.navigate("detail/$id") },
                    onBill = {
                        val now = YearMonth.now()
                        nav.navigate("bill_month/${now.year}/${now.monthValue}")
                    },
                    onSettings = { nav.navigate("settings") },
                    bottomInset = bottomBarInset,
                    onStartBookkeeping = { nav.navigate("editor") },
                )
            }
            composable("bills") {
                BillsScreen(
                    vm = vm,
                    onOpenTxn = { id -> nav.navigate("detail/$id") },
                    onSearch = { nav.navigate("search") },
                    onCalendar = { nav.navigate("calendar") },
                    onEdit = { id -> nav.navigate("editor?txnId=$id") },
                    bottomInset = bottomBarInset,
                )
            }
            composable("bill") {
                BillScreen(
                    vm = vm,
                    onOpenMonth = { ym -> nav.navigate("bill_month/${ym.year}/${ym.monthValue}") },
                    bottomInset = bottomBarInset,
                )
            }
            composable(
                route = "bill_month/{year}/{month}",
                arguments = listOf(
                    navArgument("year") { type = NavType.IntType },
                    navArgument("month") { type = NavType.IntType },
                ),
            ) { entry ->
                val y = entry.arguments?.getInt("year") ?: YearMonth.now().year
                val m = entry.arguments?.getInt("month") ?: YearMonth.now().monthValue
                BillMonthScreen(
                    vm = vm,
                    year = y,
                    month = m,
                    onBack = { nav.popBackStack() },
                    onOpenTxn = { id -> nav.navigate("detail/$id") },
                )
            }
            composable("settings") {
                SettingsScreen(
                    vm = vm,
                    onAccounts = { nav.navigate("accounts") },
                    onCategories = { nav.navigate("categories") },
                    onTrash = { nav.navigate("trash") },
                    onMigrate = { nav.navigate("migrate") },
                    onMortgage = { nav.navigate("mortgage") },
                    onGifts = { nav.navigate("gifts") },
                    onOnlineUpdate = { nav.navigate("update") },
                    bottomInset = bottomBarInset,
                )
            }
            composable("search") {
                SearchScreen(vm = vm, onBack = { nav.popBackStack() }, onOpenTxn = { id -> nav.navigate("detail/$id") })
            }
            composable("calendar") {
                CalendarScreen(vm = vm, onBack = { nav.popBackStack() }, onOpenTxn = { id -> nav.navigate("detail/$id") })
            }
            composable("trash") {
                TrashScreen(vm = vm, onBack = { nav.popBackStack() })
            }
            composable("migrate") {
                MigrateScreen(vm = vm, onBack = { nav.popBackStack() })
            }
            composable("mortgage") {
                MortgageScreen(onBack = { nav.popBackStack() })
            }
            composable("gifts") {
                GiftBookScreen(vm = vm, onBack = { nav.popBackStack() })
            }
            composable("update") {
                OnlineUpdateScreen(vm = vm, onBack = { nav.popBackStack() })
            }
            composable("accounts") {
                AccountsScreen(vm = vm, onBack = { nav.popBackStack() })
            }
            composable("categories") {
                CategoriesScreen(vm = vm, onBack = { nav.popBackStack() })
            }
            composable(
                route = "editor?txnId={txnId}",
                arguments = listOf(
                    navArgument("txnId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
            ) { entry ->
                EditorScreen(
                    vm = vm,
                    txnId = entry.arguments?.getString("txnId"),
                    onBack = { nav.popBackStack() },
                    onManageCategories = { nav.navigate("categories") },
                )
            }
            composable(
                route = "detail/{txnId}",
                arguments = listOf(navArgument("txnId") { type = NavType.StringType }),
            ) { entry ->
                val id = entry.arguments?.getString("txnId") ?: ""
                DetailScreen(
                    vm = vm,
                    txnId = id,
                    onBack = { nav.popBackStack() },
                    onEdit = { nav.navigate("editor?txnId=$id") },
                )
            }
        }
        UpdateCompletionHost(
            vm = vm,
            onOpenUpdateScreen = {
                if (nav.currentDestination?.route != "update") nav.navigate("update")
            },
        )
        }
    }
}

@Composable
private fun TabNavItem(
    tab: TabItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 参考样式：去掉选中胶囊底，仅用主色高亮图标；未选中为灰色
    Column(
        modifier = modifier
            .height(60.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            tab.icon,
            contentDescription = tab.label,
            tint = if (selected) PrimaryC else TextDimC,
            modifier = Modifier.size(23.dp),
        )
        Spacer(Modifier.height(3.dp))
        Text(
            tab.label,
            color = TextDimC,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}