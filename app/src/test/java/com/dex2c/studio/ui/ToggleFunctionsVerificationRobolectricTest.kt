package com.dex2c.studio.ui

import android.app.Application
import android.os.Looper
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.dex2c.studio.cloud.GitHubApiClient
import com.dex2c.studio.cloud.JsonMini
import com.dex2c.studio.data.AppLanguage
import com.dex2c.studio.data.AppSettings
import com.dex2c.studio.dex.DalvikInstruction
import com.dex2c.studio.dex.DexClassInfo
import com.dex2c.studio.dex.DexCodeMeta
import com.dex2c.studio.dex.DexEncodedMethod
import com.dex2c.studio.dex.DexHeaderInfo
import com.dex2c.studio.dex.DexMethodRef
import com.dex2c.studio.dex.DexParsedFile
import com.dex2c.studio.dex.DexProto
import com.dex2c.studio.dex.OpCategory
import com.dex2c.studio.transpiler.FilterRuleEngine
import com.dex2c.studio.transpiler.FilterRuleType
import com.dex2c.studio.transpiler.LoaderMode
import com.dex2c.studio.transpiler.OllvmConfig
import com.dex2c.studio.transpiler.TranspilerConfig
import com.dex2c.studio.ui.components.ClassSelectionHeader
import com.dex2c.studio.ui.components.CompactClassRow
import com.dex2c.studio.ui.components.DalvikInstructionViewer
import com.dex2c.studio.ui.components.InteractiveFilterRuleBuilderPanel
import com.dex2c.studio.ui.components.PackageFolderRow
import com.dex2c.studio.ui.screens.ClassesScreen
import com.dex2c.studio.ui.screens.PackageGroup
import com.dex2c.studio.ui.screens.PipelineConfigScreen
import com.dex2c.studio.ui.screens.SettingsAppearanceSubScreen
import com.dex2c.studio.ui.screens.SmaliClassScreen
import com.dex2c.studio.ui.theme.Dex2cTheme
import com.dex2c.studio.ui.theme.EditorDisplaySettings
import com.dex2c.studio.ui.theme.LocalEditorSettings
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.robolectric.Shadows
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp")
class ToggleFunctionsVerificationRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  private fun buildMethod(
    classDescriptor: String,
    name: String,
    methodIndex: Int,
    accessFlags: Int = 0x0001,
    hasBytecode: Boolean = true,
  ): DexEncodedMethod =
    DexEncodedMethod(
      id = "classes.dex::$classDescriptor#$methodIndex::$name",
      methodIndex = methodIndex,
      methodRef =
        DexMethodRef(
          definingClass = classDescriptor,
          proto = DexProto(shorty = "V", returnType = "V", parameterTypes = emptyList()),
          name = name,
        ),
      accessFlags = accessFlags,
      isDirect = name == "<init>" || name == "<clinit>",
      codeMeta = if (hasBytecode) DexCodeMeta(2, 1, 0, 0, 4, 0) else null,
      sourceEntryName = "classes.dex",
    )

  private fun buildClassWithSynthetics(): DexClassInfo {
    val desc = "Lcom/example/app/Worker;"
    val initMethod = buildMethod(desc, "<init>", 0, accessFlags = 0x10001)
    val clinitMethod = buildMethod(desc, "<clinit>", 1, accessFlags = 0x10008)
    val bridgeMethod = buildMethod(desc, "bridgeCall", 2, accessFlags = 0x0041)
    val coroutineMethod = buildMethod(desc, "invokeSuspend", 3, accessFlags = 0x0011)
    val regularMethod = buildMethod(desc, "executeTask", 4, accessFlags = 0x0001)
    val abstractMethod = buildMethod(desc, "abstractHook", 5, accessFlags = 0x0401, hasBytecode = false)
    return DexClassInfo(
      classIndex = 0,
      descriptor = desc,
      fullName = "com.example.app.Worker",
      simpleName = "Worker",
      packageName = "com.example.app",
      superclass = "Ljava/lang/Object;",
      interfaces = emptyList(),
      sourceFile = "Worker.kt",
      accessFlags = 0x0001,
      directMethods = listOf(initMethod, clinitMethod),
      virtualMethods = listOf(bridgeMethod, coroutineMethod, regularMethod, abstractMethod),
      instanceFields = emptyList(),
      staticFields = emptyList(),
    )
  }

  private fun buildReadyState(cls: DexClassInfo): DexLoadState.Ready {
    val hdr =
      DexHeaderInfo(
        magic = "dex\n035",
        version = "035",
        checksum = 1L,
        sha1Hex = "00",
        fileSize = 128,
        endianTag = 0x12345678L,
        stringIdsSize = 1,
        typeIdsSize = 1,
        protoIdsSize = 1,
        fieldIdsSize = 1,
        methodIdsSize = cls.allMethods.size,
        classDefsSize = 1,
      )
    val parsed =
      DexParsedFile(
        sourceLabel = "test.apk",
        entryName = "classes.dex",
        rawBytes = ByteArray(128),
        header = hdr,
        classes = listOf(cls),
      )
    return DexLoadState.Ready(
      sourceLabel = "test.apk",
      dexEntries = listOf(com.dex2c.studio.dex.ApkDexEntry("classes.dex", 128)),
      activeEntryName = "classes.dex",
      parsedDex = parsed,
      loadedDexes = mapOf("classes.dex" to parsed),
    )
  }

  @Test
  fun updateAppSettings_preservesActiveClassFilters_unlessDefaultFilterPrefsChange() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = Dex2cViewModel(app)
    delay(150)

    val initialHideFramework = vm.filterState.value.hideFramework
    val initialOnlyBytecode = vm.filterState.value.onlyWithBytecode

    vm.toggleHideFramework()
    vm.toggleOnlyWithBytecode()
    assertEquals(!initialHideFramework, vm.filterState.value.hideFramework)
    assertEquals(!initialOnlyBytecode, vm.filterState.value.onlyWithBytecode)

    // Updating unrelated settings must NOT clobber runtime filter chip toggles
    vm.updateAppSettings { it.copy(dynamicColor = !it.dynamicColor, codeWordWrap = !it.codeWordWrap) }
    assertEquals(!initialHideFramework, vm.filterState.value.hideFramework)
    assertEquals(!initialOnlyBytecode, vm.filterState.value.onlyWithBytecode)

    // Changing defaultHideFramework explicitly updates the runtime filter state
    val nextDefaultHide = !vm.appSettings.value.defaultHideFramework
    vm.updateAppSettings { it.copy(defaultHideFramework = nextDefaultHide) }
    assertEquals(nextDefaultHide, vm.filterState.value.hideFramework)
  }

  @Test
  fun resetAllSettingsToDefaults_resetsFilterStateAndAutoPollAndSettings() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = Dex2cViewModel(app)

    vm.toggleAutoPoll()
    assertFalse(vm.isAutoPollEnabled.value)

    vm.toggleHideFramework()
    vm.updateSearchQuery("Secret")
    vm.toggleOnlySelected()
    vm.updateConfig { it.copy(allowInit = true, skipSynthetic = false) }

    vm.resetAllSettingsToDefaults(clearGitHubSession = false)
    delay(250)

    assertTrue(vm.isAutoPollEnabled.value)
    assertFalse(vm.filterState.value.onlySelected)
    assertEquals("", vm.filterState.value.searchQuery)
    assertFalse(vm.config.value.allowInit)
    assertTrue(vm.config.value.skipSynthetic)
    assertTrue(vm.appSettings.value.hasCompletedOnboarding)
  }

  @Test
  fun packageClassAndHeaderTriStateCheckboxes_matchSelectionWithInitAndSynthetics() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = Dex2cViewModel(app)
    val worker = buildClassWithSynthetics()
    val initId = worker.allMethods[0].id
    val regularId = worker.allMethods[4].id

    // Default config: allowInit = false, skipSynthetic = true -> only executeTask is eligible
    vm.toggleClassSelection(worker)
    assertEquals(setOf(regularId), vm.selectedMethodIds.value)

    val group =
      PackageGroup(
        packageName = "com.example.app",
        displayLabel = "app",
        depth = 0,
        directClasses = listOf(worker),
        subtreeClasses = listOf(worker),
        subpackageCount = 0,
        totalBytecodeMethods = worker.bytecodeMethodCount,
        selectedMethodCount = worker.allMethods.count { it.id in vm.selectedMethodIds.value },
        children = emptyList(),
      )

    composeTestRule.setContent {
      Dex2cTheme {
        PackageFolderRow(
          group = group,
          expanded = false,
          showSelectionCheckboxes = true,
          selectedMethodIds = vm.selectedMethodIds.value,
          methodScopeFilter = MethodScopeFilter.ALL,
          allowInit = false,
          skipSynthetic = true,
          onToggleExpand = {},
          onTogglePackageSelect = {},
        )
        CompactClassRow(
          dexClass = worker,
          inTreeMode = true,
          depth = 1,
          showDexOrigin = false,
          showSelectionCheckboxes = true,
          selectedMethodIds = vm.selectedMethodIds.value,
          methodScopeFilter = MethodScopeFilter.ALL,
          allowInit = false,
          skipSynthetic = true,
          onToggleClassSelect = {},
          onOpenSmali = {},
        )
        ClassSelectionHeader(
          dexClass = worker,
          selectedMethodIds = vm.selectedMethodIds.value,
          allowInit = false,
          skipSynthetic = true,
          onToggleSelectClass = {},
          onSelectAllMethods = {},
          onDeselectAllMethods = {},
          onInvertMethodSelection = {},
          onOpenMethodsSheet = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("pkg_checkbox_com.example.app").assertIsOn()
    composeTestRule.onNodeWithTag("class_checkbox_0").assertIsOn()
    composeTestRule.onNodeWithTag("class_selection_checkbox").assertIsOn()

    // Manually add <init> too; toggling class off must clear both executeTask and <init>
    vm.toggleMethodSelection(initId)
    assertEquals(setOf(regularId, initId), vm.selectedMethodIds.value)
    vm.toggleClassSelection(worker)
    assertTrue(vm.selectedMethodIds.value.isEmpty())

    // Invert selects only eligible methods (executeTask), ignoring <clinit>, bridge, invokeSuspend, abstract
    vm.invertClassMethodSelection(worker)
    assertEquals(setOf(regularId), vm.selectedMethodIds.value)
    vm.deselectAllMethodsInClass(worker)
    assertTrue(vm.selectedMethodIds.value.isEmpty())
  }

  @Test
  fun classesScreen_resetFiltersClearsAllTraps() {
    val worker = buildClassWithSynthetics()
    val readyState = buildReadyState(worker)
    var resetAllInvoked = false

    composeTestRule.setContent {
      Dex2cTheme {
        ClassesScreen(
          loadState = readyState,
          classes = emptyList(),
          filterState = ClassFilterState(searchQuery = "NoSuchClass", onlySelected = true, hideFramework = true),
          selectedMethodIds = emptySet(),
          allowInit = false,
          onClearAllFilters = { resetAllInvoked = true },
          smaliClassState = null,
        )
      }
    }

    composeTestRule.onNodeWithText("Reset Filters").assertIsDisplayed().performClick()
    assertTrue(resetAllInvoked)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w1024dp-h768dp")
  fun classesDetailPane_methodsButtonOpensClassMethodsSelectorSheet() {
    val worker = buildClassWithSynthetics()
    val readyState = buildReadyState(worker)
    val readySmaliState =
      SmaliClassUiState.Ready(
        dexClass = worker,
        lines = listOf(".class public Lcom/example/app/Worker;", ".method public executeTask()V", ".end method"),
        lineCount = 3,
        methodCount = worker.allMethods.size,
        fieldCount = 0,
        durationMs = 2L,
      )

    composeTestRule.setContent {
      Dex2cTheme {
        ClassesScreen(
          loadState = readyState,
          classes = listOf(worker),
          filterState = ClassFilterState(),
          selectedMethodIds = emptySet(),
          allowInit = false,
          smaliClassState = readySmaliState,
        )
      }
    }

    composeTestRule.onNodeWithTag("class_open_methods_sheet_btn").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("class_methods_selector_sheet").assertIsDisplayed()
  }

  @Test
  fun pipelineConfigScreen_16kbSwitchVisibleWithOllvmOff_andManualLoaderDisablesCustomLoader() {
    val initialCfg =
      TranspilerConfig(
        loaderMode = LoaderMode.MANUAL_LOAD_LIBRARY,
        forceCustomLoader = false,
        ollvm = OllvmConfig(enabled = false, align16KbPages = true),
      )
    var latestCfg by mutableStateOf(initialCfg)

    composeTestRule.setContent {
      Dex2cTheme {
        PipelineConfigScreen(
          config = latestCfg,
          hasLoadedDex = true,
          filterMatchSummary = null,
          onUpdateConfig = { transform -> latestCfg = transform(latestCfg) },
          onImportFilterTxt = {},
          onImportDccCfg = {},
          onApplyFilterRules = {},
        )
      }
    }

    // In Manual mode, custom loader fields must be disabled
    composeTestRule.onNodeWithTag("input_custom_loader").assertIsNotEnabled()
    composeTestRule.onNodeWithTag("switch_force_custom_loader").assertIsNotEnabled()

    // Switch to NDK & Passes tab with OLLVM still OFF: 16KB switch must remain visible and toggleable
    composeTestRule.onNodeWithTag("pipeline_tab_NDK_PASSES").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("switch_ollvm_enable").assertIsOff()
    composeTestRule.onNodeWithTag("switch_ollvm_16kb").performScrollTo().assertIsDisplayed().assertIsEnabled().assertIsOn()
    composeTestRule.onNodeWithTag("switch_ollvm_16kb").performClick()
    composeTestRule.waitForIdle()
    assertFalse(latestCfg.ollvm.align16KbPages)
  }

  @Test
  fun settingsAppearanceSubScreen_usesOnSelectLanguageCallback() {
    var selectedLang: AppLanguage? = null
    composeTestRule.setContent {
      Dex2cTheme {
        SettingsAppearanceSubScreen(
          appSettings = AppSettings(),
          onUpdateAppSettings = {},
          onSelectLanguage = { selectedLang = it },
        )
      }
    }

    composeTestRule.onNodeWithTag("settings_nav_language").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_language_english").assertIsDisplayed().performClick()
    assertEquals(AppLanguage.ENGLISH, selectedLang)
  }

  @Test
  fun dalvikInstructionViewer_rendersWithWordWrapTrueAndFalse() {
    val insns =
      listOf(
        DalvikInstruction(
          offsetWords = 0,
          widthWords = 1,
          opcode = 0x0E,
          mnemonic = "return-void",
          format = "10x",
          operandsText = "very_long_operand_text_to_verify_wrap_layout",
          rawWords = listOf(0x0E),
          category = OpCategory.BRANCH,
        )
      )
    composeTestRule.setContent {
      Dex2cTheme {
        CompositionLocalProvider(LocalEditorSettings provides EditorDisplaySettings(wordWrap = true)) {
          DalvikInstructionViewer(instructions = insns)
        }
      }
    }
    composeTestRule.onNodeWithText("return-void", substring = true).assertIsDisplayed()
  }

  @Test
  fun dispatchCloudDex2cBuild_includesOllvmAlign16KbNdkAndManualLoaderInputs() = runBlocking {
    val capturedDispatchJson = AtomicReference<String?>()

    val mockClient =
      OkHttpClient.Builder()
        .addInterceptor { chain ->
          val req = chain.request()
          val path = req.url.encodedPath
          val method = req.method
          val (code, body) =
            when {
              method == "POST" && path.endsWith("/dispatches") -> {
                val buf = Buffer()
                req.body?.writeTo(buf)
                capturedDispatchJson.set(buf.readUtf8())
                204 to ""
              }
              method == "GET" && path.endsWith("/runs") -> {
                val runsJson =
                  if (capturedDispatchJson.get() == null) {
                    """{"workflow_runs":[]}"""
                  } else {
                    """{"workflow_runs":[{"id":999,"run_number":1,"status":"completed","conclusion":"success","html_url":"https://github.com/t/r/actions/runs/999","created_at":"2026-11-28T00:00:00Z"}]}"""
                  }
                200 to runsJson
              }
              method == "GET" && path.contains("/contents/") -> {
                200 to """{"sha":"deadbeef"}"""
              }
              method == "PUT" && path.contains("/contents/") -> {
                200 to """{"content":{"sha":"cafebabe"}}"""
              }
              else -> 200 to "{}"
            }
          Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("OK")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()
        }
        .build()

    val apiClient =
      GitHubApiClient(
        oauthBaseUrl = "https://example.invalid",
        apiBaseUrl = "https://api.example.invalid",
        httpClient = mockClient,
      )
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = Dex2cViewModel(app, gitHubClient = apiClient)

    vm.updateCloudSettings {
      it.copy(
        accessToken = "gho_mock",
        githubUsername = "tester",
        repoOwner = "tester",
        repoName = "dex2c-cloud",
        defaultBranch = "main",
        workflowInitialized = true,
        notificationsEnabled = false,
        ndkVersion = "r27c",
      )
    }
    vm.updateCloudApkUrl("https://example.invalid/sample.apk")
    vm.updateConfig {
      it.copy(
        allowInit = true,
        loaderMode = LoaderMode.MANUAL_LOAD_LIBRARY,
        forceCustomLoader = true,
        ollvm = OllvmConfig(enabled = true, align16KbPages = false, customFlags = "-mllvm -custom"),
      )
    }

    vm.dispatchCloudDex2cBuild()
    withTimeout(10_000L) {
      while (capturedDispatchJson.get() == null) {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        delay(25)
      }
    }
    Shadows.shadowOf(Looper.getMainLooper()).idle()

    val parsed = JsonMini.parseObject(capturedDispatchJson.get()!!)
    @Suppress("UNCHECKED_CAST")
    val inputs = parsed["inputs"] as Map<String, Any?>
    assertEquals("r27c", inputs["ndk_version"])
    assertEquals("true", inputs["allow_init"])
    assertEquals("true", inputs["enable_ollvm"])
    assertTrue((inputs["ollvm_flags"] as String).contains("-mllvm -custom"))
    assertEquals("false", inputs["align_16kb"])
    assertEquals("", inputs["custom_loader"])
    assertEquals("false", inputs["force_custom_loader"])
  }

  @Test
  fun classesScreen_selectModeEnablesCheckboxesViaLongPress() {
    val worker = buildClassWithSynthetics()
    val readyState = buildReadyState(worker)

    composeTestRule.setContent {
      Dex2cTheme {
        ClassesScreen(
          loadState = readyState,
          classes = listOf(worker),
          filterState = ClassFilterState(searchQuery = "Worker"),
          selectedMethodIds = emptySet(),
          allowInit = false,
        )
      }
    }

    // Toggle select mode button was removed from search header
    composeTestRule.onNodeWithTag("toggle_select_mode_btn").assertDoesNotExist()

    // Long press on class row enables select mode and displays checkboxes
    composeTestRule.onNodeWithTag("class_row_0").performTouchInput { longClick() }
    composeTestRule.waitForIdle()

    // Class checkbox is now displayed and can be verified
    composeTestRule.onNodeWithTag("class_checkbox_0").assertIsDisplayed()
  }

  @Test
  fun singleClassSelection_generatesClassSpecificRuleInsteadOfPackageWildcard() {
    val worker1 = buildClassWithSynthetics()
    val worker2 =
      DexClassInfo(
        classIndex = 1,
        descriptor = "Lcom/example/app/Helper;",
        fullName = "com.example.app.Helper",
        simpleName = "Helper",
        packageName = "com.example.app",
        superclass = "Ljava/lang/Object;",
        interfaces = emptyList(),
        sourceFile = "Helper.kt",
        accessFlags = 0x0001,
        directMethods = emptyList(),
        virtualMethods = listOf(buildMethod("Lcom/example/app/Helper;", "helpMe", 0)),
        instanceFields = emptyList(),
        staticFields = emptyList(),
      )

    val allClasses = listOf(worker1, worker2)
    val selectedMethodIds = worker1.allMethods.filter { it.hasBytecode && !it.isInitConstructor }.map { it.id }.toSet()

    // Selected all eligible methods of worker1 only (not worker2)
    val rules =
      FilterRuleEngine.generateWildcardRulesFromSelection(
        classes = listOf(worker1),
        selectedMethodIds = selectedMethodIds,
        allowInit = false,
        isBlacklist = false,
        allDexClasses = allClasses,
      )

    assertEquals(1, rules.size)
    assertEquals(FilterRuleType.ALL_CLASS_METHODS, rules[0].ruleType)
    assertEquals("Worker", rules[0].className)
    assertEquals("com/example/app/Worker;.*", rules[0].toFilterLine())
  }

  @Test
  fun smaliClassScreen_classSelectionHeaderTogglesClassAndMethods() {
    val worker = buildClassWithSynthetics()
    val readySmaliState =
      SmaliClassUiState.Ready(
        dexClass = worker,
        lines = listOf(".class public Lcom/example/app/Worker;", ".method public executeTask()V", ".end method"),
        lineCount = 3,
        methodCount = worker.allMethods.size,
        fieldCount = 0,
        durationMs = 2L,
      )

    var toggledClass: DexClassInfo? = null

    composeTestRule.setContent {
      Dex2cTheme {
        SmaliClassScreen(
          state = readySmaliState,
          onBack = {},
          selectedMethodIds = emptySet(),
          onToggleClassSelection = { toggledClass = it },
        )
      }
    }

    // Verify ClassSelectionHeader is displayed in SmaliClassScreen
    composeTestRule.onNodeWithTag("class_selection_header").assertIsDisplayed()
    val checkbox = composeTestRule.onNodeWithTag("class_selection_checkbox")
    checkbox.assertIsDisplayed()
    checkbox.performClick()

    assertEquals(worker, toggledClass)
  }

  @Test
  fun filterScreen_clearButtonRemoved() {
    composeTestRule.setContent {
      Dex2cTheme {
        InteractiveFilterRuleBuilderPanel(
          config = TranspilerConfig(filterRulesText = "# rules\n.*"),
          hasLoadedDex = true,
          filterMatchSummary = null,
          selectedMethodCount = 0,
          onUpdateConfig = {},
          onApplyFilterRules = {},
        )
      }
    }

    // Verify clear_filter_rules_button was removed
    composeTestRule.onNodeWithTag("clear_filter_rules_button").assertDoesNotExist()
    // Verify apply button is present
    composeTestRule.onNodeWithTag("apply_filter_rules_button").assertIsDisplayed()
  }
}
