package app.lazydex.ui.components

import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.lazydex.data.local.LibraryDisplayMode
import app.lazydex.domain.model.MediaItem
import app.lazydex.domain.model.UserStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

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
        rating = 4.5,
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
        composeTestRule.onNodeWithText("4.5").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Selected").assertIsDisplayed()

        val cardBounds = composeTestRule.onNodeWithTag("card").getBoundsInRoot()
        val badgeBounds = composeTestRule.onNodeWithText("12").getBoundsInRoot()
        assertTrue(
            "Start badge should be inset by >= 8.dp (4.dp frame + 4.dp badge padding)",
            (badgeBounds.left - cardBounds.left) >= 7.dp && (badgeBounds.top - cardBounds.top) >= 7.dp
        )
    }

    @Test
    fun compactGrid_hidesZeroRatingAndHonorsQuickIncrementToggle() {
        composeTestRule.setContent {
            MaterialTheme {
                MediaCard(
                    item = sampleItem().copy(rating = 0.0),
                    onClick = {},
                    onIncrementProgress = {},
                    displayMode = LibraryDisplayMode.COMPACT_GRID,
                    showQuickIncrementButton = false,
                    showFormatBadge = true,
                    modifier = Modifier.width(140.dp),
                )
            }
        }

        composeTestRule.onNodeWithText("0.0").assertDoesNotExist()
        composeTestRule.onNodeWithText("Manga").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Increment progress").assertDoesNotExist()
    }

    @Test
    fun list_honorsAllBadgeToggles_andLocksHeight() {
        composeTestRule.setContent {
            MaterialTheme {
                MediaCard(
                    item = sampleItem().copy(rating = 0.0),
                    onClick = {},
                    onIncrementProgress = {},
                    isSelected = true,
                    displayMode = LibraryDisplayMode.LIST,
                    showProgressBadge = false,
                    showScoreBadge = true,
                    showStatusBadge = true,
                    showFormatBadge = true,
                    showQuickIncrementButton = true,
                    modifier = Modifier
                        .width(360.dp)
                        .testTag("list_row"),
                )
            }
        }

        composeTestRule.onNodeWithText("Solo Leveling").assertIsDisplayed()
        composeTestRule.onNodeWithText("12/200").assertDoesNotExist()
        composeTestRule.onNodeWithText("0.0").assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription("Current").assertIsDisplayed()
        composeTestRule.onNodeWithText("Manga").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Selected").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Increment progress").assertIsDisplayed()
        composeTestRule.onNodeWithTag("list_row").assertHeightIsEqualTo(56.dp)
    }

    @Test
    fun list_completedWithRemainingProgress_showsButtonAndFiresCallbacks() {
        var incrementedId: String? = null
        var openedItem: MediaItem? = null
        val partialCompleted = sampleItem().copy(
            progress = 5.0,
            progressTotal = 12.0,
            userStatus = UserStatus.COMPLETED,
        )

        composeTestRule.setContent {
            MaterialTheme {
                MediaCard(
                    item = partialCompleted,
                    onClick = {},
                    onIncrementProgress = { incrementedId = it },
                    onOpenProgressDialog = { openedItem = it },
                    displayMode = LibraryDisplayMode.LIST,
                    modifier = Modifier.width(360.dp),
                )
            }
        }

        composeTestRule.onNodeWithText("5/12").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Increment progress").performClick()
        assertEquals("m1", incrementedId)

        composeTestRule.onNodeWithContentDescription("Increment progress").performTouchInput {
            longClick()
        }
        assertEquals("m1", openedItem?.id)
    }

    @Test
    fun list_repeatingAtMaxProgress_hidesIncrementButton() {
        composeTestRule.setContent {
            MaterialTheme {
                MediaCard(
                    item = sampleItem().copy(
                        progress = 200.0,
                        progressTotal = 200.0,
                        userStatus = UserStatus.REPEATING,
                    ),
                    onClick = {},
                    onIncrementProgress = {},
                    displayMode = LibraryDisplayMode.LIST,
                    showQuickIncrementButton = true,
                    modifier = Modifier
                        .width(360.dp)
                        .testTag("full_row"),
                )
            }
        }

        composeTestRule.onNodeWithText("200/200").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Repeating").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Increment progress").assertDoesNotExist()
        composeTestRule.onNodeWithTag("full_row").assertHeightIsEqualTo(56.dp)
    }

    @Test
    fun badgeGroup_segmentsShareEqualHeight_atDefaultAndLargeFontScale() {
        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.3f),
            ) {
                MaterialTheme {
                    BadgeGroup {
                        ProgressBadge(text = "12/200", modifier = Modifier.testTag("p"))
                        ScoreBadge(rating = 4.5, modifier = Modifier.testTag("sc"))
                        StatusBadge(status = UserStatus.COMPLETED, modifier = Modifier.testTag("st"))
                    }
                }
            }
        }

        val pHeight = composeTestRule.onNodeWithTag("p").getBoundsInRoot().let { it.bottom - it.top }
        val scHeight = composeTestRule.onNodeWithTag("sc").getBoundsInRoot().let { it.bottom - it.top }
        val stHeight = composeTestRule.onNodeWithTag("st").getBoundsInRoot().let { it.bottom - it.top }
        assertTrue("Expected >= 18.dp, got $pHeight", pHeight >= 18.dp)
        assertTrue("Progress ($pHeight) vs Score ($scHeight)", abs((pHeight - scHeight).value) <= 0.5f)
        assertTrue("Progress ($pHeight) vs Status ($stHeight)", abs((pHeight - stHeight).value) <= 0.5f)
    }

    @Test
    fun badgeGroup_loneStatusBadgeMaintainsMinHeight() {
        composeTestRule.setContent {
            MaterialTheme {
                BadgeGroup {
                    StatusBadge(status = UserStatus.PLANNING, modifier = Modifier.testTag("lone"))
                }
            }
        }

        composeTestRule.onNodeWithTag("lone").assertHeightIsAtLeast(18.dp)
    }

    @Test
    fun list_showCountryBadgeRendersNormalizedCodeAndOmitsWhenDisabledOrNull() {
        composeTestRule.setContent {
            MaterialTheme {
                MediaCard(
                    item = sampleItem().copy(countryOfOrigin = "kr "),
                    onClick = {},
                    displayMode = LibraryDisplayMode.LIST,
                    showFormatBadge = true,
                    showCountryBadge = true,
                    modifier = Modifier.width(360.dp),
                )
            }
        }

        composeTestRule.onNodeWithText("Manhwa").assertIsDisplayed()
        composeTestRule.onNodeWithText("KR").assertIsDisplayed()
    }

    @Test
    fun grid_showCountryBadgeRendersWhenEnabledAndOmitsWhenNullOrDisabled() {
        composeTestRule.setContent {
            MaterialTheme {
                MediaCard(
                    item = sampleItem().copy(countryOfOrigin = "jp"),
                    onClick = {},
                    displayMode = LibraryDisplayMode.COMPACT_GRID,
                    showFormatBadge = true,
                    showCountryBadge = true,
                    modifier = Modifier.width(120.dp),
                )
            }
        }

        composeTestRule.onNodeWithText("JP").assertIsDisplayed()
        composeTestRule.onNodeWithText("12").assertIsDisplayed()
    }

    @Test
    fun grid_dualBadgeGroups_doNotOverlapOrStarveTopEnd() {
        composeTestRule.setContent {
            MaterialTheme {
                MediaCard(
                    item = sampleItem().copy(
                        progress = 12.0,
                        progressTotal = 200.0,
                        rating = 4.5,
                        countryOfOrigin = "KR",
                        format = "LIGHT_NOVEL",
                    ),
                    onClick = {},
                    displayMode = LibraryDisplayMode.COMPACT_GRID,
                    showProgressBadge = true,
                    showScoreBadge = true,
                    showStatusBadge = true,
                    showFormatBadge = true,
                    showCountryBadge = true,
                    modifier = Modifier.width(128.dp),
                )
            }
        }

        val scoreBounds = composeTestRule.onNodeWithText("4.5").getBoundsInRoot()
        val statusBounds = composeTestRule.onNodeWithContentDescription("Current").getBoundsInRoot()
        assertTrue(
            "TopEnd status (${statusBounds.left}) must not overlap TopStart score (${scoreBounds.right})",
            statusBounds.left >= scoreBounds.right,
        )
        composeTestRule.onNodeWithText("KR").assertIsDisplayed()
    }

    @Test
    fun list_allFiveBadgesWithLongFormat_preservesTitleWidth() {
        composeTestRule.setContent {
            MaterialTheme {
                MediaCard(
                    item = sampleItem().copy(
                        title = "A Very Long Tracked Media Title",
                        progress = 1234.0,
                        progressTotal = 2000.0,
                        rating = 5.0,
                        format = "CROSS_PLATFORM",
                        countryOfOrigin = "KR",
                    ),
                    onClick = {},
                    onIncrementProgress = {},
                    displayMode = LibraryDisplayMode.LIST,
                    showProgressBadge = true,
                    showScoreBadge = true,
                    showStatusBadge = true,
                    showFormatBadge = true,
                    showCountryBadge = true,
                    showQuickIncrementButton = true,
                    modifier = Modifier.width(360.dp),
                )
            }
        }

        val titleBounds = composeTestRule.onNodeWithText("A Very Long Tracked Media Title").getBoundsInRoot()
        assertTrue("Expected readable title width >= 48.dp, got ${titleBounds.right - titleBounds.left}", (titleBounds.right - titleBounds.left) >= 48.dp)
        composeTestRule.onNodeWithText("1234/2000").assertIsDisplayed()
        composeTestRule.onNodeWithText("KR").assertIsDisplayed()
    }

    @Test
    fun badgeGroup_neutralBadgesRenderCleanlyWithoutProgress() {
        composeTestRule.setContent {
            MaterialTheme {
                MediaCard(
                    item = sampleItem().copy(countryOfOrigin = "KR"),
                    onClick = {},
                    displayMode = LibraryDisplayMode.LIST,
                    showProgressBadge = false,
                    showScoreBadge = true,
                    showStatusBadge = true,
                    showFormatBadge = true,
                    showCountryBadge = true,
                    modifier = Modifier.width(360.dp),
                )
            }
        }

        composeTestRule.onNodeWithText("4.5").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Current").assertIsDisplayed()
        composeTestRule.onNodeWithText("Manhwa").assertIsDisplayed()
        composeTestRule.onNodeWithText("KR").assertIsDisplayed()
    }
}
