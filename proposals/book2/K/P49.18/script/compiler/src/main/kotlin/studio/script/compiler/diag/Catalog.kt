package studio.script.compiler.diag

internal enum class Owner { Writer, Builder }
internal data class Advice(val problem: String, val action: String, val owner: Owner)

internal object Catalog {
    private fun builder(problem: String, action: String) = Advice(problem, action, Owner.Builder)
    private fun writer(problem: String, action: String) = Advice(problem, action, Owner.Writer)

    val entries = sortedMapOf(
        "ASSET_CHECKSUM_MISMATCH" to builder(
            "A clip differs from its recorded source.", "Check the approved export and its recorded header digest."),
        "ASSET_CLIP_DURATION" to builder(
            "The frame count and duration disagree or exceed the limit.", "Trim the clip and export it again."),
        "ASSET_CLIP_HEADER" to builder(
            "The video header is unreadable or too large.", "Export a supported H.264 file and check its header."),
        "ASSET_CLIP_KEYFRAMES" to builder(
            "The clip lacks usable seek points.", "Start with a keyframe and add one at least every half second."),
        "ASSET_CLIP_RATE" to builder(
            "The frame rate is unsupported.", "Export at a constant whole number of frames per second."),
        "ASSET_CLIP_SIZE" to builder(
            "The short side has the wrong size.", "Match the short side to the requested export size."),
        "ASSET_CLIP_SIZES" to builder(
            "The set of clip sizes is wrong.", "Supply exactly the sizes required for this clip type."),
        "ASSET_CLIP_SIZES_DISAGREE" to builder(
            "The exports have different timelines.", "Use the same frame rate and frame count for every size."),
        "ASSET_PROVENANCE_INVALID" to builder(
            "The creator or licence is missing.", "Record both the creator and the licence."),
        "ASSET_PROVENANCE_MISSING" to builder(
            "The clip has no source record.", "Add the approved source record before release."),
        "BIND_CLIP" to builder(
            "The clip reference is incomplete.", "Check the clip identifier and required fields."),
        "BIND_CLIP_REGION" to builder(
            "A region is inconsistent.", "Use unique region names and matching shapes across samples."),
        "BIND_CLIP_REGION_TINY" to builder(
            "A visible region is too small to tap.", "Enlarge it on the small export."),
        "BIND_CLIP_SIZE" to builder(
            "The clip sizes fail validation.", "Check both exports against the required dimensions and timeline."),
        "BIND_CLIP_TIME" to builder(
            "A clip time is invalid.", "Check the duration and place samples in order inside the clip."),
        "BIND_TIME_EDGE" to builder(
            "The answer is on the first or last frame.", "Choose a moment inside the clip."),
        "BIND_TIME_INVISIBLE" to builder(
            "The region is hidden during the answer.", "Check its name and pick a visible interval."),
        "BIND_TIME_NO_STILL" to builder(
            "No still shows the accepted time.", "Move the answer or widen the margin to include a still."),
        "BIND_TIME_OUTSIDE" to builder(
            "An answer time or margin is invalid.", "Use decimal seconds within the clip duration."),
        "BIND_TIME_TOO_SHORT" to builder(
            "The interval or margin is too short.", "Allow one second per interval and half a second per margin."),
        "BIND_TIME_TOUCH" to builder(
            "One answer can match two options.", "Separate their accepted times, including margins."),
        "CLIP_CONSENT_MISSING" to builder(
            "A recognisable person has no consent record.", "Supply the approved reference or replace the clip."),
        "CLIP_GENERATED_INVALID" to builder(
            "The generated clip fails source checks.", "Verify that nobody is real and record the tool and model."),
        "CLIP_SEEN_MISSING" to writer(
            "The clip lacks a visual description.", "Describe what is visible and time it to the clip."),
        "CLIP_TEXT_KEY" to builder(
            "A clip line lacks a unique text key.", "Give every line a distinct nonempty key."),
        "CLIP_WORDS_FORMAT" to writer(
            "A caption row is malformed.", "Check its millisecond timestamp, speaker or sound label and text."),
        "CLIP_WORDS_MISSING" to writer(
            "The clip lacks its transcript.", "Add the spoken lines and sounds with their times."),
        "CLIP_WORDS_ORDER" to writer(
            "Caption times repeat or go backwards.", "Put the rows in order with a later time on each row."),
        "FILM_INVALID" to builder(
            "The opening film entry or asset is invalid.", "Use one title film with unique asset, words and seen keys."),
        "FILM_IS_NOT_EVIDENCE" to builder(
            "A story item depends on the opening film.", "Remove all story references to the film and its tracks."),
        "FILM_TOO_LARGE" to builder(
            "The opening film exceeds its byte budget.", "Export a file of at most 12,000,000 bytes."),
        "FILM_TOO_LONG" to builder(
            "The opening film runs too long.", "Trim the film to at most 120 seconds."),
    )

    fun markdown() = buildString {
        appendLine("# Clip and opening film diagnostics")
        appendLine()
        appendLine("This draft covers ${entries.size} literal codes from P48.07, P48.10, P48.14 and P48.20.")
        appendLine("Forwarded geometry results and computed codes remain outside this list.")
        appendLine()
        appendLine("| Code | What happened | What to do | Who |")
        appendLine("| --- | --- | --- | --- |")
        for ((code, entry) in entries) {
            appendLine("| $code | ${entry.problem} | ${entry.action} | ${entry.owner} |")
        }
    }
}
