package com.example.game

class GameLoop {
    private var lastFrameNanos: Long = 0L

    fun reset() {
        lastFrameNanos = 0L
    }

    fun computeDeltaSeconds(frameTimeNanos: Long): Float {
        if (lastFrameNanos == 0L) {
            lastFrameNanos = frameTimeNanos
            return 1f / 60f
        }
        val rawDt = (frameTimeNanos - lastFrameNanos) / 1_000_000_000f
        lastFrameNanos = frameTimeNanos
        // Clamp dt to prevent tunneling after app pause/resume spikes
        return rawDt.coerceIn(0.001f, 0.05f)
    }
}
