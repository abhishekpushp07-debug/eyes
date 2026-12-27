package studio.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Pill
import studio.ui.kit.components.StudioLazyColumn
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.BannerAction
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.notify.bannerOverlay
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.pageLayout
import studio.ui.phone.shell.phonePage
import studio.ui.phone.shell.reportPhoneHeader
import studio.ui.phone.shell.threadNoticeSpace

private const val ROW_COUNT = 150
private const val ROW_HEIGHT_DP = 48

internal fun noticeThread(): PhoneUiState<AppRoute> {
    val app = AppId("chat")
    return PhoneReducer.reduce(
        PhoneUiState<AppRoute>(locked = false),
        PhoneAction.OpenApp(app, AppRoute(app, ThreadId("thread"))),
    )
}

@Composable
internal fun PhoneUiState<AppRoute>.datedHistory(
    list: LazyListState,
    current: MutableState<Arrival<String>?>,
    style: NoticeStyle<String>,
) {
    StudioTheme {
        val theme = arrivalTheme()
        phonePage(pageLayout(), {
            bannerOverlay(current, style, theme.motion) {
                if (it is BannerAction.DismissOverlay) current.value = null
            }
        }, Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().reportPhoneHeader().height(ROW_HEIGHT_DP.dp))
                Box(Modifier.fillMaxSize().threadNoticeSpace()) {
                    list.StudioLazyColumn(
                        reverseLayout = true,
                        modifier = Modifier.fillMaxSize().testTag("history"),
                    ) {
                        items(ROW_COUNT, key = { it }, contentType = { Unit }) { index ->
                            Box(Modifier.fillMaxWidth().height(ROW_HEIGHT_DP.dp).testTag("row-$index"))
                        }
                    }
                    Pill("Today", modifier = Modifier.align(Alignment.TopCenter).testTag("date"))
                }
            }
        }
    }
}
