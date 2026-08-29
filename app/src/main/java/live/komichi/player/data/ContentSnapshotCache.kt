package live.komichi.player.data

import android.content.Context
import android.util.Log
import java.io.File

/** Small, app-private snapshots used by startup and the periodic content worker. */
class ContentSnapshotCache(context: Context) {
    private val dir = File(context.filesDir, "content-snapshots").apply { mkdirs() }

    fun read(name: String): String? = runCatching {
        File(dir, safeName(name)).takeIf { it.isFile }?.readText(Charsets.UTF_8)
    }.getOrNull()

    fun write(name: String, body: String) {
        if (body.isBlank()) return
        runCatching {
            val target = File(dir, safeName(name))
            val temp = File(dir, "${target.name}.tmp")
            temp.writeText(body, Charsets.UTF_8)
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        }.onFailure { Log.w("ContentSnapshot", "write $name failed", it) }
    }

    private fun safeName(name: String): String = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
}
