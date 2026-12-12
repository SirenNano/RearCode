package com.backscreen.pay

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.extra.SuperArrow
import top.yukonga.miuix.kmp.extra.SuperSwitch
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.defaultTextStyles
import top.yukonga.miuix.kmp.theme.lightColorScheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** KernelSU 首页那套配色（亮色浅绿 / 暗色深绿 + 亮绿徽章）。 */
private val CardGreenLight = Color(0xFFDFFAE4)
private val CardGreenDark = Color(0xFF1A3825)
private val AccentGreen = Color(0xFF36D167)
private val AccentRed = Color(0xFFE5484D)

/**
 * 点桌面图标打开主页面。
 * 版式和 KernelSU 首页对齐（Miuix TopAppBar 大标题 + 绿色状态卡 + 分组卡片）。
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val dark = androidx.compose.foundation.isSystemInDarkTheme()
            MiuixTheme(
                colors = if (dark) darkColorScheme() else lightColorScheme(),
                // 行小字（BasicComponent / SuperArrow / SuperSwitch 的 summary）统一比默认 14sp 小一号
                textStyles = defaultTextStyles(body2 = TextStyle(fontSize = 13.sp)),
            ) {
                AppScreen()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        bump.value++
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        // 用户点了「允许」才把开关打开
        if (requestCode == 1 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            Prefs.setNotifyOnLaunch(this, true)
        }
        bump.value++
    }

    companion object {
        /** 刷新信号：onResume / 权限回调时 +1，界面重读状态 */
        val bump = mutableStateOf(0)
    }
}

