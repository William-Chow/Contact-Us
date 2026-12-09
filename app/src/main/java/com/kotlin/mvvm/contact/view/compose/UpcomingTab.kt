package com.kotlin.mvvm.contact.view.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.android.gms.ads.nativead.NativeAd
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.ads.AdRules
import com.kotlin.mvvm.contact.model.ContactNames
import com.kotlin.mvvm.contact.model.Reminders
import com.kotlin.mvvm.contact.reach.Channel
import com.kotlin.mvvm.contact.reach.ReachOut

@Composable
fun UpcomingTab(
    items: List<Reminders.Item>,
    hasLoaded: Boolean,
    hasContacts: Boolean,
    missingBirthdays: Int,
    showNotificationsCard: Boolean,
    nativeAd: NativeAd?,
    showWidgetCard: Boolean,
    actions: HomeActions
) {
    // Before Room's first emission there is nothing to say yet.
    if (!hasLoaded) return
    if (items.isEmpty()) {
        UpcomingEmpty(hasContacts = hasContacts, missingBirthdays = missingBirthdays, actions = actions)
        return
    }
    val (now, later) = items.partition { it.daysAway <= 0 }
    // The native ad goes after the user's first few rows, never above them (AdRules); the card
    // holding that row is split around it.
    val adAfter = if (nativeAd != null) AdRules.nativeAdSlot(items.size) else null
    val adInNow = adAfter != null && adAfter <= now.size
    val adInLater = adAfter != null && !adInNow
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        if (showNotificationsCard) {
            item(key = "notifications") { NotificationsCard(onEnable = actions::onEnableNotificationsClick) }
        }
        if (now.isNotEmpty()) {
            item(key = "today") { SectionHeader(stringResource(R.string.upcoming_today)) }
            if (adInNow) {
                item(key = "today-card") { UpcomingCard(now.take(adAfter!!), actions) }
                item(key = "native-ad") { NativeAdCard(nativeAd!!) }
                if (now.size > adAfter!!) {
                    item(key = "today-card-2") {
                        UpcomingCard(now.drop(adAfter), actions, modifier = Modifier.padding(top = 20.dp))
                    }
                }
            } else {
                item(key = "today-card") { UpcomingCard(now, actions) }
            }
        }
        if (later.isNotEmpty()) {
            item(key = "later") { SectionHeader(stringResource(R.string.upcoming_coming_up)) }
            if (adInLater) {
                val split = adAfter!! - now.size
                item(key = "later-card") { UpcomingCard(later.take(split), actions) }
                item(key = "native-ad") { NativeAdCard(nativeAd!!) }
                if (later.size > split) {
                    item(key = "later-card-2") {
                        UpcomingCard(later.drop(split), actions, modifier = Modifier.padding(top = 20.dp))
                    }
                }
            } else {
                item(key = "later-card") { UpcomingCard(later, actions) }
            }
        }
        if (missingBirthdays > 0) {
            item(key = "missing") {
                MissingBirthdaysCard(count = missingBirthdays, onAdd = actions::onAddBirthdaysClick)
            }
        }
        if (showWidgetCard) {
            item(key = "widget") {
                WidgetCard(onAdd = actions::onAddWidgetClick, onDismiss = actions::onDismissWidgetCard)
            }
        }
    }
}

/** One-time offer to put the Next birthdays widget on the home screen. */
@Composable
private fun WidgetCard(onAdd: () -> Unit, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(start = 12.dp, end = 12.dp, top = 20.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = "🎂", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.widget_card_text),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onAdd) {
            Text(
                text = stringResource(R.string.widget_card_add),
                color = MaterialTheme.colorScheme.tertiary,
                fontWeight = FontWeight.Bold
            )
        }
        IconButton(onClick = onDismiss) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(R.string.cd_dismiss),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** Under the list: most imported contacts come without a birthday, and this is where to add them. */
