package com.kotlin.mvvm.contact.widget

import com.kotlin.mvvm.contact.analytics.Events
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.data.ContactRepository
import com.kotlin.mvvm.contact.model.ContactNames
import com.kotlin.mvvm.contact.model.Reminders
import com.kotlin.mvvm.contact.view.main.ContactActivity
import com.kotlin.mvvm.contact.view.main.PersonActivity
import java.time.LocalDate
import java.time.ZoneId

/**
 * Home screen widget: the next birthdays with a countdown, birthdays only and however far off, so
 * it is never empty for long. On the day, a tap opens that person with a wish ready to send.
 */
class NextBirthdaysWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val today = LocalDate.now(ZoneId.systemDefault())
        val items = Reminders.nextBirthdays(ContactRepository(context).getAll(), today, MAX_ITEMS)
        provideContent {
            GlanceTheme { NextBirthdaysContent(items) }
        }
    }

    companion object {
        private const val MAX_ITEMS = 6

        /** Redraws every placed widget; does nothing when none is on the home screen. */
        suspend fun refresh(context: Context) {
            try {
                NextBirthdaysWidget().updateAll(context)
            } catch (e: Exception) {
                // A widget that can't redraw now catches up on its next update; never fail the caller.
            }
        }
    }
}

class NextBirthdaysWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextBirthdaysWidget()

    /** The first widget of this kind went on the home screen. */
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        Events.log(context, Events.WIDGET_ADDED, Events.P_WIDGET to "next_birthdays")
    }
}

@Composable
private fun NextBirthdaysContent(items: List<Reminders.BirthdayItem>) {
    val context = LocalContext.current
    val openApp = actionStartActivity(Intent(context, ContactActivity::class.java))
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(20.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = "🎂 " + context.getString(R.string.widget_next_name),
            maxLines = 1,
            style = TextStyle(
                color = GlanceTheme.colors.primary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            ),
            modifier = GlanceModifier.fillMaxWidth().clickable(openApp)
        )
        Spacer(GlanceModifier.height(6.dp))
        if (items.isEmpty()) {
            Text(
                text = context.getString(R.string.widget_next_empty),
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp),
                modifier = GlanceModifier.fillMaxWidth().clickable(openApp)
            )
        } else {
            LazyColumn {
                items(items, itemId = { it.contact.id.hashCode().toLong() }) { item ->
                    BirthdayRow(context, item, first = item === items.first())
                }
            }
        }
    }
}

@Composable
private fun BirthdayRow(context: Context, item: Reminders.BirthdayItem, first: Boolean) {
    val name = ContactNames.displayName(item.contact.firstName, item.contact.lastName)
    val isToday = item.daysAway == 0
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(vertical = if (first) 6.dp else 4.dp)
            .clickable(actionStartActivity(PersonActivity.intent(context, item.contact.id, openWish = isToday))),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = name,
            maxLines = 1,
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontWeight = if (first) FontWeight.Bold else FontWeight.Medium,
                fontSize = if (first) 16.sp else 14.sp
            ),
            modifier = GlanceModifier.defaultWeight()
        )
        Spacer(GlanceModifier.width(8.dp))
        Text(
            text = countdown(context, item.daysAway),
            maxLines = 1,
            style = TextStyle(
                color = if (isToday || first) GlanceTheme.colors.primary else GlanceTheme.colors.onSurfaceVariant,
                fontWeight = if (isToday || first) FontWeight.Bold else FontWeight.Normal,
                fontSize = if (first) 15.sp else 13.sp
            )
        )
    }
}

private fun countdown(context: Context, daysAway: Int): String = when (daysAway) {
    0 -> context.getString(R.string.widget_next_today)
    1 -> context.getString(R.string.tomorrow)
    else -> context.resources.getQuantityString(R.plurals.in_days, daysAway, daysAway)
}

/** Asking the launcher to place the Next birthdays widget, from inside the app. */
object WidgetPin {

    private fun provider(context: Context) = ComponentName(context, NextBirthdaysWidgetReceiver::class.java)

    /** Some launchers can't place a widget on request; the app then doesn't offer it. */
    fun isSupported(context: Context): Boolean =
        try {
            AppWidgetManager.getInstance(context)?.isRequestPinAppWidgetSupported == true
        } catch (e: Exception) {
            false
        }

    /** Either of the app's widgets is already on a home screen. */
    fun isPlaced(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context) ?: return false
        return try {
            manager.getAppWidgetIds(provider(context)).isNotEmpty() ||
                manager.getAppWidgetIds(ComponentName(context, UpcomingWidgetReceiver::class.java)).isNotEmpty()
        } catch (e: Exception) {
            false
        }
    }

    /** Shows the launcher's own "add widget" prompt. Returns false when it couldn't. */
    fun request(context: Context): Boolean =
        try {
            AppWidgetManager.getInstance(context)?.requestPinAppWidget(provider(context), null, null) == true
        } catch (e: Exception) {
            false
        }
}
