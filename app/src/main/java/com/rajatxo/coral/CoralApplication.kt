package com.rajatxo.coral

import android.app.Application
import com.rajatxo.coral.audio.TypewriterSound
import com.rajatxo.coral.crash.CrashHandler
import com.rajatxo.coral.data.prefs.CrossfadeManager
import com.rajatxo.coral.data.prefs.PlaybackHistory
import com.rajatxo.coral.data.prefs.SectionToggleManager
import com.rajatxo.coral.data.prefs.SpeedDialModeManager
import com.rajatxo.coral.data.prefs.SpeedDialPinStore
import com.rajatxo.coral.data.prefs.UpdateChannelManager

class CoralApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashHandler.install(this)
        TypewriterSound.init(this)

        // ★ Init all preference stores — must happen before any screen reads them
        SectionToggleManager.init(this)
        UpdateChannelManager.init(this)
        CrossfadeManager.init(this)
        SpeedDialPinStore.init(this)
        SpeedDialModeManager.init(this)
        PlaybackHistory.init(this)
        com.rajatxo.coral.data.prefs.SoundHapticsManager.init(this)
        // ★ Init all Cynthia customization prefs
        com.rajatxo.coral.data.prefs.CynthiaNavBarCustomization.init(this)
        com.rajatxo.coral.data.prefs.CynthiaSearchFabCustomization.init(this)
        com.rajatxo.coral.data.prefs.CynthiaTodaysTopCardCustomization.init(this)
        com.rajatxo.coral.data.prefs.CynthiaMiniPlayerCustomization.init(this)
        com.rajatxo.coral.data.prefs.CynthiaTabCapsulePosition.init(this)
        com.rajatxo.coral.data.prefs.CynthiaSearchFabPosition.init(this)
        // ★ Lyrics picker highlight animation (PULSE_RING / SUN_GLOW)
        com.rajatxo.coral.data.prefs.LyricsAnimationManager.init(this)
        // ★ Lutea playlist/player stores
        com.rajatxo.coral.data.store.PlaylistStore.init(this)
        com.rajatxo.coral.data.store.SongEditStore.init(this)
        com.rajatxo.coral.data.store.FavouriteStore.init(this)
        com.rajatxo.coral.data.store.PlaybackStatsStore.init(this)
        com.rajatxo.coral.data.prefs.UserNameManager.init(this)

        // Warm the song cache off the main thread so the first Home open has no disk parse.
        Thread {
            com.rajatxo.coral.data.scanner.SongCache.load(applicationContext)
        }.start()
    }
}
