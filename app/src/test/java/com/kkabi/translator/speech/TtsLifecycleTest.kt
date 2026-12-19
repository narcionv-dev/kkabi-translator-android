package com.kkabi.translator.speech

import com.kkabi.translator.speech.TtsLifecycle.Phase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TtsLifecycleTest {

    @Test
    fun `first create request starts initializing with a new generation`() {
        val lifecycle = TtsLifecycle()
        assertEquals(Phase.UNINITIALIZED, lifecycle.phase)
        assertFalse(lifecycle.isUsable)

        val generation = lifecycle.onCreateRequested()

        assertNotNull(generation)
        assertEquals(Phase.INITIALIZING, lifecycle.phase)
        assertEquals(generation, lifecycle.currentGeneration)
        // 초기화 중에는 중복 생성 요청을 받지 않는다.
        assertNull(lifecycle.onCreateRequested())
    }

    @Test
    fun `successful init makes the engine usable and does not request another creation`() {
        val lifecycle = TtsLifecycle()
        val generation = lifecycle.onCreateRequested()!!

        assertTrue(lifecycle.onInitResult(generation, success = true))

        assertEquals(Phase.READY, lifecycle.phase)
        assertTrue(lifecycle.isUsable)
        assertNull(lifecycle.onCreateRequested())
    }

    @Test
    fun `failed init returns to uninitialized so the next use can create again`() {
        val lifecycle = TtsLifecycle()
        val first = lifecycle.onCreateRequested()!!

        assertTrue(lifecycle.onInitResult(first, success = false))
        assertEquals(Phase.UNINITIALIZED, lifecycle.phase)
        assertFalse(lifecycle.isUsable)

        val second = lifecycle.onCreateRequested()
        assertNotNull(second)
        assertTrue(second!! > first)
        assertEquals(Phase.INITIALIZING, lifecycle.phase)
    }

    @Test
    fun `release after ready allows re-initialization on next screen entry`() {
        val lifecycle = TtsLifecycle()
        val first = lifecycle.onCreateRequested()!!
        lifecycle.onInitResult(first, success = true)
        assertTrue(lifecycle.isUsable)

        lifecycle.onReleased()
        assertEquals(Phase.UNINITIALIZED, lifecycle.phase)
        assertFalse(lifecycle.isUsable)

        val second = lifecycle.onCreateRequested()
        assertNotNull(second)
        assertTrue(second!! > first)
        assertEquals(Phase.INITIALIZING, lifecycle.phase)

        assertTrue(lifecycle.onInitResult(second, success = true))
        assertTrue(lifecycle.isUsable)
    }

    @Test
    fun `stale init callback from before release is ignored`() {
        val lifecycle = TtsLifecycle()
        val first = lifecycle.onCreateRequested()!!

        // 초기화 진행 중에 해제 → 늦게 도착한 첫 엔진의 onInit은 무시된다.
        lifecycle.onReleased()
        assertFalse(lifecycle.onInitResult(first, success = true))
        assertEquals(Phase.UNINITIALIZED, lifecycle.phase)
        assertFalse(lifecycle.isUsable)

        // 새 세대의 초기화는 정상 반영된다.
        val second = lifecycle.onCreateRequested()!!
        assertTrue(second > first)
        assertTrue(lifecycle.onInitResult(second, success = true))
        assertTrue(lifecycle.isUsable)
    }

    @Test
    fun `init result without a pending request is ignored`() {
        val lifecycle = TtsLifecycle()
        // 아무 요청 없이 콜백이 오면 무시.
        assertFalse(lifecycle.onInitResult(1, success = true))
        assertEquals(Phase.UNINITIALIZED, lifecycle.phase)

        // 이미 완료된 뒤의 중복 콜백도 무시.
        val generation = lifecycle.onCreateRequested()!!
        assertTrue(lifecycle.onInitResult(generation, success = true))
        assertFalse(lifecycle.onInitResult(generation, success = false))
        assertEquals(Phase.READY, lifecycle.phase)
    }
}
