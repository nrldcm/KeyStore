package com.keystore.app.crypto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TotpTest {

    // RFC 6238 test secret "12345678901234567890" in Base32.
    private val secret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"

    @Test
    fun matchesRfc6238Sha1Vectors() {
        // Values are the last 6 digits of the published 8-digit RFC vectors:
        //   T=59         -> 94287082
        //   T=1111111109 -> 07081804
        //   T=1111111111 -> 14050471
        //   T=1234567890 -> 89005924
        assertEquals("287082", Totp.generate(secret, 59_000L, algorithm = Totp.Algorithm.SHA1))
        assertEquals("081804", Totp.generate(secret, 1_111_111_109_000L, algorithm = Totp.Algorithm.SHA1))
        assertEquals("050471", Totp.generate(secret, 1_111_111_111_000L, algorithm = Totp.Algorithm.SHA1))
        assertEquals("005924", Totp.generate(secret, 1_234_567_890_000L, algorithm = Totp.Algorithm.SHA1))
    }

    @Test
    fun secondsRemainingCountsDownWithinPeriod() {
        assertEquals(30, Totp.secondsRemaining(0L))
        assertEquals(1, Totp.secondsRemaining(29_000L))
        assertEquals(30, Totp.secondsRemaining(30_000L))
    }

    @Test
    fun validatesSecrets() {
        assertTrue(Totp.isValidSecret(secret))
        assertTrue(Totp.isValidSecret("jbsw y3dp ehpk 3pxp"))
        assertFalse(Totp.isValidSecret("not base32 !!!"))
    }
}
