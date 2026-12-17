package com.kkabi.korealivetv.data

import org.json.JSONException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

/** 채널 목록을 어디서 읽었는지. 목록 화면에 "원격 최신" / "내장 사본"으로 표시한다. */
enum class CatalogSource {
    /** 원격 `channels.json`(저장소 `main`)을 받아 파싱했다. */
    REMOTE,

    /** 원격을 받지 못해 앱에 내장한 `assets/channels.json` 사본을 썼다. */
    BUNDLED,
}

/** 원격 목록을 쓰지 못한 이유. 화면 안내 문구·테스트에 쓴다. */
enum class RemoteFailureKind {
    TIMEOUT,
    HTTP_ERROR,
    INVALID_JSON,
    EMPTY,
    NETWORK,
}

data class RemoteFailure(
    val kind: RemoteFailureKind,
    val detail: String? = null,
) {
    /** 화면에 덧붙일 짧은 사유. */
    fun describe(): String = when (kind) {
        RemoteFailureKind.TIMEOUT -> "응답 시간 초과"
        RemoteFailureKind.HTTP_ERROR -> "서버 응답 오류" + (detail?.let { " (HTTP $it)" } ?: "")
        RemoteFailureKind.INVALID_JSON -> "목록 형식 오류"
        RemoteFailureKind.EMPTY -> "받은 목록이 비어 있음"
        RemoteFailureKind.NETWORK -> "연결 실패" + (detail?.let { " ($it)" } ?: "")
    }
}

/** 한 번 읽은 결과. [source]가 [CatalogSource.BUNDLED]면 [remoteFailure]에 사유가 들어 있다. */
data class CatalogLoad(
    val catalog: Catalog,
    val source: CatalogSource,
    val remoteFailure: RemoteFailure? = null,
)

/** JSON 문자열을 가져오는 최소 인터페이스. 테스트에서 가짜 구현을 넣는다. */
interface TextFetcher {
    /** 실패하면 [IOException] 계열을 던진다. */
    @Throws(IOException::class)
    fun fetch(url: String): String
}

/** 2xx가 아닌 응답. */
class HttpStatusException(val code: Int) : IOException("HTTP $code")

/**
 * `HttpURLConnection`으로 JSON을 받는다.
 *
 * - 연결·읽기 타임아웃은 기본 3초([ChannelRepository.REMOTE_TIMEOUT_MS]). 방송사 목록이 커도 JSON 한 장이라 충분하다.
 * - 리다이렉트는 따라간다(raw.githubusercontent.com → CDN).
 * - 반드시 백그라운드 스레드에서 호출한다(메인 스레드 네트워크 금지).
 */
class UrlConnectionTextFetcher(
    val connectTimeoutMs: Int = ChannelRepository.REMOTE_TIMEOUT_MS,
    val readTimeoutMs: Int = ChannelRepository.REMOTE_TIMEOUT_MS,
    private val userAgent: String = USER_AGENT,
) : TextFetcher {

    override fun fetch(url: String): String {
        val connection = URL(url).openConnection() as? HttpURLConnection
            ?: throw IOException("HTTP 연결이 아닙니다: $url")
        return try {
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.instanceFollowRedirects = true
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", userAgent)
            ensureSuccess(connection.responseCode)
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            runCatching { connection.disconnect() }
        }
    }

    companion object {
        /** 저장소가 UA를 막지 않도록 앱 이름만 남긴다. */
        const val USER_AGENT = "KoreaLiveTv-Android"

        /** 2xx만 성공으로 본다(3xx는 리다이렉트 추적 후 최종 코드). */
        fun ensureSuccess(code: Int) {
            if (code !in 200..299) throw HttpStatusException(code)
        }
    }
}

/** 목록을 한 번 읽는 동작. 화면(ViewModel)이 이 인터페이스에만 의존해 테스트에서 갈아끼울 수 있다. */
interface CatalogLoader {
    /** 블로킹 IO. 반드시 백그라운드 스레드에서 부른다. */
    fun load(): CatalogLoad
}

/**
 * 채널 목록 로더.
 *
 * 1. 원격 `channels.json`([remoteUrl])을 3초 타임아웃으로 받아 파싱한다.
 * 2. 실패(타임아웃·HTTP 오류·JSON 깨짐·빈 목록)하면 내장 사본([bundledLoader])으로 폴백한다.
 * 3. 내장 사본까지 비어 있으면 예외를 던진다(그때만 화면에 오류를 띄운다).
 *
 * [load]는 네트워크·파일 IO를 하므로 **호출하는 쪽이 백그라운드 스레드에서 실행**해야 한다
 * ([com.kkabi.korealivetv.ui.ChannelListViewModel]이 그렇게 한다).
 */
class ChannelRepository(
    private val bundledLoader: () -> String,
    private val remoteFetcher: TextFetcher = UrlConnectionTextFetcher(),
    private val remoteUrl: String = ChannelCatalog.REMOTE_URL,
) : CatalogLoader {

    override fun load(): CatalogLoad {
        var failure: RemoteFailure? = null

        val remoteText: String? = try {
            remoteFetcher.fetch(remoteUrl)
        } catch (error: SocketTimeoutException) {
            failure = RemoteFailure(RemoteFailureKind.TIMEOUT, error.message)
            null
        } catch (error: HttpStatusException) {
            failure = RemoteFailure(RemoteFailureKind.HTTP_ERROR, error.code.toString())
            null
        } catch (error: IOException) {
            failure = RemoteFailure(RemoteFailureKind.NETWORK, error.message)
            null
        } catch (error: RuntimeException) {
            // 잘못된 URL 등 예상 밖 실패도 폴백으로 흡수한다(앱은 목록을 보여 줘야 한다).
            failure = RemoteFailure(RemoteFailureKind.NETWORK, error.message)
            null
        }

        if (remoteText != null) {
            try {
                val remote = ChannelCatalog.parse(remoteText)
                if (remote.channels.isNotEmpty()) {
                    return CatalogLoad(remote, CatalogSource.REMOTE)
                }
                failure = RemoteFailure(RemoteFailureKind.EMPTY)
            } catch (error: JSONException) {
                failure = RemoteFailure(RemoteFailureKind.INVALID_JSON, error.message)
            }
        }

        val bundled = ChannelCatalog.parse(bundledLoader())
        check(bundled.channels.isNotEmpty()) { "내장 채널 목록이 비어 있습니다 (assets/channels.json)" }
        return CatalogLoad(bundled, CatalogSource.BUNDLED, failure)
    }

    companion object {
        /** 원격 목록 연결·읽기 타임아웃(ms). */
        const val REMOTE_TIMEOUT_MS = 3_000
    }
}