@Composable
private fun AppScreen() {
    val ctx = LocalContext.current
    val tick = MainActivity.bump.value
    val scope = rememberCoroutineScope()

    var rootOk by remember { mutableStateOf<Boolean?>(null) }
    var notifyOn by remember { mutableStateOf(Prefs.notifyOnLaunch(ctx)) }
    var autoUpdate by remember { mutableStateOf(Prefs.autoCheckUpdate(ctx)) }
    var updateSummary by remember { mutableStateOf(initialUpdateSummary(ctx)) }
    var checking by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<UpdateChecker.Result?>(null) }
    var showHelp by remember { mutableStateOf(false) }

    // 机型：先用 Build.MODEL 顶着，后台拿到「商用名」（ro.product.marketname）再换掉
    var model by remember { mutableStateOf("${Build.MANUFACTURER} ${Build.MODEL}".trim()) }
    val version = remember { UpdateChecker.currentVersion(ctx) }
    val scrollBehavior = MiuixScrollBehavior()

    LaunchedEffect(Unit) {
        val resolved = withContext(Dispatchers.IO) { deviceName() }
        if (resolved.isNotBlank()) model = resolved
        // 第一次打开：申请一次通知权限（投放通知默认是开的，没权限就收不到）
        if (!Prefs.notifAsked(ctx)) {
            Prefs.setNotifAsked(ctx)
            if (!hasNotif(ctx)) {
                (ctx as? android.app.Activity)?.let { requestNotif(it) }
            }
        }
        // 第一次打开软件时自动弹一次使用说明
        if (!Prefs.helpShown(ctx)) {
            showHelp = true
            Prefs.setHelpShown(ctx)
        }
    }

    LaunchedEffect(tick) {
        notifyOn = Prefs.notifyOnLaunch(ctx) && hasNotif(ctx)
        autoUpdate = Prefs.autoCheckUpdate(ctx)
        rootOk = null
        rootOk = withContext(Dispatchers.IO) { hasRoot() }
    }

    // 自动检查：页面先画出来，这里后台跑，需要提示时再弹窗（不阻塞界面）
    LaunchedEffect(tick) {
        if (UpdateChecker.shouldAutoCheck(ctx)) {
            val r = withContext(Dispatchers.IO) { UpdateChecker.check(ctx, auto = true) }
            if (r.ok) {
                updateSummary = summaryOf(r)
                if (r.hasUpdate) updateResult = r
            } else {
                UpdateChecker.markAutoChecked(ctx)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = "背屏付款码",
                largeTitle = "背屏付款码",
                color = MiuixTheme.colorScheme.surface,
                scrollBehavior = scrollBehavior,
                actions = {
                    IconButton(
                        onClick = { showHelp = true },
                        modifier = Modifier.padding(end = 6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HelpOutline,
                            contentDescription = "使用说明",
                            modifier = Modifier.size(24.dp),
                        )
                    }
                },
            )
        },
    ) { inner ->
        // 内容放得下就不挂滚动（不挂滚动就不会触发顶栏大标题收起，也不会有一滑就回弹的感觉）
        var viewportH by remember { mutableStateOf(0) }
        var contentH by remember { mutableStateOf(0) }
        val pageScroll = rememberScrollState()
        val scrollable = contentH > viewportH

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .onSizeChanged { viewportH = it.height },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (scrollable) {
                            Modifier
                                .nestedScroll(scrollBehavior.nestedScrollConnection)
                                .verticalScroll(pageScroll)
                        } else {
                            Modifier
                        }
                    )
                    .onSizeChanged { contentH = it.height }
                    .padding(horizontal = 12.dp)
                    .padding(top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            StatusCard(rootOk = rootOk, version = version, model = model)

            // ---------- 投放 ----------
            Card(modifier = Modifier.fillMaxWidth()) {
                SuperArrow(
                    title = "把付款码投放到背屏",
                    summary = "更推荐使用小组件投放",
                    startAction = { RowIcon(Icons.Filled.QrCodeScanner) },
                    onClick = { triggerPay(ctx) },
                )
                SuperSwitch(
                    checked = notifyOn,
                    onCheckedChange = { want ->
                        if (!want) {
                            Prefs.setNotifyOnLaunch(ctx, false)
                            notifyOn = false
                        } else if (hasNotif(ctx)) {
                            Prefs.setNotifyOnLaunch(ctx, true)
                            notifyOn = true
                        } else {
                            // 没权限：先申请，允许后由 onRequestPermissionsResult 打开
                            (ctx as? android.app.Activity)?.let { requestNotif(it) }
                        }
                    },
                    title = "投放完成后发送通知",
                    startAction = { RowIcon(Icons.Filled.NotificationsActive) },
                )
            }

            // ---------- 更新 ----------
            Card(modifier = Modifier.fillMaxWidth()) {
                SuperSwitch(
                    checked = autoUpdate,
                    onCheckedChange = { on ->
                        autoUpdate = on
                        Prefs.setAutoCheckUpdate(ctx, on)
                    },
                    title = "自动检查更新",
                    summary = if (autoUpdate) {
                        "每周第一次打开软件时会检查一次更新"
                    } else {
                        "打开软件时将不再检查更新"
                    },
                    startAction = { RowIcon(Icons.Filled.SystemUpdate) },
                )
                SuperArrow(
                    title = "手动检查更新",
                    summary = updateSummary,
                    startAction = { RowIcon(Icons.Filled.Refresh) },
                    enabled = !checking,
                    onClick = {
                        if (!checking) {
                            checking = true
                            updateSummary = "正在检查…"
                            scope.launch {
                                val r = withContext(Dispatchers.IO) { UpdateChecker.check(ctx) }
                                checking = false
                                updateSummary = summaryOf(r)
                                if (r.hasUpdate) updateResult = r
                            }
                        }
                    },
                )
            }

            // ---------- GitHub ----------
            Card(modifier = Modifier.fillMaxWidth()) {
                SuperArrow(
                    title = "项目主页",
                    startAction = {
                        Box(
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .size(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_github),
                                contentDescription = null,
                                modifier = Modifier.size(19.dp),
                                tint = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                    },
                    enabled = UpdateChecker.configured,
                    onClick = {
                        ctx.startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://github.com/${UpdateChecker.OWNER}/${UpdateChecker.REPO}"),
                            )
                        )
                    },
                )
            }
            }
        }

        HelpDialog(show = showHelp, onDismiss = { showHelp = false })
        UpdateDialog(
            result = updateResult,
            onDismiss = { updateResult = null },
            onUpdate = { url ->
                updateResult = null
                if (!url.isNullOrBlank()) {
                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            },
        )
    }
}

/** 行图标：24dp，颜色跟正文一致（KSU 的信息行就是这么排的）。 */
@Composable
private fun RowIcon(imageVector: ImageVector) {
    Icon(
        imageVector = imageVector,
        contentDescription = null,
        modifier = Modifier
            .padding(end = 4.dp)
            .size(24.dp),
        tint = MiuixTheme.colorScheme.onSurface,
    )
}

/**
 * 状态卡：和 KernelSU 的 StatusCard 同一个做法——
 * Miuix Card + Material 的 CheckCircleOutline（110dp）往右下偏移 27/31dp，被卡片裁掉一角。
 */
