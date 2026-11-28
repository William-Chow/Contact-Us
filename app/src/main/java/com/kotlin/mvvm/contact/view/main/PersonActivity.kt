package com.kotlin.mvvm.contact.view.main

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleEventEffect
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.Utils
import com.kotlin.mvvm.contact.reach.ReachOut
import com.kotlin.mvvm.contact.view.compose.ContactUsTheme
import com.kotlin.mvvm.contact.view.compose.PersonScreen
import com.kotlin.mvvm.contact.viewmodel.PersonViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/** One person's page. Opened from the lists, the widget and reminder notifications. */
class PersonActivity : AppCompatActivity() {

    private lateinit var viewModel: PersonViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val contactId = intent.getStringExtra(Utils.EXTRA_CONTACT_ID)
        if (contactId == null) {
            finish()
            return
        }
        viewModel = ViewModelProvider(this)[PersonViewModel::class.java]
        viewModel.start(contactId)

        setContent {
            ContactUsTheme {
                val state by viewModel.state.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()
                var today by remember { mutableStateOf(LocalDate.now()) }
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { today = LocalDate.now() }
                LaunchedEffect(Unit) {
                    viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
                }

                when (val current = state) {
                    PersonViewModel.State.Loading -> Unit
                    // Deleted from the edit screen, or by the temporary-contact clean-up.
                    PersonViewModel.State.Gone -> LaunchedEffect(Unit) { finish() }
                    is PersonViewModel.State.Loaded -> PersonScreen(
                        contact = current.contact,
                        today = today,
                        zone = ZoneId.systemDefault(),
                        snackbarHostState = snackbarHostState,
                        onBackClick = { finish() },
                        onEditClick = {
                            startActivity(
                                Intent(this, MyContactActivity::class.java)
                                    .putExtra(Utils.EXTRA_CONTACT_ID, contactId)
                            )
                        },
                        onReach = { channel ->
                            val target = ReachOut.intent(this, current.contact, channel)
                            if (target == null) {
                                scope.launch {
                                    snackbarHostState.showSnackbar(getString(R.string.whatsapp_needs_country_code))
                                }
                            } else {
                                try {
                                    startActivity(target)
                                    viewModel.recordContacted()
                                } catch (e: ActivityNotFoundException) {
                                    scope.launch { snackbarHostState.showSnackbar(getString(R.string.no_app_for_action)) }
                                }
                            }
                        },
                        onMarkContacted = viewModel::markContacted,
                        onKeepClick = viewModel::keep
                    )
                }
            }
        }
    }

    companion object {
        fun intent(context: Context, contactId: String): Intent =
            Intent(context, PersonActivity::class.java)
                .putExtra(Utils.EXTRA_CONTACT_ID, contactId)
                // Distinct per person, so PendingIntents for different people don't replace each other.
                .setAction("person:$contactId")
    }
}
