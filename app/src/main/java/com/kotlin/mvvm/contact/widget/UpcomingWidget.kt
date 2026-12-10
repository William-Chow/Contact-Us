package com.kotlin.mvvm.contact.widget

import com.kotlin.mvvm.contact.analytics.Events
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

/** Home screen widget: today's and upcoming birthdays, and who is due a catch-up. */
class UpcomingWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val zone = ZoneId.systemDefault()
        val items = Reminders.upcoming(ContactRepository(context).getAll(), LocalDate.now(zone), zone)
            .take(MAX_ITEMS)
        provideContent {
            GlanceTheme { WidgetContent(items) }
        }
    }

    companion object {
        private const val MAX_ITEMS = 8

        /** Redraws every placed widget; does nothing when none is on the home screen. */
        suspend fun refresh(context: Context) {
            try {
                UpcomingWidget().updateAll(context)
            } catch (e: Exception) {
                // A widget that can't redraw now catches up on its next update; never fail the caller.
            }
        }
    }
}

class UpcomingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = UpcomingWidget()

    /** The first widget of this kind went on the home screen. */
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        Events.log(context, Events.WIDGET_ADDED, Events.P_WIDGET to "upcoming")
    }
}

@Composable
private fun WidgetContent(items: List<Reminders.Item>) {
    val context = LocalContext.current
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(20.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = context.getString(R.string.tab_upcoming),
            style = TextStyle(
                color = GlanceTheme.colors.primary,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            ),
            modifier = GlanceModifier
                .fillMaxWidth()
                .clickable(actionStartActivity(Intent(context, ContactActivity::class.java)))
        )
        Spacer(GlanceModifier.height(6.dp))
        if (items.isEmpty()) {
            Text(
                text = context.getString(R.string.widget_empty),
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp),
                modifier = GlanceModifier.clickable(
                    actionStartActivity(Intent(context, ContactActivity::class.java))
                )
            )
        } else {
            LazyColumn {
                items(items, itemId = { it.hashCode().toLong() }) { item ->
                    WidgetRow(context, item)
                }
            }
        }
    }
}

@Composable
private fun WidgetRow(context: Context, item: Reminders.Item) {
    val name = ContactNames.displayName(item.contact.firstName, item.contact.lastName)
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clickable(actionStartActivity(PersonActivity.intent(context, item.contact.id))),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (item is Reminders.BirthdayItem) "🎂" else "💬",
            style = TextStyle(fontSize = 16.sp)
        )
        Spacer(GlanceModifier.width(8.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = name,
                maxLines = 1,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp
                )
            )
            Text(
                text = WidgetText.subtitle(context, item),
                maxLines = 1,
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp)
            )
        }
    }
}

/** Plain-context versions of the Upcoming screen's wording, for the widget. */
private object WidgetText {
    fun subtitle(context: Context, item: Reminders.Item): String = when (item) {
        is Reminders.BirthdayItem -> {
            val whenText = when (item.daysAway) {
                0 -> context.getString(R.string.today)
                1 -> context.getString(R.string.tomorrow)
                else -> context.resources.getQuantityString(R.plurals.in_days, item.daysAway, item.daysAway)
            }
            if (item.turning != null) context.getString(R.string.birthday_when_turning, whenText, item.turning)
            else whenText
        }
        is Reminders.CatchUpItem -> context.getString(
            R.string.catch_up_label,
            when {
                item.daysAway < 0 -> context.resources.getQuantityString(
                    R.plurals.catch_up_overdue, -item.daysAway, -item.daysAway
                )
                item.daysAway == 0 -> context.getString(R.string.catch_up_due_today)
                else -> context.resources.getQuantityString(R.plurals.catch_up_in_days, item.daysAway, item.daysAway)
            }
        )
    }
}
