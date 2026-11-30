package com.dex2c.studio.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.dex2c.studio.cloud.GitHubApiClient
import com.dex2c.studio.cloud.GitHubWorkflowStep
import com.dex2c.studio.dex.DexClassInfo
import com.dex2c.studio.dex.DexCodeMeta
import com.dex2c.studio.dex.DexEncodedMethod
import com.dex2c.studio.dex.DexMethodRef
import com.dex2c.studio.dex.DexMethodStructuralMeta
import com.dex2c.studio.dex.DexProto
import com.dex2c.studio.transpiler.TranspilerConfig
import com.dex2c.studio.ui.MethodInspectionState
import com.dex2c.studio.ui.components.BatchActionBar
import com.dex2c.studio.ui.components.FilterRustEditor
import com.dex2c.studio.ui.components.InteractiveFilterRuleBuilderPanel
import com.dex2c.studio.ui.components.formatDisplaySteps
import com.dex2c.studio.ui.screens.MethodDetailScreen
import com.dex2c.studio.ui.theme.Dex2cTheme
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
class UiEnhancementsRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun testFormatDisplayStepsHidesLogStepOnSuccessAndMovesToEndOnFailure() {
    val steps = listOf(
      GitHubWorkflowStep("Set up job", "completed", "success"),
      GitHubWorkflowStep("Checkout Private Workspace", "completed", "success"),
      GitHubWorkflowStep("Compile codehasan/dex2c", "completed", "success"),
      GitHubWorkflowStep("Align & Auto-Sign Output APK", "completed", "success"),
      GitHubWorkflowStep("Upload Signed Dex2C APK Artifact", "completed", "success"),
      GitHubWorkflowStep("Upload Dex2C Build Log", "completed", "skipped"),
      GitHubWorkflowStep("Post Setup", "completed", "success"),
      GitHubWorkflowStep("Complete job", "completed", "success"),
    )

    // Build succeeded: Upload Dex2C Build Log, Post Setup, and Complete job must be filtered
    val successDisplay = formatDisplaySteps(steps, isSuccess = true)
    assertEquals(5, successDisplay.size)
    assertFalse(successDisplay.any { it.name.contains("upload dex2c build log", ignoreCase = true) })
    assertFalse(successDisplay.any { it.name.startsWith("Post ", ignoreCase = true) || it.name.equals("Complete job", ignoreCase = true) })

