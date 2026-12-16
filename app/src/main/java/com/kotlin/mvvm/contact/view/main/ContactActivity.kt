package com.kotlin.mvvm.contact.view.main

import com.kotlin.mvvm.contact.analytics.Events
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleEventEffect
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.config.RemoteSettings
import com.kotlin.mvvm.contact.Utils
import com.kotlin.mvvm.contact.ads.AdPrefs
import com.kotlin.mvvm.contact.ads.AdRules
import com.kotlin.mvvm.contact.ads.ConsentManager
import com.kotlin.mvvm.contact.ads.FullScreenAds
import com.kotlin.mvvm.contact.ads.NativeAds
import com.kotlin.mvvm.contact.model.Circle
import com.kotlin.mvvm.contact.model.Contact
import com.kotlin.mvvm.contact.model.Reminders
import com.kotlin.mvvm.contact.reach.BirthdayCard
import com.kotlin.mvvm.contact.reach.Channel
import com.kotlin.mvvm.contact.reach.PhoneNumbers
import com.kotlin.mvvm.contact.reach.ReachOut
import com.kotlin.mvvm.contact.reminders.ReminderNotifier
import com.kotlin.mvvm.contact.reminders.ReminderSettings
import com.kotlin.mvvm.contact.view.compose.ContactUsTheme
import com.kotlin.mvvm.contact.view.compose.HomeActions
import com.kotlin.mvvm.contact.view.compose.HomeScreen
import com.kotlin.mvvm.contact.view.compose.HomeTab
import com.kotlin.mvvm.contact.view.compose.ImportContactsDisclosure
import com.kotlin.mvvm.contact.view.base.AppStart
import com.kotlin.mvvm.contact.view.compose.NotificationsRationale
import com.kotlin.mvvm.contact.view.compose.WishDialog
import com.kotlin.mvvm.contact.view.compose.WishFollowUpHost
import com.kotlin.mvvm.contact.view.compose.rememberWishFollowUp
import com.kotlin.mvvm.contact.widget.WidgetPin
import com.kotlin.mvvm.contact.viewmodel.ContactViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/** The launcher screen (the old SplashActivity name points here; see the manifest). */
class ContactActivity : AppCompatActivity() {

    private lateinit var viewModel: ContactViewModel
    private val settings by lazy { ReminderSettings.get(this) }
    private val notifier by lazy { ReminderNotifier(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        // Read before super.onCreate, which reports this activity as created.
        val coldLaunch = savedInstanceState == null && !AppStart.anyActivityCreated &&
            FullScreenAds.isLauncherIntent(intent)
        // Transparent system bars on every Android version, not only 15+ where it is enforced;
        // the Compose screens already pad for the status bar, navigation bar and keyboard.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // The app-open ad: only a cold start from the launcher icon (never a reminder, the widget
        // or recents), not in the first 24 hours, at most every 4 hours. The splash screen stays
        // until the ad is up or has had its 4 seconds (consent check included), so the ad never lands on a screen the user
        // is already tapping (the 5.x one did, under a Skip button).
        val appOpenStarted = FullScreenAds.appOpenAllowed(this, coldLaunch)
        if (appOpenStarted) {
            var waitingForAd = true
            splash.setKeepOnScreenCondition { waitingForAd }
            FullScreenAds.showAppOpen(this) { waitingForAd = false }
        }

        viewModel = ViewModelProvider(this)[ContactViewModel::class.java]

        setContent {
            ContactUsTheme {
                val contacts by viewModel.contacts.collectAsState()
                val query by viewModel.query.collectAsState()
                val circle by viewModel.circle.collectAsState()
                val isBusy by viewModel.isBusy.collectAsState()
                val prefs by settings.state.collectAsState()
                val consent by ConsentManager.state.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()
                var tab by rememberSaveable { mutableStateOf(HomeTab.UPCOMING) }
                var showImportDisclosure by rememberSaveable { mutableStateOf(false) }
                var showNotificationsRationale by rememberSaveable { mutableStateOf(false) }
                var wishForId by rememberSaveable { mutableStateOf<String?>(null) }
                val wishFollowUp = rememberWishFollowUp()
                val nativeAd by NativeAds.ad.collectAsState()
                val remote by RemoteSettings.values.collectAsState()
                val adPrefs = remember { AdPrefs.get(this) }
                var widgetCardDismissed by remember { mutableStateOf(adPrefs.widgetCardDismissed) }
                val canPinWidget = remember { WidgetPin.isSupported(this) }
                var widgetPlaced by remember { mutableStateOf(WidgetPin.isPlaced(this)) }
                // Re-read on resume: the date moves on overnight, and notifications may have been
                // allowed in Android settings meanwhile.
                var today by remember { mutableStateOf(LocalDate.now()) }
                var notificationsAllowed by remember { mutableStateOf(notifier.canPost()) }
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    today = LocalDate.now()
                    notificationsAllowed = notifier.canPost()
                    widgetPlaced = WidgetPin.isPlaced(this@ContactActivity)
                }

                val contactsPermission = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { granted ->
                    Events.log(this@ContactActivity, Events.CONTACTS_PERMISSION, Events.P_GRANTED to if (granted) 1L else 0L)
                    if (granted) viewModel.importFromPhone() else viewModel.onImportPermissionDenied()
                }
                val notificationsPermission = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { notificationsAllowed = notifier.canPost() }
                val exportFile = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE)
                ) { uri -> if (uri != null) viewModel.exportBackup(uri) }
                val restoreFile = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument()
                ) { uri -> if (uri != null) viewModel.restoreBackup(uri) }

