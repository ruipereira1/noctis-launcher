package io.github.ruipereira1.noctis

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.app.ActivityOptions
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.view.View
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap

class App(
    val key: String,
    val label: String,
    val original: String,
    val sortKey: String,
    val component: ComponentName,
    val user: UserHandle,
    val info: LauncherActivityInfo,
)

private val marks = Regex("\\p{Mn}+")

/** Minúsculas e sem acentos, para a pesquisa e a ordenação. */
fun norm(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(marks, "").lowercase()

class AppRepo(private val ctx: Context) {
    @Volatile var glyphs: Map<String, Int> = emptyMap()
        private set
    @Volatile private var themed = true

    private val la = ctx.getSystemService(LauncherApps::class.java)
    private val um = ctx.getSystemService(UserManager::class.java)
    private val me = Process.myUserHandle()
    private val icons = ConcurrentHashMap<String, Drawable>()

    fun load(prefs: Prefs): List<App> {
        glyphs = Glyphs.resolve(ctx)
        themed = prefs.themedIcons
        val out = ArrayList<App>()
        for (user in um.userProfiles) {
            val serial = um.getSerialNumberForUser(user)
            for (info in la.getActivityList(null, user)) {
                val c = info.componentName
                if (c.packageName == ctx.packageName) continue
                val key = c.flattenToShortString() + "#" + serial
                val original = info.label.toString() + if (user != me) " · trabalho" else ""
                val label = prefs.name(key) ?: original
                out += App(key, label, original, norm(label), c, user, info)
            }
        }
        out.sortBy { it.sortKey }
        return out
    }

    fun forget(pkg: String) {
        icons.keys.filter { it.startsWith("$pkg/") }.forEach { icons.remove(it) }
    }

    fun cachedIcon(key: String): Drawable? = icons[key]

    fun clearIcons() = icons.clear()

    fun icon(app: App): Drawable = icons.getOrPut(app.key) {
        try {
            val pkg = app.component.packageName
            val g = if (themed) glyphs[pkg] ?: Glyphs.byName(pkg, app.original) else null
            if (g != null) ctx.getDrawable(g)!! else app.info.getBadgedIcon(0)
        } catch (_: Exception) {
            ctx.packageManager.defaultActivityIcon
        }
    }

    fun launch(app: App, from: View?) {
        var bounds: Rect? = null
        var opts: android.os.Bundle? = null
        if (from != null && from.width > 0) {
            val loc = IntArray(2)
            from.getLocationOnScreen(loc)
            bounds = Rect(loc[0], loc[1], loc[0] + from.width, loc[1] + from.height)
            opts = ActivityOptions.makeScaleUpAnimation(from, 0, 0, from.width, from.height).toBundle()
        }
        la.startMainActivity(app.component, app.user, bounds, opts)
    }

    fun details(app: App) {
        la.startAppDetailsActivity(app.component, app.user, null, null)
    }
}

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("sereno", Context.MODE_PRIVATE)

    var favourites: MutableList<String>
        get() = (sp.getString("favs", "") ?: "").split('\n').filter { it.isNotBlank() }.toMutableList()
        set(v) = sp.edit().putString("favs", v.joinToString("\n")).apply()

    var hidden: Set<String>
        get() = HashSet(sp.getStringSet("hidden", emptySet()) ?: emptySet())
        set(v) = sp.edit().putStringSet("hidden", HashSet(v)).apply()

    var showIcons: Boolean
        get() = sp.getBoolean("icons", false)
        set(v) = sp.edit().putBoolean("icons", v).apply()

    /** 0 esquerda, 1 centro, 2 direita */
    var align: Int
        get() = sp.getInt("align", 0)
        set(v) = sp.edit().putInt("align", v).apply()

    /** 0 pequeno, 1 normal, 2 grande */
    var size: Int
        get() = sp.getInt("size", 1)
        set(v) = sp.edit().putInt("size", v).apply()

    var autoLaunch: Boolean
        get() = sp.getBoolean("auto", false)
        set(v) = sp.edit().putBoolean("auto", v).apply()

    var firstRun: Boolean
        get() = sp.getBoolean("first", true)
        set(v) = sp.edit().putBoolean("first", v).apply()

    var lockHintShown: Boolean
        get() = sp.getBoolean("lockHint", false)
        set(v) = sp.edit().putBoolean("lockHint", v).apply()

    var userName: String
        get() = sp.getString("user", "") ?: ""
        set(v) = sp.edit().putString("user", v).apply()

    var showDitado: Boolean
        get() = sp.getBoolean("ditado", true)
        set(v) = sp.edit().putBoolean("ditado", v).apply()

    var showBtc: Boolean
        get() = sp.getBoolean("btc", false)
        set(v) = sp.edit().putBoolean("btc", v).apply()

    /** Modo sénior: letra grande, botões grandes, menos gestos escondidos. */
    var senior: Boolean
        get() = sp.getBoolean("senior", false)
        set(v) = sp.edit().putBoolean("senior", v).apply()

    var sosName: String
        get() = sp.getString("sosName", "") ?: ""
        set(v) = sp.edit().putString("sosName", v).apply()

    var sosNumber: String
        get() = sp.getString("sosNumber", "") ?: ""
        set(v) = sp.edit().putString("sosNumber", v).apply()

    var drawerIcons: Boolean
        get() = sp.getBoolean("drawerIcons", true)
        set(v) = sp.edit().putBoolean("drawerIcons", v).apply()

    fun launches(key: String): Int = sp.getInt("n:$key", 0)

    fun countLaunch(key: String) {
        sp.edit().putInt("n:$key", launches(key) + 1).apply()
    }

    var themedIcons: Boolean
        get() = sp.getBoolean("themed", true)
        set(v) = sp.edit().putBoolean("themed", v).apply()

    var showDock: Boolean
        get() = sp.getBoolean("dock", true)
        set(v) = sp.edit().putBoolean("dock", v).apply()

    fun dockSlot(i: Int): String? = sp.getString("dock$i", null)

    fun setDockSlot(i: Int, key: String?) {
        if (key == null) sp.edit().remove("dock$i").apply() else sp.edit().putString("dock$i", key).apply()
    }

    fun name(key: String): String? = sp.getString("name:$key", null)

    fun setName(key: String, name: String?) {
        if (name == null) sp.edit().remove("name:$key").apply()
        else sp.edit().putString("name:$key", name).apply()
    }
}
