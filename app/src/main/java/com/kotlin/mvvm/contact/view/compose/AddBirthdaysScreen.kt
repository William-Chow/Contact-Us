package com.kotlin.mvvm.contact.view.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.model.Birthday
import com.kotlin.mvvm.contact.model.Contact
import com.kotlin.mvvm.contact.model.ContactNames

/**
 * Everyone without a birthday, one tap each to add it. Most phones store few or no birthdays, so
 * after an import the Upcoming screen is often empty; filling them in one by one through the
 * editor took four screens per person.
 *
 * People given a birthday here stay on the list until the screen closes, showing the date, so
 * the user sees it took and can correct a slip.
 */
@Composable
fun AddBirthdaysScreen(
    contacts: List<Contact>?,
    snackbarHostState: SnackbarHostState,
    onBackClick: () -> Unit,
    onSetBirthday: (Contact, Birthday?) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var addedHere by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }

    val kept = remember(contacts) { contacts.orEmpty().filter { it.expiresAt == null } }
    val missing = kept.count { it.birthday == null }
    val rows = remember(kept, addedHere, query) {
        val needle = query.trim().lowercase()
        kept.filter { it.birthday == null || it.id in addedHere }
            .filter { contact ->
                needle.isEmpty() ||
                    ContactNames.displayName(contact.firstName, contact.lastName).lowercase().contains(needle) ||
                    contact.phone.orEmpty().contains(needle)
            }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            AddBirthdaysHeader(
                missing = missing,
                showCount = contacts != null && kept.isNotEmpty(),
                onBackClick = onBackClick
            )
        },
        bottomBar = {
            // Only once there is a list: never an ad on an empty screen.
            if (rows.isNotEmpty()) {
                AdBanner(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                contacts == null -> Unit
                kept.isEmpty() -> CenteredMessage(stringResource(R.string.add_birthdays_no_contacts))
                missing == 0 && addedHere.isEmpty() -> CenteredMessage(stringResource(R.string.add_birthdays_all_done))
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    item(key = "search") {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Text(
                                text = stringResource(R.string.add_birthdays_hint),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(modifier = Modifier.size(12.dp))
                            SearchField(query = query, onQueryChange = { query = it })
                        }
                    }
                    if (rows.isEmpty()) {
                        item(key = "no-results") {
                            Text(
                                text = stringResource(R.string.no_results),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp)
                            )
                        }
                    }
                    items(rows, key = { it.id }) { contact ->
                        BirthdayRow(contact = contact, onClick = { editingId = contact.id })
                        CardDivider(startIndent = 68.dp)
                    }
                }
            }
        }
    }

    val editing = editingId?.let { id -> kept.firstOrNull { it.id == id } }
    if (editing != null) {
        BirthdayDialog(
            initial = editing.birthday,
            onConfirm = { birthday ->
                editingId = null
                if (editing.id !in addedHere) addedHere = addedHere + editing.id
                onSetBirthday(editing, birthday)
            },
            onDismiss = { editingId = null }
        )
    }
}

@Composable
private fun AddBirthdaysHeader(missing: Int, showCount: Boolean, onBackClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBackClick) {
                Text(
                    text = stringResource(R.string.back),
                    color = MaterialTheme.colorScheme.tertiary,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)) {
            Text(
                text = stringResource(R.string.add_birthdays_title),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            if (showCount) {
                Text(
                    text = pluralStringResource(R.plurals.add_birthdays_count, missing, missing),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun BirthdayRow(contact: Contact, onClick: () -> Unit) {
    val birthday = contact.birthday
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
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
            val subtitle = birthday?.let { "🎂 " + birthdayText(it) } ?: contact.phone
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    color = if (birthday != null) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (birthday != null) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .size(22.dp)
            )
        } else {
            TextButton(onClick = onClick) {
                Text(
                    text = stringResource(R.string.add_birthdays_add),
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun CenteredMessage(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        )
    }
}
