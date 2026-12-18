package io.nekohasekai.sfa.utils

import android.content.Context
import android.util.Log
import io.nekohasekai.sfa.database.Profile
import io.nekohasekai.sfa.database.ProfileManager
import io.nekohasekai.sfa.database.Settings
import io.nekohasekai.sfa.database.TypedProfile
import io.nekohasekai.sfa.database.VlessProvider
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.io.File

object CulturaConfigSync {
    private const val TAG = "CulturaConfigSync"

    const val EXTERNAL_CONFIG_PATH = "/storage/emulated/0/Download/cultura-route.json"
    const val ASSET_CONFIG_NAME = "cultura-route.json"
    const val DEFAULT_PROFILE_NAME = "CulturaVPN"

    private val defaultProfileMutex = Mutex()

    fun isCulturaProfile(name: String): Boolean = name.contains("cultura", ignoreCase = true)

    fun externalConfigFile(): File = File(EXTERNAL_CONFIG_PATH)

    fun readDefaultTemplate(context: Context): String =
        context.assets.open(ASSET_CONFIG_NAME).bufferedReader().use { it.readText() }

    private fun isEffectivelyEmpty(text: String?): Boolean {
        if (text == null) return true
        val trimmed = text.trim()
        return trimmed.isEmpty() || trimmed == "{}"
    }

    private fun isPlaceholderTemplate(text: String?): Boolean =
        isEffectivelyEmpty(text) || (text?.contains("\"YOUR_UUID\"") == true)

    private fun canWriteExternal(externalFile: File): Boolean {
        val parent = externalFile.parentFile ?: return false
        if (!parent.exists()) {
            parent.mkdirs()
        }
        return if (externalFile.exists()) {
            externalFile.canWrite()
        } else {
            parent.exists() && parent.canWrite()
        }
    }

    private fun alignInternalToExternalTimestamp(externalFile: File, internalFile: File) {
        runCatching {
            val externalTs = externalFile.lastModified()
            if (externalTs > 0L && internalFile.exists()) {
                internalFile.setLastModified(externalTs)
            }
        }
    }

    fun ensureExternalConfigExists(context: Context, fallbackProfileFile: File? = null): Boolean = runCatching {
        val externalFile = externalConfigFile()
        if (externalFile.exists()) {
            return@runCatching true
        }
        if (!canWriteExternal(externalFile)) {
            return@runCatching false
        }

        val fallbackText = fallbackProfileFile
            ?.takeIf { it.exists() && it.canRead() }
            ?.let { runCatching { it.readText() }.getOrNull() }
            ?.takeIf { !isPlaceholderTemplate(it) }

        val content = fallbackText ?: readDefaultTemplate(context)
        externalFile.writeText(content)
        if (fallbackText != null && fallbackProfileFile != null) {
            alignInternalToExternalTimestamp(externalFile, fallbackProfileFile)
        }
        Log.i(TAG, "Created external config at $EXTERNAL_CONFIG_PATH")
        true
    }.onFailure {
        Log.w(TAG, "Unable to create external config: ${it.message}")
    }.getOrDefault(false)

