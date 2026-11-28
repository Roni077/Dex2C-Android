package com.dex2c.studio.nativeengine

import android.util.Log
import com.dex2c.studio.cloud.JsonMini
import com.dex2c.studio.dex.SmaliEditorEngine

/**
 * Token span representing a classified region within an editor line.
 * Offsets are UTF-16 code units matching Jetpack Compose [AnnotatedString] ranges.
 */
data class NativeTokenSpan(
  val lineOffset: Int,
  val startCol: Int,
  val endCol: Int,
  val kind: Int,
) {
  companion object {
    const val KIND_NONE = 0
    const val KIND_DIRECTIVE = 1      // .class, .method, .registers, etc.
    const val KIND_OPCODE = 2         // invoke-*, return, goto, const, etc.
    const val KIND_REGISTER = 3       // v0, p1, etc.
    const val KIND_LABEL_DEF = 4      // :cond_0 at line start
    const val KIND_LABEL_REF = 5      // :cond_0 in branch instruction
    const val KIND_MEMBER_REF = 6     // ->methodName or ->fieldName
    const val KIND_TYPE_DESCRIPTOR = 7// Lcom/example/Class;
    const val KIND_STRING_LITERAL = 8 // "Hello World"
    const val KIND_COMMENT = 9        // # ...
    const val KIND_NUMBER = 10        // 0x1, 100
    const val KIND_FILTER_EXCLUSION = 11 // !exclusion rule
    const val KIND_FILTER_EXACT = 12     // =exact rule
    const val KIND_FILTER_PATTERN = 13   // pattern or wildcard match rule
    const val KIND_FILTER_INVALID = 14   // invalid regex syntax in filter.txt
  }
}

data class NativeFilterRuleError(
  val lineIndex: Int,
  val rule: String,
  val message: String,
)

data class NativeFilterStats(
  val totalRules: Int = 0,
  val exclusionRules: Int = 0,
  val inclusionRules: Int = 0,
  val exactRules: Int = 0,
  val invalidRules: Int = 0,
  val commentLines: Int = 0,
  val totalLines: Int = 0,
  val errors: List<NativeFilterRuleError> = emptyList(),
)

data class NativeRenderedLine(
  val lineIndex: Int,
  val text: String,
  val spans: List<NativeTokenSpan>,
  val error: String? = null,
)

/**
 * Unified interface for an interactive code editor session.
 * Backed by high-performance Rust native engine (`librust_dex2c.so`) with
 * fallback to Kotlin in-memory implementation for JVM unit tests / Robolectric.
 */
interface EditorSessionInterface : AutoCloseable {
  val lineCount: Int
  fun getLines(startLine: Int, count: Int): List<String>
  fun getLineTokens(startLine: Int, count: Int): List<List<NativeTokenSpan>>
  fun getRenderedLines(startLine: Int, count: Int): List<NativeRenderedLine>
  fun getFilterStats(): NativeFilterStats
  fun applyEdit(startChar: Int, endChar: Int, text: String)
  fun replaceAll(text: String)
  fun undo(): Int?
  fun redo(): Int?
  fun canUndo(): Boolean
  fun canRedo(): Boolean
  fun resolveLabelJump(lineIndex: Int): Int?
  fun getFullText(): String
  fun setGrammar(grammar: Int)
}

/**
 * High-performance editor session backed by the Rust B-Tree rope engine.
 */
class NativeEditorSession(private var handle: Long) : EditorSessionInterface {

  override val lineCount: Int
    get() {
      if (handle == 0L) return 0
      return EditorNativeEngine.nativeGetLineCount(handle)
    }

  override fun getLines(startLine: Int, count: Int): List<String> {
    if (handle == 0L || count <= 0) return emptyList()
    val arr = EditorNativeEngine.nativeGetLines(handle, startLine, count) ?: return emptyList()
    return arr.toList()
  }

  override fun getLineTokens(startLine: Int, count: Int): List<List<NativeTokenSpan>> {
    if (handle == 0L || count <= 0) return emptyList()
    val flat = EditorNativeEngine.nativeGetLineTokens(handle, startLine, count) ?: return emptyList()
    val result = ArrayList<MutableList<NativeTokenSpan>>(count)
    for (i in 0 until count) {
      result.add(mutableListOf())
    }

    var i = 0
    while (i + 3 < flat.size) {
      val lineOffset = flat[i]
      val startCol = flat[i + 1]
      val endCol = flat[i + 2]
      val kind = flat[i + 3]
      if (lineOffset in 0 until count) {
        result[lineOffset].add(NativeTokenSpan(lineOffset, startCol, endCol, kind))
      }
      i += 4
    }

    return result
  }

