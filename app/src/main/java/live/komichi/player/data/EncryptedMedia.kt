package live.komichi.player.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import live.komichi.player.BuildConfig
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Decrypts a packaged KVE1 file into the app's private cache only for playback.
 * The companion pack and app-specific external storage never contain a plaintext
 * copy of the hidden videos.
 */
object EncryptedMedia {
    private val magic = byteArrayOf('K'.code.toByte(), 'V'.code.toByte(), 'E'.code.toByte(), '1'.code.toByte())
    private val key by lazy {
        val encoded = BuildConfig.KVE_KEY_BASE64.trim()
        require(encoded.isNotEmpty()) {
            "未配置 KVE_KEY_BASE64，公开构建不会解密私有彩蛋媒体"
        }
        android.util.Base64.decode(encoded, android.util.Base64.DEFAULT).also { decoded ->
            require(decoded.size == 16 || decoded.size == 24 || decoded.size == 32) {
                "KVE_KEY_BASE64 必须是有效的 AES-128/192/256 密钥"
            }
        }
    }

    suspend fun decryptForPlayback(context: Context, encrypted: File): File = withContext(Dispatchers.IO) {
        val outDir = File(context.cacheDir, "vivi-playback").apply { mkdirs() }
        val target = File(outDir, encrypted.nameWithoutExtension + ".mp4")
        val temp = File(outDir, target.name + ".part")
        temp.delete()
        try {
            FileInputStream(encrypted).use { input ->
                val actualMagic = ByteArray(4)
                require(input.read(actualMagic) == 4 && actualMagic.contentEquals(magic)) { "不是有效的 KVE1 媒体" }
                val iv = ByteArray(16)
                require(input.read(iv) == 16) { "KVE1 文件头不完整" }
                val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding").apply {
                    init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
                }
                CipherInputStream(input, cipher).use { decrypted ->
                    FileOutputStream(temp).use { output -> decrypted.copyTo(output, 1024 * 1024) }
                }
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            target
        } catch (t: Throwable) {
            temp.delete()
            throw t
        }
    }

    fun removePlaybackCopy(file: File?) {
        if (file?.parentFile?.name == "vivi-playback") file.delete()
    }
}
