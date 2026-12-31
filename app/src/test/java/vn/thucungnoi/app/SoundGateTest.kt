package vn.thucungnoi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

class SoundGateTest {
    private val random = Random(5)
    private val gate = SoundGate()
    /** Phát [seconds] giây tiếng ồn [noise] kèm giọng nói [voice]; trả về số lần cổng mở. */
    private fun play(seconds: Float, noise: Int, voice: Int = 0): Int {
        var opened = 0
        repeat((seconds * 10).toInt()) { k ->
            val pcm = ShortArray(SoundGate.STEP) { i -> (random.nextInt(-noise, noise + 1) + voice * sin(2 * PI * 210 * (k * SoundGate.STEP + i) / SoundGate.RATE)).toInt().toShort() }
            if (gate.hear(pcm, 0, pcm.size)) opened++
        }
        return opened
    }

    @Test fun staysShutInAQuietRoomAndOpensOnceForSpeech() {
        assertEquals(0, play(120f, 60)); assertTrue(gate.quietMs > 100_000)
        assertEquals(1, play(1.5f, 60, 1500)); assertEquals(0, gate.quietMs)
        assertEquals(0, play(20f, 60)); assertEquals(1, play(1f, 60, 500))
    }

    @Test fun getsUsedToASteadyFanButStillHearsSpeech() {
        assertTrue(play(20f, 900) <= 1); assertEquals(0, play(60f, 900))
        assertEquals(1, play(1.5f, 900, 4000))
    }

    @Test fun aSingleClickIsNotSpeech() {
        play(3f, 60)
        repeat(5) { assertEquals(0, play(0.1f, 60, 9000)); assertEquals(0, play(1f, 60)) }
    }
}