  override fun getRenderedLines(startLine: Int, count: Int): List<NativeRenderedLine> {
    if (handle == 0L || count <= 0) return emptyList()
    val json = EditorNativeEngine.nativeGetRenderedLinesJson(handle, startLine, count)
    if (!json.isNullOrBlank()) {
      parseRenderedLinesJson(json, startLine)?.let { return it }
    }
    val lines = getLines(startLine, count)
    val tokens = getLineTokens(startLine, count)
    return lines.mapIndexed { offset, text ->
      NativeRenderedLine(
        lineIndex = startLine + offset,
        text = text,
        spans = tokens.getOrElse(offset) { emptyList() },
        error = null,
      )
    }
  }

  override fun getFilterStats(): NativeFilterStats {
    if (handle == 0L) return NativeFilterStats()
    val json = EditorNativeEngine.nativeGetFilterStatsJson(handle)
    if (!json.isNullOrBlank()) {
      parseFilterStatsJson(json)?.let { return it }
    }
    return computeFilterStatsFallback(getLines(0, lineCount))
  }

  override fun applyEdit(startChar: Int, endChar: Int, text: String) {
    if (handle != 0L) {
      EditorNativeEngine.nativeApplyEdit(handle, startChar, endChar, text)
    }
  }

  override fun replaceAll(text: String) {
    if (handle != 0L) {
      EditorNativeEngine.nativeReplaceAll(handle, text)
    }
  }

  override fun undo(): Int? {
    if (handle == 0L) return null
    val res = EditorNativeEngine.nativeUndo(handle)
    return if (res >= 0) res else null
  }

  override fun redo(): Int? {
    if (handle == 0L) return null
    val res = EditorNativeEngine.nativeRedo(handle)
    return if (res >= 0) res else null
  }

  override fun canUndo(): Boolean {
    return handle != 0L && EditorNativeEngine.nativeCanUndo(handle)
  }

  override fun canRedo(): Boolean {
    return handle != 0L && EditorNativeEngine.nativeCanRedo(handle)
  }

  override fun resolveLabelJump(lineIndex: Int): Int? {
    if (handle == 0L) return null
    val target = EditorNativeEngine.nativeResolveLabelJump(handle, lineIndex)
    return if (target >= 0) target else null
  }

  override fun getFullText(): String {
    if (handle == 0L) return ""
    return EditorNativeEngine.nativeGetFullText(handle) ?: ""
  }

  override fun setGrammar(grammar: Int) {
    if (handle != 0L) {
      EditorNativeEngine.nativeSetGrammar(handle, grammar)
    }
  }

  override fun close() {
    if (handle != 0L) {
      EditorNativeEngine.nativeDestroySession(handle)
      handle = 0L
    }
  }

  private fun parseRenderedLinesJson(rawJson: String, startLine: Int): List<NativeRenderedLine>? =
    runCatching {
      val root = JsonMini.parseObject("{\"lines\":$rawJson}")
      val list = root["lines"] as? List<*> ?: return@runCatching null
      list.mapIndexedNotNull { idx, item ->
        val map = item as? Map<*, *> ?: return@mapIndexedNotNull null
        val lineIndex = (map["line_index"] as? Number)?.toInt() ?: (startLine + idx)
        val text = map["text"] as? String ?: ""
        val error = map["error"] as? String
        val rawSpans = map["spans"] as? List<*> ?: emptyList<Any?>()
        val spans =
          rawSpans.mapNotNull { sp ->
            val sm = sp as? Map<*, *> ?: return@mapNotNull null
            NativeTokenSpan(
              lineOffset = idx,
              startCol = (sm["start_col"] as? Number)?.toInt() ?: 0,
              endCol = (sm["end_col"] as? Number)?.toInt() ?: 0,
              kind = (sm["kind"] as? Number)?.toInt() ?: NativeTokenSpan.KIND_NONE,
            )
          }
        NativeRenderedLine(lineIndex = lineIndex, text = text, spans = spans, error = error)
      }
    }.getOrNull()

