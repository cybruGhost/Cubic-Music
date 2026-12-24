package com.darkxvenom.itune.ui.settings

import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.ui.player.EnginePopupPage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * One front door for every sound-effect and transition control. Screens outside Settings (the full
 * player, the radio player) no longer host their own effect panels; they call [open] and the home
 * host brings up Settings → Audio Lab on the right page.
 */
object AudioLabLauncher {

    class Request(
        val page: EnginePopupPage,
        val target: SettingsAudioLabTarget,
    )

    private val _request = MutableStateFlow<Request?>(null)
    val request: StateFlow<Request?> = _request.asStateFlow()

    fun open(
        page: EnginePopupPage = EnginePopupPage.MAIN,
        target: SettingsAudioLabTarget = SettingsAudioLabTarget.DEFAULT,
    ) {
        _request.value = Request(page, target)
        // Get the full player out of the way so Audio Lab is what the user sees.
        MusicPlayerState.expanded = false
    }

    fun openTransitions() = open(EnginePopupPage.MAIN, SettingsAudioLabTarget.TRANSITION)

    fun consume(request: Request) {
        if (_request.value === request) _request.value = null
    }
}
