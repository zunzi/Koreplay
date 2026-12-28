package com.github.tvbox.osc.mobile.data

import com.github.tvbox.osc.mobile.ui.tmdb.normalizedWorkTitle
import com.github.tvbox.osc.mobile.ui.tmdb.seasonOf
import com.github.tvbox.osc.mobile.ui.tmdb.workYear

private val TITLE_YEAR = Regex("\\b(19|20)\\d{2}\\b")

/**
 * 历史记录显示侧折叠：只决定哪些记录出现在列表里，不删库、不改记录。
 *
 * - [crossApiMerge] 关：只保留当前接口的历史（原始行为）
 * - [sameSourceMerge] 关：不做折叠，逐条显示
 * - 只开 [sameSourceMerge]：同一接口内同一部片（不同站源）只留最近一条
 * - 两个都开：全局同一部片只留最近一条
 *
 * 每组保留 updateTime 最近的一条（最近进度），结果按时间倒序。
 * 作品身份按「规范化片名 + 季号 + 已知年份」比对，避免同名不同年份或不同季误合并。
 */
internal fun mergeHistoryRecords(
    items: List<HistoryItem>,
    currentApi: String,
    sameSourceMerge: Boolean,
    crossApiMerge: Boolean,
): List<HistoryItem> {
    val ordered = items.sortedByDescending { it.updateTime }
    val scoped = if (crossApiMerge) ordered else ordered.filter { it.historyApi == currentApi }
    if (!sameSourceMerge || scoped.size < 2) return scoped
    val scopeOf: (HistoryItem) -> String = if (crossApiMerge) { { "" } } else { { it.historyApi } }
    val kept = ArrayList<HistoryItem>(scoped.size)
    for (item in scoped) {
        val scope = scopeOf(item)
        val duplicate = kept.any { scopeOf(it) == scope && sameHistoryWork(it, item) }
        if (!duplicate) kept.add(item)
    }
    return kept
}

/** 判断两条历史是否属于同一部作品（跨站源片名可能有画质/季号/标点差异） */
internal fun sameHistoryWork(a: HistoryItem, b: HistoryItem): Boolean {
    val nameA = a.vodInfo.name.orEmpty()
    val nameB = b.vodInfo.name.orEmpty()
    val titleA = normalizedWorkTitle(TITLE_YEAR.replace(nameA, " "))
    val titleB = normalizedWorkTitle(TITLE_YEAR.replace(nameB, " "))
    if (titleA.isEmpty() || titleA != titleB) return false
    if (seasonOf(nameA) != seasonOf(nameB)) return false
    val yearA = workYear(nameA, a.vodInfo.year)
    val yearB = workYear(nameB, b.vodInfo.year)
    return yearA <= 0 || yearB <= 0 || yearA == yearB
}
