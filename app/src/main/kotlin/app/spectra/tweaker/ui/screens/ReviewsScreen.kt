// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.PetalEmptyState
import androidx.compose.material3.Text as RawText
import app.spectra.tweaker.i18n.trText
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.spectra.tweaker.features.reviews.Review
import app.spectra.tweaker.features.reviews.ReviewSummary
import app.spectra.tweaker.features.reviews.ReviewsException
import app.spectra.tweaker.features.reviews.ReviewsRepository
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import app.spectra.tweaker.ui.m3e.PetalHeroCard
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun ReviewsScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { ReviewsRepository(context) }

    var summary by remember { mutableStateOf<ReviewSummary?>(null) }
    val reviews = remember { mutableStateListOf<Review>() }
    var mine by remember { mutableStateOf<Review?>(null) }
    var rating by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var canLoadMore by remember { mutableStateOf(false) }

    fun toast(msg: String) = SpectraSounds.toastText(context, msg, Toast.LENGTH_SHORT).show()

    suspend fun refresh() {
        error = null
        try {
            summary = repo.summary()
            val page = repo.list()
            reviews.clear(); reviews.addAll(page); canLoadMore = page.size == 20
            mine = repo.myReview()
            mine?.let { rating = it.rating; name = it.name; text = it.text }
        } catch (e: Exception) {
            error = "Couldn't reach the reviews server. Check your connection."
        }
    }

    LaunchedEffect(Unit) { if (repo.isConfigured) refresh() }

    SpectraScaffold(
        title = "Rate & Review",
        subtitle = "Tell others what you think",
        pageKey = "reviews",
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            if (!repo.isConfigured) {
                item { PetalInfoCard(icon = SpectraIcons.Info, title = "Reviews not configured", subtitle = "Set SPECTRA_FIREBASE_API_KEY and SPECTRA_FIREBASE_PROJECT_ID in gradle.properties.", isError = true) }
                return@LazyColumn
            }
            error?.let { msg ->
                item { PetalInfoCard(icon = SpectraIcons.Info, title = "Offline", subtitle = msg, isError = true, actionLabel = "Retry", onAction = { scope.launch { refresh() } }) }
            }

            item(key = "summary") { SummaryCard(summary) }

            item(key = "form") {
                PetalSettingsSection(title = if (mine != null) "Your review" else "Rate Spectra") {
                    PetalHeroCard {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                                (1..5).forEach { s ->
                                    IconButton(onClick = { rating = s }) {
                                        Icon(
                                            if (s <= rating) SpectraIcons.Star else SpectraIcons.StarOutline,
                                            contentDescription = trText("$s star${if (s > 1) "s" else ""}"),
                                            tint = if (s <= rating) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        )
                                    }
                                }
                            }
                            PetalGroupTextFieldRow(
                                icon = SpectraIcons.Person,
                                label = "Name (optional)",
                                value = name,
                                onValueChange = { name = it.take(40) },
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                position = PetalGroupPosition.TOP,
                            )
                            PetalGroupTextFieldRow(
                                icon = SpectraIcons.RateReview,
                                label = "Review",
                                value = text,
                                onValueChange = { text = it.take(1000) },
                                supportingText = "${text.length}/1000",
                                singleLine = false,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                position = PetalGroupPosition.BOTTOM,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PetalButton(
                                    enabled = !busy && rating > 0,
                                    onClick = {
                                        scope.launch {
                                            busy = true
                                            try {
                                                repo.save(rating, name, text, isUpdate = mine != null)
                                                toast(if (mine != null) "Review updated" else "Thanks for your review!")
                                                refresh()
                                            } catch (e: ReviewsException) {
                                                toast(
                                                    when {
                                                        e.message != "403" -> "Couldn't save review"
                                                        mine != null -> "Wait 30 seconds between edits"
                                                        else -> "Almost there! Wait a minute and try again"
                                                    },
                                                )
                                            } catch (e: Exception) { toast("Couldn't save review") }
                                            busy = false
                                        }
                                    },
                                ) { Text(if (mine != null) "Update" else "Post review") }
                                if (mine != null) {
                                    Spacer(Modifier.width(8.dp))
                                    TextButton(enabled = !busy, onClick = {
                                        scope.launch {
                                            busy = true
                                            runCatching { repo.delete() }
                                                .onSuccess { mine = null; rating = 0; name = ""; text = ""; toast("Review deleted"); refresh() }
                                                .onFailure { toast("Couldn't delete review") }
                                            busy = false
                                        }
                                    }) { Text("Delete") }
                                }
                            }
                            Text("No account needed. Reviews are public and also appear on the Spectra website.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            item(key = "list_title") { Text("Latest reviews", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
            if (reviews.isEmpty() && error == null) {
                item { PetalEmptyState("No reviews yet. Be the first!") }
            }
            items(reviews, key = { it.id }) { r -> ReviewCard(r, isMine = r.id == repo.uid) }
            if (canLoadMore) {
                item {
                    TextButton(modifier = Modifier.fillMaxWidth(), onClick = {
                        scope.launch {
                            runCatching { repo.list(after = reviews.lastOrNull()?.updatedAt) }
                                .onSuccess { reviews.addAll(it.filter { n -> reviews.none { o -> o.id == n.id } }); canLoadMore = it.size == 20 }
                        }
                    }) { Text("Load more") }
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(s: ReviewSummary?) {
    PetalHeroCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(110.dp)) {
                Text(if (s == null || s.count == 0) "–" else "%.1f".format(s.average), fontSize = 52.sp, fontWeight = FontWeight.Bold)
                Text("${s?.count ?: 0} review${if (s?.count == 1) "" else "s"}", style = MaterialTheme.typography.bodySmall)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                (5 downTo 1).forEach { star ->
                    val c = s?.perStar?.get(star) ?: 0
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("$star", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(14.dp))
                        LinearProgressIndicator(
                            progress = { if (s == null || s.count == 0) 0f else c.toFloat() / s.count },
                            modifier = Modifier.weight(1f).height(8.dp),
                        )
                    }
                }
            }
        }
    }
}

private val dateFmt = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withZone(ZoneId.systemDefault())

@Composable
private fun ReviewCard(r: Review, isMine: Boolean) {
    PetalHeroCard(
        shape = RoundedCornerShape(24.dp),
        containerColor = if (isMine) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(r.name.ifBlank { "Anonymous" } + if (isMine) " (you)" else "", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("★".repeat(r.rating) + "☆".repeat(5 - r.rating), color = MaterialTheme.colorScheme.primary)
            }
            Text(
                listOfNotNull(
                    if (r.source == "app") "From the app" else "From the web",
                    r.appVersion.takeIf { it.isNotBlank() }?.let { "v$it" },
                    r.updatedAt?.let { dateFmt.format(it) },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (r.text.isNotBlank()) RawText(r.text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
