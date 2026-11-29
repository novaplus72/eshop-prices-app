package com.example.notifications

import com.example.domain.SupportedCurrency
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

/**
 * Pure Kotlin structured price parser for public eShop-Prices game pages.
 * Extracts the lowest available price in the requested currency using:
 *  1) JSON-LD Product / VideoGame / AggregateOffer / Offer structured data
 *  2) OpenGraph / Schema.org price meta tags
 *  3) eShop-Prices price table & price value markup fallback
 * Never fabricates or estimates missing prices.
 */
object EShopPriceParser {

    data class ParsedPrice(
        val amount: Double,
        val currencyCode: String
    )

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val jsonLdScriptRegex = Regex(
        pattern = """<script[^>]*type\s*=\s*["']application/ld\+json["'][^>]*>(.*?)</script>""",
        options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val metaPriceAmountRegex = Regex(
        pattern = """<meta[^>]+(?:property|name|itemprop)\s*=\s*["'](?:product:price:amount|og:price:amount|lowPrice|price)["'][^>]+content\s*=\s*["']([^"']+)["']""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val metaPriceAmountReversedRegex = Regex(
        pattern = """<meta[^>]+content\s*=\s*["']([^"']+)["'][^>]+(?:property|name|itemprop)\s*=\s*["'](?:product:price:amount|og:price:amount|lowPrice|price)["']""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val metaPriceCurrencyRegex = Regex(
        pattern = """<meta[^>]+(?:property|name|itemprop)\s*=\s*["'](?:product:price:currency|og:price:currency|priceCurrency)["'][^>]+content\s*=\s*["']([A-Za-z]{3})["']""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val priceTagClassRegex = Regex(
        pattern = """class\s*=\s*["'][^"']*(?:price-value|discounted|price-tag|best-price)[^"']*["'][^>]*>(.*?)</(?:td|span|div|strong|b|p)>""",
        options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val struckThroughTagRegex = Regex(
        pattern = """<(?:del|s)\b[^>]*>.*?</(?:del|s)>""",
        options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val htmlTagStripRegex = Regex("""<[^>]+>""")
    private val nonDigitOrSepRegex = Regex("""[^\d.,]""")
    private val numericTokenRegex = Regex("""\d{1,3}(?:[.,\s]\d{3})*(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?""")

    private const val MAX_PARSE_HTML_CHARS = 512 * 1024
    private const val MAX_JSON_LD_BLOCKS = 8
    private const val MAX_JSON_LD_CHARS = 64 * 1024
    private const val MAX_JSON_DEPTH = 12
    private const val MAX_PRICE_ELEMENTS = 120

    fun parseLowestPrice(html: String, requestedCurrency: SupportedCurrency): ParsedPrice? {
        if (html.isBlank()) return null
        val boundedHtml = if (html.length > MAX_PARSE_HTML_CHARS) {
            html.substring(0, MAX_PARSE_HTML_CHARS)
        } else {
            html
        }

        // Strategy 1: JSON-LD structured metadata
        extractFromJsonLd(boundedHtml, requestedCurrency)?.let { return it }

        // Strategy 2: OpenGraph / Schema.org meta tags
        extractFromMetaTags(boundedHtml, requestedCurrency)?.let { return it }

        // Strategy 3: eShop-Prices price-value / discounted table elements
        extractFromPriceElements(boundedHtml, requestedCurrency)?.let { return it }

        return null
    }

    private fun extractFromJsonLd(html: String, requestedCurrency: SupportedCurrency): ParsedPrice? {
        val candidates = mutableListOf<ParsedPrice>()
        for (match in jsonLdScriptRegex.findAll(html).take(MAX_JSON_LD_BLOCKS)) {
            val rawJson = match.groupValues.getOrNull(1)?.trim().orEmpty()
            if (rawJson.isEmpty() || rawJson.length > MAX_JSON_LD_CHARS) continue
            val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() ?: continue
            collectOffersFromJson(root, requestedCurrency.code, candidates, depth = 0)
        }
        val matchingCurrency = candidates.filter {
            it.currencyCode.equals(requestedCurrency.code, ignoreCase = true)
        }
        val pool = matchingCurrency.ifEmpty { candidates }
        return pool.minByOrNull { it.amount }
    }

    private fun collectOffersFromJson(
        element: JsonElement,
        fallbackCurrency: String,
        out: MutableList<ParsedPrice>,
        depth: Int
    ) {
        if (depth > MAX_JSON_DEPTH || out.size >= MAX_PRICE_ELEMENTS) return
        when (element) {
            is JsonArray -> element.forEach {
                collectOffersFromJson(it, fallbackCurrency, out, depth + 1)
            }
            is JsonObject -> {
                val currency = (element["priceCurrency"] as? JsonPrimitive)?.contentOrNull
                    ?.uppercase()
                    ?.takeIf { it.length == 3 }
                    ?: fallbackCurrency

                val lowPrice = parseJsonNumber(element["lowPrice"])
                val directPrice = parseJsonNumber(element["price"])

                if (lowPrice != null && lowPrice > 0.0) {
                    out += ParsedPrice(lowPrice, currency)
                } else if (directPrice != null && directPrice > 0.0) {
                    out += ParsedPrice(directPrice, currency)
                }

                element["offers"]?.let { collectOffersFromJson(it, currency, out, depth + 1) }
                element["@graph"]?.let { collectOffersFromJson(it, currency, out, depth + 1) }
            }
            else -> Unit
        }
    }

    private fun parseJsonNumber(element: JsonElement?): Double? {
        val primitive = element as? JsonPrimitive ?: return null
        primitive.doubleOrNull?.takeIf { it > 0.0 && it.isFinite() }?.let { return it }
        return primitive.contentOrNull?.let { parseLocalizedNumber(it) }
    }

    private fun extractFromMetaTags(html: String, requestedCurrency: SupportedCurrency): ParsedPrice? {
        val rawAmount = metaPriceAmountRegex.find(html)?.groupValues?.getOrNull(1)
            ?: metaPriceAmountReversedRegex.find(html)?.groupValues?.getOrNull(1)
            ?: return null
        val amount = parseLocalizedNumber(rawAmount) ?: return null
        val currency = metaPriceCurrencyRegex.find(html)?.groupValues?.getOrNull(1)?.uppercase()
            ?: requestedCurrency.code
        return ParsedPrice(amount = amount, currencyCode = currency)
    }

    private fun extractFromPriceElements(html: String, requestedCurrency: SupportedCurrency): ParsedPrice? {
        val tokens = currencyTokensFor(requestedCurrency)
        val matchedPrices = mutableListOf<Double>()

        for (match in priceTagClassRegex.findAll(html).take(MAX_PRICE_ELEMENTS)) {
            val rawInner = match.groupValues.getOrNull(1) ?: continue
            // Skip struck-through original prices inside <del> or <s>
            val cleanedHtml = struckThroughTagRegex.replace(rawInner, " ")
            val plainText = htmlTagStripRegex.replace(cleanedHtml, " ")
                .replace("&nbsp;", " ")
                .replace("&#8378;", "₺")
                .replace("&euro;", "€")
                .replace("&pound;", "£")
                .replace("&yen;", "¥")
                .trim()
            if (plainText.isEmpty()) continue

            val hasCurrencyToken = tokens.any { token ->
                plainText.contains(token, ignoreCase = true)
            }
            if (!hasCurrencyToken) continue

            // Extract numbers in this price cell (take the last/lowest valid one if multiple appear)
            val numbers = numericTokenRegex.findAll(plainText)
                .mapNotNull { parseLocalizedNumber(it.value) }
                .filter { it > 0.0 && it < 500_000.0 }
                .toList()
            numbers.minOrNull()?.let { matchedPrices += it }
        }

        val lowest = matchedPrices.minOrNull() ?: return null
        return ParsedPrice(amount = lowest, currencyCode = requestedCurrency.code)
    }

    private fun currencyTokensFor(currency: SupportedCurrency): List<String> = when (currency) {
        SupportedCurrency.TRY -> listOf("₺", "TRY", "TL")
        SupportedCurrency.USD -> listOf("$", "USD")
        SupportedCurrency.EUR -> listOf("€", "EUR")
        SupportedCurrency.GBP -> listOf("£", "GBP")
        SupportedCurrency.JPY -> listOf("¥", "JPY")
        SupportedCurrency.CAD -> listOf("CA$", "CAD", "$")
        SupportedCurrency.AUD -> listOf("A$", "AUD", "$")
        SupportedCurrency.BRL -> listOf("R$", "BRL")
        SupportedCurrency.PLN -> listOf("zł", "PLN")
        SupportedCurrency.MXN -> listOf("MX$", "MXN", "$")
    }

    /**
     * Parses localized currency numbers cleanly:
     * - "1.299,99" -> 1299.99
     * - "1,299.99" -> 1299.99
     * - "249,50" -> 249.5
     * - "249.50" -> 249.5
     * - "1 299,00" -> 1299.0
     * - "2,500" -> 2500.0
     */
    fun parseLocalizedNumber(raw: String): Double? {
        val cleaned = nonDigitOrSepRegex.replace(
            raw.trim().replace("\u00A0", "").replace(" ", ""),
            ""
        )
        if (cleaned.isEmpty()) return null

        val lastDot = cleaned.lastIndexOf('.')
        val lastComma = cleaned.lastIndexOf(',')

        val normalized = when {
            lastDot >= 0 && lastComma >= 0 -> {
                if (lastComma > lastDot) {
                    // European/Turkish format: 1.299,99
                    cleaned.replace(".", "").replace(",", ".")
                } else {
                    // US format: 1,299.99
                    cleaned.replace(",", "")
                }
            }
            lastComma >= 0 -> {
                val digitsAfter = cleaned.length - lastComma - 1
                if (digitsAfter == 3 && cleaned.count { it == ',' } >= 1) {
                    // Thousands separator like 2,500
                    cleaned.replace(",", "")
                } else {
                    // Decimal comma like 249,50
                    cleaned.replace(",", ".")
                }
            }
            lastDot >= 0 -> {
                val digitsAfter = cleaned.length - lastDot - 1
                if (digitsAfter == 3 && cleaned.count { it == '.' } >= 1) {
                    // Thousands dot like 1.299
                    cleaned.replace(".", "")
                } else {
                    cleaned
                }
            }
            else -> cleaned
        }

        return normalized.toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() }
    }
}
