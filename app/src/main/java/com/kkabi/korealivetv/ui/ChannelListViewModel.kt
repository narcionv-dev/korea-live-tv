package com.kkabi.korealivetv.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kkabi.korealivetv.data.CatalogLoader
import com.kkabi.korealivetv.data.CatalogSource
import com.kkabi.korealivetv.data.Channel
import com.kkabi.korealivetv.data.ChannelRepository
import com.kkabi.korealivetv.data.RemoteFailure
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 채널 목록 화면 상태.
 *
 * - [isLoading]: 첫 로딩(보여 줄 목록이 아직 없음). 화면에 진행 표시를 띄운다.
 * - [isRefreshing]: 이미 목록이 있는 상태의 새로고침(당겨서/버튼).
 * - [source]: 목록을 읽은 곳(원격 최신 / 내장 사본). 첫 로딩 전에는 null.
 * - [remoteFailure]: 원격을 못 써서 내장 사본을 쓴 사유. 성공 시 null.
 * - [errorMessage]: 내장 사본까지 읽지 못했을 때만 채운다.
 */
data class CatalogUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val channels: List<Channel> = emptyList(),
    val source: CatalogSource? = null,
    val remoteFailure: RemoteFailure? = null,
    val errorMessage: String? = null,
) {
    val hasChannels: Boolean get() = channels.isNotEmpty()

    /** 첫 로딩 중이라 아직 아무것도 보여 줄 수 없는 상태. */
    val isBlankLoading: Boolean get() = isLoading && !hasChannels

    /** 내장 사본까지 실패해 목록 자체를 못 만든 상태. */
    val isFatalError: Boolean get() = errorMessage != null && !hasChannels
}

/**
 * 채널 목록을 **백그라운드**에서 읽어 화면 상태로 바꾼다.
 *
 * - 생성 시 첫 로딩을 시작한다(메인 스레드에서 네트워크·파싱을 하지 않는다).
 * - [refresh]는 원격을 다시 받아 보고, 실패하면 기존 목록을 그대로 두고 사유만 남긴다.
 * - 진행 중에 새로고침을 또 누르면 무시한다(중복 요청 방지).
 */
class ChannelListViewModel(
    private val repository: CatalogLoader,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    private val _state = MutableStateFlow(CatalogUiState())
    val state: StateFlow<CatalogUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        load(isRefresh = false)
    }

    /** 당겨서/버튼 새로고침. */
    fun refresh() = load(isRefresh = true)

    private fun load(isRefresh: Boolean) {
        if (loadJob?.isActive == true) return

        _state.update { current ->
            if (isRefresh && current.hasChannels) {
                current.copy(isRefreshing = true, errorMessage = null)
            } else {
                current.copy(isLoading = true, isRefreshing = false, errorMessage = null)
            }
        }

        loadJob = viewModelScope.launch {
            val result = withContext(ioDispatcher) { runCatching { repository.load() } }
            _state.update { current ->
                result.fold(
                    onSuccess = { load ->
                        current.copy(
                            isLoading = false,
                            isRefreshing = false,
                            channels = load.catalog.channels,
                            source = load.source,
                            remoteFailure = load.remoteFailure,
                            errorMessage = null,
                        )
                    },
                    onFailure = { error ->
                        // 이미 보여 주는 목록이 있으면 그대로 유지하고, 없으면 오류 화면을 띄운다.
                        current.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = error.message ?: error.javaClass.simpleName,
                        )
                    },
                )
            }
        }
    }

    companion object {
        fun factory(repository: CatalogLoader): ViewModelProvider.Factory = viewModelFactory {
            initializer { ChannelListViewModel(repository) }
        }
    }
}
