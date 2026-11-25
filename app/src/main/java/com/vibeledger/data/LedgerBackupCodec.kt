package com.vibeledger.data

import com.vibeledger.ui.Formatters
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream

data class LedgerBackupData(
    val transactions: List<TransactionEntity>,
    val customCategories: List<CustomCategoryEntity>,
    val hiddenCategories: List<HiddenCategoryEntity> = emptyList(),
    val categoryOverrides: List<CategoryOverrideEntity> = emptyList(),
)

object LedgerBackupCodec {
    private const val FORMAT_APP = "VibeLedger"
    private const val FORMAT_VERSION = 3

    const val MAX_BACKUP_BYTES = 50L * 1024L * 1024L // 50 MB
    const val MAX_CUSTOM_CATEGORIES = 200
    const val MAX_HIDDEN_CATEGORIES = 50
    const val MAX_CATEGORY_OVERRIDES = 250
    const val MAX_TRANSACTIONS = 100_000
    const val MAX_CATEGORY_NAME_LENGTH = 28
    const val MAX_KEY_LENGTH = 64
    const val MAX_AMOUNT_CENTS = 999_999_999_99L

    fun readUtf8WithinLimit(
        inputStream: InputStream,
        maxBytes: Long = MAX_BACKUP_BYTES,
    ): String {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        val output = ByteArrayOutputStream()
        var totalBytes = 0L
        while (true) {
            val read = inputStream.read(buffer)
            if (read == -1) break
            if (read == 0) continue
            totalBytes += read
            require(totalBytes <= maxBytes) { "Backup file exceeds maximum allowed size" }
            output.write(buffer, 0, read)
        }
        return output.toString(Charsets.UTF_8.name())
    }

    internal fun isUtf8WithinLimit(text: String, maxBytes: Long): Boolean {
        if (text.length.toLong() > maxBytes) return false
        var byteCount = 0L
        var i = 0
        while (i < text.length) {
            val c = text[i]
            byteCount += when {
                c.code < 0x80 -> 1L
                c.code < 0x800 -> 2L
                Character.isHighSurrogate(c) &&
                    i + 1 < text.length &&
                    Character.isLowSurrogate(text[i + 1]) -> {
                    i++
                    4L
                }
                else -> 3L
            }
            if (byteCount > maxBytes) return false
            i++
        }
        return true
    }

    fun encode(
        transactions: List<TransactionEntity>,
        customCategories: List<CustomCategoryEntity>,
        hiddenCategories: List<HiddenCategoryEntity> = emptyList(),
        categoryOverrides: List<CategoryOverrideEntity> = emptyList(),
        exportedAtMillis: Long = System.currentTimeMillis(),
    ): String {
        val categoriesArray = JSONArray()
        customCategories.forEach { category ->
            categoriesArray.put(
                JSONObject().apply {
                    put("key", category.key)
                    put("type", category.type.name)
                    put("name", category.name)
                    put("iconKey", category.iconKey)
                    put("colorArgb", category.colorArgb)
                    put("createdAtMillis", category.createdAtMillis)
                },
            )
        }

        val hiddenArray = JSONArray()
        hiddenCategories.forEach { hidden ->
            hiddenArray.put(
                JSONObject().apply {
                    put("key", hidden.key)
                    put("type", hidden.type.name)
                },
            )
        }

        val overridesArray = JSONArray()
        categoryOverrides.forEach { item ->
            overridesArray.put(
                JSONObject().apply {
                    put("key", item.key)
                    put("type", item.type.name)
                    put("customName", item.customName)
                },
            )
        }

        val transactionsArray = JSONArray()
        transactions.forEach { tx ->
            transactionsArray.put(
                JSONObject().apply {
                    put("type", tx.type.name)
                    put("categoryKey", tx.categoryKey)
                    put("amountCents", tx.amountCents)
                    put("note", tx.note)
                    put("timestampMillis", tx.timestampMillis)
                },
            )
        }

        val root = JSONObject().apply {
            put("app", FORMAT_APP)
            put("version", FORMAT_VERSION)
            put("exportedAtMillis", exportedAtMillis)
            put("customCategories", categoriesArray)
            put("hiddenCategories", hiddenArray)
            put("categoryOverrides", overridesArray)
            put("transactions", transactionsArray)
        }
        return root.toString(2)
    }

