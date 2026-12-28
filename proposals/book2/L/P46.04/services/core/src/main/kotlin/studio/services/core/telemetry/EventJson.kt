package studio.services.core.telemetry

import studio.script.model.Skill

object EventJson {
    init { require(TitleId.entries.all { it.name.matches(Regex("[A-Za-z0-9_]{1,48}")) }) }
    fun encode(event: Event): String = with(event) {
        val common = """"title":"${title.name}","episode":$episode"""
        val body = when (this) {
            is EpisodeBegan -> """"kind":"began""""
            is EpisodeEnded -> """"kind":"ended","lengthBucket":$lengthBucket"""
            is QuestionAnswered -> """"kind":"answered","ordinal":$ordinal,"skill":"${skill.name}",""" +
                """"missBucket":$missBucket,"hintSteps":$hintSteps,"usedOptions":$usedOptions,"timeBucket":$timeBucket"""
            is DecisionMade -> """"kind":"decision","ordinal":$ordinal,"option":$option"""
            is ComfortOn -> """"kind":"comfort","setting":"${setting.name}""""
        }
        "{$common,$body}"
    }

    // Only read the canonical, flat format written above. Reject duplicate, extra and noncanonical fields.
    fun decode(json: String): Event? {
        if (json.length !in 2..256) return null
        return try {
            val fields = json.drop(1).dropLast(1).split(',').associate {
                it.substringBefore(':').trim('"') to it.substringAfter(':').trim('"')
            }
            fun field(key: String) = requireNotNull(fields[key])
            fun number(key: String) = field(key).toInt()
            val title = TitleId.valueOf(field("title"))
            val episode = number("episode")
            val event = when (field("kind")) {
                "began" -> EpisodeBegan(title, episode)
                "ended" -> EpisodeEnded(title, episode, number("lengthBucket"))
                "answered" -> QuestionAnswered(
                    title, episode, number("ordinal"), Skill.valueOf(field("skill")),
                    number("missBucket"), number("hintSteps"), field("usedOptions").toBooleanStrict(),
                    number("timeBucket")
                )
                "decision" -> DecisionMade(title, episode, number("ordinal"), number("option"))
                "comfort" -> ComfortOn(title, episode, Comfort.valueOf(field("setting")))
                else -> return null
            }
            event.takeIf { encode(it) == json }
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
