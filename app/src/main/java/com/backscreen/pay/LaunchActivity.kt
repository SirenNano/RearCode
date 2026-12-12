package com.backscreen.pay

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.util.Log
import android.widget.Toast
import java.io.InputStream
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

// ==========================================================================
//  要改目标就改这几行：背屏 display 编号 / 支付宝包名 / Activity 名 / 超时
// ==========================================================================
private const val TAG = "BackPay"
private const val TARGET_DISPLAY_ID = 1
private const val ALIPAY_PACKAGE = "com.eg.android.AlipayGphone"
private const val ALIPAY_QUICKPAY_ACTIVITY = "com.alipay.mobile.onsitepay.xiaomi.XiaomiQuickpayActivity"
private const val SU_TIMEOUT_MS = 3_000L

/** 失败时让那句 Toast 显示完再退出（Toast.LENGTH_SHORT 约 2 秒）。 */
private const val TOAST_HOLD_MS = 2_300L

/** 成功时给系统一点时间收尾，然后杀掉自己。 */
private const val KILL_DELAY_MS = 120L

/**
 * 兜底闹钟：`Runtime.exec("su")` 本身可能阻塞（su 在等 KSU 授权时，exec 不返回），
 * 到点无条件杀自己，绝不留一个卡死的进程。
 */
private const val HARD_EXIT_MS = 6_000L

/**
 * 小组件点进来的入口。**不是界面**：主题是 Theme.NoDisplay，不创建窗口。
 *
 * 流程：onCreate 第一行就 finish() → 后台线程跑 su → 成功才弹一条「已投放」通知
 *      → 失败弹一句 Toast → 杀掉自己。
 */
class LaunchActivity : Activity() {

    private val main = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 第一步就把自己收掉：不留窗口、不留任务、不留"打开过的页面"
        finish()

        // 兜底：su 卡在授权上时 exec 不返回，靠这个闹钟保证进程一定会死
        main.postDelayed({ killSelf() }, HARD_EXIT_MS)

        val appContext = applicationContext
        thread(name = "quickpay") {
            val command = buildCommand()
            val result = runSu(command)

            if (result.ok && Prefs.notifyOnLaunch(appContext)) {
                // 只有「投放成功」且用户打开了通知开关才提示
                Notifier.notifyLaunched(appContext)
            }

            main.post { finishUp(result) }
        }
    }

    /** 收尾：失败先给一句小提示，然后杀进程；成功直接走。 */
    private fun finishUp(result: LaunchResult) {
        if (!result.ok) {
            try {
                Toast.makeText(applicationContext, result.message, Toast.LENGTH_SHORT).show()
            } catch (t: Throwable) {
                Log.w(TAG, "Toast 弹不出来：${t.javaClass.simpleName}")
            }
            main.postDelayed({ killSelf() }, TOAST_HOLD_MS)
        } else {
            main.postDelayed({ killSelf() }, KILL_DELAY_MS)
        }
    }

    private fun killSelf() {
        try {
            Process.killProcess(Process.myPid())
        } catch (t: Throwable) {
            Log.w(TAG, "杀进程失败：${t.javaClass.simpleName}")
        }
    }

    /**
     * 不加 --activity-new-task / --activity-clear-top（加了没反应），
     * 也不加 --activity-exclude-from-recents（照双击电源键的原样行为）。
     */
    private fun buildCommand(): String =
        "am start --display $TARGET_DISPLAY_ID -n $ALIPAY_PACKAGE/$ALIPAY_QUICKPAY_ACTIVITY"

    private fun runSu(command: String): LaunchResult {
        val process = try {
            Runtime.getRuntime().exec(arrayOf("su", "-c", command))
        } catch (t: Throwable) { // su 不存在 / 被系统拦住
            Log.w(TAG, "su 起不来：${t.javaClass.simpleName} ${t.message}")
            return LaunchResult(false, "没拿到 root 权限，付款码没唤起")
        }

        val finished = try {
            process.waitFor(SU_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            false
        }

        if (!finished) {
            process.destroy()
            Log.w(TAG, "su 超时 ${SU_TIMEOUT_MS}ms，放弃：$command")
            return LaunchResult(false, "root 授权没等到，付款码没唤起")
        }

        val exitCode = try {
            process.exitValue()
        } catch (t: Throwable) {
            -1
        }
        val stdout = drain(process.inputStream)
        val stderr = drain(process.errorStream)
        Log.i(TAG, "su exit=$exitCode stdout=$stdout stderr=$stderr cmd=$command")

        return when {
            exitCode == 0 -> LaunchResult(true, "")
            stderr.contains("denied", true) || stdout.contains("denied", true) ||
                stderr.contains("not allowed", true) ->
                LaunchResult(false, "没拿到 root 权限，付款码没唤起")
            else -> LaunchResult(false, "唤起失败，检查下支付宝")
        }
    }

    /** 进程已经结束了，管道不会阻塞；只取一小段，日志够看就行。 */
    private fun drain(source: InputStream?): String = try {
        source?.bufferedReader()?.use { it.readText() }?.trim()?.take(400) ?: ""
    } catch (t: Throwable) {
        ""
    }

    private data class LaunchResult(val ok: Boolean, val message: String)
}
