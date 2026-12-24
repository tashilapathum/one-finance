package com.tantalum.onefinance

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tantalum.onefinance.core.designsystem.OneFinanceTheme
import com.tantalum.onefinance.core.designsystem.SpeedDial
import com.tantalum.onefinance.core.designsystem.SpeedDialAction
import com.tantalum.onefinance.feature.lock.PinPad
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ComponentsTest {
    @get:Rule val rule = createComposeRule()

    @Test fun pinPadReportsDigitsAndDelete() {
        var typed = ""
        rule.setContent { OneFinanceTheme { PinPad(onDigit = { typed += it }, onDelete = { typed = typed.dropLast(1) }) } }
        listOf("1", "3", "5", "7").forEach { rule.onNodeWithText(it).performClick() }
        rule.onNodeWithContentDescription("Delete").performClick()
        assertEquals("135", typed)
    }

    @Test fun speedDialRevealsActionsAndRunsThem() {
        var picked = ""
        rule.setContent {
            OneFinanceTheme {
                var open by remember { mutableStateOf(false) }
                SpeedDial(open, { open = it }, listOf(SpeedDialAction("Expense", Icons.Rounded.ArrowUpward, Color.Red) { picked = "expense" }), "Add entry")
            }
        }
        rule.onNodeWithContentDescription("Add entry").performClick()
        rule.onNodeWithText("Expense").assertIsDisplayed().performClick()
        assertEquals("expense", picked)
    }
}
