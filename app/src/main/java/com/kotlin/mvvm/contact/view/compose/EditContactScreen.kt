package com.kotlin.mvvm.contact.view.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.model.Birthday
import com.kotlin.mvvm.contact.model.Circle
import com.kotlin.mvvm.contact.model.KeepInTouch
import com.kotlin.mvvm.contact.viewmodel.MyContactViewModel.ContactForm
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

/** Everything the edit screen can ask its activity to do. */
interface EditActions {
    fun onFirstNameChange(value: String)
    fun onLastNameChange(value: String)
    fun onEmailChange(value: String)
    fun onPhoneChange(value: String)
    fun onBirthdayChange(value: Birthday?)
    fun onCircleChange(value: Circle?)
    fun onKeepInTouchChange(days: Int?)
    fun onNotesChange(value: String)
    fun onCancelClick()
    fun onSaveClick()
    fun onDeleteClick()
    fun onFillFromContactsClick()
}

@Composable
fun EditContactScreen(
    title: String,
    form: ContactForm,
    isLoading: Boolean,
    isExisting: Boolean,
    actions: EditActions
) {
    // Saveable so the confirmation survives rotation instead of silently disappearing.
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }
    var editingBirthday by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            EditContactHeader(
                title = title,
                onCancelClick = actions::onCancelClick,
                onSaveClick = actions::onSaveClick
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // Edge-to-edge windows aren't resized for the keyboard, so make room for it here
                // or the lower fields end up hidden behind it.
                .consumeWindowInsets(padding)
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
            ) {
                ContactAvatar(
                    firstName = form.firstName,
                    lastName = form.lastName,
                    size = 88.dp,
                    modifier = Modifier
                        .padding(top = 20.dp)
                        .align(Alignment.CenterHorizontally)
                )

                if (!isExisting) {
                    TextButton(
                        onClick = actions::onFillFromContactsClick,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .align(Alignment.CenterHorizontally)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.fill_from_contacts),
                            color = MaterialTheme.colorScheme.tertiary,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }

                SectionHeader(stringResource(R.string.main_information))
                GroupedCard {
                    GroupedField(
                        icon = Icons.Default.Person,
                        value = form.firstName,
                        onValueChange = actions::onFirstNameChange,
                        placeholder = stringResource(R.string.first_name),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next)
                    )
                    FieldDivider()
                    GroupedField(
                        icon = Icons.Default.Person,
                        value = form.lastName,
                        onValueChange = actions::onLastNameChange,
                        placeholder = stringResource(R.string.last_name),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next)
                    )
                }

                SectionHeader(stringResource(R.string.sub_information))
                GroupedCard {
                    GroupedField(
                        icon = Icons.Default.Phone,
                        value = form.phone,
                        onValueChange = actions::onPhoneChange,
                        placeholder = stringResource(R.string.phone),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next)
                    )
                    FieldDivider()
                    GroupedField(
                        icon = Icons.Default.Email,
                        value = form.email,
                        onValueChange = actions::onEmailChange,
                        placeholder = stringResource(R.string.email),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done)
                    )
                }

                SectionHeader(stringResource(R.string.section_reminders))
                GroupedCard {
                    PickerRow(
                        iconRes = R.drawable.ic_cake,
                        label = stringResource(R.string.section_birthday),
                        value = form.birthday?.let { birthdayText(it) },
                        placeholder = stringResource(R.string.birthday_add),
                        onClick = { editingBirthday = true }
                    )
                    FieldDivider()
                    KeepInTouchRow(days = form.keepInTouchDays, onChange = actions::onKeepInTouchChange)
                }
                Text(
                    text = stringResource(R.string.keep_in_touch_explain),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 6.dp)
                )

                SectionHeader(stringResource(R.string.section_circle))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Circle.entries.forEach { circle ->
                        CircleChip(stringResource(circle.label), form.circle == circle) {
                            actions.onCircleChange(if (form.circle == circle) null else circle)
                        }
                    }
                }

                SectionHeader(stringResource(R.string.section_notes))
                GroupedCard {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .heightIn(min = 72.dp)
                    ) {
                        if (form.notes.isEmpty()) {
                            Text(
                                text = stringResource(R.string.notes_hint),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        BasicTextField(
                            value = form.notes,
                            onValueChange = actions::onNotesChange,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (isExisting) {
                    Spacer(modifier = Modifier.height(28.dp))
                    GroupedCard {
                        TextButton(
                            onClick = { confirmingDelete = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.delete_contact),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }

            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }

    if (editingBirthday) {
        BirthdayDialog(
            initial = form.birthday,
            onConfirm = {
                editingBirthday = false
                actions.onBirthdayChange(it)
            },
            onDismiss = { editingBirthday = false }
        )
    }

    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.delete_contact)) },
            text = { Text(stringResource(R.string.delete_contact_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingDelete = false
                        actions.onDeleteClick()
                    }
                ) {
                    Text(text = stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun PickerRow(
    iconRes: Int,
    label: String,
    value: String?,
    placeholder: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value ?: placeholder,
            color = if (value == null) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

@Composable
private fun KeepInTouchRow(days: Int?, onChange: (Int?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        PickerRow(
            iconRes = R.drawable.ic_chat,
            label = stringResource(R.string.keep_in_touch_reminder),
            value = days?.let { keepInTouchText(it) } ?: stringResource(R.string.keep_in_touch_off),
            placeholder = "",
            onClick = { open = true }
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.align(Alignment.CenterEnd)) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.keep_in_touch_off)) },
                onClick = { open = false; onChange(null) }
            )
            KeepInTouch.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(stringResource(option.label)) },
                    onClick = { open = false; onChange(option.days) }
                )
            }
        }
    }
}

