package com.kkabi.korealivetv.data

import org.json.JSONException
import java.io.IOException
import java.io.Reader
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

    /** 응답이 상한([ChannelRepository.MAX_RESPONSE_CHARS])보다 커서 읽지 않았다. */
    TOO_LARGE,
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
        RemoteFailureKind.TOO_LARGE -> "받은 목록이 너무 큼" + (detail?.let { " ($it)" } ?: "")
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
 * 응답이 읽기 상한을 넘었다.
 *
 * 채널 목록 한 장은 4KB 남짓이다. 상한을 두지 않으면 잘못된 주소·거대 응답 하나로
 * 앱이 메모리를 통째로 잡아 터질 수 있어, 상한을 넘으면 읽기를 멈추고 폴백한다(2단계 검수 비차단 메모).
 */
class ResponseTooLargeException(val limit: Int) : IOException("응답이 너무 큽니다 (${limit}자 초과)")

/**
 * `HttpURLConnection`으로 JSON을 받는다.
 *
 * - 연결·읽기 타임아웃은 기본 3초([ChannelRepository.REMOTE_TIMEOUT_MS]). 방송사 목록이 커도 JSON 한 장이라 충분하다.
 * - 응답 크기는 [ChannelRepository.MAX_RESPONSE_CHARS]자까지만 읽는다(넘으면 [ResponseTooLargeException]).
 * - 리다이렉트는 따라간다(raw.githubusercontent.com → CDN).
 * - 반드시 백그라운드 스레드에서 호출한다(메인 스레드 네트워크 금지).
 */
class UrlConnectionTextFetcher(
    val connectTimeoutMs: Int = ChannelRepository.REMOTE_TIMEOUT_MS,
    val readTimeoutMs: Int = ChannelRepository.REMOTE_TIMEOUT_MS,
    private val userAgent: String = USER_AGENT,
    val maxResponseChars: Int = ChannelRepository.MAX_RESPONSE_CHARS,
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
            // readText()로 통째로 읽지 않고 상한까지만 읽는다.
            connection.inputStream.bufferedReader(Charsets.UTF_8)
                .use { readLimited(it, maxResponseChars) }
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

        /**
         * [limit]자를 넘지 않게 읽는다. 넘으면 [ResponseTooLargeException].
         *
         * 상한을 넘는 순간 바로 멈추므로 거대 응답이 와도 메모리를 계속 잡지 않는다.
         */
        @Throws(IOException::class)
        fun readLimited(reader: Reader, limit: Int): String {
            val out = StringBuilder(minOf(limit, 8 * 1024))
            val buffer = CharArray(8 * 1024)
            while (true) {
                val read = reader.read(buffer)
                if (read < 0) break
                if (out.length + read > limit) throw ResponseTooLargeException(limit)
                out.append(buffer, 0, read)
            }
            return out.toString()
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
        } catch (error: ResponseTooLargeException) {
            failure = RemoteFailure(RemoteFailureKind.TOO_LARGE, "${error.limit}자 초과")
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

        /**
         * 원격 응답 읽기 상한(자). 지금 목록은 4KB 남짓이라 256K자면 넉넉하다.
         * 이보다 큰 응답은 비정상으로 보고 읽기를 멈춘 뒤 내장 사본으로 폴백한다.
         */
        const val MAX_RESPONSE_CHARS = 256 * 1024
    }
}
