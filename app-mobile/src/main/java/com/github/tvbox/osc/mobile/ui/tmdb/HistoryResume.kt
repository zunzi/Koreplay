package com.github.tvbox.osc.mobile.ui.tmdb

import com.github.tvbox.osc.bean.VodInfo
import com.github.tvbox.osc.mobile.data.PlaySource

/** One explicit history tap. The route keeps it consumed across recomposition and navigation back from a season. */
internal class HistoryResume(val historyApi: String, info: VodInfo) {
    val positionMs = info.playPosition.coerceAtLeast(0L)
    var consumed = false
    val flag = info.playFlag
    val index = info.playIndex
    private val reversed = info.reverseSort
    private val episodeName = info.watchedEpisodeName.orEmpty().ifBlank { info.playNote.orEmpty() }.trim()

    fun target(sources: List<PlaySource>): Pair<Int, Int>? {
        val line = if (flag.isNullOrBlank() && sources.size == 1) 0 else sources.indexOfFirst { it.flag == flag }
        val episodes = sources.getOrNull(line)?.episodes ?: return null
        val originalIndex = if (reversed) episodes.lastIndex - index else index
        if (originalIndex in episodes.indices && (episodeName.isEmpty() || episodes[originalIndex].name.trim() == episodeName)) {
            return line to originalIndex
        }
        // Source order may have changed. Only a unique original episode name identifies the same stream.
        if (episodeName.isEmpty()) return null
        val byName = episodes.indices.singleOrNull { episodes[it].name.trim() == episodeName } ?: return null
        return line to byName
    }
}

private val EPISODE_NUMBER = Regex("(?i)(?:ep|第|e|[-\\.\\s])\\s?(\\d{1,4})")
private val BRACKET_TAG = Regex("\\[.*?\\]|\\(.*?\\)")
private val YEAR_TAG = Regex("\\b(19|20)\\d{2}\\b")
private val FORMAT_TAG = Regex("2160p|1080p|720p|480p|4k|h26[45]|x26[45]|mp4")
private val NON_DIGITS = Regex("\\D+")

/** 与 FongMi Util.getNumber 等价：从集名提取集数，提取不到返回 -1。 */
internal fun episodeNumber(text: String): Int {
    val cleaned = FORMAT_TAG.replace(
        YEAR_TAG.replace(BRACKET_TAG.replace(text, ""), "").lowercase(),
        "",
    )
    EPISODE_NUMBER.find(cleaned)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
    return NON_DIGITS.replace(cleaned, "").toIntOrNull() ?: -1
}

/** 与 FongMi Episode.getScore 等价：0 表示不匹配，100 为完全同名。 */
internal fun episodeScore(name: String, number: Int, candidate: String): Int {
    if (name.isEmpty() || candidate.isEmpty()) return 0
    if (candidate.equals(name, ignoreCase = true)) return 100
    val candidateNumber = episodeNumber(candidate)
    if (number != -1 && candidateNumber == number) return 80
    if (number == -1 && name.length >= 2 && candidate.lowercase().contains(name.lowercase())) return 70
    if (number == -1 && candidate.length >= 2 && name.lowercase().contains(candidate.lowercase())) return 60
    return 0
}

/**
 * 参考 FongMi Flag.findByName + History.findEpisode：按线路顺序，在当前站源的选集中
 * 用历史剧集名打分匹配同名集；返回第一条命中线路的 (sourceIndex, episodeIndex)。
 * 不同站源集名格式可能不同（如 "第12集" / "EP12"），用数字集数兜底。
 */
internal fun findEpisodeByName(sources: List<PlaySource>, episodeName: String): Pair<Int, Int>? {
    val name = episodeName.trim()
    if (name.isEmpty()) return null
    val number = episodeNumber(name)
    for ((sourceIndex, source) in sources.withIndex()) {
        val matched = source.episodes.withIndex()
            .map { (index, episode) -> index to episodeScore(name, number, episode.name.trim()) }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }
            ?: continue
        return sourceIndex to matched.first
    }
    return null
}

private val SEASON_PATTERNS = listOf(
    Regex("""第\s*([0-9一二三四五六七八九十]+)\s*季"""),
    Regex("""(?i)\bseason\s*(\d+)\b"""),
    Regex("""(?i)(?<![a-z0-9])s(\d{1,2})(?:e\d+)?\b"""),
)
private val CN_NUM = mapOf(
    '一' to 1, '二' to 2, '三' to 3, '四' to 4, '五' to 5,
    '六' to 6, '七' to 7, '八' to 8, '九' to 9, '十' to 10,
)

/** 取作品年份：优先站点声明的 year，否则从标题中提取 1900~2100 的四位年份。 */
internal fun workYear(title: String, declared: Int): Int {
    if (declared in 1900..2100) return declared
    return YEAR_TAG.find(title)?.value?.toIntOrNull()?.takeIf { it in 1900..2100 } ?: 0
}

/** 提取季号，默认第 1 季。 */
internal fun seasonOf(title: String): Int {
    for (pattern in SEASON_PATTERNS) {
        val group = pattern.find(title)?.groupValues?.get(1) ?: continue
        group.toIntOrNull()?.let { if (it in 1..99) return it }
        if (group.length == 1) return CN_NUM[group.first()] ?: 1
        val parts = group.split('十')
        if (parts.size == 2 && parts.all { it.length <= 1 }) {
            val tens = parts.first().firstOrNull()?.let { CN_NUM[it] } ?: 1
            val ones = parts.last().firstOrNull()?.let { CN_NUM[it] } ?: 0
            return tens * 10 + ones
        }
    }
    return 1
}

/** 规范化片名：去季号、括号标签与画质后缀，只保留字母数字，统一小写。 */
internal fun normalizedWorkTitle(raw: String): String {
    var s = raw.trim()
    for (pattern in SEASON_PATTERNS) s = pattern.replace(s, " ")
    s = BRACKET_TAG.replace(s, " ")
    s = FORMAT_TAG.replace(s.lowercase(), " ")
    return s.filter { it.isLetterOrDigit() }
}

/**
 * 跨源同一作品身份校验，防止「同名不同年份 / 不同季」的作品误续播。
 * 两边 TMDB ID 均可用时以 TMDB ID 为准；否则要求规范化片名、年份（双方均已知时）与季号一致。
 */
internal fun sameWorkIdentity(
    currentTitle: String,
    currentYear: Int,
    currentTmdbId: Int?,
    candidateTitle: String,
    candidateYear: Int,
    candidateTmdbId: Int?,
): Boolean {
    val current = normalizedWorkTitle(currentTitle)
    val candidate = normalizedWorkTitle(candidateTitle)
    if (current.isEmpty() || candidate.isEmpty()) return false
    if (currentTmdbId != null && currentTmdbId > 0 && candidateTmdbId != null && candidateTmdbId > 0) {
        return currentTmdbId == candidateTmdbId
    }
    val cYear = workYear(currentTitle, currentYear)
    val dYear = workYear(candidateTitle, candidateYear)
    if (cYear > 0 && dYear > 0 && cYear != dYear) return false
    return current == candidate && seasonOf(currentTitle) == seasonOf(candidateTitle)
}
