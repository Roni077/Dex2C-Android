package com.dex2c.studio.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dex2c.studio.cloud.JsonMini
import com.dex2c.studio.transpiler.DEFAULT_FILTER_RULES
import com.dex2c.studio.transpiler.JniBindingStyle
import com.dex2c.studio.transpiler.LEGACY_DEFAULT_FILTER_RULES
import com.dex2c.studio.transpiler.LoaderMode
import com.dex2c.studio.transpiler.OllvmConfig
import com.dex2c.studio.transpiler.OllvmPreset
import com.dex2c.studio.transpiler.TargetCLanguage
import com.dex2c.studio.transpiler.TranspilerConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "dex2c_prefs")

class TranspilerPreferences(private val context: Context) {

  private object Keys {
    val JNI_STYLE = stringPreferencesKey("jni_style")
    val TARGET_LANG = stringPreferencesKey("target_lang")
    val STRING_XOR = booleanPreferencesKey("string_xor")
    val CF_FLATTENING = booleanPreferencesKey("cf_flattening")
    val NULL_GUARDS = booleanPreferencesKey("null_guards")
    val ALLOW_INIT = booleanPreferencesKey("allow_init")
    val SKIP_SYNTHETIC = booleanPreferencesKey("skip_synthetic")
    val LOADER_MODE = stringPreferencesKey("loader_mode")
    val CUSTOM_LOADER = stringPreferencesKey("custom_loader")
    val FORCE_CUSTOM_LOADER = booleanPreferencesKey("force_custom_loader")
    val TARGET_ABIS = stringSetPreferencesKey("target_abis")
    val FILTER_RULES_TEXT = stringPreferencesKey("filter_rules_text")
    val FILTER_RULES_BY_PACKAGE_JSON = stringPreferencesKey("filter_rules_by_package_json")
    val ACTIVE_FILTER_PACKAGE = stringPreferencesKey("active_filter_package")
    val MODULE_NAME = stringPreferencesKey("module_name")

    // OLLVM Compiler Hardening Keys
    val OLLVM_ENABLED = booleanPreferencesKey("ollvm_enabled")
    val OLLVM_PRESET = stringPreferencesKey("ollvm_preset")
    val OLLVM_FLA = booleanPreferencesKey("ollvm_fla")
    val OLLVM_SUB = booleanPreferencesKey("ollvm_sub")
    val OLLVM_SUB_LOOP = intPreferencesKey("ollvm_sub_loop")
    val OLLVM_BCF = booleanPreferencesKey("ollvm_bcf")
    val OLLVM_BCF_LOOP = intPreferencesKey("ollvm_bcf_loop")
    val OLLVM_BCF_PROB = intPreferencesKey("ollvm_bcf_prob")
    val OLLVM_SPLIT = booleanPreferencesKey("ollvm_split")
    val OLLVM_SPLIT_NUM = intPreferencesKey("ollvm_split_num")
    val OLLVM_SOBF = booleanPreferencesKey("ollvm_sobf")
    val OLLVM_16KB_PAGES = booleanPreferencesKey("ollvm_16kb_pages")
    val OLLVM_CUSTOM_FLAGS = stringPreferencesKey("ollvm_custom_flags")
  }

