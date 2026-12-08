package com.kotlin.mvvm.contact.reach

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import com.kotlin.mvvm.contact.model.Contact

/** The ways to get in touch with someone. Each hands over to another app, so none needs a permission. */
enum class Channel { CALL, MESSAGE, WHATSAPP, EMAIL }

object ReachOut {

    /** Whether [channel] can be offered for [contact] at all (it has a number or an email). */
    fun isAvailable(contact: Contact, channel: Channel): Boolean = when (channel) {
        Channel.CALL, Channel.MESSAGE, Channel.WHATSAPP -> !contact.phone.isNullOrBlank()
        Channel.EMAIL -> !contact.email.isNullOrBlank()
    }

    /**
     * The intent that opens the dialler, messages, WhatsApp or mail for [contact], or null when
     * the contact has no number or email for it, or (WhatsApp) the number has no country code
     * and isn't a local one.
     */
    fun intent(context: Context, contact: Contact, channel: Channel): Intent? {
        if (!isAvailable(contact, channel)) return null
        val phone = contact.phone.orEmpty().trim()
        return when (channel) {
            Channel.CALL -> Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null))
            Channel.MESSAGE -> Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", phone, null))
            Channel.EMAIL -> Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", contact.email!!.trim(), null))
            Channel.WHATSAPP -> PhoneNumbers.internationalDigits(phone, PhoneNumbers.defaultCountryIso(context))
                ?.let { whatsApp(it, null) }
        }
    }

    /**
     * Opens a chat with [message] already typed in: WhatsApp or SMS. The user still presses send
     * there. Null when the contact has no number, or (WhatsApp) no country code for it.
     */
    fun withMessage(context: Context, contact: Contact, channel: Channel, message: String): Intent? {
        if (!isAvailable(contact, channel)) return null
        val phone = contact.phone.orEmpty().trim()
        return when (channel) {
            Channel.WHATSAPP -> PhoneNumbers.internationalDigits(phone, PhoneNumbers.defaultCountryIso(context))
                ?.let { whatsApp(it, message) }
            Channel.MESSAGE -> Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", phone, null))
                .putExtra("sms_body", message)
            Channel.EMAIL -> Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", contact.email!!.trim(), null))
                .putExtra(Intent.EXTRA_TEXT, message)
            Channel.CALL -> null
        }
    }

    /** The share sheet with [message], for every other app (Telegram, Messenger, Instagram…). */
    fun share(message: String, chooserTitle: String): Intent =
        Intent.createChooser(
            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message),
            chooserTitle
        )

    /**
     * Where a wish goes when there is no time to ask (the notification's button): WhatsApp, then
     * SMS, then the share sheet, which always works.
     */
    fun bestWish(context: Context, contact: Contact, message: String, chooserTitle: String): Intent =
        withMessage(context, contact, Channel.WHATSAPP, message)
            ?: withMessage(context, contact, Channel.MESSAGE, message)
            ?: share(message, chooserTitle)

    /**
     * A wa.me link: it opens the chat in WhatsApp (or WhatsApp Business) when installed, and
     * WhatsApp's web page otherwise. The number doesn't have to be saved anywhere.
     */
    fun whatsApp(internationalDigits: String, message: String?): Intent {
        val text = message?.trim().orEmpty()
        val uri = buildString {
            append("https://wa.me/").append(internationalDigits)
            if (text.isNotEmpty()) append("?text=").append(Uri.encode(text))
        }
        return Intent(Intent.ACTION_VIEW, uri.toUri())
    }
}
