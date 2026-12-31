package studio.ui.phone.scene

import studio.kernel.AssetId

/** Draw in order inside the shell's existing SceneBackdrop slot. Use black beneath translucent art. */
internal interface PlaceCanvas {
    fun fillCrop(image: AssetId, depth: AssetId?): Boolean
    fun wash(argb: Int)
    fun gradient(top: Int, bottom: Int, name: String)
    fun vignette(clearFraction: Float, edgeAlpha: Float)
    fun narrationScrim(topFraction: Float, blackAlpha: Int)
}

/** One instance per keyed scene visit. The director retains the sole revealed prefix. */
internal class PlaceSceneLayer(val backdrop: PlaceBackdrop) {
    private var active: (() -> Unit)? = null

    fun draw(canvas: PlaceCanvas, availableDepth: AssetId?, allowDepth: Boolean) {
        val palette = backdrop.palette
        val image = backdrop.image
        val depth = backdrop.depthMap(availableDepth, allowDepth)
        // The depth renderer may decline a frame after the map was selected.
        val drawn = image != null &&
            (canvas.fillCrop(image, depth) || (depth != null && canvas.fillCrop(image, null)))
        if (drawn) canvas.wash(palette.wash) else canvas.gradient(palette.top, palette.bottom, backdrop.name)
        canvas.vignette(clearFraction = 0.70f, edgeAlpha = 0.26f)
        canvas.narrationScrim(NARRATION_TOP, if (drawn) backdrop.imageScrim else backdrop.flatScrim)
    }

    /** Bind on a newly eligible director frame. Clear on cover, wait, departure or disposal. */
    fun bind(hurry: (() -> Unit)?): () -> Unit {
        val tap = object : () -> Unit {
            override fun invoke() {
                if (active !== this) return
                active = null
                hurry?.invoke()
            }
        }
        active = if (hurry != null) tap else null
        return tap
    }

    companion object {
        const val NARRATION_TOP = 1f / 3f
    }
}