    // Build failed: Upload Dex2C Build Log must be at the very end, Post & Complete job filtered
    val failureSteps = listOf(
      GitHubWorkflowStep("Set up job", "completed", "success"),
      GitHubWorkflowStep("Run codehasan/dex2c Compilation", "completed", "failure"),
      GitHubWorkflowStep("Upload Dex2C Build Log", "completed", "success"),
      GitHubWorkflowStep("Post Setup", "completed", "success"),
      GitHubWorkflowStep("Complete job", "completed", "success"),
    )
    val failureDisplay = formatDisplaySteps(failureSteps, isSuccess = false)
    assertEquals(3, failureDisplay.size)
    assertEquals("Upload Dex2C Build Log", failureDisplay.last().name)
    assertFalse(failureDisplay.any { it.name.startsWith("Post ", ignoreCase = true) })
  }

  @Test
  fun testAwsS3XmlErrorDetection() {
    val client = GitHubApiClient()
    val s3ErrorXml = """
      <?xml version="1.0" encoding="utf-8"?>
      <Error><Code>InvalidArgument</Code><Message>Only one auth mechanism allowed; only the X-Amz-Algorithm query parameter, Signature query string parameter or the Authorization header should be specified</Message></Error>
    """.trimIndent()
    assertTrue(client.isAwsS3XmlError(s3ErrorXml))

    val normalLog = "Starting Dex2C build...\nCompiled 45 classes cleanly.\nDone."
    assertFalse(client.isAwsS3XmlError(normalLog))
  }

  @Test
  fun testBatchActionBarOnlyShowsCountAndFilterButtons() {
    composeTestRule.setContent {
      Dex2cTheme {
        BatchActionBar(
          selectedCount = 3,
          onFilterSelected = {},
          onClearSelection = {},
        )
      }
    }

    composeTestRule.onNodeWithText("3 sel").assertIsDisplayed()
    composeTestRule.onNodeWithTag("batch_add_to_filter_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("batch_clear_btn").assertIsDisplayed()

    // Select All, Deselect, Invert must not exist
    composeTestRule.onNodeWithTag("batch_select_all_btn").assertDoesNotExist()
    composeTestRule.onNodeWithTag("batch_deselect_all_btn").assertDoesNotExist()
    composeTestRule.onNodeWithTag("batch_invert_selection_btn").assertDoesNotExist()
  }

  @Test
  fun testFilterRustEditorOnlyShowsEditButtonAndHidesRustBadge() {
    composeTestRule.setContent {
      Dex2cTheme {
        FilterRustEditor(
          filterText = "com/example/MyClass\n[broken_regex",
          onFilterTextChanged = {},
          wordWrap = true,
        )
      }
    }

    composeTestRule.onNodeWithTag("filter_bulk_edit_button").assertIsDisplayed()
    composeTestRule.onNodeWithText("⚡ Rust Engine").assertDoesNotExist()
    composeTestRule.onNodeWithText("1 invalid").assertIsDisplayed()
    composeTestRule.onNodeWithTag("filter_search_toggle").assertDoesNotExist()
    composeTestRule.onNodeWithTag("filter_undo_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("filter_redo_button").assertDoesNotExist()
  }

  @Test
  fun testInteractiveFilterRuleBuilderPanelShowsDynamicTargetPackage() {
    composeTestRule.setContent {
      Dex2cTheme {
        InteractiveFilterRuleBuilderPanel(
          config = TranspilerConfig(),
          hasLoadedDex = true,
          filterMatchSummary = null,
          selectedMethodCount = 0,
          onUpdateConfig = {},
          onApplyFilterRules = {},
          targetPackageName = "com.sample.dynamictarget",
        )
      }
    }

    composeTestRule.onNodeWithText("Target: com.sample.dynamictarget.*").assertIsDisplayed()
    composeTestRule.onNodeWithTag("preset_target_package").assertIsDisplayed()
  }

  private fun buildJavaMethodInspection(
    classDescriptor: String,
    simpleName: String,
    fullName: String,
    methodName: String,
    proto: DexProto,
    paramNames: List<String>,
    decompiledJava: String,
  ): MethodInspectionState {
    val method =
      DexEncodedMethod(
        id = "classes.dex::$classDescriptor#0",
        methodIndex = 0,
        methodRef = DexMethodRef(definingClass = classDescriptor, proto = proto, name = methodName),
        accessFlags = 0x0001,
        isDirect = false,
        codeMeta = DexCodeMeta(2, 1 + proto.parameterTypes.size, 0, 0, 4, 0),
        sourceEntryName = "classes.dex",
      )
    val dexClass =
      DexClassInfo(
        classIndex = 0,
        descriptor = classDescriptor,
        fullName = fullName,
        simpleName = simpleName,
        packageName = "com.example",
        superclass = "Ljava/lang/Object;",
        interfaces = emptyList(),
        sourceFile = "$simpleName.java",
        accessFlags = 0x0001,
        staticFields = emptyList(),
        instanceFields = emptyList(),
        directMethods = emptyList(),
        virtualMethods = listOf(method),
      )
    return MethodInspectionState(
      method = method,
      dexClass = dexClass,
      instructions = emptyList(),
      tryBlocks = emptyList(),
      transpiledC = "void Java_stub(JNIEnv* env, jobject thiz) {}",
      structuralMeta =
        DexMethodStructuralMeta(
          methodIndex = 0,
          codeItemOffset = 0,
          debugInfoOffset = 0,
          classAnnotationsOffset = 0,
          staticValuesOffset = 0,
          parameterNames = paramNames,
          debugLines = emptyList(),
          classAnnotations = emptyList(),
          methodAnnotations = emptyList(),
          staticValuesPreview = emptyList(),
          sourceFile = "$simpleName.java",
        ),
      decompiledJava = decompiledJava,
    )
  }

  @Test
  fun testMethodDetailScreenJavaTabDisplaysAndCopiesDecompiledJava() {
    val sampleJava =
      """
      public boolean checkAccess(int code) {
          if (code == 42) {
              return true;
          }
          return false;
      }
      """.trimIndent()
    val inspection =
      buildJavaMethodInspection(
        classDescriptor = "Lcom/example/Guard;",
        simpleName = "Guard",
        fullName = "com.example.Guard",
        methodName = "checkAccess",
        proto = DexProto(shorty = "ZI", returnType = "Z", parameterTypes = listOf("I")),
        paramNames = listOf("code"),
        decompiledJava = sampleJava,
      )

    var copied = ""
    composeTestRule.setContent {
      Dex2cTheme {
        MethodDetailScreen(
          inspection = inspection,
          isSelected = false,
          onToggleSelect = {},
          onCopyCCode = { copied = it },
          onBack = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("tab_method_java").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("java_code_viewer").assertIsDisplayed()
    composeTestRule.onNodeWithText("public boolean checkAccess(int code) {", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("method_copy_c_btn").performClick()
    assertEquals(sampleJava, copied)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w840dp-h900dp")
  fun testMethodDetailScreenWideLayoutDisplaysJavaSegmentedTab() {
    val sampleJava = "public void ping() {\n    System.out.println(\"pong\");\n}"
    val inspection =
      buildJavaMethodInspection(
        classDescriptor = "Lcom/example/WideHost;",
        simpleName = "WideHost",
        fullName = "com.example.WideHost",
        methodName = "ping",
        proto = DexProto(shorty = "V", returnType = "V", parameterTypes = emptyList()),
        paramNames = emptyList(),
        decompiledJava = sampleJava,
      )

    composeTestRule.setContent {
      Dex2cTheme {
        MethodDetailScreen(
          inspection = inspection,
          isSelected = false,
          onToggleSelect = {},
          onCopyCCode = {},
          onBack = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("tab_method_java_wide").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("java_code_viewer").assertIsDisplayed()
    composeTestRule.onNodeWithText("public void ping() {", substring = true).assertIsDisplayed()
  }

  @Test
  fun testHomeScreenHidesRustNativeBadgeAndRespectsThemeMode() {
    val header =
      com.dex2c.studio.dex.DexHeaderInfo(
        magic = "dex\n035\u0000",
        version = "035",
        checksum = 1L,
        sha1Hex = "00",
        fileSize = 2048,
        endianTag = 0x12345678L,
        stringIdsSize = 12,
        typeIdsSize = 6,
        protoIdsSize = 4,
        fieldIdsSize = 3,
        methodIdsSize = 5,
        classDefsSize = 2,
      )
    val parsed =
      com.dex2c.studio.dex.DexParsedFile(
        sourceLabel = "sample.apk",
        entryName = "classes.dex",
        rawBytes = ByteArray(0),
        header = header,
        classes = emptyList(),
      )
    val readyState =
      com.dex2c.studio.ui.DexLoadState.Ready(
        sourceLabel = "sample.apk",
        dexEntries = listOf(com.dex2c.studio.dex.ApkDexEntry("classes.dex", 2048)),
        activeEntryName = "classes.dex",
        parsedDex = parsed,
        loadedDexes = mapOf("classes.dex" to parsed),
      )

    composeTestRule.setContent {
      Dex2cTheme(themeMode = com.dex2c.studio.data.AppThemeMode.LIGHT) {
        com.dex2c.studio.ui.screens.HomeScreen(
          loadState = readyState,
          selectedMethodCount = 3,
          recentFiles = emptyList(),
          onOpenPicker = {},
          onSelectRecent = {},
          onAutoSelectAppMethods = {},
          onClearSelection = {},
          onNavigateToClasses = {},
        )
      }
    }

    composeTestRule.onNodeWithText("sample.apk").assertIsDisplayed()
    composeTestRule.onNodeWithText("⚡ Rust Native").assertDoesNotExist()
    composeTestRule.onNodeWithTag("open_dex_apk_button").assertIsDisplayed()
  }

  @Test
  fun testSettingsHubSummariesFixStaleLabels() {
    composeTestRule.setContent {
      Dex2cTheme {
        com.dex2c.studio.ui.screens.SettingsScreen(
          appSettings = com.dex2c.studio.data.AppSettings(),
          cloudSettings = com.dex2c.studio.cloud.CloudSettings(notificationsEnabled = false),
          transpilerConfig = TranspilerConfig(),
          recentHistoryCount = 2,
          savedFilterProfileCount = 3,
          hasNotificationPermission = true,
          onUpdateAppSettings = {},
          onUpdateCloudSettings = {},
          onToggleNotifications = {},
          onRequestNotificationPermission = {},
          onSyncWorkflowToRepo = {},
          onStartDeviceLogin = {},
          onSignOutGitHub = {},
          onOpenGitHubAppSettings = {},
          onGoToPipelineConfig = {},
          onClearRecentHistory = {},
          onResetAllSettings = {},
          onCopyText = {},
          onBack = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("12sp • Default • Scroll • 2500L").assertIsDisplayed()
    composeTestRule.onNodeWithText("All Classes • Auto-Select Method Limit 32").assertIsDisplayed()
    composeTestRule.onNodeWithText("Disabled").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_hub_list").performScrollToNode(hasTestTag("settings_hub_row_storage_reset"))
    composeTestRule.onNodeWithText("2 recent • 3 filter profiles").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_hub_list").performScrollToNode(hasTestTag("settings_hub_row_about"))
    composeTestRule.onNodeWithText("Rust/Androguard • DEX 035–041", substring = true).assertIsDisplayed()
  }

  @Test
  fun testSettingsCodeEditorLineCapDialogSelects10000() {
    var updatedCap = 2500
    composeTestRule.setContent {
      Dex2cTheme {
        com.dex2c.studio.ui.screens.SettingsCodeEditorSubScreen(
          appSettings = com.dex2c.studio.data.AppSettings(maxCodePreviewLines = updatedCap),
          onUpdateAppSettings = { transform ->
            updatedCap = transform(com.dex2c.studio.data.AppSettings(maxCodePreviewLines = updatedCap)).maxCodePreviewLines
          },
        )
      }
    }

    composeTestRule.onNodeWithTag("settings_nav_code_line_cap").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_code_line_cap_2500").assertIsSelected()
    composeTestRule.onNodeWithTag("settings_code_line_cap_10000").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(10000, updatedCap)
  }

  @Test
  fun testSettingsNdkSigningDialogsPreselectDefaultsAndRegenerateKeystore() {
    var regeneratedCount = 0
    composeTestRule.setContent {
      Dex2cTheme {
        com.dex2c.studio.ui.screens.SettingsNdkSigningSubScreen(
          cloudSettings = com.dex2c.studio.cloud.CloudSettings(),
          onUpdateCloudSettings = {},
          onRegenerateDebugKeystore = { regeneratedCount++ },
        )
      }
    }

    composeTestRule.onNodeWithText("45 MB").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_upload_limit_45").assertIsSelected()
    composeTestRule.onNodeWithTag("nested_back_btn").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("6s").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_poll_interval_6").assertIsSelected()
    composeTestRule.onNodeWithTag("nested_back_btn").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("settings_regenerate_keystore_btn").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("confirm_regenerate_keystore_btn").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, regeneratedCount)
  }

  @Test
  fun testSettingsStorageResetClearsFilterProfiles() {
    var clearedProfiles = 0
    composeTestRule.setContent {
      Dex2cTheme {
        com.dex2c.studio.ui.screens.SettingsStorageResetSubScreen(
          recentHistoryCount = 1,
          isGitHubSignedIn = false,
          onClearRecentHistory = {},
          onResetAllSettings = {},
          savedFilterProfileCount = 4,
          onClearFilterProfiles = { clearedProfiles++ },
        )
      }
    }

    composeTestRule.onNodeWithTag("settings_filter_profiles_count").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("4 profiles").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_clear_filter_profiles_btn").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("confirm_clear_filter_profiles_btn").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, clearedProfiles)
  }

  @Test
  fun testSettingsAboutSubScreenHidesEmojisAndCopiesDiagnostics() {
    var copiedDiagnostics = ""
    composeTestRule.setContent {
      Dex2cTheme {
        com.dex2c.studio.ui.screens.SettingsAboutSubScreen(
          appSettings = com.dex2c.studio.data.AppSettings(),
          transpilerConfig = TranspilerConfig(),
          onCopyText = { copiedDiagnostics = it },
        )
      }
    }

    composeTestRule.onNodeWithText("Application & Engine").assertIsDisplayed()
    composeTestRule.onNodeWithText("⚡", substring = true).assertDoesNotExist()
    composeTestRule.onNodeWithTag("settings_about_list").performScrollToNode(hasText("Java Decompiler"))
    composeTestRule.onNodeWithText("Java Decompiler").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_about_list").performScrollToNode(hasText("Local APK Signer"))
    composeTestRule.onNodeWithText("Local APK Signer").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_about_list").performScrollToNode(hasTestTag("settings_copy_diagnostics_btn"))
    composeTestRule.onNodeWithTag("settings_copy_diagnostics_btn").performClick()
    composeTestRule.waitForIdle()
    assertTrue(copiedDiagnostics.contains("Dex2C Studio Diagnostics"))
    assertTrue(copiedDiagnostics.contains("DEX Engine:"))
  }

  @Test
  fun testDownloadedApkManagerAndIconHighDpiResolution() {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
    val dir = com.dex2c.studio.apk.DownloadedApkManager.ensureDirectoryExists(context)
    assertTrue(dir.exists())

    val testBytes = "PK\u0003\u0004dummy_apk_bytes".toByteArray()
    val savedFile = com.dex2c.studio.apk.DownloadedApkManager.savePatchedApk(context, "test-patched.apk", testBytes)
    assertTrue(savedFile.exists())
    assertEquals("test-patched.apk", savedFile.name)

    val list = com.dex2c.studio.apk.DownloadedApkManager.listDownloadedApks(context)
    assertTrue(list.any { it.fileName == "test-patched.apk" })

    assertTrue(com.dex2c.studio.apk.DownloadedApkManager.deleteApk(savedFile))
    assertFalse(savedFile.exists())

    val drawable = android.graphics.drawable.ColorDrawable(android.graphics.Color.RED)
    val highDpiBitmap = com.dex2c.studio.apk.InstalledAppRepository.drawableToBitmap(drawable, 192)
    assertEquals(192, highDpiBitmap.width)
    assertEquals(192, highDpiBitmap.height)
  }

  @Test
  fun testOfflineModeNotificationDispatch() {
    val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
    org.robolectric.Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    val dispatched = com.dex2c.studio.cloud.CloudBuildNotifier.notifyOfflineMode(app)
    assertTrue(dispatched)
  }
}
