package com.example.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Diary
import com.example.ui.components.LiquidButton
import com.example.ui.components.LiquidOutlinedButton
import com.example.ui.components.LiquidTextButton
import com.example.ui.components.SquircleShape
import com.example.ui.components.liquidSpringPress
import com.example.ui.components.offgridDialogContainerColor
import com.example.ui.components.offgridOutlinedTextFieldColors
import com.example.ui.theme.LocalOffgridTheme
import java.text.SimpleDateFormat
import java.util.*

val DIARY_PALETTE = listOf(
    "#B5622A", "#C17B3F", "#8B7355", "#5A7A4A",
    "#2A5570", "#7070C0", "#A03070", "#CC4444",
    "#3A8A8A", "#6B4C35", "#C4517A", "#4A7E42"
)

@Composable
private fun SquirclePaletteSwatch(
    hex: String,
    isSelected: Boolean,
    borderColor: Color,
    onClick: () -> Unit
) {
    val color = Color(android.graphics.Color.parseColor(hex))
    val swatchShape = remember { SquircleShape(10.dp) }
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(30.dp)
            .liquidSpringPress(
                interactionSource = interactionSource,
                pressedScale = 0.84f,
                hoveredScale = 1.12f
            )
            .clip(swatchShape)
            .background(color)
            .border(
                width = if (isSelected) 2.5.dp else 0.dp,
                color = if (isSelected) borderColor else Color.Transparent,
                shape = swatchShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick
            )
    )
}

@Composable
fun NewDiaryDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, colorHex: String, password: String?) -> Unit
) {
    val theme = LocalOffgridTheme.current
    var name by remember { mutableStateOf("") }
    var selectedColor by remember { mutableStateOf(DIARY_PALETTE[0]) }
    var password by remember { mutableStateOf("") }
    val fieldShape = remember(theme.cornerRadius) { SquircleShape(theme.cornerRadius.coerceAtLeast(14.dp)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "New Journal",
                fontFamily = theme.fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = theme.textColor
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Journal Name") },
                    placeholder = { Text("e.g. Travel Reflections") },
                    singleLine = true,
                    shape = fieldShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_diary_name_input"),
                    colors = offgridOutlinedTextFieldColors(theme)
                )

                Text(
                    text = "COVER COLOR ACCENT",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    letterSpacing = 1.sp,
                    color = theme.textSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DIARY_PALETTE.take(6).forEach { hex ->
                        SquirclePaletteSwatch(
                            hex = hex,
                            isSelected = selectedColor == hex,
                            borderColor = theme.textColor,
                            onClick = { selectedColor = hex }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DIARY_PALETTE.drop(6).take(6).forEach { hex ->
                        SquirclePaletteSwatch(
                            hex = hex,
                            isSelected = selectedColor == hex,
                            borderColor = theme.textColor,
                            onClick = { selectedColor = hex }
                        )
                    }
                }

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Passcode Lock (Optional)") },
                    placeholder = { Text("Leave blank for open journal") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    shape = fieldShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_diary_password_input"),
                    colors = offgridOutlinedTextFieldColors(theme)
                )
            }
        },
        confirmButton = {
            LiquidButton(
                onClick = {
                    if (name.isNotBlank()) {
                        onCreate(name.trim(), selectedColor, password.ifBlank { null })
                    }
                },
                enabled = name.isNotBlank(),
                cornerRadius = 16.dp,
                modifier = Modifier.testTag("create_diary_confirm_button")
            ) {
                Text("Create Journal", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            LiquidTextButton(onClick = onDismiss, contentColor = theme.textSecondary) {
                Text("Cancel")
            }
        },
        containerColor = offgridDialogContainerColor(theme),
        shape = SquircleShape(26.dp)
    )
}

@Composable
fun TimeCapsuleDialog(
    currentUnlockDate: String?,
    onDismiss: () -> Unit,
    onSaveLock: (String?) -> Unit
) {
    val theme = LocalOffgridTheme.current
    val context = LocalContext.current
    var chosenDate by remember { mutableStateOf(currentUnlockDate ?: getTomorrowDate()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = theme.accentColor)
                Text("Time Capsule Lock", fontFamily = theme.fontFamily, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Lock this entry until a future date. It will remain sealed until that day arrives—a letter to your future self.",
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    color = theme.textSecondary
                )

                LiquidOutlinedButton(
                    onClick = {
                        val cal = Calendar.getInstance()
                        cal.add(Calendar.DAY_OF_YEAR, 1)
                        val dpd = DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                chosenDate = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d)
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH)
                        )
                        dpd.datePicker.minDate = System.currentTimeMillis() + 86400000L
                        dpd.show()
                    },
                    borderColor = theme.borderColor,
                    cornerRadius = 16.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = theme.accentColor)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Unlock Date: $chosenDate", color = theme.textColor, fontWeight = FontWeight.SemiBold)
                }

                if (currentUnlockDate != null) {
                    LiquidTextButton(
                        onClick = { onSaveLock(null) },
                        contentColor = MaterialTheme.colorScheme.error
                    ) {
                        Text("Remove Lock Completely")
                    }
                }
            }
        },
        confirmButton = {
            LiquidButton(
                onClick = { onSaveLock(chosenDate) },
                cornerRadius = 16.dp
            ) {
                Text("Seal Entry", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            LiquidTextButton(onClick = onDismiss, contentColor = theme.textSecondary) {
                Text("Cancel")
            }
        },
        containerColor = offgridDialogContainerColor(theme),
        shape = SquircleShape(26.dp)
    )
}

