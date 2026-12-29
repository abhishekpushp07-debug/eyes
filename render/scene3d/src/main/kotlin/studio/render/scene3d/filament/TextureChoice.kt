package studio.render.scene3d.filament

private const val BLOCK_SIDE = 4
private const val TEXEL = 1
private const val RGB_BLOCK_BYTES = 8
private const val RGBA_BLOCK_BYTES = 16
private const val RGBA_BYTES = 4
private const val OBJECT_SIDE = 1024

internal enum class TextureFormat(
    val side: Int,
    val blockBytes: Int,
) {
    ASTC_4X4(BLOCK_SIDE, RGBA_BLOCK_BYTES),
    BC3(BLOCK_SIDE, RGBA_BLOCK_BYTES),
    ETC2_RGB(BLOCK_SIDE, RGB_BLOCK_BYTES),
    ETC2_RGBA(BLOCK_SIDE, RGBA_BLOCK_BYTES),
    RGBA8(TEXEL, RGBA_BYTES),
}

internal data class TextureCaps(
    val astc: Boolean,
    val etc2: Boolean,
    val maxAnisotropy: Int,
    val bc3Linear: Boolean = false,
    val bc3Srgb: Boolean = false,
) {
    /** Match the fixed format order in gltfio 1.82 Ktx2Provider before allocation. */
    fun providerFormat(srgb: Boolean): TextureFormat =
        when {
            srgb && etc2 -> TextureFormat.ETC2_RGBA
            (if (srgb) bc3Srgb else bc3Linear) -> TextureFormat.BC3
            else -> TextureFormat.RGBA8
        }
}

internal data class TextureSpec(
    val width: Int,
    val height: Int,
    val levels: Int,
    val alpha: Boolean,
    val providerFormat: TextureFormat? = null,
)

internal data class TexturePlan(
    val formats: List<TextureFormat>,
    val bytes: Long,
    val anisotropy: Int,
)

/** What the textures of one file may take. The default is that of an object in the hand. */
internal data class TextureLimits(
    val bytes: Long = TextureChoice.CAP_BYTES,
    val side: Int = OBJECT_SIDE,
)

internal object TextureChoice {
    const val CAP_BYTES = 48_000_000L
    private const val NO_ALLOCATION = 0L
    private const val MAX_RAW_SIDE = 256
    private const val BASE_LEVEL = 1
    private const val MIP_DIVISOR = 2
    private const val ANISOTROPY_OFF = 1
    private const val MAX_ANISOTROPY = 4

    /** Validate all allocations before invoking a transcoder. Never synthesize mip levels. */
    fun plan(
        caps: TextureCaps,
        reference: Boolean,
        textures: List<TextureSpec>,
        limits: TextureLimits = TextureLimits(),
    ): TexturePlan? {
        val formats = mutableListOf<TextureFormat>()
        var total = NO_ALLOCATION
        for (spec in textures) {
            val format = choose(caps, spec, limits.side) ?: return null
            total += mipBytes(spec, format)
            if (total > limits.bytes) return null
            formats.add(format)
        }
        val filtering = if (reference) caps.maxAnisotropy.coerceIn(ANISOTROPY_OFF, MAX_ANISOTROPY) else ANISOTROPY_OFF
        return TexturePlan(formats, total, filtering)
    }

    private fun choose(
        caps: TextureCaps,
        spec: TextureSpec,
        longest: Int,
    ): TextureFormat? {
        val side = maxOf(spec.width, spec.height)
        if (minOf(spec.width, spec.height) < TEXEL || side > longest) return null
        if (spec.levels !in BASE_LEVEL..(Int.SIZE_BITS - side.countLeadingZeroBits())) return null
        val format = spec.providerFormat ?: preferred(caps, spec.alpha)
        return format.takeUnless { it == TextureFormat.RGBA8 && side > MAX_RAW_SIDE }
    }

    private fun preferred(
        caps: TextureCaps,
        alpha: Boolean,
    ): TextureFormat =
        when {
            caps.astc -> TextureFormat.ASTC_4X4
            caps.etc2 && alpha -> TextureFormat.ETC2_RGBA
            caps.etc2 -> TextureFormat.ETC2_RGB
            else -> TextureFormat.RGBA8
        }

    private fun mipBytes(
        spec: TextureSpec,
        format: TextureFormat,
    ): Long {
        var bytes = NO_ALLOCATION
        var width = spec.width
        var height = spec.height
        repeat(spec.levels) {
            val x = (width + format.side - TEXEL) / format.side
            val y = (height + format.side - TEXEL) / format.side
            bytes += x.toLong() * y * format.blockBytes
            width = maxOf(TEXEL, width / MIP_DIVISOR)
            height = maxOf(TEXEL, height / MIP_DIVISOR)
        }
        return bytes
    }
}
