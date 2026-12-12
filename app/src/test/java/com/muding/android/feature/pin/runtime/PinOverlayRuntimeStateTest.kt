package com.muding.android.feature.pin.runtime

import com.muding.android.domain.usecase.PinScaleMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinOverlayRuntimeStateTest {

    @Test
    fun `opacity defaults to full and clamps into allowed range`() {
        val state = PinOverlayRuntimeState(
            scaleMode = PinScaleMode.LOCK_ASPECT,
            shadowEnabled = true,
            cornerRadiusDp = 12f
        )
        assertEquals(PinOverlayRuntimeState.MAX_OPACITY, state.opacity, 0.001f)

        state.updateOpacity(0.05f)
        assertEquals(PinOverlayRuntimeState.MIN_OPACITY, state.opacity, 0.001f)

        state.updateOpacity(0.65f)
        assertEquals(0.65f, state.opacity, 0.001f)

        state.updateOpacity(1.8f)
        assertEquals(PinOverlayRuntimeState.MAX_OPACITY, state.opacity, 0.001f)
    }

    @Test
    fun `locked defaults to false and toggles cleanly`() {
        val state = PinOverlayRuntimeState(
            scaleMode = PinScaleMode.LOCK_ASPECT,
            shadowEnabled = false,
            cornerRadiusDp = 0f
        )
        assertFalse(state.locked)

        state.updateLocked(true)
        assertTrue(state.locked)

        state.updateLocked(false)
        assertFalse(state.locked)
    }
}
