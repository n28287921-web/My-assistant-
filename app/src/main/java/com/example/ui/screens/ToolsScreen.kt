package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AutomationTaskLog
import com.example.data.model.AutomationWorkflow
import com.example.data.model.JarvisTool
import com.example.data.model.TaskStatus
import com.example.data.model.ToolCategory
import com.example.ui.DataUiState
import com.example.ui.components.SectionHeaderCard
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepSpaceNavy
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonTeal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen(
    toolsState: DataUiState<List<JarvisTool>>,
    workflowsState: DataUiState<List<AutomationWorkflow>>,
    historyState: DataUiState<List<AutomationTaskLog>>,
    onAddTool: (String, String, ToolCategory, String, Boolean) -> Unit,
    onToggleTool: (String, Boolean) -> Unit,
    onToggleToolConfirm: (String, Boolean) -> Unit,
    onDeleteTool: (String) -> Unit,
    onAddWorkflow: (String, String, List<String>, Boolean) -> Unit,
    onToggleWorkflow: (String, Boolean) -> Unit,
    onDeleteWorkflow: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showAddToolDialog by remember { mutableStateOf(false) }
    var showAddWorkflowDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeaderCard(
                title = "Tool Manager",
                subtitle = "Enable, disable, add or customize Gemini AI automation tools & workflows",
                badge = when (toolsState) {
                    is DataUiState.Success -> "${toolsState.data.count { it.enabled }} ACTIVE"
                    else -> null
                },
                modifier = Modifier.padding(top = 8.dp)
            )

            val tabs = listOf("AI Tools", "Workflows", "History")
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                        modifier = Modifier.testTag("tool_tab_$index")
                    ) {
                        Text(label, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            when (selectedTab) {
                0 -> ToolsListSection(
                    state = toolsState,
                    onToggleTool = onToggleTool,
                    onToggleToolConfirm = onToggleToolConfirm,
                    onDeleteTool = onDeleteTool,
                    modifier = Modifier.weight(1f)
                )
                1 -> WorkflowsListSection(
                    state = workflowsState,
                    onToggleWorkflow = onToggleWorkflow,
                    onDeleteWorkflow = onDeleteWorkflow,
                    modifier = Modifier.weight(1f)
                )
                2 -> TaskHistorySection(
                    state = historyState,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (selectedTab == 0 || selectedTab == 1) {
            FloatingActionButton(
                onClick = {
                    if (selectedTab == 0) showAddToolDialog = true else showAddWorkflowDialog = true
                },
                containerColor = ElectricCyan,
                contentColor = DeepSpaceNavy,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .testTag("add_tool_or_workflow_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = if (selectedTab == 0) "Add AI Tool" else "Add Workflow"
                )
            }
        }
    }

    if (showAddToolDialog) {
        AddToolDialog(
            onDismiss = { showAddToolDialog = false },
            onSave = { name, desc, cat, payload, confirm ->
                onAddTool(name, desc, cat, payload, confirm)
                showAddToolDialog = false
            }
        )
    }

    if (showAddWorkflowDialog) {
        AddWorkflowDialog(
            onDismiss = { showAddWorkflowDialog = false },
            onSave = { title, trigger, steps, confirm ->
                onAddWorkflow(title, trigger, steps, confirm)
                showAddWorkflowDialog = false
            }
        )
    }
}

@Composable
private fun ToolsListSection(
    state: DataUiState<List<JarvisTool>>,
    onToggleTool: (String, Boolean) -> Unit,
    onToggleToolConfirm: (String, Boolean) -> Unit,
    onDeleteTool: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    when (state) {
        is DataUiState.Loading -> Box(modifier.fillMaxWidth(), Alignment.Center) {
            CircularProgressIndicator(color = ElectricCyan)
        }
        is DataUiState.Error -> Box(modifier.fillMaxWidth(), Alignment.Center) {
            Text(state.message, color = MaterialTheme.colorScheme.error)
        }
        is DataUiState.Success -> {
            LazyColumn(
                modifier = modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.data, key = { it.id }) { tool ->
                    val category = ToolCategory.safeValueOf(tool.category)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (tool.enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(18.dp)
                            )
                            .testTag("tool_card_${tool.id}")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Build,
                                        contentDescription = null,
                                        tint = if (tool.enabled) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = tool.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${category.displayName} • Used ${tool.usageCount}x",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyanGlow
                                        )
                                    }
                                }
                                Switch(
                                    checked = tool.enabled,
                                    onCheckedChange = { onToggleTool(tool.id, it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = DeepSpaceNavy,
                                        checkedTrackColor = ElectricCyan
                                    ),
                                    modifier = Modifier.testTag("toggle_tool_${tool.id}")
                                )
                            }

                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = tool.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                OutlinedButton(
                                    onClick = { onToggleToolConfirm(tool.id, !tool.requiresConfirmation) },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = if (tool.requiresConfirmation) NeonTeal else AmberAlert,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (tool.requiresConfirmation) "Confirm: ON" else "Confirm: OFF",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }

                                if (!tool.builtIn) {
                                    IconButton(
                                        onClick = { onDeleteTool(tool.id) },
                                        modifier = Modifier.testTag("delete_tool_${tool.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Remove tool",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkflowsListSection(
    state: DataUiState<List<AutomationWorkflow>>,
    onToggleWorkflow: (String, Boolean) -> Unit,
    onDeleteWorkflow: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    when (state) {
        is DataUiState.Loading -> Box(modifier.fillMaxWidth(), Alignment.Center) {
            CircularProgressIndicator(color = ElectricCyan)
        }
        is DataUiState.Error -> Box(modifier.fillMaxWidth(), Alignment.Center) {
            Text(state.message, color = MaterialTheme.colorScheme.error)
        }
        is DataUiState.Success -> {
            if (state.data.isEmpty()) {
                Box(modifier.fillMaxWidth().padding(24.dp), Alignment.Center) {
                    Text(
                        text = "No custom workflows yet. Tap + to create a Hindi/English voice automation workflow.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.data, key = { it.id }) { wf ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Rounded.Bolt, null, tint = NeonTeal)
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text(wf.title, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "Trigger: \"${wf.triggerPhrase}\"",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = CyanGlow
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = wf.enabled,
                                        onCheckedChange = { onToggleWorkflow(wf.id, it) }
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                wf.steps.forEachIndexed { idx, step ->
                                    Text(
                                        text = "${idx + 1}. $step",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    IconButton(onClick = { onDeleteWorkflow(wf.id) }) {
                                        Icon(Icons.Rounded.Delete, "Delete workflow", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskHistorySection(
    state: DataUiState<List<AutomationTaskLog>>,
    modifier: Modifier = Modifier
) {
    when (state) {
        is DataUiState.Loading -> Box(modifier.fillMaxWidth(), Alignment.Center) {
            CircularProgressIndicator(color = ElectricCyan)
        }
        is DataUiState.Error -> Box(modifier.fillMaxWidth(), Alignment.Center) {
            Text(state.message, color = MaterialTheme.colorScheme.error)
        }
        is DataUiState.Success -> {
            if (state.data.isEmpty()) {
                Box(modifier.fillMaxWidth().padding(24.dp), Alignment.Center) {
                    Text(
                        text = "Automation task history is empty. Run a voice or quick command to see logs here.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.data, key = { it.id }) { item ->
                        val status = TaskStatus.safeValueOf(item.status)
                        val statusColor = when (status) {
                            TaskStatus.EXECUTED, TaskStatus.CONFIRMED -> NeonTeal
                            TaskStatus.PENDING_CONFIRMATION -> AmberAlert
                            TaskStatus.CANCELLED, TaskStatus.FAILED -> MaterialTheme.colorScheme.error
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.History, null, tint = statusColor, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(item.toolName, style = MaterialTheme.typography.labelLarge)
                                        Text(status.label, style = MaterialTheme.typography.labelSmall, color = statusColor)
                                    }
                                    Text(
                                        text = item.commandText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (item.resultSummary.isNotBlank()) {
                                        Text(
                                            text = item.resultSummary,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddToolDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, ToolCategory, String, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var payload by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ToolCategory.CUSTOM_WORKFLOW) }
    var requiresConfirm by remember { mutableStateOf(true) }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        title = { Text("Add New AI Tool", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tool Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_tool_name_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("What should Gemini use this tool for?") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("new_tool_desc_input")
                )
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded }
                ) {
                    OutlinedTextField(
                        value = category.displayName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        ToolCategory.entries.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.displayName) },
                                onClick = {
                                    category = cat
                                    expanded = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = payload,
                    onValueChange = { payload = it },
                    label = { Text("Package Name / URL / Action Payload") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Ask confirmation before running", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = requiresConfirm, onCheckedChange = { requiresConfirm = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, description, category, payload, requiresConfirm) },
                enabled = name.isNotBlank() && description.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = DeepSpaceNavy),
                modifier = Modifier.testTag("save_new_tool_button")
            ) {
                Text("Add Tool", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddWorkflowDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, List<String>, Boolean) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var trigger by remember { mutableStateOf("") }
    var stepsText by remember { mutableStateOf("") }
    var requiresConfirm by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        title = { Text("Add Automation Workflow", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Workflow Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = trigger,
                    onValueChange = { trigger = it },
                    label = { Text("Voice Trigger (Hindi or English)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = stepsText,
                    onValueChange = { stepsText = it },
                    label = { Text("Steps (one per line)") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Require confirmation", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = requiresConfirm, onCheckedChange = { requiresConfirm = it })
                }
            }
        },
        confirmButton = {
            val steps = stepsText.lines().map { it.trim() }.filter { it.isNotBlank() }
            Button(
                onClick = { onSave(title, trigger, steps, requiresConfirm) },
                enabled = title.isNotBlank() && trigger.isNotBlank() && steps.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = DeepSpaceNavy)
            ) {
                Text("Save Workflow", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
