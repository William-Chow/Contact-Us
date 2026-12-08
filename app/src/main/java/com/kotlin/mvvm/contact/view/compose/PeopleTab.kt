package com.kotlin.mvvm.contact.view.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.model.Circle
import com.kotlin.mvvm.contact.model.Contact
import com.kotlin.mvvm.contact.model.ContactNames
import com.kotlin.mvvm.contact.model.Reminders
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun PeopleTab(
    contacts: List<Contact>,
    hasLoaded: Boolean,
    query: String,
    circle: Circle?,
    today: LocalDate,
    zone: ZoneId,
    actions: HomeActions
) {
    val filtered = remember(contacts, query, circle) {
        val q = query.trim()
        contacts.filter { contact ->
            (circle == null || contact.circle == circle) && (
                q.isEmpty() ||
                    ContactNames.displayName(contact.firstName, contact.lastName).contains(q, ignoreCase = true) ||
                    "${contact.firstName} ${contact.lastName}".contains(q, ignoreCase = true) ||
                    contact.phone?.contains(q) == true ||
                    contact.email?.contains(q, ignoreCase = true) == true ||
                    contact.notes?.contains(q, ignoreCase = true) == true
                )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (contacts.isNotEmpty()) {
            SearchField(
                query = query,
                onQueryChange = actions::onQueryChange,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp)
            )
            CircleFilter(selected = circle, onSelect = actions::onCircleChange)
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                filtered.isNotEmpty() -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 88.dp)
                ) {
                    itemsIndexed(filtered, key = { _, c -> c.id }) { index, contact ->
                        PersonRow(contact, today, zone, onClick = { actions.onPersonClick(contact.id) })
                        if (index < filtered.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 68.dp),
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                    }
                }

                // Before Room's first emission there is nothing to say yet: showing "No contacts"
                // would flash on every launch for users who have some.
                !hasLoaded -> Unit

                contacts.isEmpty() -> EmptyContacts(
                    onAddClick = actions::onAddClick,
                    onImportClick = actions::onImportClick,
                    modifier = Modifier.align(Alignment.Center)
                )

                else -> Text(
                    text = stringResource(R.string.no_results),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    }
}

@Composable
private fun CircleFilter(selected: Circle?, onSelect: (Circle?) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CircleChip(stringResource(R.string.circle_all), selected == null) { onSelect(null) }
        Circle.entries.forEach { circle ->
            CircleChip(stringResource(circle.label), selected == circle) {
                onSelect(if (selected == circle) null else circle)
            }
        }
    }
}

@Composable
fun CircleChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    )
}

@Composable
private fun PersonRow(contact: Contact, today: LocalDate, zone: ZoneId, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ContactAvatar(firstName = contact.firstName, lastName = contact.lastName, size = 40.dp)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ContactNames.displayName(contact.firstName, contact.lastName),
                color = MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            personSubtitle(contact, today, zone)?.let { (text, urgent) ->
                Text(
                    text = text,
                    color = if (urgent) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * The most useful line under a name: a birthday or catch-up coming soon (highlighted), otherwise
 * their group or number.
 */
@Composable
private fun personSubtitle(contact: Contact, today: LocalDate, zone: ZoneId): Pair<String, Boolean>? {
    val birthday = Reminders.nextBirthday(contact, today)
    if (birthday != null && birthday.daysAway <= Reminders.BIRTHDAY_HORIZON_DAYS) {
        return "🎂 " + birthdaySubtitle(birthday) to true
    }
    val catchUp = Reminders.nextCatchUp(contact, today, zone)
    if (catchUp != null && catchUp.daysAway <= 0) {
        return stringResource(R.string.catch_up_label, catchUpSubtitle(catchUp.daysAway)) to true
    }
    contact.circle?.let { return stringResource(it.label) to false }
    return contact.phone?.let { it to false }
}

@Composable
internal fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            // 48dp: the pre-launch report flagged the 40dp field as too small a touch target.
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = stringResource(R.string.search_contacts),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.tertiary),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun EmptyContacts(
    onAddClick: () -> Unit,
    onImportClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.empty_contacts),
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.empty_contacts_hint),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        FilledTonalButton(
            onClick = onAddClick,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
        ) {
            Text(stringResource(R.string.empty_contacts_cta))
        }
        TextButton(onClick = onImportClick) {
            Text(
                text = stringResource(R.string.empty_contacts_import),
                color = MaterialTheme.colorScheme.tertiary
            )
        }
    }
}

/**
 * Shown before the READ_CONTACTS permission prompt: what is read, and where it can end up.
 * Play's user-data policy expects this disclosure ahead of the system dialog.
 */
@Composable
fun ImportContactsDisclosure(onContinue: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.import_disclosure_title)) },
        text = { Text(stringResource(R.string.import_disclosure_body)) },
        confirmButton = {
            TextButton(onClick = onContinue) {
                Text(
                    text = stringResource(R.string.import_disclosure_continue),
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.not_now),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}

/** Shown before Android's notification prompt, so the user knows why the app asks. */
@Composable
fun NotificationsRationale(onContinue: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notifications_rationale_title)) },
        text = { Text(stringResource(R.string.notifications_rationale_body)) },
        confirmButton = {
            TextButton(onClick = onContinue) {
                Text(
                    text = stringResource(R.string.notifications_turn_on),
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.not_now),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}
