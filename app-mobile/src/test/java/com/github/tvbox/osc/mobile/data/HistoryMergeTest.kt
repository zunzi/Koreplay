package com.github.tvbox.osc.mobile.data

import com.github.tvbox.osc.bean.VodInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryMergeTest {

    private fun item(
        api: String,
        name: String,
        source: String,
        time: Long,
        year: Int = 0,
        id: String = "1",
    ): HistoryItem {
        val info = VodInfo().apply {
            this.name = name
            this.id = id
            this.sourceKey = source
            this.year = year
            this.playPosition = time
            this.totalDuration = 3_600_000L
        }
        return HistoryItem(api, info, time, source)
    }

    @Test
    fun sameSourceMergeKeepsLatestWithinApi() {
        val items = listOf(
            item("A", "某剧 第1季", "src1", 300L),
            item("A", "某剧 第1季 1080P", "src2", 500L),
            item("A", "某剧 第1季", "src3", 100L),
            item("B", "某剧 第1季", "src1", 900L),
        )
        val result = mergeHistoryRecords(items, "A", sameSourceMerge = true, crossApiMerge = false)
        assertEquals(1, result.size)
        assertEquals(500L, result.first().updateTime)
        assertEquals("src2", result.first().vodInfo.sourceKey)
    }

    @Test
    fun bothEnabledMergeGloballyAndKeepLatest() {
        val items = listOf(
            item("A", "某剧", "src1", 300L),
            item("B", "某剧 1080P", "src2", 900L),
            item("A", "另一部", "src1", 200L),
        )
        val result = mergeHistoryRecords(items, "A", sameSourceMerge = true, crossApiMerge = true)
        assertEquals(2, result.size)
        assertEquals(900L, result.first().updateTime)
        assertEquals("B", result.first().historyApi)
    }

    @Test
    fun crossApiOnlyShowsOtherApiRecordsWithoutFolding() {
        val items = listOf(
            item("A", "某剧", "src1", 300L),
            item("A", "某剧", "src2", 200L),
            item("B", "某剧", "src1", 900L),
        )
        val result = mergeHistoryRecords(items, "A", sameSourceMerge = false, crossApiMerge = true)
        assertEquals(3, result.size)
    }

    @Test
    fun bothDisabledShowsOnlyCurrentApi() {
        val items = listOf(
            item("A", "某剧", "src1", 300L),
            item("A", "某剧", "src2", 200L),
            item("B", "某剧", "src1", 900L),
        )
        val result = mergeHistoryRecords(items, "A", sameSourceMerge = false, crossApiMerge = false)
        assertEquals(2, result.size)
        assertEquals("A", result.first().historyApi)
    }

    @Test
    fun sameTitleDifferentYearOrSeasonNotMerged() {
        val items = listOf(
            item("A", "同名剧 (2026)", "src1", 300L),
            item("A", "同名剧 (1990)", "src2", 500L),
            item("A", "同名剧 第二季", "src3", 400L),
        )
        val result = mergeHistoryRecords(items, "A", sameSourceMerge = true, crossApiMerge = false)
        assertEquals(3, result.size)
    }
}
