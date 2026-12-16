package com.tvhome.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class AppEntry(
    val packageName: String,
    val label: String,
    val banner: Drawable?,
    val icon: Drawable,
    val tagline: String,
    val tileBg: Int?,
    @Volatile var glow: Int,
    val glowFixed: Boolean,
    val colorKey: String
)

/**
 * Reads the installed apps once and keeps them in memory, so the home screen opens instantly.
 * The list is only re-read when an app is installed, updated or removed.
 */
object AppRepository {
    const val NEUTRAL: Int = 0xFFA0A0AF.toInt()

    private val hidden = setOf(
        "com.google.android.apps.tv.launcherx",
        "com.google.android.tvlauncher",
        "com.google.android.leanbacklauncher",
        "com.google.android.tungsten.setupwraith",
        "com.android.tv.settings"
    )

    @Volatile private var cache: List<AppEntry>? = null
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    /** Called on the main thread when colors worked out from logos are ready. */
    var onColorsUpdated: (() -> Unit)? = null

    fun cached(): List<AppEntry>? = cache

    fun invalidate() {
        cache = null
    }

    fun load(context: Context, done: (List<AppEntry>) -> Unit) {
        val app = context.applicationContext
        val current = cache
        if (current != null) {
            done(current)
            return
        }
        executor.execute {
            val list = query(app)
            cache = list
            main.post { done(list) }
            extractColors(app, list)
        }
    }

    private fun query(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val found = LinkedHashMap<String, ResolveInfo>()
        val leanback = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        for (ri in pm.queryIntentActivities(leanback, 0)) {
            val pkg = ri.activityInfo.packageName
            if (!found.containsKey(pkg)) found[pkg] = ri
        }
        val phone = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        for (ri in pm.queryIntentActivities(phone, 0)) {
            val pkg = ri.activityInfo.packageName
            if (!found.containsKey(pkg)) found[pkg] = ri
        }

        val prefs = context.getSharedPreferences("colors", Context.MODE_PRIVATE)
        val out = ArrayList<AppEntry>()
        for ((pkg, ri) in found) {
            if (pkg == context.packageName || pkg in hidden) continue
            val label = ri.loadLabel(pm).toString()
            val info = ri.activityInfo
            val banner: Drawable? = try {
                info.loadBanner(pm) ?: info.applicationInfo.loadBanner(pm)
            } catch (e: Exception) {
                null
            }
            val icon = ri.loadIcon(pm)
            val brand = Brands.find(pkg, label)
            val updated = try {
                pm.getPackageInfo(pkg, 0).lastUpdateTime
            } catch (e: Exception) {
                0L
            }
            val colorKey = "$pkg:$updated"
            val glow = brand?.glow ?: prefs.getInt(colorKey, NEUTRAL)
            out.add(AppEntry(pkg, label, banner, icon, brand?.tagline ?: "", brand?.tileBg, glow, brand != null, colorKey))
        }
        out.sortBy { it.label.lowercase() }
        return out
    }

    /** Works out a color for apps we have no hand-set color for, in the background, once per app version. */
    private fun extractColors(context: Context, list: List<AppEntry>) {
        val prefs = context.getSharedPreferences("colors", Context.MODE_PRIVATE)
        val edit = prefs.edit()
        var changed = false
        for (a in list) {
            if (a.glowFixed || prefs.contains(a.colorKey)) continue
            val color = ColorExtractor.dominant(a.banner ?: a.icon) ?: NEUTRAL
            a.glow = color
            edit.putInt(a.colorKey, color)
            changed = true
        }
        if (changed) {
            edit.apply()
            main.post { onColorsUpdated?.invoke() }
        }
    }
}