    fun syncAndRead(context: Context, profilePath: String, profileName: String): String {
        val profileFile = File(profilePath)
        if (!isCulturaProfile(profileName)) {
            return if (profileFile.exists()) profileFile.readText() else ""
        }

        profileFile.parentFile?.mkdirs()
        ensureExternalConfigExists(context, profileFile)

        val externalFile = externalConfigFile()
        val externalText = runCatching {
            if (externalFile.exists() && externalFile.canRead()) {
                externalFile.readText()
            } else {
                null
            }
        }.onFailure {
            Log.w(TAG, "Unable to read external config: ${it.message}")
        }.getOrNull()

        val internalText = runCatching {
            if (profileFile.exists() && profileFile.canRead()) {
                profileFile.readText()
            } else {
                null
            }
        }.getOrNull()

        if (!externalText.isNullOrBlank()) {
            if (isEffectivelyEmpty(internalText)) {
                profileFile.writeText(externalText)
                alignInternalToExternalTimestamp(externalFile, profileFile)
                Log.i(TAG, "Initialized internal profile '$profileName' from external cultura-route.json")
                return externalText
            }
            if (internalText != externalText) {
                val internalIsPlaceholder = isPlaceholderTemplate(internalText)
                val externalIsPlaceholder = isPlaceholderTemplate(externalText)
                val shouldPullExternal = when {
                    internalIsPlaceholder && !externalIsPlaceholder -> true
                    !internalIsPlaceholder && externalIsPlaceholder -> false
                    else -> externalFile.lastModified() > profileFile.lastModified()
                }
                return if (shouldPullExternal) {
                    profileFile.writeText(externalText)
                    alignInternalToExternalTimestamp(externalFile, profileFile)
                    Log.i(TAG, "Synced external cultura-route.json -> internal profile '$profileName'")
                    externalText
                } else {
                    val safeInternal = internalText ?: ""
                    runCatching {
                        if (canWriteExternal(externalFile)) {
                            externalFile.writeText(safeInternal)
                            alignInternalToExternalTimestamp(externalFile, profileFile)
                            Log.i(TAG, "Synced internal profile '$profileName' -> external cultura-route.json")
                        }
                    }.onFailure {
                        Log.w(TAG, "Unable to write internal profile to external config: ${it.message}")
                    }
                    safeInternal
                }
            }
            return internalText ?: ""
        }

        if (isEffectivelyEmpty(internalText)) {
            val template = runCatching { readDefaultTemplate(context) }.getOrDefault("")
            if (template.isNotBlank()) {
                profileFile.writeText(template)
                Log.i(TAG, "Initialized internal profile '$profileName' from asset template")
                return template
            }
        }
        return internalText ?: ""
    }

    fun writeToExternalIfCultura(profileName: String, content: String, profileFile: File? = null): Boolean {
        if (!isCulturaProfile(profileName)) return false
        return runCatching {
            val externalFile = externalConfigFile()
            if (!canWriteExternal(externalFile)) {
                return@runCatching false
            }
            if (isPlaceholderTemplate(content) && externalFile.exists() && externalFile.canRead()) {
                val existingExternal = runCatching { externalFile.readText() }.getOrNull()
                if (!isPlaceholderTemplate(existingExternal)) {
                    Log.w(TAG, "Skipped overwriting real external config with placeholder template")
                    return@runCatching false
                }
            }
            externalFile.writeText(content)
            if (profileFile != null && profileFile.exists()) {
                alignInternalToExternalTimestamp(externalFile, profileFile)
            }
            Log.i(TAG, "Synced internal editor save of '$profileName' -> $EXTERNAL_CONFIG_PATH")
            true
        }.onFailure {
            Log.w(TAG, "Unable to write external config from editor: ${it.message}")
        }.getOrDefault(false)
    }

    suspend fun findActiveCulturaProfile(): Profile? {
        val selectedId = Settings.selectedProfile
        if (selectedId != -1L) {
            val selected = ProfileManager.get(selectedId)
            if (selected != null && isCulturaProfile(selected.name)) {
                return selected
            }
        }
        return ProfileManager.list().firstOrNull { isCulturaProfile(it.name) }
    }

    suspend fun syncExternalToActiveCulturaProfile(content: String): Boolean = runCatching {
        val profile = findActiveCulturaProfile() ?: return@runCatching false
        val profileFile = File(profile.typed.path)
        if (isPlaceholderTemplate(content) && profileFile.exists() && profileFile.canRead()) {
            val existingInternal = runCatching { profileFile.readText() }.getOrNull()
            if (!isPlaceholderTemplate(existingInternal)) {
                Log.w(TAG, "Skipped overwriting real internal profile '${profile.name}' with placeholder template")
                return@runCatching false
            }
        }
        profileFile.parentFile?.mkdirs()
        profileFile.writeText(content)
        val externalFile = externalConfigFile()
        if (externalFile.exists()) {
            alignInternalToExternalTimestamp(externalFile, profileFile)
        }
        Log.i(TAG, "Synced external config -> active internal profile '${profile.name}'")
        true
    }.onFailure {
        Log.w(TAG, "Unable to sync external config to internal profile: ${it.message}")
    }.getOrDefault(false)

