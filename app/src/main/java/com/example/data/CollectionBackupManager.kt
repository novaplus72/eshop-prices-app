package com.example.data

import com.example.domain.CollectionGame
import com.example.domain.GameCollectionStatus
import com.example.domain.PriceSnapshot
import com.example.domain.SupportedCurrency
import com.example.domain.UrlSafetyValidator
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class CollectionBackupItem(
    val title: String,
    val url: String? = null,
    val status: String = GameCollectionStatus.TO_BUY.storageKey,
    val notedPrice: Double? = null,
    val targetBudget: Double? = null,
    val currencyCode: String = SupportedCurrency.TRY.code,
    val storeRegion: String? = null,
    val rating: Int? = null,
    val notes: String? = null,
    val isPinned: Boolean = false,
    val isPriceTracked: Boolean = false,
    val priceHistory: List<PriceSnapshot> = emptyList()
)

@Serializable
data class CollectionBackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAt: Long = System.currentTimeMillis(),
    val currencyCode: String = SupportedCurrency.TRY.code,
    val games: List<CollectionBackupItem> = emptyList()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 3
    }
}

data class CollectionImportSummary(
    val importedCount: Int,
    val skippedDuplicatesCount: Int,
    val skippedInvalidCount: Int
)

/**
 * Pure JSON serializer/deserializer for portable local backups of the user's Game Collection.
 * Enforces bounded stream reading and strict URL/numeric sanitization.
 */
object CollectionBackupManager {

    private const val MAX_BACKUP_BYTES = 1_000_000 // 1 MB hard cap
    private const val MAX_ITEMS_PER_IMPORT = 1_000

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = false
    }

    fun encodeBackup(
        games: List<CollectionGame>,
        currency: SupportedCurrency,
        exportedAt: Long = System.currentTimeMillis()
    ): String {
        val payload = CollectionBackupPayload(
            schemaVersion = CollectionBackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAt = exportedAt,
            currencyCode = currency.code,
            games = games.map { game ->
                CollectionBackupItem(
                    title = game.title,
                    url = game.url,
                    status = game.status.storageKey,
                    notedPrice = game.notedPrice,
                    targetBudget = game.targetBudget,
                    currencyCode = game.currencyCode,
                    storeRegion = game.storeRegion,
                    rating = game.rating,
                    notes = game.notes,
                    isPinned = game.isPinned,
                    isPriceTracked = game.isPriceTracked,
                    priceHistory = game.priceHistory
                )
            }
        )
        return json.encodeToString(payload)
    }

    fun readBoundedUtf8(
        inputStream: InputStream,
        maxBytes: Int = MAX_BACKUP_BYTES
    ): Result<String> {
        return runCatching {
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val read = inputStream.read(buffer)
                if (read == -1) break
                total += read
                if (total > maxBytes) {
                    throw IllegalArgumentException("Yedek dosyası çok büyük.")
                }
                out.write(buffer, 0, read)
            }
            out.toString(Charsets.UTF_8.name())
        }
    }

    fun decodeBackup(rawJson: String): Result<CollectionBackupPayload> {
        if (rawJson.isBlank() || rawJson.length > MAX_BACKUP_BYTES) {
            return Result.failure(IllegalArgumentException("Geçersiz veya çok büyük yedek dosyası."))
        }
        return runCatching {
            val payload = json.decodeFromString<CollectionBackupPayload>(rawJson)
            if (payload.games.size > MAX_ITEMS_PER_IMPORT) {
                payload.copy(games = payload.games.take(MAX_ITEMS_PER_IMPORT))
            } else {
                payload
            }
        }
    }

    fun sanitizeItem(item: CollectionBackupItem): CollectionBackupItem? {
        val cleanTitle = item.title.trim().take(180)
        if (cleanTitle.isEmpty()) return null

        val cleanUrl = item.url?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanUrl != null && !UrlSafetyValidator.isValidOptionalUserUrl(cleanUrl)) {
            return null
        }

        val safeNotedPrice = item.notedPrice?.takeIf { it.isFinite() && it > 0.0 && it <= 1_000_000.0 }
        val safeTargetBudget = item.targetBudget?.takeIf { it.isFinite() && it > 0.0 && it <= 1_000_000.0 }
        val safeStatus = GameCollectionStatus.fromKey(item.status).storageKey
        val safeCurrency = SupportedCurrency.fromCode(item.currencyCode).code
        val safeRegion = item.storeRegion?.trim()?.take(48)?.takeIf { it.isNotEmpty() }
        val safeRating = item.rating?.takeIf { it in 1..5 }
        val safeNotes = item.notes?.trim()?.take(400)?.takeIf { it.isNotEmpty() }
        val safeHistory = item.priceHistory
            .filter { it.price.isFinite() && it.price > 0.0 && it.price <= 1_000_000.0 }
            .map {
                it.copy(currencyCode = SupportedCurrency.fromCode(it.currencyCode).code)
            }
            .sortedBy { it.recordedAt }
            .takeLast(30)

        return CollectionBackupItem(
            title = cleanTitle,
            url = cleanUrl,
            status = safeStatus,
            notedPrice = safeNotedPrice,
            targetBudget = safeTargetBudget,
            currencyCode = safeCurrency,
            storeRegion = safeRegion,
            rating = safeRating,
            notes = safeNotes,
            isPinned = item.isPinned,
            isPriceTracked = item.isPriceTracked,
            priceHistory = safeHistory
        )
    }
}
