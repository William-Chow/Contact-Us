package com.kotlin.mvvm.contact.view.compose

import android.content.Context
import com.kotlin.mvvm.contact.analytics.Events
import com.kotlin.mvvm.contact.reach.CardDesign
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.ads.FullScreenAds
import com.kotlin.mvvm.contact.data.ContactRepository
import com.kotlin.mvvm.contact.model.ContactNames
import com.kotlin.mvvm.contact.model.Reminders
import com.kotlin.mvvm.contact.model.Wishes
import com.kotlin.mvvm.contact.rating.RatingPrompt
import java.time.LocalDate

/**
 * Remembers that a wish just went out to another app, so that when the user comes back the
 * screen can close the loop: a short "sent" card with who is next. The interstitial, if any, comes
 * after the user closes that card, between two of the app's own screens.
 */
@Stable
class WishFollowUp internal constructor(
    private val sentAt: MutableState<Long>,
    private val sentTo: MutableState<String?>,
    internal val showFor: MutableState<String?>
) {
    /**
     * Call once the WhatsApp, SMS or share screen for [contactId]'s wish has opened. [design] is
     * the card picture's design, or null for a text wish.
     */
    fun markSent(context: Context, contactId: String, design: CardDesign? = null) {
        if (design == null) {
            Events.log(context, Events.WISH_SENT, Events.P_METHOD to "text")
        } else {
            Events.log(context, Events.WISH_SENT, Events.P_METHOD to "card", Events.P_DESIGN to design.name.lowercase())
        }
        RatingPrompt.recordWishSent(context)
        sentAt.value = System.currentTimeMillis()
        sentTo.value = contactId
    }

    /** On return: show the card only if the user really spent a moment in the other app. */
    internal fun onResume() {
        val at = sentAt.value
        if (at <= 0L) return
        if (System.currentTimeMillis() - at >= AWAY_MS) showFor.value = sentTo.value
        sentAt.value = 0L
    }

    private companion object {
        /** Backing straight out of the share sheet takes less than this; sending takes longer. */
        const val AWAY_MS = 3_000L
    }
}

@Composable
fun rememberWishFollowUp(): WishFollowUp {
    val sentAt = rememberSaveable { mutableLongStateOf(0L) }
    val sentTo = rememberSaveable { mutableStateOf<String?>(null) }
    val showFor = rememberSaveable { mutableStateOf<String?>(null) }
    return WishFollowUp(sentAt, sentTo, showFor)
}

/**
 * Put once on each screen that can send a wish. The activity also passes its onUserInteraction to
 * [FullScreenAds.noteInteraction], which calls off the interstitial when the user carries on.
 */
@Composable
fun WishFollowUpHost(state: WishFollowUp) {
    val context = LocalContext.current
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { state.onResume() }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { FullScreenAds.cancelPendingInterstitial() }
    val contactId = state.showFor.value ?: return

    LaunchedEffect(contactId) { FullScreenAds.preloadInterstitial(context) }
    val contacts by produceState<List<com.kotlin.mvvm.contact.model.Contact>?>(null, contactId) {
        value = try {
            ContactRepository(context).getAll()
        } catch (e: Exception) {
            emptyList()
        }
    }
    val all = contacts ?: return
    val person = all.firstOrNull { it.id == contactId }
    val next = Reminders.nextBirthdays(all.filter { it.id != contactId }, LocalDate.now(), 3)
    WishSentDialog(
        name = person?.let { Wishes.greetingName(it) }.orEmpty(),
        next = next,
        // Back or a tap outside just closes the card; only the Done button leads on to the ad.
        onDismiss = {
            state.showFor.value = null
            Events.log(context, Events.SENT_CARD_CLOSED, Events.P_VIA to "dismiss")
        },
        onDone = {
            state.showFor.value = null
            Events.log(context, Events.SENT_CARD_CLOSED, Events.P_VIA to "done")
            // The rating window, when it is due, takes this moment instead of the interstitial.
            context.findActivity()?.let { if (!RatingPrompt.askIfDue(it)) FullScreenAds.showInterstitialSoon(it) }
        }
    )
}

@Composable
private fun WishSentDialog(
    name: String,
    next: List<Reminders.BirthdayItem>,
    onDismiss: () -> Unit,
    onDone: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Text("🎉", fontSize = 34.sp) },
        title = {
            Text(
                text = if (name.isBlank()) stringResource(R.string.wish_sent_title_no_name)
                else stringResource(R.string.wish_sent_title, name),
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.wish_sent_next).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (next.isEmpty()) {
                    Text(
                        text = stringResource(R.string.wish_sent_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                next.forEach { item ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp)
                    ) {
                        ContactAvatar(item.contact.firstName, item.contact.lastName, size = 32.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ContactNames.displayName(item.contact.firstName, item.contact.lastName),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = birthdaySubtitle(item),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDone) { Text(stringResource(R.string.done)) }
        }
    )
}
