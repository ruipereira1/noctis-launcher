package io.github.ruipereira1.simplecare.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.provider.MediaStore
import android.util.LruCache
import io.github.ruipereira1.simplecare.domain.InstalledApp
import io.github.ruipereira1.simplecare.domain.searchable

/** Leitura das aplicações instaladas através do PackageManager. */
class InstalledApps(private val context: Context) {
    private val packages: PackageManager = context.packageManager
    private val icons = LruCache<String, Bitmap>(120)

    @Suppress("DEPRECATION") // As variantes novas só existem a partir do Android 13.
    fun load(): List<InstalledApp> =
        packages.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .map { activity ->
                InstalledApp(
                    packageName = activity.packageName,
                    label = activity.applicationInfo.loadLabel(packages).toString(),
                    isGame = activity.applicationInfo.category == ApplicationInfo.CATEGORY_GAME,
                )
            }
            .sortedBy { it.label.searchable() }

    fun icon(packageName: String): Bitmap? {
        icons.get(packageName)?.let { return it }
        return try {
            val drawable = packages.getApplicationIcon(packageName)
            val bitmap = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, ICON_PX, ICON_PX)
            drawable.draw(Canvas(bitmap))
            icons.put(packageName, bitmap)
            bitmap
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }

    fun forgetIcons() = icons.evictAll()

    fun launchIntent(packageName: String): Intent? = packages.getLaunchIntentForPackage(packageName)

    /** WhatsApp, câmara e fotografias, seja qual for a marca do telemóvel. */
    fun suggestedDefaults(installed: List<InstalledApp>): List<String> {
        val available = installed.map { it.packageName }.toSet()
        val gallery = resolve(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_GALLERY))
        return listOfNotNull(
            "com.whatsapp",
            resolve(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)),
            (listOfNotNull(gallery) + GALLERIES).firstOrNull { it in available },
        ).filter { it in available }.distinct()
    }

    @Suppress("DEPRECATION")
    private fun resolve(intent: Intent): String? {
        // Com várias opções o Android devolve o seletor ("android"); nesse caso usa-se a primeira.
        val preferred = packages.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName
            ?.takeIf { packages.getLaunchIntentForPackage(it) != null }
        return preferred ?: packages.queryIntentActivities(intent, 0).firstOrNull()?.activityInfo?.packageName
    }

    private companion object {
        const val ICON_PX = 192
        val GALLERIES = listOf(
            "com.google.android.apps.photos",
            "com.miui.gallery",
            "com.sec.android.gallery3d",
        )
    }
}
