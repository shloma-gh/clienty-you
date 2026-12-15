package app.clienty.vpn.data

import android.content.Context
import android.os.Build
import android.provider.Settings
import app.clienty.vpn.BuildConfig
import java.security.MessageDigest
import java.util.UUID

/** App-scoped identity; deliberately excluded from exported profiles/backups. */
object DeviceIdentity {
    @Synchronized
    fun hwid(context: Context): String {
        val androidId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            ?.takeIf { it.isNotBlank() && it != "9774d56d682e549c" }
        val prefs = context.getSharedPreferences("device_identity", Context.MODE_PRIVATE)
        val seed = androidId ?: prefs.getString("fallback", null) ?: UUID.randomUUID().toString().also {
            check(prefs.edit().putString("fallback", it).commit()) { "Не удалось сохранить ID устройства" }
        }
        return MessageDigest.getInstance("SHA-256").digest("ClientyYou:Android:$seed".toByteArray())
            .joinToString("") { "%02x".format(it) }
    }

    fun headers(context: Context): Map<String, String> = mapOf(
        "x-hwid" to hwid(context),
        "x-device-os" to "Android",
        "x-ver-os" to safeHeader(Build.VERSION.RELEASE),
        "x-device-model" to safeHeader("${Build.MANUFACTURER} ${Build.MODEL}"),
        "User-Agent" to "ClientyYou/${BuildConfig.VERSION_NAME} (Android; Xray; AmneziaWG)"
    )

    private fun safeHeader(value: String) = value.filter { it.code in 32..126 }.take(200)
}