                fun requestNotifications() {
                    val canAsk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED &&
                        (!settings.askedForNotifications ||
                            shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))
                    if (canAsk) {
                        settings.askedForNotifications = true
                        notificationsPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        // Already refused for good, or switched off for the whole app: only
                        // Android's settings can turn them back on.
                        startOrExplain {
                            startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                            )
                        }
                    }
                }

                LaunchedEffect(Unit) {
                    viewModel.events.collect { event ->
                        when (event) {
                            // Launched, not awaited: showSnackbar suspends until the message goes,
                            // which held back the notifications prompt after an import.
                            is ContactViewModel.UiEvent.Message ->
                                scope.launch { snackbarHostState.showSnackbar(event.text) }
                            ContactViewModel.UiEvent.BirthdaysImported ->
                                if (!notifier.canPost() && !settings.askedForNotifications) {
                                    showNotificationsRationale = true
                                }
                        }
                    }
                }

                val selectTab: (HomeTab) -> Unit = { tab = it }
                val hasReminders = contacts.orEmpty().any {
                    it.expiresAt == null && (it.birthday != null || it.keepInTouchDays != null)
                }
                val hasBirthdays = contacts.orEmpty().any { it.expiresAt == null && it.birthday != null }
                val upcomingRows = remember(contacts, today) {
                    Reminders.upcoming(contacts.orEmpty().filter { it.expiresAt == null }, today, ZoneId.systemDefault()).size
                }
                // Only asked for when the Upcoming list is long enough to carry one (AdRules), and
                // refreshed on return once the held ad has gone stale.
                val wantsNativeAd = tab == HomeTab.UPCOMING && consent.canRequestAds && remote.nativeEnabled &&
                    AdRules.nativeAdSlot(upcomingRows) != null
                LaunchedEffect(wantsNativeAd) { if (wantsNativeAd) NativeAds.ensureLoaded(this@ContactActivity) }
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    if (wantsNativeAd) NativeAds.ensureLoaded(this@ContactActivity)
                }

                HomeScreen(
                    tab = tab,
                    contacts = contacts,
                    today = today,
                    zone = ZoneId.systemDefault(),
                    query = query,
                    circle = circle,
                    isBusy = isBusy,
                    showNotificationsCard = hasReminders && !notificationsAllowed,
                    showPrivacyOptions = consent.privacyOptionsRequired,
                    defaultCountryIso = remember { PhoneNumbers.defaultCountryIso(this) },
                    temporaryDays = prefs.temporaryDays,
                    nativeAd = if (consent.canRequestAds && remote.nativeEnabled) nativeAd else null,
                    showWidgetCard = canPinWidget && hasBirthdays && !widgetPlaced && !widgetCardDismissed,
                    canAddWidget = canPinWidget,
                    snackbarHostState = snackbarHostState,
                    actions = object : HomeActions {
                        override fun onTabChange(tab: HomeTab) = selectTab(tab)
                        override fun onQueryChange(query: String) = viewModel.onQueryChange(query)
                        override fun onCircleChange(circle: Circle?) = viewModel.onCircleChange(circle)
                        override fun onAddClick() = openEdit(null)
                        override fun onPersonClick(id: String) = startActivity(PersonActivity.intent(this@ContactActivity, id))
                        override fun onImportClick() {
                            // The disclosure only comes before the first permission request; once
                            // granted, importing again just runs.
                            if (hasContactsPermission()) viewModel.importFromPhone()
                            else showImportDisclosure = true
                        }
                        override fun onExportClick() {
                            startOrExplain { exportFile.launch("contact-us-backup-${LocalDate.now()}.json") }
                        }
                        override fun onRestoreClick() {
                            startOrExplain { restoreFile.launch(RESTORE_MIME_TYPES) }
                        }
                        override fun onSettingsClick() =
                            startActivity(Intent(this@ContactActivity, SettingsActivity::class.java))
                        override fun onPrivacyPolicyClick() {
                            startOrExplain {
                                startActivity(Intent(Intent.ACTION_VIEW, getString(R.string.privacy_policy_url).toUri()))
                            }
                        }
                        override fun onPrivacyOptionsClick() {
                            ConsentManager.showPrivacyOptions(this@ContactActivity) { errorMessage ->
                                if (errorMessage != null) viewModel.reportError(errorMessage)
                            }
                        }
                        override fun onEnableNotificationsClick() {
                            requestNotifications()
                        }
                        override fun onReach(contact: Contact, channel: Channel) {
                            val target = ReachOut.intent(this@ContactActivity, contact, channel)
                            if (target == null) {
                                scope.launch { snackbarHostState.showSnackbar(getString(R.string.whatsapp_needs_country_code)) }
                                return
                            }
                            if (startOrExplain { startActivity(target) }) viewModel.recordContacted(contact.id)
                        }
                        override fun onMarkContacted(id: String) = viewModel.markContacted(id)
                        override fun onOpenWhatsApp(
                            digits: String,
                            message: String,
                            saveAsName: String?,
                            displayNumber: String
                        ) {
                            val opened = startOrExplain { startActivity(ReachOut.whatsApp(digits, message)) }
                            if (opened) {
                                Events.log(this@ContactActivity, Events.QUICK_CHAT, Events.P_SAVED to if (saveAsName != null) 1L else 0L)
                            }
                            if (opened && saveAsName != null) {
                                viewModel.saveTemporary(saveAsName, displayNumber, prefs.temporaryDays)
                            }
                        }
                        override fun onKeep(id: String) = viewModel.keep(id)
                        override fun onWish(contact: Contact) {
                            wishForId = contact.id
                        }
                        override fun onAddBirthdaysClick() =
                            startActivity(Intent(this@ContactActivity, BirthdaysActivity::class.java))
                        override fun onAddWidgetClick() {
                            if (!WidgetPin.request(this@ContactActivity)) viewModel.reportError(getString(R.string.no_app_for_action))
                        }
                        override fun onDismissWidgetCard() {
                            adPrefs.widgetCardDismissed = true
                            widgetCardDismissed = true
                        }
                    }
                )

                contacts?.firstOrNull { it.id == wishForId }?.let { person ->
                    WishDialog(
                        contact = person,
                        onSend = { channel, message ->
                            val target = if (channel == null) ReachOut.share(message, getString(R.string.wish_share_title))
                            else ReachOut.withMessage(this, person, channel, message)
                            if (target == null) {
                                // A toast, because a snackbar would sit under the dialog's scrim.
                                Toast.makeText(this, R.string.whatsapp_needs_country_code, Toast.LENGTH_LONG).show()
                            } else {
                                wishForId = null
                                if (startOrExplain { startActivity(target) }) {
                                    viewModel.recordContacted(person.id)
                                    wishFollowUp.markSent(this@ContactActivity, person.id)
                                }
                            }
                        },
                        onSendCard = { message, design ->
                            wishForId = null
                            scope.launch {
                                // Plain text if the picture can't be made (no space left, say).
                                val target = try {
                                    BirthdayCard.shareIntent(this@ContactActivity, person, message, design)
                                } catch (e: Exception) {
                                    ReachOut.share(message, getString(R.string.wish_share_title))
                                }
                                if (startOrExplain { startActivity(target) }) {
                                    viewModel.recordContacted(person.id)
                                    wishFollowUp.markSent(this@ContactActivity, person.id, design)
                                }
                            }
                        },
                        onDismiss = { wishForId = null }
                    )
                }

                WishFollowUpHost(wishFollowUp)

                if (showImportDisclosure) {
                    ImportContactsDisclosure(
                        onContinue = {
                            showImportDisclosure = false
                            contactsPermission.launch(Manifest.permission.READ_CONTACTS)
                        },
                        onDismiss = { showImportDisclosure = false }
                    )
                }
                if (showNotificationsRationale) {
                    NotificationsRationale(
                        onContinue = {
                            showNotificationsRationale = false
                            requestNotifications()
                        },
                        onDismiss = {
                            showNotificationsRationale = false
                            // Don't ask again after every import; the card on Upcoming stays.
                            settings.askedForNotifications = true
                        }
                    )
                }
            }
        }

        // Ads stay off until UMP has settled consent; the form shows here on first launch.
        // (A cold start that may show the app-open ad gathers it under the splash instead.)
        if (!ConsentManager.isSettled && !appOpenStarted) ConsentManager.gather(this)
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        FullScreenAds.noteInteraction()
    }

    private fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Some stripped-down phones ship without a dialler, document picker or browser. Returns
     * whether the other app opened.
     */
    private fun startOrExplain(launch: () -> Unit): Boolean =
        try {
            launch()
            true
        } catch (e: ActivityNotFoundException) {
            viewModel.reportError(getString(R.string.no_app_for_action))
            false
        }

    /** Opens the edit screen. A null id starts a new contact. */
    private fun openEdit(contactId: String?) {
        val intent = Intent(this, MyContactActivity::class.java)
        if (contactId != null) intent.putExtra(Utils.EXTRA_CONTACT_ID, contactId)
        startActivity(intent)
    }

    private companion object {
        const val BACKUP_MIME_TYPE = "application/json"

        // File managers label .json files inconsistently, so accept the usual variants.
        val RESTORE_MIME_TYPES = arrayOf("application/json", "text/*", "application/octet-stream")
    }
}
