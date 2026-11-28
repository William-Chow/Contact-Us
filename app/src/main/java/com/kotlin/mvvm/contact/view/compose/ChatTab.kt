package com.kotlin.mvvm.contact.view.compose

import android.content.ClipboardManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.model.Contact
import com.kotlin.mvvm.contact.model.ContactNames
import com.kotlin.mvvm.contact.reach.Channel
import com.kotlin.mvvm.contact.reach.PhoneNumbers
import java.time.LocalDate
import java.time.ZoneId

/**
 * Message a number on WhatsApp without adding it to the phone's contacts: the delivery driver,
 * a seller, a one-off booking. Optionally kept here as a temporary contact that deletes itself.
 */
@Composable
fun ChatTab(
    temporary: List<Contact>,
    today: LocalDate,
    zone: ZoneId,
    defaultCountryIso: String,
    temporaryDays: Int,
    actions: HomeActions
) {
    val context = LocalContext.current
    var number by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var save by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    val digits = remember(number, defaultCountryIso) { PhoneNumbers.internationalDigits(number, defaultCountryIso) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = stringResource(R.string.chat_intro),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)
        )

        SectionHeader(stringResource(R.string.chat_number))
        GroupedCard {
            Row(
                modifier = Modifier.padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlainField(
                    value = number,
                    onValueChange = { number = it },
                    placeholder = stringResource(R.string.chat_number_hint),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        val clip = context.getSystemService(ClipboardManager::class.java)?.primaryClip
                        val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)
                        if (!text.isNullOrBlank()) number = text.toString().trim()
                    }
                ) {
                    Text(stringResource(R.string.chat_paste), color = MaterialTheme.colorScheme.tertiary)
                }
            }
        }
        Text(
            text = when {
                number.isBlank() -> if (defaultCountryIso.isEmpty()) stringResource(R.string.chat_hint_country_code)
                else stringResource(R.string.chat_hint_local, PhoneNumbers.countryName(defaultCountryIso))
                digits == null -> stringResource(R.string.chat_number_invalid)
                else -> stringResource(R.string.chat_will_open, PhoneNumbers.display(digits, defaultCountryIso))
            },
            color = if (number.isNotBlank() && digits == null) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 6.dp)
        )

        SectionHeader(stringResource(R.string.chat_message))
        GroupedCard {
            PlainField(
                value = message,
                onValueChange = { message = it },
                placeholder = stringResource(R.string.chat_message_hint),
                singleLine = false,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .heightIn(min = 72.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        GroupedCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { save = !save }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.chat_save_temporary),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = pluralStringResource(R.plurals.chat_save_temporary_hint, temporaryDays, temporaryDays),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(
                    checked = save,
                    onCheckedChange = { save = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                )
            }
            if (save) {
                CardDivider()
                PlainField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = stringResource(R.string.chat_name_hint),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        Button(
            onClick = {
                val target = digits ?: return@Button
                actions.onOpenWhatsApp(
                    digits = target,
                    message = message,
                    saveAsName = if (save) name else null,
                    displayNumber = PhoneNumbers.display(target, defaultCountryIso)
                )
                // Ready for the next number; the message is usually per person too.
                number = ""
                message = ""
                name = ""
                save = false
            },
            enabled = digits != null,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 16.dp)
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Icon(painterResource(R.drawable.ic_chat), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.chat_open_whatsapp), fontWeight = FontWeight.Bold)
        }

        if (temporary.isNotEmpty()) {
            SectionHeader(stringResource(R.string.chat_temporary_contacts))
            GroupedCard {
                temporary.forEachIndexed { index, contact ->
                    TemporaryRow(contact, today, zone, actions)
                    if (index < temporary.lastIndex) CardDivider()
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun TemporaryRow(contact: Contact, today: LocalDate, zone: ZoneId, actions: HomeActions) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { actions.onPersonClick(contact.id) }
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ContactNames.displayName(contact.firstName, contact.lastName),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = listOfNotNull(
                    contact.phone?.takeIf { it != contact.firstName },
                    contact.expiresAt?.let { expiresText(it, today, zone) }
                ).joinToString(" · "),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = { actions.onReach(contact, Channel.WHATSAPP) }) {
            Icon(
                painter = painterResource(R.drawable.ic_chat),
                contentDescription = stringResource(R.string.action_whatsapp),
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(20.dp)
            )
        }
        TextButton(onClick = { actions.onKeep(contact.id) }) {
            Text(stringResource(R.string.temporary_keep), color = MaterialTheme.colorScheme.tertiary)
        }
    }
}

@Composable
private fun PlainField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardOptions: KeyboardOptions,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true
) {
    Box(modifier = modifier.padding(vertical = 14.dp)) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = keyboardOptions,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