  private fun parseFilterStatsJson(rawJson: String): NativeFilterStats? =
    runCatching {
      val map = JsonMini.parseObject(rawJson)
      val rawErrors = map["errors"] as? List<*> ?: emptyList<Any?>()
      val errors =
        rawErrors.mapNotNull { item ->
          val em = item as? Map<*, *> ?: return@mapNotNull null
          NativeFilterRuleError(
            lineIndex = (em["line_index"] as? Number)?.toInt() ?: 0,
            rule = em["rule"] as? String ?: "",
            message = em["message"] as? String ?: "Invalid regex",
          )
        }
      NativeFilterStats(
        totalRules = (map["total_rules"] as? Number)?.toInt() ?: 0,
        exclusionRules = (map["exclusion_rules"] as? Number)?.toInt() ?: 0,
        inclusionRules = (map["inclusion_rules"] as? Number)?.toInt() ?: 0,
        exactRules = (map["exact_rules"] as? Number)?.toInt() ?: 0,
        invalidRules = (map["invalid_rules"] as? Number)?.toInt() ?: errors.size,
        commentLines = (map["comment_lines"] as? Number)?.toInt() ?: 0,
        totalLines = (map["total_lines"] as? Number)?.toInt() ?: 0,
        errors = errors,
      )
    }.getOrNull()
}

/**
 * Pure Kotlin in-memory fallback session for Robolectric and JVM unit test environments
 * where `librust_dex2c.so` is not loaded. Mirrors Rust `FilterTokenizer` validation and offsets.
 */
class KotlinFallbackEditorSession(
  initialText: String,
  private var grammar: Int = EditorNativeEngine.GRAMMAR_SMALI,
) : EditorSessionInterface {
  private val lines = initialText.splitToMutableLines()
  private val undoStack = mutableListOf<String>()
  private val redoStack = mutableListOf<String>()

  override val lineCount: Int
    get() = lines.size

  override fun getLines(startLine: Int, count: Int): List<String> {
    if (startLine < 0 || startLine >= lines.size || count <= 0) return emptyList()
    val end = (startLine + count).coerceAtMost(lines.size)
    return lines.subList(startLine, end).toList()
  }

  override fun getLineTokens(startLine: Int, count: Int): List<List<NativeTokenSpan>> {
    val chunk = getLines(startLine, count)
    return chunk.mapIndexed { offset, line ->
      tokenizeLine(offset, line)
    }
  }

  override fun getRenderedLines(startLine: Int, count: Int): List<NativeRenderedLine> {
    val chunk = getLines(startLine, count)
    return chunk.mapIndexed { offset, line ->
      val analyzed = if (grammar == EditorNativeEngine.GRAMMAR_FILTER_TXT) analyzeFilterLineKotlin(line) else null
      NativeRenderedLine(
        lineIndex = startLine + offset,
        text = line,
        spans = tokenizeLine(offset, line),
        error = analyzed?.second,
      )
    }
  }

  override fun getFilterStats(): NativeFilterStats = computeFilterStatsFallback(lines)

  override fun applyEdit(startChar: Int, endChar: Int, text: String) {
    val full = getFullText()
    undoStack.add(full)
    redoStack.clear()
    val sb = StringBuilder(full)
    val safeStart = startChar.coerceIn(0, sb.length)
    val safeEnd = endChar.coerceIn(safeStart, sb.length)
    sb.replace(safeStart, safeEnd, text)
    lines.clear()
    lines.addAll(sb.toString().splitToMutableLines())
  }

  override fun replaceAll(text: String) {
    val full = getFullText()
    if (full == text) return
    undoStack.add(full)
    redoStack.clear()
    lines.clear()
    lines.addAll(text.splitToMutableLines())
  }

  override fun undo(): Int? {
    if (undoStack.isEmpty()) return null
    val prev = undoStack.removeAt(undoStack.lastIndex)
    redoStack.add(getFullText())
    lines.clear()
    lines.addAll(prev.splitToMutableLines())
    return 0
  }

  override fun redo(): Int? {
    if (redoStack.isEmpty()) return null
    val next = redoStack.removeAt(redoStack.lastIndex)
    undoStack.add(getFullText())
    lines.clear()
    lines.addAll(next.splitToMutableLines())
    return 0
  }

  override fun canUndo(): Boolean = undoStack.isNotEmpty()
  override fun canRedo(): Boolean = redoStack.isNotEmpty()

  override fun resolveLabelJump(lineIndex: Int): Int? {
    return SmaliEditorEngine.resolveLabelJumpForLine(lines, lineIndex)?.lineIndex
  }

  override fun getFullText(): String = lines.joinToString("\n")

  override fun setGrammar(grammar: Int) {
    this.grammar = grammar
  }

  override fun close() {
    lines.clear()
    undoStack.clear()
    redoStack.clear()
  }

  private fun tokenizeLine(offset: Int, line: String): List<NativeTokenSpan> {
    val spans = mutableListOf<NativeTokenSpan>()
    val trimmed = line.trimStart()
    val leadingSpaces = line.length - trimmed.length
    if (trimmed.isEmpty()) return spans

    if (grammar == EditorNativeEngine.GRAMMAR_FILTER_TXT) {
      val commentIdx = findUnescapedHash(line)
      val ruleEnd = if (commentIdx >= 0) commentIdx else line.length
      if (ruleEnd > leadingSpaces && !trimmed.startsWith("#")) {
        val ruleContent = line.substring(leadingSpaces, ruleEnd).trimEnd()
        if (ruleContent.isNotEmpty()) {
          val kind = analyzeFilterLineKotlin(line)?.first ?: NativeTokenSpan.KIND_FILTER_PATTERN
          spans.add(NativeTokenSpan(offset, leadingSpaces, leadingSpaces + ruleContent.length, kind))
        }
      }
      if (commentIdx >= 0) {
        spans.add(NativeTokenSpan(offset, commentIdx, line.length, NativeTokenSpan.KIND_COMMENT))
      }
      return spans
    }

    if (trimmed.startsWith("#")) {
      spans.add(NativeTokenSpan(offset, leadingSpaces, line.length, NativeTokenSpan.KIND_COMMENT))
      return spans
    }

    if (trimmed.startsWith(".")) {
      val word = trimmed.split(" ", "\t").firstOrNull() ?: trimmed
      spans.add(NativeTokenSpan(offset, leadingSpaces, leadingSpaces + word.length, NativeTokenSpan.KIND_DIRECTIVE))
    } else if (trimmed.startsWith(":")) {
      val word = trimmed.split(" ", "\t").firstOrNull() ?: trimmed
      spans.add(NativeTokenSpan(offset, leadingSpaces, leadingSpaces + word.length, NativeTokenSpan.KIND_LABEL_DEF))
    }

    return spans
  }
}

