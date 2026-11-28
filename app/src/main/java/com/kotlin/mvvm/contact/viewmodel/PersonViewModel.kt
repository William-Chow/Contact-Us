package com.kotlin.mvvm.contact.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.data.ContactRepository
import com.kotlin.mvvm.contact.model.Contact
import com.kotlin.mvvm.contact.network.ResponseState
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One person's page: their details, birthday, keep-in-touch reminder and notes. */
class PersonViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: ContactRepository = ContactRepository(application)
) : AndroidViewModel(application) {

    /** Loading until the first read; Gone once the person has been deleted (e.g. from Edit). */
    sealed interface State {
        data object Loading : State
        data class Loaded(val contact: Contact) : State
        data object Gone : State
    }

    private val id = MutableStateFlow<String?>(null)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val state: StateFlow<State> = id
        .flatMapLatest { id ->
            if (id == null) flowOf(State.Loading)
            else repository.observeContact(id).map { it?.let(State::Loaded) ?: State.Gone }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), State.Loading)

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun start(contactId: String) {
        id.value = contactId
    }

    /** "Mark as contacted": the reminder starts counting again from today. */
    fun markContacted() {
        val contactId = id.value ?: return
        viewModelScope.launch {
            when (val result = repository.markContacted(contactId)) {
                is ResponseState.Success -> _messages.trySend(getApplication<Application>().getString(R.string.marked_contacted))
                is ResponseState.Error -> _messages.trySend(result.message)
            }
        }
    }

    /** A call or message started from this page counts as being in touch. */
    fun recordContacted() {
        val contactId = id.value ?: return
        viewModelScope.launch { repository.markContacted(contactId) }
    }

    fun keep() {
        val contactId = id.value ?: return
        viewModelScope.launch {
            when (val result = repository.keep(contactId)) {
                is ResponseState.Success -> _messages.trySend(getApplication<Application>().getString(R.string.temporary_kept))
                is ResponseState.Error -> _messages.trySend(result.message)
            }
        }
    }
}