/**
 * Month and day, with an optional year: the system date picker always asks for a year, and many
 * people know a friend's birthday but not their age.
 */
@Composable
internal fun BirthdayDialog(initial: Birthday?, onConfirm: (Birthday?) -> Unit, onDismiss: () -> Unit) {
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()
    var month by rememberSaveable { mutableStateOf(initial?.month ?: LocalDate.now().monthValue) }
    var day by rememberSaveable { mutableStateOf(initial?.day ?: 1) }
    var year by rememberSaveable { mutableStateOf(initial?.year?.toString().orEmpty()) }
    val yearNumber = year.toIntOrNull()
    val yearValid = year.isEmpty() || (yearNumber != null && yearNumber in 1900..LocalDate.now().year)
    val result = if (yearValid) Birthday.of(month, day, yearNumber) else null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.section_birthday)) },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Dropdown(
                        value = Month.of(month).getDisplayName(TextStyle.FULL_STANDALONE, locale),
                        options = (1..12).map { it to Month.of(it).getDisplayName(TextStyle.FULL_STANDALONE, locale) },
                        onSelect = { month = it },
                        modifier = Modifier.weight(1.6f)
                    )
                    Dropdown(
                        value = day.toString(),
                        options = (1..31).map { it to it.toString() },
                        onSelect = { day = it },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small)
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    if (year.isEmpty()) {
                        Text(
                            text = stringResource(R.string.birthday_year_hint),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                    BasicTextField(
                        value = year,
                        onValueChange = { text -> year = text.filter { it.isDigit() }.take(4) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (result == null) {
                    Text(
                        text = stringResource(R.string.birthday_invalid),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(result) }, enabled = result != null) {
                Text(stringResource(R.string.ok), color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row {
                if (initial != null) {
                    TextButton(onClick = { onConfirm(null) }) {
                        Text(stringResource(R.string.remove), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    )
}

@Composable
internal fun Dropdown(
    value: String,
    options: List<Pair<Int, String>>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small)
                .clickable { open = true }
                .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = value,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.heightIn(max = 320.dp)
        ) {
            options.forEach { (key, label) ->
                DropdownMenuItem(text = { Text(label) }, onClick = { open = false; onSelect(key) })
            }
        }
    }
}

@Composable
private fun EditContactHeader(title: String, onCancelClick: () -> Unit, onSaveClick: () -> Unit) {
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
            TextButton(onClick = onCancelClick) {
                Text(
                    text = stringResource(R.string.cancel),
                    color = MaterialTheme.colorScheme.tertiary,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )
            TextButton(onClick = onSaveClick) {
                Text(
                    text = stringResource(R.string.save),
                    color = MaterialTheme.colorScheme.tertiary,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun FieldDivider() = CardDivider(startIndent = 46.dp)

@Composable
private fun GroupedField(
    icon: ImageVector,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardOptions: KeyboardOptions
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (focused) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Box(modifier = Modifier.weight(1f)) {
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
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = keyboardOptions,
                interactionSource = interactionSource,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
