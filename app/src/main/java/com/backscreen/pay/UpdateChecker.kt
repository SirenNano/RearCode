package com.backscreen.pay

import android.content.Context
import android.os.Build
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * 去 GitHub 查最新 release。
 *
 * 规则（跟产品要求一致）：
 * - 只在**用户打开这个应用**时检查；小组件投放那条路径完全不检查。
 * - 自动检查：默认开，**每周（7 天）第一次打开**才查一次；关掉就再也不自动查。
 * - 手动检查：随时可点。
 *
 * 发布前把 [OWNER] / [REPO] 填上；没填时 [configured] 为 false，界面会退化（按钮变灰）。
 */
object UpdateChecker {

    const val OWNER = "SirenNano"   // ← GitHub 用户名
    const val REPO = "RearCode"     // ← 仓库名

    val configured: Boolean get() = OWNER.isNotBlank() && REPO.isNotBlank()

    private const val AUTO_INTERVAL_MS = 7L * 24 * 60 * 60 * 1000
    private const val API = "https://api.github.com/repos/%s/%s/releases/latest"

    data class Result(
        val ok: Boolean,
        val latestTag: String? = null,
        val hasUpdate: Boolean = false,
        val error: String? = null,
        val changelog: String? = null,
        val releaseUrl: String? = null,
        val checkedAt: Long = 0L,
    )

    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences("update", Context.MODE_PRIVATE)

    /** 上次检查（手动或自动都算），用于「上次检查 xx」。 */
    fun lastCheckTime(ctx: Context): Long = prefs(ctx).getLong("last_any", 0L)

    /** 上次**自动**检查，用来判断这周查过没有。 */
    private fun lastAutoCheckTime(ctx: Context): Long = prefs(ctx).getLong("last_auto", 0L)

    fun cachedTag(ctx: Context): String? = prefs(ctx).getString("tag", null)

    fun cachedChangelog(ctx: Context): String? = prefs(ctx).getString("changelog", null)

    fun cachedUrl(ctx: Context): String? = prefs(ctx).getString("url", null)

    /** 上次检查失败的原因（成功时清空）。用来让「检查失败」在重开应用后还留在界面上。 */
    fun lastError(ctx: Context): String = prefs(ctx).getString("last_error", "").orEmpty()

    /** 这周是不是该自动查一次了。 */
    fun shouldAutoCheck(ctx: Context): Boolean {
        if (!configured) return false
        if (!Prefs.autoCheckUpdate(ctx)) return false
        return System.currentTimeMillis() - lastAutoCheckTime(ctx) >= AUTO_INTERVAL_MS
    }

    /** 当前安装版本 */
    fun currentVersion(ctx: Context): String = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?"
    } catch (t: Throwable) {
        "?"
    }

    /** 阻塞查一次，必须放子线程。 */
    fun check(ctx: Context, auto: Boolean = false): Result {
        if (!configured) return Result(false, error = "尚未配置仓库")
        val now = System.currentTimeMillis()
        return try {
            val conn = (URL(String.format(API, OWNER, REPO)).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "BackScreenPay/${currentVersion(ctx)} (Android ${Build.VERSION.RELEASE})")
            }
            val code = conn.responseCode
            val body = if (code in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                ""
            }
            conn.disconnect()
            if (body.isBlank()) {
                val msg = if (code == 404) "仓库不存在" else "请求失败：HTTP $code"
                prefs(ctx).edit().putLong("last_any", now).putString("last_error", msg).apply()
                return Result(false, error = msg, checkedAt = now)
            }
            val json = JSONObject(body)
            val tag = json.optString("tag_name").takeIf { it.isNotBlank() }
            val changelog = json.optString("body").takeIf { it.isNotBlank() }
            val url = json.optString("html_url").takeIf { it.isNotBlank() }
                ?: if (tag != null) "https://github.com/$OWNER/$REPO/releases/tag/$tag" else null
            prefs(ctx).edit()
                .putLong("last_any", now)
                .putString("last_error", "")
                .putString("tag", tag)
                .putString("changelog", changelog)
                .putString("url", url)
                .apply()
            if (auto) prefs(ctx).edit().putLong("last_auto", now).apply()
            Result(
                ok = true,
                latestTag = tag,
                hasUpdate = isNewer(tag, currentVersion(ctx)),
                changelog = changelog,
                releaseUrl = url,
                checkedAt = now,
            )
        } catch (t: Throwable) {
            val msg = netError(t)
            prefs(ctx).edit().putLong("last_any", now).putString("last_error", msg).apply()
            Result(false, error = msg, checkedAt = now)
        }
    }

    /** 把网络异常翻译成能看懂的话（这些是「根本没拿到 HTTP 响应」的情况）。 */
    private fun netError(t: Throwable): String = when (t) {
        is java.net.UnknownHostException -> "无法连接 GitHub"
        is java.net.SocketTimeoutException -> "连接超时"
        is java.net.ConnectException -> "连接被拒绝"
        is javax.net.ssl.SSLException -> "TLS 连接失败"
        else -> t.javaClass.simpleName
    }

    /** 自动检查失败也要记一笔，否则每次打开都重试。 */
    fun markAutoChecked(ctx: Context) {
        prefs(ctx).edit().putLong("last_auto", System.currentTimeMillis()).apply()
    }

    /** "v2.1.0" vs "2.0" → true 表示远端更新 */
    fun isNewer(remote: String?, current: String?): Boolean {
        if (remote.isNullOrBlank() || current.isNullOrBlank()) return false
        val a = parse(remote)
        val b = parse(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun parse(v: String): List<Int> =
        v.trim().removePrefix("v").removePrefix("V")
            .split(".", "-", "_", "+")
            .mapNotNull { it.takeWhile { c -> c.isDigit() }.toIntOrNull() }
}
