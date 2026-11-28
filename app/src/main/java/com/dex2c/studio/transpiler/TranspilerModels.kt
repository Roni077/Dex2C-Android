package com.dex2c.studio.transpiler

import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream

enum class JniBindingStyle(val label: String, val summary: String) {
  REGISTER_NATIVES("RegisterNatives (JNI_OnLoad)", "Binds native tables dynamically at load time—hides symbol names from ELF exports"),
  STATIC_SYMBOLS("Static Java_* Symbols", "Exports standard Java_pkg_Class_method C symbols directly"),
}

enum class TargetCLanguage(val label: String, val extension: String) {
  C11("C11 (<jni.h>)", "c"),
  CPP17("C++17 (env->)", "cpp"),
}

enum class LoaderMode(val label: String, val description: String) {
  AUTO_APP_OR_CUSTOM("Auto App / Fallback Loader", "Uses existing Application class when present, otherwise injects custom loader"),
  CUSTOM_LOADER("Force Custom Loader", "Always generate and bind the configured DccApplication loader class"),
  MANUAL_LOAD_LIBRARY("Manual loadLibrary()", "Emit companion System.loadLibrary() stubs for direct class integration"),
}

val ALL_NDK_ABIS = listOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64")

const val LEGACY_DEFAULT_FILTER_RULES =
  """# codehasan/dex2c filter.txt rules
# Lines starting with ! exclude matching classes/methods
!^L(androidx|android|kotlin|kotlinx|java|javax|com/google)/.*
!.*->(<clinit>)\(.*
.*"""

val MANDATORY_CLOUD_SAFETY_EXCLUSIONS =
  listOf(
    "!^L(androidx|android|kotlin|kotlinx|java|javax|com/google|okhttp3|okio|org/jetbrains|org/intellij|_COROUTINE)/.*",
    "!.*(\\\$\\\$ExternalSyntheticLambda|ComposableSingletons\\\$|/R\\\$|/R\$|/BuildConfig\$).*",
    "!.*;(invokeSuspend|<clinit>).*",
    "!.*->(invokeSuspend|<clinit>)\\(.*",
  )

const val DEFAULT_FILTER_RULES = ".*"

enum class OllvmPreset(val label: String, val summary: String) {
  BALANCED("Balanced", "Recommended: Control flow flattening, instruction substitution, basic block split & 16KB alignment"),
  MAXIMUM("Maximum", "Heavy defense: All passes active with maximum iteration loops & bogus control flow"),
  FAST("Fast / Zero-Overhead", "Lightweight: String XOR & 16KB alignment without LLVM IR bloat"),
  CUSTOM("Custom", "Fine-tune individual passes, loop counts, and custom Clang flags"),
}

