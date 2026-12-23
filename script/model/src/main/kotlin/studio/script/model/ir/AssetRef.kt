package studio.script.model.ir

import kotlinx.serialization.Serializable

@Serializable
@Suppress("LongParameterList")
public data class AssetRef(
    val id: String,
    val kind: String,
    val placeholder: Boolean,
    val aspect: String = "4:3",
    val brief: String? = null,
    val hash: String? = null,
    val op: Int? = null,
)
