package studio.app

import org.junit.Assert.assertThrows
import org.junit.Test

/** Synthetic screen walks with the pinned app lexicon. These do not mount the beta application. */
internal class NotInBuildTest {
    @Test fun laterEpisodes() {
        walkEdge(
            SyntheticMenu(), listOf("My game", "Episodes"),
            EdgeView(listOf("Episode 7 is not out yet.", "Episode 8 is not out yet."), listOf("Episode 6")),
        )
        walkEdge(
            SyntheticMenu(french = true), listOf("Mon jeu", "Épisodes"),
            EdgeView(
                listOf("L’épisode 7 n’est pas encore disponible.", "L’épisode 8 n’est pas encore disponible."),
                listOf("Épisode 6"),
            ),
        )
    }

    @Test fun oneChannel() {
        walkEdge(
            SyntheticMenu(), listOf("My game", "Downloads"),
            EdgeView(listOf("Get episodes here."), listOf("Download episode 6")),
        )
    }

    @Test fun storeOnly() {
        walkEdge(
            SyntheticMenu(), listOf("My game", "Purchases"),
            EdgeView(listOf("Your store keeps your purchases."), listOf("Restore purchases")),
        )
    }

    @Test fun reviewedLanguages() {
        walkEdge(
            SyntheticMenu(), listOf("Settings", "Language"),
            EdgeView(listOf("Language"), listOf("English", "Français")),
        )
    }

    @Test fun pictureByName() {
        val path = listOf("Play", "Picture")
        walkEdge(
            SyntheticMenu(permitted = setOf("sketch.1")), path,
            EdgeView(listOf("Sketch"), media = listOf("sketch.1")),
        )
        for (names in listOf(emptySet(), setOf("sketch.10", "voice.1"))) {
            walkEdge(SyntheticMenu(permitted = names), path, EdgeView(listOf("Picture description")))
        }
    }

    @Test fun voiceByName() {
        val path = listOf("Play", "Recording")
        walkEdge(
            SyntheticMenu(permitted = setOf("voice.1")), path,
            EdgeView(listOf("Sample voice"), media = listOf("voice.1")),
        )
        for (names in listOf(emptySet(), setOf("voice.10", "sketch.1"))) {
            walkEdge(SyntheticMenu(permitted = names), path, EdgeView(listOf("Written version")))
        }
    }

    @Test fun flatObject() {
        walkEdge(SyntheticMenu(), listOf("Play", "Examine"), EdgeView(listOf("Front view"), media = listOf("2D")))
    }

    @Test fun localProfile() {
        walkEdge(SyntheticMenu(), listOf("Settings", "Profile"), EdgeView(listOf("Your profile")))
    }

    @Test fun personalAchievements() {
        walkEdge(SyntheticMenu(), listOf("Settings", "Achievements"), EdgeView(listOf("Your achievements")))
    }

    @Test fun privateProgress() {
        walkEdge(SyntheticMenu(), listOf("My game", "Progress"), EdgeView(listOf("Saved on this phone.")))
    }

    @Test fun phoneOnly() {
        walkEdge(
            SyntheticMenu(), listOf("Play", "Examine"),
            EdgeView(listOf("Front view"), media = listOf("2D")), wide = true,
        )
    }

    @Test fun disabledOrUnusableMenusFailBeforeTapping() {
        val menu = SyntheticMenu()
        val home = menu.view()
        for (bad in listOf(
            home.copy(disabled = setOf(0)), home.copy(actions = home.actions + "My game"),
            home.copy(busy = true), home.copy(lines = listOf(" ")),
        )) {
            val blocked = object : EdgeUi by menu {
                override fun view() = bad
                override fun tap(label: String) = error("Tap should be refused")
            }
            assertThrows(AssertionError::class.java) {
                walkEdge(blocked, listOf("My game"), EdgeView(listOf("My game")))
            }
        }
        val leaf = EdgeView(listOf("Get episodes here."), listOf("Download episode 6"))
        val blocked = object : EdgeUi by menu {
            override fun view() = menu.view().let { if (it == leaf) it.copy(disabled = setOf(0)) else it }
        }
        assertThrows(AssertionError::class.java) {
            walkEdge(blocked, listOf("My game", "Downloads"), leaf)
        }
    }

    @Test fun badOrUntranslatedCopyFails() {
        val expected = EdgeView(listOf("Your profile"))
        for (bad in listOf("", " ", "<local>", "{profile}", "debug", "Votre profil")) {
            assertThrows(AssertionError::class.java) {
                walkEdge(SyntheticMenu(edits = mapOf("local" to bad)), listOf("Settings", "Profile"), expected)
            }
        }
    }

    @Test fun changedOrBusyScreenFailsAtBothObservations() {
        val expected = EdgeView(listOf("Your profile"))
        for (bad in listOf(
            expected.copy(busy = true), expected.copy(actions = listOf("Friends")),
            expected.copy(panes = listOf("phone", "desk")), expected.copy(media = listOf("unapproved")),
        )) {
            for (late in listOf(false, true)) {
                val sample = SyntheticMenu()
                val changed = object : EdgeUi by sample {
                    var advanced = false
                    override fun advance(milliseconds: Long) {
                        sample.advance(milliseconds)
                        advanced = true
                    }
                    override fun view() = sample.view().let { if (it == expected && late == advanced) bad else it }
                }
                assertThrows(AssertionError::class.java) {
                    walkEdge(changed, listOf("Settings", "Profile"), expected)
                }
            }
        }
    }
}
