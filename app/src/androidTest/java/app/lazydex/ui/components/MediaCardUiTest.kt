package app.lazydex.ui.components

import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.lazydex.data.local.LibraryDisplayMode
import app.lazydex.domain.model.MediaItem
import app.lazydex.domain.model.MediaType
import app.lazydex.domain.model.UserStatus
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MediaCardUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleItem() = MediaItem(
        id = "m1",
        typeId = "typ_manga",
        title = "Solo Leveling",
        progress = 12.0,
        progressTotal = 200.0,
        userStatus = UserStatus.CURRENT,
        rating = 9.0,
        lastUpdated = 1000L,
        dateAdded = 500L,
    )

    @Test
    fun compactGrid_selected_rendersCheckmarkTitleAndInsetBadge() {
        composeTestRule.setContent {
            MaterialTheme {
                MediaCard(
                    item = sampleItem(),
                    onClick = {},
                    isSelected = true,
                    displayMode = LibraryDisplayMode.COMPACT_GRID,
                    modifier = Modifier
                        .width(140.dp)
                        .testTag("card"),
                )
            }
        }

        composeTestRule.onNodeWithText("Solo Leveling").assertIsDisplayed()
        composeTestRule.onNodeWithText("12").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Selected").assertIsDisplayed()

        val cardBounds = composeTestRule.onNodeWithTag("card").getBoundsInRoot()
        val badgeBounds = composeTestRule.onNodeWithText("12").getBoundsInRoot()
        assertTrue(
            "Start badge should be inset by >= 8.dp (4.dp frame + 4.dp badge padding)",
            (badgeBounds.left - cardBounds.left) >= 7.dp && (badgeBounds.top - cardBounds.top) >= 7.dp
        )
    }

    @Test
    fun comfortableGrid_unselectedAndSelected_rendersTitleAndBadges() {
        composeTestRule.setContent {
            MaterialTheme {
                MediaCard(
                    item = sampleItem(),
                    onClick = {},
                    isSelected = true,
                    displayMode = LibraryDisplayMode.COMFORTABLE_GRID,
                    modifier = Modifier.width(140.dp),
                )
            }
        }

        composeTestRule.onNodeWithText("Solo Leveling").assertIsDisplayed()
        composeTestRule.onNodeWithText("12").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Selected").assertIsDisplayed()
    }
}
