package com.kkabi.korealivetv.player

/**
 * HLS 재생 시작을 감시하고, WebView 폴백이 필요한 순간을 판단한다.
 *
 * 규칙 (AI/CURRENT_TASK.md 1단계 Scope):
 * - `onPlayerError` → 폴백 (재생 시작 전이든, 재생 중 끊겼든 한 번)
 * - 10초 안에 `STATE_READY` 미도달 → 폴백
 * - 이미 폴백했으면 다시 폴백하지 않는다(토스트·WebView가 두 번 뜨지 않게)
 *
 * Android 클래스에 기대지 않는 순수 상태 기계라서 단위 테스트로 검증한다.
 */
class FallbackGuard(val timeoutMs: Long = DEFAULT_TIMEOUT_MS) {

    enum class Action { NONE, FALLBACK }

    private var ready = false
    private var fellBack = false

    /** `Player.STATE_READY` 도달. 이후의 타임아웃은 폴백하지 않는다. */
    fun onReady() {
        ready = true
    }

    /** `onPlayerError` 수신. */
    fun onError(): Action {
        if (fellBack) return Action.NONE
        fellBack = true
        return Action.FALLBACK
    }

    /** 10초 감시 타이머 만료. */
    fun onTimeout(): Action {
        if (fellBack || ready) return Action.NONE
        fellBack = true
        return Action.FALLBACK
    }

    val isReady: Boolean get() = ready
    val hasFallenBack: Boolean get() = fellBack

    companion object {
        const val DEFAULT_TIMEOUT_MS = 10_000L
    }
}
