package com.zapps.store.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage
import com.zapps.store.core.Downloads
import com.zapps.store.core.Installed
import com.zapps.store.core.Session
import com.zapps.store.core.bestApk
import com.zapps.store.core.browse
import com.zapps.store.core.formatBytes
import com.zapps.store.core.platformLabel
import com.zapps.store.data.ApiException
import com.zapps.store.data.Release
import com.zapps.store.data.ReleaseAsset
import com.zapps.store.data.Review
import com.zapps.store.data.StoreApp
import com.zapps.store.data.User
import com.zapps.store.data.fetch
import com.zapps.store.data.send

/** Downloads the APK of the newest release that fits this device. */
suspend fun downloadLatest(context: Context, app: StoreApp) {
    val releases = fetch { releases(app._id) }
    for (release in releases) {
        val asset = bestApk(release.assets, Build.SUPPORTED_ABIS.toList()) ?: continue
        Downloads.start(context, app._id, release.tagName, asset.name, asset.size)
        return
    }
    throw ApiException("This app has no Android build for your device.")
}

@Composable
fun DetailScreen(id: String, back: () -> Unit, go: (String) -> Unit) {
    val context = LocalContext.current
    val user by Session.user.collectAsState()
    val details = load(id) { fetch { app(id) } }
    val releases = load(id) { fetch { releases(id) } }
    val owned = load(id, user?._id) { if (user == null) false else fetch { purchaseStatus(id) }.owned }

    Column(Modifier.fillMaxSize()) {
        ScreenTitle(details.data?.name ?: "Details", back) {
            details.data?.let { app ->
                IconButton({
                    val share = Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, "${app.name}\n$WEB_URL/app/${app._id}")
                    context.startActivity(Intent.createChooser(share, "Share"))
                }) { Icon(Icons.Rounded.Share, "Share", tint = Blue) }
            }
        }
        LoadedContent(details) { app ->
            val locked = app.isPaid && owned.data != true && user?.isAdmin != true && user?._id != app.developerId
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Header(app, user, go)
                PrimaryActions(app, locked, user, go) { owned.reload() }
                if (app.screenshots.isNotEmpty()) Screenshots(app.screenshots)
                SectionLabel("About")
                Text(app.description.ifBlank { "No description." })
                if (app.tags.isNotEmpty()) Text(app.tags.joinToString(" · "), color = Muted, fontSize = 12.sp)
                Panel {
                    Info("Version", app.latestVersion.ifBlank { "—" })
                    Info("Age rating", app.ageRating)
                    Info("Contains ads", if (app.containsAds) "Yes" else "No")
                    Info("Price", price(app))
                }
                if (app.githubRepoUrl.isNotBlank()) SecondaryButton("SOURCE ON GITHUB") { browse(context, app.githubRepoUrl) }
                Versions(app, releases, locked)
                Reviews(app, user, go) { details.reload() }
                SimilarApps(app, go)
            }
        }
    }
}

