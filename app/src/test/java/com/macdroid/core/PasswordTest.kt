package com.macdroid.core

import com.macdroid.ui.desktop.checkPassword
import com.macdroid.ui.desktop.hashPassword
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordTest {
    @Test fun hashAndVerify() {
        val h = hashPassword("s3cret")
        assertTrue(h.startsWith("sha256:"))
        assertTrue(checkPassword("s3cret", h))
        assertFalse(checkPassword("wrong", h))
        assertNotEquals(h, hashPassword("s3cret"))   // salted
    }

    @Test fun legacyPlainText() {
        assertTrue(checkPassword("abc", "abc"))
        assertFalse(checkPassword("abd", "abc"))
    }
}