@Composable
fun UnlockDiaryDialog(
    diary: Diary,
    onDismiss: () -> Unit,
    onUnlock: (password: String) -> Boolean
) {
    val theme = LocalOffgridTheme.current
    var enteredPassword by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Locked Journal", fontFamily = theme.fontFamily, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Enter passcode for “${diary.name}” to open its pages.",
                    fontSize = 13.sp,
                    color = theme.textSecondary
                )
                OutlinedTextField(
                    value = enteredPassword,
                    onValueChange = {
                        enteredPassword = it
                        isError = false
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    isError = isError,
                    label = { Text("Passcode") },
                    shape = SquircleShape(16.dp),
                    colors = offgridOutlinedTextFieldColors(theme),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("unlock_diary_password_input")
                )
                if (isError) {
                    Text("Incorrect passcode.", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            LiquidButton(
                onClick = {
                    val ok = onUnlock(enteredPassword)
                    if (!ok) isError = true
                },
                cornerRadius = 16.dp
            ) {
                Text("Unlock")
            }
        },
        dismissButton = {
            LiquidTextButton(onClick = onDismiss, contentColor = theme.textSecondary) {
                Text("Cancel")
            }
        },
        containerColor = offgridDialogContainerColor(theme),
        shape = SquircleShape(26.dp)
    )
}

