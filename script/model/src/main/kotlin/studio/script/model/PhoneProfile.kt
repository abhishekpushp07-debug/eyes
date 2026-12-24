@file:UseSerializers(AssetIdSerializer::class, AppIdSerializer::class)

package studio.script.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.ValidationScope
import studio.kernel.validate

/** Colour roles that a title can override, independent of the UI implementation. */
public val phoneColorRoles: Set<String> =
    buildSet {
        addAll(listOf("surface0", "surface1", "surface2", "surface3"))
        addAll(listOf("onSurfaceHigh", "onSurfaceMedium", "onSurfaceLow", "outline"))
        addAll(listOf("accent", "onAccent", "danger", "pill", "link"))
        addAll(listOf("bubbleIn", "bubbleOut", "onBubbleIn", "onBubbleOut"))
        addAll(listOf("proofRight", "proofPartial", "proofWrong", "pin", "paper", "onPaper", "scrim"))
    }

/** Token values retain their colour or decimal spelling until the design system resolves them. */
@Serializable
@ConsistentCopyVisibility
// Keep the serialized fields flat so writers can edit this table directly.
@Suppress("LongParameterList")
public data class PhoneProfile private constructor(
    val owner: String = "",
    val wallpaper: AssetId? = null,
    val lockWallpaper: AssetId? = null,
    val dark: Boolean = false,
    @Serializable(with = FrozenMapSerializer::class)
    val tokens: Map<String, String> = emptyMap(),
    val carrier: String = "",
    val battery: Int = FULL_CHARGE,
    @Serializable(with = FrozenListSerializer::class)
    val grid: List<AppId> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    val dock: List<AppId> = emptyList(),
    val soundSet: AssetId? = null,
    val hapticSet: AssetId? = null,
) {
    public constructor(
        owner: String = "",
        wallpaper: AssetId? = null,
        lockWallpaper: AssetId? = null,
        dark: Boolean = false,
        tokens: Map<String, String> = emptyMap(),
        carrier: String = "",
        battery: Int = FULL_CHARGE,
        grid: Collection<AppId> = emptyList(),
        dock: Collection<AppId> = emptyList(),
        soundSet: AssetId? = null,
        hapticSet: AssetId? = null,
    ) : this(
        owner,
        wallpaper,
        lockWallpaper,
        dark,
        tokens.frozenMap(),
        carrier,
        battery,
        grid.frozenList(),
        dock.frozenList(),
        soundSet,
        hapticSet,
    )

    public fun validate(
        apps: List<AppDef>,
        knownTokens: Set<String> = emptySet(),
    ): Outcome<PhoneProfile> =
        validate {
            checkPhone(this@PhoneProfile, apps, knownTokens)
            this@PhoneProfile
        }
}

internal fun ValidationScope.checkPhone(
    profile: PhoneProfile,
    apps: List<AppDef>,
    knownTokens: Set<String>,
) {
    val ids = apps.mapTo(mutableSetOf()) { it.id }
    checkPlacement("grid", profile.grid, ids)
    checkPlacement("dock", profile.dock, ids)
    check(profile.battery in EMPTY_CHARGE..FULL_CHARGE, ProblemCode.SEMANTIC_BATTERY_RANGE, fieldRef("phone.battery")) {
        "Starting battery must be between 0 and 100 percent"
    }
    profile.tokens.keys.forEach { token ->
        warn(token in knownTokens, ProblemCode.SEMANTIC_TOKEN_UNKNOWN, fieldRef("phone.tokens.$token")) {
            "Unknown phone token '$token'"
        }
    }
}

private fun ValidationScope.checkPlacement(
    area: String,
    entries: List<AppId>,
    installed: Set<AppId>,
) {
    entries.forEachIndexed { index, id ->
        check(id in installed, ProblemCode.SEMANTIC_APP_UNKNOWN, fieldRef("phone.$area[$index]")) {
            "App $id in the $area is missing from the app list"
        }
    }
}

private const val FULL_CHARGE = 100
private const val EMPTY_CHARGE = 0
