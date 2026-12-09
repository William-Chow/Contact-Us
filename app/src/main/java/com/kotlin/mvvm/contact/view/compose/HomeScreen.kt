package com.kotlin.mvvm.contact.view.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.ads.nativead.NativeAd
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.model.Circle
import com.kotlin.mvvm.contact.model.Contact
import com.kotlin.mvvm.contact.model.Reminders
import com.kotlin.mvvm.contact.reach.Channel
import java.time.LocalDate
import java.time.ZoneId

enum class HomeTab { UPCOMING, PEOPLE, CHAT }

/** Everything the home screen can ask its activity to do. */
interface HomeActions {
    fun onTabChange(tab: HomeTab)
    fun onQueryChange(query: String)
    fun onCircleChange(circle: Circle?)
    fun onAddClick()
    fun onPersonClick(id: String)
    fun onImportClick()
    fun onExportClick()
    fun onRestoreClick()
    fun onSettingsClick()
    fun onPrivacyPolicyClick()
    fun onPrivacyOptionsClick()
    fun onEnableNotificationsClick()
    fun onReach(contact: Contact, channel: Channel)
    fun onMarkContacted(id: String)
    fun onOpenWhatsApp(digits: String, message: String, saveAsName: String?, displayNumber: String)
    fun onKeep(id: String)
    fun onWish(contact: Contact)
    fun onAddBirthdaysClick()
    fun onAddWidgetClick()
    fun onDismissWidgetCard()
}

@Composable
fun HomeScreen(
    tab: HomeTab,
    contacts: List<Contact>?,
    today: LocalDate,
    zone: ZoneId,
    query: String,
    circle: Circle?,
    isBusy: Boolean,
    showNotificationsCard: Boolean,
    showPrivacyOptions: Boolean,
    defaultCountryIso: String,
    temporaryDays: Int,
    nativeAd: NativeAd?,
    showWidgetCard: Boolean,
    canAddWidget: Boolean,
    snackbarHostState: SnackbarHostState,
    actions: HomeActions
) {
    val all = contacts.orEmpty()
    // Temporary contacts belong to Chat without saving; People and Upcoming show the user's own.
    val kept = remember(all) { all.filter { it.expiresAt == null } }
    val temporary = remember(all) { all.filter { it.expiresAt != null }.sortedByDescending { it.expiresAt } }
    val upcoming = remember(kept, today, zone) { Reminders.upcoming(kept, today, zone) }
    val missingBirthdays = remember(kept) { kept.count { it.birthday == null } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            HomeHeader(
                tab = tab,
                peopleCount = kept.size,
                hasContacts = kept.isNotEmpty(),
                showPrivacyOptions = showPrivacyOptions,
                canAddWidget = canAddWidget,
                actions = actions
            )
        },
        floatingActionButton = {
            if (tab == HomeTab.PEOPLE) {
                ExtendedFloatingActionButton(
                    onClick = actions::onAddClick,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.new_contact_fab)) }
                )
            }
        },
        bottomBar = {
            Column {
                // No banner over an empty app: an ad on a screen with none of the user's content
                // is exactly what AdMob reviewers flag, and a new install starts with no contacts.
                if (kept.isNotEmpty()) AdBanner(modifier = Modifier.fillMaxWidth())
                HomeNavigationBar(tab = tab, onTabChange = actions::onTabChange)
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (tab) {
                HomeTab.UPCOMING -> UpcomingTab(
                    items = upcoming,
                    hasLoaded = contacts != null,
                    hasContacts = kept.isNotEmpty(),
                    missingBirthdays = missingBirthdays,
                    showNotificationsCard = showNotificationsCard,
                    nativeAd = nativeAd,
                    showWidgetCard = showWidgetCard,
                    actions = actions
                )
                HomeTab.PEOPLE -> PeopleTab(
                    contacts = kept,
                    hasLoaded = contacts != null,
                    query = query,
                    circle = circle,
                    today = today,
                    zone = zone,
                    actions = actions
                )
                HomeTab.CHAT -> ChatTab(
                    temporary = temporary,
                    today = today,
                    zone = zone,
                    defaultCountryIso = defaultCountryIso,
                    temporaryDays = temporaryDays,
                    actions = actions
                )
            }

            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun HomeHeader(
    tab: HomeTab,
    peopleCount: Int,
    hasContacts: Boolean,
    showPrivacyOptions: Boolean,
    canAddWidget: Boolean,
    actions: HomeActions
) {
    var menuOpen by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        when (tab) {
                            HomeTab.UPCOMING -> R.string.tab_upcoming
                            HomeTab.PEOPLE -> R.string.tab_people
                            HomeTab.CHAT -> R.string.chat_title
                        }
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                if (tab == HomeTab.PEOPLE && peopleCount > 0) {
                    Text(
                        text = pluralStringResource(R.plurals.contacts_count, peopleCount, peopleCount)
                            .uppercase(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 0.8.sp
                    )
                }
            }
            // Only shown where UMP reports the user must be able to revisit their consent choice.
            if (showPrivacyOptions) {
                HeaderIcon(Icons.Default.Settings, stringResource(R.string.cd_privacy_options), actions::onPrivacyOptionsClick)
            }
            Box {
                HeaderIcon(Icons.Default.MoreVert, stringResource(R.string.cd_more_options)) { menuOpen = true }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    MenuItem(R.string.menu_import_phone) { menuOpen = false; actions.onImportClick() }
                    MenuItem(R.string.add_birthdays_title, enabled = hasContacts) { menuOpen = false; actions.onAddBirthdaysClick() }
                    MenuItem(R.string.menu_export_backup, enabled = hasContacts) { menuOpen = false; actions.onExportClick() }
                    MenuItem(R.string.menu_restore_backup) { menuOpen = false; actions.onRestoreClick() }
                    HorizontalDivider()
                    if (canAddWidget) {
                        MenuItem(R.string.menu_add_widget) { menuOpen = false; actions.onAddWidgetClick() }
                    }
                    MenuItem(R.string.menu_reminder_settings) { menuOpen = false; actions.onSettingsClick() }
                    // Play's user-data policy wants the privacy policy reachable inside the app,
                    // not only from the store listing.
                    MenuItem(R.string.menu_privacy_policy) { menuOpen = false; actions.onPrivacyPolicyClick() }
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun MenuItem(label: Int, enabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(stringResource(label)) }, enabled = enabled, onClick = onClick)
}

@Composable
private fun HeaderIcon(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun HomeNavigationBar(tab: HomeTab, onTabChange: (HomeTab) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        NavItem(tab, HomeTab.UPCOMING, painterResource(R.drawable.ic_cake), R.string.tab_upcoming, onTabChange)
        NavItem(tab, HomeTab.PEOPLE, painterResource(R.drawable.ic_people), R.string.tab_people, onTabChange)
        NavItem(tab, HomeTab.CHAT, painterResource(R.drawable.ic_chat), R.string.tab_chat, onTabChange)
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.NavItem(
    current: HomeTab,
    tab: HomeTab,
    icon: Painter,
    label: Int,
    onTabChange: (HomeTab) -> Unit
) {
    NavigationBarItem(
        selected = current == tab,
        onClick = { onTabChange(tab) },
        icon = { Icon(painter = icon, contentDescription = null, modifier = Modifier.size(22.dp)) },
        label = { Text(stringResource(label)) },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedTextColor = MaterialTheme.colorScheme.onSurface,
            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    )
}
