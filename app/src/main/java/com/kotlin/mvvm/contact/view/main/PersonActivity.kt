package com.kotlin.mvvm.contact.view.main

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleEventEffect
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.Utils
import com.kotlin.mvvm.contact.ads.FullScreenAds
import com.kotlin.mvvm.contact.reach.BirthdayCard
import com.kotlin.mvvm.contact.reach.ReachOut
import com.kotlin.mvvm.contact.reminders.ReminderTap
import com.kotlin.mvvm.contact.view.compose.ContactUsTheme
import com.kotlin.mvvm.contact.view.compose.PersonScreen
import com.kotlin.mvvm.contact.view.compose.WishDialog
import com.kotlin.mvvm.contact.view.compose.WishFollowUpHost
import com.kotlin.mvvm.contact.view.compose.rememberWishFollowUp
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
        if (savedInstanceState == null) ReminderTap.logIfFromReminder(this, intent, "open")
        viewModel = ViewModelProvider(this)[PersonViewModel::class.java]
        viewModel.start(contactId)

        setContent {
            ContactUsTheme {
                val state by viewModel.state.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()
                var today by remember { mutableStateOf(LocalDate.now()) }
                // The birthday notification opens this page with the wish dialog already up.
                var wishOpen by rememberSaveable { mutableStateOf(intent.getBooleanExtra(EXTRA_OPEN_WISH, false)) }
                val wishFollowUp = rememberWishFollowUp()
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
                        onKeepClick = viewModel::keep,
                        onWishClick = { wishOpen = true }
                    )
                }
                val person = (state as? PersonViewModel.State.Loaded)?.contact
                if (wishOpen && person != null) {
                    WishDialog(
                        contact = person,
                        onSend = { channel, message ->
                            val target = if (channel == null) ReachOut.share(message, getString(R.string.wish_share_title))
                            else ReachOut.withMessage(this, person, channel, message)
                            if (target == null) {
                                Toast.makeText(this, R.string.whatsapp_needs_country_code, Toast.LENGTH_LONG).show()
                            } else {
                                wishOpen = false
                                try {
                                    startActivity(target)
                                    viewModel.recordContacted()
                                    wishFollowUp.markSent(this@PersonActivity, person.id)
                                } catch (e: ActivityNotFoundException) {
                                    scope.launch { snackbarHostState.showSnackbar(getString(R.string.no_app_for_action)) }
                                }
                            }
                        },
                        onSendCard = { message, design ->
                            wishOpen = false
                            scope.launch {
                                // Plain text if the picture can't be made (no space left, say).
                                val target = try {
                                    BirthdayCard.shareIntent(this@PersonActivity, person, message, design)
                                } catch (e: Exception) {
                                    ReachOut.share(message, getString(R.string.wish_share_title))
                                }
                                try {
                                    startActivity(target)
                                    viewModel.recordContacted()
                                    wishFollowUp.markSent(this@PersonActivity, person.id, design)
                                } catch (e: ActivityNotFoundException) {
                                    snackbarHostState.showSnackbar(getString(R.string.no_app_for_action))
                                }
                            }
                        },
                        onDismiss = { wishOpen = false }
                    )
                }
                WishFollowUpHost(wishFollowUp)
            }
        }
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        FullScreenAds.noteInteraction()
    }

    companion object {
        private const val EXTRA_OPEN_WISH = "open_wish"

        /** [openWish] opens the birthday wish dialog straight away (from the birthday notification). */
        fun intent(context: Context, contactId: String, openWish: Boolean = false): Intent =
            Intent(context, PersonActivity::class.java)
                .putExtra(Utils.EXTRA_CONTACT_ID, contactId)
                .putExtra(EXTRA_OPEN_WISH, openWish)
                // Distinct per person and purpose, so PendingIntents don't replace each other.
                .setAction(if (openWish) "wish:$contactId" else "person:$contactId")
    }
}
