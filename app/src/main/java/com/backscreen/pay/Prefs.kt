package com.backscreen.pay

import android.content.Context

/** 极简偏好存储：投放通知开关 + 自动检查更新开关。 */
object Prefs {

    private const val FILE = "app"
    private const val KEY_NOTIFY = "notify_on_launch"
    private const val KEY_NOTIF_ASKED = "notif_asked"
    private const val KEY_AUTO_UPDATE = "auto_check_update"
    private const val KEY_HELP_SHOWN = "help_shown"

    /** 投放完成后发通知：默认开。 */
    fun notifyOnLaunch(ctx: Context): Boolean =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_NOTIFY, true)

    fun setNotifyOnLaunch(ctx: Context, value: Boolean) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY_NOTIFY, value).apply()
    }

    /** 自动检查更新：默认开着。 */
    fun autoCheckUpdate(ctx: Context): Boolean =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_AUTO_UPDATE, true)

    fun setAutoCheckUpdate(ctx: Context, value: Boolean) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY_AUTO_UPDATE, value).apply()
    }

    /** 使用说明是不是已经自动弹过一次（第一次打开软件时弹一次）。 */
    fun helpShown(ctx: Context): Boolean =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_HELP_SHOWN, false)

    fun setHelpShown(ctx: Context) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY_HELP_SHOWN, true).apply()
    }

    /** 通知权限是不是已经自动申请过一次。 */
    fun notifAsked(ctx: Context): Boolean =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_NOTIF_ASKED, false)

    fun setNotifAsked(ctx: Context) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY_NOTIF_ASKED, true).apply()
    }
}
