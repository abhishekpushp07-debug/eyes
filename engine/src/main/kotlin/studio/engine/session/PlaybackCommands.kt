package studio.engine.session

import studio.engine.director.RevealLoop

internal fun RevealLoop.navigate(intent: Intent) {
    when (intent) {
        is Intent.Focus -> focus(intent.ctx)
        is Intent.Unlock -> unlock(intent.notice)
        is Intent.SetPace -> setPace(intent.pace)
        Intent.Hurry -> hurry()
        Intent.Resume -> resume()
        Intent.Pause -> pause()
        Intent.ClearGate -> clearGate()
        else -> error("Expected a playback command")
    }
}
