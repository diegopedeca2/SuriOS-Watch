package com.suri.suriosradar

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

const val STALE_MS = 300L
const val RANGE_MM = 6000
private const val FADE_MS = 300L

class FrameSequence {
    private var last: Int? = null
    private var at = 0L

    fun reset() { last = null }

    // Null means duplicate or reordered. A long silence starts a fresh epoch.
    fun missing(sequence: Int, now: Long): Int? {
        val delta = last?.takeIf { now - at < STALE_MS }?.let { (sequence - it) and 255 } ?: 1
        if (delta !in 1..127) return null
        last = sequence
        at = now
        return delta - 1
    }
}

data class Detection(val slot: Int, val x: Float, val y: Float) {
    fun inSector(range: Int = RANGE_MM) =
        y > 0 && hypot(x, y) <= range && abs(x) <= 1.732051f * y
}

data class Track(
    val id: Int, val sample: Detection, val at: Long,
    val x: Float = sample.x, val y: Float = sample.y,
    val vx: Float = 0f, val vy: Float = 0f,
    val startX: Float = x, val startY: Float = y
) {
    // Velocity in mm/ms. Blend corrections over 65 ms and cap dead reckoning.
    fun position(now: Long): Detection {
        val dt = (now - at).coerceIn(0L, 80L).toFloat()
        val blend = min(1f, dt / 65f)
        return Detection(sample.slot, startX + (x - startX) * blend + vx * dt,
            startY + (y - startY) * blend + vy * dt)
    }

    fun opacity(now: Long) = ((FADE_MS - (now - at)) / 160f).coerceIn(0f, 1f)

    fun update(next: Detection, now: Long): Track {
        val dt = (now - at).coerceAtLeast(40L).toFloat()
        val current = position(now)
        val dx = next.x - sample.x
        val dy = next.y - sample.y
        val gain = (hypot(dx, dy) / 180f).coerceIn(0.35f, 1f)
        fun velocity(old: Float, change: Float): Float {
            if (abs(change) < 15f) return old * 0.2f
            return (old * 0.4f + 0.6f * change / dt).coerceIn(-3f, 3f)
        }
        return Track(id, next, now, x + gain * (next.x - x), y + gain * (next.y - y),
            velocity(vx, dx), velocity(vy, dy), current.x, current.y)
    }
}

class LiveRadar {
    private var tracks = emptyList<Track>()
    private var nextId = 0

    fun reset() { tracks = emptyList() }

    fun observe(input: List<Detection>, now: Long): List<Track> {
        val points = input.filter { it.inSector() }
        require(points.size <= 3)
        val old = tracks.filter { it.opacity(now) > 0f }
        val assignment = IntArray(points.size) { -1 }
        var best = assignment.copyOf()
        var lowest = Float.POSITIVE_INFINITY

        // Exhaustive partial assignment of at most three detections, including births.
        fun visit(i: Int, used: Int, cost: Float) {
            if (cost >= lowest) return
            if (i == points.size) {
                best = assignment.copyOf()
                lowest = cost
                return
            }
            val p = points[i]
            for (j in old.indices) {
                val bit = 1 shl j
                if ((used and bit) != 0) continue
                val t = old[j]
                val dt = (now - t.at).coerceIn(0L, 200L).toFloat()
                val distance = hypot(p.x - t.x - t.vx * dt, p.y - t.y - t.vy * dt)
                val gate = 260f + 3.5f * dt
                if (distance > gate) continue
                assignment[i] = j
                visit(i + 1, used or bit, cost + distance + if (p.slot == t.sample.slot) 0f else 10f)
            }
            assignment[i] = -1
            visit(i + 1, used, cost + 1000f)
        }
        visit(0, 0, 0f)
        val live = points.mapIndexed { i, p ->
            old.getOrNull(best[i])?.update(p, now) ?: Track(nextId++, p, now)
        }
        val fading = old.filterIndexed { i, t ->
            i !in best && points.none { it.slot == t.sample.slot }
        }.sortedByDescending { it.at }
        tracks = live + fading.take(3 - live.size)
        return tracks
    }
}
