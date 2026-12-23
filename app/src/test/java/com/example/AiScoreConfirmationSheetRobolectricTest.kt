package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.AiChoreParseResult
import com.example.data.ChoreCategory
import com.example.data.ChoreRecord
import com.example.data.PartnerId
import com.example.data.ThemeMode
import com.example.ui.components.AiScoreConfirmationSheet
import com.example.ui.theme.ChoreDuelTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiScoreConfirmationSheetRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun confirmNewTrashChore_adjustPointsReassignPartnerAndSave() {
        var savedTitle = ""
        var savedScore = -1
        var savedPartner: PartnerId? = null
        var savedCategory: ChoreCategory? = null

        val parsed = AiChoreParseResult(
            rawInput = "take trash out",
            title = "Take out the trash",
            durationMinutes = 5,
            category = ChoreCategory.YARD,
            effortScore = 8,
            reasoning = "Quick trip to the curb.",
            partnerId = PartnerId.A
        )

        composeRule.setContent {
            ChoreDuelTheme(themeMode = ThemeMode.LIGHT) {
                AiScoreConfirmationSheet(
                    sheetState = PendingSheetState.ConfirmNew(parsed),
                    partnerAName = "Alex",
                    partnerBName = "Sam",
                    isSaving = false,
                    saveError = null,
                    onDismiss = {},
                    onSaveNew = { title, _, category, _, score, _, partner ->
                        savedTitle = title
                        savedCategory = category
                        savedScore = score
                        savedPartner = partner
                    },
                    onUpdateExisting = { _, _, _, _, _, _, _ -> },
                    onDeleteExisting = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sheet_save_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Save +8 pts")

        // Bump effort score by +5 (8 -> 13) and assign to Partner B (Sam)
        composeRule.onNodeWithTag("score_plus_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sheet_save_button")
            .performScrollTo()
            .assertTextContains("Save +13 pts")

        composeRule.onNodeWithTag("sheet_partner_b").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sheet_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals("Take out the trash", savedTitle)
        assertEquals(13, savedScore)
        assertEquals(PartnerId.B, savedPartner)
        assertEquals(ChoreCategory.YARD, savedCategory)
    }

    @Test
    fun saveErrorBannerVisibleAndSavingDisablesButton() {
        val parsed = AiChoreParseResult(
            rawInput = "take trash out",
            title = "Take out the trash",
            durationMinutes = 5,
            category = ChoreCategory.YARD,
            effortScore = 8,
            reasoning = "Quick trip to the curb.",
            partnerId = PartnerId.A
        )

        composeRule.setContent {
            ChoreDuelTheme(themeMode = ThemeMode.LIGHT) {
                AiScoreConfirmationSheet(
                    sheetState = PendingSheetState.ConfirmNew(parsed),
                    partnerAName = "Alex",
                    partnerBName = "Sam",
                    isSaving = true,
                    saveError = "Permission denied saving chore.",
                    onDismiss = {},
                    onSaveNew = { _, _, _, _, _, _, _ -> },
                    onUpdateExisting = { _, _, _, _, _, _, _ -> },
                    onDeleteExisting = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sheet_save_error_banner")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Permission denied saving chore.")
            .assertIsDisplayed()

        composeRule.onNodeWithTag("sheet_save_button")
            .performScrollTo()
            .assertIsNotEnabled()
            .assertTextContains("Saving...")
    }

    @Test
    fun editExistingChore_updatesScoreAndShowsDeleteButton() {
        var updatedScore = -1
        var deleteClicked = false
        val existing = ChoreRecord(
            id = "c1",
            partnerId = PartnerId.A.key,
            title = "Take out the trash",
            rawInput = "take trash out",
            category = ChoreCategory.YARD.key,
            durationMinutes = 5,
            effortScore = 10,
            aiReasoning = "Curbside run."
        )

        composeRule.setContent {
            ChoreDuelTheme(themeMode = ThemeMode.LIGHT) {
                AiScoreConfirmationSheet(
                    sheetState = PendingSheetState.EditExisting(existing),
                    partnerAName = "Alex",
                    partnerBName = "Sam",
                    isSaving = false,
                    saveError = null,
                    onDismiss = {},
                    onSaveNew = { _, _, _, _, _, _, _ -> },
                    onUpdateExisting = { _, _, _, _, score, _, _ ->
                        updatedScore = score
                    },
                    onDeleteExisting = { deleteClicked = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sheet_delete_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("score_minus_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sheet_save_button")
            .performScrollTo()
            .assertTextContains("Update Chore")
            .performClick()
        composeRule.waitForIdle()

        assertEquals(5, updatedScore)
        composeRule.onNodeWithTag("sheet_delete_button").performScrollTo().performClick()
        assertTrue(deleteClicked)
    }
}
