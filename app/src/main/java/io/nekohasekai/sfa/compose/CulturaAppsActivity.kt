package io.nekohasekai.sfa.compose

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.nekohasekai.sfa.constant.Action
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private enum class AppRouteMode(val rank: Int) {
    PROXY(0),
    DIRECT(1),
    BLOCKED(2),
}

private data class InstalledAppEntry(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
)

class CulturaAppsActivity : AppCompatActivity() {
    companion object {
        private const val CONFIG_PATH = "/storage/emulated/0/Download/cultura-route.json"
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val configFile = File(CONFIG_PATH)
        val initialProxy = linkedSetOf<String>()
        val initialDirect = linkedSetOf<String>()
        var loadError: String? = null

        if (!configFile.exists() || !configFile.canRead()) {
            loadError = "No se puede leer $CONFIG_PATH (verifica Acceso a todos los archivos)."
        } else {
            runCatching {
                val root = JSONObject(configFile.readText())
                val routeRules = root.getJSONObject("route").getJSONArray("rules")
                for (i in 0 until routeRules.length()) {
                    val rule = routeRules.optJSONObject(i) ?: continue
                    val pkgs = rule.optJSONArray("package_name") ?: continue
                    val out = rule.optString("outbound")
                    for (j in 0 until pkgs.length()) {
                        val p = pkgs.optString(j)
                        if (p.isNotBlank()) {
                            if (out == "proxy") initialProxy.add(p)
                            else if (out == "direct") initialDirect.add(p)
                        }
                    }
                }
            }.onFailure {
                loadError = "Error leyendo JSON: ${it.message}"
            }
        }

        val pm = packageManager
        val installed = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { it.packageName != packageName }
            .map { info ->
                val isSys = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                InstalledAppEntry(
                    packageName = info.packageName,
                    label = pm.getApplicationLabel(info).toString(),
                    isSystem = isSys,
                )
            }

        setContent {
            val colors = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
            MaterialTheme(colorScheme = colors) {
                val modes = remember {
                    mutableStateMapOf<String, AppRouteMode>().apply {
                        initialProxy.forEach { put(it, AppRouteMode.PROXY) }
                        initialDirect.forEach { put(it, AppRouteMode.DIRECT) }
                    }
                }
                var query by remember { mutableStateOf("") }
                var showSystem by remember { mutableStateOf(false) }

                val filtered = remember(query, showSystem, modes.toMap()) {
                    val q = query.trim().lowercase()
                    installed
                        .filter { entry ->
                            val mode = modes[entry.packageName] ?: AppRouteMode.BLOCKED
                            val visibleByType = showSystem || !entry.isSystem || mode != AppRouteMode.BLOCKED
                            val matchesQuery = q.isEmpty() ||
                                entry.label.lowercase().contains(q) ||
                                entry.packageName.lowercase().contains(q)
                            visibleByType && matchesQuery
                        }
                        .sortedWith(
                            compareBy<InstalledAppEntry> { (modes[it.packageName] ?: AppRouteMode.BLOCKED).rank }
                                .thenBy { it.label.lowercase() },
                        )
                }

                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = { Text("CulturaVPN · Apps") },
                            navigationIcon = {
                                IconButton(onClick = { finish() }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                                }
                            },
                        )
                    },
                    floatingActionButton = {
                        if (loadError == null) {
                            FloatingActionButton(
                                onClick = {
                                    saveAndReload(configFile, modes)
                                },
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = "Guardar y recargar")
                            }
                        }
                    },
                ) { padding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(horizontal = 12.dp),
                    ) {
                        if (loadError != null) {
                            Text(
                                text = loadError,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(16.dp),
                            )
                        } else {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                label = { Text("Buscar app o paquete...") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = showSystem,
                                    onClick = { showSystem = !showSystem },
                                    label = { Text(if (showSystem) "Sistema: visible" else "Mostrar sistema") },
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                items(filtered, key = { it.packageName }) { app ->
                                    val mode = modes[app.packageName] ?: AppRouteMode.BLOCKED
                                    AppRow(
                                        app = app,
                                        mode = mode,
                                        onSelect = { newMode ->
                                            if (newMode == AppRouteMode.BLOCKED) {
                                                modes.remove(app.packageName)
                                            } else {
                                                modes[app.packageName] = newMode
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun saveAndReload(configFile: File, modes: Map<String, AppRouteMode>) {
        runCatching {
            val root = JSONObject(configFile.readText())
            val proxyArr = JSONArray()
            val directArr = JSONArray()
            modes.entries.sortedBy { it.key }.forEach { (pkg, mode) ->
                when (mode) {
                    AppRouteMode.PROXY -> proxyArr.put(pkg)
                    AppRouteMode.DIRECT -> directArr.put(pkg)
                    AppRouteMode.BLOCKED -> Unit
                }
            }

            val dnsRules = root.getJSONObject("dns").getJSONArray("rules")
            for (i in 0 until dnsRules.length()) {
                val r = dnsRules.optJSONObject(i) ?: continue
                if (!r.has("package_name")) continue
                when (r.optString("server")) {
                    "dns-proxy" -> r.put("package_name", proxyArr)
                    "dns-direct" -> r.put("package_name", directArr)
                }
            }

            val routeRules = root.getJSONObject("route").getJSONArray("rules")
            for (i in 0 until routeRules.length()) {
                val r = routeRules.optJSONObject(i) ?: continue
                if (!r.has("package_name")) continue
                when (r.optString("outbound")) {
                    "proxy" -> r.put("package_name", proxyArr)
                    "direct" -> r.put("package_name", directArr)
                }
            }

            configFile.writeText(root.toString(2) + "\n")
            sendBroadcast(Intent(Action.SERVICE_RELOAD).setPackage(packageName))
            Toast.makeText(
                this,
                "Guardado (${proxyArr.length()} túnel, ${directArr.length()} directo) y recargando...",
                Toast.LENGTH_SHORT,
            ).show()
            finish()
        }.onFailure {
            Toast.makeText(this, "Error guardando: ${it.message}", Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
private fun AppRow(
    app: InstalledAppEntry,
    mode: AppRouteMode,
    onSelect: (AppRouteMode) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        Text(
            text = app.label,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = app.packageName,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = mode == AppRouteMode.PROXY,
                onClick = { onSelect(AppRouteMode.PROXY) },
                label = { Text("Túnel") },
            )
            FilterChip(
                selected = mode == AppRouteMode.DIRECT,
                onClick = { onSelect(AppRouteMode.DIRECT) },
                label = { Text("Directo") },
            )
            FilterChip(
                selected = mode == AppRouteMode.BLOCKED,
                onClick = { onSelect(AppRouteMode.BLOCKED) },
                label = { Text("Bloqueado") },
            )
        }
    }
}
