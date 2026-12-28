package com.suri.suriosradar.mini

import com.suri.suriosradar.Detection
import com.suri.suriosradar.FrameSequence
import com.suri.suriosradar.LiveRadar
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class LiveRadarTest {
    private val radar = LiveRadar()
    private fun p(slot: Int, x: Int, y: Int = 3000) = Detection(slot, x.toFloat(), y.toFloat())

    @Test fun threeTargetsCrossAndExchangeSlots() {
        val ids = radar.observe(listOf(p(1, -500), p(2, 500), p(3, 0, 5800)), 0).map { it.id }
        for (frame in 1..10) {
            val x = frame * 100 - 500
            val swapped = x > 0
            val a = p(if (swapped) 2 else 1, x)
            val b = p(if (swapped) 1 else 2, -x)
            val tracks = radar.observe(listOf(b, a, p(3, 0, 5800)), frame * 100L)
            assertEquals(listOf(ids[1], ids[0], ids[2]), tracks.map { it.id })
        }
    }

    @Test fun fadeAndReacquire() {
        val t = radar.observe(listOf(p(2, 0)), 0).single()
        assertTrue(radar.observe(emptyList(), 200).single().opacity(200) in 0.1f..0.9f)
        assertEquals(t.id, radar.observe(listOf(p(3, 60)), 220).single().id)
        assertTrue(radar.observe(emptyList(), 520).isEmpty())
        assertNotEquals(t.id, radar.observe(listOf(p(3, 60)), 600).single().id)
    }

    @Test fun noBridgeAcrossImpossibleJump() {
        val first = radar.observe(listOf(p(1, -1500)), 0).single()
        val second = radar.observe(listOf(p(1, 1500)), 100).single()
        assertNotEquals(first.id, second.id)
        assertEquals(1500f, second.position(100).x, 0.01f)
    }

    @Test fun continuousMotionAndBoundedPrediction() {
        radar.observe(listOf(p(1, 0)), 0)
        val t = radar.observe(listOf(p(1, 200)), 100).single()
        assertEquals(0f, t.position(100).x, 0.01f)
        assertTrue(t.position(132).x in 1f..199f)
        assertEquals(t.position(180), t.position(275))
        assertEquals(0f, t.opacity(300 + 100L), 0f)
    }

    @Test fun sectorLimits() {
        assertTrue(p(1, 0, 6000).inSector())
        assertTrue(p(1, 5100).inSector())
        assertTrue(p(1, -5100).inSector())
        assertFalse(p(1, 0, 6001).inSector())
        assertFalse(p(1, 4000, 1500).inSector())
        assertFalse(p(1, 0, 0).inSector())
    }

    @Test fun sequenceWrapSilenceAndReset() {
        val seq = FrameSequence()
        assertEquals(0, seq.missing(255, 0))
        assertEquals(0, seq.missing(0, 100))
        assertNull(seq.missing(0, 110))
        assertNull(seq.missing(255, 120))
        assertEquals(2, seq.missing(3, 200))
        assertEquals(0, seq.missing(0, 500))
        seq.reset()
        assertEquals(0, seq.missing(240, 501))
    }

    @Test fun threeSlotPacket() {
        val bytes = ByteBuffer.allocate(29).order(ByteOrder.LITTLE_ENDIAN).put(2).put(7)
        for (i in -1..1) {
            bytes.put(1).putShort((i * 1000).toShort()).putShort(3500)
                .putShort((i * 200).toShort()).putShort(320)
        }
        val packet = RadarMiniPacketCodec.decode(bytes.array())
        assertEquals(3, packet.rawTargetCount)
        assertEquals(listOf(-200, 0, 200), packet.targets.map { it.speedMmPerSecond })
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidLength() { RadarMiniPacketCodec.decode(ByteArray(20)) }
}
