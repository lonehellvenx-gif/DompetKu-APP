package com.dompetku.app.domain

import org.json.JSONObject

object IconKeyResolver {
    const val ICON_FAMILY = "Lucide"
    const val ICON_LICENSE = "ISC"
    const val FALLBACK_CATEGORY = "tag"
    const val FALLBACK_POCKET = "wallet"

    val SUPPORTED_KEYS: Set<String> = setOf(
        "home", "receipt", "bar-chart-2", "wallet", "settings",
        "sun", "moon", "bell", "eye", "eye-off", "plus", "chevron-right", "chevron-down",
        "chevron-left", "chevron-up", "x", "check", "trash-2", "edit-2", "copy", "lock",
        "shield", "cloud", "download", "upload", "file-spreadsheet", "file-text", "calendar",
        "calendar-range", "clock", "rotate-ccw", "sliders-horizontal", "arrow-down-left",
        "arrow-up-right", "arrow-left-right", "trending-up", "layers", "search", "info",
        "sparkles", "alert-triangle", "archive", "banknote", "landmark", "smartphone",
        "credit-card", "piggy-bank", "building-2", "users", "utensils", "cookie", "coffee",
        "car", "fuel", "bike", "train", "shopping-bag", "shopping-basket", "zap", "shirt",
        "gamepad-2", "pill", "heart-pulse", "scissors", "book-open", "package", "wifi",
        "droplet", "apple", "baby", "gift", "paw-print", "briefcase", "dumbbell",
        "file-check", "cigarette", "hand-heart", "monitor", "award", "key", "store",
        "undo-2", "ticket", "handshake", "coins", "tag"
    )

    val LEGACY_ALIAS_MAP: Map<String, String> = mapOf(
        "💵" to "banknote", "🏦" to "landmark", "🏛️" to "landmark", "🏛" to "landmark",
        "📱" to "smartphone", "🏡" to "users", "🦁" to "landmark", "💜" to "wallet",
        "🧡" to "wallet", "👛" to "wallet", "💳" to "credit-card",
        "🍜" to "utensils", "🍿" to "cookie", "☕" to "coffee", "🚗" to "car",
        "🚙" to "car", "🚕" to "car", "🏍️" to "bike", "🏍" to "bike",
        "⛽" to "fuel", "🚆" to "train", "🛍️" to "shopping-bag", "🛍" to "shopping-bag",
        "🛒" to "shopping-basket", "⚡" to "zap", "🧺" to "shirt", "🎮" to "gamepad-2",
        "💊" to "pill", "🏠" to "home", "📶" to "wifi", "💈" to "scissors",
        "💄" to "scissors", "📚" to "book-open", "📦" to "package", "🧾" to "receipt",
        "🛡️" to "shield", "🛡" to "shield", "👶" to "baby", "🍎" to "apple",
        "🎁" to "gift", "🐾" to "paw-print", "🏢" to "building-2", "⚽" to "dumbbell",
        "👕" to "shirt", "🚬" to "cigarette", "🤲" to "hand-heart", "📲" to "smartphone",
        "💧" to "droplet", "🏷️" to "tag", "🏷" to "tag",
        "💼" to "briefcase", "🎉" to "award", "💸" to "coins", "✨" to "sparkles",
        "🔑" to "key", "🐷" to "piggy-bank", "💹" to "trending-up", "📈" to "trending-up",
        "🤝" to "handshake", "🎟️" to "ticket", "🎟" to "ticket", "↩️" to "undo-2",
        "↩" to "undo-2", "🏆" to "award", "🏪" to "store",
        "🔄" to "arrow-left-right", "⚖️" to "sliders-horizontal", "⚖" to "sliders-horizontal",
        "🔥" to "trending-up", "🔁" to "rotate-ccw", "📊" to "bar-chart-2", "⚙️" to "settings",
        "🔔" to "bell", "🌙" to "moon", "☀️" to "sun", "🔐" to "lock"
    )

    val CATEGORY_ID_PREFERRED: Map<String, String> = mapOf(
        "c_food" to "utensils", "c_ck_17" to "cookie", "c_trans" to "car", "c_shop" to "shopping-basket",
        "c_bill" to "zap", "c_laundry" to "shirt", "c_fun" to "gamepad-2", "c_health" to "pill",
        "c_ck_33" to "home", "c_ck_37" to "wifi", "c_ck_23" to "scissors", "c_edu" to "book-open",
        "c_other_e" to "package", "c_admin" to "receipt", "c_topup" to "smartphone",
        "c_ck_13" to "shield", "c_ck_14" to "baby", "c_ck_16" to "apple", "c_ck_18" to "monitor",
        "c_ck_19" to "gift", "c_ck_20" to "paw-print", "c_ck_22" to "building-2", "c_ck_26" to "car",
        "c_ck_27" to "bike", "c_ck_28" to "dumbbell", "c_ck_29" to "file-check", "c_ck_30" to "shirt",
        "c_ck_32" to "cigarette", "c_ck_34" to "hand-heart", "c_ck_36" to "car",
        "c_salary" to "briefcase", "c_bonus" to "award", "c_transfer_in" to "coins",
        "c_gift" to "gift", "c_other_i" to "sparkles", "c_ck_1" to "piggy-bank",
        "c_ck_2" to "trending-up", "c_ck_4" to "handshake", "c_ck_6" to "ticket",
        "c_ck_7" to "undo-2", "c_ck_8" to "award", "c_ck_9" to "store", "c_ck_10" to "key",
        "c_ck_11" to "piggy-bank", "c_inv" to "trending-up", "c_inv_tx" to "trending-up"
    )

    fun resolve(rawId: String?, fallback: String = FALLBACK_CATEGORY): String {
        val trimmed = rawId?.trim().orEmpty()
        if (trimmed.isEmpty()) return fallback
        val lower = trimmed.lowercase()
        if (lower in SUPPORTED_KEYS) return lower
        LEGACY_ALIAS_MAP[trimmed]?.let { return it }
        LEGACY_ALIAS_MAP[trimmed.replace("\uFE0F", "")]?.let { return it }
        return fallback
    }

    fun resolveCategory(categoryId: String?, rawId: String?): String {
        val trimmed = rawId?.trim().orEmpty()
        if (trimmed.lowercase() in SUPPORTED_KEYS) return trimmed.lowercase()
        if (!categoryId.isNullOrBlank()) CATEGORY_ID_PREFERRED[categoryId]?.let { return it }
        return resolve(rawId, FALLBACK_CATEGORY)
    }

    fun resolvePocket(rawId: String?): String = resolve(rawId, FALLBACK_POCKET)

    fun mappingJson(): JSONObject = JSONObject().apply {
        put("family", ICON_FAMILY)
        put("license", ICON_LICENSE)
        put("legacyMap", JSONObject(LEGACY_ALIAS_MAP))
        put("categoryIdMap", JSONObject(CATEGORY_ID_PREFERRED))
    }
}
