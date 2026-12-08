package com.kotlin.mvvm.contact.data

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.model.Birthday
import com.kotlin.mvvm.contact.model.Contact
import com.kotlin.mvvm.contact.network.ResponseState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID

/**
 * The user's contacts, stored on the device. Room is the only source of truth; contacts only
 * arrive from the user: typed in, picked or imported from the phone's address book, or restored
 * from a backup file they chose. Nothing is fetched from the network.
 *
 * Failures (disk full, permission revoked, unreadable file) come back as [ResponseState.Error]
 * with a message for the user, rather than throwing out of the caller's viewModelScope.
 */
class ContactRepository(
    context: Context,
    private val dao: ContactDao = ContactDatabase.get(context).contactDao(),
    private val phoneContacts: PhoneContactsSource = PhoneContactsReader(context.contentResolver)
) {

    private val appContext = context.applicationContext

    fun observeContacts(): Flow<List<Contact>> =
        dao.observeAll().map { entities -> entities.map { it.toContact() } }

    fun observeContact(id: String): Flow<Contact?> = dao.observeById(id).map { it?.toContact() }

    suspend fun getContact(id: String): Contact? = dao.getById(id)?.toContact()

    /** Every contact, for the daily reminders and the widget. */
    suspend fun getAll(): List<Contact> = dao.getAll().map { it.toContact() }

    /** Records that the user called, messaged or met this person, which resets their reminder. */
    suspend fun markContacted(id: String, at: Long = System.currentTimeMillis()): ResponseState<Unit> =
        stored { dao.markContacted(id, at) }

    /** Sets (or with null, removes) one person's birthday without opening the editor. */
    suspend fun setBirthday(id: String, birthday: Birthday?): ResponseState<Unit> =
        stored { dao.setBirthday(id, birthday?.toStorage()) }

    /** Keeps a temporary contact for good. */
    suspend fun keep(id: String): ResponseState<Unit> = stored { dao.keep(id) }

    /** Deletes temporary contacts whose time is up. Returns how many went. */
    suspend fun deleteExpired(now: Long = System.currentTimeMillis()): Int = dao.deleteExpired(now)

    /** Inserts a contact with a blank id, or updates the existing row. Returns the stored id. */
    suspend fun save(contact: Contact): ResponseState<String> = stored {
        val id = contact.id.ifBlank { UUID.randomUUID().toString() }
        dao.upsert(ContactEntity.from(contact.copy(id = id)))
        id
    }

    suspend fun delete(id: String): ResponseState<Unit> = stored { dao.deleteAndRemember(id) }

    /** The details of a phone number picked in the system contact picker, or null if it's gone. */
    suspend fun readPickedPhoneContact(phoneUri: Uri): ResponseState<Contact?> = stored {
        withContext(Dispatchers.IO) { phoneContacts.readPicked(phoneUri) }
    }

    /**
     * Copies the phone's contacts in. Needs READ_CONTACTS. Skips contacts already imported, ones
     * the user deleted here, and ones they already typed in by hand (same name and number).
     *
     * People already here get the birthday saved on the phone when they have none yet, so
     * importing again after updating to 6.0 brings in the birthdays of earlier imports. A
     * birthday set in this app is never replaced.
     */
    suspend fun importFromPhone(): ResponseState<ImportResult> = stored {
        val fromPhone = withContext(Dispatchers.IO) {
            try {
                phoneContacts.readAll()
            } catch (e: SecurityException) {
                throw UserFacingException(R.string.import_permission_denied)
            }
        }
        val existing = dao.getAll()
        val existingIds = existing.mapTo(HashSet()) { it.id }
        val byDuplicateKey = existing.associateBy { PhoneContactsMapper.duplicateKey(it.toContact()) }
        val birthdaysBefore = existing.count { it.birthday != null }

        val added = dao.insertMissing(
            fromPhone
                .filterNot { PhoneContactsMapper.duplicateKey(it) in byDuplicateKey }
                .map { ContactEntity.from(it) }
        )
        fromPhone.forEach { phone ->
            val birthday = phone.birthday?.toStorage() ?: return@forEach
            val targetId = if (phone.id in existingIds) phone.id
            else byDuplicateKey[PhoneContactsMapper.duplicateKey(phone)]?.id ?: return@forEach
            dao.fillBirthday(targetId, birthday)
        }
        ImportResult(
            added = added,
            birthdays = dao.getAll().count { it.birthday != null } - birthdaysBefore
        )
    }

    /** What an import did: contacts added, and birthdays that are new (on new or existing people). */
    data class ImportResult(val added: Int, val birthdays: Int)

    /** Writes every contact to the file the user chose. Returns how many were written. */
    suspend fun exportBackup(target: Uri): ResponseState<Int> = stored {
        val contacts = dao.getAll().map { it.toContact() }
        val json = BackupFormat.encode(contacts, System.currentTimeMillis())
        withContext(Dispatchers.IO) {
            try {
                appContext.contentResolver.openOutputStream(target, "wt")
                    ?.bufferedWriter()
                    ?.use { it.write(json) }
                    ?: throw IOException("No output stream for $target")
            } catch (e: IOException) {
                throw UserFacingException(R.string.export_failed)
            }
        }
        contacts.size
    }

    /**
     * Adds the contacts from a backup file the user chose, including ones they deleted here since.
     * Contacts already on the device are left as they are. Returns how many were added.
     */
    suspend fun restoreBackup(source: Uri): ResponseState<Int> = stored {
        val text = withContext(Dispatchers.IO) {
            try {
                appContext.contentResolver.openInputStream(source)
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    ?: throw IOException("No input stream for $source")
            } catch (e: IOException) {
                throw UserFacingException(R.string.restore_read_failed)
            }
        }
        val contacts = try {
            BackupFormat.decode(text)
        } catch (e: InvalidBackupException) {
            throw UserFacingException(R.string.restore_invalid)
        }
        dao.restore(contacts.map { ContactEntity.from(it) })
    }

    private suspend fun <T> stored(block: suspend () -> T): ResponseState<T> =
        try {
            ResponseState.Success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: UserFacingException) {
            ResponseState.Error(null, appContext.getString(e.messageRes))
        } catch (e: Exception) {
            ResponseState.Error(null, appContext.getString(R.string.storage_error))
        }

    /** A failure with a specific message for the user, instead of the generic storage error. */
    private class UserFacingException(@param:StringRes val messageRes: Int) : Exception()
}
