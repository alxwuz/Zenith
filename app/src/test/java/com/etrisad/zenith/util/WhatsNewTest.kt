package com.etrisad.zenith.util

import org.junit.Assert.assertEquals
import org.junit.Test

class WhatsNewTest {
    @Test fun dropsInstallAdmonition() = assertEquals(
        "Intro.\n\n## Fixes\n- one",
        WhatsNew.stripInstallNotes("Intro.\n\n> [!IMPORTANT]\n> Install over 1.6.\n\n## Fixes\n- one\n")
    )
}
