package app.samehadaku.dl.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import app.samehadaku.dl.core.CoverImagePolicy
import app.samehadaku.dl.core.KuramanimeUrls
import app.samehadaku.dl.core.Names
import app.samehadaku.dl.core.SiteMirrors
import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.data.network.HtmlFetcher
import app.samehadaku.dl.data.network.HttpClientFactory
import app.samehadaku.dl.data.parser.AnimeCoverParser
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Request

/** Loads and caches (memory + disk) small anime poster previews. */
@Singleton
class AnimeCoverRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val fetcher: HtmlFetcher,
    private val clients: HttpClientFactory,
) {

    /**
     * Posters are kept in a bounded LRU instead of a grow-only map. The previous
     * map retained every poster opened during the process lifetime, under both
     * its image URL and slug alias, which could hold well over a hundred MB.
     */
    private val cache = object : LruCache<String, Bitmap>(CoverImagePolicy.MEMORY_CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount.coerceAtLeast(1)
    }
    private val misses = ConcurrentHashMap.newKeySet<String>()

    /**
     * Poster loading is only cosmetic, but the subscriptions screen asks for
     * every poster at once. Without a gate a dozen anime pages were fetched
     * simultaneously, each with a 45 s read timeout, which is what filled the
     * log with matching SocketTimeoutException traces on a slow connection.
     */
    private val gate = Semaphore(MAX_PARALLEL_LOADS)

    /** Posters survive process restarts, so opening Langganan is instant offline. */
    private val diskDir = File(context.cacheDir, DISK_DIR_NAME)

    suspend fun load(slug: String): Bitmap? {
        val key = Names.toSlug(slug)
        val alias = slugCacheKey(key)
        cache.get(alias)?.let { return it }
        cache.get(key)?.let { return it }
        if (key in misses) return null

        val cover = withContext(Dispatchers.IO) {
            readFromDisk(alias) ?: readFromDisk(key) ?: gate.withPermit {
                loadFromMirrors(key)
            }
        }
        if (cover == null) {
            rememberMiss(key)
        } else {
            cache.put(alias, cover)
            cache.put(key, cover)
        }
        return cover
    }

    /** Total size of the poster files kept on disk, for the settings screen. */
    suspend fun diskCacheSize(): Long = withContext(Dispatchers.IO) {
        diskDir.listFiles()?.sumOf { it.length() } ?: 0L
    }

    /** Number of poster files kept on disk. */
    suspend fun diskCacheCount(): Int = withContext(Dispatchers.IO) {
        diskDir.listFiles()?.count { it.isFile } ?: 0
    }

    /**
     * Drops every cached poster, memory included, so the next screen load fetches
     * them again. Used by the manual clear button in Settings.
     */
    suspend fun clearCache() = withContext(Dispatchers.IO) {
        cache.evictAll()
        misses.clear()
        diskDir.listFiles()?.forEach { file -> runCatching { file.delete() } }
    }

    /**
     * Poster for a page outside the Samehadaku mirrors (Kuramanime). The anime slug
     * alone is not enough there because the page also needs its numeric id, and the
     * episode page itself carries the series poster in its `og:image`.
     */
    suspend fun loadPageCover(url: String): Bitmap? {
        val ref = KuramanimeUrls.animeRef(url)
        val slug = ref?.slug?.takeIf { it.isNotBlank() }?.let { Names.toSlug(it) }
        val key = "kuramanime-" + (ref?.id ?: Names.toSlug(url).take(48))
        val alias = slug?.let(::slugCacheKey)
        alias?.let { cache.get(it) }?.let { return it }
        cache.get(key)?.let { return it }
        if (key in misses) return null

        val cover = withContext(Dispatchers.IO) {
            alias?.let(::readFromDisk) ?: readFromDisk(key) ?: gate.withPermit {
                runCatching {
                    val page = fetcher.fetch(url, referer = UrlUtils.siteRoot(url))
                    AnimeCoverParser.parse(page.html, page.finalUrl)
                        ?.let { imageUrl -> loadImage(imageUrl, page.finalUrl, slug = slug) }
                }.getOrNull()?.also { bitmap ->
                    // Also persist under the numeric Kuramanime id so this path
                    // hits disk on the next launch.
                    if (!coverFile(key).exists()) saveToDisk(key, bitmap)
                }
            }
        }
        if (cover == null) {
            rememberMiss(key)
        } else {
            cache.put(key, cover)
            alias?.let { cache.put(it, cover) }
        }
        return cover
    }

    /**
     * Loads a poster URL that was already extracted from a schedule/search card.
     *
     * The image is also cached and persisted under the anime [slug] when one is
     * known. Cards give the poster URL while Langganan/Unduhan ask by slug, and
     * without this alias the same poster was fetched twice (and lost on restart).
     */
    suspend fun loadImage(
        imageUrl: String,
        referer: String? = null,
        slug: String? = null,
    ): Bitmap? {
        val key = imageUrl.trim()
        if (key.isBlank()) return null
        val alias = slug?.takeIf { it.isNotBlank() }
            ?.let { slugCacheKey(Names.toSlug(it)) }
        alias?.let { cache.get(it) }?.let { return it }
        cache.get(key)?.let { return it }
        if (key in misses) return null

        val image = withContext(Dispatchers.IO) {
            val fromDisk = alias?.let(::readFromDisk) ?: readFromDisk(key)
            if (fromDisk != null) {
                // A disk hit only needs a memory copy. Never re-encode the JPEG
                // just because the process restarted or the LRU evicted it.
                if (alias != null && !coverFile(alias).exists()) saveToDisk(alias, fromDisk)
                fromDisk
            } else {
                val fetched = runCatching {
                    val request = Request.Builder()
                        .url(key)
                        .apply {
                            referer?.takeIf(String::isNotBlank)?.let { header("Referer", it) }
                        }
                        .build()
                    clients.siteClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) return@use null
                        response.body?.bytes()?.let(::decodePreview)
                    }
                }.getOrNull()
                if (fetched != null) {
                    saveToDisk(key, fetched)
                    if (alias != null) saveToDisk(alias, fetched)
                }
                fetched
            }
        }
        if (image == null) {
            rememberMiss(key)
        } else {
            cache.put(key, image)
            alias?.let { cache.put(it, image) }
        }
        return image
    }

    /** Cache key that ties a poster URL back to the anime slug screens ask with. */
    private fun slugCacheKey(slug: String): String = "slug-$slug"

    private fun rememberMiss(key: String) {
        if (misses.size >= CoverImagePolicy.MAX_MISSES) misses.clear()
        misses += key
    }

    private suspend fun loadFromMirrors(slug: String): Bitmap? {
        for (host in SiteMirrors.knownHosts().take(MAX_MIRRORS)) {
            val pageUrl = "https://$host/anime/$slug/"
            val page = runCatching {
                fetcher.fetch(pageUrl, referer = "https://$host/")
            }.getOrNull() ?: continue
            val imageUrl = AnimeCoverParser.parse(page.html, page.finalUrl) ?: continue
            val image = loadImage(imageUrl, page.finalUrl, slug = slug)
            if (image != null) return image
        }
        return null
    }

    private fun readFromDisk(key: String): Bitmap? {
        val file = coverFile(key)
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeFile(file.absolutePath, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            // A half-written or incompatible cache file must not hide the poster forever.
            runCatching { file.delete() }
            return null
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = CoverImagePolicy.sampleSize(bounds.outWidth, bounds.outHeight)
        }
        val decoded = runCatching {
            BitmapFactory.decodeFile(file.absolutePath, options)
        }.getOrNull()
        if (decoded == null) runCatching { file.delete() }
        return decoded
    }

    private fun saveToDisk(key: String, bitmap: Bitmap) {
        runCatching {
            if (!diskDir.exists()) diskDir.mkdirs()
            FileOutputStream(coverFile(key)).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, POSTER_QUALITY, out)
            }
            pruneDiskCache()
        }
    }

    /** Keeps the cache bounded; the oldest posters go first. */
    private fun pruneDiskCache() {
        val files = diskDir.listFiles() ?: return
        if (files.size <= MAX_DISK_FILES) return
        files.sortedBy { it.lastModified() }
            .take(files.size - MAX_DISK_FILES)
            .forEach { file -> runCatching { file.delete() } }
    }

    private fun coverFile(key: String): File {
        val safe = key.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.take(64)
        val hash = key.hashCode().toUInt().toString(16)
        return File(diskDir, "$safe-$hash.jpg")
    }

    private fun decodePreview(bytes: ByteArray): Bitmap? {
        if (bytes.isEmpty()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeStream(ByteArrayInputStream(bytes), null, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val options = BitmapFactory.Options().apply {
            inSampleSize = CoverImagePolicy.sampleSize(bounds.outWidth, bounds.outHeight)
        }
        return BitmapFactory.decodeStream(ByteArrayInputStream(bytes), null, options)
    }

    private companion object {
        const val MAX_MIRRORS = 3
        const val MAX_PARALLEL_LOADS = 2
        const val DISK_DIR_NAME = "anime-covers"
        // Each poster can be stored twice (image URL + slug alias), so the cap is
        // raised to keep the same number of anime cached as before.
        const val MAX_DISK_FILES = 500
        const val POSTER_QUALITY = 85
    }
}
