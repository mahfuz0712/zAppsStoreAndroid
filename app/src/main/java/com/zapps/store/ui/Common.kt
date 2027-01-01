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
    Row(Modifier.fillMaxWidth().padding(start = if (onBack == null) 16.dp else 4.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Blue) }
        Text(title, Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
        actions()
    }
}

/** A scrolling screen with a title, used by forms and settings. */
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

@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(Cut).background(PanelColor).border(1.dp, Line, Cut)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content
    )
}

@Composable
fun SectionLabel(text: String) {
    Text(text.uppercase(), color = Blue, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
}

@Composable
fun MenuRow(icon: ImageVector, title: String, subtitle: String = "", onClick: () -> Unit) {
    Panel(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Blue)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(title, fontWeight = FontWeight.Bold)
                if (subtitle.isNotBlank()) Text(subtitle, color = Muted, fontSize = 12.sp)
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = Muted)
        }
    }
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick, modifier, enabled = enabled, shape = CutCornerShape(6.dp)) { Text(text, fontWeight = FontWeight.Bold) }
}

@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, danger: Boolean = false, onClick: () -> Unit) {
    OutlinedButton(
        onClick, modifier, enabled = enabled, shape = CutCornerShape(6.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (danger) Danger else Blue)
    ) { Text(text, fontWeight = FontWeight.Bold) }
}

@Composable
fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    password: Boolean = false,
    keyboard: KeyboardType = KeyboardType.Text,
    lines: Int = 1
) {
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = lines == 1,
        minLines = lines,
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboard)
    )
}

@Composable
fun ToggleRow(title: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        Switch(checked, onChange, enabled = enabled)
    }
}

/** A row of single choice chips that scrolls when it does not fit. */
@Composable
fun Chips(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options.size) { index ->
            val option = options[index]
            FilterChip(selected == option, { onSelect(option) }, { Text(option) })
        }
    }
}

@Composable
fun Confirm(title: String, text: String, confirmLabel: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton({ onDismiss(); onConfirm() }) { Text(confirmLabel, color = Danger) } },
        dismissButton = { TextButton(onDismiss) { Text("CANCEL") } }
    )
}

@Composable
fun AppIcon(url: String, name: String, size: Int = 54) {
    Box(Modifier.size(size.dp).clip(Cut).background(Line), Alignment.Center) {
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

@Composable
fun AppRow(app: StoreApp, onClick: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Panel(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(app.icon, app.name)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(app.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(app.category, price(app)).filter { it.isNotBlank() }.joinToString(" · "),
                    color = Muted, fontSize = 12.sp, maxLines = 1
                )
                Text(
                    "★ %.1f · %d downloads".format(app.averageRating, app.downloadCount),
                    color = Muted, fontSize = 12.sp
                )
            }
            trailing()
        }
    }
}

@Composable
fun Tag(text: String, color: Color = Blue) {
    Text(
        text.uppercase(), color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.border(1.dp, color, CutCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp)
    )
}