  private fun readConfig(prefs: Preferences): TranspilerConfig {
    val defaults = TranspilerConfig()
    val hasStoredFilter = prefs.contains(Keys.FILTER_RULES_TEXT)
    val rawFilter = prefs[Keys.FILTER_RULES_TEXT]
    val resolvedFilter =
      when {
        !hasStoredFilter || rawFilter == null -> DEFAULT_FILTER_RULES
        rawFilter.trim() == LEGACY_DEFAULT_FILTER_RULES.trim() -> DEFAULT_FILTER_RULES
        else -> rawFilter
      }
    val resolvedOllvm =
      OllvmConfig(
        enabled = prefs[Keys.OLLVM_ENABLED] ?: defaults.ollvm.enabled,
        preset =
          prefs[Keys.OLLVM_PRESET]?.let { runCatching { OllvmPreset.valueOf(it) }.getOrNull() }
            ?: defaults.ollvm.preset,
        controlFlowFlattening = prefs[Keys.OLLVM_FLA] ?: defaults.ollvm.controlFlowFlattening,
        instructionSubstitution = prefs[Keys.OLLVM_SUB] ?: defaults.ollvm.instructionSubstitution,
        subLoop = prefs[Keys.OLLVM_SUB_LOOP] ?: defaults.ollvm.subLoop,
        bogusControlFlow = prefs[Keys.OLLVM_BCF] ?: defaults.ollvm.bogusControlFlow,
        bcfLoop = prefs[Keys.OLLVM_BCF_LOOP] ?: defaults.ollvm.bcfLoop,
        bcfProb = prefs[Keys.OLLVM_BCF_PROB] ?: defaults.ollvm.bcfProb,
        basicBlockSplit = prefs[Keys.OLLVM_SPLIT] ?: defaults.ollvm.basicBlockSplit,
        splitNum = prefs[Keys.OLLVM_SPLIT_NUM] ?: defaults.ollvm.splitNum,
        stringObfuscation = prefs[Keys.OLLVM_SOBF] ?: defaults.ollvm.stringObfuscation,
        align16KbPages = prefs[Keys.OLLVM_16KB_PAGES] ?: defaults.ollvm.align16KbPages,
        customFlags = prefs[Keys.OLLVM_CUSTOM_FLAGS] ?: defaults.ollvm.customFlags,
      )

    return TranspilerConfig(
      jniStyle =
        prefs[Keys.JNI_STYLE]?.let { runCatching { JniBindingStyle.valueOf(it) }.getOrNull() }
          ?: defaults.jniStyle,
      targetLanguage =
        prefs[Keys.TARGET_LANG]?.let { runCatching { TargetCLanguage.valueOf(it) }.getOrNull() }
          ?: defaults.targetLanguage,
      stringEncryption = prefs[Keys.STRING_XOR] ?: defaults.stringEncryption,
      controlFlowFlattening = prefs[Keys.CF_FLATTENING] ?: defaults.controlFlowFlattening,
      nullCheckGuards = prefs[Keys.NULL_GUARDS] ?: defaults.nullCheckGuards,
      allowInit = prefs[Keys.ALLOW_INIT] ?: defaults.allowInit,
      skipSynthetic = prefs[Keys.SKIP_SYNTHETIC] ?: defaults.skipSynthetic,
      loaderMode =
        prefs[Keys.LOADER_MODE]?.let { runCatching { LoaderMode.valueOf(it) }.getOrNull() }
          ?: defaults.loaderMode,
      customLoaderClass = prefs[Keys.CUSTOM_LOADER] ?: defaults.customLoaderClass,
      forceCustomLoader = prefs[Keys.FORCE_CUSTOM_LOADER] ?: defaults.forceCustomLoader,
      targetAbis = prefs[Keys.TARGET_ABIS]?.takeIf { it.isNotEmpty() } ?: defaults.targetAbis,
      filterRulesText = resolvedFilter,
      moduleName = prefs[Keys.MODULE_NAME] ?: defaults.moduleName,
      ollvm = resolvedOllvm,
    )
  }

  private fun writeConfig(prefs: MutablePreferences, config: TranspilerConfig) {
    prefs[Keys.JNI_STYLE] = config.jniStyle.name
    prefs[Keys.TARGET_LANG] = config.targetLanguage.name
    prefs[Keys.STRING_XOR] = config.stringEncryption
    prefs[Keys.CF_FLATTENING] = config.controlFlowFlattening
    prefs[Keys.NULL_GUARDS] = config.nullCheckGuards
    prefs[Keys.ALLOW_INIT] = config.allowInit
    prefs[Keys.SKIP_SYNTHETIC] = config.skipSynthetic
    prefs[Keys.LOADER_MODE] = config.loaderMode.name
    prefs[Keys.CUSTOM_LOADER] = config.customLoaderClass
    prefs[Keys.FORCE_CUSTOM_LOADER] = config.forceCustomLoader
    prefs[Keys.TARGET_ABIS] = config.targetAbis
    prefs[Keys.FILTER_RULES_TEXT] = config.filterRulesText
    prefs[Keys.MODULE_NAME] = config.moduleName

    // Keep per-APK filter map synced whenever an active package scope exists.
    val activePkg = prefs[Keys.ACTIVE_FILTER_PACKAGE]?.trim()?.takeIf { it.isNotEmpty() }
    if (activePkg != null) {
      val map = parsePackageFilterMap(prefs[Keys.FILTER_RULES_BY_PACKAGE_JSON]).toMutableMap()
      map[activePkg] = config.filterRulesText
      prefs[Keys.FILTER_RULES_BY_PACKAGE_JSON] = encodePackageFilterMap(map)
    }

    // OLLVM
    prefs[Keys.OLLVM_ENABLED] = config.ollvm.enabled
    prefs[Keys.OLLVM_PRESET] = config.ollvm.preset.name
    prefs[Keys.OLLVM_FLA] = config.ollvm.controlFlowFlattening
    prefs[Keys.OLLVM_SUB] = config.ollvm.instructionSubstitution
    prefs[Keys.OLLVM_SUB_LOOP] = config.ollvm.subLoop
    prefs[Keys.OLLVM_BCF] = config.ollvm.bogusControlFlow
    prefs[Keys.OLLVM_BCF_LOOP] = config.ollvm.bcfLoop
    prefs[Keys.OLLVM_BCF_PROB] = config.ollvm.bcfProb
    prefs[Keys.OLLVM_SPLIT] = config.ollvm.basicBlockSplit
    prefs[Keys.OLLVM_SPLIT_NUM] = config.ollvm.splitNum
    prefs[Keys.OLLVM_SOBF] = config.ollvm.stringObfuscation
    prefs[Keys.OLLVM_16KB_PAGES] = config.ollvm.align16KbPages
    prefs[Keys.OLLVM_CUSTOM_FLAGS] = config.ollvm.customFlags
  }

