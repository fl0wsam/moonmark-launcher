package dev.moonmark.launcher.data

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.MediaStore
import android.provider.Settings
import dev.moonmark.launcher.model.AppCategory
import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.AppShortcutItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicReference

class AppRepository(private val context: Context) {

    private val launcherApps: LauncherApps? =
        context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
    private val userManager: UserManager? =
        context.getSystemService(Context.USER_SERVICE) as? UserManager
    private val primaryUser: UserHandle = Process.myUserHandle()

    fun observeInstalledApps(onPackageChanged: ((String) -> Unit)? = null): Flow<List<AppEntry>> = callbackFlow {
        val pendingRefresh = AtomicReference<Job?>(null)
        val refreshJob = {
            val next = launch {
                delay(180L)
                trySend(queryInstalledApps())
            }
            pendingRefresh.getAndSet(next)?.cancel()
        }

        trySend(queryInstalledApps())

        val launcherCallback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String?, user: UserHandle?) {
                packageName?.let { onPackageChanged?.invoke(it) }
                refreshJob()
            }
            override fun onPackageAdded(packageName: String?, user: UserHandle?) {
                packageName?.let { onPackageChanged?.invoke(it) }
                refreshJob()
            }
            override fun onPackageChanged(packageName: String?, user: UserHandle?) {
                packageName?.let { onPackageChanged?.invoke(it) }
                refreshJob()
            }
            override fun onPackagesAvailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) {
                packageNames?.forEach { onPackageChanged?.invoke(it) }
                refreshJob()
            }
            override fun onPackagesUnavailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) {
                packageNames?.forEach { onPackageChanged?.invoke(it) }
                refreshJob()
            }
            override fun onPackagesSuspended(packageNames: Array<out String>?, user: UserHandle?) { refreshJob() }
            override fun onPackagesUnsuspended(packageNames: Array<out String>?, user: UserHandle?) { refreshJob() }
        }

        runCatching { launcherApps?.registerCallback(launcherCallback, Handler(Looper.getMainLooper())) }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                refreshJob()
            }
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_MANAGED_PROFILE_ADDED)
            addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
            addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                addAction(Intent.ACTION_PROFILE_AVAILABLE)
                addAction(Intent.ACTION_PROFILE_UNAVAILABLE)
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(receiver, filter)
        }

        awaitClose {
            runCatching { launcherApps?.unregisterCallback(launcherCallback) }
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    suspend fun queryInstalledApps(): List<AppEntry> = withContext(Dispatchers.IO) {
        val ownPackage = context.packageName
        val la = launcherApps
        val um = userManager

        if (la != null && um != null) {
            val profiles = runCatching { um.userProfiles }.getOrNull().orEmpty().ifEmpty { listOf(primaryUser) }
            val result = ArrayList<AppEntry>(128)
            for (profile in profiles) {
                val isPrimary = profile == primaryUser
                val serial = if (isPrimary) 0L else runCatching { um.getSerialNumberForUser(profile) }.getOrDefault(0L)
                val activities = runCatching { la.getActivityList(null, profile) }.getOrNull().orEmpty()
                for (info in activities) {
                    val comp = info.componentName
                    if (isPrimary && comp.packageName == ownPackage) continue
                    val label = info.label?.toString()?.trim()
                        .takeUnless { it.isNullOrEmpty() }
                        ?: comp.packageName
                    val appInfo = info.applicationInfo
                    val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    val category = classifyCategory(appInfo, comp.packageName, label)
                    val installedAt = runCatching { info.firstInstallTime }.getOrDefault(0L)
                    result += AppEntry(
                        packageName = comp.packageName,
                        activityName = comp.className,
                        label = label,
                        isSystemApp = isSystem,
                        userSerial = serial,
                        isWorkProfile = !isPrimary,
                        category = category,
                        firstInstallTimeMs = installedAt
                    )
                }
            }
            if (result.isNotEmpty()) {
                return@withContext result
                    .distinctBy { it.componentKey }
                    .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
            }
        }

        // Fallback to PackageManager if LauncherApps returned nothing
        queryViaPackageManager(ownPackage)
    }

    private fun queryViaPackageManager(ownPackage: String): List<AppEntry> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        return resolved
            .mapNotNull { info ->
                val activityInfo = info.activityInfo ?: return@mapNotNull null
                if (activityInfo.packageName == ownPackage) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.trim()
                    .takeUnless { it.isNullOrEmpty() }
                    ?: activityInfo.packageName
                val appInfo = activityInfo.applicationInfo
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val installedAt = runCatching {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(activityInfo.packageName, 0).firstInstallTime
                }.getOrDefault(0L)
                AppEntry(
                    packageName = activityInfo.packageName,
                    activityName = activityInfo.name,
                    label = label,
                    isSystemApp = isSystem,
                    userSerial = 0L,
                    isWorkProfile = false,
                    category = classifyCategory(appInfo, activityInfo.packageName, label),
                    firstInstallTimeMs = installedAt
                )
            }
            .distinctBy { it.componentKey }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
    }

    fun resolveUserHandle(userSerial: Long): UserHandle {
        if (userSerial == 0L) return primaryUser
        return runCatching { userManager?.getUserForSerialNumber(userSerial) }.getOrNull() ?: primaryUser
    }

    fun getSecondaryUserProfile(): UserHandle? {
        val um = userManager ?: return null
        return runCatching { um.userProfiles.firstOrNull { it != primaryUser } }.getOrNull()
    }

    fun hasWorkProfile(): Boolean = getSecondaryUserProfile() != null

    fun isWorkProfilePaused(): Boolean {
        val work = getSecondaryUserProfile() ?: return false
        return runCatching { userManager?.isQuietModeEnabled(work) ?: false }.getOrDefault(false)
    }

    fun toggleWorkProfilePaused(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val work = getSecondaryUserProfile() ?: return false
        val um = userManager ?: return false
        val currentlyPaused = runCatching { um.isQuietModeEnabled(work) }.getOrDefault(false)
        return runCatching {
            um.requestQuietModeEnabled(!currentlyPaused, work)
        }.getOrDefault(false)
    }

    /**
     * Queries Android Dynamic & Manifest App Shortcuts for long-press context menus.
     * Requires MOONMARK to be the active default Home launcher (hasShortcutHostPermission).
     */
    suspend fun queryAppShortcuts(app: AppEntry): List<AppShortcutItem> = withContext(Dispatchers.IO) {
        val la = launcherApps ?: return@withContext emptyList()
        if (!runCatching { la.hasShortcutHostPermission() }.getOrDefault(false)) {
            return@withContext emptyList()
        }
        val query = LauncherApps.ShortcutQuery().apply {
            setPackage(app.packageName)
            setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
            )
        }
        val user = resolveUserHandle(app.userSerial)
        runCatching {
            la.getShortcuts(query, user)
                .orEmpty()
                .filter { it.isEnabled }
                .sortedBy { it.rank }
                .take(5)
                .map { sc ->
                    AppShortcutItem(
                        id = sc.id,
                        packageName = sc.`package`,
                        label = (sc.shortLabel ?: sc.longLabel ?: sc.id).toString().trim(),
                        userSerial = app.userSerial
                    )
                }
        }.getOrDefault(emptyList())
    }

    fun launchShortcut(packageName: String, shortcutId: String, userSerial: Long): Boolean {
        val la = launcherApps ?: return false
        val user = resolveUserHandle(userSerial)
        return runCatching {
            la.startShortcut(packageName, shortcutId, null, null, user)
            true
        }.getOrDefault(false)
    }

    fun launchApp(app: AppEntry, liteMode: Boolean = false): Boolean {
        val opts: Bundle? = if (!liteMode) {
            runCatching {
                ActivityOptions.makeCustomAnimation(
                    context,
                    android.R.anim.fade_in,
                    android.R.anim.fade_out
                ).toBundle()
            }.getOrNull()
        } else {
            null
        }

        val la = launcherApps
        if (la != null) {
            val comp = ComponentName(app.packageName, app.activityName)
            val user = resolveUserHandle(app.userSerial)
            val launchedViaLa = runCatching {
                la.startMainActivity(comp, user, null, opts)
                true
            }.getOrDefault(false)
            if (launchedViaLa) return true
        }

        // Never fall back to personal profile startActivity when launching a work-profile app
        if (app.userSerial != 0L) return false

        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(app.packageName, app.activityName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        }
        return runCatching {
            if (opts != null) {
                context.startActivity(intent, opts)
            } else {
                context.startActivity(intent)
            }
            true
        }.getOrElse {
            val fallback = context.packageManager.getLaunchIntentForPackage(app.packageName)
            if (fallback != null) {
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching {
                    context.startActivity(fallback)
                    true
                }.getOrDefault(false)
            } else {
                false
            }
        }
    }

    fun openAppInfo(app: AppEntry) {
        val la = launcherApps
        if (la != null) {
            val ok = runCatching {
                la.startAppDetailsActivity(
                    ComponentName(app.packageName, app.activityName),
                    resolveUserHandle(app.userSerial),
                    null,
                    null
                )
                true
            }.getOrDefault(false)
            if (ok) return
        }
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", app.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun requestUninstall(app: AppEntry) {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.parse("package:${app.packageName}")
            putExtra(Intent.EXTRA_USER, resolveUserHandle(app.userSerial))
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openWebSearch(query: String) {
        val encoded = Uri.encode(query.trim())
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openMapsSearch(query: String) {
        val encoded = Uri.encode(query.trim())
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openPlayStoreSearch(query: String) {
        val encoded = Uri.encode(query.trim())
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val ok = runCatching {
            context.startActivity(marketIntent)
            true
        }.getOrDefault(false)
        if (!ok) {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/search?q=$encoded")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(webIntent) }
        }
    }

    fun dialNumber(phone: String) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun smsNumber(phone: String) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(phone)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun launchCamera() {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun launchDialer() {
        val intent = Intent(Intent.ACTION_DIAL).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openDefaultHomeSettings() {
        val intent = Intent(Settings.ACTION_HOME_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openNotificationListenerSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun isDefaultLauncher(): Boolean {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.resolveActivity(
                homeIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return resolved?.activityInfo?.packageName == context.packageName
    }

    @SuppressLint("WrongConstant", "PrivateApi")
    fun expandNotificationShade() {
        if (dev.moonmark.launcher.service.MoonmarkAccessibilityService.requestExpandNotifications()) {
            return
        }
        runCatching {
            val statusBarService = context.getSystemService("statusbar") ?: return
            val statusBarManager = Class.forName("android.app.StatusBarManager")
            val expand = statusBarManager.getMethod("expandNotificationsPanel")
            expand.invoke(statusBarService)
        }
    }

    companion object {
        fun classifyCategory(appInfo: ApplicationInfo, packageName: String, label: String): AppCategory {
            return when (appInfo.category) {
                ApplicationInfo.CATEGORY_GAME -> AppCategory.GAMES
                ApplicationInfo.CATEGORY_SOCIAL -> AppCategory.SOCIAL
                ApplicationInfo.CATEGORY_AUDIO,
                ApplicationInfo.CATEGORY_VIDEO,
                ApplicationInfo.CATEGORY_IMAGE -> AppCategory.MEDIA
                ApplicationInfo.CATEGORY_PRODUCTIVITY,
                ApplicationInfo.CATEGORY_NEWS -> AppCategory.PRODUCTIVITY
                ApplicationInfo.CATEGORY_MAPS,
                ApplicationInfo.CATEGORY_ACCESSIBILITY -> AppCategory.TOOLS
                else -> classifyByKeywords(packageName, label)
            }
        }

        fun classifyByKeywords(packageName: String, label: String): AppCategory {
            val token = "${packageName.lowercase()} ${label.lowercase()}"
            return when {
                listOf("whatsapp", "telegram", "instagram", "twitter", "discord", "signal", "messenger", "reddit", "snapchat", "threads", "slack").any { it in token } -> AppCategory.SOCIAL
                listOf("spotify", "youtube", "music", "netflix", "gallery", "photos", "camera", "vlc", "podcast", "soundcloud", "twitch").any { it in token } -> AppCategory.MEDIA
                listOf("docs", "sheets", "notion", "obsidian", "calendar", "mail", "gmail", "outlook", "claude", "openai", "chatgpt", "notes", "keep", "drive").any { it in token } -> AppCategory.PRODUCTIVITY
                listOf("settings", "calculator", "clock", "files", "terminal", "termux", "vpn", "compass", "maps", "browser", "chrome", "firefox", "brave", "dialer", "phone", "contacts").any { it in token } -> AppCategory.TOOLS
                listOf("game", "chess", "minecraft", "roblox", "pubg").any { it in token } -> AppCategory.GAMES
                else -> AppCategory.OTHER
            }
        }
    }
}