    suspend fun ensureDefaultProfileExists(context: Context) = defaultProfileMutex.withLock {
        runCatching {
            if (ProfileManager.list().isNotEmpty()) {
                return@runCatching
            }

            val externalFile = externalConfigFile()
            val externalText = runCatching {
                if (externalFile.exists() && externalFile.canRead()) {
                    externalFile.readText()
                } else {
                    null
                }
            }.getOrNull()?.takeIf { !isEffectivelyEmpty(it) }

            val initialContent = externalText ?: readDefaultTemplate(context)

            val fileID = ProfileManager.nextFileID()
            val configDirectory = File(context.filesDir, "configs").also { it.mkdirs() }
            val configFile = File(configDirectory, "$fileID.json")
            configFile.writeText(initialContent)

            if (externalText != null) {
                alignInternalToExternalTimestamp(externalFile, configFile)
            } else {
                ensureExternalConfigExists(context, configFile)
            }

            val typedProfile = TypedProfile().apply {
                type = TypedProfile.Type.Local
                path = configFile.path
            }
            val profile = Profile(
                name = DEFAULT_PROFILE_NAME,
                typed = typedProfile,
            ).apply {
                userOrder = ProfileManager.nextOrder()
            }

            ProfileManager.create(profile, andSelect = true)
            Log.i(TAG, "Created default profile '$DEFAULT_PROFILE_NAME' (id=${profile.id})")
        }.onFailure {
            Log.w(TAG, "Failed to ensure default CulturaVPN profile: ${it.message}")
        }
    }

    fun getInitialContentForNewCulturaProfile(context: Context): String {
        val externalFile = externalConfigFile()
        val externalText = runCatching {
            if (externalFile.exists() && externalFile.canRead()) {
                externalFile.readText()
            } else {
                null
            }
        }.getOrNull()?.takeIf { !isEffectivelyEmpty(it) }

        return externalText ?: readDefaultTemplate(context)
    }

    private val REJECT_DOMAINS = listOf(
        "play.googleapis.com",
        "play-fe.googleapis.com",
        "play-lh.googleusercontent.com",
        "firebaselogging.googleapis.com",
        "firebaselogging-pa.googleapis.com",
        "firebaseinstallations.googleapis.com",
        "crashlyticsreports-pa.googleapis.com",
        "telemetry.googleapis.com",
        "clientmetrics-pa.googleapis.com",
        "safebrowsing.googleapis.com",
        "google-analytics.com",
        "analytics.google.com",
        "googletagmanager.com",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "doubleclick.net",
        "app-measurement.com",
        "metrics.gstatic.com",
        "connectivitycheck.gstatic.com",
        "mtalk.google.com",
        "android.clients.google.com",
        "gvt1.com",
        "gvt2.com",
        "clientservices.googleapis.com",
        "optimizationguide-pa.googleapis.com",
        "update.googleapis.com",
        "appsflyer.com",
        "adjust.com",
        "branch.io",
        "applovin.com",
        "unityads.unity3d.com",
        "vungle.com",
        "mbridge.com",
        "pangle-global.com",
        "analytics.tiktok.com",
        "ads.tiktok.com",
        "log-va.tiktokv.com",
        "mon-va.tiktokv.com",
        "log16-normal-useast1a.tiktokv.com",
        "dit.whatsapp.net",
        "sentry.io",
        "bugsnag.com"
    )

