package com.backscreen.pay

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/**
 * 三个小组件共用的逻辑：整块区域都是点击热区，点下去拉起同一个透明入口 [LaunchActivity]。
 * 子类只管换布局。
 */
abstract class BaseQuickPayWidget : AppWidgetProvider() {

    protected abstract val layoutRes: Int

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { widgetId ->
            appWidgetManager.updateAppWidget(widgetId, buildViews(context))
        }
    }

    private fun buildViews(context: Context): RemoteViews {
        val views = RemoteViews(context.packageName, layoutRes)
        views.setOnClickPendingIntent(R.id.widget_root, launchPendingIntent(context))
        return views
    }

    private fun launchPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, LaunchActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

/**
 * 图标式 1x1：蓝底 + 那几条线，就是 App 图标那张脸。
 * 给用「无字模式」桌面的人——那种桌面没有应用名，图标式更齐。
 */
class QuickCodeWidget : BaseQuickPayWidget() {
    override val layoutRes: Int
        get() = R.layout.widget_quick_code
}

/**
 * 手机背面 1x1：一台手机的背（蓝）+ 背上那块屏（白底二维码）。
 * 一眼能看出是「背屏」这件事，而不是一个方图标。
 */
class QuickCodePhoneWidget : BaseQuickPayWidget() {
    override val layoutRes: Int
        get() = R.layout.widget_phone
}



/**
 * 玻璃版 2x1：半透明深色卡片铺满两格宽（贴边），二维码方块在左、文字紧随。
 * 组件做不了实时模糊，这里用半透明底 + 半透明白描边模拟玻璃质感。
 */
class QuickCodeGlassWidget : BaseQuickPayWidget() {
    override val layoutRes: Int
        get() = R.layout.widget_glass
}

/**
 * 玻璃版（镜像）2x1：文字在左并右对齐、二维码方块在右，其余参数与左图版一致。
 */
class QuickCodeGlassMirrorWidget : BaseQuickPayWidget() {
    override val layoutRes: Int
        get() = R.layout.widget_glass_mirror
}