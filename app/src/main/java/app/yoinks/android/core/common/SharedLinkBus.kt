package app.yoinks.android.core.common

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Hands links shared into the app (SEND/VIEW intents) to the Home screen. */
@Singleton
class SharedLinkBus @Inject constructor() {
    private val _pending = MutableStateFlow<String?>(null)
    val pending: StateFlow<String?> = _pending.asStateFlow()

    fun post(text: String) { _pending.value = text }

    fun consume(): String? = _pending.value.also { _pending.value = null }
}