    fun decode(
        rawJson: String,
        maxBytes: Long = MAX_BACKUP_BYTES,
        maxCustomCategories: Int = MAX_CUSTOM_CATEGORIES,
        maxHiddenCategories: Int = MAX_HIDDEN_CATEGORIES,
        maxCategoryOverrides: Int = MAX_CATEGORY_OVERRIDES,
        maxTransactions: Int = MAX_TRANSACTIONS,
    ): Result<LedgerBackupData> = runCatching {
        require(rawJson.isNotBlank() && isUtf8WithinLimit(rawJson, maxBytes)) {
            "Backup file is empty or exceeds maximum allowed size"
        }

        val root = JSONObject(rawJson)
        val appName = root.optString("app", "")
        require(appName == FORMAT_APP) { "Unsupported backup file" }

        val validIconKeys = LedgerCategories.customIconOptions.mapTo(HashSet()) { it.key }
        val nowMillis = System.currentTimeMillis()

        val categories = mutableListOf<CustomCategoryEntity>()
        val seenCategoryKeys = HashSet<Pair<TransactionType, String>>()
        val categoriesArray = root.optJSONArray("customCategories") ?: JSONArray()
        require(categoriesArray.length() <= maxCustomCategories) {
            "Too many custom categories in backup"
        }
        for (i in 0 until categoriesArray.length()) {
            val obj = categoriesArray.getJSONObject(i)
            val type = TransactionType.valueOf(obj.getString("type"))
            val name = obj.getString("name").trim().take(MAX_CATEGORY_NAME_LENGTH)
            val key = obj.getString("key").trim()
            require(name.isNotEmpty() && key.isNotEmpty() && key.length <= MAX_KEY_LENGTH) {
                "Invalid category entry"
            }
            if (!seenCategoryKeys.add(type to key)) continue

            val rawIconKey = obj.optString("iconKey", "star").trim().take(MAX_KEY_LENGTH)
            val iconKey = if (rawIconKey in validIconKeys) rawIconKey else "star"
            val createdAt = obj.optLong("createdAtMillis", nowMillis).let {
                if (it > 0L) it else nowMillis
            }

            categories.add(
                CustomCategoryEntity(
                    id = 0L,
                    key = key,
                    type = type,
                    name = name,
                    iconKey = iconKey,
                    colorArgb = obj.optLong("colorArgb", 0xFF0D7C5DL),
                    createdAtMillis = createdAt,
                ),
            )
        }

        val hidden = mutableListOf<HiddenCategoryEntity>()
        val seenHiddenKeys = HashSet<Pair<TransactionType, String>>()
        val hiddenArray = root.optJSONArray("hiddenCategories") ?: JSONArray()
        require(hiddenArray.length() <= maxHiddenCategories) {
            "Too many hidden categories in backup"
        }
        for (i in 0 until hiddenArray.length()) {
            val obj = hiddenArray.getJSONObject(i)
            val key = obj.getString("key").trim()
            val type = TransactionType.valueOf(obj.getString("type"))
            require(key.isNotEmpty() && key.length <= MAX_KEY_LENGTH) {
                "Invalid hidden category entry"
            }
            if (!LedgerCategories.isProtected(key, type) && seenHiddenKeys.add(type to key)) {
                hidden.add(HiddenCategoryEntity(key = key, type = type))
            }
        }

        val overrides = mutableListOf<CategoryOverrideEntity>()
        val seenOverrideKeys = HashSet<Pair<TransactionType, String>>()
        val overridesArray = root.optJSONArray("categoryOverrides") ?: JSONArray()
        require(overridesArray.length() <= maxCategoryOverrides) {
            "Too many category overrides in backup"
        }
        for (i in 0 until overridesArray.length()) {
            val obj = overridesArray.getJSONObject(i)
            val key = obj.getString("key").trim()
            val type = TransactionType.valueOf(obj.getString("type"))
            val customName = obj.getString("customName").trim().take(MAX_CATEGORY_NAME_LENGTH)
            require(key.isNotEmpty() && key.length <= MAX_KEY_LENGTH && customName.isNotEmpty()) {
                "Invalid category override entry"
            }
            if (seenOverrideKeys.add(type to key)) {
                overrides.add(
                    CategoryOverrideEntity(
                        key = key,
                        type = type,
                        customName = customName,
                    ),
                )
            }
        }

        val validCategoryKeysByType = TransactionType.entries.associateWith { type ->
            val builtIn = LedgerCategories.builtInFor(type).mapTo(HashSet()) { it.key }
            val hiddenForType = hidden.asSequence().filter { it.type == type }.mapTo(HashSet()) { it.key }
            val customForType = categories.asSequence().filter { it.type == type }.mapTo(HashSet()) { it.key }
            (builtIn - hiddenForType) + customForType + LedgerCategories.fallbackKeyFor(type)
        }

        val transactions = mutableListOf<TransactionEntity>()
        val transactionsArray = root.getJSONArray("transactions")
        require(transactionsArray.length() <= maxTransactions) {
            "Too many transactions in backup"
        }
        for (i in 0 until transactionsArray.length()) {
            val obj = transactionsArray.getJSONObject(i)
            val type = TransactionType.valueOf(obj.getString("type"))
            val amountCents = obj.getLong("amountCents")
            require(amountCents in 1L..MAX_AMOUNT_CENTS) { "Invalid transaction amount" }

            val rawCategoryKey = obj.getString("categoryKey").trim()
            require(rawCategoryKey.isNotEmpty() && rawCategoryKey.length <= MAX_KEY_LENGTH) {
                "Invalid transaction category"
            }
            val validKeys = validCategoryKeysByType.getValue(type)
            val resolvedCategoryKey = if (rawCategoryKey in validKeys) {
                rawCategoryKey
            } else {
                LedgerCategories.fallbackKeyFor(type)
            }

            val note = Formatters.sanitizeNote(obj.optString("note", ""))
            val timestampMillis = obj.optLong("timestampMillis", nowMillis).let {
                if (it > 0L) it else nowMillis
            }

            transactions.add(
                TransactionEntity(
                    id = 0L,
                    type = type,
                    categoryKey = resolvedCategoryKey,
                    amountCents = amountCents,
                    note = note,
                    timestampMillis = timestampMillis,
                ),
            )
        }

        LedgerBackupData(
            transactions = transactions,
            customCategories = categories,
            hiddenCategories = hidden,
            categoryOverrides = overrides,
        )
    }
}