    /**
     * Builds a cultura-route.json with one VLESS outbound per active provider plus a `direct`
     * outbound. Route rules reject known telemetry/ad domains and route remaining traffic to the
     * selected provider's outbound (falling back to the first active provider, then `direct`).
     *
     * Note: [VlessProvider] does not store per-provider package names, so real per-app
     * `package_name` routing rules cannot be derived here; outbound selection is done by the
     * default route rule instead.
     */
    fun buildCulturaRouteJson(providers: List<VlessProvider>, selectedProviderId: Long?): String {
        val json = Json { prettyPrint = true }

        val defaultTag = providers.firstOrNull { it.id == selectedProviderId }
            ?.takeIf { it.tag.isNotBlank() }?.tag
            ?: providers.firstOrNull { it.tag.isNotBlank() }?.tag
            ?: if (providers.isNotEmpty()) "proxy" else "direct"

        return json.encodeToString(json.buildJsonObject {
            put("log", jsonObject {
                put("level", "warn")
                put("timestamp", true)
            })

            put("dns", jsonObject {
                put("servers", jsonArray {
                    add(jsonObject {
                        put("tag", "dns-proxy")
                        put("type", "https")
                        put("server", "1.1.1.1")
                        put("detour", "proxy")
                    })
                    add(jsonObject {
                        put("tag", "dns-direct")
                        put("type", "local")
                    })
                })
                put("rules", jsonArray {
                    add(jsonObject {
                        put("domain_suffix", json.encodeToJsonElement(REJECT_DOMAINS))
                        put("action", "reject")
                    })
                })
                put("strategy", "ipv4_only")
            })

            put("inbounds", jsonArray {
                add(jsonObject {
                    put("type", "tun")
                    put("tag", "tun-in")
                    put("address", json.encodeToJsonElement(listOf("172.19.0.1/30")))
                    put("auto_route", true)
                    put("strict_route", true)
                })
            })

            put("outbounds", jsonArray {
                providers.forEachIndexed { index, p ->
                    val tag = if (p.tag.isNotBlank()) p.tag else "proxy${if (index == 0) "" else index + 1}"
                    add(jsonObject {
                        put("type", "vless")
                        put("tag", tag)
                        put("server", p.server)
                        put("server_port", p.serverPort)
                        put("uuid", p.uuid)
                        put("connect_timeout", "8s")
                        put("tcp_keep_alive", "30s")
                        put("tcp_keep_alive_interval", "15s")
                        put("tls", jsonObject {
                            put("enabled", true)
                            put("server_name", p.sni)
                            put("insecure", p.insecure)
                            put("utls", jsonObject {
                                put("enabled", true)
                                put("fingerprint", p.fingerprint)
                            })
                        })
                        put("transport", jsonObject {
                            put("type", p.transportType)
                            put("path", p.transportPath)
                            val headers = jsonObject {
                                if (p.transportHost.isNotBlank()) {
                                    put("Host", p.transportHost)
                                }
                            }
                            put("headers", headers)
                        })
                    })
                }
                add(jsonObject {
                    put("type", "direct")
                    put("tag", "direct")
                })
            })

            put("route", jsonObject {
                put("rules", jsonArray {
                    add(jsonObject {
                        put("inbound", "tun-in")
                        put("action", "sniff")
                    })
                    add(jsonObject {
                        put("protocol", "dns")
                        put("action", "hijack-dns")
                    })
                    add(jsonObject {
                        put("domain_suffix", json.encodeToJsonElement(REJECT_DOMAINS))
                        put("action", "reject")
                    })
                    add(jsonObject {
                        put("action", "route")
                        put("outbound", defaultTag)
                    })
                })
                put("default_domain_resolver", "dns-direct")
                put("auto_detect_interface", true)
            })

            put("experimental", jsonObject {
                put("clash_api", jsonObject {
                    put("external_controller", "127.0.0.1:9090")
                })
            })
        })
    }
}
