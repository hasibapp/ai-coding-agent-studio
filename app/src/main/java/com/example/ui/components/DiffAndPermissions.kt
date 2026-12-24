package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.common.DiffLineType
import com.example.core.common.DiffResult
import com.example.core.permissions.PendingPermissionRequest
import com.example.core.permissions.PermissionDecision
import com.example.core.permissions.PermissionType
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalSyntaxColors

@Composable
fun DiffViewer(
    diff: DiffResult,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSyntaxColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.editorBg)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.gutterBg)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "+${diff.addedCount} added",
                style = MaterialTheme.typography.labelSmall,
                color = colors.diffAddedText,
            )
            Text(
                text = "-${diff.removedCount} removed",
                style = MaterialTheme.typography.labelSmall,
                color = colors.diffRemovedText,
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 6.dp),
        ) {
            diff.lines.forEach { line ->
                val bg = when (line.type) {
                    DiffLineType.ADDED -> colors.diffAddedBg
                    DiffLineType.REMOVED -> colors.diffRemovedBg
                    DiffLineType.CONTEXT -> Color.Transparent
                }
                val fg = when (line.type) {
                    DiffLineType.ADDED -> colors.diffAddedText
                    DiffLineType.REMOVED -> colors.diffRemovedText
                    DiffLineType.CONTEXT -> colors.plain
                }
                val marker = when (line.type) {
                    DiffLineType.ADDED -> "+"
                    DiffLineType.REMOVED -> "-"
                    DiffLineType.CONTEXT -> " "
                }
                val oldNum = line.oldLineNumber?.toString()?.padStart(3) ?: "   "
                val newNum = line.newLineNumber?.toString()?.padStart(3) ?: "   "
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(bg)
                        .padding(horizontal = 8.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = "$oldNum $newNum $marker ",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = colors.lineNumber,
                    )
                    Text(
                        text = line.text,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                        color = fg,
                    )
                }
            }
        }
    }
}

@Composable
fun PermissionApprovalDialog(
    request: PendingPermissionRequest,
    onDecision: (PermissionDecision) -> Unit,
) {
    val isHighRisk = request.type == PermissionType.DELETE || request.type == PermissionType.SHELL
    val accent = if (isHighRisk) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val syntax = LocalSyntaxColors.current

    AlertDialog(
        onDismissRequest = { onDecision(PermissionDecision.DENY) },
        icon = {
            Icon(
                imageVector = if (isHighRisk) Icons.Rounded.WarningAmber else Icons.Rounded.Shield,
                contentDescription = "Permission required",
                tint = accent,
            )
        },
        title = {
            Text(
                text = "Approve ${request.type.title}?",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 340.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(request.operation, style = MaterialTheme.typography.labelLarge, color = accent)
                        Text(
                            request.targetPath,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(request.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (!request.diffPreview.isNullOrBlank()) {
                    Text("Preview changes:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(syntax.editorBg)
                            .horizontalScroll(rememberScrollState())
                            .padding(8.dp),
                    ) {
                        Text(
                            text = request.diffPreview,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = syntax.plain,
                        )
                    }
                }
                if (request.type != PermissionType.DELETE) {
                    TextButton(
                        onClick = { onDecision(PermissionDecision.APPROVE_SESSION) },
                        modifier = Modifier.testTag("permission_allow_session"),
                    ) {
                        Text("Allow ${request.type.title} for this session", fontWeight = FontWeight.Medium)
                    }
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = { onDecision(PermissionDecision.DENY) },
                modifier = Modifier.testTag("permission_deny_button"),
            ) {
                Text("Reject")
            }
        },
        confirmButton = {
            Button(
                onClick = { onDecision(PermissionDecision.APPROVE_ONCE) },
                colors = if (isHighRisk) {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                } else ButtonDefaults.buttonColors(),
                modifier = Modifier.testTag("permission_approve_button"),
            ) {
                Text("Approve")
            }
        },
    )
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .heightIn(min = 6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(color),
            )
            Spacer(Modifier.width(6.dp))
            Text(text = text, style = MaterialTheme.typography.labelSmall, color = color)
        }
    }
}