@Composable
private fun MissingBirthdaysCard(count: Int, onAdd: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(start = 12.dp, end = 12.dp, top = 20.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_cake),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = pluralStringResource(R.plurals.upcoming_missing_birthdays, count, count),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onAdd) {
            Text(
                text = stringResource(R.string.upcoming_missing_birthdays_action),
                color = MaterialTheme.colorScheme.tertiary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun UpcomingCard(items: List<Reminders.Item>, actions: HomeActions, modifier: Modifier = Modifier) {
    GroupedCard(modifier = modifier) {
        items.forEachIndexed { index, item ->
            UpcomingRow(item, actions)
            if (index < items.lastIndex) CardDivider(startIndent = 68.dp)
        }
    }
}

@Composable
private fun UpcomingRow(item: Reminders.Item, actions: HomeActions) {
    val contact = item.contact
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { actions.onPersonClick(contact.id) }
            .heightIn(min = 64.dp)
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ContactAvatar(contact.firstName, contact.lastName, size = 40.dp)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ContactNames.displayName(contact.firstName, contact.lastName),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(
                        if (item is Reminders.BirthdayItem) R.drawable.ic_cake else R.drawable.ic_chat
                    ),
                    contentDescription = null,
                    tint = if (item.daysAway < 0) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = when (item) {
                        is Reminders.BirthdayItem -> birthdaySubtitle(item)
                        is Reminders.CatchUpItem -> stringResource(R.string.catch_up_label, catchUpSubtitle(item.daysAway))
                    },
                    color = if (item.daysAway < 0) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        val isBirthdayToday = item is Reminders.BirthdayItem && item.daysAway == 0
        if (isBirthdayToday) {
            // The one thing to do today: the wish dialog also offers WhatsApp and SMS.
            FilledTonalButton(
                onClick = { actions.onWish(contact) },
                contentPadding = PaddingValues(horizontal = 14.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_cake),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.wish_short), fontWeight = FontWeight.Bold)
            }
            if (ReachOut.isAvailable(contact, Channel.CALL)) {
                IconButton(onClick = { actions.onReach(contact, Channel.CALL) }) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = stringResource(R.string.action_call),
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        } else if (ReachOut.isAvailable(contact, Channel.WHATSAPP)) {
            IconButton(onClick = { actions.onReach(contact, Channel.WHATSAPP) }) {
                Icon(
                    painter = painterResource(R.drawable.ic_chat),
                    contentDescription = stringResource(R.string.action_whatsapp),
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = { actions.onReach(contact, Channel.CALL) }) {
                Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = stringResource(R.string.action_call),
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        if (item is Reminders.CatchUpItem && item.daysAway <= 0) {
            IconButton(onClick = { actions.onMarkContacted(contact.id) }) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = stringResource(R.string.action_mark_contacted_short),
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun NotificationsCard(onEnable: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(start = 12.dp, end = 12.dp, top = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Notifications,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.notifications_card),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onEnable) {
            Text(
                text = stringResource(R.string.notifications_turn_on),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * First thing a new user sees, so it says what the app is for and offers the one tap that makes
 * it useful: bringing in the birthdays already saved in their phone contacts.
 */
@Composable
private fun UpcomingEmpty(hasContacts: Boolean, missingBirthdays: Int, actions: HomeActions) {
    // With contacts but no dates, the useful next step is adding birthdays, not another import.
    val addBirthdaysFirst = hasContacts && missingBirthdays > 0
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(36.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_cake),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(if (hasContacts) R.string.upcoming_empty_title else R.string.welcome_title),
                color = MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(if (hasContacts) R.string.upcoming_empty_hint else R.string.welcome_hint),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            FilledTonalButton(
                onClick = if (addBirthdaysFirst) actions::onAddBirthdaysClick else actions::onImportClick,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Text(
                    stringResource(if (addBirthdaysFirst) R.string.add_birthdays_title else R.string.welcome_import)
                )
            }
            val secondary: Pair<Int, () -> Unit> = when {
                addBirthdaysFirst -> R.string.welcome_import to actions::onImportClick
                hasContacts -> R.string.upcoming_empty_open_people to { actions.onTabChange(HomeTab.PEOPLE) }
                else -> R.string.empty_contacts_cta to actions::onAddClick
            }
            TextButton(onClick = secondary.second) {
                Text(
                    text = stringResource(secondary.first),
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}
