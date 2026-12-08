package com.kotlin.mvvm.contact.view.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.model.Contact
import com.kotlin.mvvm.contact.model.ContactNames
import com.kotlin.mvvm.contact.model.Reminders
import com.kotlin.mvvm.contact.reach.Channel
import com.kotlin.mvvm.contact.reach.ReachOut
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun PersonScreen(
    contact: Contact,
    today: LocalDate,
    zone: ZoneId,
    snackbarHostState: SnackbarHostState,
    onBackClick: () -> Unit,
    onEditClick: () -> Unit,
    onReach: (Channel) -> Unit,
    onMarkContacted: () -> Unit,
    onKeepClick: () -> Unit,
    onWishClick: () -> Unit
) {
    val nextBirthday = Reminders.nextBirthday(contact, today)
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { PersonHeader(onBackClick = onBackClick, onEditClick = onEditClick) },
        bottomBar = {
            AdBanner(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            ContactAvatar(
                firstName = contact.firstName,
                lastName = contact.lastName,
                size = 88.dp,
                modifier = Modifier
                    .padding(top = 20.dp)
                    .align(Alignment.CenterHorizontally)
            )
            Text(
                text = ContactNames.displayName(contact.firstName, contact.lastName),
                color = MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
            )
            contact.circle?.let {
                Text(
                    text = stringResource(it.label),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }

            Row(
                modifier = Modifier
                    .padding(top = 16.dp)
                    .align(Alignment.CenterHorizontally),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                QuickActionButton(
                    rememberVectorPainter(Icons.Default.Call),
                    stringResource(R.string.action_call),
                    ReachOut.isAvailable(contact, Channel.CALL),
                    { onReach(Channel.CALL) }
                )
                QuickActionButton(
                    rememberVectorPainter(Icons.AutoMirrored.Filled.Send),
                    stringResource(R.string.action_message),
                    ReachOut.isAvailable(contact, Channel.MESSAGE),
                    { onReach(Channel.MESSAGE) }
                )
                QuickActionButton(
                    painterResource(R.drawable.ic_chat),
                    stringResource(R.string.action_whatsapp),
                    ReachOut.isAvailable(contact, Channel.WHATSAPP),
                    { onReach(Channel.WHATSAPP) }
                )
                QuickActionButton(
                    rememberVectorPainter(Icons.Default.Email),
                    stringResource(R.string.action_email),
                    ReachOut.isAvailable(contact, Channel.EMAIL),
                    { onReach(Channel.EMAIL) }
                )
            }

            if (nextBirthday?.daysAway == 0) {
                Button(
                    onClick = onWishClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .padding(top = 20.dp)
                        .align(Alignment.CenterHorizontally)
                ) {
                    Icon(painterResource(R.drawable.ic_cake), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.wish_send), fontWeight = FontWeight.Bold)
                }
            }

            contact.expiresAt?.let { expiresAt ->
                Spacer(modifier = Modifier.height(20.dp))
                GroupedCard {
                    InfoRow(
                        label = stringResource(R.string.temporary_contact),
                        value = expiresText(expiresAt, today, zone),
                        trailing = {
                            TextButton(onClick = onKeepClick) {
                                Text(stringResource(R.string.temporary_keep), color = MaterialTheme.colorScheme.tertiary)
                            }
                        }
                    )
                }
            }

            SectionHeader(stringResource(R.string.section_birthday))
            GroupedCard {
                val birthday = contact.birthday
                if (birthday == null) {
                    InfoRow(
                        label = stringResource(R.string.section_birthday),
                        value = stringResource(R.string.birthday_add),
                        valueColor = MaterialTheme.colorScheme.tertiary,
                        onClick = onEditClick
                    )
                } else {
                    val next = nextBirthday!!
                    InfoRow(label = stringResource(R.string.section_birthday), value = birthdayText(birthday))
                    CardDivider()
                    InfoRow(
                        label = stringResource(R.string.birthday_next),
                        value = birthdaySubtitle(next).let {
                            if (next.daysAway > 1) it else stringResource(R.string.date_and_when, shortDateText(next.date), it)
                        }
                    )
                }
            }

            SectionHeader(stringResource(R.string.section_keep_in_touch))
            GroupedCard {
                val days = contact.keepInTouchDays
                if (days == null) {
                    InfoRow(
                        label = stringResource(R.string.keep_in_touch_reminder),
                        value = stringResource(R.string.keep_in_touch_set),
                        valueColor = MaterialTheme.colorScheme.tertiary,
                        onClick = onEditClick
                    )
                } else {
                    InfoRow(label = stringResource(R.string.keep_in_touch_reminder), value = keepInTouchText(days))
                    CardDivider()
                    Reminders.nextCatchUp(contact, today, zone)?.let { due ->
                        InfoRow(
                            label = stringResource(R.string.keep_in_touch_next),
                            value = catchUpSubtitle(due.daysAway),
                            valueColor = if (due.daysAway < 0) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurface
                        )
                        CardDivider()
                    }
                }
                InfoRow(
                    label = stringResource(R.string.last_contacted),
                    value = lastContactedText(contact.lastContactedAt, today, zone),
                    trailing = {
                        TextButton(onClick = onMarkContacted) {
                            Text(
                                text = stringResource(R.string.action_mark_contacted),
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                )
            }

            SectionHeader(stringResource(R.string.section_notes))
            GroupedCard {
                val notes = contact.notes
                InfoRow(
                    label = stringResource(R.string.section_notes),
                    value = notes ?: stringResource(R.string.notes_add),
                    valueColor = if (notes == null) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.onSurface,
                    onClick = if (notes == null) onEditClick else null
                )
            }

            if (contact.phone != null || contact.email != null) {
                SectionHeader(stringResource(R.string.sub_information))
                GroupedCard {
                    contact.phone?.let { InfoRow(label = stringResource(R.string.phone), value = it) }
                    if (contact.phone != null && contact.email != null) CardDivider()
                    contact.email?.let { InfoRow(label = stringResource(R.string.email), value = it) }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PersonHeader(onBackClick: () -> Unit, onEditClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
        ) {
            TextButton(onClick = onBackClick, modifier = Modifier.align(Alignment.CenterStart)) {
                Text(
                    text = stringResource(R.string.back),
                    color = MaterialTheme.colorScheme.tertiary,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            TextButton(onClick = onEditClick, modifier = Modifier.align(Alignment.CenterEnd)) {
                Text(
                    text = stringResource(R.string.edit),
                    color = MaterialTheme.colorScheme.tertiary,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}
