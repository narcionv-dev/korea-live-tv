package com.kkabi.korealivetv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kkabi.korealivetv.R
import com.kkabi.korealivetv.data.CatalogSource
import com.kkabi.korealivetv.data.Channel
import com.kkabi.korealivetv.data.ChannelGrouping
import com.kkabi.korealivetv.data.ChannelRepository
import com.kkabi.korealivetv.data.ChannelStatus

/**
 * 채널 목록 화면 진입점.
 *
 * 원격/내장 `channels.json` 읽기는 [ChannelListViewModel]이 백그라운드에서 한다(메인 스레드 IO 없음).
 */
@Composable
fun ChannelListRoute(
    repository: ChannelRepository,
    onChannelClick: (Channel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: ChannelListViewModel = viewModel(
        factory = ChannelListViewModel.factory(repository),
    )
    val state by viewModel.state.collectAsState()

    ChannelListScreen(
        state = state,
        onChannelClick = onChannelClick,
        onRefresh = viewModel::refresh,
        modifier = modifier,
    )
}

/**
 * 채널 목록 화면.
 *
 * - 분류(`category`)별로 묶어서 보여 준다.
 * - 기준 표시: "원격 최신" / "내장 사본"(원격 실패 시 사유 한 줄)
 * - 새로고침: 당겨서 또는 우측 상단 "새로고침" 버튼
 * - 상태 뱃지: `점검`(흐리게) / `🔒 로그인 후 재생`
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelListScreen(
    state: CatalogUiState,
    onChannelClick: (Channel) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.isFatalError) {
        ChannelListErrorScreen(
            message = state.errorMessage.orEmpty(),
            onRetry = onRefresh,
            modifier = modifier,
        )
        return
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = KoreaLiveTvColors.Background,
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            if (state.isBlankLoading) {
                LoadingState(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                )
                return@PullToRefreshBox
            }

            val categories = remember(state.channels) { ChannelGrouping.byCategory(state.channels) }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 20.dp,
                    bottom = innerPadding.calculateBottomPadding() + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "header") {
                    ListHeader(
                        state = state,
                        onRefresh = onRefresh,
                    )
                }

                categories.forEach { category ->
                    item(key = "category-${category.name}") {
                        CategoryHeader(name = category.name, count = category.channels.size)
                    }
                    items(
                        items = category.channels,
                        key = { channel -> channel.id },
                    ) { channel ->
                        ChannelRow(channel = channel, onClick = { onChannelClick(channel) })
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingState(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(
                color = KoreaLiveTvColors.Accent,
                strokeWidth = 3.dp,
                modifier = Modifier.size(34.dp),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.list_loading),
                color = KoreaLiveTvColors.TextSecondary,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun ListHeader(state: CatalogUiState, onRefresh: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    color = KoreaLiveTvColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SourceBadge(source = state.source)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.list_subtitle, state.channels.size),
                        color = KoreaLiveTvColors.TextSecondary,
                        fontSize = 13.sp,
                    )
                }
            }
            TextButton(
                onClick = onRefresh,
                enabled = !state.isRefreshing && !state.isLoading,
            ) {
                Text(
                    text = stringResource(R.string.list_refresh),
                    color = if (state.isRefreshing || state.isLoading) {
                        KoreaLiveTvColors.TextSecondary
                    } else {
                        KoreaLiveTvColors.Accent
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // 원격을 못 써서 내장 사본을 보여 주는 경우, 왜 그런지 한 줄로 남긴다.
        if (state.source == CatalogSource.BUNDLED && state.remoteFailure != null) {
            NoticeLine(
                text = stringResource(
                    R.string.list_source_bundled_notice,
                    state.remoteFailure.describe(),
                ),
                tint = KoreaLiveTvColors.StatusCheck,
            )
        }
        // 새로고침만 실패하고 기존 목록을 유지하는 경우.
        if (state.errorMessage != null && state.hasChannels) {
            NoticeLine(
                text = stringResource(R.string.list_refresh_failed, state.errorMessage),
                tint = KoreaLiveTvColors.StatusCheck,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
    }
}

/** 목록 기준 뱃지 — "원격 최신" / "내장 사본". */
@Composable
private fun SourceBadge(source: CatalogSource?) {
    val (label, tint) = when (source) {
        CatalogSource.REMOTE -> stringResource(R.string.list_source_remote) to KoreaLiveTvColors.StatusOk
        CatalogSource.BUNDLED -> stringResource(R.string.list_source_bundled) to KoreaLiveTvColors.TextSecondary
        null -> stringResource(R.string.list_source_loading) to KoreaLiveTvColors.TextSecondary
    }
    Text(
        text = label,
        color = tint,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(tint.copy(alpha = 0.16f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

@Composable
private fun NoticeLine(text: String, tint: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(tint.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = tint,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun CategoryHeader(name: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name,
            color = KoreaLiveTvColors.Accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "$count",
            color = KoreaLiveTvColors.TextSecondary,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun ChannelRow(channel: Channel, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(KoreaLiveTvColors.Surface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusDot(status = channel.status)
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f)
                // 점검 필요 채널은 흐리게. (탭은 그대로 가능 — 살아나면 바로 재생)
                // 뱃지는 흐리게 하지 않아 이유가 한눈에 보이게 둔다.
                .alpha(if (channel.isDimmed) 0.5f else 1f),
        ) {
            Text(
                text = channel.name,
                color = KoreaLiveTvColors.TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                modifier = Modifier.padding(top = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = channel.modeLabel,
                    color = KoreaLiveTvColors.TextSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF243040))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
        }
        channel.badgeLabel?.let { label ->
            StatusBadge(text = label, locked = channel.showsLock)
        }
    }
}

/** 상태 뱃지 — "점검"(주황) / "🔒 로그인 후 재생"(잠금). */
@Composable
private fun StatusBadge(text: String, locked: Boolean) {
    val tint = if (locked) KoreaLiveTvColors.StatusLocked else KoreaLiveTvColors.StatusCheck
    Text(
        text = if (locked) "🔒 $text" else text,
        color = tint,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .padding(start = 8.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(tint.copy(alpha = 0.18f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
private fun StatusDot(status: ChannelStatus) {
    val color = when (status) {
        ChannelStatus.OK -> KoreaLiveTvColors.StatusOk
        ChannelStatus.CHECK -> KoreaLiveTvColors.StatusCheck
        ChannelStatus.LOGIN_REQUIRED -> KoreaLiveTvColors.StatusLocked
    }
    Spacer(
        modifier = Modifier
            .size(9.dp)
            .clip(CircleShape)
            .background(color),
    )
}

/** 원격·내장 `channels.json`을 모두 읽지 못했을 때 보여 주는 화면. `다시 시도`도 여기서 받는다. */
@Composable
fun ChannelListErrorScreen(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KoreaLiveTvColors.Background)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.list_error_title),
            color = KoreaLiveTvColors.TextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.list_error_hint),
            color = KoreaLiveTvColors.TextSecondary,
            fontSize = 13.sp,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = message,
            color = KoreaLiveTvColors.StatusCheck,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onRetry,
            colors = ButtonDefaults.buttonColors(
                containerColor = KoreaLiveTvColors.Accent,
                contentColor = KoreaLiveTvColors.Background,
            ),
        ) {
            Text(
                text = stringResource(R.string.list_error_retry),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
