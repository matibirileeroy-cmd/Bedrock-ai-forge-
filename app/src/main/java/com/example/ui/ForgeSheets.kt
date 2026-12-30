package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ForgeSettings
import com.example.data.SavedModEntity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedModsVaultSheet(
    mods: List<SavedModEntity>,
    onLoadMod: (SavedModEntity) -> Unit,
    onDeleteMod: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Saved Mods Vault (${mods.size})", style = MaterialTheme.typography.headlineSmall)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }

            if (mods.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.Inventory2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp)
                    )
                    Text("No forged mods yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Describe a mod or tap a preset chip in Mod Creator, then hit Forge Mod Now.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(mods, key = { it.id }) { m ->
                        Surface(
                            onClick = {
                                onLoadMod(m)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.ViewInAr,
                                    contentDescription = null,
                                    tint = if (m.deployedToServer) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(m.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "addon:${m.modId} • .mcaddon • ${if (m.deployedToServer) "Deployed 24/7" else "Local Draft"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (m.deployedToServer) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeleteMod(m.id) }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.cd_delete),
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    current: ForgeSettings,
    onSave: (ForgeSettings) -> Unit,
    onSubmit3dJob: (provider: String, prompt: String) -> Unit,
    onResetWorkspace: () -> Unit,
    onDismiss: () -> Unit
) {
    var serverName by remember { mutableStateOf(current.serverName) }
    var hostIp by remember { mutableStateOf(current.serverHostIp) }
    var portText by remember { mutableStateOf(current.serverPort.toString()) }
    var agentUrl by remember { mutableStateOf(current.agentUrl) }
    var agentToken by remember { mutableStateOf(current.agentToken) }
    var pteroUrl by remember { mutableStateOf(current.pterodactylUrl) }
    var tripoKey by remember { mutableStateOf(current.tripoApiKey) }
    var meshyKey by remember { mutableStateOf(current.meshyApiKey) }
    var meshPrompt by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Forge & Host Settings", style = MaterialTheme.typography.headlineSmall)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }

            Text("External 24/7 Server Host", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            OutlinedTextField(value = serverName, onValueChange = { serverName = it }, label = { Text("Server Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = hostIp, onValueChange = { hostIp = it }, label = { Text("Live IP / Domain") }, modifier = Modifier.weight(1.7f), singleLine = true)
                OutlinedTextField(value = portText, onValueChange = { portText = it.filter(Char::isDigit) }, label = { Text("Port") }, modifier = Modifier.weight(1f), singleLine = true)
            }
            OutlinedTextField(value = agentUrl, onValueChange = { agentUrl = it }, label = { Text("server-agent.js URL (e.g. http://ip:8787)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = agentToken, onValueChange = { agentToken = it }, label = { Text("Agent Bearer Token") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = pteroUrl, onValueChange = { pteroUrl = it }, label = { Text("Pterodactyl Panel URL (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)

            Spacer(modifier = Modifier.height(6.dp))
            Text("Optional 3D Mesh AI Keys", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
            Text(
                "Gemini runs built-in via Firebase AI Logic (no key required). Add Tripo3D or Meshy keys only if you want external .glb mesh generation.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(value = tripoKey, onValueChange = { tripoKey = it }, label = { Text("Tripo3D API Key (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = meshyKey, onValueChange = { meshyKey = it }, label = { Text("Meshy API Key (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            if (tripoKey.isNotBlank() || meshyKey.isNotBlank()) {
                OutlinedTextField(value = meshPrompt, onValueChange = { meshPrompt = it }, label = { Text("3D Mesh Prompt") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (tripoKey.isNotBlank()) {
                        OutlinedButton(
                            onClick = { onSubmit3dJob("Tripo3D", meshPrompt.ifBlank { "sleek sci-fi sports car" }) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Run Tripo3D") }
                    }
                    if (meshyKey.isNotBlank()) {
                        OutlinedButton(
                            onClick = { onSubmit3dJob("Meshy", meshPrompt.ifBlank { "armored bipedal dinosaur" }) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Run Meshy") }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    onSave(
                        ForgeSettings(
                            agentUrl = agentUrl,
                            agentToken = agentToken,
                            pterodactylUrl = pteroUrl,
                            serverHostIp = hostIp,
                            serverPort = portText.toIntOrNull() ?: 19132,
                            serverName = serverName,
                            tripoApiKey = tripoKey,
                            meshyApiKey = meshyKey
                        )
                    )
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_settings_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Save Settings")
            }

            TextButton(
                onClick = {
                    onResetWorkspace()
                    onDismiss()
                },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text("Reset Local Workspace", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
fun FileInspectorDialog(
    title: String,
    files: Map<String, String>,
    onCopy: (label: String, text: String) -> Unit,
    onDismiss: () -> Unit
) {
    val keys = remember(files) { files.keys.toList() }
    var selectedKey by remember(keys) { mutableStateOf(keys.firstOrNull().orEmpty()) }
    val content = files[selectedKey].orEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    keys.forEach { k ->
                        FilterChip(
                            selected = k == selectedKey,
                            onClick = { selectedKey = k },
                            label = { Text(k.substringAfterLast('/'), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Text(
                    text = selectedKey,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 300.dp)
                ) {
                    Text(
                        text = content,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onCopy(selectedKey, content) }) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy File")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
