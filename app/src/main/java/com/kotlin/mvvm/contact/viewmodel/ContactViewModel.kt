package com.kotlin.mvvm.contact.viewmodel

import android.app.Application
import android.net.Uri
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.analytics.Events
import com.kotlin.mvvm.contact.data.ContactRepository
import com.kotlin.mvvm.contact.model.Birthday
import com.kotlin.mvvm.contact.model.Circle
import com.kotlin.mvvm.contact.model.Contact
import com.kotlin.mvvm.contact.model.ContactNames
import com.kotlin.mvvm.contact.network.ResponseState
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The home screen: Upcoming, People and Chat without saving. */
// The single-argument constructor is what ViewModelProvider calls; tests pass a repository
// backed by an in-memory database.
class ContactViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: ContactRepository = ContactRepository(application)
) : AndroidViewModel(application) {

    sealed interface UiEvent {
        data class Message(val text: String) : UiEvent

        /** An import brought in birthdays: a good moment to ask for notifications. */
        data object BirthdaysImported : UiEvent
    }

    // Backed by Room, so a save or delete on the edit screen shows up here without a manual refresh.
    // Null until Room's first emission, so "not loaded yet" isn't mistaken for "no contacts".
    // Only the user's own contacts live here: nothing is imported unless they ask for it.
    val contacts: StateFlow<List<Contact>?> = repository.observeContacts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    /** The People tab's group filter; null shows everyone. */
    private val _circle = MutableStateFlow<Circle?>(null)
    val circle: StateFlow<Circle?> = _circle.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    fun onQueryChange(value: String) {
        _query.value = value
    }

    fun onCircleChange(value: Circle?) {
        _circle.value = value
    }

    // One-shot messages (errors / info). Channel avoids the sticky-event replay of LiveData.
    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    // Import, export and restore all hit the database and drive the one spinner, so only one runs
    // at a time; taps while one is running are ignored rather than queued.
    private var work: Job? = null

    /** Copies the phone's contacts and their birthdays in. Call only once READ_CONTACTS is granted. */
    fun importFromPhone() {
        if (work?.isActive == true) return
        _isBusy.value = true
        work = viewModelScope.launch {
            when (val result = repository.importFromPhone()) {
                is ResponseState.Success -> {
                    val (added, birthdays) = result.data
                    Events.log(
                        getApplication(), Events.CONTACTS_IMPORTED,
                        Events.P_ADDED to Events.bucket(added), Events.P_BIRTHDAYS to Events.bucket(birthdays)
                    )
                    val res = getApplication<Application>().resources
                    val parts = buildList {
                        if (added > 0) add(res.getQuantityString(R.plurals.import_added, added, added))
                        if (birthdays > 0) add(res.getQuantityString(R.plurals.import_birthdays, birthdays, birthdays))
                    }
                    emit(if (parts.isEmpty()) getString(R.string.import_up_to_date) else parts.joinToString(" · "))
                    if (birthdays > 0) _events.trySend(UiEvent.BirthdaysImported)
                }
                is ResponseState.Error -> emit(result.message)
            }
            _isBusy.value = false
        }
    }

    fun exportBackup(target: Uri) = runExclusive(
        task = { repository.exportBackup(target) },
        added = R.plurals.backup_exported,
        noneMessage = R.string.backup_exported_empty
    )

    fun restoreBackup(source: Uri) = runExclusive(
        task = { repository.restoreBackup(source) },
        added = R.plurals.restore_added
    )

    /** The Done button on a keep-in-touch reminder. */
    fun markContacted(id: String) {
        viewModelScope.launch {
            when (val result = repository.markContacted(id)) {
                is ResponseState.Success -> emit(getString(R.string.marked_contacted))
                is ResponseState.Error -> emit(result.message)
            }
        }
    }

    /** Records a call or message started from the app, which resets that person's reminder. */
    fun recordContacted(id: String) {
        viewModelScope.launch { repository.markContacted(id) }
    }

    /**
     * Saves a number from Chat without saving as a temporary contact, deleted after [days] days
     * unless the user keeps it. Without a name, the number stands in for one.
     */
    fun saveTemporary(name: String, displayNumber: String, days: Int) {
        viewModelScope.launch {
            val result = repository.save(
                Contact(
                    id = "",
                    firstName = name.trim().ifEmpty { displayNumber },
                    lastName = "",
                    phone = displayNumber,
                    expiresAt = System.currentTimeMillis() + days * DAY_MS
                )
            )
            if (result is ResponseState.Error) emit(result.message)
        }
    }

    /** From the Add birthdays list: saves [birthday] for [contact] and says so. */
    fun setBirthday(contact: Contact, birthday: Birthday?) {
        viewModelScope.launch {
            when (val result = repository.setBirthday(contact.id, birthday)) {
                is ResponseState.Success -> if (birthday != null) {
                    emit(
                        getApplication<Application>().getString(
                            R.string.birthday_saved,
                            ContactNames.displayName(contact.firstName, contact.lastName)
                        )
                    )
                }
                is ResponseState.Error -> emit(result.message)
            }
        }
    }

    fun keep(id: String) {
        viewModelScope.launch {
            when (val result = repository.keep(id)) {
                is ResponseState.Success -> emit(getString(R.string.temporary_kept))
                is ResponseState.Error -> emit(result.message)
            }
        }
    }

    fun onImportPermissionDenied() = emit(getString(R.string.import_permission_denied))

    /** Surfaces an error raised outside the ViewModel (e.g. the UMP consent form). */
    fun reportError(message: String) = emit(message)

    private fun runExclusive(
        task: suspend () -> ResponseState<Int>,
        @PluralsRes added: Int,
        @StringRes noneMessage: Int = R.string.import_up_to_date
    ) {
        if (work?.isActive == true) return
        _isBusy.value = true
        work = viewModelScope.launch {
            when (val result = task()) {
                is ResponseState.Success -> emit(
                    if (result.data == 0) getString(noneMessage)
                    else getApplication<Application>().resources
                        .getQuantityString(added, result.data, result.data)
                )
                is ResponseState.Error -> emit(result.message)
            }
            _isBusy.value = false
        }
    }

    private fun emit(message: String) {
        _events.trySend(UiEvent.Message(message))
    }

    private fun getString(resId: Int): String = getApplication<Application>().getString(resId)

    private companion object {
        const val DAY_MS = 24 * 60 * 60 * 1000L
    }
}
