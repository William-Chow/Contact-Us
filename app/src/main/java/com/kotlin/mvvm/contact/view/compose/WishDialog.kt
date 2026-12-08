package com.kotlin.mvvm.contact.view.compose

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.model.Contact
import com.kotlin.mvvm.contact.model.Wishes
import com.kotlin.mvvm.contact.reach.Channel
import com.kotlin.mvvm.contact.reach.ReachOut

/**
 * A ready-made birthday message for [contact], which the user can swap for another or edit, then
 * send on WhatsApp, by SMS or with any other app, as text or on a birthday card picture.
 * [onSend] gets null as the channel for "More apps" (the share sheet); [onSendCard] gets the
 * message and which template it came from, which picks the card's colours.
 */
@Composable
fun WishDialog(
    contact: Contact,
    onSend: (channel: Channel?, message: String) -> Unit,
    onSendCard: (message: String, style: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val name = Wishes.greetingName(contact)
    var index by rememberSaveable(contact.id) { mutableIntStateOf(Wishes.firstIndex(contact)) }
    val template = stringResource(Wishes.templates[index], name)
    // The user's edits survive rotation; asking for another message starts again from its template.
    var message by rememberSaveable(contact.id, index) { mutableStateOf(template) }
    val canMessage = ReachOut.isAvailable(contact, Channel.MESSAGE)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.wish_title, name)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = { index = Wishes.next(index) }) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.wish_another), color = MaterialTheme.colorScheme.tertiary)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val text = message.trim()
                    val outlined = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.tertiary)
                    val outline = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f))
                    // Half-width buttons: less side padding, so "Outros apps" and the like fit.
                    val halfPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    if (canMessage) {
                        Button(
                            onClick = { onSend(Channel.WHATSAPP, text) },
                            enabled = text.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(painterResource(R.drawable.ic_chat), contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.wish_via_whatsapp))
                        }
                    }
                    FilledTonalButton(
                        onClick = { onSendCard(text, index) },
                        enabled = text.isNotEmpty(),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(painterResource(R.drawable.ic_cake), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.wish_via_card))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (canMessage) {
                            OutlinedButton(
                                onClick = { onSend(Channel.MESSAGE, text) },
                                enabled = text.isNotEmpty(),
                                colors = outlined,
                                border = outline,
                                contentPadding = halfPadding,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.wish_via_sms), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        OutlinedButton(
                            onClick = { onSend(null, text) },
                            enabled = text.isNotEmpty(),
                            colors = outlined,
                            border = outline,
                            contentPadding = halfPadding,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.wish_via_more), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
