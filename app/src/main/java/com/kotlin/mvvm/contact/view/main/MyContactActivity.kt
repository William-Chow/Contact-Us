package com.kotlin.mvvm.contact.view.main

import android.content.ActivityNotFoundException
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModelProvider
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.Utils
import com.kotlin.mvvm.contact.data.PickPhoneContact
import com.kotlin.mvvm.contact.model.Birthday
import com.kotlin.mvvm.contact.model.Circle
import com.kotlin.mvvm.contact.view.compose.ContactUsTheme
import com.kotlin.mvvm.contact.view.compose.EditActions
import com.kotlin.mvvm.contact.view.compose.EditContactScreen
import com.kotlin.mvvm.contact.viewmodel.MyContactViewModel

/** Adds a person, or edits one (opened from their page). */
class MyContactActivity : AppCompatActivity() {

    private lateinit var viewModel: MyContactViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        // Transparent system bars on every Android version, not only 15+ where it is enforced;
        // the Compose screens already pad for the status bar, navigation bar and keyboard.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        viewModel = ViewModelProvider(this)[MyContactViewModel::class.java]
        val selectedId = intent.getStringExtra(Utils.EXTRA_CONTACT_ID)

        setContent {
            ContactUsTheme {
                val form by viewModel.form.collectAsState()
                val isLoading by viewModel.isLoading.collectAsState()
                val context = LocalContext.current
                val pickPhoneContact = rememberLauncherForActivityResult(PickPhoneContact()) { uri ->
                    if (uri != null) viewModel.fillFromPhoneContact(uri)
                }

                LaunchedEffect(Unit) { viewModel.start(selectedId) }
                LaunchedEffect(Unit) {
                    viewModel.events.collect { event ->
                        when (event) {
                            is MyContactViewModel.UiEvent.Message ->
                                Toast.makeText(context, event.text, Toast.LENGTH_SHORT).show()

                            MyContactViewModel.UiEvent.Close -> finish()
                        }
                    }
                }

                EditContactScreen(
                    title = stringResource(
                        if (selectedId == null) R.string.new_contact else R.string.edit_contact
                    ),
                    form = form,
                    isLoading = isLoading,
                    isExisting = selectedId != null,
                    actions = object : EditActions {
                        override fun onFirstNameChange(value: String) = viewModel.onFirstNameChange(value)
                        override fun onLastNameChange(value: String) = viewModel.onLastNameChange(value)
                        override fun onEmailChange(value: String) = viewModel.onEmailChange(value)
                        override fun onPhoneChange(value: String) = viewModel.onPhoneChange(value)
                        override fun onBirthdayChange(value: Birthday?) = viewModel.onBirthdayChange(value)
                        override fun onCircleChange(value: Circle?) = viewModel.onCircleChange(value)
                        override fun onKeepInTouchChange(days: Int?) = viewModel.onKeepInTouchChange(days)
                        override fun onNotesChange(value: String) = viewModel.onNotesChange(value)
                        override fun onCancelClick() = finish()
                        override fun onSaveClick() = viewModel.save()
                        override fun onDeleteClick() = viewModel.delete()
                        override fun onFillFromContactsClick() {
                            try {
                                pickPhoneContact.launch(Unit)
                            } catch (e: ActivityNotFoundException) {
                                Toast.makeText(context, R.string.no_app_for_action, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                )
            }
        }
    }
}
