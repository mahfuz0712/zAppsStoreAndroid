package com.zapps.store.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.zapps.store.data.StoreApp
import com.zapps.store.data.fetch
import com.zapps.store.data.readableMessage
import com.zapps.store.data.retrying
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

val Cut = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp)

/** Shows a short message at the bottom of the screen. */
val LocalMessage = staticCompositionLocalOf<(String) -> Unit> { {} }

class Loaded<T>(val data: T?, val error: String?, val loading: Boolean, val reload: () -> Unit)

/** Loads data for a screen and keeps the previous value while it reloads. */
@Composable
fun <T> load(vararg keys: Any?, block: suspend () -> T): Loaded<T> {
    var data by remember(*keys) { mutableStateOf<T?>(null) }
    var error by remember(*keys) { mutableStateOf<String?>(null) }
    var loading by remember(*keys) { mutableStateOf(true) }
    var attempt by remember(*keys) { mutableIntStateOf(0) }
    LaunchedEffect(*keys, attempt) {
        loading = true
        error = null
        try {
            data = retrying { block() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.readableMessage()
        }
        loading = false
    }
    return Loaded(data, error, loading) { attempt++ }
}

class Action(val busy: Boolean, val start: (suspend () -> Unit) -> Unit)

/** Runs one user action at a time and reports failures. */
@Composable
fun rememberAction(): Action {
    val scope = rememberCoroutineScope()
    val message = LocalMessage.current
    var busy by remember { mutableStateOf(false) }
    return Action(busy) { block ->
        if (!busy) {
            busy = true
            scope.launch {
                try {
                    block()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    message(e.readableMessage())
                } finally {
                    busy = false
                }
            }
        }
    }
}

@Composable
fun <T> LoadedContent(state: Loaded<T>, content: @Composable (T) -> Unit) {
    val data = state.data
    when {
        data != null -> content(data)
        state.loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = Blue) }
        else -> Empty(state.error ?: "Nothing to show.", "RETRY", state.reload)
    }
}

@Composable
fun Empty(text: String, actionLabel: String? = null, onAction: () -> Unit = {}) {
    Column(
        Modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(text, color = Muted)
        if (actionLabel != null) SecondaryButton(actionLabel, onClick = onAction)
    }
}

@Composable
fun ScreenTitle(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = if (onBack == null) 16.dp else 4.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Blue) }
        Text("◈ ${title.uppercase()}", Modifier.weight(1f), color = Blue, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        actions()
    }
}

/** A scrolling screen with a title, used by forms and dashboards. */
@Composable
fun Page(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenTitle(title, onBack)
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

/** HUD frame: cut corners with bright brackets on the other two. */
@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth()
            .background(PanelColor.copy(alpha = 0.86f), Cut)
            .drawBehind {
                val t = 10.dp.toPx()
                val w = 2.dp.toPx()
                drawLine(Blue, Offset(size.width - t, 0f), Offset(size.width, 0f), w)
                drawLine(Blue, Offset(size.width, 0f), Offset(size.width, t), w)
                drawLine(Blue, Offset(0f, size.height - t), Offset(0f, size.height), w)
                drawLine(Blue, Offset(0f, size.height), Offset(t, size.height), w)
            }
            .border(1.dp, Blue.copy(alpha = 0.4f), Cut)
            .then(if (onClick != null) Modifier.clip(Cut).clickable(onClick = onClick) else Modifier)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content
    )
}

@Composable
fun SectionLabel(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(width = 4.dp, height = 12.dp).background(Accent))
        Text(text.uppercase(), color = Blue, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
    }
}

@Composable
fun MenuRow(icon: ImageVector, title: String, subtitle: String = "", onClick: () -> Unit) {
    Panel(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).background(Blue.copy(alpha = 0.10f), Cut).border(1.dp, Blue.copy(alpha = 0.4f), Cut), Alignment.Center) {
                Icon(icon, null, tint = Blue, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(title, fontWeight = FontWeight.Bold)
                if (subtitle.isNotBlank()) Text(subtitle, color = Muted, fontSize = 11.sp)
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = Muted)
        }
    }
}

