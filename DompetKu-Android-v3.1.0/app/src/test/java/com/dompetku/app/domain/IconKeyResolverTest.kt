package com.dompetku.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IconKeyResolverTest {
    @Test
    fun legacyEmojiIdsResolveToSemanticLucideKeys_withSafeFallback() {
        assertEquals("utensils", IconKeyResolver.resolveCategory("c_food", "🍜"))
        assertEquals("cookie", IconKeyResolver.resolveCategory("c_ck_17", "🍿"))
        assertEquals("car", IconKeyResolver.resolveCategory("c_trans", "🚗"))
        assertEquals("home", IconKeyResolver.resolveCategory("c_ck_33", "🏠"))
        assertEquals("zap", IconKeyResolver.resolveCategory("c_bill", "⚡"))
        assertEquals("shirt", IconKeyResolver.resolveCategory("c_laundry", "🧺"))
        assertEquals("wifi", IconKeyResolver.resolveCategory("c_ck_37", "📶"))
        assertEquals("scissors", IconKeyResolver.resolveCategory("c_ck_23", "💈"))
        assertEquals("banknote", IconKeyResolver.resolvePocket("💵"))
        assertEquals("landmark", IconKeyResolver.resolvePocket("🏦"))
        assertEquals("tag", IconKeyResolver.resolve("unknown_xyz"))
        assertEquals("wallet", IconKeyResolver.resolvePocket("???"))
        IconKeyResolver.LEGACY_ALIAS_MAP.values.forEach { assertTrue(it in IconKeyResolver.SUPPORTED_KEYS) }
    }
}
