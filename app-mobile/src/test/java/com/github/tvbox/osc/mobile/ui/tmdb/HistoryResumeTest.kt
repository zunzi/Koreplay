package com.github.tvbox.osc.mobile.ui.tmdb

import com.github.tvbox.osc.mobile.data.Episode
import com.github.tvbox.osc.mobile.data.PlaySource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryResumeTest {

    @Test
    fun sameTitleDifferentYearDoesNotMatch() {
        assertFalse(
            sameWorkIdentity(
                currentTitle = "同名剧", currentYear = 2026, currentTmdbId = null,
                candidateTitle = "同名剧", candidateYear = 1990, candidateTmdbId = null,
            )
        )
        assertFalse(
            sameWorkIdentity(
                currentTitle = "同名剧 (2026)", currentYear = 0, currentTmdbId = null,
                candidateTitle = "同名剧 (1990)", candidateYear = 0, candidateTmdbId = null,
            )
        )
    }

    @Test
    fun sameTitleSameYearMatchesRegardlessOfFormatting() {
        assertTrue(
            sameWorkIdentity(
                currentTitle = "同名剧 第二季 1080P", currentYear = 2026, currentTmdbId = null,
                candidateTitle = "同名剧·第2季", candidateYear = 2026, candidateTmdbId = null,
            )
        )
    }

    @Test
    fun sameTitleDifferentSeasonDoesNotMatch() {
        assertFalse(
            sameWorkIdentity(
                currentTitle = "同名剧 第1季", currentYear = 2026, currentTmdbId = null,
                candidateTitle = "同名剧 第2季", candidateYear = 2026, candidateTmdbId = null,
            )
        )
    }

    @Test
    fun tmdbIdentityOverridesWeakFields() {
        assertTrue(
            sameWorkIdentity(
                currentTitle = "译名A", currentYear = 2026, currentTmdbId = 12345,
                candidateTitle = "译名B", candidateYear = 1990, candidateTmdbId = 12345,
            )
        )
        assertFalse(
            sameWorkIdentity(
                currentTitle = "同名剧", currentYear = 2026, currentTmdbId = 12345,
                candidateTitle = "同名剧", candidateYear = 2026, candidateTmdbId = 54321,
            )
        )
    }

    @Test
    fun episodeNameMatchingHandlesDifferentSiteFormats() {
        val sources = listOf(
            PlaySource("线路A", listOf(Episode("第1集", "1"), Episode("第12集", "12"), Episode("第13集", "13"))),
            PlaySource("线路B", listOf(Episode("EP01", "1"), Episode("EP12", "12"))),
        )
        assertEquals(Pair(0, 1), findEpisodeByName(sources, "第12集"))
        assertEquals(Pair(0, 1), findEpisodeByName(sources, "EP12"))
        assertEquals(Pair(0, 2), findEpisodeByName(sources, "第13集"))
        assertNull(findEpisodeByName(sources, "正片"))
    }

    @Test
    fun yearAndSeasonExtraction() {
        assertEquals(2026, workYear("某剧 (2026)", 0))
        assertEquals(1990, workYear("某剧", 1990))
        assertEquals(2, seasonOf("某剧 第二季"))
        assertEquals(12, seasonOf("某剧 Season 12"))
        assertEquals(1, seasonOf("某剧"))
    }
}