@Composable
private fun Header(app: StoreApp, user: User?, go: (String) -> Unit) {
    val action = rememberAction()
    var liked by remember(app._id, user?.likedApps) { mutableStateOf(user?.likedApps?.contains(app._id) == true) }
    var likes by remember(app._id, app.likeCount) { mutableIntStateOf(app.likeCount) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        AppIcon(app.icon, app.name, 76)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(app.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (app.developerName.isNotBlank()) Text(
                app.developerName, color = Blue,
                modifier = Modifier.clickable { go("developer/${app.developerId}") }
            )
            Text("★ %.1f (%d) · %d downloads".format(app.averageRating, app.reviewCount, app.downloadCount), color = Muted, fontSize = 12.sp)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            IconButton({
                if (user == null) go("signin")
                else action.start {
                    val result = fetch { toggleLike(app._id) }
                    liked = result.liked
                    likes = result.likeCount
                    Session.load()
                }
            }) { Icon(if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Like", tint = Blue) }
            Text("$likes", color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun PrimaryActions(app: StoreApp, locked: Boolean, user: User?, go: (String) -> Unit, onPurchased: () -> Unit) {
    val context = LocalContext.current
    val action = rememberAction()
    var checkout by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    ResumeEffect { revision++ }
    val installed = remember(app, revision) { Installed.match(context, listOf(app)).firstOrNull() }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        when {
            locked -> PrimaryButton("BUY · ${price(app)}", Modifier.weight(1f)) {
                if (user == null) go("signin") else checkout = true
            }
            installed == null -> PrimaryButton("INSTALL", Modifier.weight(1f), !action.busy) {
                action.start { downloadLatest(context, app) }
            }
            installed.hasUpdate -> PrimaryButton("UPDATE", Modifier.weight(1f), !action.busy) {
                action.start { downloadLatest(context, app) }
            }
            else -> PrimaryButton("OPEN", Modifier.weight(1f)) { Installed.open(context, installed.packageName) }
        }
        if (installed != null) SecondaryButton("UNINSTALL", danger = true) { Installed.uninstall(context, installed.packageName) }
    }
    if (installed != null) Text("Installed version ${installed.versionName}", color = Muted, fontSize = 12.sp)

    if (checkout) Checkout(app, { checkout = false }, go) {
        checkout = false
        onPurchased()
    }
}

@Composable
private fun Checkout(app: StoreApp, dismiss: () -> Unit, go: (String) -> Unit, done: () -> Unit) {
    val methods = load(Unit) { fetch { paymentMethods() } }
    var selected by remember { mutableStateOf<String?>(null) }
    val action = rememberAction()
    val message = LocalMessage.current

    Dialog(dismiss) {
        Panel {
            SectionLabel("Checkout")
            Text("${app.name} · ${price(app)}", fontWeight = FontWeight.Bold)
            val list = methods.data
            when {
                list == null && methods.loading -> CircularProgressIndicator()
                list == null -> Text(methods.error.orEmpty(), color = Danger)
                list.isEmpty() -> Text("Add a payment method first.", color = Muted)
                else -> list.forEach { method ->
                    val chosen = (selected ?: list.firstOrNull { it.isDefault }?._id ?: list.first()._id) == method._id
                    Row(Modifier.fillMaxWidth().clickable { selected = method._id }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(chosen, { selected = method._id })
                        Text(method.label)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (list.isNullOrEmpty()) PrimaryButton("ADD METHOD") { dismiss(); go("billing") }
                else PrimaryButton("PAY", enabled = !action.busy) {
                    val method = selected ?: list.firstOrNull { it.isDefault }?._id ?: list.first()._id
                    action.start {
                        send { purchase(mapOf("appId" to app._id, "paymentMethodId" to method)) }
                        message("Purchase completed")
                        done()
                    }
                }
                SecondaryButton("CANCEL", onClick = dismiss)
            }
        }
    }
}

@Composable
private fun Screenshots(urls: List<String>) {
    var open by remember { mutableStateOf<String?>(null) }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(urls) { url ->
            AsyncImage(url, "Screenshot", Modifier.height(220.dp).widthIn(min = 120.dp).clickable { open = url }, contentScale = ContentScale.FillHeight)
        }
    }
    open?.let { url ->
        Dialog({ open = null }) {
            AsyncImage(url, "Screenshot", Modifier.fillMaxWidth().clickable { open = null }, contentScale = ContentScale.Fit)
        }
    }
}

@Composable
private fun Info(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), color = Muted)
        Text(value)
    }
}

@Composable
private fun Versions(app: StoreApp, releases: Loaded<List<Release>>, locked: Boolean) {
    val context = LocalContext.current
    var all by remember { mutableStateOf(false) }
    SectionLabel("All versions")
    val list = releases.data
    when {
        list == null && releases.loading -> Text("Fetching releases…", color = Muted)
        list == null -> Empty("Could not load releases.", "RETRY", releases.reload)
        list.isEmpty() -> Text("No releases published yet.", color = Muted)
        else -> {
            list.take(if (all) list.size else 3).forEachIndexed { index, release ->
                Panel {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(release.tagName, fontWeight = FontWeight.Bold)
                        if (index == 0) Tag("Latest", Good)
                        Text(release.publishedAt.take(10), color = Muted, fontSize = 12.sp)
                    }
                    release.assets.forEach { asset -> AssetRow(asset, locked) { Downloads.start(context, app._id, release.tagName, asset.name, asset.size) } }
                }
            }
            if (list.size > 3) TextButton({ all = !all }) { Text(if (all) "SHOW LESS" else "SHOW ALL ${list.size}") }
        }
    }
}

@Composable
private fun AssetRow(asset: ReleaseAsset, locked: Boolean, download: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(asset.name, fontSize = 13.sp)
            Text("${platformLabel(asset.name)} · ${asset.sizeFormatted.ifBlank { formatBytes(asset.size) }}", color = Muted, fontSize = 11.sp)
        }
        if (locked) Text("Buy to unlock", color = Muted, fontSize = 12.sp)
        else TextButton(download) { Text("DOWNLOAD") }
    }
}

