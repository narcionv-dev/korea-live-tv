package com.kkabi.korealivetv.data

/** 목록의 분류 한 묶음. */
data class ChannelCategory(
    val name: String,
    val channels: List<Channel>,
)

/** 채널 목록을 `category`로 묶는다. */
object ChannelGrouping {

    /**
     * JSON에 나온 순서를 그대로 지켜 분류를 묶는다.
     * (분류 순서 = 그 분류의 첫 채널이 나온 순서. 같은 분류는 원래 순서 유지)
     */
    fun byCategory(channels: List<Channel>): List<ChannelCategory> {
        val buckets = LinkedHashMap<String, MutableList<Channel>>()
        for (channel in channels) {
            val key = channel.category.ifBlank { "기타" }
            buckets.getOrPut(key) { mutableListOf() }.add(channel)
        }
        return buckets.map { (name, items) -> ChannelCategory(name, items.toList()) }
    }
}
