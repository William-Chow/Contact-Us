package com.kotlin.mvvm.contact.view.main

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.ViewModelProvider
import com.kotlin.mvvm.contact.view.compose.AddBirthdaysScreen
import com.kotlin.mvvm.contact.view.compose.ContactUsTheme
import com.kotlin.mvvm.contact.viewmodel.ContactViewModel
import kotlinx.coroutines.launch

/** Add birthdays: everyone without one, a tap each. Opened from Upcoming and the menu. */
class BirthdaysActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val viewModel = ViewModelProvider(this)[ContactViewModel::class.java]

        setContent {
            ContactUsTheme {
                val contacts by viewModel.contacts.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()
                LaunchedEffect(Unit) {
                    viewModel.events.collect { event ->
                        if (event is ContactViewModel.UiEvent.Message) {
                            // Replaces the previous message at once, so quick entries don't queue up.
                            snackbarHostState.currentSnackbarData?.dismiss()
                            scope.launch { snackbarHostState.showSnackbar(event.text) }
                        }
                    }
                }
                AddBirthdaysScreen(
                    contacts = contacts,
                    snackbarHostState = snackbarHostState,
                    onBackClick = { finish() },
                    onSetBirthday = viewModel::setBirthday
                )
            }
        }
    }
}