@Composable
private fun StatusCard(rootOk: Boolean?, version: String, model: String) {
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.defaultColors(
                color = when {
                    rootOk == false -> if (dark) Color(0xFF3A1D1D) else Color(0xFFFFE6E6)
                    dark -> CardGreenDark
                    else -> CardGreenLight
                },
            ),
        ) {
            Box {
                // 徽章：右下角溢出、被卡片圆角裁掉
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .offset(27.dp, 31.dp),
                    contentAlignment = Alignment.BottomEnd,
                ) {
                    Icon(
                        imageVector = when (rootOk) {
                            false -> Icons.Rounded.ErrorOutline
                            else -> Icons.Rounded.CheckCircleOutline
                        },
                        contentDescription = null,
                        modifier = Modifier.size(110.dp),
                        tint = when (rootOk) {
                            false -> AccentRed
                            null -> MiuixTheme.colorScheme.onSurfaceVariantSummary
                            else -> AccentGreen
                        },
                    )
                }
                // 左上：状态 + 版本
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp, 14.dp),
                    contentAlignment = Alignment.TopStart,
                ) {
                    Column {
                        Text(
                            text = when (rootOk) {
                                true -> "已激活"
                                false -> "未激活"
                                null -> "检测中"
                            },
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(1.dp))
                        Text(text = "版本：$version", fontSize = 15.sp)
                    }
                }
                // 左下：机型；未激活时这一行改成红色的提示
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp, 10.dp),
                    contentAlignment = Alignment.BottomStart,
                ) {
                    Text(
                        text = if (rootOk == false) "请检查 ROOT 权限状态" else model,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (rootOk == false) AccentRed else Color.Unspecified,
                    )
                }
            }
        }
    }
}

/** 使用说明：右上角感叹号打开。用平台 Dialog（Miuix SuperDialog 在 0.8.8 里会崩）。 */
@Composable
private fun HelpDialog(show: Boolean, onDismiss: () -> Unit) {
    if (!show) return
    Dialog(onDismissRequest = onDismiss) {
        Card(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "使用说明",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "本软件需要使用 ROOT 权限！",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(14.dp))
                HelpLine(
                    title = "方法一 · 桌面小组件（推荐）",
                    body = "添加桌面小组件后点一下即可投放，不加载 UI，速度快、占用小",
                )
                HelpLine(
                    title = "方法二 · 打开应用投放",
                    body = "打开应用，点击「把付款码投放到背屏」",
                )
                // 「其他」用悬挂缩进的项目符号，换行时对齐到文字而不是对齐到「·」
                Text(text = "其他", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(4.dp))
                HelpBullet("支付宝版本 ≥ 12.12.12.8000")
                HelpBullet("收到过一条通知后，建议在通知权限里允许「悬浮通知」，否则通知可能只有图标、不会弹窗")
                HelpBullet("设置 → 辅助功能 → 快捷手势 → 双击电源键 中选「支付宝付款码」，可选「展示位置 · 背屏」即表示支持")
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                ) {
                    Text(text = "知道了", fontSize = 16.sp)
                }
            }
        }
    }
}

