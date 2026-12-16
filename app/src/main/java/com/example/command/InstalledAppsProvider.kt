package com.example.command

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings

data class InstalledAppInfo(
    val label: String,
    val normalizedLabel: String,
    val packageName: String
)

interface AppResolver {
    fun findBestMatch(query: String): InstalledAppInfo?
    fun getAllInstalledApps(): List<InstalledAppInfo>
}

class InstalledAppsProvider(private val context: Context) : AppResolver {

    private val commonHints: Map<String, List<String>> = mapOf(
        "whatsapp" to listOf("com.whatsapp", "com.whatsapp.w4b"),
        "youtube" to listOf("com.google.android.youtube", "app.revanced.android.youtube"),
        "chrome" to listOf("com.android.chrome", "com.chrome.beta"),
        "camera" to listOf("com.android.camera", "com.android.camera2", "com.mediatek.camera", "com.google.android.GoogleCamera"),
        "settings" to listOf("com.android.settings"),
        "gallery" to listOf("com.google.android.apps.photos", "com.android.gallery3d", "com.mediatek.gallery"),
        "photos" to listOf("com.google.android.apps.photos"),
        "calculator" to listOf("com.google.android.calculator", "com.android.calculator2"),
        "phone" to listOf("com.google.android.dialer", "com.android.dialer"),
        "messages" to listOf("com.google.android.apps.messaging", "com.android.mms"),
        "browser" to listOf("com.android.chrome", "org.mozilla.firefox", "com.opera.browser", "com.brave.browser")
    )

    override fun getAllInstalledApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        return activities.mapNotNull { resolveInfo ->
            val pkg = resolveInfo.activityInfo?.packageName ?: return@mapNotNull null
            val label = resolveInfo.loadLabel(pm)?.toString()?.trim().orEmpty()
            if (label.isBlank()) return@mapNotNull null
            InstalledAppInfo(
                label = label,
                normalizedLabel = label.lowercase().trim(),
                packageName = pkg
            )
        }.distinctBy { it.packageName }.sortedBy { it.label }
    }

    override fun findBestMatch(query: String): InstalledAppInfo? {
        val q = TextNormalizer.normalize(query)
        if (q.isBlank()) return null

        val installed = getAllInstalledApps()
        val pm = context.packageManager

        // 1. Check known package hints verified against actual installed packages
        val hints = commonHints[q]
        if (!hints.isNullOrEmpty()) {
            for (pkg in hints) {
                val matched = installed.firstOrNull { it.packageName == pkg }
                if (matched != null) return matched
                if (pm.getLaunchIntentForPackage(pkg) != null) {
                    return InstalledAppInfo(label = q.replaceFirstChar { it.uppercase() }, normalizedLabel = q, packageName = pkg)
                }
            }
        }

        // 2. Intent-based system resolution for Camera / Phone / Browser / Settings
        when (q) {
            "settings" -> return InstalledAppInfo("Settings", "settings", "com.android.settings")
            "camera", "cam" -> {
                val camResolve = pm.resolveActivity(Intent(MediaStore.ACTION_IMAGE_CAPTURE), PackageManager.MATCH_DEFAULT_ONLY)
                val pkg = camResolve?.activityInfo?.packageName
                if (!pkg.isNullOrBlank() && pm.getLaunchIntentForPackage(pkg) != null) {
                    return InstalledAppInfo("Camera", "camera", pkg)
                }
            }
            "phone", "dialer" -> {
                val dialResolve = pm.resolveActivity(Intent(Intent.ACTION_DIAL), PackageManager.MATCH_DEFAULT_ONLY)
                val pkg = dialResolve?.activityInfo?.packageName
                if (!pkg.isNullOrBlank() && pm.getLaunchIntentForPackage(pkg) != null) {
                    return InstalledAppInfo("Phone", "phone", pkg)
                }
            }
            "browser" -> {
                val browserResolve = pm.resolveActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
                    PackageManager.MATCH_DEFAULT_ONLY
                )
                val pkg = browserResolve?.activityInfo?.packageName
                if (!pkg.isNullOrBlank() && pkg != "android" && pm.getLaunchIntentForPackage(pkg) != null) {
                    return InstalledAppInfo("Browser", "browser", pkg)
                }
            }
        }

        // 3. Exact label match among installed launcher apps
        installed.firstOrNull { it.normalizedLabel == q }?.let { return it }

        // 4. Word/prefix containment match
        return installed.firstOrNull {
            it.normalizedLabel.startsWith(q) || it.normalizedLabel.split(" ").contains(q)
        }
    }

    fun buildLaunchIntent(packageName: String): Intent? {
        if (packageName == "com.android.settings") {
            return Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return context.packageManager.getLaunchIntentForPackage(packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
