package com.tantalum.onefinance

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performTextInput
import com.tantalum.onefinance.core.designsystem.OneFinanceTheme
import com.tantalum.onefinance.data.prefs.ThemeMode
import com.tantalum.onefinance.feature.entry.EntryKind
import com.tantalum.onefinance.feature.entry.EntryRequest
import com.tantalum.onefinance.feature.entry.TransactionSheet
import org.junit.Rule
import org.junit.Test

/** Runs against the app's own Koin graph but never saves, so the data on the device stays as it is. */
class TransactionSheetTest {
    @get:Rule val rule = createComposeRule()

    @Test fun reopeningTheSameEntryStartsEmpty() {
        var open by mutableStateOf(true)
        rule.setContent {
            OneFinanceTheme(ThemeMode.LIGHT, false) { if (open) TransactionSheet(EntryRequest(EntryKind.INCOME)) { open = false } }
        }
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("987")
        rule.waitForIdle()
        rule.onAllNodesWithText("987").assertCountEquals(1)

        open = false
        rule.waitForIdle()
        open = true
        rule.waitForIdle()
        rule.onAllNodes(hasSetTextAction() and hasText("987")).assertCountEquals(0)
    }
}
