package studio.script.model.ir

import studio.kernel.StoryClock

sealed interface Body {
    data class Media(val kind: String, val count: Int = 1) : Body
}

data class AssetRef(val op: Int?, val kind: String, val details: PictureDetails? = null)
data class PictureDetails(val taken: StoryClock? = null, val sent: StoryClock? = null, val device: String? = null)
