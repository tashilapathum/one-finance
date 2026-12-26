package com.tantalum.onefinance

import com.tantalum.onefinance.feature.about.AboutScreen
import com.tantalum.onefinance.app.LocalNavigator
import com.tantalum.onefinance.app.AppNavigator
import androidx.navigation.compose.rememberNavController
import androidx.compose.runtime.CompositionLocalProvider
import org.junit.Assume.assumeTrue
import com.tantalum.onefinance.data.prefs.ThemeMode
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.MaterialTheme
import android.os.Build
import com.tantalum.onefinance.feature.common.AppScaffold
import com.tantalum.onefinance.core.designsystem.rememberFreshSwipeState
import com.tantalum.onefinance.core.designsystem.SwipeDeleteBackground
import com.tantalum.onefinance.core.designsystem.AppBackdrop
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.Modifier
import androidx.compose.material3.Text
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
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
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tantalum.onefinance.core.designsystem.OneFinanceTheme
import com.tantalum.onefinance.core.designsystem.SpeedDial
import com.tantalum.onefinance.core.designsystem.SpeedDialAction
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.domain.model.QuickItem
import com.tantalum.onefinance.feature.lock.PinPad
import com.tantalum.onefinance.feature.wallet.QuickRow
import com.tantalum.onefinance.feature.wallet.WalletUiState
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

    @Test fun appScaffoldShowsBarContentAndFab() {
        rule.setContent {
            OneFinanceTheme { AppBackdrop {
                AppScaffold(topBar = { Text("bar") }, floatingActionButton = { Text("fab") }) { padding -> Text("body", Modifier.padding(padding)) }
            } }
        }
        listOf("bar", "body", "fab").forEach { rule.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test fun deleteBackgroundIsInvisibleAtRest() {
        rule.setContent {
            OneFinanceTheme {
                val state = rememberFreshSwipeState()
                SwipeToDismissBox(state, backgroundContent = { SwipeDeleteBackground(state) },
                    modifier = Modifier.testTag("row").background(Color.White)) { Box(Modifier.fillMaxWidth().height(56.dp)) }
            }
        }
        val pixels = rule.onNodeWithTag("row").captureToImage().toPixelMap()
        for (x in 0 until pixels.width step 4) assertEquals(Color.White, pixels[x, pixels.height / 2])
    }

    /** The cross-fade must finish even though dynamic schemes are new instances each time they are built. */
    @Test fun wallpaperColoursTakeEffectWhenSwitchedOn() {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
        var dynamic by mutableStateOf(false)
        var expected = Color.Unspecified
        var shown = Color.Unspecified
        rule.mainClock.autoAdvance = false
        rule.setContent {
            expected = dynamicLightColorScheme(LocalContext.current).tertiary
            OneFinanceTheme(ThemeMode.LIGHT, dynamicColor = dynamic) { shown = MaterialTheme.colorScheme.tertiary }
        }
        rule.mainClock.advanceTimeBy(100)
        rule.runOnUiThread { dynamic = true }
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(expected, shown)
    }

    @Test fun quickChipTapLogsAndLongPressEditsThatItem() {
        val tea = QuickItem(1, "Tea", Money(5_000), null, null, 0)
        val bus = QuickItem(2, "Bus fare", Money(8_000), null, null, 1)
        val calls = mutableListOf<Pair<String, QuickItem?>>()
        rule.setContent {
            OneFinanceTheme {
                QuickRow(WalletUiState(quickItems = listOf(tea, bus)), onLog = { calls += "log" to it }, onEdit = { calls += "edit" to it },
                    onManage = { calls += "manage" to null }, onDismissHint = {})
            }
        }
        rule.onNodeWithText("Tea", substring = true).performClick()
        rule.onNodeWithText("Bus fare", substring = true).performTouchInput { longClick() }
        assertEquals(listOf("log" to tea, "edit" to bus), calls)
    }

    @Test fun aboutScreenOpens() {
        rule.setContent {
            CompositionLocalProvider(LocalNavigator provides AppNavigator(rememberNavController())) { OneFinanceTheme { AboutScreen() } }
        }
        rule.onNodeWithText("One Finance").assertIsDisplayed()
    }
}
