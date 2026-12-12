package com.kiologyn.quickpay

import android.Manifest
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import android.provider.Settings
import org.json.JSONObject

/**
 * Ярлык «Оплата» в нижнем углу экрана блокировки HyperOS.
 *
 * HyperOS хранит эти ярлыки в Settings.Secure (keyguard_shortcut_left/right),
 * а редактор экрана блокировки предлагает только приложения из своего списка.
 * Ярлык на это приложение записывается через adb, но при каждой загрузке
 * SystemUI заменяет незнакомый ярлык пустым. Если приложению выдано
 * WRITE_SECURE_SETTINGS (только через adb: pm grant), оно помнит, в каком углу
 * стоит его ярлык, и в первые минуты после загрузки возвращает его туда.
 * Без разрешения и на других телефонах ничего не делает.
 */
object LockScreenShortcut {
    val KEYS = listOf("keyguard_shortcut_left", "keyguard_shortcut_right")

    private const val PREFS = "lock_screen_shortcut"
    private const val PREF_KEY = "key"

    /** Ярлык, который стоял в углу до нашего: вернуть его при «Нет». */
    private const val PREF_DISPLACED = "displaced"

    /** uniqueTag пустого ярлыка, которым SystemUI заменяет незнакомый. */
    private const val EMPTY_TAG = "empty_unique_tag"
    private const val TAG = "QUICK_PAY"
    private const val EMPTY_JSON =
        "{\"isAvailable\":true,\"isSystemDefault\":false,\"uniqueTag\":\"$EMPTY_TAG\"}"
    private const val LEFT = "left"
    private const val RIGHT = "right"

    /** Сколько после загрузки ждать сброса от SystemUI. */
    private const val BOOT_WINDOW_MS = 5 * 60 * 1000L

    fun inBootWindow() = SystemClock.elapsedRealtime() < BOOT_WINDOW_MS

    fun canWrite(context: Context) =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    /** Ярлык на PayActivity; номера ресурсов берутся из текущей сборки. */
    private fun shortcut(context: Context) = JSONObject().apply {
        put("action", Intent.ACTION_MAIN)
        put("iconId", "@${R.drawable.ic_pay}")
        put("isAvailable", true)
        put("isSystemDefault", false)
        put("nameId", "@${R.string.app_name}")
        put("packageName", context.packageName)
        put("tag", TAG)
        put("targetClass", PayActivity::class.java.name)
        put("targetPackage", context.packageName)
        put("uniqueTag", "${context.packageName}-$TAG")
    }

    /** Есть ли на телефоне такие ярлыки (MIUI/HyperOS). */
    fun supported(context: Context) = KEYS.any { raw(context, it) != null }

    private fun raw(context: Context, key: String): String? = try {
        Settings.Secure.getString(context.contentResolver, key)
    } catch (e: Exception) {
        null
    }

    private fun putRaw(context: Context, key: String, value: String) = try {
        Settings.Secure.putString(context.contentResolver, key, value)
    } catch (e: SecurityException) {
        false
    }

    private fun keyOf(corner: String) = if (corner == LEFT) KEYS[0] else KEYS[1]

    private fun currentKey(context: Context) = KEYS.firstOrNull {
        read(context, it)?.optString("targetPackage") == context.packageName
    }

    /** "left", "right" или null: в каком углу сейчас ярлык «Оплата». */
    fun corner(context: Context) = when (currentKey(context)) {
        KEYS[0] -> LEFT
        KEYS[1] -> RIGHT
        else -> null
    }

    /**
     * Ставит ярлык в угол [corner] ("left"/"right") или убирает его (иначе).
     * При переносе чужой ярлык из нового угла переезжает в старый, при
     * удалении возвращается тот, что стоял до нашего.
     */
    fun setCorner(context: Context, corner: String?): Boolean {
        if (!canWrite(context)) return false
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val current = currentKey(context)
        if (corner != LEFT && corner != RIGHT) {
            if (current != null) {
                putRaw(context, current, prefs.getString(PREF_DISPLACED, null) ?: EMPTY_JSON)
            }
            prefs.edit().remove(PREF_KEY).remove(PREF_DISPLACED).apply()
            return true
        }
        val target = keyOf(corner)
        if (current == target) return true
        val other = raw(context, target) ?: EMPTY_JSON
        if (current == null) {
            prefs.edit().putString(PREF_DISPLACED, other).apply()
        } else if (!putRaw(context, current, other)) {
            return false
        }
        if (!write(context, target)) return false
        prefs.edit().putString(PREF_KEY, target).apply()
        return true
    }

    private fun read(context: Context, key: String): JSONObject? = try {
        Settings.Secure.getString(context.contentResolver, key)?.let(::JSONObject)
    } catch (e: Exception) {
        null
    }

    private fun write(context: Context, key: String) = try {
        Settings.Secure.putString(context.contentResolver, key, shortcut(context).toString())
    } catch (e: SecurityException) {
        false
    }

    /**
     * Запоминает угол со своим ярлыком, а если SystemUI его обнулил, при
     * [restore] записывает обратно. Пустой угол вне окна после загрузки
     * значит, что ярлык убрал пользователь: тогда угол забывается.
     */
    fun sync(context: Context, restore: Boolean) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        for (key in KEYS) {
            val value = read(context, key) ?: continue
            if (value.optString("targetPackage") != context.packageName) continue
            prefs.edit().putString(PREF_KEY, key).apply()
            // Новая сборка могла сменить номера ресурсов иконки и названия.
            val fresh = shortcut(context)
            val stale = value.optString("iconId") != fresh.optString("iconId") ||
                value.optString("nameId") != fresh.optString("nameId")
            if (stale && canWrite(context)) write(context, key)
            return
        }
        val key = prefs.getString(PREF_KEY, null) ?: return
        val value = read(context, key)
        val emptied = value == null || value.optString("uniqueTag") == EMPTY_TAG
        if (!emptied || !restore) {
            // Другой ярлык или пусто не из-за загрузки: выбор пользователя.
            prefs.edit().remove(PREF_KEY).apply()
            return
        }
        if (canWrite(context)) write(context, key)
    }
}

/** После загрузки: вернуть ярлык и следить за ним, пока SystemUI стартует. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        if (!LockScreenShortcut.canWrite(context)) return
        LockScreenShortcut.sync(context, restore = true)
        ShortcutWatchJob.schedule(context)
    }
}

/** Срабатывает при изменении настроек ярлыков в окне после загрузки. */
class ShortcutWatchJob : JobService() {
    override fun onStartJob(params: JobParameters?): Boolean {
        val inWindow = LockScreenShortcut.inBootWindow()
        LockScreenShortcut.sync(this, restore = inWindow)
        if (inWindow) schedule(this)
        return false
    }

    override fun onStopJob(params: JobParameters?) = false

    companion object {
        private const val JOB_ID = 1002

        fun schedule(context: Context) {
            val builder = JobInfo.Builder(JOB_ID, ComponentName(context, ShortcutWatchJob::class.java))
            for (key in LockScreenShortcut.KEYS) {
                builder.addTriggerContentUri(
                    JobInfo.TriggerContentUri(Settings.Secure.getUriFor(key), 0),
                )
            }
            builder.setTriggerContentUpdateDelay(200).setTriggerContentMaxDelay(1000)
            context.getSystemService(JobScheduler::class.java)?.schedule(builder.build())
        }
    }
}
