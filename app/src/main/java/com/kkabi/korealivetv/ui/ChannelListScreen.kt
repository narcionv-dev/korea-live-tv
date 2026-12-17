package com.kkabi.korealivetv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.kkabi.korealivetv.R
import com.kkabi.korealivetv.data.Channel
import com.kkabi.korealivetv.data.ChannelGrouping
import com.kkabi.korealivetv.data.ChannelStatus

/**
 * 채널 목록 화면.
 *
 * - 분류(`category`)별로 묶어서 보여 준다.
 * - 상태 표시: `ok` 정상 / `check` 흐리게 + "점검 필요" / `login_required` 자물쇠 + "로그인 후 재생"
 */
@Composable
fun ChannelListScreen(
    channels: List<Channel>,
    onChannelClick: (Channel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val categories = remember(channels) { ChannelGrouping.byCategory(channels) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = KoreaLiveTvColors.Background,
    ) { innerPadding ->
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
            item(key = "header") { ListHeader(channelCount = channels.size) }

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

@Composable
private fun ListHeader(channelCount: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                color = KoreaLiveTvColors.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.list_subtitle, channelCount),
                color = KoreaLiveTvColors.TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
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
            // 점검 필요 채널은 흐리게. (탭은 그대로 가능 — 살아나면 바로 재생)
            .alpha(if (channel.isDimmed) 0.45f else 1f)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusDot(status = channel.status)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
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
                if (channel.status != ChannelStatus.OK) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = channel.statusLabel,
                        color = if (channel.status == ChannelStatus.CHECK) {
                            KoreaLiveTvColors.StatusCheck
                        } else {
                            KoreaLiveTvColors.StatusLocked
                        },
                        fontSize = 12.sp,
                    )
                }
            }
        }
        if (channel.showsLock) {
            Text(
                text = "🔒",
                fontSize = 15.sp,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
    }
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

/** `assets/channels.json`을 읽지 못했을 때 보여 주는 화면. */
@Composable
fun ChannelListErrorScreen(message: String, modifier: Modifier = Modifier) {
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
    }
}
