package com.qingzhang.ledger

import android.app.Activity
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.qingzhang.ledger.ui.Bg
import com.qingzhang.ledger.ui.EditorScreen
import com.qingzhang.ledger.ui.IsLightTheme
import com.qingzhang.ledger.ui.QingZhangTheme

/**
 * 桌面小组件使用的轻量记账页：
 * 复用 App 内「记一笔」界面，不加载主界面与底部导航；保存、取消或返回后直接 finish 回到桌面。
 */
class QuickRecordActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialCategoryId = intent?.getStringExtra(EXTRA_CATEGORY_ID)
        setContent {
            val vm = (application as QingZhangApp).viewModel
            val data by vm.data.collectAsState()
            QingZhangTheme(theme = data.theme) {
                val view = LocalView.current
                val bg = Bg
                val light = IsLightTheme
                SideEffect {
                    val window = (view.context as? Activity)?.window ?: return@SideEffect
                    window.statusBarColor = bg.toArgb()
                    window.navigationBarColor = bg.toArgb()
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = light
                    controller.isAppearanceLightNavigationBars = light
                }
                Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                    EditorScreen(
                        vm = vm,
                        txnId = null,
                        onBack = { finish() },
                        onManageCategories = {
                            Toast.makeText(
                                this@QuickRecordActivity,
                                "请打开轻账，在「设置 → 分类管理」中调整分类",
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        initialCategoryId = initialCategoryId,
                    )
                }
            }
        }
    }

    companion object {
        const val EXTRA_CATEGORY_ID = "com.qingzhang.ledger.extra.QUICK_CATEGORY_ID"
    }
}