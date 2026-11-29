package com.example.data

import com.example.domain.FavoriteCategory
import com.example.domain.FavoriteGame
import com.example.domain.SupportedCurrency
import com.example.domain.UrlSafetyValidator
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class WatchlistBackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAt: Long = System.currentTimeMillis(),
    val currencyCode: String = SupportedCurrency.TRY.code,
    val games: List<WatchlistBackupItem> = emptyList()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@Serializable
data class WatchlistBackupItem(
    val title: String,
    val url: String? = null,
    val notes: String? = null,
    val targetPrice: Double? = null,
    val isPinned: Boolean = false,
    val category: String = FavoriteCategory.WISHLIST.storageKey
)

data class WatchlistImportSummary(
    val importedCount: Int,
    val skippedDuplicatesCount: Int,
    val skippedInvalidCount: Int
)

/**
 * Zero-permission portable JSON serializer/deserializer for backing up and restoring
 * the user's local watchlist via Android's Storage Access Framework (SAF).
 */
object WatchlistBackupManager {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private const val MAX_IMPORT_BYTES = 2 * 1024 * 1024 // 2 MB defensive cap
    private const val MAX_IMPORT_ITEMS = 500

    fun encodeBackup(
        favorites: List<FavoriteGame>,
        currency: SupportedCurrency,
        exportedAt: Long = System.currentTimeMillis()
    ): String {
        val payload = WatchlistBackupPayload(
            schemaVersion = WatchlistBackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAt = exportedAt,
            currencyCode = currency.code,
            games = favorites.map { game ->
                WatchlistBackupItem(
                    title = game.title,
                    url = game.url,
                    notes = game.notes,
                    targetPrice = game.targetPrice,
                    isPinned = game.isPinned,
                    category = game.category.storageKey
                )
            }
        )
        return json.encodeToString(payload)
    }

    fun readBoundedUtf8(
        inputStream: InputStream,
        maxBytes: Int = MAX_IMPORT_BYTES
    ): Result<String> = runCatching {
        val output = ByteArrayOutputStream(minOf(maxBytes, 32 * 1024))
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = inputStream.read(buffer)
            if (read == -1) break
            total += read
            require(total <= maxBytes) { "Yedek dosyası çok büyük" }
            output.write(buffer, 0, read)
        }
        output.toString(Charsets.UTF_8.name())
    }

    fun decodeBackup(rawJson: String): Result<WatchlistBackupPayload> = runCatching {
        require(rawJson.length <= MAX_IMPORT_BYTES) { "Yedek dosyası çok büyük" }
        val payload = json.decodeFromString<WatchlistBackupPayload>(rawJson)
        require(payload.schemaVersion in 1..WatchlistBackupPayload.CURRENT_SCHEMA_VERSION) {
            "Desteklenmeyen yedek sürümü"
        }
        payload.copy(games = payload.games.take(MAX_IMPORT_ITEMS))
    }

    fun sanitizeItem(item: WatchlistBackupItem): WatchlistBackupItem? {
        val cleanTitle = item.title.trim().take(180)
        if (cleanTitle.isEmpty()) return null
        val rawUrl = item.url?.trim().orEmpty()
        if (rawUrl.isNotEmpty() && !UrlSafetyValidator.isValidOptionalUserUrl(rawUrl)) {
            return null
        }
        val normalizedUrl = if (rawUrl.isEmpty()) null else UrlSafetyValidator.normalizeOptionalUrl(rawUrl)
        val safeTargetPrice = item.targetPrice?.takeIf { it.isFinite() && it > 0.0 }
        return WatchlistBackupItem(
            title = cleanTitle,
            url = normalizedUrl,
            notes = item.notes?.trim()?.take(400)?.takeIf { it.isNotEmpty() },
            targetPrice = safeTargetPrice,
            isPinned = item.isPinned,
            category = FavoriteCategory.fromKey(item.category).storageKey
        )
    }
}
