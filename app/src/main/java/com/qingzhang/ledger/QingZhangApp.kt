package com.qingzhang.ledger

import android.app.Application
import com.qingzhang.ledger.widget.QuickRecordWidgetProvider

/**
 * 进程级共享的 AppViewModel：
 * 主界面与桌面小组件打开的「快捷记一笔」共用同一份内存账本，
 * 避免后台 Activity 里的旧数据在稍后写回时覆盖刚记的流水。
 */
class QingZhangApp : Application() {
    val viewModel: AppViewModel by lazy {
        AppViewModel(this).also { vm ->
            // 冷启动时顺便同步一次桌面小组件（例如跨天后「今日 N 笔」归零、或主题/数据已在别处更新）
            QuickRecordWidgetProvider.updateAll(this, vm.data.value)
        }
    }
}