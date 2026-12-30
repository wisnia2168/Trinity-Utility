package com.trinityutility.plan.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trinityutility.core.platform.DesktopPlatform
import com.trinityutility.plan.domain.PolishCalendar
import com.trinityutility.plan.network.BibleQuoteFetcher
import com.trinityutility.plan.network.QuoteFetchResult
import kotlinx.coroutines.launch

/**
 * Desktopowy odpowiednik androidowego arkusza z WebView.
 *
 * Zamiast osadzonego WebView otwiera stronę biblianacodzien.pl w domyślnej przeglądarce
 * i pozwala wkleić skopiowany tekst strony (lub pobrać hasło automatycznie przez API).
 * Parsowanie tekstu jest identyczne jak w oryginale ([BibleQuoteFetcher.parsePlainTextForMonthlyQuote]).
 */
@Composable
fun BibleQuoteWebSheet(
    year: Int,
    month: Int,
    onQuoteCaptured: (quoteText: String, quoteRef: String) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var detectedQuote by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pastedText by remember { mutableStateOf("") }

    fun tryParse(text: String): Boolean {
        val parsed = BibleQuoteFetcher.parsePlainTextForMonthlyQuote(text)
        return if (parsed != null) {
            detectedQuote = parsed
            statusMessage = null
            true
        } else {
            statusMessage = "Nie udało się odnaleźć hasła miesiąca w podanym tekście."
            false
        }
    }

    fun fetchAutomatically() {
        if (isLoading) return
        isLoading = true
        statusMessage = null
        scope.launch {
            when (val result = BibleQuoteFetcher.fetchForMonth(year, month)) {
                is QuoteFetchResult.Success -> {
                    detectedQuote = result.quote.quoteText to result.quote.reference
                    statusMessage = null
                }
                is QuoteFetchResult.NeedsInteractiveSelection -> {
                    statusMessage = result.reason.ifBlank {
                        "Automatyczne pobranie nie powiodło się – skorzystaj ze strony w przeglądarce."
                    }
                }
                is QuoteFetchResult.Error -> {
                    statusMessage = result.message.ifBlank {
                        "Automatyczne pobranie nie powiodło się – skorzystaj ze strony w przeglądarce."
                    }
                }
            }
            isLoading = false
        }
    }

    LaunchedEffect(year, month) {
        fetchAutomatically()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("bible_quote_dialog"),
        title = {
            Column {
                Text(
                    text = "biblianacodzien.pl",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Hasło miesiąca: ${PolishCalendar.monthYearTitle(year, month)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Hasło miesiąca można pobrać automatycznie. Jeśli strona wymaga wyboru daty, " +
                        "otwórz ją w przeglądarce, skopiuj tekst strony (Ctrl+A, Ctrl+C) i wklej go poniżej.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            DesktopPlatform.openInBrowser("https://biblianacodzien.pl/")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_quote_website_button")
                    ) {
                        Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Otwórz stronę")
                    }
                    OutlinedButton(
                        onClick = { fetchAutomatically() },
                        enabled = !isLoading,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("scan_quote_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pobierz ponownie")
                    }
                }

                if (isLoading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Pobieranie hasła ze strony…",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                OutlinedTextField(
                    value = pastedText,
                    onValueChange = {
                        pastedText = it
                        statusMessage = null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pasted_quote_text_field"),
                    label = { Text("Wklej tekst ze strony") },
                    placeholder = { Text("Zaznacz całą stronę w przeglądarce, skopiuj i wklej tutaj…") },
                    minLines = 4,
                    maxLines = 8
                )

                OutlinedButton(
                    onClick = { tryParse(pastedText) },
                    enabled = pastedText.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rescan_dom_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Odczytaj hasło z tekstu")
                }

                statusMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val current = detectedQuote
                        if (current != null) {
                            Text(
                                text = "Wykryte hasło miesiąca:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "„${current.first}”",
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = FontStyle.Italic,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (current.second.isNotBlank()) {
                                Text(
                                    text = current.second,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else {
                            Text(
                                text = "Nie wykryto jeszcze hasła miesiąca.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val q = detectedQuote ?: return@Button
                    onQuoteCaptured(q.first, q.second)
                },
                enabled = detectedQuote != null,
                modifier = Modifier.testTag("apply_captured_quote_button")
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Zastosuj hasło")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_webview_button")
            ) {
                Text("Zamknij")
            }
        }
    )
}
