package app.lazydex.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.lazydex.domain.model.TypeConfig

@Composable
fun DexTabs(
    tabs: List<TypeConfig>,
    pagerState: PagerState,
    getItemCountForTab: (TypeConfig) -> Int?,
    onTabItemClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (tabs.isEmpty()) return
    DexLabelTabs(
        labels = tabs.map { it.name },
        pagerState = pagerState,
        getBadgeCount = { index -> getItemCountForTab(tabs[index]) },
        onTabItemClick = onTabItemClick,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DexLabelTabs(
    labels: List<String>,
    pagerState: PagerState,
    getBadgeCount: (Int) -> Int?,
    onTabItemClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (labels.isEmpty()) return
    val currentPageIndex = pagerState.currentPage.coerceIn(0, labels.lastIndex)
    Column(modifier = modifier.zIndex(2f)) {
        PrimaryScrollableTabRow(
            selectedTabIndex = currentPageIndex,
            edgePadding = 0.dp,
            divider = {},
        ) {
            labels.forEachIndexed { index, label ->
                Tab(
                    selected = currentPageIndex == index,
                    onClick = { onTabItemClick(index) },
                    text = {
                        TabText(
                            text = label,
                            badgeCount = getBadgeCount(index),
                        )
                    },
                    unselectedContentColor = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        HorizontalDivider()
    }
}

@Composable
fun TabText(
    text: String,
    badgeCount: Int? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (badgeCount != null) {
            Pill(
                text = "$badgeCount",
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}
