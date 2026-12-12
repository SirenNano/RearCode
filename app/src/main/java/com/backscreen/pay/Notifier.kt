package com.backscreen.pay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.util.Log

/** 投放完成后弹一条普通通知（超级岛走不通，原因见 notes/backscreen-pay.md）。 */
object Notifier {

    const val TAG = "BackPay"
    private const val CHANNEL_ID = "backscreen_pay_done"
    private const val NOTIFY_ID = 2001
    private const val HOLD_MS = 4_000L

    fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "投放提示", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
    }

    /** 投放成功后弹一条，几秒后自己消失。返回 null 表示成功。 */
    fun notifyLaunched(
        ctx: Context,
        title: String = "已投放背屏付款码",
        content: String = "付款码已在背屏显示",
    ): String? = try {
        ensureChannel(ctx)
        val n = Notification.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(content)
            .setShowWhen(false)
            .setAutoCancel(true)
            .setTimeoutAfter(HOLD_MS)
            .build()
        ctx.getSystemService(NotificationManager::class.java).notify(NOTIFY_ID, n)
        null
    } catch (t: Throwable) {
        Log.w(TAG, "通知发不出去：${t.javaClass.simpleName}: ${t.message}")
        "${t.javaClass.simpleName}: ${t.message}"
    }

    fun cancel(ctx: Context) {
        try {
            ctx.getSystemService(NotificationManager::class.java).cancel(NOTIFY_ID)
        } catch (_: Throwable) {
        }
    }
}
