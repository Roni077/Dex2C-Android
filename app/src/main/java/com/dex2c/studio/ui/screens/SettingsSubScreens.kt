package com.dex2c.studio.ui.screens

import android.content.Context
import android.os.Build
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dex2c.studio.BuildConfig
import com.dex2c.studio.R
import com.dex2c.studio.apk.ApkSigningKeystore
import com.dex2c.studio.apk.DebugKeystoreStatus
import com.dex2c.studio.cloud.CloudSettings
import com.dex2c.studio.cloud.CloudSigningMode
import com.dex2c.studio.cloud.Dex2cWorkflowGenerator
import com.dex2c.studio.cloud.SUPPORTED_JDK_VERSIONS
import com.dex2c.studio.cloud.SUPPORTED_NDK_VERSIONS
import com.dex2c.studio.data.AppIconManager
import com.dex2c.studio.data.AppIconStyle
import com.dex2c.studio.data.AppLanguage
import com.dex2c.studio.data.AppSettings
import com.dex2c.studio.data.AppThemeMode
import com.dex2c.studio.data.CURATED_ACCENT_PRESETS
import com.dex2c.studio.data.EditorEngineType
import com.dex2c.studio.data.SmaliSyntaxTheme
import com.dex2c.studio.data.normalizeHexColor
import com.dex2c.studio.nativeengine.DexNativeEngine
import com.dex2c.studio.transpiler.TranspilerConfig
import com.dex2c.studio.ui.components.AccentColorPickerSection
import com.dex2c.studio.ui.components.ExpressiveMotion
import com.dex2c.studio.ui.components.SyntaxCodeViewer
import com.dex2c.studio.ui.components.TagPill
import com.dex2c.studio.ui.components.expressivePressScale
import com.dex2c.studio.ui.theme.LocalIsDarkTheme
import com.dex2c.studio.ui.theme.LocalMonoTextStyles
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ------------------------------------------------------------------------------------------------
// REUSABLE COMPONENTS & DIALOGS
// ------------------------------------------------------------------------------------------------

@Composable
fun SettingsNavRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  badgeText: String? = null,
  onClick: () -> Unit,
  testTag: String? = null,
) {
  val interactionSource = remember { MutableInteractionSource() }
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    modifier =
      Modifier.fillMaxWidth()
        .expressivePressScale(interactionSource)
        .clip(MaterialTheme.shapes.medium)
        .clickable(interactionSource = interactionSource, indication = ripple(), onClick = onClick)
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
  ) {
    Row(
      modifier = Modifier.padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.size(40.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
        }
      }
      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
          if (badgeText != null) {
            TagPill(text = badgeText)
          }
        }
        Spacer(Modifier.height(2.dp))
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = "Open $title",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}

