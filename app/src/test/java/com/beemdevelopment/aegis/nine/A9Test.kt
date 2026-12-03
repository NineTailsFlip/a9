package com.beemdevelopment.aegis.nine

import com.beemdevelopment.aegis.otp.TotpInfo
import com.beemdevelopment.aegis.vault.VaultEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class A9Test {
    private fun entry(issuer: String, name: String, favourite: Boolean = false) =
        VaultEntry(TotpInfo(ByteArray(10) { it.toByte() }), name, issuer).apply { setIsFavorite(favourite) }

    @Test
    fun codesAreSplitInTheMiddleForReading() {
        assertEquals("123 456", A9.group("123456", true))
        assertEquals("1234 5678", A9.group("12345678", true))
        assertEquals("1234 567", A9.group("1234567", true))
        assertEquals("ABCDE", A9.group("ABCDE", false))  // Steam
    }

    @Test
    fun favouritesFirstThenByIssuerAndName() {
        val sorted = A9.sorted(listOf(entry("b", "x"), entry("A", "y"), entry("z", "w", favourite = true), entry("a", "a")))
        assertEquals(listOf("z", "a", "A", "b"), sorted.map { it.issuer })
        assertEquals("a", sorted[1].name)
    }

    @Test
    fun theLabelJoinsIssuerAndAccount() {
        assertEquals("GitHub · me", A9.label(entry("GitHub", "me")))
        assertEquals("me", A9.label(entry("", "me")))
        assertEquals("(no name)", A9.label(entry("", "")))
    }

    @Test
    fun aTimeCodeHasSecondsLeftWithinItsPeriod() {
        val info = TotpInfo(ByteArray(10))
        val left = A9.secondsLeft(info)!!
        assertTrue(left in 1..30)
        assertEquals(6, A9.code(info).replace(" ", "").length)
        assertNull(A9.secondsLeft(com.beemdevelopment.aegis.otp.HotpInfo(ByteArray(10))))
    }
}