data class OllvmConfig(
  val enabled: Boolean = false,
  val preset: OllvmPreset = OllvmPreset.BALANCED,
  val controlFlowFlattening: Boolean = true,     // -mllvm -fla
  val instructionSubstitution: Boolean = true,  // -mllvm -sub
  val subLoop: Int = 3,                         // -mllvm -sub_loop=3
  val bogusControlFlow: Boolean = false,        // -mllvm -bcf
  val bcfLoop: Int = 3,                         // -mllvm -bcf_loop=3
  val bcfProb: Int = 50,                        // -mllvm -bcf_prob=50
  val basicBlockSplit: Boolean = true,          // -mllvm -split
  val splitNum: Int = 3,                        // -mllvm -split_num=3
  val stringObfuscation: Boolean = false,       // -mllvm -sobf
  val align16KbPages: Boolean = true,           // -Wl,-z,max-page-size=16384
  val customFlags: String = "",
) {
  fun buildClangFlags(): String {
    if (!enabled) return ""
    val flags = mutableListOf("-fvisibility=hidden")
    if (controlFlowFlattening) flags += "-mllvm -fla"
    if (basicBlockSplit) {
      flags += "-mllvm -split"
      if (splitNum > 1) flags += "-mllvm -split_num=$splitNum"
    }
    if (instructionSubstitution) {
      flags += "-mllvm -sub"
      if (subLoop > 1) flags += "-mllvm -sub_loop=$subLoop"
    }
    if (stringObfuscation) flags += "-mllvm -sobf"
    if (bogusControlFlow) {
      flags += "-mllvm -bcf"
      if (bcfLoop > 1) flags += "-mllvm -bcf_loop=$bcfLoop"
      if (bcfProb in 1..100) flags += "-mllvm -bcf_prob=$bcfProb"
    }
    if (customFlags.isNotBlank()) flags += customFlags.trim()
    return flags.joinToString(" ")
  }

  fun activePassCount(): Int {
    if (!enabled) return 0
    var count = 0
    if (controlFlowFlattening) count++
    if (instructionSubstitution) count++
    if (bogusControlFlow) count++
    if (basicBlockSplit) count++
    if (stringObfuscation) count++
    if (align16KbPages) count++
    if (customFlags.isNotBlank()) count++
    return count
  }

  fun applyPreset(newPreset: OllvmPreset): OllvmConfig =
    when (newPreset) {
      OllvmPreset.BALANCED -> copy(
        enabled = true,
        preset = newPreset,
        controlFlowFlattening = true,
        instructionSubstitution = true,
        subLoop = 3,
        bogusControlFlow = false,
        basicBlockSplit = true,
        splitNum = 3,
        stringObfuscation = false,
        align16KbPages = true,
      )
      OllvmPreset.MAXIMUM -> copy(
        enabled = true,
        preset = newPreset,
        controlFlowFlattening = true,
        instructionSubstitution = true,
        subLoop = 5,
        bogusControlFlow = true,
        bcfLoop = 5,
        bcfProb = 100,
        basicBlockSplit = true,
        splitNum = 5,
        stringObfuscation = true,
        align16KbPages = true,
      )
      OllvmPreset.FAST -> copy(
        enabled = false,
        preset = newPreset,
        controlFlowFlattening = false,
        instructionSubstitution = false,
        bogusControlFlow = false,
        basicBlockSplit = false,
        stringObfuscation = false,
        align16KbPages = true,
      )
      OllvmPreset.CUSTOM -> copy(
        preset = newPreset,
      )
    }

  companion object {
    fun fromClangFlags(
      rawFlags: String,
      enabled: Boolean,
      align16KbPages: Boolean,
      base: OllvmConfig = OllvmConfig(),
    ): OllvmConfig {
      val trimmed = rawFlags.trim()
      if (trimmed.isEmpty()) {
        return base.copy(
          enabled = enabled,
          align16KbPages = align16KbPages,
          customFlags = if (enabled) "" else base.customFlags,
        )
      }
      val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
      var fla = false
      var sub = false
      var subLoop = base.subLoop
      var bcf = false
      var bcfLoop = base.bcfLoop
      var bcfProb = base.bcfProb
      var split = false
      var splitNum = base.splitNum
      var sobf = false
      val extraTokens = mutableListOf<String>()
      var i = 0
      while (i < tokens.size) {
        val token = tokens[i]
        when {
          token == "-fvisibility=hidden" -> i++
          token == "-mllvm" && i + 1 < tokens.size -> {
            val arg = tokens[i + 1]
            when {
              arg == "-fla" -> fla = true
              arg == "-sub" -> sub = true
              arg.startsWith("-sub_loop=") ->
                subLoop = arg.substringAfter('=').toIntOrNull()?.coerceIn(1, 20) ?: subLoop
              arg == "-bcf" -> bcf = true
              arg.startsWith("-bcf_loop=") ->
                bcfLoop = arg.substringAfter('=').toIntOrNull()?.coerceIn(1, 20) ?: bcfLoop
              arg.startsWith("-bcf_prob=") ->
                bcfProb = arg.substringAfter('=').toIntOrNull()?.coerceIn(1, 100) ?: bcfProb
              arg == "-split" -> split = true
              arg.startsWith("-split_num=") ->
                splitNum = arg.substringAfter('=').toIntOrNull()?.coerceIn(1, 20) ?: splitNum
              arg == "-sobf" -> sobf = true
              else -> {
                extraTokens += token
                extraTokens += arg
              }
            }
            i += 2
          }
          else -> {
            extraTokens += token
            i++
          }
        }
      }
      return base.copy(
        enabled = enabled,
        preset = if (enabled) OllvmPreset.CUSTOM else base.preset,
        controlFlowFlattening = fla,
        instructionSubstitution = sub,
        subLoop = subLoop,
        bogusControlFlow = bcf,
        bcfLoop = bcfLoop,
        bcfProb = bcfProb,
        basicBlockSplit = split,
        splitNum = splitNum,
        stringObfuscation = sobf,
        align16KbPages = align16KbPages,
        customFlags = extraTokens.joinToString(" "),
      )
    }
  }
}

