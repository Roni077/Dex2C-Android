package com.dex2c.studio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dex2c.studio.data.SmaliSyntaxTheme
import com.dex2c.studio.nativeengine.EditorNativeEngine
import com.dex2c.studio.nativeengine.NativeRenderedLine
import com.dex2c.studio.nativeengine.NativeTokenSpan
import com.dex2c.studio.ui.theme.LocalMonoTextStyles
import com.dex2c.studio.ui.theme.LocalSyntaxPalette
import com.dex2c.studio.ui.theme.SyntaxPalette
import com.dex2c.studio.ui.theme.resolveSmaliSyntaxPalette

private const val RENDER_PAGE_SIZE = 64

/**
 * Virtualized editor for `filter.txt` rules backed persistently by the Rust B-Tree rope & tokenizer
 * (`librust_dex2c.so` / `dex2c-editor` `FilterTokenizer`), with fallback for JVM unit tests.
 */
@Composable
fun FilterRustEditor(
  filterText: String,
  onFilterTextChanged: (String) -> Unit,
  modifier: Modifier = Modifier,
  isReadOnly: Boolean = false,
  syntaxTheme: SmaliSyntaxTheme = SmaliSyntaxTheme.APP_DEFAULT,
  fontSizeSp: Int = 12,
  showLineNumbers: Boolean = true,
  wordWrap: Boolean = true,
) {
  val defaultPalette = LocalSyntaxPalette.current
  val resolvedPalette =
    remember(syntaxTheme, defaultPalette) {
      resolveSmaliSyntaxPalette(syntaxTheme, defaultPalette)
    }
  val monoStyles = LocalMonoTextStyles.current
  val currentOnTextChanged by rememberUpdatedState(onFilterTextChanged)

  // Persistent Rust FilterTxt session across edits; updates in-place instead of re-allocating.
  val session = remember {
    EditorNativeEngine.createSession(filterText, EditorNativeEngine.GRAMMAR_FILTER_TXT)
  }
  var sessionRevision by remember { mutableIntStateOf(0) }

  LaunchedEffect(filterText) {
    if (session.getFullText() != filterText) {
      session.replaceAll(filterText)
      sessionRevision++
    }
  }

  DisposableEffect(session) {
    onDispose {
      session.close()
    }
  }

  val lineCount = remember(sessionRevision) { session.lineCount }
  val filterStats = remember(sessionRevision) { session.getFilterStats() }
  val renderedPageCache = remember(sessionRevision) { HashMap<Int, List<NativeRenderedLine>>() }

  fun getRenderedLine(lineIdx: Int): NativeRenderedLine {
    val pageIdx = lineIdx / RENDER_PAGE_SIZE
    val page =
      renderedPageCache.getOrPut(pageIdx) {
        session.getRenderedLines(pageIdx * RENDER_PAGE_SIZE, RENDER_PAGE_SIZE)
      }
    val offset = lineIdx - (pageIdx * RENDER_PAGE_SIZE)
    return page.getOrNull(offset) ?: NativeRenderedLine(lineIdx, "", emptyList(), null)
  }

  val listState = rememberLazyListState()
  val hScroll = rememberScrollState()

  var editingLineIndex by remember { mutableStateOf<Int?>(null) }
  var isBulkEditOpen by remember { mutableStateOf(false) }

  val lineDigits = remember(lineCount) {
    lineCount.coerceAtLeast(1).toString().length.coerceAtLeast(2)
  }
  val gutterWidth = (lineDigits * 8 + 14).dp
  val baseMonoStyle = monoStyles.codeSmall
  val fontSp = fontSizeSp.sp
  val lineNumberSp = (fontSizeSp - 1).coerceAtLeast(10).sp
  val lineHeightSp = (fontSizeSp + 6).sp

  fun commitSessionChange(newFullText: String) {
    session.replaceAll(newFullText)
    sessionRevision++
    currentOnTextChanged(newFullText)
  }

  Column(
    modifier =
      modifier
        .testTag("input_filter_txt")
        .clip(MaterialTheme.shapes.small)
        .background(resolvedPalette.codeBackground)
        .border(
          1.dp,
          MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
          MaterialTheme.shapes.small,
        ),
  ) {
    // --- Header Toolbar ---
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f))
          .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = "${filterStats.totalRules} rules (${filterStats.exclusionRules} excl)",
        style = monoStyles.badgeMono,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (filterStats.invalidRules > 0) {
        Surface(
          shape = MaterialTheme.shapes.extraSmall,
          color = MaterialTheme.colorScheme.errorContainer,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.ErrorOutline,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.size(12.dp),
            )
            Text(
              text = "${filterStats.invalidRules} invalid",
              style = monoStyles.badgeMono,
              color = MaterialTheme.colorScheme.onErrorContainer,
            )
          }
        }
      }

      Spacer(Modifier.weight(1f))

      // Direct / Bulk Edit button ONLY
      if (!isReadOnly) {
        IconButton(
          onClick = { isBulkEditOpen = true },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("filter_bulk_edit_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Edit,
            contentDescription = "Edit Raw Text",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }

    // --- Virtualized Editor Code List (backed by batched Rust renders) ---
    SelectionContainer(modifier = Modifier.weight(1f).fillMaxWidth()) {
      val columnModifier =
        Modifier
          .fillMaxSize()
          .then(if (!wordWrap) Modifier.horizontalScroll(hScroll) else Modifier)
          .padding(horizontal = 8.dp, vertical = 6.dp)

      LazyColumn(
        state = listState,
        modifier = columnModifier.testTag("filter_code_list"),
      ) {
        items(
          count = lineCount,
          key = { it },
        ) { lineIdx ->
          val renderedLine =
            remember(sessionRevision, lineIdx) {
              getRenderedLine(lineIdx)
            }

          val annotatedLine =
            remember(renderedLine, resolvedPalette) {
              buildAnnotatedFilterLine(
                text = renderedLine.text,
                spans = renderedLine.spans,
                palette = resolvedPalette,
              )
            }

          val lineBg =
            if (renderedLine.error != null) {
              MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f)
            } else {
              Color.Transparent
            }

          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .background(lineBg)
                .clickable(enabled = !isReadOnly) {
                  editingLineIndex = lineIdx
                }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.Top,
          ) {
            if (showLineNumbers) {
              Text(
                text = "${lineIdx + 1}",
                style = baseMonoStyle.copy(
                  color =
                    if (renderedLine.error != null) resolvedPalette.filterInvalid
                    else resolvedPalette.lineNumber,
                  fontSize = lineNumberSp,
                  lineHeight = lineHeightSp,
                  textAlign = TextAlign.End,
                ),
                modifier =
                  Modifier
                    .width(gutterWidth)
                    .padding(end = 8.dp),
              )
            }

            Column(modifier = if (wordWrap) Modifier.weight(1f) else Modifier) {
              Text(
                text = annotatedLine,
                style = baseMonoStyle.copy(
                  fontSize = fontSp,
                  lineHeight = lineHeightSp,
                ),
                softWrap = wordWrap,
              )
              if (renderedLine.error != null) {
                Text(
                  text = renderedLine.error,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.error,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }
    }
  }

  // --- Line Edit Dialog ---
  if (editingLineIndex != null) {
    val lineIdx = editingLineIndex!!
    val currentLineText =
      remember(sessionRevision, lineIdx) {
        session.getLines(lineIdx, 1).firstOrNull() ?: ""
      }
    var editedText by remember(sessionRevision, lineIdx, currentLineText) {
      mutableStateOf(currentLineText)
    }

    AlertDialog(
      onDismissRequest = { editingLineIndex = null },
      shape = MaterialTheme.shapes.large,
      title = {
        Text(
          text = "Edit Rule (Line ${lineIdx + 1})",
          style = MaterialTheme.typography.titleLarge,
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = editedText,
            onValueChange = { editedText = it },
            label = { Text("Rule Syntax") },
            textStyle = monoStyles.codeSmall,
            shape = MaterialTheme.shapes.extraSmall,
            modifier = Modifier.fillMaxWidth().testTag("filter_line_edit_input"),
          )
          Text(
            text = "Prefix '!': exclude  •  '=': exact match  •  '#': comment",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val allLines = session.getLines(0, session.lineCount).toMutableList()
            if (lineIdx in allLines.indices) {
              allLines[lineIdx] = editedText
              commitSessionChange(allLines.joinToString("\n"))
            }
            editingLineIndex = null
          },
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          TextButton(
            onClick = {
              val allLines = session.getLines(0, session.lineCount).toMutableList()
              if (lineIdx in allLines.indices) {
                allLines.removeAt(lineIdx)
                commitSessionChange(allLines.joinToString("\n"))
              }
              editingLineIndex = null
            },
          ) {
            Icon(
              imageVector = Icons.Rounded.DeleteOutline,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text("Delete Line", color = MaterialTheme.colorScheme.error)
          }

          TextButton(onClick = { editingLineIndex = null }) {
            Text("Cancel")
          }
        }
      },
    )
  }

  // --- Bulk / Raw Edit Dialog ---
  if (isBulkEditOpen) {
    val sessionSnapshot = remember(sessionRevision, isBulkEditOpen) { session.getFullText() }
    var rawText by remember(sessionRevision, isBulkEditOpen, sessionSnapshot) {
      mutableStateOf(sessionSnapshot)
    }

    AlertDialog(
      onDismissRequest = { isBulkEditOpen = false },
      shape = MaterialTheme.shapes.large,
      title = {
        Text(
          text = "Edit Raw filter.txt",
          style = MaterialTheme.typography.titleLarge,
        )
      },
      text = {
        OutlinedTextField(
          value = rawText,
          onValueChange = { rawText = it },
          shape = MaterialTheme.shapes.small,
          textStyle = monoStyles.codeSmall,
          modifier =
            Modifier
              .fillMaxWidth()
              .height(300.dp)
              .testTag("filter_bulk_edit_input"),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            commitSessionChange(rawText)
            isBulkEditOpen = false
          },
        ) {
          Text("Apply Changes")
        }
      },
      dismissButton = {
        OutlinedButton(onClick = { isBulkEditOpen = false }) {
          Text("Cancel")
        }
      },
    )
  }
}

/**
 * Builds syntax-highlighted [AnnotatedString] specifically for `filter.txt` rules
 * using Material You / [SyntaxPalette] semantic colors.
 */
internal fun buildAnnotatedFilterLine(
  text: String,
  spans: List<NativeTokenSpan>,
  palette: SyntaxPalette,
  searchQuery: String = "",
): AnnotatedString {
  if (text.isEmpty()) {
    return AnnotatedString("")
  }

  return buildAnnotatedString {
    append(text)
    addStyle(SpanStyle(color = palette.defaultText), 0, text.length)

    for (span in spans) {
      val start = span.startCol.coerceIn(0, text.length)
      val end = span.endCol.coerceIn(start, text.length)
      if (start < end) {
        val (color, fontWeight, decoration) =
          when (span.kind) {
            NativeTokenSpan.KIND_COMMENT -> Triple(palette.comment, FontWeight.Normal, null)
            NativeTokenSpan.KIND_FILTER_EXCLUSION -> Triple(palette.filterExclusion, FontWeight.SemiBold, null)
            NativeTokenSpan.KIND_FILTER_EXACT -> Triple(palette.filterExact, FontWeight.Medium, null)
            NativeTokenSpan.KIND_FILTER_PATTERN -> Triple(palette.filterPattern, FontWeight.Normal, null)
            NativeTokenSpan.KIND_FILTER_INVALID ->
              Triple(palette.filterInvalid, FontWeight.SemiBold, TextDecoration.Underline)
            else -> Triple(palette.defaultText, FontWeight.Normal, null)
          }

        addStyle(
          SpanStyle(
            color = color,
            fontWeight = fontWeight,
            textDecoration = decoration,
          ),
          start,
          end,
        )
      }
    }

    if (searchQuery.isNotBlank()) {
      var searchStart = 0
      while (searchStart < text.length) {
        val foundIndex = text.indexOf(searchQuery, searchStart, ignoreCase = true)
        if (foundIndex == -1) break
        val foundEnd = (foundIndex + searchQuery.length).coerceAtMost(text.length)
        addStyle(
          SpanStyle(
            background = palette.searchMatchBackground,
            fontWeight = FontWeight.SemiBold,
          ),
          foundIndex,
          foundEnd,
        )
        searchStart = foundEnd
      }
    }
  }
}
