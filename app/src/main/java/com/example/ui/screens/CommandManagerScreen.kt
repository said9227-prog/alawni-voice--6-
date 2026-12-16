package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.command.ActionType
import com.example.data.local.CommandAliasEntity
import com.example.ui.components.AlawniCard
import com.example.ui.components.SectionTitle
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.SkyBlueAccent

@Composable
fun CommandManagerScreen(
    aliases: List<CommandAliasEntity>,
    onAddAlias: (String, ActionType, String) -> Unit,
    onUpdateAlias: (CommandAliasEntity, String, ActionType, String) -> Unit,
    onDeleteAlias: (Int) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingAlias by remember { mutableStateOf<CommandAliasEntity?>(null) }

    val filtered = remember(aliases, searchQuery) {
        if (searchQuery.isBlank()) aliases
        else {
            val q = searchQuery.lowercase().trim()
            aliases.filter {
                it.phrase.lowercase().contains(q) ||
                    it.actionType.lowercase().contains(q) ||
                    it.actionTarget.lowercase().contains(q)
            }
        }
    }

    if (showAddDialog) {
        AliasEditorDialog(
            title = "Add Voice Command Alias",
            initialPhrase = "",
            initialAction = ActionType.OPEN_APP,
            initialTarget = "",
            onDismiss = { showAddDialog = false },
            onSave = { phrase, action, target ->
                onAddAlias(phrase, action, target)
                showAddDialog = false
            }
        )
    }

    editingAlias?.let { entity ->
        AliasEditorDialog(
            title = "Edit Voice Command Alias",
            initialPhrase = entity.phrase,
            initialAction = ActionType.fromStringOrNull(entity.actionType) ?: ActionType.OPEN_APP,
            initialTarget = entity.actionTarget,
            onDismiss = { editingAlias = null },
            onSave = { phrase, action, target ->
                onUpdateAlias(entity, phrase, action, target)
                editingAlias = null
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SectionTitle(
                    title = "Command Manager",
                    subtitle = "Bind multiple English phrases to a single whitelisted action"
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    label = { Text("Search phrases or actions") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_aliases_input")
                )
            }

            items(filtered, key = { it.id }) { alias ->
                AlawniCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "\"${alias.phrase}\"",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(4.dp))
                            val targetLabel = if (alias.actionTarget.isNotBlank()) " → ${alias.actionTarget}" else ""
                            Text(
                                text = "${alias.actionType}$targetLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = SkyBlueAccent
                            )
                        }
                        IconButton(
                            onClick = { editingAlias = alias },
                            modifier = Modifier.testTag("edit_alias_${alias.id}")
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "Edit alias ${alias.phrase}",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { onDeleteAlias(alias.id) },
                            modifier = Modifier.testTag("delete_alias_${alias.id}")
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Delete alias ${alias.phrase}",
                                tint = ErrorCoral,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = EmeraldPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_alias_fab")
        ) {
            Icon(Icons.Default.Add, contentDescription = "Add new command alias")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AliasEditorDialog(
    title: String,
    initialPhrase: String,
    initialAction: ActionType,
    initialTarget: String,
    onDismiss: () -> Unit,
    onSave: (String, ActionType, String) -> Unit
) {
    var phrase by remember { mutableStateOf(initialPhrase) }
    var selectedAction by remember { mutableStateOf(initialAction) }
    var target by remember { mutableStateOf(initialTarget) }
    var dropdownExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = phrase,
                    onValueChange = { phrase = it },
                    label = { Text("Spoken English Phrase") },
                    placeholder = { Text("e.g. Snap a photo") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("alias_phrase_input")
                )

                ExposedDropdownMenuBox(
                    expanded = dropdownExpanded,
                    onExpandedChange = { dropdownExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedAction.displayName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Whitelisted Action") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false }
                    ) {
                        ActionType.entries.forEach { action ->
                            DropdownMenuItem(
                                text = { Text("${action.displayName} (${action.name})") },
                                onClick = {
                                    selectedAction = action
                                    dropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                if (selectedAction.requiresTarget) {
                    OutlinedTextField(
                        value = target,
                        onValueChange = { target = it },
                        label = { Text("Target App / Control / Text") },
                        placeholder = { Text("e.g. camera, whatsapp, settings") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("alias_target_input")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(phrase, selectedAction, target) },
                enabled = phrase.isNotBlank() && (!selectedAction.requiresTarget || target.isNotBlank()),
                modifier = Modifier.testTag("save_alias_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
