package br.com.multilive

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object StreamState {
    private val mutable = MutableStateFlow<Map<String, String>>(Destinations.all.associate { it.id to "Desconectado" })
    val statuses = mutable.asStateFlow()

    fun set(id: String, status: String) {
        mutable.value = mutable.value.toMutableMap().apply { put(id, status) }
    }

    fun reset() {
        mutable.value = Destinations.all.associate { it.id to "Desconectado" }
    }
}
