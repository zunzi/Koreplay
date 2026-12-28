package com.github.tvbox.osc.mobile.data

import androidx.compose.runtime.mutableStateOf
import com.orhanobut.hawk.Hawk

/**
 * 「历史记录合并」两个开关，走 Hawk 持久化。
 * 合并只影响列表的折叠显示，不删除数据库中任何播放记录，关掉即可还原。
 */
object HistoryMergePrefs {

    private const val KEY_SAME_SOURCE = "mobile_history_merge_same_source"
    private const val KEY_CROSS_API = "mobile_history_merge_cross_api"

    private val sameSourceState = mutableStateOf(Hawk.get(KEY_SAME_SOURCE, true))
    private val crossApiState = mutableStateOf(Hawk.get(KEY_CROSS_API, true))

    /** 同片不同源合并：同一接口内同一部片只显示一条，取最近进度 */
    var sameSourceMerge: Boolean
        get() = sameSourceState.value
        set(value) {
            sameSourceState.value = value
            Hawk.put(KEY_SAME_SOURCE, value)
        }

    /** 换接口历史合并：换接口后仍显示其他接口的历史，点开可切回原接口续播 */
    var crossApiMerge: Boolean
        get() = crossApiState.value
        set(value) {
            crossApiState.value = value
            Hawk.put(KEY_CROSS_API, value)
        }
}
