package com.yunxi.tv.util

import com.yunxi.tv.model.ChannelItem
import com.yunxi.tv.model.ChannelKind

/**
 * One source per line as "频道名 链接", preserving the order in the section.
 * Passing null copies both live and web items.
 */
fun sectionCopyLines(items: List<ChannelItem>, kind: ChannelKind? = null): List<String> =
    items.asSequence()
        .filter { kind == null || it.kind == kind }
        .mapNotNull { item ->
            val url = item.url.trim()
            if (url.isEmpty()) return@mapNotNull null
            val name = item.name.trim()
            if (name.isEmpty()) url else "$name $url"
        }
        .toList()