/** 说明对话框里的一小段：标题 + 正文。 */
@Composable
private fun HelpLine(title: String, body: String) {
    Column(modifier = Modifier.padding(bottom = 14.dp)) {
        Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Text(
            text = body,
            fontSize = 13.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** 说明里的一条项目符号：换行时和文字左对齐（悬挂缩进）。 */
@Composable
private fun HelpBullet(text: String) {
    Row(modifier = Modifier.padding(bottom = 5.dp)) {
        Text(
            text = "·",
            fontSize = 13.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.size(6.dp))
        Text(
            text = text,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 有新版本时弹的提示：标题 + 更新日志 + 「取消 / 更新」。带一个轻微的缩放淡入。 */
@Composable
private fun UpdateDialog(
    result: UpdateChecker.Result?,
    onDismiss: () -> Unit,
    onUpdate: (String?) -> Unit,
) {
    if (result == null || !result.hasUpdate) return
    var appear by remember(result) { mutableStateOf(false) }
    LaunchedEffect(result) { appear = true }
    val alpha by animateFloatAsState(if (appear) 1f else 0f, tween(220), label = "dlg-alpha")
    val scale by animateFloatAsState(if (appear) 1f else 0.92f, tween(220), label = "dlg-scale")

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    this.alpha = alpha
                    scaleX = scale
                    scaleY = scale
                },
            cornerRadius = 24.dp,
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "发现新版本 ${result.latestTag ?: ""}",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .heightIn(max = 280.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = result.changelog?.takeIf { it.isNotBlank() }
                            ?: "这次更新没有写说明，点「更新」去发布页看看。",
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(
                        text = "取消",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = { onUpdate(result.releaseUrl) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(text = "更新", fontSize = 16.sp)
                    }
                }
            }
        }
    }
}

// ---------- 逻辑 ----------
/** 「检查更新」那一行的小字。 */
private fun summaryOf(r: UpdateChecker.Result): String = when {
    !r.ok -> "检查失败：${r.error ?: "未知错误"}"
    r.hasUpdate -> "新版本 ${r.latestTag} · 上次检查 ${timeText(r.checkedAt)}"
    else -> "已是最新版本 · 上次检查 ${timeText(r.checkedAt)}"
}

/** 进页面时（还没查过）的小字。 */
private fun initialUpdateSummary(ctx: Context): String {
    if (!UpdateChecker.configured) return "项目尚未发布"
    val err = UpdateChecker.lastError(ctx)
    if (err.isNotBlank()) return "检查失败：$err"
    val t = UpdateChecker.lastCheckTime(ctx)
    if (t <= 0L) return "点击检查更新"
    val tag = UpdateChecker.cachedTag(ctx)
    return if (tag != null && UpdateChecker.isNewer(tag, UpdateChecker.currentVersion(ctx))) {
        "新版本 $tag · 上次检查 ${timeText(t)}"
    } else {
        "已是最新版本 · 上次检查 ${timeText(t)}"
    }
}

private fun timeText(ms: Long): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ms))

/**
 * 商用机型名（比如「Xiaomi 17 Pro Max」而不是一串内部代号）。
 * 各家属性名不一样，取不到就退回 MANUFACTURER + MODEL。
 */
private fun deviceName(): String {
    val keys = listOf(
        "ro.product.marketname",        // 小米 / 红米
        "ro.vendor.oplus.market.name",  // OPPO / 一加 / realme
        "ro.vivo.market.name",          // vivo
        "ro.config.marketing_name",     // 荣耀 / 华为
    )
    for (key in keys) {
        val v = readProp(key)
        if (v.isNotBlank() && !v.equals("null", true) && !v.equals(Build.UNKNOWN, true)) return v
    }
    return "${Build.MANUFACTURER} ${Build.MODEL}".trim()
}

private fun readProp(key: String): String = try {
    val p = Runtime.getRuntime().exec(arrayOf("getprop", key))
    val done = p.waitFor(1, java.util.concurrent.TimeUnit.SECONDS)
    val out = p.inputStream.bufferedReader().use { it.readText() }.trim()
    if (!done) p.destroy()
    out
} catch (t: Throwable) {
    ""
}

private fun hasNotif(ctx: android.content.Context): Boolean {
    val granted = if (Build.VERSION.SDK_INT >= 33)
        ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    else true
    val enabled = ctx.getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled()
    return granted && enabled
}

private fun hasRoot(): Boolean = try {
    val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
    val done = p.waitFor(2, java.util.concurrent.TimeUnit.SECONDS)
    val out = p.inputStream.bufferedReader().use { it.readText() }
    if (!done) p.destroy()
    done && out.contains("uid=0")
} catch (t: Throwable) {
    false
}

private fun requestNotif(ctx: android.app.Activity) {
    if (Build.VERSION.SDK_INT >= 33 &&
        ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
        ctx.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    } else {
        ctx.startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
        })
    }
}

private fun triggerPay(ctx: android.content.Context) {
    val cmd = "am start --display 1 -n com.eg.android.AlipayGphone/com.alipay.mobile.onsitepay.xiaomi.XiaomiQuickpayActivity"
    Thread {
        val ok = try {
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
            val done = p.waitFor(3, java.util.concurrent.TimeUnit.SECONDS)
            if (!done) p.destroy()
            done
        } catch (t: Throwable) {
            false
        }
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            android.widget.Toast.makeText(
                ctx,
                if (ok) "已发送到背屏" else "唤起失败：检查 root 授权",
                android.widget.Toast.LENGTH_SHORT
            ).show()
            if (ok && Prefs.notifyOnLaunch(ctx)) Notifier.notifyLaunched(ctx)
        }
    }.start()
}