private fun String.splitToMutableLines(): MutableList<String> =
  this.lines().toMutableList()

private fun findUnescapedHash(line: String): Int {
  var escaped = false
  for (i in line.indices) {
    val ch = line[i]
    if (escaped) {
      escaped = false
      continue
    }
    if (ch == '\\') {
      escaped = true
      continue
    }
    if (ch == '#') return i
  }
  return -1
}

private fun analyzeFilterLineKotlin(line: String): Pair<Int, String?>? {
  val trimmedStart = line.trimStart()
  if (trimmedStart.isEmpty()) return null
  if (trimmedStart.startsWith("#")) return NativeTokenSpan.KIND_COMMENT to null

  val commentIdx = findUnescapedHash(line)
  val ruleRaw = (if (commentIdx >= 0) line.substring(0, commentIdx) else line).trim()
  if (ruleRaw.isEmpty()) return null

  return when {
    ruleRaw.startsWith("!") -> {
      val pat = ruleRaw.substring(1).trim()
      if (pat.isEmpty()) {
        NativeTokenSpan.KIND_FILTER_INVALID to "Empty exclusion pattern after '!'"
      } else {
        val err = runCatching { Regex(pat) }.exceptionOrNull()?.message
        if (err != null) NativeTokenSpan.KIND_FILTER_INVALID to "Invalid regex: $err"
        else NativeTokenSpan.KIND_FILTER_EXCLUSION to null
      }
    }
    ruleRaw.startsWith("=") -> {
      val exact = ruleRaw.substring(1).trim()
      if (exact.isEmpty()) NativeTokenSpan.KIND_FILTER_INVALID to "Empty exact signature after '='"
      else NativeTokenSpan.KIND_FILTER_EXACT to null
    }
    else -> {
      val err = runCatching { Regex(ruleRaw) }.exceptionOrNull()?.message
      if (err != null) NativeTokenSpan.KIND_FILTER_INVALID to "Invalid regex: $err"
      else NativeTokenSpan.KIND_FILTER_PATTERN to null
    }
  }
}

