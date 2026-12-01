package com.dompetku.app.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class PinSecurityManagerTest {

    private class InMemoryPinStorage : SecurePinStorage {
        var blob: String? = null
        override fun readRecordJson(): String? = blob
        override fun writeRecordJson(json: String) { blob = json }
        override fun clearAll() { blob = null }
    }

    private class MutableClock(private var currentMs: Long) : Clock() {
        fun advanceSeconds(seconds: Long) { currentMs += seconds * 1000L }
        override fun getZone(): ZoneId = ZoneId.of("UTC")
        override fun withZone(zone: ZoneId?): Clock = this
        override fun instant(): Instant = Instant.ofEpochMilli(currentMs)
    }

    @Test
    fun validatesExactlySixAsciiDigits() {
        assertTrue(PinCryptoEngine.isValidSixDigitPin("123456"))
        assertTrue(PinCryptoEngine.isValidSixDigitPin("000000"))
        assertFalse(PinCryptoEngine.isValidSixDigitPin("1234"))
        assertFalse(PinCryptoEngine.isValidSixDigitPin("12345"))
        assertFalse(PinCryptoEngine.isValidSixDigitPin("1234567"))
        assertFalse(PinCryptoEngine.isValidSixDigitPin("12345a"))
        assertFalse(PinCryptoEngine.isValidSixDigitPin(""))
    }

    @Test
    fun saltedHashIsUniquePerCall_andVerifiesConstantTime() {
        val h1 = PinCryptoEngine.hashPin("654321", iterations = 2_000)
        val h2 = PinCryptoEngine.hashPin("654321", iterations = 2_000)
        assertNotEquals(h1.saltHex, h2.saltHex)
        assertNotEquals(h1.hashHex, h2.hashHex)
        assertTrue(PinCryptoEngine.verifyPinConstantTime("654321", h1))
        assertTrue(PinCryptoEngine.verifyPinConstantTime("654321", h2))
        assertFalse(PinCryptoEngine.verifyPinConstantTime("654320", h1))
    }

    @Test
    fun legacy4DigitPinMigration_verifiesOnceThenForces6DigitCreation_noAutoPad() {
        val storage = InMemoryPinStorage()
        val clock = MutableClock(1_800_000_000_000L)
        val mgr = PinSecurityManager(storage, clock, hashIterations = 2_000)

        assertEquals(PinMode.NONE, mgr.getMode())
        assertTrue(mgr.stageLegacyPinIfNeeded("1234"))
        assertEquals(PinMode.MIGRATE_LEGACY, mgr.getMode())
        assertEquals(4, mgr.getLegacyPinLength())

        // Auto-padded "123400" MUST NOT work
        val padded = mgr.verify("123400")
        assertTrue(padded is PinVerifyResult.WrongPin)

        // Exact legacy PIN verifies and flags requiresUpgradeTo6Digits = true
        val okLegacy = mgr.verify("1234")
        assertTrue(okLegacy is PinVerifyResult.Verified)
        assertTrue((okLegacy as PinVerifyResult.Verified).requiresUpgradeTo6Digits)

        // Attempt to set 4-digit PIN fails; setting 6-digit succeeds and clears legacy record
        assertFalse(mgr.setNewSixDigitPin("5678"))
        assertTrue(mgr.setNewSixDigitPin("987654"))
        assertEquals(PinMode.ACTIVE_6_DIGIT, mgr.getMode())

        // Old 4-digit PIN no longer works; new 6-digit works with requiresUpgradeTo6Digits = false
        assertTrue(mgr.verify("1234") is PinVerifyResult.WrongPin)
        val okNew = mgr.verify("987654")
        assertTrue(okNew is PinVerifyResult.Verified)
        assertFalse((okNew as PinVerifyResult.Verified).requiresUpgradeTo6Digits)
    }

    @Test
    fun exponentialBackoffLockout_blocksEvenCorrectPinUntilExpiry_thenResets() {
        val storage = InMemoryPinStorage()
        val clock = MutableClock(1_800_000_000_000L)
        val mgr = PinSecurityManager(storage, clock, hashIterations = 2_000)
        assertTrue(mgr.setNewSixDigitPin("112233"))

        // 4 failures -> no lockout yet
        for (i in 1..4) {
            val res = mgr.verify("000000") as PinVerifyResult.WrongPin
            assertEquals(i, res.failedAttempts)
            assertEquals(0L, res.lockoutSeconds)
            assertEquals(5 - i, res.remainingBeforeLockout)
        }

        // 5th failure -> 30s lockout
        val fail5 = mgr.verify("000000") as PinVerifyResult.WrongPin
        assertEquals(5, fail5.failedAttempts)
        assertEquals(30L, fail5.lockoutSeconds)

        // Even correct PIN is rejected while locked out
        clock.advanceSeconds(10)
        val duringLock = mgr.verify("112233")
        assertTrue(duringLock is PinVerifyResult.LockedOut)
        assertEquals(20L, (duringLock as PinVerifyResult.LockedOut).remainingSeconds)

        // After lockout expires, 6th failure triggers 60s lockout
        clock.advanceSeconds(25)
        val fail6 = mgr.verify("000000") as PinVerifyResult.WrongPin
        assertEquals(6, fail6.failedAttempts)
        assertEquals(60L, fail6.lockoutSeconds)

        // Advance past 60s, enter correct PIN -> verified and attempt counter resets to 0
        clock.advanceSeconds(65)
        val ok = mgr.verify("112233")
        assertTrue(ok is PinVerifyResult.Verified)
        assertEquals(0, mgr.getStatusJson().getInt("failedAttempts"))
    }
}
