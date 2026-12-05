package com.muding.android

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainActivityPolicyTest {

    @Test
    fun `auto starts floating ball only when permission granted and user enabled it`() {
        assertTrue(shouldAutoStartFloatingBall(hasOverlayPermission = true, floatingBallEnabled = true))
        assertFalse(shouldAutoStartFloatingBall(hasOverlayPermission = true, floatingBallEnabled = false))
        assertFalse(shouldAutoStartFloatingBall(hasOverlayPermission = false, floatingBallEnabled = true))
        assertFalse(shouldAutoStartFloatingBall(hasOverlayPermission = false, floatingBallEnabled = false))
    }
}
