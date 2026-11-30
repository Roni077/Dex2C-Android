package com.dex2c.studio.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dex2c.studio.R
import com.dex2c.studio.cloud.WorkflowLogViewerState
import com.dex2c.studio.ui.theme.JetBrainsMonoFontFamily

@Composable
fun WorkflowLogDialog(
  state: WorkflowLogViewerState,
  onDismiss: () -> Unit,
  onCopyLog: (String) -> Unit,
  onOpenBrowserUrl: ((String) -> Unit)? = null,
) {
  var filterQuery by remember { mutableStateOf("") }
  val listState = rememberLazyListState()

  val rawLines = remember(state.logText) {
    if (state.logText.isBlank()) emptyList() else state.logText.lines()
  }

  val displayLines = remember(rawLines, filterQuery) {
    if (filterQuery.isBlank()) rawLines
    else rawLines.filter { it.contains(filterQuery, ignoreCase = true) }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier
        .fillMaxSize()
        .padding(16.dp)
        .testTag("workflow_log_dialog"),
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      tonalElevation = 6.dp,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(20.dp)
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
          ) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
              modifier = Modifier.size(38.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  Icons.Rounded.Terminal,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
            Column {
              Text(
                text = if (state.runNumber != null) "Build Log • Run #${state.runNumber}" else "Workflow Build Log",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
              )
              val lineInfo = if (filterQuery.isNotBlank()) {
                "Matching ${displayLines.size} / ${rawLines.size} lines"
              } else if (rawLines.isNotEmpty()) {
                "${rawLines.size} lines"
              } else ""
              val subText = buildString {
                append("Run ID: ${state.runId}")
                state.conclusion?.let {
                  append(" • ")
                  append(it.uppercase())
                }
                if (lineInfo.isNotBlank()) {
                  append(" • ")
                  append(lineInfo)
                }
              }
              Text(
                text = subText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = JetBrainsMonoFontFamily,
              )
            }
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_cancel))
          }
        }

        Spacer(Modifier.height(12.dp))

        // Search Filter
        if (!state.isLoading && state.logText.isNotBlank()) {
          OutlinedTextField(
            value = filterQuery,
            onValueChange = { filterQuery = it },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            placeholder = { Text("Filter log output (e.g. error, clang, dcc)...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
              if (filterQuery.isNotEmpty()) {
                IconButton(onClick = { filterQuery = "" }) {
                  Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                }
              }
            },
            singleLine = true,
          )
          Spacer(Modifier.height(10.dp))
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        Spacer(Modifier.height(10.dp))

        // Body Log Content
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
        ) {
          when {
            state.isLoading -> {
              Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
              ) {
                CircularProgressIndicator(modifier = Modifier.size(36.dp))
                Spacer(Modifier.height(12.dp))
                Text(
                  text = "Fetching build telemetry from GitHub...",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            state.error != null -> {
              Column(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
              ) {
                Text(
                  text = state.error,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.error,
                )
                if (state.webUrl != null && onOpenBrowserUrl != null) {
                  Spacer(Modifier.height(14.dp))
                  Button(
                    onClick = { onOpenBrowserUrl(state.webUrl) },
                    shape = RoundedCornerShape(16.dp),
                  ) {
                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open Live Logs in Browser")
                  }
                }
              }
            }

            displayLines.isEmpty() -> {
              Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = if (filterQuery.isNotBlank()) "No lines match '$filterQuery'" else "Log is empty.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            else -> {
              Surface(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
              ) {
                LazyColumn(
                  state = listState,
                  modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                  itemsIndexed(displayLines) { _, line ->
                    val trimmed = line.trim()
                    val isError = trimmed.contains("error:", ignoreCase = true) ||
                      trimmed.contains("[ERROR]", ignoreCase = true) ||
                      trimmed.contains("fatal:", ignoreCase = true)
                    val isWarning = !isError && (
                      trimmed.contains("warning:", ignoreCase = true) ||
                      trimmed.contains("[WARNING]", ignoreCase = true) ||
                      trimmed.contains("[WARN]", ignoreCase = true)
                    )
                    val isHeading = !isError && !isWarning && (
                      trimmed.startsWith("##[") || trimmed.startsWith("=== ") || trimmed.startsWith("Step:")
                    )

                    val textColor = when {
                      isError -> MaterialTheme.colorScheme.error
                      isWarning -> Color(0xFFF59E0B)
                      isHeading -> MaterialTheme.colorScheme.primary
                      else -> MaterialTheme.colorScheme.onSurface
                    }

                    Text(
                      text = line,
                      style = com.dex2c.studio.ui.theme.LocalMonoTextStyles.current.codeSmall,
                      color = textColor,
                      fontWeight = if (isHeading || isError) FontWeight.SemiBold else FontWeight.Normal,
                    )
                  }
                }
              }
            }
          }
        }

        Spacer(Modifier.height(12.dp))

        // Footer Actions
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (state.webUrl != null && onOpenBrowserUrl != null) {
            OutlinedButton(
              onClick = { onOpenBrowserUrl(state.webUrl) },
              shape = RoundedCornerShape(16.dp),
            ) {
              Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Browser")
            }
            Spacer(Modifier.width(8.dp))
          }
          if (state.logText.isNotBlank()) {
            OutlinedButton(
              onClick = { onCopyLog(state.logText) },
              shape = RoundedCornerShape(16.dp),
            ) {
              Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Copy Log")
            }
            Spacer(Modifier.width(8.dp))
          }
          Button(
            onClick = onDismiss,
            shape = RoundedCornerShape(16.dp),
          ) {
            Text("Done")
          }
        }
      }
    }
  }
}
