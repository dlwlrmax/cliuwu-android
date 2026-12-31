package com.cliuwu.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaActionsTest {
    @Test
    fun shareTextIncludesTitleMetaAndStremioId() {
        assertEquals(
            "The Matrix\nPhim · 1999 · 8.7\nID: tt0133093",
            MediaActions.shareText(
                title = "The Matrix",
                meta = "Phim · 1999 · 8.7",
                id = "tt0133093",
            ),
        )
    }
}