data class DccSignatureConfig(
  val keystorePath: String = "keystore/debug.keystore",
  val alias: String = "androiddebugkey",
  val keystorePass: String = "android",
  val storePass: String = "android",
  val v1Enabled: Boolean = true,
  val v2Enabled: Boolean = true,
  val v3Enabled: Boolean = true,
)

data class TranspilerConfig(
  val jniStyle: JniBindingStyle = JniBindingStyle.REGISTER_NATIVES,
  val targetLanguage: TargetCLanguage = TargetCLanguage.CPP17,
  val stringEncryption: Boolean = true,
  val controlFlowFlattening: Boolean = false,
  val nullCheckGuards: Boolean = true,
  val allowInit: Boolean = false,
  val skipSynthetic: Boolean = true,
  val loaderMode: LoaderMode = LoaderMode.AUTO_APP_OR_CUSTOM,
  val customLoaderClass: String = "amimo.dcc.DccApplication",
  val forceCustomLoader: Boolean = false,
  val targetAbis: Set<String> = setOf("arm64-v8a", "armeabi-v7a"),
  val filterRulesText: String = DEFAULT_FILTER_RULES,
  val moduleName: String = "dex2c_native",
  val ollvm: OllvmConfig = OllvmConfig(),
  val signature: DccSignatureConfig = DccSignatureConfig(),
)

data class TranspileProgress(
  val completedMethods: Int = 0,
  val totalMethods: Int = 0,
  val activeChunkIndex: Int = 1,
  val totalChunks: Int = 1,
) {
  val fraction: Float
    get() =
      if (totalMethods <= 0) 0f
      else (completedMethods.toFloat() / totalMethods.toFloat()).coerceIn(0f, 1f)
}

data class GeneratedFile(
  val fileName: String,
  val zipPath: String,
  val description: String,
  val content: String,
  val backingFile: File? = null,
  val totalByteSize: Long = backingFile?.takeIf { it.exists() }?.length() ?: content.length.toLong(),
  val totalLineCount: Int =
    if (content.isEmpty()) 0
    else content.count { it == '\n' } + (if (content.endsWith('\n')) 0 else 1),
  val isPreviewTruncated: Boolean = false,
) {
  fun openInputStream(): InputStream =
    if (backingFile != null && backingFile.exists()) {
      FileInputStream(backingFile)
    } else {
      ByteArrayInputStream(content.toByteArray(Charsets.UTF_8))
    }
}

data class GeneratedBundle(
  val sourceFile: GeneratedFile,
  val headerFile: GeneratedFile,
  val androidMkFile: GeneratedFile,
  val applicationMkFile: GeneratedFile,
  val cmakeFile: GeneratedFile,
  val dccCfgFile: GeneratedFile,
  val filterTxtFile: GeneratedFile,
  val loaderStubFile: GeneratedFile,
  val transpiledMethodCount: Int,
  val instructionCount: Int,
  val warnings: List<String>,
  val sourceFiles: List<GeneratedFile> = listOf(sourceFile),
  val loaderSmaliFile: GeneratedFile? = null,
) {
  val allFiles: List<GeneratedFile>
    get() =
      buildList {
        addAll(sourceFiles)
        add(headerFile)
        add(androidMkFile)
        add(applicationMkFile)
        add(cmakeFile)
        add(dccCfgFile)
        add(filterTxtFile)
        add(loaderStubFile)
        if (loaderSmaliFile != null) add(loaderSmaliFile)
      }
}
