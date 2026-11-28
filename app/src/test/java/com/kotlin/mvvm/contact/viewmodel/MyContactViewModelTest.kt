package com.kotlin.mvvm.contact.viewmodel

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.data.ContactDatabase
import com.kotlin.mvvm.contact.data.ContactRepository
import com.kotlin.mvvm.contact.data.contactEntity
import com.kotlin.mvvm.contact.data.ContactEntity
import com.kotlin.mvvm.contact.data.inMemoryDatabase
import com.kotlin.mvvm.contact.model.Birthday
import com.kotlin.mvvm.contact.model.Circle
import com.kotlin.mvvm.contact.viewmodel.MyContactViewModel.UiEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class MyContactViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private lateinit var db: ContactDatabase
    private lateinit var viewModel: MyContactViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        db = inMemoryDatabase(app, dispatcher)
        viewModel = MyContactViewModel(app, ContactRepository(app, db.contactDao()))
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun doubleTappedSaveInsertsOneContact() = runTest(dispatcher) {
        viewModel.start(null)
        viewModel.onFirstNameChange("Ada")
        viewModel.onLastNameChange("Lovelace")

        viewModel.save()
        viewModel.save()
        advanceUntilIdle()

        assertEquals(1, db.contactDao().count())
    }

    @Test
    fun saveRightAfterDeleteDoesNotRestoreTheContact() = runTest(dispatcher) {
        db.contactDao().upsert(contactEntity("1"))
        viewModel.start("1")
        advanceUntilIdle()

        viewModel.delete()
        viewModel.save()
        advanceUntilIdle()

        assertNull(db.contactDao().getById("1"))
    }

    @Test
    fun failedSaveReportsAnErrorAndKeepsTheScreenOpen() = runTest(dispatcher) {
        val events = mutableListOf<UiEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.toList(events)
        }
        // Break the table under Room so the write throws, as a full disk would.
        db.openHelper.writableDatabase.execSQL("DROP TABLE contacts")
        viewModel.start(null)
        viewModel.onFirstNameChange("Ada")
        viewModel.onLastNameChange("Lovelace")

        viewModel.save()
        advanceUntilIdle()

        // An error message, and no Close: the user can still retry.
        assertEquals(listOf(UiEvent.Message(app.getString(R.string.storage_error))), events)
        assertFalse(viewModel.isLoading.value)
    }

    @Test
    fun editingKeepsWhatTheFormDoesNotShow() = runTest(dispatcher) {
        db.contactDao().upsert(
            ContactEntity(
                id = "1", firstName = "Ada", lastName = "Lovelace", email = null, phone = null,
                keepInTouchDays = 30, keepInTouchFrom = 100L, lastContactedAt = 200L, expiresAt = 300L
            )
        )
        viewModel.start("1")
        advanceUntilIdle()

        viewModel.onBirthdayChange(Birthday(12, 10, 1815))
        viewModel.onCircleChange(Circle.FRIENDS)
        viewModel.onNotesChange("  First programmer  ")
        viewModel.save()
        advanceUntilIdle()

        val saved = db.contactDao().getById("1")!!
        assertEquals("1815-12-10", saved.birthday)
        assertEquals("FRIENDS", saved.circle)
        assertEquals("First programmer", saved.notes)
        // Untouched by the form: same interval keeps its start, and these survive.
        assertEquals(100L, saved.keepInTouchFrom)
        assertEquals(200L, saved.lastContactedAt)
        assertEquals(300L, saved.expiresAt)
    }

    @Test
    fun aNewKeepInTouchIntervalCountsFromNow() = runTest(dispatcher) {
        db.contactDao().upsert(
            ContactEntity("1", "Ada", "Lovelace", null, null, keepInTouchDays = 30, keepInTouchFrom = 100L)
        )
        viewModel.start("1")
        advanceUntilIdle()

        viewModel.onKeepInTouchChange(7)
        viewModel.save()
        advanceUntilIdle()

        val saved = db.contactDao().getById("1")!!
        assertEquals(7, saved.keepInTouchDays)
        assertNotEquals(100L, saved.keepInTouchFrom)

        // Turning it off clears the start too.
        val again = MyContactViewModel(app, ContactRepository(app, db.contactDao()))
        again.start("1")
        advanceUntilIdle()
        again.onKeepInTouchChange(null)
        again.save()
        advanceUntilIdle()
        assertNull(db.contactDao().getById("1")!!.keepInTouchFrom)
    }

    @Test
    fun aSingleNameIsEnoughButANamelessContactIsRefused() = runTest(dispatcher) {
        val events = mutableListOf<UiEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.toList(events)
        }
        viewModel.start(null)

        viewModel.onPhoneChange("555-0100")
        viewModel.save()
        advanceUntilIdle()
        assertEquals(listOf(UiEvent.Message(app.getString(R.string.contact_name_empty))), events)
        assertEquals(0, db.contactDao().count())

        viewModel.onFirstNameChange("陈伟明")
        viewModel.save()
        advanceUntilIdle()
        assertEquals("陈伟明", db.contactDao().getAll().single().firstName)
    }
}
