package com.pinliquid.preview

import org.junit.Assert.*
import org.junit.Test

class ReferenceSpecTest {
    @Test fun referenceGeometry() {
        val g=ReferenceGeometry(1080f,2416f)
        assertEquals(267f,g.pitch,0.01f)
        assertEquals(198f,g.diameter,0.01f)
        assertEquals(540f,g.keys.last().x,0.01f)
        assertEquals(10,g.keys.size)
        assertEquals(66f,g.dotX(1,6)-g.dotX(0,6),0.01f)
        assertEquals(540f,(g.dotX(0,6)+g.dotX(5,6))/2f,0.01f)
    }
    @Test fun exactTimingConstants() {
        assertEquals(105,ReferenceSpec.REVEAL_MS)
        assertEquals(100,ReferenceSpec.DOT_POP_MS)
        assertEquals(125,ReferenceSpec.PRESS_IN_MS)
        assertEquals(125,ReferenceSpec.PRESS_OUT_MS)
        assertEquals(325,ReferenceSpec.ERROR_MS)
        assertEquals(0f,ReferenceSpec.shake(0f,1080f),0f)
        assertEquals(0f,ReferenceSpec.shake(1f,1080f),0f)
        assertTrue((0..100).all{kotlin.math.abs(ReferenceSpec.shake(it/100f,1080f))<=10.001f})
    }
    @Test fun demoSequenceIsNotStored() {
        for(length in listOf(4,6)) {
            var state=DemoProgress()
            for(i in 1..length)state=state.press(i,length)
            assertEquals(length,state.count)
            assertTrue(state.matches)
            assertFalse(DemoProgress().press(9,length).matches)
        }
    }
}
