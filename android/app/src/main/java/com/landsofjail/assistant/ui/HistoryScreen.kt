package com.landsofjail.assistant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.landsofjail.assistant.model.AppLanguage
import com.landsofjail.assistant.model.ScreenshotAnalysis

@Composable
internal fun HistoryScreenExtracted(analyses: List<ScreenshotAnalysis>, currentLang: AppLanguage) {
    if (analyses.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(historyEmptyLabel(currentLang))
        }
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(analyses) { item ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (item.imageUriString.isNotBlank()) {
                        AsyncImage(
                            model = item.imageUriString,
                            contentDescription = item.resumeCapture,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    } else {
                        Icon(
                            Icons.Outlined.PhotoCamera,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(item.typeCapture, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                        Text(
                            item.analyzedAtIso.take(19).replace('T', ' '),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF94A3B8)
                        )
                        Text(item.resumeCapture, style = MaterialTheme.typography.bodySmall)
                        if (item.champsIncertains.isNotEmpty()) {
                            Text(
                                historyUncertainFieldsLabel(currentLang, item.champsIncertains.size),
                                color = Color(0xFFFBBF24),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}


internal fun historyEmptyLabel(language: AppLanguage): String = when (language) {
    AppLanguage.FR -> "Historique vide. Appuyez sur « Analyser l’écran » pour enregistrer votre première capture."
    AppLanguage.EN -> "History is empty. Tap “Analyze screen” to save your first capture."
    AppLanguage.DE -> "Der Verlauf ist leer. Tippen Sie auf „Bildschirm analysieren“, um Ihren ersten Screenshot zu speichern."
    AppLanguage.TR -> "Geçmiş boş. İlk ekran görüntünüzü kaydetmek için “Ekranı analiz et” seçeneğine dokunun."
    AppLanguage.RU -> "История пуста. Нажмите «Анализировать экран», чтобы сохранить первый снимок."
    AppLanguage.ZH -> "历史记录为空。点击“分析屏幕”以保存第一张截图。"
    AppLanguage.IT -> "La cronologia è vuota. Tocca «Analizza schermata» per salvare la prima acquisizione."
}

internal fun historyUncertainFieldsLabel(language: AppLanguage, count: Int): String {
    val safeCount = count.coerceAtLeast(0)
    return when (language) {
        AppLanguage.FR -> "$safeCount champ(s) incertain(s)"
        AppLanguage.EN -> "$safeCount uncertain field(s)"
        AppLanguage.DE -> "$safeCount unsichere(s) Feld(er)"
        AppLanguage.TR -> "$safeCount belirsiz alan"
        AppLanguage.RU -> "Неуверенно распознано полей: $safeCount"
        AppLanguage.ZH -> "$safeCount 个不确定字段"
        AppLanguage.IT -> "$safeCount campo/i incerto/i"
    }
}