@Composable
private fun HudKey(text: String, modifier: Modifier, enabled: Boolean, color: Color, fill: Float, onClick: () -> Unit) {
    val tone = if (enabled) color else color.copy(alpha = 0.35f)
    Box(
        modifier.heightIn(min = 40.dp).clip(Cut)
            .background(tone.copy(alpha = if (enabled) fill else 0.04f))
            .border(1.dp, tone.copy(alpha = if (enabled) 0.8f else 0.25f), Cut)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = tone, fontWeight = FontWeight.Bold, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    HudKey(text, modifier, enabled, Blue, 0.24f, onClick)

@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, danger: Boolean = false, onClick: () -> Unit) =
    HudKey(text, modifier, enabled, if (danger) Danger else Blue, 0.06f, onClick)

@Composable
fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    password: Boolean = false,
    keyboard: KeyboardType = KeyboardType.Text,
    lines: Int = 1,
    icon: ImageVector? = null
) {
    var revealed by remember { mutableStateOf(false) }
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = lines == 1,
        minLines = lines,
        shape = Cut,
        leadingIcon = icon?.let { { Icon(it, null, tint = Blue) } },
        trailingIcon = if (!password) null else {
            { IconButton({ revealed = !revealed }) { Icon(if (revealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, "Show password", tint = Muted) } }
        },
        visualTransformation = if (password && !revealed) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboard)
    )
}

@Composable
fun ToggleRow(title: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), fontSize = 13.sp)
        Switch(checked, onChange, enabled = enabled)
    }
}

/** A row of single choice chips that scrolls when it does not fit. */
@Composable
fun Chips(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options.size) { index ->
            val option = options[index]
            FilterChip(selected == option, { onSelect(option) }, { Text(option) }, shape = Cut)
        }
    }
}

@Composable
fun Confirm(title: String, text: String, confirmLabel: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = Cut,
        modifier = Modifier.border(1.dp, Blue.copy(alpha = 0.6f), Cut),
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton({ onDismiss(); onConfirm() }) { Text(confirmLabel, color = Danger) } },
        dismissButton = { TextButton(onDismiss) { Text("CANCEL") } }
    )
}

@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier, color: Color = Blue) {
    Panel(modifier) {
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Black, color = color, maxLines = 1)
        Text(label.uppercase(), color = Muted, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
fun AppIcon(url: String, name: String, size: Int = 54) {
    Box(
        Modifier.size(size.dp).clip(Cut).background(Blue.copy(alpha = 0.12f)).border(1.dp, Blue.copy(alpha = 0.5f), Cut),
        Alignment.Center
    ) {
        Text(name.take(1).uppercase(), color = Blue, fontWeight = FontWeight.Black, fontSize = (size / 2.5).sp)
        if (url.isNotBlank()) AsyncImage(url, name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

/** Avatars are either a web address or a file id that the server resolves. */
@Composable
fun Avatar(avatar: String, name: String, size: Int = 44) {
    val url by produceState("", avatar) {
        value = when {
            avatar.isBlank() -> ""
            avatar.startsWith("http") -> avatar
            else -> runCatching { fetch { avatarUrl(avatar) } }.getOrDefault("")
        }
    }
    Box(Modifier.size(size.dp).clip(CircleShape).background(Line), Alignment.Center) {
        Text(name.take(1).uppercase(), color = Blue, fontWeight = FontWeight.Bold)
        if (url.isNotBlank()) AsyncImage(url, name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

fun price(app: StoreApp): String = if (app.isPaid) "${app.currency} ${app.price.toString().removeSuffix(".0")}" else "Free"

/** Box card used wherever apps are shown. */
@Composable
fun AppCard(app: StoreApp, modifier: Modifier = Modifier, onClick: () -> Unit, footer: @Composable ColumnScope.() -> Unit = {}) {
    Panel(modifier, onClick = onClick) {
        Box(Modifier.fillMaxWidth(), Alignment.Center) { AppIcon(app.icon, app.name, 72) }
        Text(app.name, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(app.category.ifBlank { app.type }, color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("★ %.1f".format(app.averageRating), color = Accent, fontSize = 10.sp)
            Text(price(app), color = if (app.isPaid) Accent else Good, fontSize = 10.sp, maxLines = 1)
        }
        footer()
    }
}

@Composable
fun gridColumns(): Int = (LocalConfiguration.current.screenWidthDp / 125).coerceIn(2, 6)

/** One row of a card grid inside a lazy list. */
@Composable
fun <T> GridRow(items: List<T>, columns: Int, card: @Composable (T, Modifier) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { card(it, Modifier.weight(1f)) }
        repeat(columns - items.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
fun Tag(text: String, color: Color = Blue) {
    Text(
        text.uppercase(), color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.border(1.dp, color, CutCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp)
    )
}
