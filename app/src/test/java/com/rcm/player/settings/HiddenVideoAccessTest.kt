package com.rcm.player.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HiddenVideoAccessTest {
    @Test fun locksWhileLoadingAndWhenProtectionHasNoAuthentication() {
        assertTrue(HiddenVideoAccess().locked)
        assertTrue(HiddenVideoAccess(protected = true, ready = true).locked)
    }

    @Test fun authenticationAndDisabledProtectionAllowBrowsing() {
        assertFalse(HiddenVideoAccess(ready = true).locked)
        val authenticated = HiddenVideoAccess(protected = true, authenticated = true, ready = true)
        assertFalse(authenticated.locked)
        assertTrue(authenticated.copy(authenticated = false).locked)
    }
}
