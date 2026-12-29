package consumer

import org.junit.Assert.assertEquals
import org.junit.Test
import studio.engine.session.EpisodeHandover
import studio.engine.syntheticHandovers

private fun describe(value: EpisodeHandover): String = when (value) {
    is EpisodeHandover.Available -> with(value.key) { "${title.value}/${season.value}/$episode" }
    EpisodeHandover.SeasonComplete -> "end"
    is EpisodeHandover.PackMissing -> with(value.key) { "absent ${title.value}/${season.value}/$episode" }
    EpisodeHandover.EngineTooOld -> "upgrade"
}

class HandoverConsumerTest {
    @Test fun everyOutcomeIsExhaustiveAcrossTheModuleBoundary() {
        val expected = listOf("sample/trial/2", "absent sample/trial/2", "upgrade", "end")
        assertEquals(expected, syntheticHandovers().map(::describe))
    }
}
