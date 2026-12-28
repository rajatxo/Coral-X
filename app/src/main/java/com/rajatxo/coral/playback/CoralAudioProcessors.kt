package com.rajatxo.coral.playback

import androidx.media3.common.util.UnstableApi

/**
 * Audio processors wired into CoralPlaybackService's custom AudioSink.
 *
 * Coral has two ExoPlayers for crossfading, so each gets its own processor
 * instance (an AudioProcessor cannot be shared by two live sinks). 8D settings
 * live here and are pushed to both instances so the standby player already has
 * the right settings when it takes over mid-crossfade.
 */
@UnstableApi
object CoralAudioProcessors {
    val spatial8D: Spatial8DProcessor = newSpatial8D()
    val spatial8DStandby: Spatial8DProcessor = newSpatial8D()

    private fun newSpatial8D(): Spatial8DProcessor = Spatial8DProcessor().also {
        it.set8DEnabled(false)
        it.setOrbitHz(0.20f)
        it.setSpatialWidth(0.75f)
    }

    fun set8DEnabled(enabled: Boolean) {
        spatial8D.set8DEnabled(enabled)
        spatial8DStandby.set8DEnabled(enabled)
    }

    fun setOrbitHz(hz: Float) {
        spatial8D.setOrbitHz(hz)
        spatial8DStandby.setOrbitHz(hz)
    }

    fun setSpatialWidth(width: Float) {
        spatial8D.setSpatialWidth(width)
        spatial8DStandby.setSpatialWidth(width)
    }
}