private fun computeFilterStatsFallback(lines: List<String>): NativeFilterStats {
  var totalRules = 0
  var exclusionRules = 0
  var inclusionRules = 0
  var exactRules = 0
  var invalidRules = 0
  var commentLines = 0
  val errors = mutableListOf<NativeFilterRuleError>()

  lines.forEachIndexed { idx, line ->
    val analyzed = analyzeFilterLineKotlin(line) ?: return@forEachIndexed
    val (kind, err) = analyzed
    if (kind == NativeTokenSpan.KIND_COMMENT) {
      commentLines++
      return@forEachIndexed
    }
    totalRules++
    if (err != null) {
      invalidRules++
      errors += NativeFilterRuleError(idx, line.trim(), err)
    } else when (kind) {
      NativeTokenSpan.KIND_FILTER_EXCLUSION -> exclusionRules++
      NativeTokenSpan.KIND_FILTER_EXACT -> exactRules++
      else -> inclusionRules++
    }
  }

  return NativeFilterStats(
    totalRules = totalRules,
    exclusionRules = exclusionRules,
    inclusionRules = inclusionRules,
    exactRules = exactRules,
    invalidRules = invalidRules,
    commentLines = commentLines,
    totalLines = lines.size,
    errors = errors,
  )
}

/**
 * JNI bridge facade to the high-performance Rust Editor Native Engine.
 */
object EditorNativeEngine {

  private const val TAG = "EditorNativeEngine"

  const val GRAMMAR_SMALI = 0
  const val GRAMMAR_FILTER_TXT = 1

  fun createSession(initialText: String, grammar: Int = GRAMMAR_SMALI): EditorSessionInterface {
    if (DexNativeEngine.isAvailable) {
      try {
        val handle =
          if (grammar == GRAMMAR_SMALI) {
            nativeCreateSession(initialText)
          } else {
            runCatching { nativeCreateSessionWithGrammar(initialText, grammar) }
              .getOrElse {
                val legacy = nativeCreateSession(initialText)
                if (legacy != 0L) nativeSetGrammar(legacy, grammar)
                legacy
              }
          }
        if (handle != 0L) {
          return NativeEditorSession(handle)
        }
      } catch (e: Throwable) {
        Log.w(TAG, "Failed to create native editor session, falling back to Kotlin: ${e.message}")
      }
    }
    return KotlinFallbackEditorSession(initialText, grammar)
  }

  // --- External JNI Declarations ---

  @JvmStatic
  external fun nativeCreateSession(initialText: String): Long

  @JvmStatic
  external fun nativeCreateSessionWithGrammar(initialText: String, grammar: Int): Long

  @JvmStatic
  external fun nativeDestroySession(handle: Long)

  @JvmStatic
  external fun nativeSetGrammar(handle: Long, grammar: Int)

  @JvmStatic
  external fun nativeGetLineCount(handle: Long): Int

  @JvmStatic
  external fun nativeGetLines(handle: Long, startLine: Int, count: Int): Array<String>?

  @JvmStatic
  external fun nativeGetLineTokens(handle: Long, startLine: Int, count: Int): IntArray?

  @JvmStatic
  external fun nativeGetFilterStatsJson(handle: Long): String?

  @JvmStatic
  external fun nativeGetRenderedLinesJson(handle: Long, startLine: Int, count: Int): String?

  @JvmStatic
  external fun nativeApplyEdit(handle: Long, startChar: Int, endChar: Int, replacement: String)

  @JvmStatic
  external fun nativeReplaceAll(handle: Long, newText: String)

  @JvmStatic
  external fun nativeUndo(handle: Long): Int

  @JvmStatic
  external fun nativeRedo(handle: Long): Int

  @JvmStatic
  external fun nativeCanUndo(handle: Long): Boolean

  @JvmStatic
  external fun nativeCanRedo(handle: Long): Boolean

  @JvmStatic
  external fun nativeResolveLabelJump(handle: Long, lineIndex: Int): Int

  @JvmStatic
  external fun nativeGetFullText(handle: Long): String?

  @JvmStatic
  external fun nativeSearch(
    handle: Long,
    query: String,
    isRegex: Boolean,
    caseSensitive: Boolean,
    maxResults: Int,
  ): String?
}