@Composable
private fun Stars(rating: Int, onPick: ((Int) -> Unit)? = null) {
    Row {
        (1..5).forEach { star ->
            Icon(
                if (star <= rating) Icons.Rounded.Star else Icons.Rounded.StarBorder, "$star star", tint = Blue,
                modifier = if (onPick != null) Modifier.size(34.dp).clickable { onPick(star) } else Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun Reviews(app: StoreApp, user: User?, go: (String) -> Unit, onRatingChanged: () -> Unit) {
    var sort by remember { mutableStateOf("Recent") }
    var page by remember(sort) { mutableIntStateOf(1) }
    var revision by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<Review?>(null) }
    val action = rememberAction()
    val key = when (sort) { "Rating" -> "rating"; "Helpful" -> "helpful"; else -> "createdAt" }
    val summary = load(app._id, revision) { fetch { reviewSummary(app._id) } }
    val reviews = load(app._id, sort, page, revision) { fetch { reviews(app._id, page, key) } }
    val mine = load(app._id, user?._id, revision) { if (user == null) null else fetch { myReview(app._id) }.review }
    val changed = { revision++; onRatingChanged() }

    SectionLabel("Ratings and reviews")
    summary.data?.let { s ->
        Panel {
            Text("%.1f / 5 · %d review(s)".format(s.averageRating, s.totalReviews), fontWeight = FontWeight.Bold)
            (5 downTo 1).forEach { star ->
                val count = s.distribution["$star"] ?: 0
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("$star★", fontSize = 12.sp, color = Muted)
                    LinearProgressIndicator(
                        progress = { if (s.totalReviews == 0) 0f else count.toFloat() / s.totalReviews },
                        modifier = Modifier.weight(1f)
                    )
                    Text("$count", fontSize = 12.sp, color = Muted)
                }
            }
        }
    }
    SecondaryButton(if (mine.data == null) "WRITE A REVIEW" else "EDIT YOUR REVIEW") {
        if (user == null) go("signin") else editing = true
    }
    Chips(listOf("Recent", "Rating", "Helpful"), sort) { sort = it }
    reviews.data?.let { result ->
        if (result.reviews.isEmpty()) Text("No reviews yet.", color = Muted)
        result.reviews.forEach { review ->
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Avatar(review.reviewer.avatar, review.reviewer.name, 32)
                    Column {
                        Text(review.reviewer.name, fontWeight = FontWeight.Bold)
                        Text(review.createdAt.take(10) + if (review.edited) " · edited" else "", color = Muted, fontSize = 11.sp)
                    }
                }
                Stars(review.rating)
                Text(review.title, fontWeight = FontWeight.Bold)
                Text(review.body)
                Row {
                    TextButton({
                        if (user == null) go("signin")
                        else action.start { send { helpful(app._id, review._id) }; revision++ }
                    }) { Text("HELPFUL (${review.helpfulCount})") }
                    if (user != null && (user.isAdmin || user._id == review.reviewer._id)) {
                        TextButton({ removing = review }) { Text("DELETE", color = Danger) }
                    }
                }
            }
        }
        if (result.pagination.pages > 1) Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton({ page-- }, enabled = page > 1) { Text("PREVIOUS") }
            Text("$page / ${result.pagination.pages}", color = Muted)
            TextButton({ page++ }, enabled = page < result.pagination.pages) { Text("NEXT") }
        }
    } ?: Text(reviews.error ?: "Loading reviews…", color = Muted)

    removing?.let { review ->
        Confirm("Delete review?", review.title, "DELETE", { removing = null }) {
            action.start { send { deleteReview(app._id, review._id) }; changed() }
        }
    }
    if (editing) ReviewEditor(app, mine.data, { editing = false }) { editing = false; changed() }
}

@Composable
private fun ReviewEditor(app: StoreApp, existing: Review?, dismiss: () -> Unit, saved: () -> Unit) {
    var rating by remember { mutableIntStateOf(existing?.rating ?: 0) }
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var body by remember { mutableStateOf(existing?.body.orEmpty()) }
    val action = rememberAction()

    Dialog(dismiss) {
        Panel {
            SectionLabel("Your review of ${app.name}")
            Stars(rating) { rating = it }
            Field("Title", title, { title = it.take(120) })
            Field("Review", body, { body = it.take(2000) }, lines = 4)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton("SAVE", enabled = !action.busy && rating > 0 && title.isNotBlank() && body.isNotBlank()) {
                    val review = mapOf("rating" to rating, "title" to title.trim(), "body" to body.trim())
                    action.start {
                        if (existing == null) send { addReview(app._id, review) }
                        else send { editReview(app._id, existing._id, review) }
                        saved()
                    }
                }
                SecondaryButton("CANCEL", onClick = dismiss)
            }
        }
    }
}

@Composable
private fun SimilarApps(app: StoreApp, go: (String) -> Unit) {
    val similar = load(app._id) {
        fetch { apps() }.filter { it._id != app._id && it.type == app.type && it.category == app.category }.take(8)
    }
    val list = similar.data.orEmpty()
    if (list.isNotEmpty()) {
        SectionLabel("Similar")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(list) { other -> AppCard(other, Modifier.width(128.dp), { go("app/${other._id}") }) }
        }
    }
}