@Composable
fun <T> SettingsSingleChoiceDialog(
  title: String,
  items: List<T>,
  selectedItem: T,
  itemLabel: @Composable (T) -> String,
  itemSummary: (@Composable (T) -> String)? = null,
  itemIcon: (@Composable (T) -> ImageVector)? = null,
  testTagPrefix: String,
  testTagSuffix: (T) -> String,
  onSelect: (T) -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(28.dp),
    title = {
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        items.forEach { item ->
          val isSelected = item == selectedItem
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                  onSelect(item)
                  onDismiss()
                }
                .padding(vertical = 8.dp, horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (itemIcon != null) {
              val icon = itemIcon(item)
              Surface(
                shape = RoundedCornerShape(10.dp),
                color =
                  if (isSelected) MaterialTheme.colorScheme.primaryContainer
                  else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor =
                  if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(34.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
                }
              }
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = itemLabel(item),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
              )
              if (itemSummary != null) {
                Text(
                  text = itemSummary(item),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            RadioButton(
              selected = isSelected,
              onClick = {
                onSelect(item)
                onDismiss()
              },
              modifier =
                Modifier.minimumInteractiveComponentSize().testTag("${testTagPrefix}_${testTagSuffix(item)}"),
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("nested_back_btn"),
      ) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@Composable
fun AppLauncherIconDialog(
  currentStyle: AppIconStyle,
  onSelect: (AppIconStyle) -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(28.dp),
    title = {
      Text(
        text = stringResource(R.string.settings_select_icon),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AppIconStyle.entries.forEach { style ->
          val isSelected = style == currentStyle
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                  onSelect(style)
                  onDismiss()
                }
                .padding(vertical = 8.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
              border =
                BorderStroke(
                  width = if (isSelected) 2.dp else 1.dp,
                  color =
                    if (isSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                ),
              modifier = Modifier.size(46.dp),
            ) {
              Image(
                painter = painterResource(id = style.previewRes),
                contentDescription = stringResource(style.labelRes),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                  stringResource(style.labelRes),
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                )
                if (style == AppIconStyle.DEFAULT) {
                  TagPill(
                    text = "Default",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                }
              }
              Text(
                text = stringResource(style.descriptionRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            RadioButton(
              selected = isSelected,
              onClick = {
                onSelect(style)
                onDismiss()
              },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("settings_app_icon_${style.name}"),
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.testTag("nested_back_btn")) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

// ------------------------------------------------------------------------------------------------
// 1. APPEARANCE SUB-SCREEN
// ------------------------------------------------------------------------------------------------

@Composable
fun SettingsAppearanceSubScreen(
  appSettings: AppSettings,
  onUpdateAppSettings: ((AppSettings) -> AppSettings) -> Unit,
  onSelectLanguage: ((AppLanguage) -> Unit)? = null,
) {
  val context = LocalContext.current
  var showThemeDialog by rememberSaveable { mutableStateOf(false) }
  var showIconDialog by rememberSaveable { mutableStateOf(false) }
  var showLanguageDialog by rememberSaveable { mutableStateOf(false) }

  val colorSourceLabel =
    if (appSettings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      stringResource(R.string.onboarding_dynamic_wallpaper)
    } else {
      CURATED_ACCENT_PRESETS.firstOrNull {
        it.hex.equals(appSettings.accentSeedHex, ignoreCase = true)
      }?.name ?: normalizeHexColor(appSettings.accentSeedHex)
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("settings_appearance_list"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      SettingsNavRow(
        icon = Icons.Rounded.Palette,
        title = stringResource(R.string.settings_nav_theme),
        subtitle = "${stringResource(appSettings.themeMode.labelRes)} • $colorSourceLabel",
        onClick = { showThemeDialog = true },
        testTag = "settings_nav_theme",
      )
    }
    item {
      SettingsNavRow(
        icon = Icons.Rounded.AutoAwesome,
        title = stringResource(R.string.settings_nav_app_icon),
        subtitle = stringResource(appSettings.appIconStyle.labelRes),
        onClick = { showIconDialog = true },
        testTag = "settings_nav_app_icon",
      )
    }
    item {
      SettingsNavRow(
        icon = Icons.Rounded.Translate,
        title = stringResource(R.string.settings_nav_language),
        subtitle = stringResource(appSettings.appLanguage.displayNameRes),
        onClick = { showLanguageDialog = true },
        testTag = "settings_nav_language",
      )
    }
    item {
      SubScreenCard(title = stringResource(R.string.settings_card_dynamic_colors), icon = Icons.Rounded.AutoAwesome) {
        val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        SettingsToggleRow(
          title = stringResource(R.string.settings_dynamic_palette),
          subtitle =
            if (supportsDynamic) stringResource(R.string.settings_dynamic_palette_desc)
            else stringResource(R.string.settings_dynamic_palette_unavailable),
          checked = appSettings.dynamicColor,
          enabled = supportsDynamic,
          onCheckedChange = { enabled -> onUpdateAppSettings { it.copy(dynamicColor = enabled) } },
          testTag = "settings_dynamic_color_switch",
        )
      }
    }
    item {
      SubScreenCard(title = stringResource(R.string.settings_card_custom_accent), icon = Icons.Rounded.ColorLens) {
        AccentColorPickerSection(
          selectedHex = appSettings.accentSeedHex,
          enabled = !appSettings.dynamicColor || Build.VERSION.SDK_INT < Build.VERSION_CODES.S,
          onSelectHex = { hex -> onUpdateAppSettings { it.copy(accentSeedHex = hex, dynamicColor = false) } },
        )
      }
    }
  }

  if (showThemeDialog) {
    SettingsSingleChoiceDialog(
      title = stringResource(R.string.settings_select_theme),
      items = AppThemeMode.entries,
      selectedItem = appSettings.themeMode,
      itemLabel = { stringResource(it.labelRes) },
      itemSummary = { stringResource(it.summaryRes) },
      itemIcon = { mode ->
        when (mode) {
          AppThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
          AppThemeMode.LIGHT -> Icons.Rounded.LightMode
          AppThemeMode.DARK -> Icons.Rounded.DarkMode
          AppThemeMode.AMOLED -> Icons.Rounded.Contrast
        }
      },
      testTagPrefix = "settings_theme",
      testTagSuffix = { it.name },
      onSelect = { mode -> onUpdateAppSettings { it.copy(themeMode = mode) } },
      onDismiss = { showThemeDialog = false },
    )
  }

  if (showIconDialog) {
    AppLauncherIconDialog(
      currentStyle = appSettings.appIconStyle,
      onSelect = { style ->
        onUpdateAppSettings { it.copy(appIconStyle = style) }
        AppIconManager.setAppIcon(context, style)
      },
      onDismiss = { showIconDialog = false },
    )
  }

  if (showLanguageDialog) {
    SettingsSingleChoiceDialog(
      title = stringResource(R.string.settings_select_language),
      items = AppLanguage.entries,
      selectedItem = appSettings.appLanguage,
      itemLabel = { stringResource(it.displayNameRes) },
      itemSummary = {
        when (it) {
          AppLanguage.SYSTEM -> stringResource(R.string.theme_mode_system_desc)
          AppLanguage.ENGLISH -> stringResource(R.string.settings_language_english_desc)
        }
      },
      itemIcon = { Icons.Rounded.Translate },
      testTagPrefix = "settings_language",
      testTagSuffix = { it.name.lowercase() },
      onSelect = { lang ->
        if (onSelectLanguage != null) {
          onSelectLanguage(lang)
        } else {
          onUpdateAppSettings { it.copy(appLanguage = lang) }
        }
      },
      onDismiss = { showLanguageDialog = false },
    )
  }
}

// ------------------------------------------------------------------------------------------------
// 2. CODE EDITOR SUB-SCREEN
// ------------------------------------------------------------------------------------------------

@Composable
fun SettingsCodeEditorSubScreen(
  appSettings: AppSettings,
  onUpdateAppSettings: ((AppSettings) -> AppSettings) -> Unit,
) {
  var showEngineDialog by rememberSaveable { mutableStateOf(false) }
  var showSyntaxThemeDialog by rememberSaveable { mutableStateOf(false) }
  var showLineCapDialog by rememberSaveable { mutableStateOf(false) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      SettingsNavRow(
        icon = Icons.Rounded.Memory,
        title = stringResource(R.string.settings_nav_editor_engine),
        subtitle = stringResource(appSettings.editorEngine.titleRes),
        onClick = { showEngineDialog = true },
        testTag = "settings_nav_editor_engine",
      )
    }
    item {
      SettingsNavRow(
        icon = Icons.Rounded.Palette,
        title = stringResource(R.string.settings_nav_syntax_themes),
        subtitle = "${stringResource(appSettings.smaliSyntaxTheme.labelRes)} • ${stringResource(R.string.settings_syntax_coloring_desc)}",
        onClick = { showSyntaxThemeDialog = true },
        testTag = "settings_nav_syntax_themes",
      )
    }
    item {
      SubScreenCard(title = stringResource(R.string.settings_card_typography), icon = Icons.Rounded.FormatSize) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(stringResource(R.string.settings_font_size), style = MaterialTheme.typography.titleSmall)
          TagPill(text = "${appSettings.codeFontSizeSp} sp")
        }
        Slider(
          value = appSettings.codeFontSizeSp.toFloat(),
          onValueChange = { v -> onUpdateAppSettings { it.copy(codeFontSizeSp = v.roundToInt()) } },
          valueRange = 10f..18f,
          steps = 7,
          modifier = Modifier.fillMaxWidth().testTag("settings_code_font_slider"),
        )
        Spacer(Modifier.height(6.dp))
        SettingsToggleRow(
          title = stringResource(R.string.settings_show_line_numbers),
          subtitle = stringResource(R.string.settings_show_line_numbers_desc),
          checked = appSettings.showLineNumbers,
          onCheckedChange = { show -> onUpdateAppSettings { it.copy(showLineNumbers = show) } },
          testTag = "settings_show_line_numbers_switch",
        )
        Spacer(Modifier.height(6.dp))
        SettingsToggleRow(
          title = stringResource(R.string.settings_code_word_wrap),
          subtitle = stringResource(R.string.settings_code_word_wrap_desc),
          checked = appSettings.codeWordWrap,
          onCheckedChange = { wrap -> onUpdateAppSettings { it.copy(codeWordWrap = wrap) } },
          testTag = "settings_code_word_wrap_switch",
        )
        Spacer(Modifier.height(8.dp))
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(MaterialTheme.shapes.small)
              .clickable { showLineCapDialog = true }
              .padding(vertical = 8.dp)
              .testTag("settings_nav_code_line_cap"),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(stringResource(R.string.settings_code_line_cap), style = MaterialTheme.typography.titleSmall)
            Text(
              text = stringResource(R.string.settings_code_line_cap_desc),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          TagPill(text = "${appSettings.maxCodePreviewLines} lines")
        }
      }
    }
  }

  if (showEngineDialog) {
    SettingsSingleChoiceDialog(
      title = stringResource(R.string.settings_select_engine),
      items = EditorEngineType.entries,
      selectedItem = appSettings.editorEngine,
      itemLabel = { stringResource(it.titleRes) },
      itemSummary = {
        when (it) {
          EditorEngineType.RUST_HYBRID -> "High-performance Rust Native Hybrid engine backed by B-tree ropes"
          EditorEngineType.SORA_LEGACY -> "Pure Android legacy text engine with standard code scrolling"
        }
      },
      itemIcon = { Icons.Rounded.Code },
      testTagPrefix = "settings_editor_engine",
      testTagSuffix = { it.name.lowercase() },
      onSelect = { engine -> onUpdateAppSettings { it.copy(editorEngine = engine) } },
      onDismiss = { showEngineDialog = false },
    )
  }

  if (showSyntaxThemeDialog) {
    SettingsSingleChoiceDialog(
      title = stringResource(R.string.settings_select_syntax_theme),
      items = SmaliSyntaxTheme.entries,
      selectedItem = appSettings.smaliSyntaxTheme,
      itemLabel = { stringResource(it.labelRes) },
      itemSummary = { stringResource(it.summaryRes) },
      itemIcon = { Icons.Rounded.Palette },
      testTagPrefix = "settings_smali_theme",
      testTagSuffix = { it.tagSuffix },
      onSelect = { theme -> onUpdateAppSettings { it.copy(smaliSyntaxTheme = theme) } },
      onDismiss = { showSyntaxThemeDialog = false },
    )
  }

  if (showLineCapDialog) {
    SettingsSingleChoiceDialog(
      title = stringResource(R.string.settings_select_code_line_cap),
      items = listOf(1000, 2500, 5000, 10000),
      selectedItem = appSettings.maxCodePreviewLines,
      itemLabel = { "$it lines" },
      itemSummary = { "Render up to $it lines in Java and C/C++ code viewers" },
      itemIcon = { Icons.Rounded.FormatSize },
      testTagPrefix = "settings_code_line_cap",
      testTagSuffix = { it.toString() },
      onSelect = { cap -> onUpdateAppSettings { it.copy(maxCodePreviewLines = cap) } },
      onDismiss = { showLineCapDialog = false },
    )
  }
}

// ------------------------------------------------------------------------------------------------
// 3. DEX PARSER SUB-SCREEN
// ------------------------------------------------------------------------------------------------

@Composable
fun SettingsDexParserSubScreen(
  appSettings: AppSettings,
  transpilerConfig: TranspilerConfig,
  onUpdateAppSettings: ((AppSettings) -> AppSettings) -> Unit,
  onGoToPipelineConfig: () -> Unit,
  savedFilterProfileCount: Int = 0,
  activeFilterPackage: String? = null,
) {
  var showLimitDialog by rememberSaveable { mutableStateOf(false) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      SubScreenCard(title = stringResource(R.string.settings_nav_class_filters), icon = Icons.Rounded.Tune) {
        SettingsToggleRow(
          title = stringResource(R.string.settings_hide_frameworks),
          subtitle = stringResource(R.string.settings_hide_frameworks_desc),
          checked = appSettings.defaultHideFramework,
          onCheckedChange = { hide -> onUpdateAppSettings { it.copy(defaultHideFramework = hide) } },
          testTag = "settings_default_hide_framework_switch",
        )
        Spacer(Modifier.height(6.dp))
        SettingsToggleRow(
          title = stringResource(R.string.settings_only_bytecode),
          subtitle = stringResource(R.string.settings_only_bytecode_desc),
          checked = appSettings.defaultOnlyBytecode,
          onCheckedChange = { only -> onUpdateAppSettings { it.copy(defaultOnlyBytecode = only) } },
          testTag = "settings_default_only_bytecode_switch",
        )
        Spacer(Modifier.height(10.dp))
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(MaterialTheme.shapes.small)
              .clickable { showLimitDialog = true }
              .padding(vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.settings_auto_select_limit), style = MaterialTheme.typography.titleSmall)
            Text(
              text = "Auto-select threshold: ${appSettings.autoSelectMethodLimit} methods",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          TagPill(text = "${appSettings.autoSelectMethodLimit} methods")
        }
      }
    }
    item {
      SubScreenCard(title = "DEX Analysis & Pipeline Defaults", icon = Icons.Rounded.Build) {
        AboutRow(
          "DEX Engine",
          if (DexNativeEngine.isAvailable) "Androguard (035–041 + 041 Split)" else "Kotlin + smali-dexlib2",
        )
        AboutRow(
          "Java Decompiler",
          if (DexNativeEngine.isAvailable) "Rust dex-decompiler + ARSC" else "Signature Stub Fallback",
        )
        AboutRow(
          "Active Filter Scope",
          activeFilterPackage ?: "Global ($savedFilterProfileCount saved)",
        )
        AboutRow("Default Native Module", transpilerConfig.moduleName)
        AboutRow("JNI Binding Style", transpilerConfig.jniStyle.label)
        AboutRow(
          "16KB Page Alignment",
          if (transpilerConfig.ollvm.align16KbPages) "Enabled (-Wl,-z,max-page-size=16384)" else "Disabled",
        )
        AboutRow(
          "OLLVM Obfuscation",
          if (transpilerConfig.ollvm.enabled) "Active (${transpilerConfig.ollvm.activePassCount()} passes)" else "Disabled",
        )
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
          onClick = onGoToPipelineConfig,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("settings_open_pipeline_btn"),
        ) {
          Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.settings_card_pipeline_shortcut))
        }
      }
    }
  }

  if (showLimitDialog) {
    SettingsSingleChoiceDialog(
      title = stringResource(R.string.settings_select_auto_select_limit),
      items = listOf(16, 32, 64, 128, 256),
      selectedItem = appSettings.autoSelectMethodLimit,
      itemLabel = { "$it methods" },
      itemSummary = { "Automatically select up to $it bytecode methods on class open" },
      testTagPrefix = "settings_autoselect_cap",
      testTagSuffix = { it.toString() },
      onSelect = { limit -> onUpdateAppSettings { it.copy(autoSelectMethodLimit = limit) } },
      onDismiss = { showLimitDialog = false },
    )
  }
}

// ------------------------------------------------------------------------------------------------
// 4. GITHUB CLOUD SUB-SCREEN
// ------------------------------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsGitHubCloudSubScreen(
  cloudSettings: CloudSettings,
  transpilerConfig: TranspilerConfig,
  onUpdateCloudSettings: ((CloudSettings) -> CloudSettings) -> Unit,
  onSyncWorkflowToRepo: () -> Unit,
  onStartDeviceLogin: () -> Unit,
  onSignOutGitHub: () -> Unit,
  onOpenGitHubAppSettings: () -> Unit,
  onCopyText: (String) -> Unit,
) {
  var showYamlPreview by remember { mutableStateOf(false) }
  val generatedYaml =
    remember(cloudSettings, transpilerConfig) {
      Dex2cWorkflowGenerator.generateDex2cYaml(cloudSettings, transpilerConfig)
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      SubScreenCard(title = stringResource(R.string.settings_card_github_oauth), icon = Icons.Rounded.Key) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Account Session",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TagPill(
              text = if (cloudSettings.usingCustomClientId) "Custom OAuth ID" else "gh CLI Default",
              containerColor = MaterialTheme.colorScheme.secondaryContainer,
              contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            if (cloudSettings.isAuthenticated) {
              TagPill(
                text = "@${cloudSettings.githubUsername}",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            } else {
              TagPill(text = "Signed Out")
            }
          }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
          value = cloudSettings.githubClientId,
          onValueChange = { id -> onUpdateCloudSettings { it.copy(githubClientId = id.trim()) } },
          label = { Text("Custom GitHub OAuth Client ID (optional)") },
          placeholder = { Text(com.dex2c.studio.cloud.GITHUB_CLI_CLIENT_ID) },
          leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
          singleLine = true,
          shape = MaterialTheme.shapes.small,
          textStyle = LocalMonoTextStyles.current.codeMedium,
          modifier = Modifier.fillMaxWidth().testTag("settings_client_id_input"),
        )
        Spacer(Modifier.height(6.dp))
        Text(
          text =
            "Leave blank to use GitHub CLI's built-in Client ID (${com.dex2c.studio.cloud.GITHUB_CLI_CLIENT_ID}), or enter your own GitHub OAuth App Client ID.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (!cloudSettings.isAuthenticated) {
            Button(
              onClick = onStartDeviceLogin,
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("settings_start_device_login_btn"),
            ) {
              Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(stringResource(R.string.action_continue_with_github))
            }
          } else {
            OutlinedButton(
              onClick = onSignOutGitHub,
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("settings_sign_out_btn"),
            ) {
              Text("Sign Out (@${cloudSettings.githubUsername})")
            }
          }
          OutlinedButton(
            onClick = onOpenGitHubAppSettings,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("settings_open_github_dev_btn"),
          ) {
            Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("GitHub OAuth Settings")
          }
        }
      }
    }

    item {
      SubScreenCard(title = stringResource(R.string.settings_card_workspace_repo), icon = Icons.Rounded.CloudQueue) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Workflow Status",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          TagPill(
            text = if (cloudSettings.workflowInitialized) "Workflow Synced" else "Not Initialized",
            containerColor =
              if (cloudSettings.workflowInitialized) MaterialTheme.colorScheme.primaryContainer
              else MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor =
              if (cloudSettings.workflowInitialized) MaterialTheme.colorScheme.onPrimaryContainer
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = cloudSettings.repoOwner,
            onValueChange = { v -> onUpdateCloudSettings { it.copy(repoOwner = v.trim()) } },
            label = { Text(stringResource(R.string.settings_repo_owner)) },
            placeholder = { Text(cloudSettings.githubUsername.ifBlank { "username" }) },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            textStyle = LocalMonoTextStyles.current.codeMedium,
            modifier = Modifier.weight(1f).testTag("settings_repo_owner_input"),
          )
          OutlinedTextField(
            value = cloudSettings.repoName,
            onValueChange = { v -> onUpdateCloudSettings { it.copy(repoName = v.trim()) } },
            label = { Text(stringResource(R.string.settings_repo_name)) },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            textStyle = LocalMonoTextStyles.current.codeMedium,
            modifier = Modifier.weight(1.4f).testTag("settings_repo_name_input"),
          )
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
          value = cloudSettings.defaultBranch,
          onValueChange = { v -> onUpdateCloudSettings { it.copy(defaultBranch = v.trim()) } },
          label = { Text(stringResource(R.string.settings_target_branch)) },
          singleLine = true,
          shape = MaterialTheme.shapes.small,
          textStyle = LocalMonoTextStyles.current.codeMedium,
          modifier = Modifier.fillMaxWidth().testTag("settings_repo_branch_input"),
        )
        Spacer(Modifier.height(10.dp))
        SettingsToggleRow(
          title = stringResource(R.string.settings_private_repo_toggle),
          subtitle = stringResource(R.string.settings_private_repo_desc),
          checked = cloudSettings.privateRepo,
          onCheckedChange = { priv -> onUpdateCloudSettings { it.copy(privateRepo = priv) } },
          testTag = "settings_private_repo_switch",
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = onSyncWorkflowToRepo,
            enabled = cloudSettings.isAuthenticated,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("settings_sync_workflow_btn"),
          ) {
            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.settings_init_sync_yaml))
          }
          OutlinedButton(
            onClick = { showYamlPreview = !showYamlPreview },
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("settings_toggle_yaml_preview_btn"),
          ) {
            Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (showYamlPreview) "Hide dex2c.yml" else "Preview dex2c.yml")
          }
          if (showYamlPreview) {
            TextButton(
              onClick = { onCopyText(generatedYaml) },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("settings_copy_yaml_btn"),
            ) {
              Text(stringResource(R.string.settings_copy_yaml))
            }
          }
        }
        if (showYamlPreview) {
          Spacer(Modifier.height(10.dp))
          SyntaxCodeViewer(
            code = generatedYaml,
            modifier = Modifier.fillMaxWidth().height(260.dp),
          )
        }
      }
    }

    item {
      SubScreenCard(title = stringResource(R.string.settings_card_network_resilience), icon = Icons.Rounded.Dns) {
        SettingsToggleRow(
          title = stringResource(R.string.settings_doh_fallback),
          subtitle = stringResource(R.string.settings_doh_desc),
          checked = cloudSettings.dohFallbackEnabled,
          onCheckedChange = { enabled -> onUpdateCloudSettings { it.copy(dohFallbackEnabled = enabled) } },
          testTag = "settings_doh_fallback_switch",
        )
      }
    }
  }
}

