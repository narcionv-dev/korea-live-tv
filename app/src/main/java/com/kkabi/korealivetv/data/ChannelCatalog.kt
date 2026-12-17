package com.kkabi.korealivetv.data

import org.json.JSONArray
import org.json.JSONObject

/** `channels.json` 전체. */
data class Catalog(
    val version: Int,
    val updatedAt: String?,
    val channels: List<Channel>,
) {
    val isEmpty: Boolean get() = channels.isEmpty()
}

/**
 * `channels.json` 파싱만 담당한다(순수 함수).
 *
 * 파일·네트워크 읽기는 [ChannelRepository]가 맡고, 이 객체는 문자열 → [Catalog] 변환만 한다.
 * 파싱은 IO가 아니지만 목록이 커질 수 있어 호출부(ViewModel)가 백그라운드에서 부른다.
 */
object ChannelCatalog {

    const val ASSET_FILE = "channels.json"

    /** 앱이 읽는 원격 주소(저장소 `main`의 채널 원본). */
    const val REMOTE_URL =
        "https://raw.githubusercontent.com/narcionv-dev/korea-live-tv/main/channels/channels.json"

    /**
     * JSON 문자열을 [Catalog]로 바꾼다.
     *
     * - `id`나 `streamUrl`이 비었거나 `mode`를 알아볼 수 없으면 그 항목만 건너뛴다(전체를 실패시키지 않는다).
     * - 필수 필드가 빠진 항목도 같은 방식으로 건너뛴다. 채널을 지우지는 않는다(AI/MASTER.md §5-4).
     */
    fun parse(json: String): Catalog {
        val root = JSONObject(json)
        val array: JSONArray = root.optJSONArray("channels") ?: JSONArray()
        val channels = ArrayList<Channel>(array.length())

        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val channel = parseChannel(item) ?: continue
            channels.add(channel)
        }

        return Catalog(
            version = root.optInt("version", 0),
            updatedAt = root.optString("updated_at").takeIf { it.isNotBlank() },
            channels = channels,
        )
    }

    private fun parseChannel(item: JSONObject): Channel? {
        val id = item.optString("id").trim()
        val streamUrl = item.optString("streamUrl").trim()
        val mode = ChannelMode.from(item.optString("mode")) ?: return null
        if (id.isEmpty() || streamUrl.isEmpty()) return null

        return Channel(
            id = id,
            name = item.optString("name").trim().ifEmpty { id },
            category = item.optString("category").trim().ifEmpty { "기타" },
            mode = mode,
            streamUrl = streamUrl,
            fallbackUrl = item.optString("fallbackUrl").trim().takeIf { it.isNotEmpty() },
            fallbackMode = ChannelMode.from(item.optString("fallbackMode")),
            requiresLoginHint = item.optBoolean("requiresLoginHint", false),
            status = ChannelStatus.from(item.optString("status")),
            lastChecked = item.optString("last_checked").takeIf { it.isNotBlank() },
            note = item.optString("note").takeIf { it.isNotBlank() },
        )
    }
}
