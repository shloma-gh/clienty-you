package app.clienty.vpn.service

import android.content.Context
import java.io.File

/** Private, bounded journal retained across process restarts. */
object DiagnosticJournal {
    private val secrets = Regex("""(?i)[a-z][a-z0-9+.-]*://\S+|\b(?:privatekey|presharedkey|publickey|password|token|authorization|uuid)\s*[:=]\s*[^\s,;]+|\b[0-9a-f]{64}\b|\b[A-Za-z0-9+/]{43}=?|\b[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\b""")
    private var directory: File? = null
    fun clean(message: String): String = secrets.replace(message, "[redacted]").replace('\n', ' ').replace('\r', ' ').take(2048)

    @Synchronized fun initialize(context: Context) {
        directory = File(context.noBackupFilesDir, "diagnostics").apply { mkdirs() }
    }

    @Synchronized fun write(line: String) {
        runCatching {
            val dir = directory ?: return
            val file = File(dir, "clienty.log")
            if (file.length() > 256 * 1024) {
                val old = File(dir, "clienty.log.1")
                old.delete()
                if (!file.renameTo(old)) file.writeText("")
            }
            file.appendText(clean(line) + "\n")
        }
    }

    @Synchronized fun read(): String = runCatching {
        val dir = directory ?: return ""
        listOf("clienty.log.1", "clienty.log").map { File(dir, it) }
            .filter { it.exists() }.joinToString("") { it.readText() }
    }.getOrDefault("")

    @Synchronized fun clear() { runCatching { directory?.listFiles()?.forEach { it.delete() } } }
}