@Composable
fun EditDiaryDialog(
    diary: Diary,
    onDismiss: () -> Unit,
    onSave: (updatedDiary: Diary) -> Unit
) {
    val theme = LocalOffgridTheme.current

    var isUnlocked by remember { mutableStateOf(diary.password == null) }
    var currentPasswordInput by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf(false) }

    var name by remember { mutableStateOf(diary.name) }
    var selectedColor by remember { mutableStateOf(diary.colorHex) }
    var fontStyle by remember { mutableStateOf(diary.fontStyle) }

    var changePasswordMode by remember { mutableStateOf(false) }
    var newPasswordInput by remember { mutableStateOf("") }
    var removePassword by remember { mutableStateOf(false) }
    val fieldShape = remember(theme.cornerRadius) { SquircleShape(theme.cornerRadius.coerceAtLeast(14.dp)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    tint = theme.accentColor
                )
                Text(
                    text = if (!isUnlocked) "Unlock to Edit Journal" else "Edit Journal",
                    fontFamily = theme.fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = theme.textColor
                )
            }
        },
        text = {
            if (!isUnlocked) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "“${diary.name}” is protected by a password. Please enter the password to edit its properties.",
                        fontSize = 13.5.sp,
                        color = theme.textSecondary
                    )

                    OutlinedTextField(
                        value = currentPasswordInput,
                        onValueChange = {
                            currentPasswordInput = it
                            passwordError = false
                        },
                        label = { Text("Current Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        isError = passwordError,
                        shape = fieldShape,
                        colors = offgridOutlinedTextFieldColors(theme),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_diary_current_password_input")
                    )

                    if (passwordError) {
                        Text(
                            text = "Incorrect password. Please try again.",
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Journal Name") },
                        singleLine = true,
                        shape = fieldShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_diary_name_input"),
                        colors = offgridOutlinedTextFieldColors(theme)
                    )

                    Text(
                        text = "SPINE & COVER ACCENT",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp,
                        color = theme.textSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DIARY_PALETTE.take(6).forEach { hex ->
                            SquirclePaletteSwatch(
                                hex = hex,
                                isSelected = selectedColor.equals(hex, ignoreCase = true),
                                borderColor = theme.textColor,
                                onClick = { selectedColor = hex }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DIARY_PALETTE.drop(6).take(6).forEach { hex ->
                            SquirclePaletteSwatch(
                                hex = hex,
                                isSelected = selectedColor.equals(hex, ignoreCase = true),
                                borderColor = theme.textColor,
                                onClick = { selectedColor = hex }
                            )
                        }
                    }

                    Text(
                        text = "FONT STYLE",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp,
                        color = theme.textSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Serif", "Sans", "Space Grotesk", "Monospace").forEach { style ->
                            val isSelected = fontStyle == style
                            val chipShape = remember { SquircleShape(12.dp) }
                            val interactionSource = remember { MutableInteractionSource() }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .liquidSpringPress(
                                        interactionSource = interactionSource,
                                        pressedScale = 0.91f,
                                        hoveredScale = 1.05f
                                    )
                                    .clip(chipShape)
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = ripple(),
                                        onClick = { fontStyle = style }
                                    ),
                                shape = chipShape,
                                color = if (isSelected) theme.accentColor else theme.accentColor.copy(alpha = 0.1f),
                                border = BorderStroke(1.dp, if (isSelected) theme.accentColor else Color.Transparent)
                            ) {
                                Text(
                                    text = if (style == "Space Grotesk") "Grotesk" else if (style == "Monospace") "Mono" else style,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) (if (theme.isDark) Color(0xFF050A14) else Color.White) else theme.textColor,
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = theme.borderColor.copy(alpha = 0.4f))

                    Text(
                        text = "SECURITY & PRIVACY",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp,
                        color = theme.textSecondary
                    )

                    if (diary.password != null && !removePassword && !changePasswordMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "🔒 Password Protection Active",
                                fontSize = 13.sp,
                                color = theme.textColor
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                LiquidTextButton(onClick = { changePasswordMode = true }) {
                                    Text("Change", fontSize = 12.sp, color = theme.accentColor)
                                }
                                LiquidTextButton(onClick = { removePassword = true }) {
                                    Text("Remove", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    } else if (removePassword) {
                        Surface(
                            shape = SquircleShape(12.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Password will be removed on save.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.error
                                )
                                LiquidTextButton(onClick = { removePassword = false }) {
                                    Text("Undo", fontSize = 11.sp)
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = newPasswordInput,
                            onValueChange = { newPasswordInput = it },
                            label = { Text(if (diary.password != null) "New Password" else "Set Optional Password") },
                            placeholder = { Text("Leave blank for no password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            shape = fieldShape,
                            colors = offgridOutlinedTextFieldColors(theme),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_diary_new_password_input")
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (!isUnlocked) {
                LiquidButton(
                    onClick = {
                        if (currentPasswordInput == diary.password) {
                            isUnlocked = true
                            passwordError = false
                        } else {
                            passwordError = true
                        }
                    },
                    cornerRadius = 16.dp,
                    modifier = Modifier.testTag("edit_diary_unlock_button")
                ) {
                    Text("Verify & Edit")
                }
            } else {
                LiquidButton(
                    onClick = {
                        if (name.isNotBlank()) {
                            val finalPassword = when {
                                removePassword -> null
                                newPasswordInput.isNotBlank() -> newPasswordInput.trim()
                                else -> diary.password
                            }
                            val updated = diary.copy(
                                name = name.trim(),
                                colorHex = selectedColor,
                                fontStyle = fontStyle,
                                password = finalPassword
                            )
                            onSave(updated)
                            onDismiss()
                        }
                    },
                    enabled = name.isNotBlank(),
                    cornerRadius = 16.dp,
                    modifier = Modifier.testTag("edit_diary_save_button")
                ) {
                    Text("Save Changes")
                }
            }
        },
        dismissButton = {
            LiquidTextButton(onClick = onDismiss, contentColor = theme.textSecondary) {
                Text("Cancel")
            }
        },
        containerColor = offgridDialogContainerColor(theme),
        shape = SquircleShape(26.dp)
    )
}

private fun getTomorrowDate(): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, 1)
    return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(cal.time)
}
