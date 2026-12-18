package io.nekohasekai.sfa.database

@Suppress("RedundantSuspendModifier")
object VlessProviderManager {
    private val callbacks = mutableListOf<() -> Unit>()

    fun registerCallback(callback: () -> Unit) {
        callbacks.add(callback)
    }

    fun unregisterCallback(callback: () -> Unit) {
        callbacks.remove(callback)
    }

    private fun notifyCallbacks() {
        for (callback in callbacks.toList()) {
            callback()
        }
    }

    suspend fun nextOrder(): Long = ProfileManager.vlessProviderDao().nextOrder() ?: 0

    suspend fun get(id: Long): VlessProvider? = ProfileManager.vlessProviderDao().get(id)

    suspend fun create(provider: VlessProvider): VlessProvider {
        provider.userOrder = nextOrder()
        provider.id = ProfileManager.vlessProviderDao().insert(provider)
        notifyCallbacks()
        return provider
    }

    suspend fun update(provider: VlessProvider): Int {
        try {
            return ProfileManager.vlessProviderDao().update(provider)
        } finally {
            notifyCallbacks()
        }
    }

    suspend fun delete(provider: VlessProvider): Int {
        try {
            return ProfileManager.vlessProviderDao().delete(provider)
        } finally {
            notifyCallbacks()
        }
    }

    suspend fun list(): List<VlessProvider> = ProfileManager.vlessProviderDao().list()

    suspend fun listActive(): List<VlessProvider> = ProfileManager.vlessProviderDao().listActive()
}
