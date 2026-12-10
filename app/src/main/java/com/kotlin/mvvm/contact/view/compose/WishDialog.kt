package com.kotlin.mvvm.contact.view.compose

import com.kotlin.mvvm.contact.analytics.Events
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.ads.AdPrefs
import com.kotlin.mvvm.contact.ads.AdRules
import com.kotlin.mvvm.contact.ads.FullScreenAds
import com.kotlin.mvvm.contact.model.Contact
import com.kotlin.mvvm.contact.model.Wishes
import com.kotlin.mvvm.contact.reach.BirthdayCard
import com.kotlin.mvvm.contact.reach.CardDesign
import com.kotlin.mvvm.contact.reach.Channel
import com.kotlin.mvvm.contact.reach.ReachOut
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A ready-made birthday message for [contact], which the user can swap for another or edit, then
 * send on WhatsApp, by SMS or with any other app, as text or on a birthday card picture.
 * [onSend] gets null as the channel for "More apps" (the share sheet). "Send as a card" first
 * shows the card designs with a preview; [onSendCard] gets the message and the design picked.
 */
@Composable
fun WishDialog(
    contact: Contact,
    onSend: (channel: Channel?, message: String) -> Unit,
    onSendCard: (message: String, design: CardDesign) -> Unit,
    onDismiss: () -> Unit
) {
    val name = Wishes.greetingName(contact)
    var index by rememberSaveable(contact.id) { mutableIntStateOf(Wishes.firstIndex(contact)) }
    val template = stringResource(Wishes.templates[index], name)
    // The user's edits survive rotation; asking for another message starts again from its template.
    var message by rememberSaveable(contact.id, index) { mutableStateOf(template) }
    var cardMode by rememberSaveable(contact.id) { mutableStateOf(false) }
    val context = LocalContext.current
    // Loaded while the user writes, for after they come back (never shown during the send).
    LaunchedEffect(Unit) { FullScreenAds.preloadInterstitial(context) }

    if (cardMode) {
        CardDialog(
            name = name,
            message = message.trim(),
            defaultDesign = CardDesign.forTemplate(index),
            onSendCard = onSendCard,
            onBack = { cardMode = false },
            onDismiss = onDismiss
        )
        return
    }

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
                        onClick = { cardMode = true },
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

/**
 * Picks the card's look with a live preview. Premium designs can be previewed while locked;
 * sending one first asks, in so many words, whether the user wants to watch an ad for them.
 */
@Composable
private fun CardDialog(
    name: String,
    message: String,
    defaultDesign: CardDesign,
    onSendCard: (message: String, design: CardDesign) -> Unit,
    onBack: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val adPrefs = remember { AdPrefs.get(context) }
    val premiumUntil by adPrefs.premiumUntil.collectAsState()
    val unlocked = AdRules.isPremiumUnlocked(System.currentTimeMillis(), premiumUntil)
    var designName by rememberSaveable { mutableStateOf(defaultDesign.name) }
    val design = CardDesign.byName(designName) ?: defaultDesign
    var askUnlock by rememberSaveable { mutableStateOf(false) }
    val locked = design.premium && !unlocked

    // Ready before the user decides, so "Watch ad" rarely has to wait.
    LaunchedEffect(unlocked) { if (!unlocked) FullScreenAds.preloadRewarded(context) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.card_pick_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                CardPreview(name = name, message = message, design = design, locked = locked)
                Spacer(modifier = Modifier.height(12.dp))
                DesignStrip(
                    name = name,
                    message = message,
                    selected = design,
                    unlocked = unlocked,
                    onSelect = { designName = it.name }
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (unlocked) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                        Icon(
                            Icons.Default.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                R.string.card_premium_until,
                                // The weekday too: 24 hours on, the time alone reads like today.
                                DateUtils.formatDateTime(
                                    context,
                                    premiumUntil,
                                    DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_WEEKDAY or DateUtils.FORMAT_SHOW_TIME
                                )
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    TextButton(onClick = { askUnlock = true }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.card_unlock_cta, CardDesign.premiumDesigns.size),
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (locked) {
                Button(onClick = { askUnlock = true }) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.card_unlock_button))
                }
            } else {
                Button(onClick = { onSendCard(message, design) }, enabled = message.isNotEmpty()) {
                    Icon(painterResource(R.drawable.ic_cake), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.card_send))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onBack) {
                Text(stringResource(R.string.back), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )

    if (askUnlock) {
        UnlockDialog(
            onUnlocked = { askUnlock = false },
            onDismiss = { askUnlock = false }
        )
    }
}

/** The opt-in step for the rewarded ad: what it unlocks and for how long, before anything plays. */
@Composable
private fun UnlockDialog(onUnlocked: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val busy by FullScreenAds.rewardedBusy.collectAsState()
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        icon = { Icon(Icons.Default.Star, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
        title = { Text(stringResource(R.string.card_unlock_title), textAlign = TextAlign.Center) },
        text = {
            Text(stringResource(R.string.card_unlock_body, CardDesign.premiumDesigns.size))
        },
        confirmButton = {
            Button(
                enabled = !busy,
                onClick = {
                    val activity = context.findActivity() ?: return@Button
                    FullScreenAds.showRewarded(activity) { outcome ->
                        val prefs = AdPrefs.get(activity)
                        val message = when (outcome) {
                            FullScreenAds.RewardOutcome.EARNED -> {
                                prefs.setPremiumUntil(AdRules.premiumUnlockedUntil(System.currentTimeMillis()))
                                Events.log(activity, Events.PREMIUM_UNLOCKED, Events.P_VIA to "rewarded_ad")
                                R.string.card_unlocked
                            }
                            // Not the user's fault: they asked for the ad and none came.
                            FullScreenAds.RewardOutcome.UNAVAILABLE -> {
                                prefs.setPremiumUntil(AdRules.premiumUnlockedUntil(System.currentTimeMillis()))
                                Events.log(activity, Events.PREMIUM_UNLOCKED, Events.P_VIA to "no_ad")
                                R.string.card_unlocked_no_ad
                            }
                            FullScreenAds.RewardOutcome.CLOSED_EARLY -> R.string.card_unlock_closed
                        }
                        Toast.makeText(activity, message, Toast.LENGTH_LONG).show()
                        if (outcome == FullScreenAds.RewardOutcome.CLOSED_EARLY) onDismiss() else onUnlocked()
                    }
                }
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.card_unlock_loading))
                } else {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.card_unlock_watch))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text(stringResource(R.string.not_now), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@Composable
private fun CardPreview(name: String, message: String, design: CardDesign, locked: Boolean) {
    val title = stringResource(R.string.card_title)
    val footer = stringResource(R.string.card_footer)
    val preview by produceState<ImageBitmap?>(null, name, message, design) {
        value = withContext(Dispatchers.Default) {
            BirthdayCard.render(name, title, message, footer, design, scale = 0.5f).asImageBitmap()
        }
    }
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.82f)
                .aspectRatio(0.8f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            preview?.let {
                Image(
                    bitmap = it,
                    contentDescription = stringResource(R.string.card_preview_cd, stringResource(design.label)),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(0.8f)
                )
            }
            if (design.premium) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.tertiary)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Icon(
                        if (locked) Icons.Default.Lock else Icons.Default.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.card_premium_label),
                        color = MaterialTheme.colorScheme.surface,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/** Small renders of every design with this very message, free ones first. */
@Composable
private fun DesignStrip(
    name: String,
    message: String,
    selected: CardDesign,
    unlocked: Boolean,
    onSelect: (CardDesign) -> Unit
) {
    val title = stringResource(R.string.card_title)
    val footer = stringResource(R.string.card_footer)
    val thumbnails by produceState<Map<CardDesign, ImageBitmap>>(emptyMap(), name, message) {
        value = withContext(Dispatchers.Default) {
            CardDesign.entries.associateWith {
                BirthdayCard.render(name, title, message, footer, it, scale = 0.16f).asImageBitmap()
            }
        }
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(CardDesign.entries, key = { it.name }) { design ->
            val isSelected = design == selected
            val label = stringResource(design.label)
            val description = if (design.premium && !unlocked) stringResource(R.string.card_locked_cd, label) else label
            Box(
                modifier = Modifier
                    .width(54.dp)
                    .aspectRatio(0.8f)
                    .clip(RoundedCornerShape(8.dp))
                    .border(
                        width = if (isSelected) 3.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onSelect(design) }
                    .semantics {
                        contentDescription = description
                        this.selected = isSelected
                    }
            ) {
                thumbnails[design]?.let {
                    Image(bitmap = it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                }
                if (design.premium) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (unlocked) Icons.Default.Star else Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }
        }
    }
}

fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
