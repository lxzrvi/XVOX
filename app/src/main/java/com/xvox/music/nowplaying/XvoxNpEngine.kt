package com.xvox.music.nowplaying

/**
 * Real-playback hook for the BitChord Now Playing screen.
 * Implemented over the Media3 session in XvoxNpBridge.
 */
interface NpEngine {
    fun isPlaying(): Boolean
    fun positionMs(): Long
    fun durationMs(): Long
    fun currentIndex(): Int
    fun toggle()
    fun setVolume(v: Float) {}
    fun seekTo(ms: Long)
    fun skipTo(index: Int)
    fun next()
    fun prev()
}