// ------------------------------------------------------------------------------------------------
// 5. NDK TOOLCHAIN & SIGNING SUB-SCREEN
// ------------------------------------------------------------------------------------------------

@Composable
fun SettingsNdkSigningSubScreen(
  cloudSettings: CloudSettings,
  onUpdateCloudSettings: ((CloudSettings) -> CloudSettings) -> Unit,
  onRegenerateDebugKeystore: () -> Unit = {},
) {
  val context = LocalContext.current
  var showNdkDialog by rememberSaveable { mutableStateOf(false) }
  var showJdkDialog by rememberSaveable { mutableStateOf(false) }
  var showSigningDialog by rememberSaveable { mutableStateOf(false) }
  var showUploadDialog by rememberSaveable { mutableStateOf(false) }
  var showPollDialog by rememberSaveable { mutableStateOf(false) }
  var showRegenerateKeystoreDialog by rememberSaveable { mutableStateOf(false) }
  var keystoreRefreshTick by remember { mutableIntStateOf(0) }
  var keystoreStatus by remember { mutableStateOf<DebugKeystoreStatus?>(null) }
  var keystoreToast by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(context, keystoreRefreshTick) {
    keystoreStatus = withContext(Dispatchers.IO) { ApkSigningKeystore.inspectDebugKeystoreStatus(context) }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      SubScreenCard(title = stringResource(R.string.settings_card_ndk_jdk), icon = Icons.Rounded.Build) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(MaterialTheme.shapes.small)
              .clickable { showNdkDialog = true }
              .padding(vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Android NDK Revision", style = MaterialTheme.typography.titleSmall)
            Text(
              text = "ubuntu-latest runner NDK toolchain: ${cloudSettings.ndkVersion}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          TagPill(text = cloudSettings.ndkVersion)
        }
        Spacer(Modifier.height(6.dp))
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(MaterialTheme.shapes.small)
              .clickable { showJdkDialog = true }
              .padding(vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Java JDK Runtime", style = MaterialTheme.typography.titleSmall)
            Text(
              text = "Runner Gradle compile JDK: JDK ${cloudSettings.jdkVersion}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          TagPill(text = "JDK ${cloudSettings.jdkVersion}")
        }
      }
    }

    item {
      SubScreenCard(title = stringResource(R.string.settings_card_apk_signing), icon = Icons.Rounded.Key) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(MaterialTheme.shapes.small)
              .clickable { showSigningDialog = true }
              .padding(vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(stringResource(R.string.settings_cloud_signing_mode), style = MaterialTheme.typography.titleSmall)
            Text(
              text = "${stringResource(cloudSettings.signingMode.labelRes)} — ${stringResource(cloudSettings.signingMode.summaryRes)}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          TagPill(
            text =
              if (cloudSettings.signingMode == CloudSigningMode.DEBUG_AUTO) "Auto Debug"
              else "Repo Secrets",
          )
        }
      }
    }

    item {
      SubScreenCard(title = stringResource(R.string.settings_card_local_signing), icon = Icons.Rounded.VerifiedUser) {
        AboutRow(
          "Local Signer",
          if (DexNativeEngine.isAvailable) "Rust apkparser (v2 + v3)" else "Unsigned Fallback",
        )
        AboutRow("ELF Page Alignment", "16 KB (16384 B)")
        AboutRow(
          "Debug Keystore",
          when {
            keystoreStatus == null -> "Checking…"
            keystoreStatus!!.initialized -> "${keystoreStatus!!.keyAlgorithm} (${formatByteSize(keystoreStatus!!.sizeBytes)})"
            else -> "Auto-generated on export"
          },
        )
        if (keystoreToast != null) {
          Spacer(Modifier.height(8.dp))
          SettingsStatusBanner(text = keystoreToast!!)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
          onClick = { showRegenerateKeystoreDialog = true },
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("settings_regenerate_keystore_btn"),
        ) {
          Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.settings_regenerate_keystore))
        }
      }
    }

    item {
      SubScreenCard(title = stringResource(R.string.settings_nav_limits), icon = Icons.Rounded.Speed) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(MaterialTheme.shapes.small)
              .clickable { showUploadDialog = true }
              .padding(vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Workflow Output APK Cap", style = MaterialTheme.typography.titleSmall)
            Text(
              text = "Max direct release upload: ${cloudSettings.maxDirectUploadMb} MB (GitHub limit ≤ 95 MB)",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          TagPill(text = "${cloudSettings.maxDirectUploadMb} MB")
        }
        Spacer(Modifier.height(6.dp))
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(MaterialTheme.shapes.small)
              .clickable { showPollDialog = true }
              .padding(vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Cloud Status Poll Interval", style = MaterialTheme.typography.titleSmall)
            Text(
              text = "Query GitHub Actions run every ${cloudSettings.pollIntervalSeconds}s",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          TagPill(text = "${cloudSettings.pollIntervalSeconds}s")
        }
      }
    }
  }

  if (showNdkDialog) {
    SettingsSingleChoiceDialog(
      title = stringResource(R.string.settings_select_ndk_version),
      items = SUPPORTED_NDK_VERSIONS,
      selectedItem = cloudSettings.ndkVersion,
      itemLabel = { it },
      itemSummary = { "Official Android NDK $it toolchain" },
      itemIcon = { Icons.Rounded.Build },
      testTagPrefix = "settings_ndk",
      testTagSuffix = { it },
      onSelect = { ndk -> onUpdateCloudSettings { it.copy(ndkVersion = ndk) } },
      onDismiss = { showNdkDialog = false },
    )
  }

  if (showJdkDialog) {
    SettingsSingleChoiceDialog(
      title = stringResource(R.string.settings_select_jdk_version),
      items = SUPPORTED_JDK_VERSIONS,
      selectedItem = cloudSettings.jdkVersion,
      itemLabel = { "JDK $it" },
      itemSummary = { "Eclipse Temurin OpenJDK $it runtime" },
      itemIcon = { Icons.Rounded.Memory },
      testTagPrefix = "settings_jdk",
      testTagSuffix = { it.toString() },
      onSelect = { jdk -> onUpdateCloudSettings { it.copy(jdkVersion = jdk) } },
      onDismiss = { showJdkDialog = false },
    )
  }

  if (showSigningDialog) {
    SettingsSingleChoiceDialog(
      title = stringResource(R.string.settings_select_signing_mode),
      items = CloudSigningMode.entries,
      selectedItem = cloudSettings.signingMode,
      itemLabel = { stringResource(it.labelRes) },
      itemSummary = { stringResource(it.summaryRes) },
      itemIcon = { Icons.Rounded.Key },
      testTagPrefix = "settings_signing",
      testTagSuffix = { it.name },
      onSelect = { mode -> onUpdateCloudSettings { it.copy(signingMode = mode) } },
      onDismiss = { showSigningDialog = false },
    )
  }

  if (showUploadDialog) {
    SettingsSingleChoiceDialog(
      title = stringResource(R.string.settings_select_upload_cap),
      items = listOf(25, 45, 75, 95),
      selectedItem = cloudSettings.maxDirectUploadMb,
      itemLabel = { "$it MB" },
      itemSummary = { "Cap direct GitHub repository APK uploads at $it MB" },
      testTagPrefix = "settings_upload_limit",
      testTagSuffix = { it.toString() },
      onSelect = { mb -> onUpdateCloudSettings { it.copy(maxDirectUploadMb = mb) } },
      onDismiss = { showUploadDialog = false },
    )
  }

  if (showPollDialog) {
    SettingsSingleChoiceDialog(
      title = stringResource(R.string.settings_select_poll_interval),
      items = listOf(4, 6, 10, 15, 30),
      selectedItem = cloudSettings.pollIntervalSeconds,
      itemLabel = { "${it}s" },
      itemSummary = { "Poll GitHub Actions workflow status every $it seconds" },
      testTagPrefix = "settings_poll_interval",
      testTagSuffix = { it.toString() },
      onSelect = { sec -> onUpdateCloudSettings { it.copy(pollIntervalSeconds = sec) } },
      onDismiss = { showPollDialog = false },
    )
  }

  if (showRegenerateKeystoreDialog) {
    AlertDialog(
      onDismissRequest = { showRegenerateKeystoreDialog = false },
      shape = RoundedCornerShape(28.dp),
      title = { Text(stringResource(R.string.settings_confirm_regenerate_keystore_title)) },
      text = { Text(stringResource(R.string.settings_confirm_regenerate_keystore_desc)) },
      confirmButton = {
        Button(
          onClick = {
            showRegenerateKeystoreDialog = false
            onRegenerateDebugKeystore()
            keystoreRefreshTick++
            keystoreToast = context.getString(R.string.settings_keystore_regenerated_toast)
          },
          modifier = Modifier.testTag("confirm_regenerate_keystore_btn"),
        ) {
          Text("Regenerate")
        }
      },
      dismissButton = {
        TextButton(onClick = { showRegenerateKeystoreDialog = false }, modifier = Modifier.testTag("nested_back_btn")) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }
}

// ------------------------------------------------------------------------------------------------
// 6. NOTIFICATIONS SUB-SCREEN
// ------------------------------------------------------------------------------------------------

@Composable
fun SettingsNotificationsSubScreen(
  cloudSettings: CloudSettings,
  hasNotificationPermission: Boolean,
  onToggleNotifications: (Boolean) -> Unit,
  onRequestPermission: () -> Unit,
  appSettings: AppSettings,
) {
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      SubScreenCard(title = stringResource(R.string.settings_card_push_alerts), icon = Icons.Rounded.Notifications) {
        SettingsToggleRow(
          title = stringResource(R.string.settings_completion_alerts),
          subtitle = stringResource(R.string.settings_completion_alerts_desc),
          checked = cloudSettings.notificationsEnabled,
          onCheckedChange = onToggleNotifications,
          testTag = "settings_notifications_switch",
        )
        Spacer(Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text("Notification Channel", style = MaterialTheme.typography.titleSmall)
            Text(
              text = "Theme accent synced (${stringResource(appSettings.themeMode.labelRes)})",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          TagPill(
            text = if (hasNotificationPermission) "Granted" else "Permission Needed",
            containerColor =
              if (hasNotificationPermission) MaterialTheme.colorScheme.primaryContainer
              else MaterialTheme.colorScheme.errorContainer,
            contentColor =
              if (hasNotificationPermission) MaterialTheme.colorScheme.onPrimaryContainer
              else MaterialTheme.colorScheme.onErrorContainer,
          )
        }
      }
    }

    if (cloudSettings.notificationsEnabled && !hasNotificationPermission) {
      item {
        SubScreenCard(title = stringResource(R.string.onboarding_allow_permission), icon = Icons.Rounded.Notifications) {
          Text(
            text = stringResource(R.string.settings_completion_alerts_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(10.dp))
          Button(
            onClick = onRequestPermission,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("settings_request_permission_btn"),
          ) {
            Text(stringResource(R.string.settings_allow_permission))
          }
        }
      }
    }
  }
}

// ------------------------------------------------------------------------------------------------
// 7. STORAGE, CACHE & RESET SUB-SCREEN
// ------------------------------------------------------------------------------------------------

@Composable
fun SettingsStorageResetSubScreen(
  recentHistoryCount: Int,
  isGitHubSignedIn: Boolean,
  onClearRecentHistory: () -> Unit,
  onResetAllSettings: (clearGitHubSession: Boolean) -> Unit,
  onTrimMemory: () -> Unit = {},
  onClearDiskCache: () -> Unit = {},
  savedFilterProfileCount: Int = 0,
  onClearFilterProfiles: () -> Unit = {},
) {
  val context = LocalContext.current
  var refreshTick by remember { mutableIntStateOf(0) }
  var cacheBreakdown by remember { mutableStateOf<StorageCacheBreakdown?>(null) }
  var heapMetrics by remember { mutableStateOf(readHeapMetrics()) }
  var statusToast by remember { mutableStateOf<String?>(null) }
  var showClearHistoryDialog by rememberSaveable { mutableStateOf(false) }
  var showClearFiltersDialog by rememberSaveable { mutableStateOf(false) }
  var showClearCacheDialog by rememberSaveable { mutableStateOf(false) }
  var showResetDialog by rememberSaveable { mutableStateOf(false) }
  var alsoSignOutOnReset by rememberSaveable { mutableStateOf(false) }

  LaunchedEffect(context, refreshTick) {
    cacheBreakdown = withContext(Dispatchers.IO) { computeCacheBreakdown(context) }
    heapMetrics = readHeapMetrics()
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      SubScreenCard(title = stringResource(R.string.settings_nav_memory_management), icon = Icons.Rounded.Memory) {
        AboutRow(
          stringResource(R.string.settings_memory_heap_label),
          "${heapMetrics.usedMb} MB / ${heapMetrics.totalMb} MB (Max: ${heapMetrics.maxMb} MB)",
        )
        AboutRow(
          stringResource(R.string.settings_disk_cache_label),
          cacheBreakdown?.let { formatCacheSize(it.totalCacheKb) } ?: "Calculating…",
        )
        AboutRow(
          "Bundle Staging",
          cacheBreakdown?.let {
            if (it.bundleStagingKb > 0L) formatCacheSize(it.bundleStagingKb) else "Clean (auto-pruned)"
          } ?: "Calculating…",
        )
        Spacer(Modifier.height(6.dp))
        Text(
          text = stringResource(R.string.settings_auto_cleanup_note),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (statusToast != null) {
          Spacer(Modifier.height(10.dp))
          SettingsStatusBanner(text = statusToast!!)
        }
        Spacer(Modifier.height(14.dp))
        OutlinedButton(
          onClick = {
            onTrimMemory()
            heapMetrics = readHeapMetrics()
            refreshTick++
            statusToast = context.getString(R.string.settings_memory_trimmed_toast)
          },
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("settings_trim_memory_btn"),
        ) {
          Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.settings_trim_memory))
        }
        Spacer(Modifier.height(8.dp))
        Button(
          onClick = { showClearCacheDialog = true },
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("settings_clear_disk_cache_btn"),
        ) {
          Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.settings_clear_disk_cache))
        }
      }
    }

    item {
      SubScreenCard(title = stringResource(R.string.settings_card_workspace_history), icon = Icons.Rounded.Storage) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.settings_recent_entries_count), style = MaterialTheme.typography.titleSmall)
            Text(
              text = "$recentHistoryCount saved quick-open entries in local DataStore",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          TagPill(text = "$recentHistoryCount items")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
          onClick = { showClearHistoryDialog = true },
          enabled = recentHistoryCount > 0,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("settings_clear_history_btn"),
        ) {
          Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.settings_clear_recent_history))
        }
        Spacer(Modifier.height(14.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.settings_saved_filter_profiles), style = MaterialTheme.typography.titleSmall)
            Text(
              text = "Per-APK scoped filter.txt rule profiles cached automatically",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          TagPill(
            text = "$savedFilterProfileCount profiles",
            modifier = Modifier.testTag("settings_filter_profiles_count"),
          )
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
          onClick = { showClearFiltersDialog = true },
          enabled = savedFilterProfileCount > 0,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("settings_clear_filter_profiles_btn"),
        ) {
          Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.settings_clear_filter_profiles))
        }
      }
    }

    item {
      SubScreenCard(title = stringResource(R.string.settings_restore_defaults), icon = Icons.Rounded.RestartAlt) {
        Text(
          text = "Reset Appearance, Code Editor formatting, DEX Parser defaults, saved per-APK filter profiles, Transpiler Pipeline options, and NDK/Signing settings.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(14.dp))
        Button(
          onClick = {
            alsoSignOutOnReset = false
            showResetDialog = true
          },
          shape = MaterialTheme.shapes.medium,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.errorContainer,
              contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("settings_reset_all_btn"),
        ) {
          Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.settings_reset_all))
        }
      }
    }
  }

  if (showClearCacheDialog) {
    AlertDialog(
      onDismissRequest = { showClearCacheDialog = false },
      shape = RoundedCornerShape(28.dp),
      title = { Text(stringResource(R.string.settings_confirm_clear_cache_title)) },
      text = { Text(stringResource(R.string.settings_confirm_clear_cache_desc)) },
      confirmButton = {
        Button(
          onClick = {
            showClearCacheDialog = false
            onClearDiskCache()
            refreshTick++
            statusToast = context.getString(R.string.settings_disk_cache_cleared_toast)
          },
          modifier = Modifier.testTag("confirm_clear_cache_btn"),
        ) {
          Text("Clear Cache")
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearCacheDialog = false }, modifier = Modifier.testTag("nested_back_btn")) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }

  if (showClearHistoryDialog) {
    AlertDialog(
      onDismissRequest = { showClearHistoryDialog = false },
      shape = RoundedCornerShape(28.dp),
      title = { Text(stringResource(R.string.settings_clear_history_dialog_title)) },
      text = {
        Text(stringResource(R.string.settings_clear_history_dialog_desc, recentHistoryCount))
      },
      confirmButton = {
        Button(
          onClick = {
            showClearHistoryDialog = false
            onClearRecentHistory()
          },
          modifier = Modifier.testTag("confirm_clear_history_btn"),
        ) {
          Text("Clear History")
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearHistoryDialog = false }, modifier = Modifier.testTag("nested_back_btn")) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }

  if (showClearFiltersDialog) {
    AlertDialog(
      onDismissRequest = { showClearFiltersDialog = false },
      shape = RoundedCornerShape(28.dp),
      title = { Text(stringResource(R.string.settings_confirm_clear_filters_title)) },
      text = {
        Text(stringResource(R.string.settings_confirm_clear_filters_desc, savedFilterProfileCount))
      },
      confirmButton = {
        Button(
          onClick = {
            showClearFiltersDialog = false
            onClearFilterProfiles()
            statusToast = context.getString(R.string.settings_filter_profiles_cleared_toast)
          },
          modifier = Modifier.testTag("confirm_clear_filter_profiles_btn"),
        ) {
          Text("Clear Profiles")
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearFiltersDialog = false }, modifier = Modifier.testTag("nested_back_btn")) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }

  if (showResetDialog) {
    AlertDialog(
      onDismissRequest = { showResetDialog = false },
      shape = RoundedCornerShape(28.dp),
      title = { Text(stringResource(R.string.settings_reset_all_dialog_title)) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(stringResource(R.string.settings_reset_all_dialog_desc))
          if (isGitHubSignedIn) {
            SettingsToggleRow(
              title = stringResource(R.string.settings_also_sign_out_github),
              subtitle = stringResource(R.string.settings_sign_out_desc),
              checked = alsoSignOutOnReset,
              onCheckedChange = { alsoSignOutOnReset = it },
              testTag = "reset_also_sign_out_switch",
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showResetDialog = false
            onResetAllSettings(alsoSignOutOnReset)
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
          modifier = Modifier.testTag("confirm_reset_all_btn"),
        ) {
          Text("Reset Settings")
        }
      },
      dismissButton = {
        TextButton(onClick = { showResetDialog = false }, modifier = Modifier.testTag("nested_back_btn")) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }
}

// ------------------------------------------------------------------------------------------------
// 8. ABOUT SUB-SCREEN
// ------------------------------------------------------------------------------------------------

@Composable
fun SettingsAboutSubScreen(
  appSettings: AppSettings,
  transpilerConfig: TranspilerConfig,
  onCopyText: (String) -> Unit,
  onOpenTelegramChannel: () -> Unit = {},
) {
  val activeEngineLabel = resolveShortNativeEngineLabel()
  val isNative = DexNativeEngine.isAvailable

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("settings_about_list"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      SubScreenCard(title = "Dex2C Studio", icon = Icons.Rounded.Info) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier.size(56.dp),
          ) {
            val isDark = LocalIsDarkTheme.current
            Image(
              painter = painterResource(id = if (isDark) R.drawable.ic_dex2c_dark_src else R.drawable.ic_dex2c_light_src),
              contentDescription = stringResource(R.string.app_name),
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize().clip(MaterialTheme.shapes.small),
            )
          }
          Column {
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = "Native Dalvik-to-C Transpiler & Cloud Build Studio",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    item {
      SubScreenCard(title = stringResource(R.string.settings_about_app_engine_card), icon = Icons.Rounded.Info) {
        AboutRow("App Name", stringResource(R.string.app_name))
        AboutRow("Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        AboutRow("Application ID", BuildConfig.APPLICATION_ID)
        AboutRow("Active DEX Engine", activeEngineLabel)
        AboutRow("Supported DEX Formats", "035, 037, 038, 039, 040, 041")
        AboutRow("Default Module Name", transpilerConfig.moduleName)
      }
    }

    item {
      SubScreenCard(title = "Rust Native Engine Subsystems", icon = Icons.Rounded.Speed) {
        AboutRow(
          "Engine Shared Library",
          if (isNative) "Active (librust_dex2c.so)" else "JVM Fallback Mode",
        )
        AboutRow(
          "DEX Class Parser",
          if (isNative) "Androguard dex-parser + D2CN" else "smali-dexlib2 / Kotlin",
        )
        AboutRow(
          "Dalvik Disassembler & CFG",
          if (isNative) "Androguard dex-bytecode" else "Kotlin Disassembler",
        )
        AboutRow(
          "Java Decompiler",
          if (isNative) "Rust dex-decompiler + ARSC" else "Signature Stub Fallback",
        )
        AboutRow(
          "APK / AXML / 041 Inspector",
          if (isNative) "Rust apkparser + axml-parser" else "ZipInputStream / PackageManager",
        )
        AboutRow(
          "Bytecode Edit Verifier",
          if (isNative) "dex2c-dex RegType Verifier" else "Structural Header Check",
        )
        AboutRow(
          "Local APK Signer",
          if (isNative) "Rust 16KB v2/v3 Signer" else "Unsigned Archive Fallback",
        )
        AboutRow(
          "Filter & Regex Engine",
          if (isNative) "Rust SIMD RegexSet + FilterTokenizer" else "Kotlin Regex Fallback",
        )
        AboutRow(
          "Smali Text Editor",
          if (appSettings.editorEngine == EditorEngineType.RUST_HYBRID) "Rust B-Tree Rope (dex2c-editor)" else "Sora Editor (Legacy)",
        )
      }
    }

    item {
      SubScreenCard(title = stringResource(R.string.settings_bundled_toolchains), icon = Icons.Rounded.Build) {
        Text(
          text =
            "• Rust Native Engine (librust_dex2c.so) integrating Androguard dex-parser, dex-bytecode, axml-parser, apkparser, and dex-decompiler\n" +
              "• Pure-Rust 16KB page-aligned v2/v3 APK signer, dex2c-dex RegType bytecode verifier & SIMD filter.txt validator\n" +
              "• codehasan/dex2c native transpiler with OLLVM & 16KB alignment (dcc.cfg, filter.txt)\n" +
              "• Google smali-dexlib2, baksmali & smali-assembler + GitHub OAuth Device Flow Cloud CI",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
          onClick = {
            onCopyText(buildSettingsDiagnosticsSummary(appSettings, transpilerConfig, activeEngineLabel))
          },
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("settings_copy_diagnostics_btn"),
        ) {
          Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.settings_copy_diagnostics))
        }
      }
    }

    item {
      SubScreenCard(
        title = stringResource(R.string.settings_community_section_title),
        icon = Icons.Rounded.Info,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Surface(
            shape = MaterialTheme.shapes.small,
            color = com.dex2c.studio.ui.components.TelegramBrandColor,
            modifier = Modifier.size(48.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                painter = painterResource(R.drawable.ic_telegram),
                contentDescription = null,
                tint = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier.size(26.dp),
              )
            }
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.settings_community_telegram_title),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = stringResource(R.string.settings_community_telegram_desc),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(
          onClick = onOpenTelegramChannel,
          modifier = Modifier.fillMaxWidth().testTag("settings_join_telegram_btn"),
          shape = MaterialTheme.shapes.small,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = com.dex2c.studio.ui.components.TelegramBrandColor,
              contentColor = androidx.compose.ui.graphics.Color.White,
            ),
        ) {
          Icon(
            painter = painterResource(R.drawable.ic_telegram),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.settings_community_telegram_btn),
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }
  }
}

// ------------------------------------------------------------------------------------------------
// COMMON HELPERS
// ------------------------------------------------------------------------------------------------

private data class StorageCacheBreakdown(
  val totalCacheKb: Long,
  val bundleStagingKb: Long,
)

private data class HeapMetrics(
  val usedMb: Long,
  val totalMb: Long,
  val maxMb: Long,
)

private fun readHeapMetrics(): HeapMetrics {
  val runtime = Runtime.getRuntime()
  val usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
  val totalMb = runtime.totalMemory() / (1024 * 1024)
  val maxMb = runtime.maxMemory() / (1024 * 1024)
  return HeapMetrics(usedMb = usedMb, totalMb = totalMb, maxMb = maxMb)
}

private fun computeCacheBreakdown(context: Context): StorageCacheBreakdown {
  return runCatching {
    var totalBytes = 0L
    context.cacheDir?.walkTopDown()?.forEach { if (it.isFile) totalBytes += it.length() }
    context.codeCacheDir?.walkTopDown()?.forEach { if (it.isFile) totalBytes += it.length() }
    var bundleBytes = 0L
    val bundleDir = context.cacheDir?.let { File(it, "dex2c_bundle") }
    if (bundleDir != null && bundleDir.exists()) {
      bundleDir.walkTopDown().forEach { if (it.isFile) bundleBytes += it.length() }
    }
    StorageCacheBreakdown(
      totalCacheKb = totalBytes / 1024L,
      bundleStagingKb = bundleBytes / 1024L,
    )
  }.getOrDefault(StorageCacheBreakdown(0L, 0L))
}

private fun formatCacheSize(kb: Long): String {
  return when {
    kb >= 1024 -> String.format(java.util.Locale.US, "%.1f MB", kb / 1024.0)
    else -> "$kb KB"
  }
}

private fun formatByteSize(bytes: Long): String {
  if (bytes <= 0L) return "0 B"
  return when {
    bytes >= 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(java.util.Locale.US, "%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
  }
}

internal fun resolveShortNativeEngineLabel(): String {
  if (!DexNativeEngine.isAvailable) return "Kotlin DexFile + smali-dexlib2"
  val raw = DexNativeEngine.nativeEngineVersion?.trim().orEmpty()
  val verToken =
    Regex("""\b(\d+\.\d+\.\d+)\b""").find(raw)?.groupValues?.getOrNull(1) ?: "0.2.0"
  return "Rust Native $verToken (Androguard)"
}

internal fun buildSettingsDiagnosticsSummary(
  appSettings: AppSettings,
  transpilerConfig: TranspilerConfig,
  activeEngineLabel: String,
): String =
  buildString {
    appendLine("Dex2C Studio Diagnostics")
    appendLine("Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
    appendLine("Application ID: ${BuildConfig.APPLICATION_ID}")
    appendLine("Android SDK: ${Build.VERSION.SDK_INT} (${Build.MODEL})")
    appendLine("DEX Engine: $activeEngineLabel")
    appendLine("Editor Engine: ${appSettings.editorEngine.name}")
    appendLine("Theme: ${appSettings.themeMode.name} (Dynamic=${appSettings.dynamicColor})")
    appendLine("Module: ${transpilerConfig.moduleName} (${transpilerConfig.jniStyle.name}, ${transpilerConfig.targetLanguage.name})")
    append("16KB Alignment: ${transpilerConfig.ollvm.align16KbPages} • OLLVM: ${transpilerConfig.ollvm.enabled}")
  }

@Composable
private fun SettingsStatusBanner(text: String) {
  Surface(
    shape = MaterialTheme.shapes.small,
    color = MaterialTheme.colorScheme.primaryContainer,
    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.CheckCircle,
        contentDescription = null,
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
      )
    }
  }
}

@Composable
private fun AboutRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(1f).padding(end = 12.dp),
    )
    Text(
      text = value,
      style = LocalMonoTextStyles.current.codeSmall,
      color = MaterialTheme.colorScheme.onSurface,
      textAlign = TextAlign.End,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1.1f, fill = false),
    )
  }
}

@Composable
fun SubScreenCard(
  title: String,
  icon: ImageVector = Icons.Rounded.Tune,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  Surface(
    modifier = modifier.fillMaxWidth().animateContentSize(ExpressiveMotion.spatialSpring()),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
  ) {
    Column(modifier = Modifier.padding(18.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = MaterialTheme.shapes.extraSmall,
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.size(28.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
          }
        }
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
      Spacer(Modifier.height(12.dp))
      content()
    }
  }
}

@Composable
private fun SettingsToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  enabled: Boolean = true,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clickable(enabled = enabled) { onCheckedChange(!checked) }
        .padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(title, style = MaterialTheme.typography.titleSmall)
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      enabled = enabled,
      modifier = Modifier.minimumInteractiveComponentSize().testTag(testTag),
    )
  }
}