  val configFlow: Flow<TranspilerConfig> =
    context.dataStore.data.map { prefs -> readConfig(prefs) }

  val packageFilterCountFlow: Flow<Int> =
    context.dataStore.data.map { prefs ->
      parsePackageFilterMap(prefs[Keys.FILTER_RULES_BY_PACKAGE_JSON]).size
    }

  val activeFilterPackageFlow: Flow<String?> =
    context.dataStore.data.map { prefs ->
      prefs[Keys.ACTIVE_FILTER_PACKAGE]?.trim()?.takeIf { it.isNotEmpty() }
    }

  suspend fun saveConfig(config: TranspilerConfig) {
    context.dataStore.edit { prefs -> writeConfig(prefs, config) }
  }

  suspend fun clearPackageFilterProfiles(): TranspilerConfig {
    var updated = TranspilerConfig()
    context.dataStore.edit { prefs ->
      prefs.remove(Keys.FILTER_RULES_BY_PACKAGE_JSON)
      prefs.remove(Keys.ACTIVE_FILTER_PACKAGE)
      updated = readConfig(prefs).copy(filterRulesText = DEFAULT_FILTER_RULES)
      writeConfig(prefs, updated)
    }
    return updated
  }

  suspend fun resetToDefaults(clearPackageFilters: Boolean = true): TranspilerConfig {
    val defaults = TranspilerConfig()
    context.dataStore.edit { prefs ->
      if (clearPackageFilters) {
        prefs.remove(Keys.FILTER_RULES_BY_PACKAGE_JSON)
        prefs.remove(Keys.ACTIVE_FILTER_PACKAGE)
      }
      writeConfig(prefs, defaults)
    }
    return defaults
  }

  /**
   * Atomically transforms persisted [TranspilerConfig] inside a single DataStore transaction,
   * eliminating concurrent read-modify-write races that could overwrite newer filter rules.
   */
  suspend fun updateConfig(transform: (TranspilerConfig) -> TranspilerConfig): TranspilerConfig {
    var updated = TranspilerConfig()
    context.dataStore.edit { prefs ->
      updated = transform(readConfig(prefs))
      writeConfig(prefs, updated)
    }
    return updated
  }

  /**
   * Scopes `filter.txt` persistence per APK package name cleanly.
   * Saves the outgoing package's rules and loads either the incoming package's saved rules
   * or a fresh [DEFAULT_FILTER_RULES].
   */
  suspend fun switchActiveApkPackage(packageName: String?): TranspilerConfig {
    val targetPkg = packageName?.trim()?.takeIf { it.isNotEmpty() }
    var updated = TranspilerConfig()
    context.dataStore.edit { prefs ->
      val currentCfg = readConfig(prefs)
      val prevPkg = prefs[Keys.ACTIVE_FILTER_PACKAGE]?.trim()?.takeIf { it.isNotEmpty() }
      val map = parsePackageFilterMap(prefs[Keys.FILTER_RULES_BY_PACKAGE_JSON]).toMutableMap()

      if (prevPkg != null && prevPkg != targetPkg) {
        map[prevPkg] = currentCfg.filterRulesText
      }

      val nextFilterText =
        if (targetPkg != null) {
          if (targetPkg == prevPkg) currentCfg.filterRulesText
          else map[targetPkg] ?: DEFAULT_FILTER_RULES
        } else {
          currentCfg.filterRulesText
        }

      if (targetPkg != null) {
        prefs[Keys.ACTIVE_FILTER_PACKAGE] = targetPkg
        map[targetPkg] = nextFilterText
      } else {
        prefs.remove(Keys.ACTIVE_FILTER_PACKAGE)
      }

      if (map.size > MAX_CACHED_PACKAGE_FILTERS) {
        val keysToDrop = map.keys.filter { it != targetPkg }.take(map.size - MAX_CACHED_PACKAGE_FILTERS)
        keysToDrop.forEach { map.remove(it) }
      }

      prefs[Keys.FILTER_RULES_BY_PACKAGE_JSON] = encodePackageFilterMap(map)
      updated = currentCfg.copy(filterRulesText = nextFilterText)
      writeConfig(prefs, updated)
    }
    return updated
  }

  private fun parsePackageFilterMap(rawJson: String?): Map<String, String> {
    if (rawJson.isNullOrBlank()) return emptyMap()
    return runCatching {
      JsonMini.parseObject(rawJson)
        .mapNotNull { (k, v) ->
          val text = v as? String ?: return@mapNotNull null
          k to text
        }
        .toMap(linkedMapOf())
    }.getOrDefault(emptyMap())
  }

  private fun encodePackageFilterMap(map: Map<String, String>): String =
    JsonMini.objectJson(map.entries.map { (k, v) -> k to v })

  private companion object {
    const val MAX_CACHED_PACKAGE_FILTERS = 40
  }
}
