package studio.render.scene3d.api

public enum class LightMode { FIXED, HELD }

public data class ModelRefV2(
    val base: ModelRef,
    val states: List<String> = emptyList(),
    val light: LightMode = LightMode.FIXED,
    val longestMetres: Float? = null,
)
