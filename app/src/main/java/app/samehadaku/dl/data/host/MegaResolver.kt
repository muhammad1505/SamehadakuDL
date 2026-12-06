package app.samehadaku.dl.data.host

import app.samehadaku.dl.data.network.HttpClientFactory
import app.samehadaku.dl.domain.model.AesCtrKey
import app.samehadaku.dl.domain.model.HostResolveResult
import java.net.URI
import java.util.Base64
import kotlin.random.Random
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

object MegaUrlParser {

    data class Ref(val fileId: String, val key: String)

    private val FILE_PATH = Regex("^/(?:file|embed)/([A-Za-z0-9_-]+)")

    fun parse(url: String): Ref? {
        val uri = try {
            URI(url)
        } catch (_: Exception) {
            return null
        }
        val host = uri.host?.lowercase() ?: return null
        val isMega = host == "mega.nz" || host == "mega.co.nz" || host == "mega.io" ||
            host.endsWith(".mega.nz") || host.endsWith(".mega.co.nz") || host.endsWith(".mega.io")
        if (!isMega) return null

        val fragment = uri.rawFragment.orEmpty()
        // Folder links (`#F!`) and file links without a decryption key cannot be downloaded.
        if (fragment.startsWith("F!")) return null
        if (fragment.startsWith("!")) {
            val parts = fragment.substring(1).split("!")
            if (parts.size < 2 || parts[1].isBlank()) return null
            return Ref(parts[0], parts[1])
        }

        val match = FILE_PATH.find(uri.rawPath.orEmpty()) ?: return null
        val key = fragment.trimStart('!')
        if (key.isBlank()) return null
        return Ref(match.groupValues[1], key)
    }
}

/**
 * MEGA encrypts file content with AES-128-CTR and puts the material in the link
 * fragment. The 32 byte key is two 128 bit halves that are XORed into the actual key;
 * the first 8 bytes of the second half are the counter/IV.
 */
object MegaKey {

    fun derive(key: String): AesCtrKey? {
        val raw = decodeBase64Url(key) ?: return null
        if (raw.size < 32) return null

        val words = IntArray(8)
        for (index in 0 until 8) {
            words[index] = ((raw[index * 4].toInt() and 0xFF) shl 24) or
                ((raw[index * 4 + 1].toInt() and 0xFF) shl 16) or
                ((raw[index * 4 + 2].toInt() and 0xFF) shl 8) or
                (raw[index * 4 + 3].toInt() and 0xFF)
        }

        val aesKey = ByteArray(16)
        for (index in 0 until 4) {
            val word = words[index] xor words[index + 4]
            aesKey[index * 4] = (word ushr 24).toByte()
            aesKey[index * 4 + 1] = (word ushr 16).toByte()
            aesKey[index * 4 + 2] = (word ushr 8).toByte()
            aesKey[index * 4 + 3] = word.toByte()
        }

        val iv = ByteArray(16)
        for (index in 0 until 2) {
            val word = words[4 + index]
            iv[index * 4] = (word ushr 24).toByte()
            iv[index * 4 + 1] = (word ushr 16).toByte()
            iv[index * 4 + 2] = (word ushr 8).toByte()
            iv[index * 4 + 3] = word.toByte()
        }
        return AesCtrKey(aesKey, iv)
    }

    private fun decodeBase64Url(value: String): ByteArray? {
        val cleaned = value.trim()
            .replace('-', '+')
            .replace('_', '/')
        val padded = cleaned + "=".repeat((4 - cleaned.length % 4) % 4)
        return try {
            Base64.getDecoder().decode(padded)
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}

/**
 * Resolves a public MEGA file link through the MEGA API. The API answers with a
 * storage URL that serves ciphertext, so the derived key is returned together with
 * the URL and the downloader decrypts while writing.
 */
@Singleton
class MegaResolver @Inject constructor(
    private val clients: HttpClientFactory,
) {

    suspend fun resolve(url: String): HostResolveResult = withContext(Dispatchers.IO) {
        val ref = MegaUrlParser.parse(url)
            ?: return@withContext HostResolveResult.Failure(
                "Link MEGA tidak lengkap (folder atau tanpa kunci)",
                permanent = true,
            )
        val keys = MegaKey.derive(ref.key)
            ?: return@withContext HostResolveResult.Failure(
                "Kunci dekripsi MEGA tidak valid",
                permanent = true,
            )

        val payload = JSONArray().put(
            JSONObject()
                .put("a", "g")
                .put("g", 1)
                .put("p", ref.fileId),
        )
        val request = Request.Builder()
            .url("https://g.api.mega.co.nz/cs?id=${Random.nextInt(1, Int.MAX_VALUE)}")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .header("Origin", "https://mega.nz")
            .header("Referer", "https://mega.nz/")
            .build()

        val body = try {
            clients.plainClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext HostResolveResult.Failure(
                    "MEGA mengembalikan HTTP ${response.code}",
                    permanent = false,
                )
                response.body?.string().orEmpty()
            }
        } catch (cancellation: kotlinx.coroutines.CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Timber.d(error, "MEGA: permintaan gagal")
            return@withContext HostResolveResult.Failure(
                "Gagal menghubungi MEGA: ${error.message ?: "kesalahan jaringan"}",
                permanent = false,
            )
        }

        val first = try {
            JSONArray(body).opt(0)
        } catch (_: Exception) {
            null
        }
        when (first) {
            is JSONObject -> {
                val direct = first.optString("g")
                if (direct.isBlank()) {
                    return@withContext HostResolveResult.Failure(
                        "MEGA tidak memberikan tautan unduh",
                        permanent = false,
                    )
                }
                val https = if (direct.startsWith("http://")) {
                    "https://" + direct.removePrefix("http://")
                } else {
                    direct
                }
                HostResolveResult.Success(
                    directUrl = https,
                    aesCtr = keys,
                )
            }
            is Int -> {
                val permanent = first in PERMANENT_ERRORS
                HostResolveResult.Failure(
                    reason = when (first) {
                        -9 -> "File MEGA sudah dihapus"
                        -16, -17 -> "File MEGA diblokir (takedown)"
                        -2, -3, -4, -6 -> "Server MEGA sibuk, coba lagi nanti"
                        else -> "MEGA menolak permintaan (kode $first)"
                    },
                    permanent = permanent,
                )
            }
            else -> HostResolveResult.Failure(
                "Jawaban MEGA tidak dapat dibaca",
                permanent = false,
            )
        }
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json".toMediaType()
        val PERMANENT_ERRORS = setOf(-9, -16, -17)
    }
}
