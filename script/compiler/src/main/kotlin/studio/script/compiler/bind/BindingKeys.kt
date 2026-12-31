package studio.script.compiler.bind

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import studio.script.model.ir.RealtimeSpan

/** The blocks of Book 1. Newer tables are described by their own type, see [StoryTables]. */
internal val bindingKeys: Map<String, Set<String>> =
    mapOf(
        "choice" to
            setOf(
                "at",
                "nth",
                "present",
                "resolve",
                "route",
                "weight",
                "hints",
                "until",
                "tool",
                "missLimit",
                "missLine",
                "missCost",
                "optionPolicy",
                "optionDelayMs",
                "deadline",
                "seconds",
                "ring",
                "from",
                "option",
                "thread",
                "draft",
                "compare",
                "artifact",
                "form",
                "earlier",
                "later",
                "tapOn",
                "reference",
                "kinds",
                "claim",
                "asked",
            ),
        "choice.claim" to setOf("id", "from"),
        "choice.option" to setOf("at", "say", "targets", "onTimeout", "glyph", "call", "role"),
        "call" to setOf("at", "still", "alt", "kept", "piece"),
        "call.piece" to setOf("at", "clip", "loop"),
        "model" to
            setOf(
                "pin",
                "asset",
                "alt",
                "rig",
                "yaw",
                "pitch",
                "distance",
                "nearest",
                "farthest",
                "bottom",
                "top",
                "idleTurn",
                "hotspots",
                "stills",
            ),
        "model.hotspots" to setOf("node", "region", "radiusMm", "altLabel"),
        "model.stills" to setOf("asset", "alt", "regions"),
        "model.stills.regions" to setOf("id", "shape", "coords", "altLabel"),
        "pin" to setOf("id", "grant", "source", "card", "model", "alt"),
        "art" to setOf("at", "assets", "depth", "aspect", "alt", "taken", "sent", "device", "regions"),
        "art.regions" to setOf("id", "shape", "coords", "altLabel", "cut"),
        "stage" to
            setOf("at", "hold", "pause", "typing", "cue", "tension", "ambient", "lockKeeps", "forwardedCount") +
            "hand" + RealtimeSpan.FIELD,
        "doc" to setOf("id", "template", "pages", "pin"),
        "info" to
            setOf(
                "thread",
                "created",
                "pinned",
                "members",
                "pin",
                "text",
                "createdBy",
                "createdOn",
                "description",
                "visibleFrom",
                "pinnedEntries",
                "pastMembers",
            ),
        "info.members" to setOf("row", "name", "added", "removed"),
        "info.pinnedEntries" to setOf("row", "text", "pin"),
        "info.pastMembers" to setOf("row", "member", "added", "removed"),
        "log" to setOf("id", "kind", "rows", "columns", "form"),
        "log.rows" to setOf("time", "text", "cells"),
        "page" to setOf("index", "bank"),
    )

/** The value type follows the name of the key, whatever block it stands in. */
internal fun validValue(
    key: String,
    raw: JsonElement,
): Boolean =
    when (key) {
        "visibleFrom" -> {
            revealIndex(raw)
        }

        "description" -> {
            raw is JsonPrimitive && raw.isString
        }

        in switches -> {
            boolean(raw)
        }

        "coords" -> {
            raw is JsonArray && raw.all(::number)
        }

        in lists -> {
            raw is JsonArray &&
                raw.all(::text)
        }

        else -> {
            scalar(key, raw)
        }
    }

private val switches = setOf("onTimeout", "lockKeeps", "idleTurn", "kept", "loop", "asked")
private val lists =
    setOf("hints", "targets", "assets", "pages", "pinned", "bank", "compare", "kinds", "columns", "cells")
private val numbers =
    setOf("yaw", "pitch", "distance", "nearest", "farthest", "bottom", "top", "radiusMm", "hold", "pause", "tension")
private val counts = setOf("missLimit", "deadline", "seconds", "ring", "nth", "forwardedCount")

private const val WHOLE = ", a whole number without quotes"
private val ofTheirOwn =
    mapOf(
        "coords" to "coords = [0.1, 0.2, 0.3, 0.4]",
        "optionDelayMs" to "optionDelayMs = 12$WHOLE",
        "missCost" to "missCost = 1$WHOLE",
        "index" to "index = 1$WHOLE",
        "visibleFrom" to "visibleFrom = 1$WHOLE",
        "typing" to "typing = 1.5 or typing = \"none\"",
        "optionPolicy" to "optionPolicy = \"always\" or optionPolicy = \"never\"",
        "say" to "say = true or say = \"...\"",
    )

/** How a value of this key looks, for a writer who has forgotten a bracket or a quote. */
internal fun example(key: String): String =
    ofTheirOwn[key] ?: when (key) {
        in switches -> "$key = true"
        in lists -> "$key = [\"...\"], nothing in it empty"
        in numbers -> "$key = 1.5"
        in counts -> "$key = 12$WHOLE"
        else -> "$key = \"...\", in quotes and not empty"
    }

private fun scalar(
    key: String,
    raw: JsonElement,
): Boolean =
    when (key) {
        "say" -> {
            text(raw) || boolean(raw)
        }

        in numbers -> {
            number(raw)
        }

        "typing" -> {
            number(raw) || raw == JsonPrimitive("none")
        }

        "missCost", "optionPolicy", "optionDelayMs" -> {
            choiceRule(key, raw)
        }

        in counts -> {
            positiveInteger(raw)
        }

        "index" -> {
            integer(raw)
        }

        else -> {
            text(raw)
        }
    }

private fun choiceRule(
    key: String,
    raw: JsonElement,
): Boolean =
    when (key) {
        "optionPolicy" -> raw == JsonPrimitive("always") || raw == JsonPrimitive("never")
        "missCost" -> number(raw) && (raw as JsonPrimitive).intOrNull?.let { it >= ZERO } == true
        else -> positiveInteger(raw)
    }

private fun revealIndex(raw: JsonElement): Boolean =
    raw is JsonPrimitive && !raw.isString && raw.longOrNull?.let { it >= INITIAL_REVEAL } == true

private fun integer(raw: JsonElement) = number(raw) && (raw as JsonPrimitive).intOrNull != null

private fun positiveInteger(raw: JsonElement) = number(raw) && ((raw as JsonPrimitive).intOrNull ?: ZERO) > ZERO

private fun text(value: JsonElement) = value is JsonPrimitive && value.isString && value.content.isNotBlank()

private fun number(value: JsonElement) =
    value is JsonPrimitive && !value.isString && value.doubleOrNull?.isFinite() == true

private fun boolean(value: JsonElement) = value is JsonPrimitive && !value.isString && value.booleanOrNull != null

private const val INITIAL_REVEAL = 0L
private const val ZERO = 0
