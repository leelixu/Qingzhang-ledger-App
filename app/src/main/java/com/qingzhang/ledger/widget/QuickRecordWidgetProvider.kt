package com.qingzhang.ledger.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.qingzhang.ledger.QuickRecordActivity
import com.qingzhang.ledger.R
import com.qingzhang.ledger.data.AppData
import com.qingzhang.ledger.data.AppTheme
import com.qingzhang.ledger.data.Category
import com.qingzhang.ledger.data.LedgerStore
import com.qingzhang.ledger.data.SeedData
import com.qingzhang.ledger.data.TxnType
import com.qingzhang.ledger.ui.paletteOf
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 2×2 桌面小组件「轻账 · 快捷记一笔」。
 * 纯标准 AppWidget（RemoteViews），不依赖 ColorOS 私有接口；配色与数据跟随 App 当前账本。
 */
class QuickRecordWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        val data = try {
            LedgerStore(context).load()
        } catch (_: Exception) {
            SeedData.default()
        }
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, buildWidgetViews(context, data))
        }
    }

    companion object {
        private const val REQ_MAIN = 100
        private const val REQ_CATEGORY_BASE = 200
        private val CHIP_IDS = intArrayOf(R.id.widget_cat_0, R.id.widget_cat_1, R.id.widget_cat_2)

        /** 优先取「餐饮 / 交通 / 购物」三个支出分类；被改名或删除时按顺序回退到其它可用支出分类 */
        fun pickQuickCategories(data: AppData): List<Category> {
            val expense = data.categories.filter { it.type == TxnType.EXPENSE }
            val picked = mutableListOf<Category>()
            listOf("餐饮", "交通", "购物").forEach { preferredName ->
                expense.firstOrNull { it.name == preferredName && it !in picked }?.let { picked += it }
            }
            expense.forEach { c ->
                if (picked.size < 3 && c !in picked) picked += c
            }
            return picked.take(3)
        }

        fun buildWidgetViews(context: Context, data: AppData): RemoteViews {
            val palette = paletteOf(data.theme)
            val views = RemoteViews(context.packageName, R.layout.widget_qingzhang)

            views.setInt(R.id.widget_root, "setBackgroundResource", widgetBgRes(data.theme))
            views.setInt(R.id.widget_add_btn, "setBackgroundResource", widgetBtnRes(data.theme))
            CHIP_IDS.forEach { id ->
                views.setInt(id, "setBackgroundResource", widgetChipRes(data.theme))
            }

            views.setTextColor(R.id.widget_brand, palette.textMain.toArgb())
            views.setTextColor(R.id.widget_today_count, palette.textDim.toArgb())
            views.setTextColor(R.id.widget_add_btn, palette.onPrimary.toArgb())
            CHIP_IDS.forEach { id -> views.setTextColor(id, palette.textMain.toArgb()) }

            val today = LocalDate.now()
            val zone = ZoneId.systemDefault()
            val todayCount = data.txns.count {
                Instant.ofEpochMilli(it.timeMillis).atZone(zone).toLocalDate() == today
            }
            views.setTextViewText(R.id.widget_today_count, context.getString(R.string.widget_today_count, todayCount))

            val quickCategories = pickQuickCategories(data)
            CHIP_IDS.forEachIndexed { index, id ->
                val category = quickCategories.getOrNull(index)
                if (category == null) {
                    views.setViewVisibility(id, View.GONE)
                } else {
                    views.setViewVisibility(id, View.VISIBLE)
                    views.setTextViewText(id, "${category.emoji}${category.name}")
                    views.setOnClickPendingIntent(id, quickPendingIntent(context, REQ_CATEGORY_BASE + index, category.id))
                }
            }
            views.setOnClickPendingIntent(R.id.widget_add_btn, quickPendingIntent(context, REQ_MAIN, null))
            return views
        }

        /** 刷新所有已添加的小组件实例；App 内任意一次落盘（记账、删除、主题切换、导入等）后调用 */
        fun updateAll(context: Context, data: AppData? = null) {
            try {
                val appContext = context.applicationContext
                val manager = AppWidgetManager.getInstance(appContext) ?: return
                val ids = manager.getAppWidgetIds(ComponentName(appContext, QuickRecordWidgetProvider::class.java))
                if (ids.isEmpty()) return
                val snapshot = data ?: LedgerStore(appContext).load()
                ids.forEach { id ->
                    manager.updateAppWidget(id, buildWidgetViews(appContext, snapshot))
                }
            } catch (_: Exception) {
                // 小组件刷新失败不影响主流程记账与落盘
            }
        }

        private fun quickPendingIntent(context: Context, requestCode: Int, categoryId: String?): PendingIntent {
            val intent = Intent(context, QuickRecordActivity::class.java).apply {
                action = "com.qingzhang.ledger.action.QUICK_RECORD"
                data = Uri.parse("qingzhang://quick-record/" + (categoryId ?: "any"))
                if (categoryId != null) {
                    putExtra(QuickRecordActivity.EXTRA_CATEGORY_ID, categoryId)
                }
                // 独立任务栈：快捷记账页关闭/保存后直接回到桌面，不露出 App 主界面
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun widgetBgRes(theme: AppTheme): Int = when (theme) {
            AppTheme.MIDNIGHT -> R.drawable.widget_bg_midnight
            AppTheme.WARM_NIGHT -> R.drawable.widget_bg_warm
            AppTheme.FOREST -> R.drawable.widget_bg_forest
            AppTheme.GRAPHITE -> R.drawable.widget_bg_graphite
            AppTheme.PAPER -> R.drawable.widget_bg_paper
        }

        private fun widgetBtnRes(theme: AppTheme): Int = when (theme) {
            AppTheme.MIDNIGHT -> R.drawable.widget_btn_midnight
            AppTheme.WARM_NIGHT -> R.drawable.widget_btn_warm
            AppTheme.FOREST -> R.drawable.widget_btn_forest
            AppTheme.GRAPHITE -> R.drawable.widget_btn_graphite
            AppTheme.PAPER -> R.drawable.widget_btn_paper
        }

        private fun widgetChipRes(theme: AppTheme): Int = when (theme) {
            AppTheme.MIDNIGHT -> R.drawable.widget_chip_midnight
            AppTheme.WARM_NIGHT -> R.drawable.widget_chip_warm
            AppTheme.FOREST -> R.drawable.widget_chip_forest
            AppTheme.GRAPHITE -> R.drawable.widget_chip_graphite
            AppTheme.PAPER -> R.drawable.widget_chip_paper
        }
    }
}