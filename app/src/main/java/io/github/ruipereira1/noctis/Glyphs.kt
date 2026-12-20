package io.github.ruipereira1.noctis

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings

/** Ícones do pack NOCTIS: descobre que app faz cada coisa neste telemóvel (telefone, mensagens, câmara…). */
object Glyphs {
    val PHONE = R.drawable.noctis_phone
    val MESSAGES = R.drawable.noctis_messages
    val BROWSER = R.drawable.noctis_browser
    val CAMERA = R.drawable.noctis_camera

    fun resolve(ctx: Context): Map<String, Int> {
        val pm = ctx.packageManager
        fun pkg(i: Intent): String? = try {
            pm.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
                ?.takeIf { it != "android" && !it.startsWith("com.android.internal") }
        } catch (_: Exception) {
            null
        }
        fun cat(c: String) = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, c)

        val pairs = mutableListOf(
            Intent(Intent.ACTION_DIAL) to PHONE,
            cat(Intent.CATEGORY_APP_MESSAGING) to MESSAGES,
            cat(Intent.CATEGORY_APP_BROWSER) to BROWSER,
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA) to CAMERA,
            cat(Intent.CATEGORY_APP_CALENDAR) to R.drawable.noctis_calendar,
            cat(Intent.CATEGORY_APP_EMAIL) to R.drawable.noctis_mail,
            cat(Intent.CATEGORY_APP_GALLERY) to R.drawable.noctis_photos,
            cat(Intent.CATEGORY_APP_MAPS) to R.drawable.noctis_maps,
            cat(Intent.CATEGORY_APP_MUSIC) to R.drawable.noctis_music,
            cat(Intent.CATEGORY_APP_CALCULATOR) to R.drawable.noctis_calculator,
            Intent(AlarmClock.ACTION_SHOW_ALARMS) to R.drawable.noctis_clock,
            Intent(Settings.ACTION_SETTINGS) to R.drawable.noctis_settings,
        )
        if (Build.VERSION.SDK_INT >= 29) pairs += cat(Intent.CATEGORY_APP_FILES) to R.drawable.noctis_files
        val out = HashMap<String, Int>()
        for ((intent, res) in pairs) pkg(intent)?.let { if (it !in out) out[it] = res }
        return out
    }

    /** Para o que não tem categoria no Android: meteorologia, lanterna e vídeo. */
    fun byName(pkg: String, label: String): Int? {
        val s = norm("$pkg $label")
        return when {
            listOf("weather", "meteorologia", "clima").any { s.contains(it) } -> R.drawable.noctis_weather
            listOf("torch", "flashlight", "lanterna").any { s.contains(it) } -> R.drawable.noctis_flashlight
            listOf("video", "youtube", "newtube", "vlc").any { s.contains(it) } -> R.drawable.noctis_video
            else -> null
        }
    }
}
