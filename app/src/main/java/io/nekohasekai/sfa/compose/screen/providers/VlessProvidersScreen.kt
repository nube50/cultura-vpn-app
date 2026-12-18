package io.nekohasekai.sfa.compose.screen.providers

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.topbar.LocalScaffoldPadding
import io.nekohasekai.sfa.compose.topbar.OverrideTopBar
import io.nekohasekai.sfa.database.VlessProvider

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VlessProvidersScreen(
    onNavigateBack: () -> Unit,
    viewModel: VlessProvidersViewModel = viewModel(),
) {
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Local dialog state (ViewModel exposes plain vars, not StateFlow)
    var showDialog by remember { mutableStateOf(false) }
    var editingProvider by remember { mutableStateOf<VlessProvider?>(null) }

    LaunchedEffect(viewModel.showAddDialog, viewModel.editingProvider) {
        showDialog = viewModel.showAddDialog || viewModel.editingProvider != null
        editingProvider = viewModel.editingProvider
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (providers.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.CreateNewFolder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(48.dp),
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.title_vless_providers_empty),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(providers, key = { it.id.toString() }) { provider ->
                        ProviderCard(
                            provider = provider,
                            onEdit = { viewModel.showEditDialog(provider) },
                            onDelete = { viewModel.deleteProvider(provider) },
                        )
                    }
                }
            }
        }

        if (showDialog) {
            ProviderDialog(
                provider = editingProvider,
                onDismiss = {
                    showDialog = false
                    editingProvider = null
                    viewModel.showAddDialog = false
                    viewModel.editingProvider = null
                },
                onSave = { provider ->
                    if (editingProvider != null) {
                        viewModel.updateProvider(provider)
                    } else {
                        viewModel.addProvider(provider)
                    }
                    showDialog = false
                    editingProvider = null
                },
                onDelete = {
                    viewModel.deleteProvider(editingProvider ?: VlessProvider())
                    showDialog = false
                    editingProvider = null
                },
                showDelete = editingProvider != null && (editingProvider?.id ?: 0L) > 0,
            )
        }
    }

    androidx.compose.material3.FloatingActionButton(
        onClick = {
            viewModel.showAddDialog = true
            viewModel.editingProvider = null
        },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
        Icon(Add, contentDescription = stringResource(R.string.content_description_add))
    }
}

@Composable
fun ProviderCard(
    provider: VlessProvider,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = provider.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${provider.server}:${provider.serverPort}  •  ${provider.transportType.uppercase()}  •  SNI: ${provider.sni}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (provider.isActive) stringResource(R.string.provider_active) else stringResource(R.string.provider_inactive),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (provider.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row {
                IconButton(onClick = onEdit) {
                    Icon(Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onDelete) {
                    Icon(Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
fun ProviderDialog(
    provider: VlessProvider?,
    onDismiss: () -> Unit,
    onSave: (VlessProvider) -> Unit,
    onDelete: () -> Unit,
    showDelete: Boolean = false,
) {
    var name by remember { mutableStateOf(provider?.name ?: "") }
    var tag by remember { mutableStateOf(provider?.tag ?: "") }
    var server by remember { mutableStateOf(provider?.server ?: "") }
    var serverPort by remember { mutableStateOf(provider.serverPort.toString()) }
    var uuid by remember { mutableStateOf(provider?.uuid ?: "") }
    var sni by remember { mutableStateOf(provider?.sni ?: "") }
    var fingerprint by remember { mutableStateOf(provider?.fingerprint ?: "chrome") }
    var transportType by remember { mutableStateOf(provider?.transportType ?: "ws") }
    var transportPath by remember { mutableStateOf(provider?.transportPath ?: "/") }
    var transportHost by remember { mutableStateOf(provider?.transportHost ?: "") }
    var flow by remember { mutableStateOf(provider?.flow ?: "") }
    var security by remember { mutableStateOf(provider?.security ?: "reality") }
    var isActive by remember { mutableStateOf(provider?.isActive ?: true) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f)),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            modifier = Modifier
                .padding(24.dp)
                .widthIn(min = 300.dp, max = 600.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = if (provider == null) stringResource(R.string.provider_add_title) else stringResource(R.string.provider_edit_title),
                    style = MaterialTheme.typography.titleLarge,
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.label_provider_name)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )

                OutlinedTextField(
                    value = tag,
                    onValueChange = { tag = it },
                    label = { Text(stringResource(R.string.label_provider_tag)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    supportingText = { Text(stringResource(R.string.hint_provider_tag)) },
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = server,
                        onValueChange = { server = it },
                        label = { Text(stringResource(R.string.label_server)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = serverPort,
                        onValueChange = { serverPort = it },
                        label = { Text(stringResource(R.string.label_port)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = uuid,
                        onValueChange = { uuid = it },
                        label = { Text(stringResource(R.string.label_uuid)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = sni,
                        onValueChange = { sni = it },
                        label = { Text(stringResource(R.string.label_sni)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = fingerprint,
                        onValueChange = { fingerprint = it },
                        label = { Text(stringResource(R.string.label_fingerprint)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = transportType,
                        onValueChange = { transportType = it },
                        label = { Text(stringResource(R.string.label_transport_type)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = transportPath,
                        onValueChange = { transportPath = it },
                        label = { Text(stringResource(R.string.label_transport_path)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = transportHost,
                        onValueChange = { transportHost = it },
                        label = { Text(stringResource(R.string.label_transport_host)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = flow,
                        onValueChange = { flow = it },
                        label = { Text(stringResource(R.string.label_flow)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = security,
                        onValueChange = { security = it },
                        label = { Text(stringResource(R.string.label_security)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Switch(
                        checked = isActive,
                        onCheckedChange = { isActive = it },
                    )
                    Text(text = stringResource(R.string.label_active), style = MaterialTheme.typography.bodyMedium)
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showDelete) {
                        OutlinedButton(
                            onClick = {
                                val p = provider.copy(
                                    name = name.trim(),
                                    tag = tag.trim(),
                                    server = server.trim(),
                                    serverPort = serverPort.toIntOrNull() ?: 443,
                                    uuid = uuid.trim(),
                                    sni = sni.trim(),
                                    fingerprint = fingerprint.trim(),
                                    transportType = transportType.trim(),
                                    transportPath = transportPath.trim(),
                                    transportHost = transportHost.trim(),
                                    flow = flow.trim(),
                                    security = security.trim(),
                                    isActive = isActive,
                                )
                                onDelete()
                                onDismiss()
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                            border = ButtonDefaults.outlinedButtonBorder(
                                color = MaterialTheme.colorScheme.error,
                            ),
                        ) {
                            Text(stringResource(R.string.dialog_delete))
                        }
                    }
                    OutlinedButton(
                        onClick = { onDismiss() },
                    ) {
                        Text(stringResource(R.string.cancel))
                    }
                    Button(
                        onClick = {
                            val p = provider.copy(
                                name = name.trim(),
                                tag = tag.trim(),
                                server = server.trim(),
                                serverPort = serverPort.toIntOrNull() ?: 443,
                                uuid = uuid.trim(),
                                sni = sni.trim(),
                                fingerprint = fingerprint.trim(),
                                transportType = transportType.trim(),
                                transportPath = transportPath.trim(),
                                transportHost = transportHost.trim(),
                                flow = flow.trim(),
                                security = security.trim(),
                                isActive = isActive,
                            )
                            onSave(p)
                            onDismiss()
                        },
                        enabled = name.isNotBlank() && server.isNotBlank() && uuid.isNotBlank(),
                    ) {
                        Text(stringResource(R.string.dialog_save))
                    }
                }
            }
        }
    }
}
