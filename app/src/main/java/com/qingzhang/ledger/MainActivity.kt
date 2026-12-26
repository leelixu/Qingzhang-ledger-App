package com.qingzhang.ledger

import android.app.Activity
import android.os.Bundle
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
import com.qingzhang.ledger.ui.AppNav
import com.qingzhang.ledger.ui.Bg
import com.qingzhang.ledger.ui.IsLightTheme
import com.qingzhang.ledger.ui.QingZhangTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm = (application as QingZhangApp).viewModel
            val data by vm.data.collectAsState()
            QingZhangTheme(theme = data.theme) {
                val view = LocalView.current
                val bg = Bg
                val light = IsLightTheme
                // 状态栏 / 系统导航栏跟随当前配色，浅色主题下改为深色图标
                SideEffect {
                    val window = (view.context as? Activity)?.window ?: return@SideEffect
                    window.statusBarColor = bg.toArgb()
                    window.navigationBarColor = bg.toArgb()
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = light
                    controller.isAppearanceLightNavigationBars = light
                }
                Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                    AppNav(vm)
                }
            }
        }
    }
}