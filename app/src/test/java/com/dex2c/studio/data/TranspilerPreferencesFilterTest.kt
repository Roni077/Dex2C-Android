package com.dex2c.studio.data

import androidx.test.core.app.ApplicationProvider
import com.dex2c.studio.transpiler.DEFAULT_FILTER_RULES
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TranspilerPreferencesFilterTest {

  @Test
  fun emptyFilterRulesPersistAcrossReloadsAndPackageSwitches() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<android.app.Application>()
    val prefs = TranspilerPreferences(context)

    // Switch to package A and clear filter.txt explicitly to empty ""
    prefs.switchActiveApkPackage("com.example.alpha")
    prefs.updateConfig { it.copy(filterRulesText = "") }
    assertEquals("", prefs.configFlow.first().filterRulesText)

    // Switch to new package B -> gets fresh default rules instead of leaking A's filter
    val bConfig = prefs.switchActiveApkPackage("com.example.beta")
    assertEquals(DEFAULT_FILTER_RULES, bConfig.filterRulesText)

    // Edit package B atomically
    val customB = "^Lcom/example/beta/.*"
    prefs.updateConfig { it.copy(filterRulesText = customB) }
    assertEquals(customB, prefs.configFlow.first().filterRulesText)

    // Switch back to package A -> empty "" preserved (not reverted to DEFAULT_FILTER_RULES)
    val restoredA = prefs.switchActiveApkPackage("com.example.alpha")
    assertEquals("", restoredA.filterRulesText)
    assertEquals("", prefs.configFlow.first().filterRulesText)
  }
}
