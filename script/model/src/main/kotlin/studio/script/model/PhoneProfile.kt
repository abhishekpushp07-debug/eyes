@file:UseSerializers(AssetIdSerializer::class, AppIdSerializer::class, SeasonIdSerializer::class)

package studio.script.model

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.FlagExpr
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.ValidationScope
import studio.kernel.validate
import studio.script.model.story.Shows

/** Colour roles that a title can override, independent of the UI implementation. */
public val phoneColorRoles: Set<String> = PhoneColors.defaults(dark = true).keys

@Serializable
@OptIn(ExperimentalSerializationApi::class, ExperimentalVersionOverloading::class)
public data class StatusIndicator(
    @Shows("image") val icon: AssetId,
    val label: String,
    val condition: String = "always",
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @IntroducedAt("1.1")
    val afterDialog: DialogChoice? = null,
) {
    init {
        require(label.isNotBlank())
        require(condition == "always" || FlagExpr.parse(condition).getOrNull() != null)
        require(afterDialog == null || condition == "always")
    }

    @Serializable
    public data class DialogChoice(
        val season: SeasonId,
        val episode: Int,
        val prompt: String,
        val option: String,
    ) {
        init {
            require(episode >= FIRST_EPISODE && prompt.isNotBlank() && option.isNotBlank())
        }
    }

    public companion object {
        public val microphone: AssetId = AssetId("status-microphone")
    }
}

/** Token values retain their colour or decimal spelling until the design system resolves them. */
@Serializable
@OptIn(ExperimentalVersionOverloading::class, ExperimentalSerializationApi::class)
@ConsistentCopyVisibility
// Keep the serialized fields flat so writers can edit this table directly.
@Suppress("LongParameterList")
public data class PhoneProfile private constructor(
    val owner: String = "",
    @Shows("image") val wallpaper: AssetId? = null,
    @Shows("image") val lockWallpaper: AssetId? = null,
    val dark: Boolean = true,
    @Serializable(with = FrozenMapSerializer::class)
    val tokens: Map<String, String> = emptyMap(),
    val carrier: String = "",
    val battery: Int = FULL_CHARGE,
    @Serializable(with = FrozenListSerializer::class)
    val grid: List<AppId> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    val dock: List<AppId> = emptyList(),
    @Shows("document") val soundSet: AssetId? = null,
    @Shows("document") val hapticSet: AssetId? = null,
    @Serializable(with = FrozenListSerializer::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val indicators: List<StatusIndicator> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val widgets: List<LockWidgetDef> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val gestureCoach: Boolean = true,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val evidenceDockLeft: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val onlineLingerMs: Long = ONLINE_LINGER_MS,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val ghostKeyboardEnabled: Boolean = true,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val ghostKeyboardLabel: String = SPACE_LABEL,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val case: String = "",
) {
    init {
        require(widgets.size <= MAX_LOCK_WIDGETS)
    }

    public constructor(
        owner: String = "",
        wallpaper: AssetId? = null,
        lockWallpaper: AssetId? = null,
        dark: Boolean = true,
        tokens: Map<String, String> = emptyMap(),
        carrier: String = "",
        battery: Int = FULL_CHARGE,
        grid: Collection<AppId> = emptyList(),
        dock: Collection<AppId> = emptyList(),
        soundSet: AssetId? = null,
        hapticSet: AssetId? = null,
        @IntroducedAt("1.1")
        indicators: Collection<StatusIndicator> = emptyList(),
        @IntroducedAt("1.2")
        widgets: Collection<LockWidgetDef> = emptyList(),
        @IntroducedAt("1.3")
        gestureCoach: Boolean = true,
        @IntroducedAt("1.4")
        evidenceDockLeft: Boolean = false,
        @IntroducedAt("1.5")
        onlineLingerMs: Long = ONLINE_LINGER_MS,
        @IntroducedAt("1.6")
        ghostKeyboardEnabled: Boolean = true,
        @IntroducedAt("1.6")
        ghostKeyboardLabel: String = SPACE_LABEL,
        @IntroducedAt("1.7")
        case: String = "",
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
        indicators.frozenList(),
        widgets.frozenList(),
        gestureCoach,
        evidenceDockLeft,
        onlineLingerMs,
        ghostKeyboardEnabled,
        ghostKeyboardLabel,
        case,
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
    check(profile.onlineLingerMs >= NO_LINGER_MS, ProblemCode.SEMANTIC_PACING_RANGE, fieldRef("phone.onlineLingerMs")) {
        "Online linger must be nonnegative"
    }
    profile.tokens.keys.forEach { token ->
        warn(token in knownTokens, ProblemCode.SEMANTIC_TOKEN_UNKNOWN, fieldRef("phone.tokens.$token")) {
            "Unknown phone token '$token'"
        }
    }
    check(
        profile.ghostKeyboardLabel.isNotBlank() && profile.ghostKeyboardLabel.lineSequence().singleOrNull() != null,
        ProblemCode.PARSE_VALUE_INVALID,
        fieldRef("phone.ghostKeyboardLabel"),
    ) {
        "Keyboard label must be a nonblank single line"
    }
    checkPhoneContrast(profile, knownTokens)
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

private const val FIRST_EPISODE = 1
private const val FULL_CHARGE = 100
private const val EMPTY_CHARGE = 0
private const val ONLINE_LINGER_MS = 25_000L
private const val NO_LINGER_MS = 0L

private const val SPACE_LABEL = "Space"
private const val MAX_LOCK_WIDGETS = 2
