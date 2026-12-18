package io.nekohasekai.sfa.compose.screen.providers

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.nekohasekai.sfa.database.VlessProvider
import io.nekohasekai.sfa.database.VlessProviderManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

class VlessProvidersViewModel(application: Application) : AndroidViewModel(application) {
    private val _providers = MutableStateFlow(emptyList<VlessProvider>())
    val providers: StateFlow<List<VlessProvider>> = _providers.asStateFlow()

    var showAddDialog: Boolean = false
    var editingProvider: VlessProvider? = null
    var saved: Boolean = false

    init {
        loadProviders()
    }

    fun loadProviders() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { VlessProviderManager.list() }
            _providers.value = list
        }
    }

    fun addProvider(provider: VlessProvider) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                VlessProviderManager.create(provider)
            }
            loadProviders()
            showAddDialog = false
            saved = true
        }
    }

    fun updateProvider(provider: VlessProvider) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                VlessProviderManager.update(provider)
            }
            loadProviders()
            editingProvider = null
            saved = true
        }
    }

    fun deleteProvider(provider: VlessProvider) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                VlessProviderManager.delete(provider)
            }
            loadProviders()
            saved = true
        }
    }

    fun showEditDialog(provider: VlessProvider) {
        editingProvider = provider
        showAddDialog = true
    }
}
