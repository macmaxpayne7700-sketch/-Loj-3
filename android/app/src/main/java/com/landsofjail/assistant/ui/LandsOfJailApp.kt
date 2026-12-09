package com.landsofjail.assistant.ui

import android.content.Context
import android.content.pm.PackageManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import android.content.Intent
import android.graphics.BitmapFactory
import java.io.File
import java.io.FileOutputStream
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import com.landsofjail.assistant.capture.CapturedScreenPayload
import com.landsofjail.assistant.capture.ScreenCaptureConsentActivity
import com.landsofjail.assistant.data.GeminiAssistantRepository
import com.landsofjail.assistant.data.OnDeviceIdeaTranslator
import com.landsofjail.assistant.data.GameIntelSnapshot
import com.landsofjail.assistant.data.GiftCodeRepository
import com.landsofjail.assistant.data.GiftCodeSnapshot
import com.landsofjail.assistant.data.GiftCodeEntry
import android.content.ClipboardManager
import android.content.ClipData
import com.landsofjail.assistant.data.SupabaseAuthRepository
import com.landsofjail.assistant.model.*
import com.landsofjail.assistant.ocr.LandsOfJailOcrParser
import com.landsofjail.assistant.service.GameForegroundMonitorService
import com.landsofjail.assistant.service.FcmPushManager
import com.landsofjail.assistant.service.UsageStatsDetector
import com.landsofjail.assistant.update.AppUpdateChecker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.util.UUID
import java.util.Calendar
import java.io.ByteArrayOutputStream

internal fun localizedFailureMessage(language: AppLanguage, failure: Throwable?, frenchFallback: String): String =
    if (language == AppLanguage.FR) frenchFallback else failure?.message ?: frenchFallback

internal fun localizedDynamicUiText(language: AppLanguage, fr: String, en: String): String {
    when (language) {
        AppLanguage.FR -> return fr
        AppLanguage.EN -> return en
        AppLanguage.IT, AppLanguage.RU -> return localizedPriorityDynamicUiText(language, fr, en)
        AppLanguage.DE, AppLanguage.TR, AppLanguage.ZH -> return localizedSecondaryDynamicUiText(language, fr, en)
        else -> Unit
    }
    val japanese = language == AppLanguage.JA
    if (!japanese && language != AppLanguage.KO) return en

    Regex("""^File terminée \(100 %\) : (\d+) capture\(s\) analysée\(s\)$""")
        .matchEntire(fr)?.let { match ->
            val count = match.groupValues[1]
            return if (japanese) "キュー完了（100%）：" + count + "件のキャプチャを解析しました"
            else "대기열 완료(100%): 캡처 " + count + "개 분석 완료"
        }
    Regex("""^Capture analysée 100 % \((\d+) héros, (\d+) robot\(s\), (\d+) ressource\(s\)\)$""")
        .matchEntire(fr)?.let { match ->
            val heroes = match.groupValues[1]
            val robots = match.groupValues[2]
            val resources = match.groupValues[3]
            return if (japanese) "キャプチャ解析完了（ヒーロー" + heroes + "人、ロボット" + robots + "体、資源" + resources + "種）"
            else "캡처 분석 완료(영웅 " + heroes + "명, 로봇 " + robots + "개, 자원 " + resources + "종)"
        }
    Regex("""^Confirmation enregistrée : (\d+)/5\.$""").matchEntire(fr)?.let { match ->
        val count = match.groupValues[1]
        return if (japanese) "確認を保存しました：" + count + "/5。" else "확인이 저장되었습니다: " + count + "/5."
    }

    Regex("""^Réforme complète 0→20 : (.+?) aimants \+ (.+?) engrenages de précision\. Ton stock : (.+?) aimants et (.+?) engrenages\.$""")
        .matchEntire(fr)?.let { match ->
            val requiredMagnets = match.groupValues[1]
            val requiredGears = match.groupValues[2]
            val ownedMagnets = match.groupValues[3]
            val ownedGears = match.groupValues[4]
            return if (japanese) "改造0→20の必要数：磁石" + requiredMagnets + "個＋精密ギア" + requiredGears + "個。所持数：磁石" + ownedMagnets + "個、ギア" + ownedGears + "個。"
            else "개조 0→20 필요량: 자석 " + requiredMagnets + "개 + 정밀 기어 " + requiredGears + "개. 보유량: 자석 " + ownedMagnets + "개, 기어 " + ownedGears + "개."
        }

    if (fr.startsWith("Les données locales de « ") &&
        fr.endsWith(" » seront supprimées de cet appareil. Cette action ne supprime aucune sauvegarde distante.")) {
        val profile = fr.removePrefix("Les données locales de « ")
            .removeSuffix(" » seront supprimées de cet appareil. Cette action ne supprime aucune sauvegarde distante.")
        return if (japanese) "「" + profile + "」のローカルデータをこの端末から削除します。リモートバックアップは削除されません。"
        else "이 기기에서 '" + profile + "'의 로컬 데이터를 삭제합니다. 원격 백업은 삭제되지 않습니다."
    }
    if (fr.startsWith("Confirmer que ") && fr.endsWith(" devient R5 ? Ton propre rang passera automatiquement à R4.")) {
        val player = fr.removePrefix("Confirmer que ").removeSuffix(" devient R5 ? Ton propre rang passera automatiquement à R4.")
        return if (japanese) player + "をR5に任命しますか？あなたのランクは自動的にR4になります。"
        else player + "님을 R5로 임명할까요? 내 직급은 자동으로 R4가 됩니다."
    }
    if (fr.startsWith("Transfert effectué. ") && fr.endsWith(" est le nouveau R5.")) {
        val player = fr.removePrefix("Transfert effectué. ").removeSuffix(" est le nouveau R5.")
        return if (japanese) "引き継ぎが完了しました。" + player + "が新しいR5です。"
        else "직책 이전이 완료되었습니다. " + player + "님이 새로운 R5입니다."
    }

    val allianceRequestPrefix = "Compte connecté. Demande envoyée aux R4/R5 de "
    if (fr.startsWith(allianceRequestPrefix) && fr.endsWith(".")) {
        val allianceName = fr.removePrefix(allianceRequestPrefix).removeSuffix(".")
        return if (japanese) "ログインしました。同盟「" + allianceName + "」のR4/R5に申請を送信しました。"
        else "로그인되었습니다. 동맹 '" + allianceName + "'의 R4/R5에게 신청을 보냈습니다."
    }

    val staticMessages = mapOf(
        "Niveau du QG / prison à mesurer" to ("本部／刑務所レベルを測定" to "본부 / 감옥 레벨 측정"),
        "Coûts / prérequis estimés : à confirmer dans le jeu." to ("推定コスト／前提条件：ゲーム内で確認してください。" to "예상 비용 / 선행 조건: 게임에서 확인하세요."),
        "• Objectif bâtiment : niveau maximum actuellement référencé (30)." to ("• 建物目標：現在の資料に記載された最大レベル（30）。" to "• 건물 목표: 현재 자료에 기록된 최대 레벨(30)."),
        "Boîte de réception de l'alliance" to ("同盟の受信箱" to "동맹 받은 편지함"),
        "Seules les annonces diffusées par les R4/R5 apparaissent ici. Elles restent disponibles après fermeture de l'application." to ("R4/R5が全員に配信したお知らせのみ表示されます。アプリを閉じても確認できます。" to "R4/R5가 전체에 공유한 공지만 표시됩니다. 앱을 닫아도 계속 확인할 수 있습니다."),
        "Actualiser les notifications" to ("通知を更新" to "알림 새로고침"),
        "Notifications actualisées." to ("通知を更新しました。" to "알림을 새로고침했습니다."),
        "Aucune annonce diffusée pour le moment." to ("現在、配信されたお知らせはありません。" to "아직 공유된 공지가 없습니다."),
        "NOUVEAU" to ("新着" to "새 알림"),
        "Marquer comme lu" to ("既読にする" to "읽음으로 표시"),
        "Diffuser à tous les membres" to ("全メンバーに配信" to "모든 멤버에게 공유"),
        "Annonce diffusée à tous les membres." to ("全メンバーにお知らせを配信しました。" to "모든 멤버에게 공지를 공유했습니다."),
        "Message conservé dans l'espace officier." to ("役員エリア内にメッセージを保存しました。" to "운영진 공간에 메시지를 저장했습니다."),
    )
    staticMessages[fr]?.let { return if (japanese) it.first else it.second }

    Regex("""^Niveau (\d+)$""").matchEntire(fr)?.let { return (if (japanese) "レベル " else "레벨 ") + it.groupValues[1] }
    Regex("""^Niv\. (\d+)$""").matchEntire(fr)?.let { return (if (japanese) "Lv. " else "레벨 ") + it.groupValues[1] }
    Regex("""^Puissance ([0-9., '\u00A0\u202F]+)$""").matchEntire(fr)?.let { return (if (japanese) "戦力 " else "전투력 ") + it.groupValues[1] }

    val dynamicPrefixes = listOf(
        Triple("Impossible d'ouvrir ce profil : ", "プロフィールを開けません：", "프로필을 열 수 없습니다: "),
        Triple("Synchronisation interrompue : ", "同期が中断されました：", "동기화가 중단되었습니다: "),
        Triple("Suppression impossible : ", "削除できません：", "삭제할 수 없습니다: "),
        Triple("• Prochain objectif bâtiment : niveau ", "• 次の建物目標：レベル ", "• 다음 건물 목표: 레벨 "),
        Triple("Prérequis : ", "前提条件：", "선행 조건: "),
        Triple("• Données de prérequis manquantes pour le niveau ", "• レベルの前提条件データが不足：", "• 다음 레벨의 선행 조건 데이터 누락: "),
        Triple("• Héros à compléter : ", "• 育成が必要なヒーロー：", "• 육성이 필요한 영웅: "),
        Triple("Incertain : ", "不確実：", "불확실: "),
        Triple("Bonus : ", "ボーナス：", "보너스: "),
        Triple("Compétences : ", "スキル：", "스킬: "),
        Triple("Manquants : ", "不足：", "부족: "),
        Triple("Coût : ", "コスト：", "비용: "),
        Triple("Requis : ", "必要数：", "필요량: "),
        Triple("Rôle : ", "役割：", "역할: "),
        Triple("Connecté avec : ", "ログイン中：", "로그인 계정: "),
        Triple("Compte connecté. Demande envoyée aux R4/R5 de ", "ログインしました。同盟のR4/R5に申請を送信しました：", "로그인되었습니다. 동맹 R4/R5에게 요청을 보냈습니다: "),
        Triple("Compte connecté. Profil conservé ; inscription d'alliance impossible : ", "ログインしました。プロフィールは保持されています。同盟登録に失敗しました：", "로그인되었습니다. 프로필은 유지됩니다. 동맹 가입 등록 실패: ")
    )
    dynamicPrefixes.firstOrNull { fr.startsWith(it.first) }?.let { prefix ->
        val suffix = fr.removePrefix(prefix.first)
        val translated = (if (japanese) prefix.second else prefix.third) + suffix
        return when {
            fr.startsWith("Coût : ") -> translated
                .replace(" puces · Manquantes : ", if (japanese) " チップ · 不足：" else " 칩 · 부족: ")
            fr.startsWith("Requis : ") -> translated
                .replace(" · Manquant : ", if (japanese) " · 不足：" else " · 부족: ")
            else -> translated
        }
    }
    return en
}


private fun localizedPriorityDynamicUiText(language: AppLanguage, fr: String, en: String): String {
    val italian = language == AppLanguage.IT
    val staticMessages = mapOf(
        "Niveau du QG / prison à mesurer" to ("Livello QG / prigione da rilevare" to "Уровень штаба / тюрьмы для определения"),
        "Coûts / prérequis estimés : à confirmer dans le jeu." to ("Costi / prerequisiti stimati: da confermare nel gioco." to "Расчётные затраты / требования: подтвердить в игре."),
        "• Objectif bâtiment : niveau maximum actuellement référencé (30)." to ("• Obiettivo edificio: livello massimo attualmente documentato (30)." to "• Цель здания: максимальный уровень, указанный в источниках (30).")
    )
    staticMessages[fr]?.let { return if (italian) it.first else it.second }

    Regex("""^File terminée \(100 %\) : (\d+) capture\(s\) analysée\(s\)$""").matchEntire(fr)?.let {
        val count = it.groupValues[1]
        return if (italian) "Coda completata (100%): analizzate $count acquisizioni"
        else "Очередь завершена (100%): проанализировано снимков: $count"
    }
    Regex("""^Capture analysée 100 % \((\d+) héros, (\d+) robot\(s\), (\d+) ressource\(s\)\)$""").matchEntire(fr)?.let {
        val heroes = it.groupValues[1]
        val robots = it.groupValues[2]
        val resources = it.groupValues[3]
        return if (italian) "Acquisizione analizzata al 100% ($heroes eroi, $robots robot, $resources risorse)"
        else "Снимок проанализирован на 100% (героев: $heroes, роботов: $robots, ресурсов: $resources)"
    }
    Regex("""^Confirmation enregistrée : (\d+)/5\.$""").matchEntire(fr)?.let {
        val count = it.groupValues[1]
        return if (italian) "Conferma registrata: $count/5." else "Подтверждение сохранено: $count/5."
    }
    Regex("""^Réforme complète 0→20 : (.+?) aimants \+ (.+?) engrenages de précision\. Ton stock : (.+?) aimants et (.+?) engrenages\.$""").matchEntire(fr)?.let {
        val requiredMagnets = it.groupValues[1]
        val requiredGears = it.groupValues[2]
        val ownedMagnets = it.groupValues[3]
        val ownedGears = it.groupValues[4]
        return if (italian) "Riforma completa 0→20: $requiredMagnets magneti + $requiredGears ingranaggi di precisione. Scorta: $ownedMagnets magneti e $ownedGears ingranaggi."
        else "Полная модернизация 0→20: магнитов — $requiredMagnets, точных шестерён — $requiredGears. В запасе: магнитов — $ownedMagnets, шестерён — $ownedGears."
    }

    if (fr.startsWith("Les données locales de « ") &&
        fr.endsWith(" » seront supprimées de cet appareil. Cette action ne supprime aucune sauvegarde distante.")) {
        val profile = fr.removePrefix("Les données locales de « ")
            .removeSuffix(" » seront supprimées de cet appareil. Cette action ne supprime aucune sauvegarde distante.")
        return if (italian) "I dati locali di «$profile» verranno eliminati da questo dispositivo. Il backup remoto non verrà eliminato."
        else "Локальные данные профиля «$profile» будут удалены с этого устройства. Удалённая резервная копия не затрагивается."
    }
    if (fr.startsWith("Confirmer que ") && fr.endsWith(" devient R5 ? Ton propre rang passera automatiquement à R4.")) {
        val player = fr.removePrefix("Confirmer que ").removeSuffix(" devient R5 ? Ton propre rang passera automatiquement à R4.")
        return if (italian) "Confermi la nomina di $player a R5? Il tuo grado passerà automaticamente a R4."
        else "Назначить игрока $player на R5? Ваш собственный ранг автоматически изменится на R4."
    }
    if (fr.startsWith("Transfert effectué. ") && fr.endsWith(" est le nouveau R5.")) {
        val player = fr.removePrefix("Transfert effectué. ").removeSuffix(" est le nouveau R5.")
        return if (italian) "Trasferimento completato. $player è il nuovo R5."
        else "Передача полномочий завершена. Новый R5 — $player."
    }
    val allianceRequestPrefix = "Compte connecté. Demande envoyée aux R4/R5 de "
    if (fr.startsWith(allianceRequestPrefix) && fr.endsWith(".")) {
        val allianceName = fr.removePrefix(allianceRequestPrefix).removeSuffix(".")
        return if (italian) "Account connesso. Richiesta inviata agli R4/R5 di $allianceName."
        else "Вход выполнен. Запрос отправлен игрокам R4/R5 альянса $allianceName."
    }

    Regex("""^Niveau (\d+)$""").matchEntire(fr)?.let {
        return (if (italian) "Livello " else "Уровень ") + it.groupValues[1]
    }
    Regex("""^Niv\. (\d+)$""").matchEntire(fr)?.let {
        return (if (italian) "Liv. " else "Уровень ") + it.groupValues[1]
    }
    Regex("""^Puissance ([0-9., '\u00A0\u202F]+)$""").matchEntire(fr)?.let {
        return (if (italian) "Potenza " else "Мощность ") + it.groupValues[1]
    }

    val prefixes = listOf(
        Triple("Impossible d'ouvrir ce profil : ", "Impossibile aprire questo profilo: ", "Не удалось открыть этот профиль: "),
        Triple("Synchronisation interrompue : ", "Sincronizzazione interrotta: ", "Синхронизация прервана: "),
        Triple("Suppression impossible : ", "Impossibile eliminare: ", "Не удалось удалить: "),
        Triple("• Prochain objectif bâtiment : niveau ", "• Prossimo obiettivo edificio: livello ", "• Следующая цель здания: уровень "),
        Triple("Prérequis : ", "Prerequisiti: ", "Требования: "),
        Triple("• Données de prérequis manquantes pour le niveau ", "• Dati dei prerequisiti mancanti per il livello ", "• Нет данных о требованиях для уровня "),
        Triple("• Héros à compléter : ", "• Eroi da completare: ", "• Герои, которых нужно улучшить: "),
        Triple("Incertain : ", "Incerto: ", "Не подтверждено: "),
        Triple("Bonus : ", "Bonus: ", "Бонус: "),
        Triple("Compétences : ", "Abilità: ", "Навыки: "),
        Triple("Manquants : ", "Mancanti: ", "Не хватает: "),
        Triple("Coût : ", "Costo: ", "Стоимость: "),
        Triple("Requis : ", "Richiesti: ", "Требуется: "),
        Triple("Rôle : ", "Ruolo: ", "Роль: "),
        Triple("Connecté avec : ", "Connesso con: ", "Выполнен вход: "),
        Triple("Compte connecté. Demande envoyée aux R4/R5 de ", "Account connesso. Richiesta inviata agli R4/R5 di ", "Вход выполнен. Запрос отправлен игрокам R4/R5 альянса "),
        Triple("Compte connecté. Profil conservé ; inscription d'alliance impossible : ", "Account connesso. Profilo conservato; impossibile registrare l'alleanza: ", "Вход выполнен. Профиль сохранён; не удалось зарегистрировать альянс: ")
    )
    prefixes.firstOrNull { fr.startsWith(it.first) }?.let { prefix ->
        val suffix = fr.removePrefix(prefix.first)
        val localizedSuffix = if (italian) {
            suffix
                .replace("QG", "QG")
                .replace("niveau ", "livello ")
                .replace("attaque", "attacco")
                .replace("dégâts", "danni")
                .replace("fragments", "frammenti")
                .replace("puces", "chip")
                .replace("robots", "robot")
                .replace("robot", "robot")
        } else {
            val robotCountsLocalized = Regex("""(\d+)\s+robots?""").replace(suffix) { match ->
                val count = match.groupValues[1].toIntOrNull() ?: 0
                val lastTwo = count % 100
                val form = when {
                    lastTwo in 11..14 -> "роботов"
                    count % 10 == 1 -> "робот"
                    count % 10 in 2..4 -> "робота"
                    else -> "роботов"
                }
                "${match.groupValues[1]} $form"
            }
            robotCountsLocalized
                .replace("QG", "штаб")
                .replace("niveau ", "уровень ")
                .replace("attaque", "атака")
                .replace("dégâts", "урон")
                .replace("fragments", "фрагментов")
                .replace("puces", "жетонов")
                .replace("robots", "роботы")
                .replace("robot", "робот")
        }
        val translated = (if (italian) prefix.second else prefix.third) + localizedSuffix
        return when {
            fr.startsWith("Coût : ") -> translated
                .replace(" chip · Manquants : ", if (italian) " chip · Mancanti: " else " жетонов · Не хватает: ")
            fr.startsWith("Requis : ") -> translated
                .replace(" · Manquant : ", if (italian) " · Mancante: " else " · Не хватает: ")
            else -> translated
        }
    }
    return fr
}

private fun localizedSecondaryDynamicUiText(language: AppLanguage, fr: String, en: String): String {
    val german = language == AppLanguage.DE
    val chinese = language == AppLanguage.ZH
    fun tr(de: String, tr: String, zh: String) = when {
        german -> de
        chinese -> zh
        else -> tr
    }

    Regex("""^Niveau (\d+)$""").matchEntire(fr)?.let {
        return tr("Stufe ${it.groupValues[1]}", "Seviye ${it.groupValues[1]}", "等级 ${it.groupValues[1]}")
    }
    Regex("""^Niv\. (\d+)$""").matchEntire(fr)?.let {
        return tr("Stufe ${it.groupValues[1]}", "Seviye ${it.groupValues[1]}", "等级 ${it.groupValues[1]}")
    }
    Regex("""^Puissance ([0-9., '\u00A0\u202F]+)$""").matchEntire(fr)?.let {
        return tr("Kampfkraft ${it.groupValues[1]}", "Güç ${it.groupValues[1]}", "战力 ${it.groupValues[1]}")
    }
    Regex("""^File terminée \(100 %\) : (\d+) capture\(s\) analysée\(s\)$""").matchEntire(fr)?.let {
        val count = it.groupValues[1]
        return tr("Warteschlange abgeschlossen (100 %): $count Aufnahmen analysiert",
            "Kuyruk tamamlandı (%100): $count ekran görüntüsü analiz edildi",
            "队列已完成（100%）：已分析 $count 张截图")
    }
    Regex("""^Capture analysée 100 % \((\d+) héros, (\d+) robot\(s\), (\d+) ressource\(s\)\)$""").matchEntire(fr)?.let {
        val heroes = it.groupValues[1]
        val robots = it.groupValues[2]
        val resources = it.groupValues[3]
        return tr("Aufnahme zu 100 % analysiert ($heroes Helden, $robots Roboter, $resources Ressourcen)",
            "Ekran görüntüsü %100 analiz edildi ($heroes kahraman, $robots robot, $resources kaynak)",
            "截图分析完成（英雄 $heroes 名、机器人 $robots 个、资源 $resources 种）")
    }
    Regex("""^Confirmation enregistrée : (\d+)/5\.$""").matchEntire(fr)?.let {
        return tr("Bestätigung gespeichert: ${it.groupValues[1]}/5.",
            "Onay kaydedildi: ${it.groupValues[1]}/5.",
            "确认已保存：${it.groupValues[1]}/5。")
    }
    val static = mapOf(
        "Niveau du QG / prison à mesurer" to tr("HQ-/Gefängnisstufe wird ermittelt", "Karargâh / hapishane seviyesi ölçülecek", "测量总部／监狱等级"),
        "Coûts / prérequis estimés : à confirmer dans le jeu." to tr("Geschätzte Kosten / Voraussetzungen: im Spiel bestätigen.", "Tahmini maliyetler / ön koşullar: oyunda doğrulayın.", "预计消耗／前置条件：请在游戏中确认。"),
        "• Objectif bâtiment : niveau maximum actuellement référencé (30)." to tr("• Gebäudeziel: derzeit dokumentierte Höchststufe (30).", "• Bina hedefi: şu anda kaynaklarda belirtilen en yüksek seviye (30).", "• 建筑目标：目前资料记载的最高等级（30）。")
    )
    static[fr]?.let { return it }

    val prefixes = listOf(
        listOf("Impossible d'ouvrir ce profil : ", "Dieses Profil kann nicht geöffnet werden: ", "Bu profil açılamıyor: ", "无法打开此档案："),
        listOf("Synchronisation interrompue : ", "Synchronisierung unterbrochen: ", "Senkronizasyon kesildi: ", "同步中断："),
        listOf("Suppression impossible : ", "Löschen nicht möglich: ", "Silme başarısız: ", "无法删除："),
        listOf("• Prochain objectif bâtiment : niveau ", "• Nächstes Gebäudeziel: Stufe ", "• Sonraki bina hedefi: seviye ", "• 下一个建筑目标：等级 "),
        listOf("Prérequis : ", "Voraussetzungen: ", "Ön koşullar: ", "前置条件："),
        listOf("• Données de prérequis manquantes pour le niveau ", "• Fehlende Voraussetzungdaten für Stufe ", "• Seviye için eksik ön koşul verileri ", "• 缺少该等级的前置条件数据："),
        listOf("• Héros à compléter : ", "• Zu vervollständigende Helden: ", "• Tamamlanacak kahramanlar: ", "• 需要培养的英雄："),
        listOf("Incertain : ", "Unsicher: ", "Belirsiz: ", "不确定："),
        listOf("Bonus : ", "Bonus: ", "Bonus: ", "加成："),
        listOf("Compétences : ", "Fähigkeiten: ", "Yetenekler: ", "技能："),
        listOf("Manquants : ", "Fehlend: ", "Eksik: ", "缺少："),
        listOf("Coût : ", "Kosten: ", "Maliyet: ", "消耗："),
        listOf("Requis : ", "Benötigt: ", "Gerekli: ", "需要："),
        listOf("Rôle : ", "Rolle: ", "Rol: ", "角色："),
        listOf("Connecté avec : ", "Angemeldet als: ", "Bağlı hesap: ", "登录账号：")
    )
    prefixes.firstOrNull { fr.startsWith(it[0]) }?.let {
        val translatedPrefix = when {
            german -> it[1]
            chinese -> it[3]
            else -> it[2]
        }
        var suffix = fr.removePrefix(it[0])
        val replacements = when {
            german -> listOf(
                "robots" to "Roboter", "robot" to "Roboter", "héros" to "Helden",
                "Héros" to "Helden", "bâtiment" to "Gebäude", "niveau" to "Stufe",
                "attaque" to "Angriff", "dégâts" to "Schaden", "fragments" to "Fragmente",
                "puces" to "Chips", "ressources" to "Ressourcen", "ressource" to "Ressource",
                "Manquantes :" to "Fehlend:", "Manquants :" to "Fehlend:", "Manquant :" to "Fehlend:",
                "Manquantes" to "Fehlend", "Manquants" to "Fehlend", "Manquant" to "Fehlend",
                "QG" to "Hauptquartier"
            )
            chinese -> listOf(
                "robots" to "机器人", "robot" to "机器人", "héros" to "英雄",
                "Héros" to "英雄", "bâtiment" to "建筑", "niveau" to "等级",
                "attaque" to "攻击", "dégâts" to "伤害", "fragments" to "碎片",
                "puces" to "芯片", "ressources" to "资源", "ressource" to "资源",
                "Manquantes : " to "缺少：", "Manquants : " to "缺少：", "Manquant : " to "缺少：",
                "Manquantes :" to "缺少：", "Manquants :" to "缺少：", "Manquant :" to "缺少：",
                "Manquantes" to "缺少", "Manquants" to "缺少", "Manquant" to "缺少",
                "QG" to "总部"
            )
            else -> listOf(
                "robots" to "robotlar", "robot" to "robot", "héros" to "kahramanlar",
                "Héros" to "Kahramanlar", "bâtiment" to "bina", "niveau" to "seviye",
                "attaque" to "saldırı", "dégâts" to "hasar", "fragments" to "parçalar",
                "puces" to "çipler", "ressources" to "kaynaklar", "ressource" to "kaynak",
                "Manquantes :" to "Eksik:", "Manquants :" to "Eksik:", "Manquant :" to "Eksik:",
                "Manquantes" to "Eksik", "Manquants" to "Eksik", "Manquant" to "Eksik",
                "QG" to "Karargâh"
            )
        }
        replacements.forEach { (source, target) -> suffix = suffix.replace(source, target) }
        return translatedPrefix + suffix
    }
    return en
}

internal fun localizedUiText(
    language: AppLanguage,
    fr: String,
    en: String,
    de: String,
    tr: String,
    ru: String,
    zh: String,
    it: String
): String = when (language) {
    AppLanguage.FR -> fr
    AppLanguage.EN -> en
    AppLanguage.DE -> de
    AppLanguage.TR -> tr
    AppLanguage.RU -> ru
    AppLanguage.ZH -> zh
    AppLanguage.IT -> it
    AppLanguage.JA -> mapOf(
        "Choisir la langue" to "言語を選択", "Langue de l’application" to "アプリの言語",
        "Déconnexion" to "ログアウト", "Se déconnecter" to "ログアウト",
        "Confirmer la déconnexion" to "ログアウトの確認",
        "Veux-tu vraiment te déconnecter de ce compte ?" to "このアカウントからログアウトしますか？",
        "Déconnexion effectuée. Tu peux maintenant choisir un autre compte." to "ログアウトしました。別のアカウントを選択できます。",
        "Déconnexion impossible." to "ログアウトできませんでした。",
        "Actualiser" to "更新", "Adresse e-mail" to "メールアドレス",
        "Mot de passe (8 caractères minimum)" to "パスワード（8文字以上）",
        "Pseudo dans Land of Jail" to "Land of Jailのプレイヤー名",
        "Serveur (ex. 311)" to "サーバー（例：311）",
        "Tag de l'alliance" to "同盟タグ", "Ton rang actuel" to "現在のランク",
        "Créer un compte" to "アカウントを作成", "J'ai déjà un compte" to "すでにアカウントを持っています",
        "Renvoyer l'e-mail de confirmation" to "確認メールを再送信",
        "Session actualisée." to "セッションを更新しました。",
        "Actualisation impossible." to "更新できませんでした。",
        "Compte connecté." to "ログインしました。", "Une erreur est survenue." to "エラーが発生しました。",
        "Choisis la langue utilisée dans l’application. Ton choix est enregistré automatiquement sur cet appareil." to "アプリで使用する言語を選択してください。選択はこの端末に自動保存されます。",
        "Compte de connexion" to "ログインアカウント",
        "La déconnexion ne supprime pas tes données de jeu enregistrées sur cet appareil. Tu pourras ensuite te connecter avec un autre compte." to "ログアウトしても、この端末に保存されたゲームデータは削除されません。その後、別のアカウントでログインできます。",
        "Aucun compte connecté. Ouvre la rubrique Alliance pour te connecter ou créer un compte." to "ログイン中のアカウントはありません。同盟の項目からログインまたはアカウントを作成してください。",
        "Se connecter / changer de compte" to "ログイン／アカウントを切り替える",
        "Confirmer" to "確認", "Annuler" to "キャンセル",
        "Héros" to "英雄", "Robots" to "ロボット", "Hangar d’armure de puissance" to "パワーアーマー格納庫",
        "Laboratoire Forticlad" to "Forticlad研究所", "Laboratoire" to "研究所",
        "Centre cosmique" to "宇宙センター", "Donjon" to "ダンジョン",
        "Amélioration d'équipements" to "装備強化", "Ressources" to "資源", "Bâtiments" to "建物",
        "Troupes" to "部隊", "Profil" to "プロフィール", "Légion de Gorilla" to "ゴリラ軍団",
        "Cage d’essai" to "試練の檻", "Conflit cristallin" to "クリスタルクラッシュ",
        "Conquête de sable" to "砂海征服", "Vague de chaos" to "混乱の波",
        "Chasseur d’or" to "ゴールドハンター", "Autre capture" to "その他の画面",
        "Cuisine" to "厨房", "Entrepôt" to "倉庫", "Caserne" to "兵舎",
        "Infirmerie" to "医療所", "Centre de commandement" to "司令センター",
        "Porte" to "門", "Centre des robots" to "ロボットセンター", "Cour" to "中庭",
        "Cellule" to "独房", "Centre de communications" to "通信センター", "Usine" to "工場",
        "Nourriture" to "食料", "Bois" to "木材", "Acier" to "鋼材", "Essence" to "燃料",
        "Diamants" to "ダイヤモンド", "Argent liquide" to "現金", "Carte en or" to "ゴールドカード",
        "Endurance" to "体力", "EXP d'équipement" to "装備EXP",
        "Arme" to "武器", "Armure" to "アーマー", "Casque" to "ヘルメット",
        "Gants" to "手袋", "Bottes" to "ブーツ", "Accessoire" to "アクセサリー",
        "Aucune valeur lue avec certitude ; vérification de la capture nécessaire." to "確実に読み取れた値はありません。画面を確認してください。",
        "Erreur pendant l'analyse OCR." to "OCR解析中にエラーが発生しました。",
        "Profils de jeu" to "ゲームプロフィール",
        "Chaque profil conserve séparément ses héros, robots, ressources, puissance, événements, minuteries et historique. Renomme-les selon le personnage ou le compte pour les retrouver facilement." to "各プロフィールにはヒーロー、ロボット、資源、戦力、イベント、タイマー、履歴が個別に保存されます。キャラクターやアカウントに合わせて名前を変更できます。",
        "Actif" to "使用中",
        "Ouvrir" to "開く",
        "Renommer" to "名前を変更",
        "Supprimer" to "削除",
        "Ajouter un profil" to "プロフィールを追加",
        "Fermer" to "閉じる",
        "Nom du profil" to "プロフィール名",
        "Enregistrer" to "保存",
        "Supprimer ce profil ?" to "このプロフィールを削除しますか？",
        "Objectifs à atteindre" to "達成目標",
        "Priorités calculées depuis les données de ce profil. Les valeurs absentes ou incertaines ne sont jamais considérées comme acquises." to "このプロフィールのデータに基づいて優先目標を計算します。不明または不確かな値は達成済みとして扱いません。",
        "À faire : ouvrir Héros et compléter les champs manquants avec les captures du jeu." to "ヒーロー画面を開き、ゲームのスクリーンショットで不足項目を入力してください。",
        "Inventaire à renseigner" to "インベントリ情報を入力",
        "À faire : importer une capture de l'inventaire pour comparer tes stocks aux prochains coûts." to "インベントリのスクリーンショットを読み込み、所持数と次の強化コストを比較してください。",
        "Profil robot à renseigner" to "ロボットプロフィールを入力",
        "À faire : importer les écrans du robot, de ses bonus et de ses compétences." to "ロボット、ボーナス、スキルの画面を読み込んでください。",
        "Les principales données du profil sont renseignées. Consulte Événements et Conseils pour définir tes prochains objectifs tactiques." to "プロフィールの主要データが入力されています。イベントとアドバイスを確認して、次の戦術目標を決めましょう。",
        "Prison / QG" to "刑務所 / 本部",
        "Catalogue des héros" to "ヒーローカタログ",
        "Progression de ton profil héros" to "ヒーロープロフィールの進行状況",
        "Rechercher un héros" to "ヒーローを検索",
        "Tous" to "すべて",
        "Profils détectés en priorité · Catalogue complet ensuite" to "検出済みプロフィールを優先表示 · その後に全カタログを表示",
        "Profil détecté" to "検出済みプロフィール",
        "Catalogue" to "カタログ",
        "Modifier mon héros" to "ヒーロー情報を編集",
        "Équipement exclusif" to "専用装備",
        "Compétence" to "スキル",
        "Ajouter à mon profil" to "プロフィールに追加",
        "Aucun héros ne correspond à cette recherche." to "検索条件に一致するヒーローはいません。",
        "Robots de ton profil" to "プロフィールのロボット",
        "Mes robots détectés" to "検出されたロボット",
        "Ces fiches reprennent uniquement les données de ton profil. Les conseils du catalogue sont affichés séparément." to "これらのカードにはプロフィールのデータのみを表示します。カタログのアドバイスは別に表示されます。",
        "Modifier" to "編集",
        "Référence : " to "参考：",
        "Données à vérifier sur l’écran du jeu." to "ゲーム画面でデータを確認してください。",
        "Les robots disposent maintenant de leur propre onglet. Renseigne les bonus tels qu’ils apparaissent en jeu ; aucune statistique n’est devinée." to "ロボット専用タブが追加されました。ボーナスはゲーム内の表示どおりに入力してください。統計値を推測することはありません。",
        "Ce nom est déjà utilisé par un autre robot. Choisis un autre nom pour éviter d’écraser sa fiche." to "この名前は別のロボットですでに使用されています。データの上書きを避けるため、別の名前を選んでください。",
        "Enregistrer les modifications" to "変更を保存",
        "Annuler la modification" to "編集をキャンセル",
        "Référentiel des robots" to "ロボットデータベース",
        "Les niveaux et compétences indiqués sont des recommandations communautaires, pas tes données personnelles. Sélectionne un robot pour renseigner son nom ; consulte ses conseils séparément." to "表示されるレベルとスキルはコミュニティの推奨情報であり、個人データではありません。ロボットを選択して名前を入力し、アドバイスは別に確認してください。",
        "Choisir" to "選択",
        "Codes cadeaux Land of Jail" to "Land of Jail ギフトコード",
        "Les codes répertoriés proviennent de sources communautaires. L’application ne les teste pas dans le jeu : leur validité reste à confirmer. « Déjà utilisé » ne signifie pas expiré." to "掲載コードはコミュニティ情報に基づいています。アプリはゲーム内でコードを検証しないため、有効性は未確認です。「使用済み」は期限切れを意味しません。",
        "Récompenses : " to "報酬：",
        "Les codes « à vérifier » ne sont jamais présentés comme actifs. Après saisie dans le jeu, vérifie le message : succès, déjà utilisé ou expiré." to "「要確認」のコードを有効として表示することはありません。ゲームで入力した後、成功・使用済み・期限切れのメッセージを確認してください。",
        "Bureau du directeur" to "所長室",
        "Caserne Shieldbearer" to "シールドベアラー兵舎",
        "Caserne Bomber" to "ボマー兵舎",
        "Caserne Shooter" to "シューター兵舎",
        "Poste médical" to "医療所",
        "Calculateur Forticlad · 8 bâtiments" to "Forticlad計算機 · 8施設",
        "Étapes terminées (0–4)" to "完了ステップ (0–4)",
        "Niveau cible" to "目標レベル",
        "Noyaux Forticlad possédés" to "所持Forticladコア",
        "Noyaux Forticlad avancés possédés" to "所持上級Forticladコア",
        "Noyaux requis" to "必要なコア",
        "Avancés requis" to "必要な上級コア",
        "Arsenal · Équipements de héros" to "兵器庫 · ヒーロー装備",
        "Palier de départ (0–9)" to "開始段階 (0–9)",
        "Palier cible (1–10)" to "目標段階 (1–10)",
        "EXP équipement possédée" to "所持装備EXP",
        "Aimants" to "磁石",
        "Bobines potentielles" to "コイル見込み数",
        "Engrenages de précision (réforme)" to "精密ギア (改造)",
        "Nécessaire pour cette plage" to "この範囲に必要",
        "Renommer le profil" to "プロフィール名を変更",
        "• Niveau du QG / prison à mesurer" to "• 本部／刑務所レベルを測定",
        "À faire : importer une capture du bâtiment principal pour identifier le niveau et calculer la prochaine amélioration." to "次の強化を計算するため、主要施設のスクリーンショットを読み込んでレベルを確認してください。",
        "Prérequis : " to "前提条件：",
        "Coûts / prérequis estimés : à confirmer dans le jeu." to "推定コスト／前提条件：ゲーム内で確認してください。",
        "• Objectif bâtiment : niveau maximum actuellement référencé (30)." to "• 建物目標：現在の資料に記載された最大レベル（30）。",
        "• Inventaire à renseigner" to "• インベントリ情報を入力",
        "• Profil robot à renseigner" to "• ロボットプロフィールを入力",
        "Nom du robot reconnu, niveau non lu explicitement" to "ロボット名を認識しました。レベルは明示的に読み取れていません。",
        "Données détectées à vérifier sur l’écran du jeu." to "検出データをゲーム画面で確認してください。",
        "manquant" to "不足",
        "manquants" to "不足",
        "manquantes" to "不足",
        "Robots · Noyaux I–V" to "ロボット · コア I–V",
        "Planifie les puces de noyau des robots pour les modules Solo, Formation ou Barrière. Le coût affiché est celui d’un module complet du palier choisi." to "ソロ、編成、バリアモジュール用のロボットコアチップを計画します。表示コストは選択した段階のモジュール1個分です。",
        "Solo" to "ソロ",
        "Formation" to "編成",
        "Barrière" to "バリア",
        "Noyau I–V" to "コア I–V",
        "Nombre de modules" to "モジュール数",
        "Puces de noyau possédées" to "所持コアチップ",
        "Laboratoire Forticlad · Hyperalliage" to "Forticlad研究所 · ハイパー合金",
        "Objectifs documentés : débloquer les troupes niveau 11 Bastion, terminer un type de troupe ou les trois types." to "資料に記載された目標：バスティオン部隊レベル11を解放、1種類または3種類すべての部隊を完了。",
        "Débloquer Bastion Niv. 11" to "バスティオン レベル11を解放",
        "1 type de troupe" to "部隊1種類",
        "3 types de troupe" to "部隊3種類",
        "Hyperalliage possédé" to "所持ハイパー合金",
        "Cosmos Hub · Calculateur de satellites" to "Cosmos Hub · 衛星計算機",
        "Calcule les disques de données et pièces planétaires pour les paliers de 10 niveaux. Les coûts R, SR et SSR sont issus des tableaux communautaires XLab ; les niveaux intermédiaires ne sont pas calculés." to "10レベルごとの段階に必要なデータディスクと惑星パーツを計算します。R、SR、SSRのコストはコミュニティのXLab表に基づき、中間レベルは計算しません。",
        "Palier actuel" to "現在の段階",
        "Palier cible" to "目標段階",
        "Disques de données possédés" to "所持データディスク",
        "Pièces planétaires possédées" to "所持惑星パーツ",
        "À réunir pour cette plage" to "この範囲で必要な合計",
        "Disques : " to "ディスク：",
        "Pièces planétaires : " to "惑星パーツ：",
        "Autres systèmes à suivre" to "その他の進行システム",
        "Arsenal" to "兵器庫",
        "Centre cosmique (Cosmos Hub)" to "宇宙センター（Cosmos Hub）",
        "Donjon · Bureau et surveillance" to "ダンジョン · 事務所と監視",
        "Suivi des prisonniers fugitifs et criminels, avec les salles du donjon" to "逃亡者や犯罪者、およびダンジョンの各部屋を管理します。",
        "Station d’énergie Forticlad" to "Forticladエネルギーステーション",
        "Privilèges développeur · Gestion R5" to "開発者権限 · R5管理",
        "Transférer le poste de R5" to "R5の役職を移譲",
        "Choisis un membre déjà R4. Après confirmation, il deviendra R5 et ton compte passera R4." to "すでにR4のメンバーを選択してください。確認後、そのメンバーがR5になり、あなたのアカウントはR4になります。",
        "Liste des R4 actualisée." to "R4メンバー一覧を更新しました。",
        "Chargement des R4 impossible." to "R4メンバーを読み込めません。",
        "Code créé. Transmets-le uniquement aux membres de ton alliance." to "コードを作成しました。同盟メンバーのみに共有してください。",
        "Invitation acceptée. Ton compte a rejoint l'alliance." to "招待を承認しました。アカウントが同盟に参加しました。",
        "Invitation refusée." to "招待を拒否しました。",
        "Confirmer le transfert du R5" to "R5移譲を確認",
        "Transfert effectué. " to "移譲しました。",
        "Transfert impossible." to "移譲できませんでした。",
        "Bug / problème" to "バグ／問題",
        "Nouvelle idée" to "新しいアイデア",
        "Données du jeu" to "ゲームデータ",
        "Interface" to "インターフェース",
        "Performance" to "パフォーマンス",
        "Autre" to "その他",
        "En attente" to "保留中",
        "Acceptée" to "承認済み",
        "Refusée" to "却下",
        "Précisions demandées" to "追加情報待ち",
        "En développement" to "開発中",
        "Installée dans l'application" to "アプリに実装済み",
        "Proposition envoyée. Tu recevras la réponse dans cette rubrique." to "提案を送信しました。回答はこの項目に届きます。",
        "Envoi impossible." to "送信できませんでした。",
        "Réponse enregistrée et visible par le joueur." to "回答を保存しました。プレイヤーに表示されます。",
        "Enregistrement impossible." to "保存できませんでした。",
        "Robots" to "ロボット",
        "Hangar d’armure de puissance" to "パワーアーマー格納庫",
        "Laboratoire" to "研究所",
        "Donjon" to "ダンジョン",
        "Ressources" to "資源",
        "Bâtiments" to "建物",
        "Profil" to "プロフィール",
        "Entrepôt" to "倉庫",
        "Caserne" to "兵舎",
        "Centre de commandement" to "司令センター",
        "Centre des robots" to "ロボットセンター",
        "Cour" to "中庭",
        "Centre de communications" to "通信センター",
        "Usine" to "工場",
        "Bois" to "木材",
        "Acier" to "鋼材",
        "Essence" to "燃料",
        "Argent liquide" to "現金",
        "Carte en or" to "ゴールドカード",
        "EXP d'équipement" to "装備EXP",
        "Armure" to "アーマー",
        "Casque" to "ヘルメット",
        "Bottes" to "ブーツ",
        "Accessoire" to "アクセサリー",
        "Annuler" to "キャンセル",
        "Objets" to "アイテム",
        "Total ressources" to "資源合計",
        "Toutes les catégories" to "すべてのカテゴリ",
        "Recrutement" to "募集",
        "Bienvenue" to "ようこそ",
        "Entraide" to "助け合い",
        "Motivation" to "モチベーション",
        "Cage et règles" to "ケージとルール",
        "Événements" to "イベント",
        "Suggestions de messages" to "メッセージ案",
        "Charger et modifier" to "読み込んで編集",
        "Message personnalisé" to "カスタムメッセージ",
        "Texte à copier" to "コピーするテキスト",
        "Effacer" to "消去",
        "Connecte-toi à ton compte dans l’onglet Compte avant la synchronisation." to "同期する前に、アカウントタブでログインしてください。",
        "Synchronisation terminée. Aucune sauvegarde distante n’a été supprimée." to "同期が完了しました。リモートバックアップは削除されていません。",
        "Espace créé : tu es directement R5, sans validation." to "同盟スペースを作成しました。承認なしでR5に設定されています。",
        "Demande envoyée aux R4/R5 de l'alliance." to "同盟のR4/R5に申請を送信しました。",
        "Création de l'espace R5 impossible. Si l'alliance existe déjà, rejoins-la avec un code d'invitation." to "R5スペースを作成できません。同盟がすでに存在する場合は、招待コードで参加してください。",
        "Demande non envoyée. Vérifie le compte et le tag." to "申請を送信できませんでした。アカウントとタグを確認してください。",
        "Profil enregistré. Connecte-toi pour créer l'espace de l'alliance et devenir R5." to "プロフィールを保存しました。ログインして同盟スペースを作成し、R5になってください。",
        "Profil enregistré. Connecte-toi pour transmettre la demande aux officiers." to "プロフィールを保存しました。ログインして役職者に申請を送信してください。",
        "Chaque niveau comporte 5 étapes. Les coûts par étape proviennent des tableaux GuideLOJ/LOJ Wiki ; le coût du Poste médical sur le dernier palier est estimé à partir du Centre de commande. Vérifie les valeurs en jeu avant de dépenser." to "各レベルは5段階で構成されています。各段階のコストはGuideLOJ/LOJ Wikiの表に基づきます。最終段階の医療所コストは司令センターを参考にした推定値です。使用前にゲーム内で数値を確認してください。",
        "Calcule l’EXP, les aimants et les bobines potentielles pour faire évoluer une pièce de niveau 0 à 200. Le niveau de réforme est suivi séparément." to "装備をレベル0から200に強化するためのEXP、磁石、コイルの必要数を計算します。改造レベルは別に管理されます。",
        "Repère documenté : un satellite SSR du niveau 0 au niveau 90 demande 135 040 disques et 2 140 pièces planétaires selon la somme des paliers publiés." to "資料上の目安：公開された各段階の合計によると、SSR衛星をレベル0から90にするにはデータディスク135,040個と惑星パーツ2,140個が必要です。",
        "Niv. 15 · Équipement héros : EXP, aimants, bobines potentielles et engrenages de précision" to "レベル15 · ヒーロー装備：EXP、磁石、コイル、精密ギア",
        "Niv. 9 · Recherches Logistique, Économie et Militaire" to "レベル9 · 兵站、経済、軍事の研究",
        "Niv. 25 · Armure du prisonnier, données d’armure, modules et noyaux I–V" to "レベル25 · 囚人のアーマー、アーマーデータ、モジュール、コアI～V",
        "Niv. 20 · Satellites, disques de données et puces" to "レベル20 · 衛星、データディスク、チップ",
        "Niv. 30 · Production quotidienne de noyaux Forticlad" to "レベル30 · Forticladコアの日次生産",
        "Niv. 30 · Technologie Forticlad et Hyperalliage pour les troupes" to "レベル30 · 部隊向けForticlad技術とハイパー合金",
        "Déconnexion effectuée." to "ログアウトしました。",
        "Compte connecté. Espace créé : tu es directement R5." to "ログインしました。同盟スペースを作成し、R5に設定されました。",
        "Alliance créée en ligne. Tu es enregistré comme R5." to "オンライン同盟を作成しました。あなたはR5として登録されています。",
        "Création impossible." to "作成できませんでした。",
        "Ton rang d'alliance reste R4. En tant que développeur unique de l'application, tu peux aussi gérer les fonctions R5. Choisis un membre R4 pour lui transférer le poste R5." to "同盟ランクはR4のままです。アプリの唯一の開発者として、R5機能も管理できます。R5の役職を引き継ぐR4メンバーを選択してください。",
        "Création du code impossible." to "コードを作成できませんでした。",
        "Chargement des propositions impossible." to "提案を読み込めませんでした。",
        "Message copié. Tu peux le coller dans le jeu." to "コピーしました。ゲーム内に貼り付けられます。",
            "Des modèles prêts à copier dans le chat du jeu. Tu peux les charger, les modifier et conserver les couleurs BBCode ainsi que les dessins ASCII." to "ゲーム内チャットにそのまま貼り付けられるテンプレートです。読み込み・編集ができ、BBCodeの色やASCIIアートも保持できます。",
        "Copier" to "コピー",
        "Messages importants · R4 / R5" to "重要なお知らせ · R4 / R5",
        "Les R4 et R5 peuvent publier les consignes importantes de l'alliance. Les messages sont conservés dans le cloud et visibles par les membres. Seul le R5 ou le développeur de l'application peut les supprimer." to "R4とR5は同盟の重要な指示を投稿できます。メッセージはクラウドに保存され、メンバーが閲覧できます。削除できるのはR5またはアプリ開発者のみです。",
        "Titre de l'annonce" to "お知らせのタイトル",
        "Catégorie : " to "カテゴリー：",
        "Événement" to "イベント",
        "Guerre" to "戦争",
        "Règles" to "ルール",
        "Général" to "一般",
        "Épingler en haut de la liste" to "リストの先頭に固定",
        "Nouveau message important" to "新しい重要メッセージ",
        "Écris une consigne à conserver…" to "保存する指示を入力…",
        "Charger le message modèle de la Cage" to "檻イベントのテンプレートを読み込む",
        "Enregistrement…" to "保存中…",
        "Enregistrer le message" to "メッセージを保存",
        "Lecture seule : la publication est réservée aux R4 et R5 confirmés par le serveur." to "読み取り専用：投稿できるのはサーバーで確認済みのR4とR5のみです。",
        "Messages actualisés." to "メッセージを更新しました。",
        "Actualiser les messages" to "メッセージを更新",
        "Aucun message enregistré pour le moment." to "保存されたメッセージはまだありません。",
        "Message copié dans le presse-papiers." to "メッセージをクリップボードにコピーしました。",
        "Message désépinglé." to "メッセージの固定を解除しました。",
        "Message épinglé en haut." to "メッセージをリストの先頭に固定しました。",
        "Désépingler" to "固定を解除",
        "Épingler" to "固定",
        "Message supprimé." to "メッセージを削除しました。",
        "Espace Alliance" to "同盟スペース",
        "Ton profil vient de ton compte. Consulte le roster et prépare les événements avec les capacités de tes membres." to "プロフィールはアカウントから取得されます。メンバーの能力を確認し、イベントを準備するには名簿を確認してください。",
        "Roster de l'alliance" to "同盟名簿",
        "Ajouter un membre au roster" to "名簿にメンバーを追加",
        "Demande à un R4/R5 d'ajouter les profils des membres." to "メンバーのプロフィール追加をR4/R5に依頼してください。",
        "Chargement de la liste…" to "リストを読み込み中…",
        "Actualiser depuis le cloud" to "クラウドから更新",
        "Vérification collaborative des profils" to "プロフィールの共同確認",
        "Deux membres distincts valident un profil. Maximum cinq confirmations par version du profil." to "2人の異なるメンバーがプロフィールを確認します。プロフィールの各バージョンにつき最大5件の確認が可能です。",
        "Vérifié" to "確認済み",
        "Profil absent" to "プロフィールなし",
        "Aucun profil synchronisé à vérifier." to "確認できる同期済みプロフィールはありません。",
        "Ta confirmation était déjà enregistrée." to "あなたの確認はすでに登録されています。",
        "Confirmation enregistrée, mais actualisation impossible. Réessaie de recharger la liste." to "確認は登録されましたが、更新できませんでした。リストを再読み込みしてください。",
        "Déjà confirmé par toi" to "あなたは確認済み",
        "Maximum atteint" to "上限に達しました",
        "Confirmer ce profil" to "このプロフィールを確認",
        "Simulateur de performance" to "パフォーマンスシミュレーター",
        "Compare les profils disponibles et propose une répartition des rôles. Les données manquantes ne sont pas inventées." to "利用可能なプロフィールを比較し、役割分担を提案します。不足データは推測しません。",
    )[fr] ?: localizedDynamicUiText(language, fr, en)
    AppLanguage.KO -> mapOf(
        "Choisir la langue" to "언어 선택", "Langue de l’application" to "앱 언어",
        "Déconnexion" to "로그아웃", "Se déconnecter" to "로그아웃",
        "Confirmer la déconnexion" to "로그아웃 확인",
        "Veux-tu vraiment te déconnecter de ce compte ?" to "이 계정에서 로그아웃하시겠습니까?",
        "Déconnexion effectuée. Tu peux maintenant choisir un autre compte." to "로그아웃했습니다. 이제 다른 계정을 선택할 수 있습니다.",
        "Déconnexion impossible." to "로그아웃할 수 없습니다.",
        "Actualiser" to "새로고침", "Adresse e-mail" to "이메일 주소",
        "Mot de passe (8 caractères minimum)" to "비밀번호(8자 이상)",
        "Pseudo dans Land of Jail" to "Land of Jail 게임 닉네임",
        "Serveur (ex. 311)" to "서버(예: 311)",
        "Tag de l'alliance" to "동맹 태그", "Ton rang actuel" to "현재 직급",
        "Créer un compte" to "계정 만들기", "J'ai déjà un compte" to "이미 계정이 있습니다",
        "Renvoyer l'e-mail de confirmation" to "확인 이메일 다시 보내기",
        "Session actualisée." to "세션이 새로고침되었습니다.",
        "Actualisation impossible." to "새로고침할 수 없습니다.",
        "Compte connecté." to "로그인되었습니다.", "Une erreur est survenue." to "오류가 발생했습니다.",
        "Choisis la langue utilisée dans l’application. Ton choix est enregistré automatiquement sur cet appareil." to "앱에서 사용할 언어를 선택하세요. 선택한 언어는 이 기기에 자동 저장됩니다.",
        "Compte de connexion" to "로그인 계정",
        "La déconnexion ne supprime pas tes données de jeu enregistrées sur cet appareil. Tu pourras ensuite te connecter avec un autre compte." to "로그아웃해도 이 기기에 저장된 게임 데이터는 삭제되지 않습니다. 이후 다른 계정으로 로그인할 수 있습니다.",
        "Aucun compte connecté. Ouvre la rubrique Alliance pour te connecter ou créer un compte." to "로그인된 계정이 없습니다. 동맹 메뉴에서 로그인하거나 계정을 만드세요.",
        "Se connecter / changer de compte" to "로그인 / 계정 전환",
        "Confirmer" to "확인", "Annuler" to "취소",
        "Héros" to "영웅", "Robots" to "로봇", "Hangar d’armure de puissance" to "파워 아머 격납고",
        "Laboratoire Forticlad" to "Forticlad 연구소", "Laboratoire" to "연구소",
        "Centre cosmique" to "우주 허브", "Donjon" to "던전",
        "Amélioration d'équipements" to "장비 강화", "Ressources" to "자원", "Bâtiments" to "건물",
        "Troupes" to "병력", "Profil" to "프로필", "Légion de Gorilla" to "고릴라 군단",
        "Cage d’essai" to "시련의 우리", "Conflit cristallin" to "크리스탈 격돌",
        "Conquête de sable" to "모래바다 정복", "Vague de chaos" to "혼란의 파도",
        "Chasseur d’or" to "골드 헌터", "Autre capture" to "기타 화면",
        "Cuisine" to "주방", "Entrepôt" to "창고", "Caserne" to "병영",
        "Infirmerie" to "의무실", "Centre de commandement" to "지휘 센터",
        "Porte" to "문", "Centre des robots" to "로봇 센터", "Cour" to "안뜰",
        "Cellule" to "감방", "Centre de communications" to "통신 센터", "Usine" to "공장",
        "Nourriture" to "식량", "Bois" to "목재", "Acier" to "강철", "Essence" to "연료",
        "Diamants" to "다이아몬드", "Argent liquide" to "현금", "Carte en or" to "골드 카드",
        "Endurance" to "스태미나", "EXP d'équipement" to "장비 경험치",
        "Arme" to "무기", "Armure" to "방어구", "Casque" to "헬멧",
        "Gants" to "장갑", "Bottes" to "부츠", "Accessoire" to "액세서리",
        "Aucune valeur lue avec certitude ; vérification de la capture nécessaire." to "확실하게 읽은 값이 없습니다. 화면을 확인해 주세요.",
        "Erreur pendant l'analyse OCR." to "OCR 분석 중 오류가 발생했습니다.",
        "Profils de jeu" to "게임 프로필",
        "Chaque profil conserve séparément ses héros, robots, ressources, puissance, événements, minuteries et historique. Renomme-les selon le personnage ou le compte pour les retrouver facilement." to "각 프로필에는 영웅, 로봇, 자원, 전투력, 이벤트, 타이머 및 기록이 별도로 저장됩니다. 캐릭터나 계정에 맞게 이름을 변경할 수 있습니다.",
        "Actif" to "사용 중",
        "Ouvrir" to "열기",
        "Renommer" to "이름 변경",
        "Supprimer" to "삭제",
        "Ajouter un profil" to "프로필 추가",
        "Fermer" to "닫기",
        "Nom du profil" to "프로필 이름",
        "Enregistrer" to "저장",
        "Supprimer ce profil ?" to "이 프로필을 삭제하시겠습니까?",
        "Objectifs à atteindre" to "달성 목표",
        "Priorités calculées depuis les données de ce profil. Les valeurs absentes ou incertaines ne sont jamais considérées comme acquises." to "이 프로필의 데이터를 바탕으로 우선 목표를 계산합니다. 누락되거나 불확실한 값은 완료된 것으로 처리하지 않습니다.",
        "À faire : ouvrir Héros et compléter les champs manquants avec les captures du jeu." to "영웅 화면을 열고 게임 스크린샷으로 누락된 항목을 입력하세요.",
        "Inventaire à renseigner" to "인벤토리 정보 입력",
        "À faire : importer une capture de l'inventaire pour comparer tes stocks aux prochains coûts." to "인벤토리 스크린샷을 가져와 보유량과 다음 업그레이드 비용을 비교하세요.",
        "Profil robot à renseigner" to "로봇 프로필 입력",
        "À faire : importer les écrans du robot, de ses bonus et de ses compétences." to "로봇, 보너스 및 스킬 화면을 가져오세요.",
        "Les principales données du profil sont renseignées. Consulte Événements et Conseils pour définir tes prochains objectifs tactiques." to "프로필의 주요 데이터가 입력되었습니다. 이벤트와 조언을 확인해 다음 전술 목표를 정하세요.",
        "Prison / QG" to "감옥 / 본부",
        "Catalogue des héros" to "영웅 카탈로그",
        "Progression de ton profil héros" to "영웅 프로필 진행 상황",
        "Rechercher un héros" to "영웅 검색",
        "Tous" to "전체",
        "Profils détectés en priorité · Catalogue complet ensuite" to "감지된 프로필 우선 표시 · 이후 전체 카탈로그 표시",
        "Profil détecté" to "감지된 프로필",
        "Catalogue" to "카탈로그",
        "Modifier mon héros" to "내 영웅 수정",
        "Équipement exclusif" to "전용 장비",
        "Compétence" to "스킬",
        "Ajouter à mon profil" to "내 프로필에 추가",
        "Aucun héros ne correspond à cette recherche." to "검색과 일치하는 영웅이 없습니다.",
        "Robots de ton profil" to "내 프로필 로봇",
        "Mes robots détectés" to "감지된 내 로봇",
        "Ces fiches reprennent uniquement les données de ton profil. Les conseils du catalogue sont affichés séparément." to "이 카드에는 프로필 데이터만 표시됩니다. 카탈로그 조언은 별도로 표시됩니다.",
        "Modifier" to "수정",
        "Référence : " to "참고:",
        "Données à vérifier sur l’écran du jeu." to "게임 화면에서 데이터를 확인하세요.",
        "Les robots disposent maintenant de leur propre onglet. Renseigne les bonus tels qu’ils apparaissent en jeu ; aucune statistique n’est devinée." to "로봇 전용 탭이 추가되었습니다. 보너스는 게임에 표시된 그대로 입력하세요. 통계는 추측하지 않습니다.",
        "Ce nom est déjà utilisé par un autre robot. Choisis un autre nom pour éviter d’écraser sa fiche." to "이 이름은 다른 로봇이 이미 사용 중입니다. 데이터를 덮어쓰지 않도록 다른 이름을 선택하세요.",
        "Enregistrer les modifications" to "변경 사항 저장",
        "Annuler la modification" to "수정 취소",
        "Référentiel des robots" to "로봇 데이터베이스",
        "Les niveaux et compétences indiqués sont des recommandations communautaires, pas tes données personnelles. Sélectionne un robot pour renseigner son nom ; consulte ses conseils séparément." to "표시된 레벨과 스킬은 커뮤니티 추천이며 개인 데이터가 아닙니다. 로봇을 선택해 이름을 입력하고 조언은 별도로 확인하세요.",
        "Choisir" to "선택",
        "Codes cadeaux Land of Jail" to "Land of Jail 선물 코드",
        "Les codes répertoriés proviennent de sources communautaires. L’application ne les teste pas dans le jeu : leur validité reste à confirmer. « Déjà utilisé » ne signifie pas expiré." to "등록된 코드는 커뮤니티 출처를 기반으로 합니다. 앱은 게임에서 코드를 테스트하지 않으므로 유효성은 확인되지 않았습니다. '이미 사용함'은 만료를 뜻하지 않습니다.",
        "Récompenses : " to "보상:",
        "Les codes « à vérifier » ne sont jamais présentés comme actifs. Après saisie dans le jeu, vérifie le message : succès, déjà utilisé ou expiré." to "'확인 필요' 코드는 활성 코드로 표시하지 않습니다. 게임에 입력한 뒤 성공, 이미 사용함 또는 만료 메시지를 확인하세요.",
        "Bureau du directeur" to "소장실",
        "Caserne Shieldbearer" to "실드베어러 막사",
        "Caserne Bomber" to "폭격병 막사",
        "Caserne Shooter" to "슈터 막사",
        "Poste médical" to "의료소",
        "Calculateur Forticlad · 8 bâtiments" to "Forticlad 계산기 · 건물 8개",
        "Étapes terminées (0–4)" to "완료 단계 (0–4)",
        "Niveau cible" to "목표 레벨",
        "Noyaux Forticlad possédés" to "보유 Forticlad 코어",
        "Noyaux Forticlad avancés possédés" to "보유 고급 Forticlad 코어",
        "Noyaux requis" to "필요 코어",
        "Avancés requis" to "필요 고급 코어",
        "Arsenal · Équipements de héros" to "무기고 · 영웅 장비",
        "Palier de départ (0–9)" to "시작 단계 (0–9)",
        "Palier cible (1–10)" to "목표 단계 (1–10)",
        "EXP équipement possédée" to "보유 장비 경험치",
        "Aimants" to "자석",
        "Bobines potentielles" to "예상 코일",
        "Engrenages de précision (réforme)" to "정밀 기어 (개조)",
        "Nécessaire pour cette plage" to "이 구간에 필요한 양",
        "Renommer le profil" to "프로필 이름 변경",
        "• Niveau du QG / prison à mesurer" to "• 본부 / 감옥 레벨 측정",
        "À faire : importer une capture du bâtiment principal pour identifier le niveau et calculer la prochaine amélioration." to "다음 업그레이드를 계산하려면 주요 건물 스크린샷을 가져와 레벨을 확인하세요.",
        "Prérequis : " to "선행 조건: ",
        "Coûts / prérequis estimés : à confirmer dans le jeu." to "예상 비용 / 선행 조건: 게임에서 확인하세요.",
        "• Objectif bâtiment : niveau maximum actuellement référencé (30)." to "• 건물 목표: 현재 자료에 기록된 최대 레벨(30).",
        "• Inventaire à renseigner" to "• 인벤토리 정보 입력",
        "• Profil robot à renseigner" to "• 로봇 프로필 입력",
        "Nom du robot reconnu, niveau non lu explicitement" to "로봇 이름을 인식했지만 레벨은 명확히 읽지 못했습니다.",
        "Données détectées à vérifier sur l’écran du jeu." to "감지된 데이터는 게임 화면에서 확인하세요.",
        "manquant" to "부족",
        "manquants" to "부족",
        "manquantes" to "부족",
        "Robots · Noyaux I–V" to "로봇 · 코어 I–V",
        "Planifie les puces de noyau des robots pour les modules Solo, Formation ou Barrière. Le coût affiché est celui d’un module complet du palier choisi." to "솔로, 편성 또는 방벽 모듈용 로봇 코어 칩을 계획하세요. 표시된 비용은 선택한 단계의 모듈 1개 기준입니다.",
        "Solo" to "솔로",
        "Formation" to "편성",
        "Barrière" to "방벽",
        "Noyau I–V" to "코어 I–V",
        "Nombre de modules" to "모듈 수",
        "Puces de noyau possédées" to "보유 코어 칩",
        "Laboratoire Forticlad · Hyperalliage" to "Forticlad 연구소 · 하이퍼 합금",
        "Objectifs documentés : débloquer les troupes niveau 11 Bastion, terminer un type de troupe ou les trois types." to "기록된 목표: 바스티온 11레벨 병력 해제, 한 종류 또는 세 종류 병력 완료.",
        "Débloquer Bastion Niv. 11" to "바스티온 레벨 11 해제",
        "1 type de troupe" to "병력 유형 1개",
        "3 types de troupe" to "병력 유형 3개",
        "Hyperalliage possédé" to "보유 하이퍼 합금",
        "Cosmos Hub · Calculateur de satellites" to "Cosmos Hub · 위성 계산기",
        "Calcule les disques de données et pièces planétaires pour les paliers de 10 niveaux. Les coûts R, SR et SSR sont issus des tableaux communautaires XLab ; les niveaux intermédiaires ne sont pas calculés." to "10레벨 구간별 데이터 디스크와 행성 부품을 계산합니다. R, SR, SSR 비용은 커뮤니티 XLab 표를 기준으로 하며 중간 레벨은 계산하지 않습니다.",
        "Palier actuel" to "현재 단계",
        "Palier cible" to "목표 단계",
        "Disques de données possédés" to "보유 데이터 디스크",
        "Pièces planétaires possédées" to "보유 행성 부품",
        "À réunir pour cette plage" to "이 구간에 필요한 수량",
        "Disques : " to "디스크: ",
        "Pièces planétaires : " to "행성 부품: ",
        "Autres systèmes à suivre" to "기타 진행 시스템",
        "Arsenal" to "무기고",
        "Centre cosmique (Cosmos Hub)" to "우주 센터(Cosmos Hub)",
        "Donjon · Bureau et surveillance" to "던전 · 사무실 및 감시",
        "Suivi des prisonniers fugitifs et criminels, avec les salles du donjon" to "탈옥수와 범죄자 및 던전 방을 관리합니다.",
        "Station d’énergie Forticlad" to "Forticlad 에너지 스테이션",
        "Privilèges développeur · Gestion R5" to "개발자 권한 · R5 관리",
        "Transférer le poste de R5" to "R5 직책 이전",
        "Choisis un membre déjà R4. Après confirmation, il deviendra R5 et ton compte passera R4." to "이미 R4인 멤버를 선택하세요. 확인 후 해당 멤버가 R5가 되고 계정은 R4로 변경됩니다.",
        "Liste des R4 actualisée." to "R4 목록이 업데이트되었습니다.",
        "Chargement des R4 impossible." to "R4 멤버를 불러올 수 없습니다.",
        "Code créé. Transmets-le uniquement aux membres de ton alliance." to "코드가 생성되었습니다. 동맹원에게만 전달하세요.",
        "Invitation acceptée. Ton compte a rejoint l'alliance." to "초대를 수락했습니다. 계정이 동맹에 가입했습니다.",
        "Invitation refusée." to "초대를 거절했습니다.",
        "Confirmer le transfert du R5" to "R5 이전 확인",
        "Transfert effectué. " to "이전 완료: ",
        "Transfert impossible." to "이전할 수 없습니다.",
        "Bug / problème" to "버그 / 문제",
        "Nouvelle idée" to "새 아이디어",
        "Données du jeu" to "게임 데이터",
        "Interface" to "인터페이스",
        "Performance" to "성능",
        "Autre" to "기타",
        "En attente" to "대기 중",
        "Acceptée" to "수락됨",
        "Refusée" to "거절됨",
        "Précisions demandées" to "추가 정보 요청됨",
        "En développement" to "개발 중",
        "Installée dans l'application" to "앱에 적용됨",
        "Proposition envoyée. Tu recevras la réponse dans cette rubrique." to "제안이 전송되었습니다. 답변은 이 항목에서 확인할 수 있습니다.",
        "Envoi impossible." to "전송할 수 없습니다。",
        "Réponse enregistrée et visible par le joueur." to "답변이 저장되어 플레이어에게 표시됩니다.",
        "Enregistrement impossible." to "저장할 수 없습니다.",
        "Robots" to "로봇",
        "Hangar d’armure de puissance" to "파워 아머 격납고",
        "Laboratoire" to "연구소",
        "Donjon" to "던전",
        "Ressources" to "자원",
        "Bâtiments" to "건물",
        "Profil" to "프로필",
        "Entrepôt" to "창고",
        "Caserne" to "병영",
        "Centre de commandement" to "지휘 센터",
        "Centre des robots" to "로봇 센터",
        "Cour" to "안뜰",
        "Centre de communications" to "통신 센터",
        "Usine" to "공장",
        "Bois" to "목재",
        "Acier" to "강철",
        "Essence" to "연료",
        "Argent liquide" to "현금",
        "Carte en or" to "골드 카드",
        "EXP d'équipement" to "장비 경험치",
        "Armure" to "방어구",
        "Casque" to "헬멧",
        "Bottes" to "부츠",
        "Accessoire" to "액세서리",
        "Annuler" to "취소",
        "Objets" to "아이템",
        "Total ressources" to "자원 총합",
        "Toutes les catégories" to "모든 카테고리",
        "Recrutement" to "모집",
        "Bienvenue" to "환영합니다",
        "Entraide" to "상호 지원",
        "Motivation" to "동기 부여",
        "Cage et règles" to "케이지 및 규칙",
        "Événements" to "이벤트",
        "Suggestions de messages" to "메시지 제안",
        "Charger et modifier" to "불러와서 수정",
        "Message personnalisé" to "사용자 지정 메시지",
        "Texte à copier" to "복사할 텍스트",
        "Effacer" to "지우기",
        "Connecte-toi à ton compte dans l’onglet Compte avant la synchronisation." to "동기화하기 전에 계정 탭에서 로그인하세요.",
        "Synchronisation terminée. Aucune sauvegarde distante n’a été supprimée." to "동기화가 완료되었습니다. 원격 백업은 삭제되지 않았습니다.",
        "Espace créé : tu es directement R5, sans validation." to "동맹 공간이 생성되었습니다. 승인 없이 바로 R5가 되었습니다.",
        "Demande envoyée aux R4/R5 de l'alliance." to "동맹의 R4/R5에게 요청을 보냈습니다.",
        "Création de l'espace R5 impossible. Si l'alliance existe déjà, rejoins-la avec un code d'invitation." to "R5 공간을 만들 수 없습니다. 동맹이 이미 있다면 초대 코드로 가입하세요.",
        "Demande non envoyée. Vérifie le compte et le tag." to "요청을 보내지 못했습니다. 계정과 태그를 확인하세요.",
        "Profil enregistré. Connecte-toi pour créer l'espace de l'alliance et devenir R5." to "프로필이 저장되었습니다. 로그인하여 동맹 공간을 만들고 R5가 되세요.",
        "Profil enregistré. Connecte-toi pour transmettre la demande aux officiers." to "프로필이 저장되었습니다. 로그인하여 운영진에게 요청을 전달하세요.",
        "Chaque niveau comporte 5 étapes. Les coûts par étape proviennent des tableaux GuideLOJ/LOJ Wiki ; le coût du Poste médical sur le dernier palier est estimé à partir du Centre de commande. Vérifie les valeurs en jeu avant de dépenser." to "각 레벨은 5단계로 구성됩니다. 단계별 비용은 GuideLOJ/LOJ Wiki 표를 기준으로 합니다. 마지막 단계의 의료소 비용은 지휘 센터를 바탕으로 추정한 값입니다. 사용하기 전에 게임에서 수치를 확인하세요.",
        "Calcule l’EXP, les aimants et les bobines potentielles pour faire évoluer une pièce de niveau 0 à 200. Le niveau de réforme est suivi séparément." to "장비를 레벨 0에서 200으로 강화하는 데 필요한 경험치, 자석, 코일을 계산합니다. 개조 레벨은 별도로 관리합니다.",
        "Repère documenté : un satellite SSR du niveau 0 au niveau 90 demande 135 040 disques et 2 140 pièces planétaires selon la somme des paliers publiés." to "자료 기준: 공개된 단계별 비용을 합산하면 SSR 위성을 레벨 0에서 90까지 올리는 데 데이터 디스크 135,040개와 행성 부품 2,140개가 필요합니다.",
        "Niv. 15 · Équipement héros : EXP, aimants, bobines potentielles et engrenages de précision" to "레벨 15 · 영웅 장비: 경험치, 자석, 코일, 정밀 기어",
        "Niv. 9 · Recherches Logistique, Économie et Militaire" to "레벨 9 · 군수, 경제, 군사 연구",
        "Niv. 25 · Armure du prisonnier, données d’armure, modules et noyaux I–V" to "레벨 25 · 죄수 아머, 아머 데이터, 모듈, 코어 I~V",
        "Niv. 20 · Satellites, disques de données et puces" to "레벨 20 · 위성, 데이터 디스크, 칩",
        "Niv. 30 · Production quotidienne de noyaux Forticlad" to "레벨 30 · Forticlad 코어 일일 생산",
        "Niv. 30 · Technologie Forticlad et Hyperalliage pour les troupes" to "레벨 30 · 부대용 Forticlad 기술 및 초합금",
        "Déconnexion effectuée." to "로그아웃되었습니다.",
        "Compte connecté. Espace créé : tu es directement R5." to "로그인되었습니다. 동맹 공간이 생성되었으며 바로 R5가 되었습니다.",
        "Alliance créée en ligne. Tu es enregistré comme R5." to "온라인 동맹이 생성되었습니다. R5로 등록되었습니다.",
        "Création impossible." to "생성할 수 없습니다.",
        "Ton rang d'alliance reste R4. En tant que développeur unique de l'application, tu peux aussi gérer les fonctions R5. Choisis un membre R4 pour lui transférer le poste R5." to "동맹 직급은 R4로 유지됩니다. 앱의 유일한 개발자로서 R5 기능도 관리할 수 있습니다. R5 직책을 넘길 R4 멤버를 선택하세요.",
        "Création du code impossible." to "코드를 생성할 수 없습니다.",
        "Chargement des propositions impossible." to "제안 목록을 불러올 수 없습니다.",
        "Message copié. Tu peux le coller dans le jeu." to "복사했습니다. 게임에 붙여넣을 수 있습니다.",
        "Des modèles prêts à copier dans le chat du jeu. Tu peux les charger, les modifier et conserver les couleurs BBCode ainsi que les dessins ASCII." to "게임 채팅에 바로 복사해 사용할 수 있는 템플릿입니다. 불러오고 수정할 수 있으며 BBCode 색상과 ASCII 그림도 유지됩니다.",
        "Copier" to "복사",
        "Messages importants · R4 / R5" to "중요 메시지 · R4 / R5",
        "Les R4 et R5 peuvent publier les consignes importantes de l'alliance. Les messages sont conservés dans le cloud et visibles par les membres. Seul le R5 ou le développeur de l'application peut les supprimer." to "R4와 R5는 동맹의 중요 지침을 게시할 수 있습니다. 메시지는 클라우드에 저장되어 모든 멤버가 볼 수 있습니다. R5 또는 앱 개발자만 삭제할 수 있습니다.",
        "Titre de l'annonce" to "공지 제목",
        "Catégorie : " to "카테고리: ",
        "Événement" to "이벤트",
        "Guerre" to "전쟁",
        "Règles" to "규칙",
        "Général" to "일반",
        "Épingler en haut de la liste" to "목록 맨 위에 고정",
        "Nouveau message important" to "새 중요 공지",
        "Écris une consigne à conserver…" to "보관할 지침을 작성하세요…",
        "Charger le message modèle de la Cage" to "케이지 템플릿 불러오기",
        "Enregistrement…" to "저장 중…",
        "Enregistrer le message" to "메시지 저장",
        "Lecture seule : la publication est réservée aux R4 et R5 confirmés par le serveur." to "읽기 전용: 서버에서 확인된 R4와 R5만 게시할 수 있습니다.",
        "Messages actualisés." to "메시지가 업데이트되었습니다.",
        "Actualiser les messages" to "메시지 새로고침",
        "Aucun message enregistré pour le moment." to "저장된 메시지가 아직 없습니다.",
        "Message copié dans le presse-papiers." to "메시지를 클립보드에 복사했습니다.",
        "Message désépinglé." to "메시지 고정이 해제되었습니다.",
        "Message épinglé en haut." to "메시지가 목록 맨 위에 고정되었습니다.",
        "Désépingler" to "고정 해제",
        "Épingler" to "고정",
        "Message supprimé." to "메시지가 삭제되었습니다.",
        "Espace Alliance" to "동맹 공간",
        "Ton profil vient de ton compte. Consulte le roster et prépare les événements avec les capacités de tes membres." to "프로필은 계정에서 가져옵니다. 멤버의 능력을 확인하고 이벤트를 준비하려면 명단을 확인하세요.",
        "Roster de l'alliance" to "동맹 명단",
        "Ajouter un membre au roster" to "명단에 멤버 추가",
        "Demande à un R4/R5 d'ajouter les profils des membres." to "멤버 프로필 추가를 R4/R5에게 요청하세요.",
        "Chargement de la liste…" to "목록 불러오는 중…",
        "Actualiser depuis le cloud" to "클라우드에서 새로고침",
        "Vérification collaborative des profils" to "프로필 공동 확인",
        "Deux membres distincts valident un profil. Maximum cinq confirmations par version du profil." to "서로 다른 두 명의 멤버가 프로필을 확인합니다. 프로필 버전당 최대 5회 확인할 수 있습니다.",
        "Vérifié" to "확인됨",
        "Profil absent" to "프로필 없음",
        "Aucun profil synchronisé à vérifier." to "확인할 동기화 프로필이 없습니다.",
        "Ta confirmation était déjà enregistrée." to "이미 확인이 등록되어 있습니다.",
        "Confirmation enregistrée, mais actualisation impossible. Réessaie de recharger la liste." to "확인은 등록되었지만 새로고침에 실패했습니다. 목록을 다시 불러오세요.",
        "Déjà confirmé par toi" to "내가 이미 확인함",
        "Maximum atteint" to "최대 횟수 도달",
        "Confirmer ce profil" to "이 프로필 확인",
        "Simulateur de performance" to "성능 시뮬레이터",
        "Compare les profils disponibles et propose une répartition des rôles. Les données manquantes ne sont pas inventées." to "사용 가능한 프로필을 비교하고 역할 분배를 제안합니다. 누락된 데이터는 추측하지 않습니다.",
    )[fr] ?: localizedDynamicUiText(language, fr, en)
}




internal fun localizedCaptureCategory(language: AppLanguage, raw: String): String {
    val key = raw.lowercase()
    if (language == AppLanguage.IT) return when (key) {
        "heros", "heroes" -> "Eroi"
        "robots" -> "Robot"
        "power_armor" -> "Hangar armature potenziate"
        "forticlad_lab" -> "Laboratorio Forticlad"
        "lab" -> "Laboratorio"
        "cosmos_hub" -> "Centro cosmico"
        "dungeon" -> "Prigione"
        "equipements", "equipment", "gear" -> "Miglioramento equipaggiamento"
        "ressources", "resources" -> "Risorse"
        "batiments", "buildings" -> "Edifici"
        "troupes", "troops" -> "Truppe"
        "profil", "profile" -> "Profilo"
        "gorilla_legion" -> "Legione dei Gorilla"
        "trial_cage" -> "Gabbia di prova"
        "crystal_clash" -> "Scontro cristallino"
        "sandsea_conquest" -> "Conquista del Mare di Sabbia"
        "svs" -> "SvS"
        "turmoil_surge" -> "Ondata di caos"
        "gold_hunter" -> "Cacciatore d'oro"
        else -> "Altra schermata"
    }
    return when (key) {
        "heros", "heroes" -> localizedUiText(language, "Héros", "Heroes", "Helden", "Kahramanlar", "Герои", "英雄", "Eroi")
        "robots" -> localizedUiText(language, "Robots", "Robots", "Roboter", "Robotlar", "Роботы", "机器人", "Robot")
        "power_armor" -> localizedUiText(language, "Hangar d’armure de puissance", "Power Armor Hangar", "Power-Armor-Hangar", "Güç Zırhı Hangarı", "Ангар силовой брони", "动力装甲机库", "Hangar delle armature potenziate")
        "forticlad_lab" -> localizedUiText(language, "Laboratoire Forticlad", "Forticlad Lab", "Forticlad-Labor", "Forticlad Laboratuvarı", "Лаборатория Forticlad", "Forticlad 实验室", "Laboratorio Forticlad")
        "lab" -> localizedUiText(language, "Laboratoire", "Lab", "Labor", "Laboratuvar", "Лаборатория", "实验室", "Laboratorio")
        "cosmos_hub" -> localizedUiText(language, "Centre cosmique", "Cosmos Hub", "Kosmos-Zentrum", "Kozmos Merkezi", "Космический центр", "宇宙中心", "Centro cosmico")
        "dungeon" -> localizedUiText(language, "Donjon", "Dungeon", "Verlies", "Zindan", "Подземелье", "地牢", "Prigione")
        "equipements", "equipment", "gear" -> localizedUiText(language, "Amélioration d'équipements", "Equipment upgrades", "Ausrüstungsverbesserung", "Ekipman geliştirme", "Улучшение снаряжения", "装备升级", "Miglioramento equipaggiamento")
        "ressources", "resources" -> localizedUiText(language, "Ressources", "Resources", "Ressourcen", "Kaynaklar", "Ресурсы", "资源", "Risorse")
        "batiments", "buildings" -> localizedUiText(language, "Bâtiments", "Buildings", "Gebäude", "Binalar", "Здания", "建筑", "Edifici")
        "troupes", "troops" -> localizedUiText(language, "Troupes", "Troops", "Truppen", "Birlikler", "Войска", "部队", "Truppe")
        "profil", "profile" -> localizedUiText(language, "Profil", "Profile", "Profil", "Profil", "Профиль", "个人资料", "Profilo")
        "gorilla_legion" -> localizedUiText(language, "Légion de Gorilla", "Gorilla Legion", "Gorilla-Legion", "Goril Lejyonu", "Легион горилл", "大猩猩军团", "Legione dei Gorilla")
        "trial_cage" -> localizedUiText(language, "Cage d’essai", "Trial Cage", "Prüfungskäfig", "Deneme Kafesi", "Испытательная клетка", "试炼笼", "Gabbia di prova")
        "crystal_clash" -> localizedUiText(language, "Conflit cristallin", "Crystal Clash", "Kristallkonflikt", "Kristal Çatışması", "Кристальная битва", "水晶冲突", "Scontro cristallino")
        "sandsea_conquest" -> localizedUiText(language, "Conquête de sable", "Sandsea Conquest", "Sandmeer-Eroberung", "Kum Denizi Fethi", "Покорение песчаного моря", "沙海征服", "Conquista del Mare di Sabbia")
        "svs" -> "SvS"
        "turmoil_surge" -> localizedUiText(language, "Vague de chaos", "Turmoil Surge", "Chaoswelle", "Kaos Dalgası", "Волна хаоса", "混乱浪潮", "Ondata di caos")
        "gold_hunter" -> localizedUiText(language, "Chasseur d’or", "Gold Hunter", "Goldjäger", "Altın Avcısı", "Золотой охотник", "黄金猎人", "Cacciatore d'oro")
        else -> localizedUiText(language, "Autre capture", "Other capture", "Andere Aufnahme", "Diğer yakalama", "Другая запись", "其他截图", "Altra schermata")
    }
}

internal fun localizedBuildingName(language: AppLanguage, id: String): String = when (id.lowercase()) {
    "kitchen" -> localizedUiText(language, "Cuisine", "Kitchen", "Küche", "Mutfak", "Кухня", "厨房", "Cucina")
    "warehouse" -> localizedUiText(language, "Entrepôt", "Warehouse", "Lager", "Depo", "Склад", "仓库", "Magazzino")
    "barracks" -> localizedUiText(language, "Caserne", "Barracks", "Kaserne", "Kışla", "Казармы", "兵营", "Caserma")
    "infirmary" -> localizedUiText(language, "Infirmerie", "Infirmary", "Krankenstation", "Revir", "Медпункт", "医疗站", "Infermeria")
    "command_center" -> localizedUiText(language, "Centre de commandement", "Command Center", "Kommandozentrum", "Komuta Merkezi", "Командный центр", "指挥中心", "Centro di comando")
    "gate" -> localizedUiText(language, "Porte", "Gate", "Tor", "Kapı", "Ворота", "大门", "Cancello")
    "robot_center" -> localizedUiText(language, "Centre des robots", "Robot Center", "Roboterzentrum", "Robot Merkezi", "Центр роботов", "机器人中心", "Centro robot")
    "utility_room" -> localizedUiText(language, "Local technique", "Utility Room", "Versorgungsraum", "Teknik oda", "Техническое помещение", "设备室", "Locale tecnico")
    "guard_room" -> localizedUiText(language, "Salle de garde", "Guard Room", "Wachraum", "Nöbetçi odası", "Караульное помещение", "警卫室", "Sala di guardia")
    "medical_station" -> localizedUiText(language, "Poste médical", "Medical Station", "Sanitätsstation", "Sağlık istasyonu", "Медицинский пункт", "医疗站", "Postazione medica")
    "shower_room" -> localizedUiText(language, "Douches", "Shower Room", "Duschraum", "Duş odası", "Душевая", "淋浴室", "Docce")
    "playground" -> localizedUiText(language, "Terrain de jeu", "Playground", "Spielplatz", "Oyun alanı", "Игровая площадка", "游乐场", "Parco giochi")
    "laundry" -> localizedUiText(language, "Buanderie", "Laundry", "Wäscherei", "Çamaşırhane", "Прачечная", "洗衣房", "Lavanderia")
    "inventory" -> localizedUiText(language, "Réserve", "Inventory", "Lagerbestand", "Envanter", "Складские запасы", "库存", "Inventario")
    "wardens_office" -> localizedUiText(language, "Bureau du directeur", "Warden's Office", "Direktionsbüro", "Müdür ofisi", "Кабинет начальника", "典狱长办公室", "Ufficio del direttore")
    "lab" -> localizedUiText(language, "Laboratoire", "Lab", "Labor", "Laboratuvar", "Лаборатория", "实验室", "Laboratorio")
    "yard" -> localizedUiText(language, "Cour", "Yard", "Hof", "Avlu", "Двор", "院子", "Cortile")
    "cell" -> localizedUiText(language, "Cellule", "Cell", "Zelle", "Hücre", "Камера", "牢房", "Cella")
    "comms" -> localizedUiText(language, "Centre de communications", "Communications Center", "Kommunikationszentrum", "İletişim Merkezi", "Центр связи", "通讯中心", "Centro comunicazioni")
    "factory" -> localizedUiText(language, "Usine", "Factory", "Fabrik", "Fabrika", "Завод", "工厂", "Fabbrica")
    else -> id.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

internal fun localizedResourceName(language: AppLanguage, raw: String): String {
    val key = raw.lowercase()
    if (language == AppLanguage.IT) return when {
        key.contains("nourriture") || key.contains("food") || key.contains("cibo") -> "Cibo"
        key.contains("bois") || key.contains("wood") || key.contains("legno") -> "Legno"
        key.contains("acier") || key.contains("steel") || key.contains("acciaio") -> "Acciaio"
        key.contains("essence") || key.contains("gasoline") || key.contains("benzina") || key.contains("carburante") -> "Benzina"
        key.contains("diamant") || key.contains("gem") -> "Diamanti"
        key.contains("argent liquide") || key.contains("cash") -> "Contanti"
        key.contains("gold card") || key.contains("carte en or") -> "Carta d'oro"
        key.contains("stamina") || key.contains("endurance") -> "Resistenza"
        key.contains("equipment exp") || key.contains("exp d'équipement") -> "EXP equipaggiamento"
        key.contains("forticlad") -> "Forticlad"
        key.contains("hyperalloy") || key.contains("hyperalliage") || key.contains("iperlega") -> "Iperlega"
        else -> raw
    }
    return when {
        key.contains("nourriture") || key.contains("food") -> localizedUiText(language, "Nourriture", "Food", "Nahrung", "Yiyecek", "Еда", "食物", "Cibo")
        key.contains("bois") || key.contains("wood") -> localizedUiText(language, "Bois", "Wood", "Holz", "Odun", "Дерево", "木材", "Legno")
        key.contains("acier") || key.contains("steel") -> localizedUiText(language, "Acier", "Steel", "Stahl", "Çelik", "Сталь", "钢材", "Acciaio")
        key.contains("essence") || key.contains("gasoline") -> localizedUiText(language, "Essence", "Gasoline", "Benzin", "Benzin", "Бензин", "汽油", "Benzina")
        key.contains("diamant") || key.contains("gem") -> localizedUiText(language, "Diamants", "Gems", "Diamanten", "Elmas", "Алмазы", "钻石", "Gemme")
        key.contains("argent liquide") || key.contains("cash") -> localizedUiText(language, "Argent liquide", "Cash", "Bargeld", "Nakit", "Наличные", "现金", "Contanti")
        key.contains("gold card") || key.contains("carte en or") -> localizedUiText(language, "Carte Or", "Gold card", "Goldkarte", "Altın kart", "Золотая карта", "金卡", "Carta d'oro")
        key.contains("stamina") || key.contains("endurance") -> localizedUiText(language, "Endurance", "Stamina", "Ausdauer", "Dayanıklılık", "Выносливость", "体力", "Resistenza")
        key.contains("equipment exp") || key.contains("exp d'équipement") -> localizedUiText(language, "EXP d'équipement", "Equipment EXP", "Ausrüstungs-EP", "Ekipman EXP", "Опыт снаряжения", "装备经验", "EXP equipaggiamento")
        key.contains("forticlad") -> localizedUiText(language, "Forticlad", "Forticlad", "Forticlad", "Forticlad", "Фортиклад", "Forticlad", "Forticlad")
        key.contains("hyperalloy") || key.contains("hyperalliage") || key.contains("iperlega") -> localizedUiText(language, "Hyperalliage", "Hyperalloy", "Hyperlegierung", "Hiper alaşım", "Гиперсплав", "超合金", "Iperlega")
        else -> raw
    }
}

private fun resourceIcon(raw: String): String {
    val key = raw.lowercase()
    return when {
        key.contains("nourriture") || key.contains("food") || key.contains("vivres") || key.contains("cibo") -> "🍖"
        key.contains("bois") || key.contains("wood") || key.contains("legno") -> "🪵"
        key.contains("acier") || key.contains("steel") || key.contains("iron") || key.contains("acciaio") -> "⚙️"
        key.contains("essence") || key.contains("gasoline") || key.contains("fuel") || key.contains("benzina") -> "⛽"
        key.contains("diamant") || key.contains("gem") -> "💎"
        key.contains("gold") || key.contains("cash") || key.contains("argent liquide") -> "🪙"
        key.contains("forticlad") -> "🔷"
        key.contains("hyperalloy") || key.contains("hyperalliage") -> "🧩"
        else -> "📦"
    }
}

internal fun localizedEquipmentPiece(language: AppLanguage, raw: String): String {
    val key = raw.lowercase().trim()
    if (language == AppLanguage.IT) return when {
        key.contains("arme") || key.contains("weapon") -> "Arma"
        key.contains("armure") || key.contains("armor") -> "Armatura"
        key.contains("casque") || key.contains("helmet") || key.contains("helm") -> "Elmo"
        key.contains("gant") || key.contains("glove") -> "Guanti"
        key.contains("botte") || key.contains("boot") || key == "bot" -> "Stivali"
        key.contains("accessoire") || key.contains("accessory") -> "Accessorio"
        else -> raw
    }
    return when {
        key.contains("arme") || key.contains("weapon") || key.contains("waffe") || key.contains("silah") || key.contains("оруж") || key.contains("武器") ->
            localizedUiText(language, "Arme", "Weapon", "Waffe", "Silah", "Оружие", "武器", "Arma")
        key.contains("armure") || key.contains("armor") || key.contains("rüstung") || key.contains("zırh") || key.contains("брон") || key.contains("护甲") ->
            localizedUiText(language, "Armure", "Armor", "Rüstung", "Zırh", "Броня", "护甲", "Armatura")
        key.contains("casque") || key.contains("helmet") || key.contains("helm") || key.contains("miğfer") || key.contains("шлем") || key.contains("头盔") ->
            localizedUiText(language, "Casque", "Helmet", "Helm", "Miğfer", "Шлем", "头盔", "Elmo")
        key.contains("gant") || key.contains("glove") || key.contains("handschuh") || key.contains("eldiven") || key.contains("перчат") || key.contains("手套") ->
            localizedUiText(language, "Gants", "Gloves", "Handschuhe", "Eldiven", "Перчатки", "手套", "Guanti")
        key.contains("botte") || key.contains("boot") || key.contains("stiefel") || key == "bot" || key.contains("сапог") || key.contains("靴") ->
            localizedUiText(language, "Bottes", "Boots", "Stiefel", "Bot", "Сапоги", "靴子", "Stivali")
        key.contains("accessoire") || key.contains("accessory") || key.contains("zubehör") || key.contains("aksesuar") || key.contains("аксессуар") || key.contains("配件") ->
            localizedUiText(language, "Accessoire", "Accessory", "Zubehör", "Aksesuar", "Аксессуар", "配件", "Accessorio")
        else -> raw
    }
}

private fun localizedCaptureSummary(item: ScreenshotAnalysis, language: AppLanguage): String {
    val parts = buildList {
        item.puissance?.puissanceTotaleTexte?.takeIf { it.isNotBlank() }?.let {
            add(if (language == AppLanguage.IT) "Potenza: $it" else localizedUiText(language, "Puissance : $it", "Power: $it", "Macht: $it", "Güç: $it", "Мощь: $it", "战力：$it", "Potenza: $it"))
        }
        if (item.ressources.isNotEmpty()) {
            val values = item.ressources.joinToString(" · ") {
                "${localizedResourceName(language, it.nom)}: ${it.quantiteTexte}"
            }
            add(if (language == AppLanguage.IT) "Risorse: $values" else localizedUiText(language, "Ressources : $values", "Resources: $values", "Ressourcen: $values", "Kaynaklar: $values", "Ресурсы: $values", "资源：$values", "Risorse: $values"))
        }
        if (item.buildingLevels.isNotEmpty()) {
            val levels = item.buildingLevels.joinToString(" · ") {
                "${localizedBuildingName(language, it.id)}: ${it.niveau}"
            }
            add(localizedUiText(language, "Bâtiments : ", "Buildings: ", "Gebäude: ", "Binalar: ", "Здания: ", "建筑：", "Edifici: ") + levels)
        }
        if (item.resourceStatsRows.isNotEmpty()) {
            val objectLabel = localizedUiText(language, "Objets", "Items", "Objekte", "Ögeler", "Предметы", "物品", "Oggetti")
            val totalLabel = localizedUiText(language, "Total ressources", "Total resources", "Ressourcen gesamt", "Toplam kaynak", "Всего ресурсов", "资源总量", "Risorse totali")
            item.resourceStatsRows.forEach { row ->
                add("${localizedResourceName(language, row.nom)} · $objectLabel: ${row.totalObjetsTexte} · $totalLabel: ${row.ressourcesTotalesTexte}")
            }
        }
        if (item.heros.isNotEmpty()) {
            val names = item.heros.take(4).joinToString(", ") { it.nom }
            add(if (language == AppLanguage.IT) "Eroi: $names" else localizedUiText(language, "Héros : $names", "Heroes: $names", "Helden: $names", "Kahramanlar: $names", "Герои: $names", "英雄：$names", "Eroi: $names"))
        }
        if (item.robots.isNotEmpty()) {
            val names = item.robots.take(3).joinToString(", ") { it.nom }
            add(if (language == AppLanguage.IT) "Robot: $names" else localizedUiText(language, "Robots : $names", "Robots: $names", "Roboter: $names", "Robotlar: $names", "Роботы: $names", "机器人：$names", "Robot: $names"))
        }
        if (item.equipements.isNotEmpty()) {
            val details = item.equipements.take(4).joinToString(", ") {
                if (it.niveau.isNotBlank()) "${localizedEquipmentPiece(language, it.piece)} ${if (language == AppLanguage.IT) "Liv." else localizedUiText(language, "Niv.", "Lv.", "Stufe", "Sv.", "Ур.", "等级", "Liv.")} ${it.niveau}" else localizedEquipmentPiece(language, it.piece)
            }
            add(if (language == AppLanguage.IT) "Equipaggiamento: $details" else localizedUiText(language, "Équipements : $details", "Equipment: $details", "Ausrüstung: $details", "Ekipman: $details", "Снаряжение: $details", "装备：$details", "Equipaggiamento: $details"))
        }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
        ?: if (language == AppLanguage.IT) "Nessun valore letto con certezza; verifica lo screenshot."
        else localizedUiText(language, "Aucune valeur lue avec certitude ; vérification de la capture nécessaire.", "No values read with confidence; screenshot review is needed.", "Keine Werte sicher gelesen; Screenshot muss geprüft werden.", "Hiçbir değer güvenle okunamadı; ekran görüntüsü kontrol edilmeli.", "Не удалось уверенно прочитать значения; снимок нужно проверить.", "未能可靠读取数值。", "Nessun valore è stato letto con certezza; è necessario controllare lo screenshot.")
}


private const val DEFAULT_ALLIANCE_NOTICE = """[color=#FF0011,AAAAAA]NESSUN RADUNO DI BESTIE DURANTE L'EVENTO DELLA GABBIA! GRAZIE

   ∧,,∧
（´･ω･)      ∧_∧
⊂( ⊆ ￣ つ*))'Д'  )
　＼　 ／  ⊂ ⊂~ﾉ
　　と丿 ⊂と_ノ"""

private val LocalAssistantLanguage = staticCompositionLocalOf { AppLanguage.FR }

/** Central UI fallback for screens whose labels were previously hard-coded in French. */
@Composable
private fun localizedAppText(source: String): String =
    localizedAppText(source, LocalAssistantLanguage.current)

internal fun localizedAppText(source: String, language: AppLanguage): String {
    if (language == AppLanguage.FR) return source
    val index = when (language) {
        AppLanguage.FR -> 0
        AppLanguage.EN -> 1
        AppLanguage.JA -> 7
        AppLanguage.KO -> 8
        AppLanguage.DE -> 2
        AppLanguage.TR -> 3
        AppLanguage.RU -> 4
        AppLanguage.ZH -> 5
        AppLanguage.IT -> 6
    }
    val dictionary = mapOf(
        "Annuler" to listOf("Annuler", "Cancel", "Abbrechen", "İptal", "Отмена", "取消", "Annulla"),
        "Synchronisation terminée. Aucune sauvegarde distante n’a été supprimée." to listOf("Synchronisation terminée. Aucune sauvegarde distante n’a été supprimée.", "Sync complete. No remote backup was deleted.", "Synchronisierung abgeschlossen. Kein Remote-Backup wurde gelöscht.", "Senkronizasyon tamamlandı. Hiçbir uzak yedek silinmedi.", "Синхронизация завершена. Ни одна удалённая резервная копия не удалена.", "同步完成。没有删除任何远程备份。", "Sincronizzazione completata. Nessun backup remoto è stato eliminato."),
        "Réglages capture" to listOf("Réglages capture", "Capture settings", "Aufnahmeeinstellungen", "Yakalama ayarları", "Настройки захвата", "捕获设置", "Impostazioni di acquisizione", "キャプチャ設定", "캡처 설정"),
        "Synchronisation…" to listOf("Synchronisation…", "Syncing…", "Synchronisierung…", "Eşitleniyor…", "Синхронизация…", "正在同步…", "Sincronizzazione…", "同期中…", "동기화 중…"),
        "Synchroniser avec le cloud" to listOf("Synchroniser avec le cloud", "Sync with cloud", "Mit der Cloud synchronisieren", "Bulutla eşitle", "Синхронизировать с облаком", "与云端同步", "Sincronizza con il cloud", "クラウドと同期", "클라우드와 동기화"),
        "Masquer la fiche" to listOf("Masquer la fiche", "Hide profile", "Profil ausblenden", "Profili gizle", "Скрыть профиль", "隐藏档案", "Nascondi scheda"),
        "Fiche complète" to listOf("Fiche complète", "Full profile", "Vollständiges Profil", "Tam profil", "Полный профиль", "完整档案", "Scheda completa"),
        "Voir la fiche complète" to listOf("Voir la fiche complète", "View full profile", "Vollständiges Profil anzeigen", "Tam profili görüntüle", "Посмотреть полный профиль", "查看完整档案", "Visualizza la scheda completa"),
        "Description non disponible" to listOf("Description non disponible", "Description unavailable", "Beschreibung nicht verfügbar", "Açıklama mevcut değil", "Описание недоступно", "暂无描述", "Descrizione non disponibile"),
        "Les corrections manuelles remplacent les valeurs incertaines de la capture." to listOf("Les corrections manuelles remplacent les valeurs incertaines de la capture.", "Manual corrections replace uncertain values from the capture.", "Manuelle Korrekturen ersetzen unsichere Werte aus der Aufnahme.", "Elle yapılan düzeltmeler, ekran görüntüsündeki belirsiz değerlerin yerine geçer.", "Ручные исправления заменяют неточные значения со снимка.", "手动更正会替换截图中不确定的数值。", "Le correzioni manuali sostituiscono i valori incerti rilevati nello screenshot."),
        "Conserve tes résultats, scores et observations pour comparer tes propres performances entre les sessions." to listOf("Conserve tes résultats, scores et observations pour comparer tes propres performances entre les sessions.", "Keep your results, scores and notes to compare your performance between sessions.", "Bewahre Ergebnisse, Punktzahlen und Notizen auf, um deine Leistung zwischen Sitzungen zu vergleichen.", "Oturumlar arasında performansını karşılaştırmak için sonuçlarını, puanlarını ve notlarını sakla.", "Сохраняйте результаты, очки и заметки, чтобы сравнивать свои показатели между сессиями.", "保存结果、分数和备注，以便比较不同场次的表现。", "Conserva risultati, punteggi e osservazioni per confrontare le tue prestazioni tra una sessione e l'altra."),
        "Date (ex. 23/11/2026)" to listOf("Date (ex. 23/11/2026)", "Date (e.g. 23/11/2026)", "Datum (z. B. 23.11.2026)", "Tarih (örn. 23/11/2026)", "Дата (например, 23.11.2026)", "日期（例如 2026/11/23）", "Data (es. 23/11/2026)"),
        "Score / dégâts / classement" to listOf("Score / dégâts / classement", "Score / damage / ranking", "Punktzahl / Schaden / Rang", "Puan / hasar / sıralama", "Очки / урон / рейтинг", "分数 / 伤害 / 排名", "Punteggio / danni / classifica"),
        "Composition, ratio, remarques" to listOf("Composition, ratio, remarques", "Composition, ratio, notes", "Zusammensetzung, Verhältnis, Notizen", "Dizilim, oran, notlar", "Состав, соотношение, заметки", "阵容、比例、备注", "Composizione, rapporto, note"),
        "Voir les nouvelles demandes" to listOf("Voir les nouvelles demandes", "View new requests", "Neue Anfragen anzeigen", "Yeni istekleri görüntüle", "Посмотреть новые запросы", "查看新申请", "Visualizza le nuove richieste"),
        "Renvoyer l’e-mail de confirmation" to listOf("Renvoyer l’e-mail de confirmation", "Resend confirmation email", "Bestätigungs-E-Mail erneut senden", "Onay e-postasını yeniden gönder", "Повторно отправить письмо подтверждения", "重新发送确认邮件", "Invia nuovamente l'e-mail di conferma"),
        "S’inscrire" to listOf("S’inscrire", "Sign up", "Registrieren", "Kaydol", "Зарегистрироваться", "注册", "Registrati"),
        "Se connecter" to listOf("Se connecter", "Sign in", "Anmelden", "Giriş yap", "Войти", "登录", "Accedi"),
        "Fermer la file (100 %)" to listOf("Fermer la file (100 %)", "Close queue (100%)", "Warteschlange schließen (100 %)", "Kuyruğu kapat (%100)", "Закрыть очередь (100 %)", "关闭队列（100%）", "Chiudi la coda (100%)"),
        "Bienvenue · Inscription joueur" to listOf("Bienvenue · Inscription joueur", "Welcome · Player registration", "Willkommen · Spielerregistrierung", "Hoş geldiniz · Oyuncu kaydı", "Добро пожаловать · Регистрация игрока", "欢迎 · 玩家注册", "Benvenuto · Registrazione giocatore", "ようこそ · プレイヤー登録", "환영합니다 · 플레이어 등록"),
        "Renseigne ton identité dans Land of Jail. Ces informations seront enregistrées sur cet appareil et pourront être transmises aux officiers de ton alliance après connexion." to listOf("Renseigne ton identité dans Land of Jail. Ces informations seront enregistrées sur cet appareil et pourront être transmises aux officiers de ton alliance après connexion.", "Enter your Land of Jail identity. This information is saved on this device and can be shared with your alliance officers after you sign in.", "Gib deine Land-of-Jail-Spielerdaten ein. Diese Informationen werden auf diesem Gerät gespeichert und können nach der Anmeldung an deine Allianz-Offiziere weitergegeben werden.", "Land of Jail oyuncu bilgilerini gir. Bu bilgiler cihazda saklanır ve giriş yaptıktan sonra ittifak yetkilileriyle paylaşılabilir.", "Укажите данные игрока Land of Jail. Они сохранятся на устройстве и после входа могут быть переданы офицерам альянса.", "填写你的 Land of Jail 玩家信息。这些信息会保存在此设备上，登录后可分享给联盟官员。", "Inserisci la tua identità in Land of Jail. Queste informazioni saranno salvate su questo dispositivo e potranno essere condivise con gli ufficiali della tua alleanza dopo l'accesso."),
        "Pseudo dans le jeu" to listOf("Pseudo dans le jeu", "In-game name", "Spielername im Spiel", "Oyun içi ad", "Игровое имя", "游戏昵称", "Nome giocatore", "ゲーム内プレイヤー名", "게임 내 닉네임"),
        "Serveur (ex. 311)" to listOf("Serveur (ex. 311)", "Server (e.g. 311)", "Server (z. B. 311)", "Sunucu (örn. 311)", "Сервер (например, 311)", "服务器（例如 311）", "Server (es. 311)", "サーバー（例：311）", "서버(예: 311)"),
        "Initiales / tag de l'alliance" to listOf("Initiales / tag de l'alliance", "Alliance initials / tag", "Allianz-Kürzel / Tag", "İttifak baş harfleri / etiketi", "Аббревиатура / тег альянса", "联盟缩写 / 标签", "Iniziali / tag dell'alleanza", "同盟の略称／タグ", "동맹 약칭 / 태그"),
        "Ton rang déclaré" to listOf("Ton rang déclaré", "Your declared rank", "Dein angegebener Rang", "Belirttiğin rütbe", "Указанный ранг", "你填写的职位", "Il tuo grado dichiarato", "申告するランク", "신고할 직급"),
        "Enregistrer et continuer" to listOf("Enregistrer et continuer", "Save and continue", "Speichern und fortfahren", "Kaydet ve devam et", "Сохранить и продолжить", "保存并继续", "Salva e continua", "保存して続行", "저장 후 계속"),
        "Plus tard" to listOf("Plus tard", "Later", "Später", "Daha sonra", "Позже", "稍后", "Più tardi", "後で", "나중에"),
        "Autoriser Statistiques d'utilisation" to listOf("Autoriser Statistiques d'utilisation", "Allow usage access", "Nutzungszugriff erlauben", "Kullanım erişimine izin ver", "Разрешить доступ к статистике использования", "允许使用情况访问权限", "Consenti accesso ai dati di utilizzo", "使用状況へのアクセスを許可", "사용 정보 액세스 허용"),
        "Autoriser affichage par-dessus les applis" to listOf("Autoriser affichage par-dessus les applis", "Allow display over other apps", "Anzeige über anderen Apps erlauben", "Diğer uygulamaların üzerinde gösterime izin ver", "Разрешить отображение поверх других приложений", "允许显示在其他应用上层", "Consenti visualizzazione sopra le altre app", "他のアプリの上に表示を許可", "다른 앱 위에 표시 허용"),
        "Héros suivis" to listOf("Héros suivis", "Tracked heroes", "Verfolgte Helden", "Takip edilen kahramanlar", "Отслеживаемые герои", "已跟踪英雄", "Eroi seguiti"),
        "Rôle du joueur" to listOf("Rôle du joueur", "Player role", "Spielerrolle", "Oyuncu rolü", "Роль игрока", "玩家定位", "Ruolo del giocatore"),
        "Rareté lue sur capture" to listOf("Rareté lue sur capture", "Rarity read from screenshot", "Seltenheit aus Screenshot erkannt", "Ekran görüntüsünden okunan nadirlik", "Редкость, распознанная на снимке", "截图识别的稀有度", "Rarità letta dallo screenshot"),
        "Niveau, étoiles et compétences personnels : à scanner ou saisir depuis le jeu." to listOf("Niveau, étoiles et compétences personnels : à scanner ou saisir depuis le jeu.", "Your level, stars and skills: scan or enter them from the game.", "Dein Level, Sterne und Fähigkeiten: im Spiel scannen oder eingeben.", "Kişisel seviye, yıldız ve beceriler: oyundan tara veya gir.", "Личный уровень, звёзды и навыки: отсканируйте или введите из игры.", "个人等级、星级和技能：请从游戏中扫描或填写。", "Livello, stelle e abilità personali: scansiona o inserisci i dati dal gioco."),
        "Fiche de référence" to listOf("Fiche de référence", "Reference profile", "Referenzprofil", "Referans profili", "Справочная карточка", "参考资料", "Scheda di riferimento"),
        "À vérifier" to listOf("À vérifier", "Needs verification", "Zu überprüfen", "Kontrol edilmeli", "Требует проверки", "待核实", "Da verificare"),
        "Consulter la source du catalogue" to listOf("Consulter la source du catalogue", "View catalog source", "Katalogquelle anzeigen", "Katalog kaynağını görüntüle", "Открыть источник каталога", "查看目录来源", "Consulta la fonte del catalogo"),
        "Autres héros détectés" to listOf("Autres héros détectés", "Other detected heroes", "Weitere erkannte Helden", "Diğer algılanan kahramanlar", "Другие обнаруженные герои", "其他已识别英雄", "Altri eroi rilevati"),
        "Modifier les données détectées" to listOf("Modifier les données détectées", "Edit detected data", "Erkannte Daten bearbeiten", "Algılanan verileri düzenle", "Изменить распознанные данные", "编辑识别的数据", "Modifica i dati rilevati"),
        "Corriger le héros détecté" to listOf("Corriger le héros détecté", "Correct detected hero", "Erkannten Helden korrigieren", "Algılanan kahramanı düzelt", "Исправить распознанного героя", "修正识别的英雄", "Correggi l'eroe rilevato"),
        "Nom du héros" to listOf("Nom du héros", "Hero name", "Heldenname", "Kahraman adı", "Имя героя", "英雄名称", "Nome dell'eroe"),
        "Niveau" to listOf("Niveau", "Level", "Stufe", "Seviye", "Уровень", "等级", "Livello"),
        "Rareté" to listOf("Rareté", "Rarity", "Seltenheit", "Nadirlik", "Редкость", "稀有度", "Rarità"),
        "Étoiles" to listOf("Étoiles", "Stars", "Sterne", "Yıldızlar", "Звёзды", "星级", "Stelle"),
        "Puissance" to listOf("Puissance", "Power", "Macht", "Güç", "Мощь", "战力", "Potenza"),
        "Enregistrer" to listOf("Enregistrer", "Save", "Speichern", "Kaydet", "Сохранить", "保存", "Salva"),
        "Bonus actifs / statistiques" to listOf("Bonus actifs / statistiques", "Active bonuses / stats", "Aktive Boni / Werte", "Aktif bonuslar / istatistikler", "Активные бонусы / характеристики", "生效加成 / 属性", "Bonus attivi / statistiche"),
        "Compétences / effets (facultatif)" to listOf("Compétences / effets (facultatif)", "Skills / effects (optional)", "Fähigkeiten / Effekte (optional)", "Beceriler / etkiler (isteğe bağlı)", "Навыки / эффекты (необязательно)", "技能 / 效果（可选）", "Abilità / effetti (facoltativo)"),
        "Journal des événements du profil" to listOf("Journal des événements du profil", "Profile event log", "Ereignisprotokoll des Profils", "Profil etkinlik günlüğü", "Журнал событий профиля", "个人资料活动记录", "Registro eventi del profilo"),
        "Enregistrer le résultat" to listOf("Enregistrer le résultat", "Save result", "Ergebnis speichern", "Sonucu kaydet", "Сохранить результат", "保存结果", "Salva risultato"),
        "Supprimer l’entrée" to listOf("Supprimer l’entrée", "Delete entry", "Eintrag löschen", "Kaydı sil", "Удалить запись", "删除条目", "Elimina voce"),
        "Éclats en stock" to listOf("Éclats en stock", "Shards in stock", "Splitter auf Lager", "Stoktaki parçalar", "Осколки в запасе", "库存碎片", "Frammenti disponibili"),
        "Contrôle des données avant recommandation" to listOf("Contrôle des données avant recommandation", "Data check before recommendation", "Datenprüfung vor Empfehlung", "Öneri öncesi veri kontrolü", "Проверка данных перед рекомендацией", "推荐前数据检查", "Controllo dei dati prima dei consigli"),
        "Synthèse" to listOf("Synthèse", "Summary", "Zusammenfassung", "Özet", "Сводка", "摘要", "Riepilogo"),
        "AVERTISSEMENT — CONSEILS NON VÉRIFIÉS" to listOf("AVERTISSEMENT — CONSEILS NON VÉRIFIÉS", "WARNING — UNVERIFIED ADVICE", "WARNUNG — NICHT ÜBERPRÜFTE TIPPS", "UYARI — DOĞRULANMAMIŞ ÖNERİLER", "ВНИМАНИЕ — НЕПРОВЕРЕННЫЕ СОВЕТЫ", "警告 — 未经验证的建议", "AVVERTENZA — CONSIGLI NON VERIFICATI"),
        "Sources Internet, Photos & Dates" to listOf("Sources Internet, Photos & Dates", "Internet sources, photos & dates", "Internetquellen, Fotos & Daten", "İnternet kaynakları, fotoğraflar ve tarihler", "Интернет-источники, фото и даты", "网络来源、图片和日期", "Fonti Internet, foto e date"),
        "Effacer l’historique ?" to listOf("Effacer l’historique ?", "Clear history?", "Verlauf löschen?", "Geçmiş temizlensin mi?", "Очистить историю?", "清除历史记录？", "Cancellare la cronologia?"),
        "Effacer" to listOf("Effacer", "Clear", "Löschen", "Temizle", "Очистить", "清除", "Cancella"),
        "Effacer l’historique" to listOf("Effacer l’historique", "Clear history", "Verlauf löschen", "Geçmişi temizle", "Очистить историю", "清除历史记录", "Cancella cronologia"),
        "Compte & sauvegarde cloud" to listOf("Compte & sauvegarde cloud", "Account & cloud backup", "Konto & Cloud-Sicherung", "Hesap ve bulut yedekleme", "Аккаунт и облачная копия", "账户与云备份", "Account e backup cloud"),
        "Adresse e-mail" to listOf("Adresse e-mail", "Email address", "E-Mail-Adresse", "E-posta adresi", "Адрес электронной почты", "电子邮箱", "Indirizzo e-mail"),
        "Actualiser" to listOf("Actualiser", "Refresh", "Aktualisieren", "Yenile", "Обновить", "刷新", "Aggiorna"),
        "Déconnexion" to listOf("Déconnexion", "Sign out", "Abmelden", "Çıkış yap", "Выйти", "退出登录", "Esci"),
        "Profil joueur et alliance" to listOf("Profil joueur et alliance", "Player and alliance profile", "Spieler- und Allianzprofil", "Oyuncu ve ittifak profili", "Профиль игрока и альянса", "玩家与联盟资料", "Profilo giocatore e alleanza"),
        "Ton rang actuel" to listOf("Ton rang actuel", "Your current rank", "Dein aktueller Rang", "Mevcut rütben", "Ваш текущий ранг", "你当前的职位", "Il tuo grado attuale"),
        "Demandes d'adhésion · R4 / R5" to listOf("Demandes d'adhésion · R4 / R5", "Membership requests · R4 / R5", "Beitrittsanfragen · R4 / R5", "Üyelik istekleri · R4 / R5", "Заявки на вступление · R4 / R5", "加入申请 · R4 / R5", "Richieste di adesione · R4 / R5"),
        "Accepter" to listOf("Accepter", "Accept", "Annehmen", "Kabul et", "Принять", "接受", "Accetta"),
        "Refuser" to listOf("Refuser", "Decline", "Ablehnen", "Reddet", "Отклонить", "拒绝", "Rifiuta"),
        "Ajouter un membre" to listOf("Ajouter un membre", "Add member", "Mitglied hinzufügen", "Üye ekle", "Добавить участника", "添加成员", "Aggiungi membro"),
        "Pseudo du joueur" to listOf("Pseudo du joueur", "Player name", "Spielername", "Oyuncu adı", "Имя игрока", "玩家昵称", "Nome giocatore"),
        "Rang dans l'alliance" to listOf("Rang dans l'alliance", "Alliance rank", "Allianzrang", "İttifak rütbesi", "Ранг в альянсе", "联盟职位", "Grado nell'alleanza"),
        "Code d'invitation" to listOf("Code d'invitation", "Invitation code", "Einladungscode", "Davet kodu", "Код приглашения", "邀请码", "Codice d'invito"),
        "Confirmer le transfert du R5" to listOf("Confirmer le transfert du R5", "Confirm R5 transfer", "R5-Übertragung bestätigen", "R5 devrini onayla", "Подтвердить передачу R5", "确认转让 R5", "Conferma il trasferimento del ruolo R5"),
        "Proposer une amélioration" to listOf("Proposer une amélioration", "Suggest an improvement", "Verbesserung vorschlagen", "İyileştirme öner", "Предложить улучшение", "提出改进建议", "Proponi un miglioramento"),
        "Titre de la proposition" to listOf("Titre de la proposition", "Suggestion title", "Titel des Vorschlags", "Öneri başlığı", "Название предложения", "建议标题", "Titolo della proposta"),
        "Décris ton idée ou le problème" to listOf("Décris ton idée ou le problème", "Describe your idea or the problem", "Beschreibe deine Idee oder das Problem", "Fikrini veya sorunu açıkla", "Опишите идею или проблему", "描述你的想法或问题", "Descrivi la tua idea o il problema"),
        "Envoyer ma proposition" to listOf("Envoyer ma proposition", "Send my suggestion", "Vorschlag senden", "Önerimi gönder", "Отправить предложение", "发送建议", "Invia la mia proposta"),
        "Réponse du développeur" to listOf("Réponse du développeur", "Developer response", "Antwort des Entwicklers", "Geliştirici yanıtı", "Ответ разработчика", "开发者回复", "Risposta dello sviluppatore"),
        "Traiter cette proposition" to listOf("Traiter cette proposition", "Review this suggestion", "Diesen Vorschlag bearbeiten", "Bu öneriyi incele", "Рассмотреть предложение", "处理此建议", "Esamina questa proposta"),
        "Garder le bouton flottant au-dessus du jeu" to listOf("Garder le bouton flottant au-dessus du jeu", "Keep the floating button above the game", "Schwebende Schaltfläche über dem Spiel behalten", "Yüzen düğmeyi oyunun üzerinde tut", "Оставлять плавающую кнопку поверх игры", "在游戏上方保留悬浮按钮", "Mantieni il pulsante mobile sopra il gioco"),
        "Pour obtenir des conseils fiables, renseigne niveau, étoiles, puissance et compétences War / Arrest / Équipement. Les champs absents ne sont jamais devinés." to listOf("Pour obtenir des conseils fiables, renseigne niveau, étoiles, puissance et compétences War / Arrest / Équipement. Les champs absents ne sont jamais devinés.", "For reliable advice, enter level, stars, power and War / Arrest / Equipment skills. Missing fields are never guessed.", "Für zuverlässige Empfehlungen gib Level, Sterne, Macht und War-/Arrest-/Ausrüstungsfähigkeiten an. Fehlende Felder werden niemals geraten.", "Güvenilir öneriler için seviye, yıldız, güç ve War / Arrest / Ekipman becerilerini gir. Eksik alanlar asla tahmin edilmez.", "Для точных рекомендаций укажите уровень, звёзды, мощь и навыки War / Arrest / Equipment. Отсутствующие данные не угадываются.", "如需可靠建议，请填写等级、星级、战力以及 War / Arrest / Equipment 技能。不会猜测缺失字段。", "Per ricevere consigli affidabili, inserisci livello, stelle, potenza e abilità War / Arrest / Equipaggiamento. I campi mancanti non vengono mai inventati."),
        "Les données du catalogue sont des références communautaires. Seules les valeurs détectées sur tes captures décrivent ton compte." to listOf("Les données du catalogue sont des références communautaires. Seules les valeurs détectées sur tes captures décrivent ton compte.", "Catalog data is community reference information. Only values detected in your screenshots describe your account.", "Katalogdaten sind Community-Referenzwerte. Nur auf deinen Screenshots erkannte Werte beschreiben dein Konto.", "Katalog verileri topluluk referanslarıdır. Hesabını yalnızca ekran görüntülerinde algılanan değerler tanımlar.", "Данные каталога — справочная информация сообщества. Ваш аккаунт описывают только значения, распознанные на снимках.", "目录数据仅供社区参考。只有从你的截图中识别出的数值才代表你的账号。", "I dati del catalogo sono riferimenti della community. Solo i valori rilevati nei tuoi screenshot descrivono il tuo account."),
        "Compétences personnelles non renseignées. Scanne les pages de compétences de ce héros pour obtenir ses effets et niveaux réels." to listOf("Compétences personnelles non renseignées. Scanne les pages de compétences de ce héros pour obtenir ses effets et niveaux réels.", "Personal skills are not available. Scan this hero's skill pages to capture their actual effects and levels.", "Persönliche Fähigkeiten sind nicht angegeben. Scanne die Fähigkeitsseiten dieses Helden, um echte Effekte und Stufen zu erfassen.", "Kişisel beceriler girilmedi. Gerçek etkileri ve seviyeleri almak için bu kahramanın beceri sayfalarını tara.", "Личные навыки не указаны. Отсканируйте страницы навыков героя, чтобы получить реальные эффекты и уровни.", "尚未填写个人技能。请扫描该英雄的技能页面，以获取实际效果和等级。", "Abilità personali non inserite. Scansiona le pagine delle abilità di questo eroe per acquisire effetti e livelli reali."),
        "Compétences : type | nom | niveau | description (war / arrest / equipment / inconnu)" to listOf("Compétences : type | nom | niveau | description (war / arrest / equipment / inconnu)", "Skills: type | name | level | description (war / arrest / equipment / unknown)", "Fähigkeiten: Typ | Name | Stufe | Beschreibung (War / Arrest / Ausrüstung / unbekannt)", "Beceriler: tür | ad | seviye | açıklama (war / arrest / equipment / bilinmiyor)", "Навыки: тип | название | уровень | описание (war / arrest / equipment / неизвестно)", "技能：类型 | 名称 | 等级 | 描述（war / arrest / equipment / 未知）", "Abilità: tipo | nome | livello | descrizione (war / arrest / equipment / sconosciuto)"),
        "Aucune ressource capturée pour l’instant. Utilisez « Calcul Bâtiments » ou « Calcul Héros » ci-dessus pour calculer vos prochains paliers." to listOf("Aucune ressource capturée pour l’instant. Utilisez « Calcul Bâtiments » ou « Calcul Héros » ci-dessus pour calculer vos prochains paliers.", "No resources have been captured yet. Use “Building Calculator” or “Hero Calculator” above to calculate your next upgrade levels.", "Bisher wurden keine Ressourcen erfasst. Verwende oben den Gebäude- oder Heldenrechner, um deine nächsten Ausbaustufen zu berechnen.", "Henüz kaynak yakalanmadı. Sonraki yükseltme aşamalarını hesaplamak için yukarıdaki Bina Hesaplayıcı veya Kahraman Hesaplayıcı'yı kullan.", "Ресурсы пока не распознаны. Используйте калькулятор зданий или героев выше, чтобы рассчитать следующие уровни улучшения.", "尚未捕获资源。请使用上方的“建筑计算器”或“英雄计算器”计算下一阶段升级需求。", "Nessuna risorsa acquisita per ora. Usa « Calcolatore edifici » o « Calcolatore eroi » qui sopra per calcolare i prossimi livelli."),
        "Ces données sont indépendantes des autres profils. Renseigne les bonus tels qu’ils apparaissent en jeu ; aucune statistique n’est devinée." to listOf("Ces données sont indépendantes des autres profils. Renseigne les bonus tels qu’ils apparaissent en jeu ; aucune statistique n’est devinée.", "This data is independent of other profiles. Enter bonuses exactly as shown in the game; no stats are guessed.", "Diese Daten sind unabhängig von anderen Profilen. Gib Boni genau wie im Spiel angezeigt ein; Werte werden nicht geraten.", "Bu veriler diğer profillerden bağımsızdır. Bonusları oyunda göründüğü gibi gir; hiçbir istatistik tahmin edilmez.", "Эти данные не зависят от других профилей. Указывайте бонусы так, как они показаны в игре; характеристики не угадываются.", "这些数据独立于其他档案。请按游戏中的显示填写加成；不会猜测任何属性。", "Questi dati sono indipendenti dagli altri profili. Inserisci i bonus esattamente come appaiono nel gioco; nessuna statistica viene inventata."),
        "Note : Mystery Tomes requis à partir du palier 12→13. Pour les compétences héros : Arrest & War Skill Books selon rareté." to listOf("Note : Mystery Tomes requis à partir du palier 12→13. Pour les compétences héros : Arrest & War Skill Books selon rareté.", "Note: Mystery Tomes are required from level 12→13. Hero skills require Arrest & War Skill Books depending on rarity.", "Hinweis: Ab Stufe 12→13 werden Mystery Tomes benötigt. Für Heldenfähigkeiten sind je nach Seltenheit Arrest- und War-Skill-Bücher erforderlich.", "Not: 12→13 aşamasından itibaren Mystery Tomes gerekir. Kahraman becerileri için nadirliğe göre Arrest ve War Skill Books gerekir.", "Примечание: начиная с уровня 12→13 требуются Mystery Tomes. Для навыков героев нужны книги Arrest и War в зависимости от редкости.", "注意：从 12→13 阶段开始需要 Mystery Tomes。英雄技能所需的 Arrest 和 War 技能书取决于稀有度。", "Nota: i Mystery Tomes sono necessari dal passaggio 12→13. Per le abilità degli eroi servono Arrest e War Skill Books in base alla rarità."),
        "Robots incomplets : renseigne leurs bonus et compétences avant de les comparer." to listOf("Robots incomplets : renseigne leurs bonus et compétences avant de les comparer.", "Incomplete robots: enter their bonuses and skills before comparing them.", "Unvollständige Roboter: Gib Boni und Fähigkeiten ein, bevor du sie vergleichst.", "Eksik robotlar: karşılaştırmadan önce bonuslarını ve becerilerini gir.", "Неполные данные роботов: укажите бонусы и навыки перед сравнением.", "机器人信息不完整：请先填写加成和技能，再进行比较。", "Robot incompleti: inserisci bonus e abilità prima di confrontarli."),
        "Ratios de référence : vérifie toujours les consignes du chef et les règles affichées dans l’événement." to listOf("Ratios de référence : vérifie toujours les consignes du chef et les règles affichées dans l’événement.", "Reference ratios: always check the leader's instructions and the rules shown in the event.", "Referenzverhältnisse: Beachte immer die Anweisungen des Anführers und die im Event angezeigten Regeln.", "Referans oranlar: liderin talimatlarını ve etkinlikte gösterilen kuralları daima kontrol et.", "Рекомендуемые соотношения: всегда проверяйте указания лидера и правила события.", "参考比例：请始终确认盟主指示以及活动中显示的规则。", "Rapporti di riferimento: controlla sempre le indicazioni del capo e le regole mostrate nell'evento."),
        "Sélection fondée sur les compétences reconnues dans ce profil. Ce n’est pas un classement de puissance ni une simulation de combat." to listOf("Sélection fondée sur les compétences reconnues dans ce profil. Ce n’est pas un classement de puissance ni une simulation de combat.", "Selection is based on skills recognized in this profile. It is not a power ranking or combat simulation.", "Die Auswahl basiert auf den in diesem Profil erkannten Fähigkeiten. Sie ist weder eine Macht-Rangliste noch eine Kampfsimulation.", "Seçim, bu profilde tanınan becerilere dayanır. Güç sıralaması veya savaş simülasyonu değildir.", "Выбор основан на навыках, распознанных в этом профиле. Это не рейтинг мощи и не симуляция боя.", "选择依据是此档案中识别的技能，并非战力排名或战斗模拟。", "Selezione basata sulle abilità riconosciute in questo profilo. Non è una classifica di potenza né una simulazione di combattimento."),
        "Sélection basée sur les bonus et compétences que tu as saisis. Ce n’est pas une simulation ni un classement garanti." to listOf("Sélection basée sur les bonus et compétences que tu as saisis. Ce n’est pas une simulation ni un classement garanti.", "Selection is based on the bonuses and skills you entered. It is not a simulation or a guaranteed ranking.", "Die Auswahl basiert auf deinen eingegebenen Boni und Fähigkeiten. Sie ist keine Simulation und keine garantierte Rangliste.", "Seçim, girdiğin bonus ve becerilere dayanır. Simülasyon veya garantili sıralama değildir.", "Выбор основан на введённых вами бонусах и навыках. Это не симуляция и не гарантированный рейтинг.", "选择依据是你填写的加成和技能，并非模拟结果或保证排名。", "Selezione basata sui bonus e sulle abilità che hai inserito. Non è una simulazione né una classifica garantita."),
        "Toutes les analyses enregistrées dans l’historique seront supprimées. Cette action est irréversible." to listOf("Toutes les analyses enregistrées dans l’historique seront supprimées. Cette action est irréversible.", "All analyses saved in history will be deleted. This action cannot be undone.", "Alle im Verlauf gespeicherten Analysen werden gelöscht. Dieser Vorgang kann nicht rückgängig gemacht werden.", "Geçmişte kayıtlı tüm analizler silinecek. Bu işlem geri alınamaz.", "Все анализы, сохранённые в истории, будут удалены. Это действие нельзя отменить.", "历史记录中的所有分析都将被删除。此操作无法撤销。", "Tutte le analisi salvate nella cronologia verranno eliminate. Questa operazione è irreversibile."),
        "Historique vide. Appuyez sur « Analyser l’écran » pour enregistrer votre première capture." to listOf("Historique vide. Appuyez sur « Analyser l’écran » pour enregistrer votre première capture.", "History is empty. Tap “Analyze screen” to save your first capture.", "Der Verlauf ist leer. Tippe auf „Bildschirm analysieren“, um deinen ersten Screenshot zu speichern.", "Geçmiş boş. İlk ekran görüntünü kaydetmek için “Ekranı analiz et” seçeneğine dokun.", "История пуста. Нажмите «Анализировать экран», чтобы сохранить первый снимок.", "历史记录为空。点击“分析屏幕”以保存第一张截图。", "Cronologia vuota. Tocca « Analizza schermata » per salvare il tuo primo screenshot."),
        "Connecte ton compte pour synchroniser ton profil de joueur et tes héros dans l'espace cloud sécurisé." to listOf("Connecte ton compte pour synchroniser ton profil de joueur et tes héros dans l'espace cloud sécurisé.", "Sign in to sync your player profile and heroes to secure cloud storage.", "Melde dich an, um dein Spielerprofil und deine Helden sicher mit der Cloud zu synchronisieren.", "Oyuncu profilini ve kahramanlarını güvenli bulut alanıyla eşitlemek için hesabına giriş yap.", "Войдите, чтобы синхронизировать профиль игрока и героев с защищённым облачным хранилищем.", "登录账号，将玩家档案和英雄同步到安全云端。", "Accedi al tuo account per sincronizzare il profilo giocatore e gli eroi nello spazio cloud protetto."),
        "Les jetons sont chiffrés avec Android Keystore. La synchronisation du profil se lance depuis le formulaire joueur ci-dessous." to listOf("Les jetons sont chiffrés avec Android Keystore. La synchronisation du profil se lance depuis le formulaire joueur ci-dessous.", "Tokens are encrypted with Android Keystore. Profile sync starts from the player form below.", "Tokens werden mit Android Keystore verschlüsselt. Die Profilsynchronisierung wird über das Spielerformular unten gestartet.", "Jetonlar Android Keystore ile şifrelenir. Profil eşitlemesi aşağıdaki oyuncu formundan başlatılır.", "Токены шифруются с помощью Android Keystore. Синхронизация профиля запускается из формы игрока ниже.", "令牌使用 Android Keystore 加密。请通过下方玩家表单启动档案同步。", "I token sono cifrati con Android Keystore. La sincronizzazione del profilo si avvia dal modulo giocatore qui sotto."),
        "Créer un compte" to listOf("Créer un compte", "Create an account", "Konto erstellen", "Hesap oluştur", "Создать аккаунт", "创建账号", "Crea un account"),
        "J'ai déjà un compte" to listOf("J'ai déjà un compte", "I already have an account", "Ich habe bereits ein Konto", "Zaten hesabım var", "У меня уже есть аккаунт", "我已有账号", "Ho già un account"),
        "Ces informations sont enregistrées pendant la création du compte. Tu n'auras pas à refaire une inscription dans l'espace Alliance." to listOf("Ces informations sont enregistrées pendant la création du compte. Tu n'auras pas à refaire une inscription dans l'espace Alliance.", "This information is saved when your account is created. You won't need to register again in the Alliance area.", "Diese Angaben werden bei der Kontoerstellung gespeichert. Du musst dich im Allianzbereich nicht erneut registrieren.", "Bu bilgiler hesap oluşturulurken kaydedilir. İttifak alanına yeniden kaydolman gerekmez.", "Эти данные сохраняются при создании аккаунта. Повторная регистрация в разделе альянса не потребуется.", "这些信息会在创建账号时保存。你无需在联盟空间再次注册。", "Queste informazioni vengono salvate durante la creazione dell'account. Non dovrai registrarti di nuovo nello spazio Alleanza."),
        "Pseudo dans Land of Jail" to listOf("Pseudo dans Land of Jail", "Land of Jail username", "Land-of-Jail-Spielername", "Land of Jail oyuncu adı", "Имя игрока в Land of Jail", "Land of Jail 游戏昵称", "Nome giocatore in Land of Jail"),
        "Tag de l'alliance" to listOf("Tag de l'alliance", "Alliance tag", "Allianz-Tag", "İttifak etiketi", "Тег альянса", "联盟标签", "Tag dell'alleanza"),
        "Choisis R5 uniquement si tu crées un nouvel espace d'alliance. Pour rejoindre une alliance existante, indique ton rang actuel : ta demande sera transmise aux responsables." to listOf("Choisis R5 uniquement si tu crées un nouvel espace d'alliance. Pour rejoindre une alliance existante, indique ton rang actuel : ta demande sera transmise aux responsables.", "Choose R5 only if you are creating a new alliance space. To join an existing alliance, enter your current rank; your request will be sent to its officers.", "Wähle R5 nur, wenn du einen neuen Allianzbereich erstellst. Um einer bestehenden Allianz beizutreten, gib deinen aktuellen Rang an; deine Anfrage wird an die Offiziere gesendet.", "Yalnızca yeni bir ittifak alanı oluşturuyorsan R5'i seç. Mevcut bir ittifaka katılmak için rütbeni belirt; isteğin yetkililere iletilir.", "Выбирайте R5, только если создаёте новое пространство альянса. Для вступления в существующий альянс укажите текущий ранг — запрос будет отправлен офицерам.", "仅在创建新联盟空间时选择 R5。若要加入现有联盟，请填写当前职位，申请将发送给管理人员。", "Scegli R5 solo se stai creando un nuovo spazio alleanza. Per entrare in un'alleanza esistente, indica il tuo grado attuale: la richiesta verrà inviata agli ufficiali."),
        "Actualisation…" to listOf("Actualisation…", "Refreshing…", "Aktualisierung…", "Yenileniyor…", "Обновление…", "正在刷新…", "Aggiornamento…"),
        "Le R5 se remplace en nommant un R4." to listOf("Le R5 se remplace en nommant un R4.", "The R5 role is transferred by appointing an R4.", "Die R5-Rolle wird übertragen, indem ein R4 ernannt wird.", "R5 görevi bir R4 atanarak devredilir.", "Передача роли R5 выполняется назначением R4.", "任命一名 R4 即可转交 R5 职位。", "Il ruolo R5 viene trasferito nominando un R4."),
        "Retirer du roster" to listOf("Retirer du roster", "Remove from roster", "Aus Aufstellung entfernen", "Kad rodan çıkar", "Убрать из состава", "从名单中移除", "Rimuovi dall'elenco membri"),
        "Lancer la simulation (R4 / R5)" to listOf("Lancer la simulation (R4 / R5)", "Run simulation (R4 / R5)", "Simulation starten (R4 / R5)", "Simülasyonu başlat (R4 / R5)", "Запустить симуляцию (R4 / R5)", "运行模拟（R4 / R5）", "Avvia simulazione (R4 / R5)"),
        "Alliance partagée en ligne" to listOf("Alliance partagée en ligne", "Shared alliance online", "Allianz online geteilt", "Çevrimiçi paylaşılan ittifak", "Общий альянс онлайн", "在线共享联盟", "Alleanza condivisa online"),
        "Crée l'espace cloud de ton alliance ou rejoins celui d'un autre joueur avec un code d'invitation. Le rang R5 du créateur est attribué côté serveur." to listOf("Crée l'espace cloud de ton alliance ou rejoins celui d'un autre joueur avec un code d'invitation. Le rang R5 du créateur est attribué côté serveur.", "Create your alliance's cloud space or join another player's using an invitation code. The creator's R5 rank is assigned by the server.", "Erstelle den Cloud-Bereich deiner Allianz oder tritt einem anderen Spieler per Einladungscode bei. Der R5-Rang des Erstellers wird serverseitig vergeben.", "İttifakının bulut alanını oluştur veya davet koduyla başka bir oyuncunun alanına katıl. Oluşturanın R5 rütbesi sunucu tarafından atanır.", "Создайте облачное пространство альянса или вступите в пространство другого игрока по коду приглашения. Ранг R5 создателя назначается сервером.", "创建联盟云空间，或使用邀请码加入其他玩家的空间。创建者的 R5 职位由服务器分配。", "Crea lo spazio cloud della tua alleanza oppure unisciti a quello di un altro giocatore con un codice d'invito. Il grado R5 del creatore viene assegnato dal server."),
        "Connecte-toi d'abord dans « Compte & sauvegarde cloud » pour utiliser ces fonctions." to listOf("Connecte-toi d'abord dans « Compte & sauvegarde cloud » pour utiliser ces fonctions.", "Sign in under “Account & cloud backup” first to use these features.", "Melde dich zuerst unter „Konto & Cloud-Sicherung“ an, um diese Funktionen zu nutzen.", "Bu özellikleri kullanmak için önce “Hesap ve bulut yedekleme” bölümünden giriş yap.", "Сначала войдите в разделе «Аккаунт и облачная копия», чтобы использовать эти функции.", "请先在“账号与云备份”中登录，再使用这些功能。", "Accedi prima da « Account e backup cloud » per utilizzare queste funzioni."),
        "Créer cette alliance dans le cloud" to listOf("Créer cette alliance dans le cloud", "Create this alliance in the cloud", "Diese Allianz in der Cloud erstellen", "Bu ittifakı bulutta oluştur", "Создать этот альянс в облаке", "在云端创建此联盟", "Crea questa alleanza nel cloud"),
        "Actualiser la liste des R4" to listOf("Actualiser la liste des R4", "Refresh R4 list", "R4-Liste aktualisieren", "R4 listesini yenile", "Обновить список R4", "刷新 R4 列表", "Aggiorna l'elenco degli R4"),
        "Aucun membre R4 disponible dans la liste cloud." to listOf("Aucun membre R4 disponible dans la liste cloud.", "No R4 members are available in the cloud list.", "In der Cloud-Liste sind keine R4-Mitglieder verfügbar.", "Bulut listesinde R4 üyesi bulunmuyor.", "В облачном списке нет участников R4.", "云端列表中没有可用的 R4 成员。", "Nessun membro R4 disponibile nell'elenco cloud."),
        "Générer un code d'invitation (105 membres max.)" to listOf("Générer un code d'invitation (105 membres max.)", "Generate invitation code (max. 105 members)", "Einladungscode erstellen (max. 105 Mitglieder)", "Davet kodu oluştur (en fazla 105 üye)", "Создать код приглашения (макс. 105 участников)", "生成邀请码（最多 105 名成员）", "Genera codice d'invito (massimo 105 membri)"),
        "Code reçu pour rejoindre une alliance" to listOf("Code reçu pour rejoindre une alliance", "Invitation code to join an alliance", "Erhaltener Code zum Beitritt zu einer Allianz", "İttifaka katılmak için alınan kod", "Полученный код для вступления в альянс", "加入联盟的邀请码", "Codice ricevuto per entrare in un'alleanza"),
        "Rejoindre avec ce code" to listOf("Rejoindre avec ce code", "Join with this code", "Mit diesem Code beitreten", "Bu kodla katıl", "Вступить по этому коду", "使用此代码加入", "Entra con questo codice"),
        "Confirmer le transfert" to listOf("Confirmer le transfert", "Confirm transfer", "Übertragung bestätigen", "Devri onayla", "Подтвердить передачу", "确认转让", "Conferma trasferimento"),
        "Partage une idée, signale un bug ou propose une amélioration. Tu pourras suivre la réponse du développeur ici." to listOf("Partage une idée, signale un bug ou propose une amélioration. Tu pourras suivre la réponse du développeur ici.", "Share an idea, report a bug or suggest an improvement. You can follow the developer's response here.", "Teile eine Idee, melde einen Fehler oder schlage eine Verbesserung vor. Hier kannst du die Antwort des Entwicklers verfolgen.", "Fikrini paylaş, hata bildir veya iyileştirme öner. Geliştiricinin yanıtını buradan takip edebilirsin.", "Поделитесь идеей, сообщите об ошибке или предложите улучшение. Здесь можно отслеживать ответ разработчика.", "分享想法、报告错误或提出改进建议。你可以在这里查看开发者的回复。", "Condividi un'idea, segnala un bug o proponi un miglioramento. Potrai seguire qui la risposta dello sviluppatore."),
        "Connecte-toi à ton compte pour envoyer une proposition." to listOf("Connecte-toi à ton compte pour envoyer une proposition.", "Sign in to your account to send a suggestion.", "Melde dich an, um einen Vorschlag zu senden.", "Öneri göndermek için hesabına giriş yap.", "Войдите в аккаунт, чтобы отправить предложение.", "登录账号以发送建议。", "Accedi al tuo account per inviare una proposta."),
        "Toutes les propositions · Développeur" to listOf("Toutes les propositions · Développeur", "All suggestions · Developer", "Alle Vorschläge · Entwickler", "Tüm öneriler · Geliştirici", "Все предложения · Разработчик", "所有建议 · 开发者", "Tutte le proposte · Sviluppatore"),
        "Mes propositions" to listOf("Mes propositions", "My suggestions", "Meine Vorschläge", "Önerilerim", "Мои предложения", "我的建议", "Le mie proposte"),
        "Aucune proposition pour le moment." to listOf("Aucune proposition pour le moment.", "No suggestions yet.", "Noch keine Vorschläge vorhanden.", "Henüz öneri yok.", "Пока нет предложений.", "目前还没有建议。", "Nessuna proposta al momento."),
        "Répondre à la proposition" to listOf("Répondre à la proposition", "Reply to suggestion", "Auf Vorschlag antworten", "Öneriyi yanıtla", "Ответить на предложение", "回复建议", "Rispondi alla proposta"),
        "Ta réponse au joueur" to listOf("Ta réponse au joueur", "Your reply to the player", "Deine Antwort an den Spieler", "Oyuncuya yanıtın", "Ваш ответ игроку", "给玩家的回复", "La tua risposta al giocatore"),
        "Envoyer la réponse" to listOf("Envoyer la réponse", "Send reply", "Antwort senden", "Yanıtı gönder", "Отправить ответ", "发送回复", "Invia risposta"),
        "Enregistrement…" to listOf("Enregistrement…", "Saving…", "Speichern…", "Kaydediliyor…", "Сохранение…", "正在保存…", "Salvataggio…"),
        "Package (com.justgame.jails)" to listOf("Package (com.justgame.jails)", "Package (com.justgame.jails)", "Paket (com.justgame.jails)", "Paket (com.justgame.jails)", "Пакет (com.justgame.jails)", "应用包名 (com.justgame.jails)", "Pacchetto (com.justgame.jails)"),
        "S'inscrire" to listOf("S'inscrire", "Sign up", "Registrieren", "Kaydol", "Зарегистрироваться", "注册", "Registrati"),
        "1. Statistiques d'utilisation : À autoriser" to listOf("1. Statistiques d'utilisation : À autoriser", "1. Usage access: Not allowed yet", "1. Nutzungszugriff: Noch nicht erlaubt", "1. Kullanım erişimi: Henüz izin verilmedi", "1. Доступ к статистике: ещё не разрешён", "1. 使用情况访问权限：尚未允许", "1. Dati di utilizzo: da autorizzare"),
        "1. Statistiques d'utilisation : Autorisées" to listOf("1. Statistiques d'utilisation : Autorisées", "1. Usage access: Allowed", "1. Nutzungszugriff: Erlaubt", "1. Kullanım erişimi: İzin verildi", "1. Доступ к статистике: разрешён", "1. 使用情况访问权限：已允许", "1. Dati di utilizzo: autorizzati"),
        "2. Superposition au-dessus du jeu : À autoriser" to listOf("2. Superposition au-dessus du jeu : À autoriser", "2. Display over the game: Not allowed yet", "2. Anzeige über dem Spiel: Noch nicht erlaubt", "2. Oyunun üzerinde gösterim: Henüz izin verilmedi", "2. Отображение поверх игры: ещё не разрешено", "2. 游戏上层显示：尚未允许", "2. Sovrapposizione sopra il gioco: da autorizzare"),
        "2. Superposition au-dessus du jeu : Autorisée" to listOf("2. Superposition au-dessus du jeu : Autorisée", "2. Display over the game: Allowed", "2. Anzeige über dem Spiel: Erlaubt", "2. Oyunun üzerinde gösterim: İzin verildi", "2. Отображение поверх игры: разрешено", "2. 游戏上层显示：已允许", "2. Sovrapposizione sopra il gioco: autorizzata"),
        "Si tu es le R5 qui crée l'espace cloud de l'alliance, tu deviens directement R5 sans validation. Pour une alliance déjà créée, rejoins-la d'abord comme membre puis demande au R5 actuel de te transférer le poste." to listOf("Si tu es le R5 qui crée l'espace cloud de l'alliance, tu deviens directement R5 sans validation. Pour une alliance déjà créée, rejoins-la d'abord comme membre puis demande au R5 actuel de te transférer le poste.", "If you are the R5 creating the alliance cloud space, you become R5 immediately without approval. For an existing alliance, join as a member first, then ask the current R5 to transfer the role to you.", "Wenn du als R5 den Cloud-Bereich der Allianz erstellst, wirst du ohne Bestätigung direkt R5. Bei einer bestehenden Allianz tritt zuerst als Mitglied bei und bitte dann den aktuellen R5 um die Übertragung.", "İttifakın bulut alanını oluşturan R5 sensen onay gerekmeden doğrudan R5 olursun. Mevcut bir ittifakta önce üye olarak katıl, ardından mevcut R5'ten görevi devretmesini iste.", "Если вы создаёте облачное пространство альянса как R5, вы сразу становитесь R5 без подтверждения. Для существующего альянса сначала вступите как участник, затем попросите текущего R5 передать вам должность.", "如果你是创建联盟云空间的 R5，则无需审核即可直接成为 R5。若联盟已存在，请先以成员身份加入，再请当前 R5 转让职位。", "Se sei l'R5 che crea lo spazio cloud dell'alleanza, diventi subito R5 senza approvazione. Per un'alleanza già esistente, entra prima come membro e poi chiedi all'R5 attuale di trasferirti il ruolo."),
        "Les demandes des joueurs de ton alliance apparaissent ici. Seuls les droits confirmés par un officier sont appliqués." to listOf("Les demandes des joueurs de ton alliance apparaissent ici. Seuls les droits confirmés par un officier sont appliqués.", "Requests from players in your alliance appear here. Only permissions confirmed by an officer are applied.", "Anfragen von Spielern deiner Allianz erscheinen hier. Nur von einem Offizier bestätigte Rechte werden übernommen.", "İttifakındaki oyuncuların istekleri burada görünür. Yalnızca bir yetkilinin onayladığı izinler uygulanır.", "Здесь отображаются запросы игроков вашего альянса. Применяются только права, подтверждённые офицером.", "你联盟玩家的申请会显示在这里。只有经官员确认的权限才会生效。", "Qui appaiono le richieste dei giocatori della tua alleanza. Vengono applicati solo i permessi confermati da un ufficiale."),

        "Lands of Jail détecté au premier plan." to listOf("Lands of Jail détecté au premier plan.", "Land of Jail detected in the foreground.", "Land of Jail im Vordergrund erkannt.", "Land of Jail ön planda algılandı.", "Land of Jail обнаружена на переднем плане.", "已检测到 Land of Jail 正在前台运行。", "Land of Jail rilevato in primo piano."),
        "Total 1★→5★ : 1 075 éclats (+10 recrutement). Seuil 4★ recommandé : 475 éclats." to listOf("Total 1★→5★ : 1 075 éclats (+10 recrutement). Seuil 4★ recommandé : 475 éclats.", "Total 1★→5★: 1,075 shards (+10 recruitment). Recommended 4★ threshold: 475 shards.", "Gesamt 1★→5★: 1.075 Splitter (+10 Rekrutierung). Empfohlener Schwellenwert für 4★: 475 Splitter.", "Toplam 1★→5★: 1.075 parça (+10 işe alım). Önerilen 4★ eşiği: 475 parça.", "Всего 1★→5★: 1 075 осколков (+10 за набор). Рекомендуемый порог 4★: 475 осколков.", "1★→5★总计：1,075 碎片（招募另加10）。建议达到4★的门槛：475碎片。", "Totale 1★→5★: 1.075 frammenti (+10 reclutamento). Soglia consigliata per 4★: 475 frammenti."),
        "Contrôle des données avant recommandation" to listOf("Contrôle des données avant recommandation", "Data check before recommendation", "Datenprüfung vor Empfehlungen", "Öneriden önce veri kontrolü", "Проверка данных перед рекомендацией", "推荐前的数据检查", "Controllo dei dati prima dei consigli"),
        "Robots incomplets : renseigne leurs bonus et compétences avant de les comparer." to listOf("Robots incomplets : renseigne leurs bonus et compétences avant de les comparer.", "Incomplete robots: enter their bonuses and skills before comparing them.", "Unvollständige Roboter: Trage Boni und Fähigkeiten ein, bevor du sie vergleichst.", "Eksik robotlar: Karşılaştırmadan önce bonuslarını ve becerilerini gir.", "Неполные данные роботов: укажи бонусы и навыки перед сравнением.", "机器人信息不完整：比较前请填写其加成和技能。", "Robot incompleti: inserisci bonus e abilità prima di confrontarli."),
        "Ratios de référence : vérifie toujours les consignes du chef et les règles affichées dans l’événement." to listOf("Ratios de référence : vérifie toujours les consignes du chef et les règles affichées dans l’événement.", "Reference ratios: always check the leader's instructions and the rules shown in the event.", "Referenzverhältnisse: Beachte immer die Anweisungen des Anführers und die angezeigten Ereignisregeln.", "Referans oranlar: Liderin talimatlarını ve etkinlikte gösterilen kuralları daima kontrol et.", "Эталонные соотношения: всегда проверяй указания лидера и правила события.", "参考比例：务必查看队长指示和活动中显示的规则。", "Rapporti di riferimento: controlla sempre le indicazioni del capo e le regole mostrate nell'evento."),
        "Héros du profil — compétences correspondantes" to listOf("Héros du profil — compétences correspondantes", "Profile heroes — matching skills", "Profilhelden — passende Fähigkeiten", "Profil kahramanları — eşleşen beceriler", "Герои профиля — подходящие навыки", "资料中的英雄 — 对应技能", "Eroi del profilo — abilità corrispondenti"),
        "Robots du profil — correspondances à vérifier" to listOf("Robots du profil — correspondances à vérifier", "Profile robots — matches to verify", "Profilroboter — Übereinstimmungen prüfen", "Profil robotları — doğrulanacak eşleşmeler", "Роботы профиля — совпадения для проверки", "资料中的机器人 — 待核对匹配项", "Robot del profilo — corrispondenze da verificare"),
        "Mot de passe (8 caractères minimum)" to listOf("Mot de passe (8 caractères minimum)", "Password (at least 8 characters)", "Passwort (mindestens 8 Zeichen)", "Şifre (en az 8 karakter)", "Пароль (не менее 8 символов)", "密码（至少8个字符）", "Password (minimo 8 caratteri)"),
        "Mise à jour…" to listOf("Mise à jour…", "Updating…", "Aktualisierung…", "Güncelleniyor…", "Обновление…", "正在更新…", "Aggiornamento…"),
        "Les profils synchronisés sont chargés depuis le cloud selon les droits de visibilité du rang dans l'alliance. Les ajouts manuels effectués ici restent enregistrés localement sur cet appareil." to listOf("Les profils synchronisés sont chargés depuis le cloud selon les droits de visibilité du rang dans l'alliance. Les ajouts manuels effectués ici restent enregistrés localement sur cet appareil.", "Synced profiles are loaded from the cloud according to alliance-rank visibility permissions. Manual additions here remain stored locally on this device.", "Synchronisierte Profile werden gemäß den Sichtbarkeitsrechten des Allianzrangs aus der Cloud geladen. Manuelle Ergänzungen bleiben lokal auf diesem Gerät gespeichert.", "Senkronize profiller, ittifak rütbesinin görünürlük izinlerine göre buluttan yüklenir. Buraya elle eklenenler bu cihazda yerel olarak saklanır.", "Синхронизированные профили загружаются из облака в соответствии с правами видимости ранга в альянсе. Добавления вручную сохраняются локально на этом устройстве.", "同步资料会根据联盟职位的可见权限从云端加载。此处手动添加的内容仍保存在本设备本地。", "I profili sincronizzati vengono caricati dal cloud in base ai permessi di visibilità del grado nell'alleanza. Le aggiunte manuali effettuate qui restano salvate localmente su questo dispositivo."),
        "Héros et compétences War (copier les infos)" to listOf("Héros et compétences War (copier les infos)", "War heroes and skills (copy details)", "Kriegshelden und Fähigkeiten (Infos kopieren)", "Savaş kahramanları ve becerileri (bilgileri kopyala)", "Боевые герои и навыки (скопировать данные)", "战争英雄与技能（复制信息）", "Eroi e abilità War (copia informazioni)"),
        "Actualiser le lien cloud après connexion" to listOf("Actualiser le lien cloud après connexion", "Refresh cloud link after signing in", "Cloud-Verknüpfung nach der Anmeldung aktualisieren", "Giriş yaptıktan sonra bulut bağlantısını yenile", "Обновить связь с облаком после входа", "登录后刷新云端关联", "Aggiorna il collegamento cloud dopo l'accesso"),
    )
    var translated = dictionary[source]?.getOrNull(index)
        ?: dictionary[source]?.getOrNull(1)
        ?: source
    val fragments = when (language) {
        AppLanguage.FR -> emptyMap()
        AppLanguage.EN -> mapOf(
            "Héros suivis :" to "Heroes tracked:", "Ressources :" to "Resources:", "Puissance :" to "Power:",
            "Compétences :" to "Skills:", "Robot :" to "Robot:", "Rang demandé :" to "Requested rank:",
            "À compléter" to "to complete", "profil(s) suffisamment renseigné(s)" to "profile(s) sufficiently completed",
            "à compléter" to "to complete", "Puissance (facultatif)" to "Power (optional)", "Rareté / étoiles" to "Rarity / stars",
            "Bonus :" to "Bonuses:", "Éclats de héros" to "Hero shards", "Départ :" to "From:",
            "Cible :" to "Target:", "Requis :" to "Required:", "Manquants :" to "Missing:",
            "Tomes de troupes" to "Troop tomes", "De :" to "From:", "À :" to "To:",
            "Seal of Wisdom :" to "Seal of Wisdom:", "Seal of Knowledge :" to "Seal of Knowledge:",
            "Synthèse (" to "Summary (", "Composition :" to "Composition:", "Ratios de troupes" to "Troop ratios",
            "À vérifier :" to "To verify:", "Session enregistrée :" to "Session saved:",
            "Rareté lue sur capture :" to "Rarity read from screenshot:", "Spécialité observée :" to "Observed specialty:",
            "Source :" to "Source:", "War / équipement observé :" to "Observed war / equipment:",
            "Alliance cloud liée :" to "Linked cloud alliance:", "Ton rang confirmé dans le cloud :" to "Your confirmed cloud rank:",
            "Compte joueur :" to "Player account:", "Pré-analyse IA :" to "AI pre-analysis:",
            "Héros / compétences :" to "Heroes / skills:", "non renseignée" to "not provided",
            "Catégorie" to "Category", " joueur(s)" to " player(s)", "Description non disponible" to "Description unavailable",
            "Confirmer que " to "Confirm that ", " devient R5 ? Ton propre rang passera automatiquement à R4." to " becomes R5? Your own rank will automatically change to R4.",
            "Code créé. Transmets-le uniquement aux membres de ton alliance." to "Code created. Share it only with your alliance members.",
            "Création du code impossible." to "Could not create the code.", "Invitation acceptée. Ton compte a rejoint l'alliance." to "Invitation accepted. Your account has joined the alliance.",
            "Invitation refusée." to "Invitation declined.", "Vérification…" to "Checking…", "Rejoindre avec ce code" to "Join with this code",
            "Partage une idée, signale un bug ou propose une amélioration. Tu pourras suivre la réponse du développeur ici." to "Share an idea, report a bug or suggest an improvement. You can follow the developer's response here.",
            "Toutes les propositions · Développeur" to "All suggestions · Developer", "Mes propositions" to "My suggestions",
            "Aucune proposition pour le moment." to "No suggestions yet.", "Chargement des propositions impossible." to "Could not load suggestions.",
            "Proposition envoyée. Tu recevras la réponse dans cette rubrique." to "Suggestion sent. You will receive the response in this section.",
            "Envoi impossible." to "Could not send.", "Répondre à la proposition" to "Reply to suggestion",
            "Ta réponse au joueur" to "Your reply to the player", "Réponse enregistrée et visible par le joueur." to "Reply saved and visible to the player.",
            "Enregistrement impossible." to "Could not save.", "Enregistrement…" to "Saving…", "Envoyer la réponse" to "Send reply"
        )
        AppLanguage.JA -> mapOf(
            "Héros suivis :" to "追跡中のヒーロー：",
            "Ressources :" to "資源：",
            "Puissance :" to "戦力：",
            "Compétences :" to "スキル：",
            "Robot :" to "ロボット：",
            "Rang demandé :" to "希望ランク：",
            "À compléter" to "未完了",
            "profil(s) suffisamment renseigné(s)" to "十分に入力されたプロフィール",
            "à compléter" to "未完了",
            "Puissance (facultatif)" to "戦力（任意）",
            "Rareté / étoiles" to "レア度／星",
            "Bonus :" to "ボーナス：",
            "Éclats de héros" to "ヒーローの欠片",
            "Départ :" to "開始：",
            "Cible :" to "目標：",
            "Requis :" to "必要：",
            "Manquants :" to "不足：",
            "Tomes de troupes" to "部隊の書",
            "De :" to "開始：",
            "À :" to "終了：",
            "Seal of Wisdom :" to "知恵の印：",
            "Seal of Knowledge :" to "知識の印：",
            "Synthèse (" to "概要（",
            "Composition :" to "編成：",
            "Ratios de troupes" to "部隊比率",
            "À vérifier :" to "要確認：",
            "Session enregistrée :" to "保存済みセッション：",
            "Rareté lue sur capture :" to "スクリーンショットで読み取ったレア度：",
            "Spécialité observée :" to "確認された専門分野：",
            "Source :" to "出典：",
            "War / équipement observé :" to "確認されたWar／装備：",
            "Alliance cloud liée :" to "連携済みクラウド同盟：",
            "Ton rang confirmé dans le cloud :" to "クラウドで確認されたあなたのランク：",
            "Compte joueur :" to "プレイヤーアカウント：",
            "Pré-analyse IA :" to "AI事前分析：",
            "Héros / compétences :" to "ヒーロー／スキル：",
            "non renseignée" to "未入力",
            "Catégorie" to "カテゴリ",
            " joueur(s)" to "人のプレイヤー",
            "Description non disponible" to "説明はありません",
            "Confirmer que " to "次の内容を確認します：",
            " devient R5 ? Ton propre rang passera automatiquement à R4." to "をR5に任命しますか？あなたのランクは自動的にR4になります。",
            "Code créé. Transmets-le uniquement aux membres de ton alliance." to "コードを作成しました。同盟メンバーにのみ共有してください。",
            "Création du code impossible." to "コードを作成できませんでした。",
            "Invitation acceptée. Ton compte a rejoint l'alliance." to "招待を承認しました。アカウントが同盟に参加しました。",
            "Invitation refusée." to "招待を拒否しました。",
            "Vérification…" to "確認中…",
            "Rejoindre avec ce code" to "このコードで参加",
            "Partage une idée, signale un bug ou propose une amélioration. Tu pourras suivre la réponse du développeur ici." to "アイデアの共有、バグ報告、改善案を送信できます。開発者からの返信もここで確認できます。",
            "Toutes les propositions · Développeur" to "すべての提案 · 開発者",
            "Mes propositions" to "自分の提案",
            "Aucune proposition pour le moment." to "提案はまだありません。",
            "Chargement des propositions impossible." to "提案を読み込めませんでした。",
            "Proposition envoyée. Tu recevras la réponse dans cette rubrique." to "提案を送信しました。この欄で返信を確認できます。",
            "Envoi impossible." to "送信できませんでした。",
            "Répondre à la proposition" to "提案に返信",
            "Ta réponse au joueur" to "プレイヤーへの返信",
            "Réponse enregistrée et visible par le joueur." to "返信を保存しました。プレイヤーに表示されます。",
            "Enregistrement impossible." to "保存できませんでした。",
            "Enregistrement…" to "保存中…",
            "Envoyer la réponse" to "返信を送信"
        )
        AppLanguage.KO -> mapOf(
            "Héros suivis :" to "추적 중인 영웅:",
            "Ressources :" to "자원:",
            "Puissance :" to "전투력:",
            "Compétences :" to "스킬:",
            "Robot :" to "로봇:",
            "Rang demandé :" to "요청 등급:",
            "À compléter" to "완료 필요",
            "profil(s) suffisamment renseigné(s)" to "정보가 충분히 입력된 프로필",
            "à compléter" to "완료 필요",
            "Puissance (facultatif)" to "전투력(선택 사항)",
            "Rareté / étoiles" to "희귀도 / 별",
            "Bonus :" to "보너스:",
            "Éclats de héros" to "영웅 조각",
            "Départ :" to "시작:",
            "Cible :" to "목표:",
            "Requis :" to "필요:",
            "Manquants :" to "부족:",
            "Tomes de troupes" to "부대 교본",
            "De :" to "시작:",
            "À :" to "끝:",
            "Seal of Wisdom :" to "지혜의 인장:",
            "Seal of Knowledge :" to "지식의 인장:",
            "Synthèse (" to "요약 (",
            "Composition :" to "편성:",
            "Ratios de troupes" to "부대 비율",
            "À vérifier :" to "확인 필요:",
            "Session enregistrée :" to "저장된 세션:",
            "Rareté lue sur capture :" to "스크린샷에서 인식한 희귀도:",
            "Spécialité observée :" to "확인된 특성:",
            "Source :" to "출처:",
            "War / équipement observé :" to "확인된 War / 장비:",
            "Alliance cloud liée :" to "연결된 클라우드 연맹:",
            "Ton rang confirmé dans le cloud :" to "클라우드에서 확인된 내 등급:",
            "Compte joueur :" to "플레이어 계정:",
            "Pré-analyse IA :" to "AI 사전 분석:",
            "Héros / compétences :" to "영웅 / 스킬:",
            "non renseignée" to "입력되지 않음",
            "Catégorie" to "카테고리",
            " joueur(s)" to "명의 플레이어",
            "Description non disponible" to "설명이 없습니다",
            "Confirmer que " to "다음 내용을 확인하시겠습니까: ",
            " devient R5 ? Ton propre rang passera automatiquement à R4." to "을 R5로 임명할까요? 내 등급은 자동으로 R4가 됩니다.",
            "Code créé. Transmets-le uniquement aux membres de ton alliance." to "코드가 생성되었습니다. 연맹원에게만 공유하세요.",
            "Création du code impossible." to "코드를 생성할 수 없습니다.",
            "Invitation acceptée. Ton compte a rejoint l'alliance." to "초대를 수락했습니다. 계정이 연맹에 가입했습니다.",
            "Invitation refusée." to "초대를 거절했습니다.",
            "Vérification…" to "확인 중…",
            "Rejoindre avec ce code" to "이 코드로 가입",
            "Partage une idée, signale un bug ou propose une amélioration. Tu pourras suivre la réponse du développeur ici." to "아이디어를 공유하거나 버그 및 개선 사항을 제안하세요. 개발자의 답변도 여기서 확인할 수 있습니다.",
            "Toutes les propositions · Développeur" to "모든 제안 · 개발자",
            "Mes propositions" to "내 제안",
            "Aucune proposition pour le moment." to "아직 제안이 없습니다.",
            "Chargement des propositions impossible." to "제안을 불러올 수 없습니다.",
            "Proposition envoyée. Tu recevras la réponse dans cette rubrique." to "제안이 전송되었습니다. 이 항목에서 답변을 확인할 수 있습니다.",
            "Envoi impossible." to "전송할 수 없습니다.",
            "Répondre à la proposition" to "제안에 답변",
            "Ta réponse au joueur" to "플레이어에게 보낼 답변",
            "Réponse enregistrée et visible par le joueur." to "답변이 저장되어 플레이어에게 표시됩니다.",
            "Enregistrement impossible." to "저장할 수 없습니다.",
            "Enregistrement…" to "저장 중…",
            "Envoyer la réponse" to "답변 보내기"
        )
        AppLanguage.DE -> mapOf(
            "Héros suivis :" to "Verfolgte Helden:", "Ressources :" to "Ressourcen:", "Puissance :" to "Macht:",
            "Compétences :" to "Fähigkeiten:", "Robot :" to "Roboter:", "Rang demandé :" to "Angeforderter Rang:",
            "À compléter" to "noch zu vervollständigen", "profil(s) suffisamment renseigné(s)" to "ausreichend ausgefüllte(s) Profil(e)",
            "à compléter" to "zu vervollständigen", "Puissance (facultatif)" to "Macht (optional)", "Rareté / étoiles" to "Seltenheit / Sterne",
            "Bonus :" to "Boni:", "Éclats de héros" to "Heldensplitter", "Départ :" to "Von:",
            "Cible :" to "Ziel:", "Requis :" to "Benötigt:", "Manquants :" to "Fehlend:",
            "Tomes de troupes" to "Truppenbände", "De :" to "Von:", "À :" to "Bis:",
            "Seal of Wisdom :" to "Seal of Wisdom:", "Seal of Knowledge :" to "Seal of Knowledge:",
            "Synthèse (" to "Zusammenfassung (", "Composition :" to "Zusammensetzung:", "Ratios de troupes" to "Truppenverhältnisse",
            "À vérifier :" to "Zu prüfen:", "Session enregistrée :" to "Sitzung gespeichert:",
            "Rareté lue sur capture :" to "Seltenheit aus Screenshot:", "Spécialité observée :" to "Beobachteter Schwerpunkt:",
            "Source :" to "Quelle:", "War / équipement observé :" to "Beobachteter Krieg / Ausrüstung:",
            "Alliance cloud liée :" to "Verknüpfte Cloud-Allianz:", "Ton rang confirmé dans le cloud :" to "Dein bestätigter Cloud-Rang:",
            "Compte joueur :" to "Spielerkonto:", "Pré-analyse IA :" to "KI-Voranalyse:",
            "Héros / compétences :" to "Helden / Fähigkeiten:", "non renseignée" to "nicht angegeben",
            "Catégorie" to "Kategorie", " joueur(s)" to " Spieler", "Description non disponible" to "Beschreibung nicht verfügbar",
            "Confirmer que " to "Bestätigen, dass ", " devient R5 ? Ton propre rang passera automatiquement à R4." to " R5 wird? Dein eigener Rang wechselt automatisch zu R4.",
            "Code créé. Transmets-le uniquement aux membres de ton alliance." to "Code erstellt. Teile ihn nur mit Mitgliedern deiner Allianz.",
            "Création du code impossible." to "Code konnte nicht erstellt werden.", "Invitation acceptée. Ton compte a rejoint l'alliance." to "Einladung angenommen. Dein Konto ist der Allianz beigetreten.",
            "Invitation refusée." to "Einladung abgelehnt.", "Vérification…" to "Wird überprüft…", "Rejoindre avec ce code" to "Mit diesem Code beitreten",
            "Partage une idée, signale un bug ou propose une amélioration. Tu pourras suivre la réponse du développeur ici." to "Teile eine Idee, melde einen Fehler oder schlage eine Verbesserung vor. Die Antwort des Entwicklers kannst du hier verfolgen.",
            "Toutes les propositions · Développeur" to "Alle Vorschläge · Entwickler", "Mes propositions" to "Meine Vorschläge",
            "Aucune proposition pour le moment." to "Noch keine Vorschläge.", "Chargement des propositions impossible." to "Vorschläge konnten nicht geladen werden.",
            "Proposition envoyée. Tu recevras la réponse dans cette rubrique." to "Vorschlag gesendet. Du erhältst die Antwort in diesem Bereich.",
            "Envoi impossible." to "Senden fehlgeschlagen.", "Répondre à la proposition" to "Auf Vorschlag antworten",
            "Ta réponse au joueur" to "Deine Antwort an den Spieler", "Réponse enregistrée et visible par le joueur." to "Antwort gespeichert und für den Spieler sichtbar.",
            "Enregistrement impossible." to "Speichern fehlgeschlagen.", "Enregistrement…" to "Wird gespeichert…", "Envoyer la réponse" to "Antwort senden"
        )
        AppLanguage.TR -> mapOf(
            "Héros suivis :" to "Takip edilen kahramanlar:", "Ressources :" to "Kaynaklar:", "Puissance :" to "Güç:",
            "Compétences :" to "Beceriler:", "Robot :" to "Robot:", "Rang demandé :" to "İstenen rütbe:",
            "À compléter" to "tamamlanacak", "profil(s) suffisamment renseigné(s)" to "yeterince tamamlanmış profil",
            "à compléter" to "tamamlanacak", "Puissance (facultatif)" to "Güç (isteğe bağlı)", "Rareté / étoiles" to "Nadirlik / yıldız",
            "Bonus :" to "Bonuslar:", "Éclats de héros" to "Kahraman parçaları", "Départ :" to "Başlangıç:",
            "Cible :" to "Hedef:", "Requis :" to "Gerekli:", "Manquants :" to "Eksik:",
            "Tomes de troupes" to "Birlik ciltleri", "De :" to "Şuradan:", "À :" to "Şuraya:",
            "Seal of Wisdom :" to "Bilgelik Mührü:", "Seal of Knowledge :" to "Bilgi Mührü:",
            "Synthèse (" to "Özet (", "Composition :" to "Dizilim:", "Ratios de troupes" to "Birlik oranları",
            "À vérifier :" to "Kontrol edilecek:", "Session enregistrée :" to "Oturum kaydedildi:",
            "Rareté lue sur capture :" to "Ekran görüntüsünden okunan nadirlik:", "Spécialité observée :" to "Gözlemlenen uzmanlık:",
            "Source :" to "Kaynak:", "War / équipement observé :" to "Gözlemlenen savaş / ekipman:",
            "Alliance cloud liée :" to "Bağlı bulut ittifakı:", "Ton rang confirmé dans le cloud :" to "Bulutta doğrulanan rütben:",
            "Compte joueur :" to "Oyuncu hesabı:", "Pré-analyse IA :" to "Yapay zekâ ön analizi:",
            "Héros / compétences :" to "Kahramanlar / beceriler:", "non renseignée" to "belirtilmemiş",
            "Catégorie" to "Kategori", " joueur(s)" to " oyuncu", "Description non disponible" to "Açıklama mevcut değil",
            "Confirmer que " to "Şunu onayla: ", " devient R5 ? Ton propre rang passera automatiquement à R4." to " R5 olacak mı? Kendi rütben otomatik olarak R4'e düşer.",
            "Code créé. Transmets-le uniquement aux membres de ton alliance." to "Kod oluşturuldu. Yalnızca ittifak üyelerine ilet.",
            "Création du code impossible." to "Kod oluşturulamadı.", "Invitation acceptée. Ton compte a rejoint l'alliance." to "Davet kabul edildi. Hesabın ittifaka katıldı.",
            "Invitation refusée." to "Davet reddedildi.", "Vérification…" to "Kontrol ediliyor…", "Rejoindre avec ce code" to "Bu kodla katıl",
            "Partage une idée, signale un bug ou propose une amélioration. Tu pourras suivre la réponse du développeur ici." to "Fikrini paylaş, hata bildir veya iyileştirme öner. Geliştiricinin yanıtını buradan takip edebilirsin.",
            "Toutes les propositions · Développeur" to "Tüm öneriler · Geliştirici", "Mes propositions" to "Önerilerim",
            "Aucune proposition pour le moment." to "Henüz öneri yok.", "Chargement des propositions impossible." to "Öneriler yüklenemedi.",
            "Proposition envoyée. Tu recevras la réponse dans cette rubrique." to "Öneri gönderildi. Yanıtı bu bölümde alacaksın.",
            "Envoi impossible." to "Gönderilemedi.", "Répondre à la proposition" to "Öneriyi yanıtla",
            "Ta réponse au joueur" to "Oyuncuya yanıtın", "Réponse enregistrée et visible par le joueur." to "Yanıt kaydedildi ve oyuncu tarafından görülebilir.",
            "Enregistrement impossible." to "Kaydedilemedi.", "Enregistrement…" to "Kaydediliyor…", "Envoyer la réponse" to "Yanıtı gönder"
        )
        AppLanguage.RU -> mapOf(
            "Héros suivis :" to "Отслеживаемые герои:", "Ressources :" to "Ресурсы:", "Puissance :" to "Мощь:",
            "Compétences :" to "Навыки:", "Robot :" to "Робот:", "Rang demandé :" to "Запрошенный ранг:",
            "À compléter" to "нужно заполнить", "profil(s) suffisamment renseigné(s)" to "достаточно заполненных профилей",
            "à compléter" to "нужно заполнить", "Puissance (facultatif)" to "Мощь (необязательно)", "Rareté / étoiles" to "Редкость / звёзды",
            "Bonus :" to "Бонусы:", "Éclats de héros" to "Осколки героев", "Départ :" to "От:",
            "Cible :" to "Цель:", "Requis :" to "Требуется:", "Manquants :" to "Не хватает:",
            "Tomes de troupes" to "Тома войск", "De :" to "От:", "À :" to "До:",
            "Seal of Wisdom :" to "Печать мудрости:", "Seal of Knowledge :" to "Печать знаний:",
            "Synthèse (" to "Сводка (", "Composition :" to "Состав:", "Ratios de troupes" to "Соотношение войск",
            "À vérifier :" to "Проверить:", "Session enregistrée :" to "Сеанс сохранён:",
            "Rareté lue sur capture :" to "Редкость со снимка:", "Spécialité observée :" to "Замеченная специализация:",
            "Source :" to "Источник:", "War / équipement observé :" to "Замеченная война / экипировка:",
            "Alliance cloud liée :" to "Связанный облачный альянс:", "Ton rang confirmé dans le cloud :" to "Ваш ранг, подтверждённый в облаке:",
            "Compte joueur :" to "Аккаунт игрока:", "Pré-analyse IA :" to "Предварительный анализ ИИ:",
            "Héros / compétences :" to "Герои / навыки:", "non renseignée" to "не указано",
            "Catégorie" to "Категория", " joueur(s)" to " игрок(ов)", "Description non disponible" to "Описание недоступно",
            "Confirmer que " to "Подтвердить, что ", " devient R5 ? Ton propre rang passera automatiquement à R4." to " станет R5? Ваш собственный ранг автоматически изменится на R4.",
            "Code créé. Transmets-le uniquement aux membres de ton alliance." to "Код создан. Передавайте его только участникам своего альянса.",
            "Création du code impossible." to "Не удалось создать код.", "Invitation acceptée. Ton compte a rejoint l'alliance." to "Приглашение принято. Ваш аккаунт присоединился к альянсу.",
            "Invitation refusée." to "Приглашение отклонено.", "Vérification…" to "Проверка…", "Rejoindre avec ce code" to "Вступить по этому коду",
            "Partage une idée, signale un bug ou propose une amélioration. Tu pourras suivre la réponse du développeur ici." to "Поделитесь идеей, сообщите об ошибке или предложите улучшение. Ответ разработчика можно будет увидеть здесь.",
            "Toutes les propositions · Développeur" to "Все предложения · Разработчик", "Mes propositions" to "Мои предложения",
            "Aucune proposition pour le moment." to "Пока нет предложений.", "Chargement des propositions impossible." to "Не удалось загрузить предложения.",
            "Proposition envoyée. Tu recevras la réponse dans cette rubrique." to "Предложение отправлено. Ответ появится в этом разделе.",
            "Envoi impossible." to "Не удалось отправить.", "Répondre à la proposition" to "Ответить на предложение",
            "Ta réponse au joueur" to "Ваш ответ игроку", "Réponse enregistrée et visible par le joueur." to "Ответ сохранён и виден игроку.",
            "Enregistrement impossible." to "Не удалось сохранить.", "Enregistrement…" to "Сохранение…", "Envoyer la réponse" to "Отправить ответ"
        )
        AppLanguage.ZH -> mapOf(
            "Héros suivis :" to "已跟踪英雄：", "Ressources :" to "资源：", "Puissance :" to "战力：",
            "Compétences :" to "技能：", "Robot :" to "机器人：", "Rang demandé :" to "申请职位：",
            "À compléter" to "待完善", "profil(s) suffisamment renseigné(s)" to "已完善的资料",
            "à compléter" to "待完善", "Puissance (facultatif)" to "战力（可选）", "Rareté / étoiles" to "稀有度 / 星级",
            "Bonus :" to "加成：", "Éclats de héros" to "英雄碎片", "Départ :" to "起始：",
            "Cible :" to "目标：", "Requis :" to "需要：", "Manquants :" to "缺少：",
            "Tomes de troupes" to "部队手册", "De :" to "从：", "À :" to "至：",
            "Seal of Wisdom :" to "智慧印章：", "Seal of Knowledge :" to "知识印章：",
            "Synthèse (" to "摘要（", "Composition :" to "阵容：", "Ratios de troupes" to "部队比例",
            "À vérifier :" to "待核实：", "Session enregistrée :" to "会话已保存：",
            "Rareté lue sur capture :" to "截图识别的稀有度：", "Spécialité observée :" to "观察到的专长：",
            "Source :" to "来源：", "War / équipement observé :" to "观察到的战争 / 装备：",
            "Alliance cloud liée :" to "已关联的云端联盟：", "Ton rang confirmé dans le cloud :" to "云端确认的职位：",
            "Compte joueur :" to "玩家账户：", "Pré-analyse IA :" to "AI 初步分析：",
            "Héros / compétences :" to "英雄 / 技能：", "non renseignée" to "未填写",
            "Catégorie" to "类别", " joueur(s)" to " 名玩家", "Description non disponible" to "暂无描述",
            "Confirmer que " to "确认 ", " devient R5 ? Ton propre rang passera automatiquement à R4." to " 成为 R5？你的职位将自动变为 R4。",
            "Code créé. Transmets-le uniquement aux membres de ton alliance." to "邀请码已创建。请仅分享给联盟成员。",
            "Création du code impossible." to "无法创建邀请码。", "Invitation acceptée. Ton compte a rejoint l'alliance." to "邀请已接受，你的账户已加入联盟。",
            "Invitation refusée." to "邀请已拒绝。", "Vérification…" to "正在验证…", "Rejoindre avec ce code" to "使用此邀请码加入",
            "Partage une idée, signale un bug ou propose une amélioration. Tu pourras suivre la réponse du développeur ici." to "分享想法、报告错误或提出改进建议。你可以在这里查看开发者的回复。",
            "Toutes les propositions · Développeur" to "全部建议 · 开发者", "Mes propositions" to "我的建议",
            "Aucune proposition pour le moment." to "目前没有建议。", "Chargement des propositions impossible." to "无法加载建议。",
            "Proposition envoyée. Tu recevras la réponse dans cette rubrique." to "建议已发送，你会在此栏目收到回复。",
            "Envoi impossible." to "发送失败。", "Répondre à la proposition" to "回复建议",
            "Ta réponse au joueur" to "给玩家的回复", "Réponse enregistrée et visible par le joueur." to "回复已保存，玩家可以查看。",
            "Enregistrement impossible." to "保存失败。", "Enregistrement…" to "正在保存…", "Envoyer la réponse" to "发送回复"
        )
        AppLanguage.IT -> mapOf(
            "Héros suivis :" to "Eroi seguiti:", "Ressources :" to "Risorse:", "Puissance :" to "Potenza:",
            "Compétences :" to "Abilità:", "Robot :" to "Robot:", "Rang demandé :" to "Ruolo richiesto:",
            "À compléter" to "Da completare", "profil(s) suffisamment renseigné(s)" to "profilo/i compilato/i a sufficienza",
            "à compléter" to "da completare", "Puissance (facultatif)" to "Potenza (facoltativa)", "Rareté / étoiles" to "Rarità / stelle",
            "Bonus :" to "Bonus:", "Éclats de héros" to "Frammenti eroe", "Départ :" to "Partenza:",
            "Cible :" to "Obiettivo:", "Requis :" to "Richiesto:", "Manquants :" to "Mancanti:",
            "Tomes de troupes" to "Manuali delle truppe", "De :" to "Da:", "À :" to "A:",
            "Composition :" to "Composizione:", "Ratios de troupes" to "Rapporti delle truppe",
            "À vérifier :" to "Da verificare:", "Session enregistrée :" to "Sessione salvata:",
            "Source :" to "Fonte:", "Compte joueur :" to "Account giocatore:",
            "Catégorie" to "Categoria", "Description non disponible" to "Descrizione non disponibile",
            "Vérification…" to "Verifica…", "Rejoindre avec ce code" to "Unisciti con questo codice"
        ,
            "Seal of Wisdom :" to "Sigillo della saggezza:",
            "Seal of Knowledge :" to "Sigillo della conoscenza:",
            "Synthèse (" to "Riepilogo (",
            "Rareté lue sur capture :" to "Rarità letta dallo screenshot:",
            "Spécialité observée :" to "Specialità osservata:",
            "War / équipement observé :" to "War / equipaggiamento osservati:",
            "Alliance cloud liée :" to "Alleanza cloud collegata:",
            "Ton rang confirmé dans le cloud :" to "Il tuo grado confermato nel cloud:",
            "Pré-analyse IA :" to "Pre-analisi IA:",
            "Héros / compétences :" to "Eroi / abilità:",
            "non renseignée" to "non indicata",
            " joueur(s)" to " giocatore/i",
            "Confirmer que " to "Confermi che ",
            " devient R5 ? Ton propre rang passera automatiquement à R4." to " diventi R5? Il tuo grado passerà automaticamente a R4.",
            "Code créé. Transmets-le uniquement aux membres de ton alliance." to "Codice creato. Condividilo solo con i membri della tua alleanza.",
            "Création du code impossible." to "Impossibile creare il codice.",
            "Invitation acceptée. Ton compte a rejoint l'alliance." to "Invito accettato. Il tuo account è entrato nell'alleanza.",
            "Invitation refusée." to "Invito rifiutato.",
            "Partage une idée, signale un bug ou propose une amélioration. Tu pourras suivre la réponse du développeur ici." to "Condividi un'idea, segnala un bug o proponi un miglioramento. Potrai seguire qui la risposta dello sviluppatore.",
            "Toutes les propositions · Développeur" to "Tutte le proposte · Sviluppatore",
            "Mes propositions" to "Le mie proposte",
            "Aucune proposition pour le moment." to "Nessuna proposta al momento.",
            "Chargement des propositions impossible." to "Impossibile caricare le proposte.",
            "Proposition envoyée. Tu recevras la réponse dans cette rubrique." to "Proposta inviata. Riceverai la risposta in questa sezione.",
            "Envoi impossible." to "Invio non riuscito.",
            "Répondre à la proposition" to "Rispondi alla proposta",
            "Ta réponse au joueur" to "La tua risposta al giocatore",
            "Réponse enregistrée et visible par le joueur." to "Risposta salvata e visibile al giocatore.",
            "Enregistrement impossible." to "Salvataggio non riuscito.",
            "Enregistrement…" to "Salvataggio…",
            "Envoyer la réponse" to "Invia risposta"
        )
    }
    val extraFragments = when (language) {
        AppLanguage.FR -> emptyMap()
        AppLanguage.EN -> mapOf(
            "Lands of Jail détecté au premier plan." to "Lands of Jail detected in the foreground.",
            "héros référencés" to "heroes listed", " héros suivis sur ton compte" to " heroes tracked on your account",
            "Champs précis à vérifier :" to "Specific fields to verify:", "Champs à vérifier :" to "Fields to verify:",
            "Équipement" to "Equipment", "Type à confirmer" to "Type to confirm", "Incertain" to "Uncertain",
            "Rareté :" to "Rarity:", "Saison :" to "Season:", "Classe :" to "Class:",
            "Puissance actuelle :" to "Current power:", "Non capturée" to "Not captured",
            "affichage tronqué" to "truncated display",
            "Règle d'or dès Niv. 9 : gardez le Centre de communications à Niv." to "Golden rule from Lv. 9: keep the Communications Center at Lv.",
            "Total 1★→5★ : 1 075 éclats (+10 recrutement). Seuil 4★ recommandé : 475 éclats." to "Total 1★→5★: 1,075 shards (+10 recruitment). Recommended 4★ threshold: 475 shards.",
            "Héros du profil — compétences correspondantes" to "Profile heroes — matching skills",
            "Robots du profil — correspondances à vérifier" to "Profile robots — matches to verify",
            "Mot de passe (8 caractères minimum)" to "Password (at least 8 characters)",
            "Profil :" to "Profile:", " avec compétence War identifiée · " to " with identified War skill · ",
            " héros · " to " heroes · ", " robots · " to " robots · ",
            " avec bonus ou compétence renseigné." to " with a bonus or skill recorded.",
            "Toi :" to "You:", " héros analysés" to " heroes analyzed",
            "Mise à jour…" to "Updating…",
            "Les profils synchronisés sont chargés depuis le cloud selon les droits de visibilité du rang dans l'alliance. Les ajouts manuels effectués ici restent enregistrés localement sur cet appareil." to "Synced profiles are loaded from the cloud according to alliance-rank visibility permissions. Manual additions made here remain stored locally on this device.",
            "Héros et compétences War (copier les infos)" to "Heroes and War skills (paste information)",
            "Actualiser le lien cloud après connexion" to "Refresh the cloud link after signing in",
            "Création…" to "Creating…", "Génération…" to "Generating…"
        )
        AppLanguage.JA -> mapOf(
            "Lands of Jail détecté au premier plan." to "Lands of Jailを前面で検出しました。",
            "héros référencés" to "人のヒーローを登録",
            " héros suivis sur ton compte" to "人のヒーローをアカウントで追跡中",
            "Champs précis à vérifier :" to "確認が必要な項目：",
            "Champs à vérifier :" to "確認項目：",
            "Équipement" to "装備",
            "Type à confirmer" to "種類を要確認",
            "Incertain" to "未確認",
            "Rareté :" to "レア度：",
            "Saison :" to "シーズン：",
            "Classe :" to "クラス：",
            "Puissance actuelle :" to "現在の戦力：",
            "Non capturée" to "未取得",
            "affichage tronqué" to "表示が途中で切れています",
            "Règle d'or dès Niv. 9 : gardez le Centre de communications à Niv." to "レベル9からの重要ルール：通信センターを次のレベルに維持",
            "Total 1★→5★ : 1 075 éclats (+10 recrutement). Seuil 4★ recommandé : 475 éclats." to "1★から5★までの合計：欠片1,075個（募集分10個を含む）。推奨4★到達数：欠片475個。",
            "Héros du profil — compétences correspondantes" to "プロフィールのヒーロー — 対応するスキル",
            "Robots du profil — correspondances à vérifier" to "プロフィールのロボット — 照合が必要",
            "Mot de passe (8 caractères minimum)" to "パスワード（8文字以上）",
            "Profil :" to "プロフィール：",
            " avec compétence War identifiée · " to "人はWarスキルを確認済み · ",
            " héros · " to "人のヒーロー · ",
            " robots · " to "体のロボット · ",
            " avec bonus ou compétence renseigné." to "人はボーナスまたはスキルを登録済み。",
            "Toi :" to "あなた：",
            " héros analysés" to "人のヒーローを分析済み",
            "Mise à jour…" to "更新中…",
            "Les profils synchronisés sont chargés depuis le cloud selon les droits de visibilité du rang dans l'alliance. Les ajouts manuels effectués ici restent enregistrés localement sur cet appareil." to "同期されたプロフィールは同盟ランクの閲覧権限に応じてクラウドから読み込まれます。ここで手動追加した内容はこの端末に保存されます。",
            "Héros et compétences War (copier les infos)" to "ヒーローとWarスキル（情報をコピー）",
            "Actualiser le lien cloud après connexion" to "ログイン後にクラウド連携を更新",
            "Création…" to "作成中…",
            "Génération…" to "生成中…"
        )
        AppLanguage.KO -> mapOf(
            "Lands of Jail détecté au premier plan." to "Lands of Jail이 전면에서 감지되었습니다.",
            "héros référencés" to "명의 영웅 등록",
            " héros suivis sur ton compte" to "명의 영웅을 계정에서 추적 중",
            "Champs précis à vérifier :" to "확인할 세부 항목:",
            "Champs à vérifier :" to "확인할 항목:",
            "Équipement" to "장비",
            "Type à confirmer" to "유형 확인 필요",
            "Incertain" to "불확실",
            "Rareté :" to "희귀도:",
            "Saison :" to "시즌:",
            "Classe :" to "직업:",
            "Puissance actuelle :" to "현재 전투력:",
            "Non capturée" to "캡처되지 않음",
            "affichage tronqué" to "표시가 잘렸습니다",
            "Règle d'or dès Niv. 9 : gardez le Centre de communications à Niv." to "레벨 9부터 황금 규칙: 통신 센터를 다음 레벨로 유지",
            "Total 1★→5★ : 1 075 éclats (+10 recrutement). Seuil 4★ recommandé : 475 éclats." to "1★→5★ 총합: 조각 1,075개(모집 10개 포함). 권장 4★ 기준: 조각 475개.",
            "Héros du profil — compétences correspondantes" to "프로필 영웅 — 해당 스킬",
            "Robots du profil — correspondances à vérifier" to "프로필 로봇 — 확인할 일치 항목",
            "Mot de passe (8 caractères minimum)" to "비밀번호(최소 8자)",
            "Profil :" to "프로필:",
            " avec compétence War identifiée · " to "명은 War 스킬 확인됨 · ",
            " héros · " to "명 영웅 · ",
            " robots · " to "대 로봇 · ",
            " avec bonus ou compétence renseigné." to "명은 보너스 또는 스킬이 입력됨.",
            "Toi :" to "나:",
            " héros analysés" to "명의 영웅 분석 완료",
            "Mise à jour…" to "업데이트 중…",
            "Les profils synchronisés sont chargés depuis le cloud selon les droits de visibilité du rang dans l'alliance. Les ajouts manuels effectués ici restent enregistrés localement sur cet appareil." to "동기화된 프로필은 연맹 등급의 공개 권한에 따라 클라우드에서 불러옵니다. 여기서 수동으로 추가한 내용은 이 기기에 저장됩니다.",
            "Héros et compétences War (copier les infos)" to "영웅 및 War 스킬(정보 복사)",
            "Actualiser le lien cloud après connexion" to "로그인 후 클라우드 연결 새로고침",
            "Création…" to "생성 중…",
            "Génération…" to "생성 중…"
        )
        AppLanguage.DE -> mapOf(
            "Lands of Jail détecté au premier plan." to "Lands of Jail im Vordergrund erkannt.",
            "héros référencés" to "Helden im Katalog", " héros suivis sur ton compte" to " Helden in deinem Konto verfolgt",
            "Champs précis à vérifier :" to "Zu prüfende Felder:", "Champs à vérifier :" to "Zu prüfende Felder:",
            "Équipement" to "Ausrüstung", "Type à confirmer" to "Typ bestätigen", "Incertain" to "Unsicher",
            "Rareté :" to "Seltenheit:", "Saison :" to "Saison:", "Classe :" to "Klasse:",
            "Puissance actuelle :" to "Aktuelle Macht:", "Non capturée" to "Nicht erfasst",
            "affichage tronqué" to "abgeschnittene Anzeige",
            "Règle d'or dès Niv. 9 : gardez le Centre de communications à Niv." to "Goldene Regel ab Stufe 9: Kommunikationszentrum auf Stufe halten",
            "Total 1★→5★ : 1 075 éclats (+10 recrutement). Seuil 4★ recommandé : 475 éclats." to "Gesamt 1★→5★: 1.075 Splitter (+10 Rekrutierungen). Empfohlene 4★-Schwelle: 475 Splitter.",
            "Héros du profil — compétences correspondantes" to "Profilhelden — passende Fähigkeiten",
            "Robots du profil — correspondances à vérifier" to "Profil-Roboter — Übereinstimmungen prüfen",
            "Mot de passe (8 caractères minimum)" to "Passwort (mindestens 8 Zeichen)",
            "Profil :" to "Profil:", " avec compétence War identifiée · " to " mit erkannter War-Fähigkeit · ",
            " héros · " to " Helden · ", " robots · " to " Roboter · ",
            " avec bonus ou compétence renseigné." to " mit eingetragenem Bonus oder Fähigkeit.",
            "Toi :" to "Du:", " héros analysés" to " analysierte Helden",
            "Mise à jour…" to "Wird aktualisiert…",
            "Les profils synchronisés sont chargés depuis le cloud selon les droits de visibilité du rang dans l'alliance. Les ajouts manuels effectués ici restent enregistrés localement sur cet appareil." to "Synchronisierte Profile werden gemäß den Sichtbarkeitsrechten des Allianzrangs aus der Cloud geladen. Manuelle Ergänzungen bleiben lokal auf diesem Gerät gespeichert.",
            "Héros et compétences War (copier les infos)" to "Helden und War-Fähigkeiten (Informationen einfügen)",
            "Actualiser le lien cloud après connexion" to "Cloud-Verknüpfung nach der Anmeldung aktualisieren",
            "Création…" to "Wird erstellt…", "Génération…" to "Wird generiert…"
        )
        AppLanguage.TR -> mapOf(
            "Lands of Jail détecté au premier plan." to "Lands of Jail ön planda algılandı.",
            "héros référencés" to "kayıtlı kahraman", " héros suivis sur ton compte" to " hesabında takip edilen kahraman",
            "Champs précis à vérifier :" to "Kontrol edilecek alanlar:", "Champs à vérifier :" to "Kontrol edilecek alanlar:",
            "Équipement" to "Ekipman", "Type à confirmer" to "Doğrulanacak tür", "Incertain" to "Belirsiz",
            "Rareté :" to "Nadirlik:", "Saison :" to "Sezon:", "Classe :" to "Sınıf:",
            "Puissance actuelle :" to "Mevcut güç:", "Non capturée" to "Yakalanmadı",
            "affichage tronqué" to "kesilmiş görüntü",
            "Règle d'or dès Niv. 9 : gardez le Centre de communications à Niv." to "9. seviyeden itibaren altın kural: İletişim Merkezi seviyesini şu düzeyde tutun:",
            "Total 1★→5★ : 1 075 éclats (+10 recrutement). Seuil 4★ recommandé : 475 éclats." to "Toplam 1★→5★: 1.075 parça (+10 işe alım). Önerilen 4★ eşiği: 475 parça.",
            "Héros du profil — compétences correspondantes" to "Profil kahramanları — eşleşen beceriler",
            "Robots du profil — correspondances à vérifier" to "Profil robotları — kontrol edilecek eşleşmeler",
            "Mot de passe (8 caractères minimum)" to "Şifre (en az 8 karakter)",
            "Profil :" to "Profil:", " avec compétence War identifiée · " to " tanımlanan War becerisiyle · ",
            " héros · " to " kahraman · ", " robots · " to " robot · ",
            " avec bonus ou compétence renseigné." to " bonusu veya becerisi girilmiş.",
            "Toi :" to "Sen:", " héros analysés" to " analiz edilen kahraman",
            "Mise à jour…" to "Güncelleniyor…",
            "Les profils synchronisés sont chargés depuis le cloud selon les droits de visibilité du rang dans l'alliance. Les ajouts manuels effectués ici restent enregistrés localement sur cet appareil." to "Senkronize profiller, ittifak rütbesinin görünürlük izinlerine göre buluttan yüklenir. Burada manuel eklenenler bu cihazda yerel olarak saklanır.",
            "Héros et compétences War (copier les infos)" to "Kahramanlar ve War becerileri (bilgileri yapıştır)",
            "Actualiser le lien cloud après connexion" to "Giriş yaptıktan sonra bulut bağlantısını yenile",
            "Création…" to "Oluşturuluyor…", "Génération…" to "Oluşturuluyor…"
        )
        AppLanguage.RU -> mapOf(
            "Lands of Jail détecté au premier plan." to "Игра Lands of Jail обнаружена на переднем плане.",
            "héros référencés" to "героев в каталоге", " héros suivis sur ton compte" to " героев отслеживается в вашем аккаунте",
            "Champs précis à vérifier :" to "Поля для проверки:", "Champs à vérifier :" to "Поля для проверки:",
            "Équipement" to "Снаряжение", "Type à confirmer" to "Тип требует подтверждения", "Incertain" to "Не подтверждено",
            "Rareté :" to "Редкость:", "Saison :" to "Сезон:", "Classe :" to "Класс:",
            "Puissance actuelle :" to "Текущая мощь:", "Non capturée" to "Не захвачено",
            "affichage tronqué" to "текст обрезан",
            "Règle d'or dès Niv. 9 : gardez le Centre de communications à Niv." to "Главное правило с 9-го уровня: держите Центр связи на уровне",
            "Total 1★→5★ : 1 075 éclats (+10 recrutement). Seuil 4★ recommandé : 475 éclats." to "Всего 1★→5★: 1 075 осколков (+10 наймов). Рекомендуемый порог 4★: 475 осколков.",
            "Héros du profil — compétences correspondantes" to "Герои профиля — подходящие навыки",
            "Robots du profil — correspondances à vérifier" to "Роботы профиля — совпадения для проверки",
            "Mot de passe (8 caractères minimum)" to "Пароль (не менее 8 символов)",
            "Profil :" to "Профиль:", " avec compétence War identifiée · " to " с определённым навыком War · ",
            " héros · " to " героев · ", " robots · " to " роботов · ",
            " avec bonus ou compétence renseigné." to " с указанным бонусом или навыком.",
            "Toi :" to "Вы:", " héros analysés" to " проанализированных героев",
            "Mise à jour…" to "Обновление…",
            "Les profils synchronisés sont chargés depuis le cloud selon les droits de visibilité du rang dans l'alliance. Les ajouts manuels effectués ici restent enregistrés localement sur cet appareil." to "Синхронизированные профили загружаются из облака с учётом прав видимости ранга в альянсе. Ручные добавления остаются на этом устройстве.",
            "Héros et compétences War (copier les infos)" to "Герои и навыки War (вставьте данные)",
            "Actualiser le lien cloud après connexion" to "Обновить связь с облаком после входа",
            "Création…" to "Создание…", "Génération…" to "Генерация…"
        )
        AppLanguage.ZH -> mapOf(
            "Lands of Jail détecté au premier plan." to "已检测到 Lands of Jail 正在前台运行。",
            "héros référencés" to "名英雄已收录", " héros suivis sur ton compte" to " 名英雄已在你的账号中追踪",
            "Champs précis à vérifier :" to "需要核对的字段：", "Champs à vérifier :" to "需要核对的字段：",
            "Équipement" to "装备", "Type à confirmer" to "待确认类型", "Incertain" to "不确定",
            "Rareté :" to "稀有度：", "Saison :" to "赛季：", "Classe :" to "类别：",
            "Puissance actuelle :" to "当前战力：", "Non capturée" to "未截图",
            "affichage tronqué" to "显示内容被截断",
            "Règle d'or dès Niv. 9 : gardez le Centre de communications à Niv." to "9级起的重要规则：通讯中心保持在以下等级：",
            "Total 1★→5★ : 1 075 éclats (+10 recrutement). Seuil 4★ recommandé : 475 éclats." to "1★升至5★总计：1,075碎片（另加10次招募）。推荐4★门槛：475碎片。",
            "Héros du profil — compétences correspondantes" to "档案英雄 — 对应技能",
            "Robots du profil — correspondances à vérifier" to "档案机器人 — 待核对匹配项",
            "Mot de passe (8 caractères minimum)" to "密码（至少8个字符）",
            "Profil :" to "档案：", " avec compétence War identifiée · " to " 已识别 War 技能 · ",
            " héros · " to " 名英雄 · ", " robots · " to " 个机器人 · ",
            " avec bonus ou compétence renseigné." to " 已填写加成或技能。",
            "Toi :" to "你：", " héros analysés" to " 名已分析英雄",
            "Mise à jour…" to "正在更新…",
            "Les profils synchronisés sont chargés depuis le cloud selon les droits de visibilité du rang dans l'alliance. Les ajouts manuels effectués ici restent enregistrés localement sur cet appareil." to "同步的档案会根据联盟职位的可见权限从云端加载。此处手动添加的内容仍保存在本设备上。",
            "Héros et compétences War (copier les infos)" to "英雄和 War 技能（粘贴信息）",
            "Actualiser le lien cloud après connexion" to "登录后刷新云端连接",
            "Création…" to "正在创建…", "Génération…" to "正在生成…"
        )
        AppLanguage.IT -> mapOf(
            "Lands of Jail détecté au premier plan." to "Lands of Jail rilevato in primo piano.",
            "héros référencés" to "eroi nel catalogo",
            " héros suivis sur ton compte" to " eroi seguiti nel tuo account",
            "Champs précis à vérifier :" to "Campi specifici da verificare:",
            "puissance, niveau" to "potenza, livello",
            "Champs à vérifier :" to "Campi da verificare:",
            "Équipement" to "Equipaggiamento",
            "Type à confirmer" to "Tipo da confermare",
            "Incertain" to "Incerto",
            "Rareté :" to "Rarità:",
            "Saison :" to "Stagione:",
            "Classe :" to "Classe:",
            "Puissance actuelle :" to "Potenza attuale:",
            "Non capturée" to "Non acquisita",
            "affichage tronqué" to "visualizzazione troncata",
            "Règle d'or dès Niv. 9 : gardez le Centre de communications à Niv." to "Regola d'oro dal liv. 9: mantieni il Centro comunicazioni al liv.",
            "Total 1★→5★ : 1 075 éclats (+10 recrutement). Seuil 4★ recommandé : 475 éclats." to "Totale 1★→5★: 1.075 frammenti (+10 reclutamenti). Soglia consigliata 4★: 475 frammenti.",
            "Héros du profil — compétences correspondantes" to "Eroi del profilo — abilità corrispondenti",
            "Robots du profil — correspondances à vérifier" to "Robot del profilo — corrispondenze da verificare",
            "Profil :" to "Profilo:",
            " avec compétence War identifiée · " to " con abilità War identificata · ",
            " héros · " to " eroi · ",
            " robots · " to " robot · ",
            " avec bonus ou compétence renseigné." to " con bonus o abilità inseriti.",
            "Toi :" to "Tu:",
            " héros analysés" to " eroi analizzati",
            "Mise à jour…" to "Aggiornamento…",
            "Les profils synchronisés sont chargés depuis le cloud selon les droits de visibilité du rang dans l'alliance. Les ajouts manuels effectués ici restent enregistrés localement sur cet appareil." to "I profili sincronizzati vengono caricati dal cloud in base ai permessi di visibilità del grado nell'alleanza. Le aggiunte manuali restano salvate localmente su questo dispositivo.",
            "Héros et compétences War (copier les infos)" to "Eroi e abilità War (copia informazioni)",
            "Actualiser le lien cloud après connexion" to "Aggiorna il collegamento cloud dopo l'accesso",
            "Création…" to "Creazione…",
            "Génération…" to "Generazione…",
            "Connecte ton compte pour synchroniser ton profil de joueur et tes héros dans l'espace cloud sécurisé." to "Accedi al tuo account per sincronizzare il profilo giocatore e gli eroi nello spazio cloud sicuro.",
            "Langue de l’application" to "Lingua dell’applicazione",
            "Adresse e-mail" to "Indirizzo e-mail",
            "Mot de passe (8 caractères minimum)" to "Password (almeno 8 caratteri)",
            "Profil joueur et alliance" to "Profilo giocatore e alleanza",
            "Ces informations sont enregistrées pendant la création du compte. Tu n'auras pas à refaire une inscription dans l'espace Alliance." to "Queste informazioni vengono salvate durante la creazione dell’account. Non dovrai registrarti di nuovo nell’area Alleanza.",
            "Pseudo dans Land of Jail" to "Nome giocatore su Land of Jail",
            "Serveur (ex. 311)" to "Server (es. 311)",
            "Tag de l'alliance" to "Tag dell’alleanza",
            "Ton rang actuel" to "Il tuo grado attuale",
            "Choisis R5 uniquement si tu crées un nouvel espace d'alliance. Pour rejoindre une alliance existante, indique ton rang actuel : ta demande sera transmise aux responsables." to "Scegli R5 solo se stai creando un nuovo spazio alleanza. Per unirti a un’alleanza esistente, indica il tuo grado attuale: la richiesta sarà inviata ai responsabili.",
            "J'ai déjà un compte" to "Ho già un account",
            "Créer un compte" to "Crea un account",
            "S'inscrire" to "Registrati",
            "Se connecter" to "Accedi",
            "Renvoyer l'e-mail de confirmation" to "Invia di nuovo l’e-mail di conferma",
            "Actualiser" to "Aggiorna",
            "Déconnexion" to "Esci",
            "Session enregistrée :" to "Sessione salvata:",
            "Les jetons sont chiffrés avec Android Keystore. La synchronisation du profil se lance depuis le formulaire joueur ci-dessous." to "I token sono crittografati con Android Keystore. La sincronizzazione del profilo si avvia dal modulo giocatore qui sotto.",
            "Compte connecté." to "Account connesso.",
            "Une erreur est survenue." to "Si è verificato un errore."
        )
    }
    extraFragments.forEach { (from, to) -> translated = translated.replace(from, to) }
    fragments.forEach { (from, to) -> translated = translated.replace(from, to) }
    val nativeUi = when (language) {
        AppLanguage.JA -> mapOf(
            "Home" to "ホーム", "Heroes" to "英雄", "Robots" to "ロボット",
            "Resources" to "資源", "Events" to "イベント", "Alliance" to "同盟",
            "History" to "履歴", "Codes" to "コード", "Ideas" to "提案", "Settings" to "設定",
            "Inventory" to "在庫", "Buildings Calc" to "建物計算", "Hero Calc" to "英雄計算",
            "Development" to "開発", "Offline Routine" to "オフラインルーティン",
            "Goals" to "目標", "SvS Prep" to "SvS準備", "Event tracking" to "イベント履歴",
            "Cancel" to "キャンセル", "Sign up" to "新規登録", "Sign in" to "ログイン",
            "Save and continue" to "保存して続行", "Later" to "後で",
            "Password (at least 8 characters)" to "パスワード（8文字以上）",
            "Player role" to "プレイヤーの役割", "Level" to "レベル", "Rarity" to "レア度",
            "Stars" to "星", "Power" to "戦力", "Save" to "保存", "Remove" to "削除",
            "Clear history" to "履歴を消去", "Account & cloud backup" to "アカウントとクラウドバックアップ",
            "App language" to "アプリの言語", "Email address" to "メールアドレス",
            "Sign out" to "ログアウト", "Refresh" to "更新",
            "Heroes tracked:" to "追跡中の英雄：", "Resources:" to "資源：", "Power:" to "戦力：",
            "Skills:" to "スキル：", "Robot:" to "ロボット：", "Requested rank:" to "希望ランク：",
            "to complete" to "完了まで", "profile(s) sufficiently completed" to "入力が十分なプロフィール",
            "Power (optional)" to "戦力（任意）", "Rarity / stars" to "レア度／星",
            "Bonuses:" to "ボーナス：", "Hero shards" to "英雄の欠片", "From:" to "開始：",
            "Target:" to "目標：", "Required:" to "必要：", "Missing:" to "不足：",
            "Troop tomes" to "部隊の書物", "To:" to "終了：", "Seal of Wisdom:" to "知恵の印：",
            "Seal of Knowledge:" to "知識の印：", "Summary (" to "概要（", "Composition:" to "編成：",
            "Troop ratios" to "部隊比率", "To verify:" to "要確認：", "Session saved:" to "セッション保存：",
            "Rarity read from screenshot:" to "スクリーンショットで認識したレア度：",
            "Observed specialty:" to "確認された専門分野：", "Source:" to "出典：",
            "Observed war / equipment:" to "確認された戦争／装備：", "Linked cloud alliance:" to "連携済みクラウド同盟：",
            "Your confirmed cloud rank:" to "クラウドで確認されたランク：", "Player account:" to "プレイヤーアカウント：",
            "AI pre-analysis:" to "AI事前分析：", "Heroes / skills:" to "英雄／スキル：",
            "not provided" to "未入力", "Category" to "カテゴリー", " player(s)" to "人のプレイヤー",
            "Description unavailable" to "説明はありません", "Confirm that " to "確認：",
            " becomes R5? Your own rank will automatically change to R4." to "がR5になりますか？あなたのランクは自動的にR4になります。",
            "Code created. Share it only with your alliance members." to "コードを作成しました。同盟メンバーのみに共有してください。",
            "Could not create the code." to "コードを作成できませんでした。",
            "Invitation accepted. Your account has joined the alliance." to "招待を承認しました。アカウントが同盟に参加しました。",
            "Invitation declined." to "招待を辞退しました。", "Checking…" to "確認中…",
            "Join with this code" to "このコードで参加", "All suggestions · Developer" to "すべての提案 · 開発者",
            "My suggestions" to "自分の提案", "No suggestions yet." to "提案はまだありません。",
            "Could not load suggestions." to "提案を読み込めませんでした。",
            "Suggestion sent. You will receive the response in this section." to "提案を送信しました。この欄で回答を確認できます。",
            "Could not send." to "送信できませんでした。", "Reply to suggestion" to "提案に返信",
            "Your reply to the player" to "プレイヤーへの返信", "Reply saved and visible to the player." to "返信を保存しました。プレイヤーに表示されます。",
            "Could not save." to "保存できませんでした。", "Saving…" to "保存中…", "Send reply" to "返信を送信",
            "Lands of Jail detected in the foreground." to "Lands of Jailを前面で検出しました。",
            "heroes listed" to "登録済み英雄", " heroes tracked on your account" to "人の英雄をアカウントで追跡中",
            "Specific fields to verify:" to "確認が必要な項目：", "Fields to verify:" to "確認項目：",
            "Equipment" to "装備", "Type to confirm" to "確認が必要な種類", "Uncertain" to "不確実",
            "Rarity:" to "レア度：", "Season:" to "シーズン：", "Class:" to "クラス：",
            "Current power:" to "現在の戦力：", "Not captured" to "未取得", "truncated display" to "表示が途中で切れています",
            "Golden rule from Lv. 9: keep the Communications Center at Lv." to "レベル9以降の重要ルール：通信センターをレベルに維持",
            "Total 1★→5★: 1,075 shards (+10 recruitment). Recommended 4★ threshold: 475 shards." to "1★から5★まで合計1,075欠片（募集10回分を含む）。推奨4★到達数：475欠片。",
            "Profile heroes — matching skills" to "プロフィールの英雄 — 対応するスキル",
            "Profile robots — matches to verify" to "プロフィールのロボット — 照合が必要",
            "Profile:" to "プロフィール：", " with identified War skill · " to "（Warスキル確認済み）· ",
            " heroes · " to "人の英雄 · ", " robots · " to "台のロボット · ",
            " with a bonus or skill recorded." to "（ボーナスまたはスキル登録済み）",
            "You:" to "あなた：", " heroes analyzed" to "人の英雄を分析済み",
            "Updating…" to "更新中…",
            "Synced profiles are loaded from the cloud according to alliance-rank visibility permissions. Manual additions made here remain stored locally on this device." to "同期済みプロフィールは同盟ランクの閲覧権限に応じてクラウドから読み込まれます。ここで手動追加した内容はこの端末に保存されます。",
            "Heroes and War skills (paste information)" to "英雄とWarスキル（情報を貼り付け）",
            "Refresh the cloud link after signing in" to "ログイン後にクラウド連携を更新",
            "Creating…" to "作成中…", "Generating…" to "生成中…",
            "Sync complete. No remote backup was deleted." to "同期が完了しました。リモートバックアップは削除されていません。",
            "Capture settings" to "キャプチャ設定", "Syncing…" to "同期中…", "Sync with cloud" to "クラウドと同期",
            "Hide profile" to "プロフィールを非表示", "Full profile" to "完全なプロフィール", "View full profile" to "プロフィール全体を表示",
            "Manual corrections replace uncertain values from the capture." to "手動修正はキャプチャから読み取った不確かな値を置き換えます。",
            "Keep your results, scores and notes to compare your performance between sessions." to "結果、スコア、メモを保存して、セッションごとの成績を比較できます。",
            "Date (e.g. 23/11/2026)" to "日付（例：2026/11/23）", "Score / damage / ranking" to "スコア／ダメージ／順位",
            "Composition, ratio, notes" to "編成、比率、メモ", "View new requests" to "新しい申請を表示",
            "Resend confirmation email" to "確認メールを再送信", "Welcome · Player registration" to "ようこそ · プレイヤー登録",
            "Enter your Land of Jail identity. This information is saved on this device and can be shared with your alliance officers after you sign in." to "Land of Jailのプレイヤー情報を入力してください。この情報は端末に保存され、ログイン後に同盟幹部と共有できます。",
            "In-game name" to "ゲーム内の名前", "Alliance initials / tag" to "同盟の略称／タグ", "Your declared rank" to "申告するランク",
            "Allow usage access" to "使用状況へのアクセスを許可", "Allow display over other apps" to "他のアプリの上に表示を許可",
            "Tracked heroes" to "追跡中の英雄", "Your level, stars and skills: scan or enter them from the game." to "レベル、星、スキルはゲーム画面からスキャンするか入力してください。",
            "Reference profile" to "参照プロフィール", "Needs verification" to "確認が必要", "View catalog source" to "カタログの出典を表示",
            "Other detected heroes" to "その他の検出された英雄", "Edit detected data" to "検出データを編集", "Correct detected hero" to "検出された英雄を修正",
            "Hero name" to "英雄名", "Rarity read from screenshot" to "スクリーンショットで認識したレア度",
            "Active bonuses / stats" to "有効なボーナス／ステータス", "Skills / effects (optional)" to "スキル／効果（任意）",
            "Profile event log" to "プロフィールのイベント履歴", "Save result" to "結果を保存", "Delete entry" to "項目を削除",
            "Shards in stock" to "所持中の欠片", "Data check before recommendation" to "推奨前のデータ確認",
            "WARNING — UNVERIFIED ADVICE" to "警告 — 未確認のアドバイス", "Internet sources, photos & dates" to "インターネットの出典・写真・日付",
            "Clear history?" to "履歴を消去しますか？", "Player and alliance profile" to "プレイヤーと同盟のプロフィール",
            "Membership requests · R4 / R5" to "加入申請 · R4 / R5", "Accept" to "承認", "Decline" to "拒否",
            "Add member" to "メンバーを追加", "Player name" to "プレイヤー名", "Alliance rank" to "同盟ランク",
            "Invitation code" to "招待コード", "Confirm R5 transfer" to "R5の移譲を確認",
            "Suggest an improvement" to "改善を提案", "Suggestion title" to "提案のタイトル",
            "Describe your idea or the problem" to "アイデアまたは問題を説明してください", "Send my suggestion" to "提案を送信",
            "Developer response" to "開発者からの回答", "Review this suggestion" to "この提案を確認",
            "Keep the floating button above the game" to "ゲーム画面の上にフローティングボタンを表示",
            "Create this alliance in the cloud" to "この同盟をクラウドに作成", "Refresh R4 list" to "R4リストを更新",
            "No R4 members are available in the cloud list." to "クラウドリストに利用可能なR4メンバーはいません。",
            "Generate invitation code (max. 105 members)" to "招待コードを生成（最大105人）",
            "Invitation code to join an alliance" to "同盟に参加するための招待コード",
            "Close queue (100%)" to "キューを閉じる（100%）", "Server (e.g. 311)" to "サーバー（例：311）",
            "Summary" to "概要", "Clear" to "消去", "Your current rank" to "現在のランク",
            "For reliable advice, enter level, stars, power and War / Arrest / Equipment skills. Missing fields are never guessed." to "信頼できる助言のため、レベル、星、戦力、War／Arrest／装備スキルを入力してください。不明な項目を推測することはありません。",
            "Catalog data is community reference information. Only values detected in your screenshots describe your account." to "カタログデータはコミュニティの参考情報です。アカウントを示すのはスクリーンショットから検出された値のみです。",
            "Personal skills are not available. Scan this hero's skill pages to capture their actual effects and levels." to "個人スキルは未登録です。この英雄のスキル画面をスキャンして実際の効果とレベルを取得してください。",
            "Skills: type | name | level | description (war / arrest / equipment / unknown)" to "スキル：種類 | 名前 | レベル | 説明（War / Arrest / 装備 / 不明）",
            "No resources have been captured yet. Use “Building Calculator” or “Hero Calculator” above to calculate your next upgrade levels." to "資源はまだ取得されていません。上の「建物計算」または「英雄計算」で次の強化段階を計算してください。",
            "This data is independent of other profiles. Enter bonuses exactly as shown in the game; no stats are guessed." to "このデータは他のプロフィールとは独立しています。ゲーム内に表示されたボーナスをそのまま入力してください。能力値を推測することはありません。",
            "Note: Mystery Tomes are required from level 12→13. Hero skills require Arrest & War Skill Books depending on rarity." to "注：レベル12→13からMystery Tomesが必要です。英雄スキルにはレア度に応じてArrest／War Skill Booksが必要です。",
            "Incomplete robots: enter their bonuses and skills before comparing them." to "未完成のロボットは、比較する前にボーナスとスキルを入力してください。",
            "Reference ratios: always check the leader's instructions and the rules shown in the event." to "参考比率です。必ずリーダーの指示とイベント内のルールを確認してください。",
            "Selection is based on skills recognized in this profile. It is not a power ranking or combat simulation." to "このプロフィールで認識されたスキルに基づく選択です。戦力ランキングや戦闘シミュレーションではありません。",
            "Selection is based on the bonuses and skills you entered. It is not a simulation or a guaranteed ranking." to "入力されたボーナスとスキルに基づく選択です。シミュレーションでも順位の保証でもありません。",
            "All analyses saved in history will be deleted. This action cannot be undone." to "履歴に保存されたすべての分析が削除されます。この操作は取り消せません。",
            "History is empty. Tap “Analyze screen” to save your first capture." to "履歴は空です。「画面を分析」をタップして最初のキャプチャを保存してください。",
            "Sign in to sync your player profile and heroes to secure cloud storage." to "ログインしてプレイヤープロフィールと英雄を安全なクラウドストレージに同期してください。",
            "Tokens are encrypted with Android Keystore. Profile sync starts from the player form below." to "トークンはAndroid Keystoreで暗号化されます。プロフィール同期は下のプレイヤーフォームから開始します。",
            "Create an account" to "アカウントを作成", "I already have an account" to "すでにアカウントを持っています",
            "This information is saved when your account is created. You won't need to register again in the Alliance area." to "この情報はアカウント作成時に保存されます。同盟画面で再登録する必要はありません。",
            "Land of Jail username" to "Land of Jailのユーザー名", "Alliance tag" to "同盟タグ",
            "Choose R5 only if you are creating a new alliance space. To join an existing alliance, enter your current rank; your request will be sent to its officers." to "新しい同盟スペースを作成する場合のみR5を選択してください。既存の同盟に参加する場合は現在のランクを入力してください。申請は幹部に送られます。",
            "Refreshing…" to "更新中…", "The R5 role is transferred by appointing an R4." to "R4を任命するとR5の役割が移譲されます。",
            "Remove from roster" to "メンバー一覧から削除", "Run simulation (R4 / R5)" to "シミュレーションを実行（R4 / R5）",
            "Shared alliance online" to "同盟クラウド共有中",
            "Create your alliance's cloud space or join another player's using an invitation code. The creator's R5 rank is assigned by the server." to "同盟のクラウドスペースを作成するか、招待コードで他のプレイヤーの同盟に参加できます。作成者にはサーバー側でR5が割り当てられます。",
            "Sign in under “Account & cloud backup” first to use these features." to "これらの機能を使うには、先に「アカウントとクラウドバックアップ」でログインしてください。",
            "Confirm transfer" to "移譲を確認",
            "Share an idea, report a bug or suggest an improvement. You can follow the developer's response here." to "アイデアの共有、バグ報告、改善提案ができます。開発者からの回答もここで確認できます。",
            "Sign in to your account to send a suggestion." to "提案を送信するにはログインしてください。",
            "Package (com.justgame.jails)" to "パッケージ（com.justgame.jails）",
            "1. Usage access: Not allowed yet" to "1. 使用状況へのアクセス：未許可",
            "1. Usage access: Allowed" to "1. 使用状況へのアクセス：許可済み",
            "2. Display over the game: Not allowed yet" to "2. ゲーム上への表示：未許可",
            "2. Display over the game: Allowed" to "2. ゲーム上への表示：許可済み",
            "If you are the R5 creating the alliance cloud space, you become R5 immediately without approval. For an existing alliance, join as a member first, then ask the current R5 to transfer the role to you." to "同盟クラウドスペースを作成するR5の場合、承認なしですぐにR5になります。既存の同盟では、まずメンバーとして参加し、現在のR5に役職の移譲を依頼してください。",
            "Requests from players in your alliance appear here. Only permissions confirmed by an officer are applied." to "同盟メンバーからの申請がここに表示されます。幹部が確認した権限のみ適用されます。",
            "Land of Jail detected in the foreground." to "Land of Jailが前面で検出されました。",
            "Synced profiles are loaded from the cloud according to alliance-rank visibility permissions. Manual additions here remain stored locally on this device." to "同期済みプロフィールは同盟ランクの閲覧権限に応じてクラウドから読み込まれます。ここで手動追加した内容はこの端末に保存されます。",
            "War heroes and skills (copy details)" to "War英雄とスキル（詳細をコピー）",
            "Refresh cloud link after signing in" to "ログイン後にクラウド連携を更新"
        )
        AppLanguage.KO -> mapOf(
            "Home" to "홈", "Heroes" to "영웅", "Robots" to "로봇",
            "Resources" to "자원", "Events" to "이벤트", "Alliance" to "동맹",
            "History" to "기록", "Codes" to "쿠폰", "Ideas" to "제안", "Settings" to "설정",
            "Inventory" to "인벤토리", "Buildings Calc" to "건물 계산", "Hero Calc" to "영웅 계산",
            "Development" to "개발", "Offline Routine" to "오프라인 루틴",
            "Goals" to "목표", "SvS Prep" to "SvS 준비", "Event tracking" to "이벤트 기록",
            "Cancel" to "취소", "Sign up" to "회원가입", "Sign in" to "로그인",
            "Save and continue" to "저장하고 계속", "Later" to "나중에",
            "Password (at least 8 characters)" to "비밀번호(8자 이상)",
            "Player role" to "플레이어 역할", "Level" to "레벨", "Rarity" to "희귀도",
            "Stars" to "별", "Power" to "전투력", "Save" to "저장", "Remove" to "삭제",
            "Clear history" to "기록 삭제", "Account & cloud backup" to "계정 및 클라우드 백업",
            "App language" to "앱 언어", "Email address" to "이메일 주소",
            "Sign out" to "로그아웃", "Refresh" to "새로고침",
            "Heroes tracked:" to "추적 중인 영웅:", "Resources:" to "자원:", "Power:" to "전투력:",
            "Skills:" to "스킬:", "Robot:" to "로봇:", "Requested rank:" to "요청 직급:",
            "to complete" to "완료까지", "profile(s) sufficiently completed" to "충분히 작성된 프로필",
            "Power (optional)" to "전투력(선택 사항)", "Rarity / stars" to "희귀도 / 별",
            "Bonuses:" to "보너스:", "Hero shards" to "영웅 조각", "From:" to "시작:",
            "Target:" to "목표:", "Required:" to "필요:", "Missing:" to "부족:",
            "Troop tomes" to "병력 서적", "To:" to "종료:", "Seal of Wisdom:" to "지혜의 인장:",
            "Seal of Knowledge:" to "지식의 인장:", "Summary (" to "요약(", "Composition:" to "편성:",
            "Troop ratios" to "병력 비율", "To verify:" to "확인 필요:", "Session saved:" to "세션 저장:",
            "Rarity read from screenshot:" to "스크린샷에서 인식한 희귀도:",
            "Observed specialty:" to "확인된 특성:", "Source:" to "출처:",
            "Observed war / equipment:" to "확인된 전쟁 / 장비:", "Linked cloud alliance:" to "연결된 클라우드 동맹:",
            "Your confirmed cloud rank:" to "클라우드에서 확인된 직급:", "Player account:" to "플레이어 계정:",
            "AI pre-analysis:" to "AI 사전 분석:", "Heroes / skills:" to "영웅 / 스킬:",
            "not provided" to "입력되지 않음", "Category" to "분류", " player(s)" to "명의 플레이어",
            "Description unavailable" to "설명이 없습니다", "Confirm that " to "확인: ",
            " becomes R5? Your own rank will automatically change to R4." to "이(가) R5가 되나요? 본인의 직급은 자동으로 R4로 변경됩니다.",
            "Code created. Share it only with your alliance members." to "코드가 생성되었습니다. 동맹원에게만 공유하세요.",
            "Could not create the code." to "코드를 만들 수 없습니다.",
            "Invitation accepted. Your account has joined the alliance." to "초대를 수락했습니다. 계정이 동맹에 가입했습니다.",
            "Invitation declined." to "초대를 거절했습니다.", "Checking…" to "확인 중…",
            "Join with this code" to "이 코드로 가입", "All suggestions · Developer" to "모든 제안 · 개발자",
            "My suggestions" to "내 제안", "No suggestions yet." to "아직 제안이 없습니다.",
            "Could not load suggestions." to "제안을 불러올 수 없습니다.",
            "Suggestion sent. You will receive the response in this section." to "제안이 전송되었습니다. 이 항목에서 답변을 확인할 수 있습니다.",
            "Could not send." to "전송할 수 없습니다.", "Reply to suggestion" to "제안에 답변",
            "Your reply to the player" to "플레이어에게 보내는 답변", "Reply saved and visible to the player." to "답변이 저장되어 플레이어에게 표시됩니다.",
            "Could not save." to "저장할 수 없습니다.", "Saving…" to "저장 중…", "Send reply" to "답변 보내기",
            "Lands of Jail detected in the foreground." to "Lands of Jail이 전면에서 감지되었습니다.",
            "heroes listed" to "등록된 영웅", " heroes tracked on your account" to "명의 영웅을 계정에서 추적 중",
            "Specific fields to verify:" to "확인이 필요한 항목:", "Fields to verify:" to "확인할 항목:",
            "Equipment" to "장비", "Type to confirm" to "확인할 유형", "Uncertain" to "불확실",
            "Rarity:" to "희귀도:", "Season:" to "시즌:", "Class:" to "분류:",
            "Current power:" to "현재 전투력:", "Not captured" to "수집되지 않음", "truncated display" to "표시가 잘렸습니다",
            "Golden rule from Lv. 9: keep the Communications Center at Lv." to "레벨 9부터 중요 규칙: 통신 센터를 다음 레벨로 유지",
            "Total 1★→5★: 1,075 shards (+10 recruitment). Recommended 4★ threshold: 475 shards." to "1★에서 5★까지 총 1,075개 조각(모집 10회 포함). 권장 4★ 기준: 475개 조각.",
            "Profile heroes — matching skills" to "프로필 영웅 — 일치하는 스킬",
            "Profile robots — matches to verify" to "프로필 로봇 — 확인할 일치 항목",
            "Profile:" to "프로필:", " with identified War skill · " to " (War 스킬 확인됨) · ",
            " heroes · " to "명의 영웅 · ", " robots · " to "대의 로봇 · ",
            " with a bonus or skill recorded." to " (보너스 또는 스킬 등록됨)",
            "You:" to "나:", " heroes analyzed" to "명의 영웅 분석 완료",
            "Updating…" to "업데이트 중…",
            "Synced profiles are loaded from the cloud according to alliance-rank visibility permissions. Manual additions made here remain stored locally on this device." to "동기화된 프로필은 동맹 직급의 공개 권한에 따라 클라우드에서 불러옵니다. 여기서 직접 추가한 정보는 이 기기에 저장됩니다.",
            "Heroes and War skills (paste information)" to "영웅 및 War 스킬(정보 붙여넣기)",
            "Refresh the cloud link after signing in" to "로그인 후 클라우드 연결 새로고침",
            "Creating…" to "생성 중…", "Generating…" to "생성 중…",
            "Sync complete. No remote backup was deleted." to "동기화가 완료되었습니다. 원격 백업은 삭제되지 않았습니다.",
            "Capture settings" to "캡처 설정", "Syncing…" to "동기화 중…", "Sync with cloud" to "클라우드와 동기화",
            "Hide profile" to "프로필 숨기기", "Full profile" to "전체 프로필", "View full profile" to "전체 프로필 보기",
            "Manual corrections replace uncertain values from the capture." to "수동 수정은 캡처에서 불확실하게 인식된 값을 대체합니다.",
            "Keep your results, scores and notes to compare your performance between sessions." to "결과, 점수 및 메모를 저장하여 세션별 성과를 비교하세요.",
            "Date (e.g. 23/11/2026)" to "날짜(예: 2026/11/23)", "Score / damage / ranking" to "점수 / 피해량 / 순위",
            "Composition, ratio, notes" to "편성, 비율, 메모", "View new requests" to "새 요청 보기",
            "Resend confirmation email" to "확인 이메일 다시 보내기", "Welcome · Player registration" to "환영합니다 · 플레이어 등록",
            "Enter your Land of Jail identity. This information is saved on this device and can be shared with your alliance officers after you sign in." to "Land of Jail 플레이어 정보를 입력하세요. 이 정보는 기기에 저장되며 로그인 후 동맹 간부와 공유할 수 있습니다.",
            "In-game name" to "게임 내 이름", "Alliance initials / tag" to "동맹 약칭 / 태그", "Your declared rank" to "신고한 직급",
            "Allow usage access" to "사용 정보 접근 허용", "Allow display over other apps" to "다른 앱 위에 표시 허용",
            "Tracked heroes" to "추적 중인 영웅", "Your level, stars and skills: scan or enter them from the game." to "레벨, 별, 스킬은 게임에서 스캔하거나 직접 입력하세요.",
            "Reference profile" to "참조 프로필", "Needs verification" to "확인 필요", "View catalog source" to "카탈로그 출처 보기",
            "Other detected heroes" to "기타 감지된 영웅", "Edit detected data" to "감지된 데이터 수정", "Correct detected hero" to "감지된 영웅 수정",
            "Hero name" to "영웅 이름", "Rarity read from screenshot" to "스크린샷에서 인식한 희귀도",
            "Active bonuses / stats" to "활성 보너스 / 능력치", "Skills / effects (optional)" to "스킬 / 효과(선택 사항)",
            "Profile event log" to "프로필 이벤트 기록", "Save result" to "결과 저장", "Delete entry" to "항목 삭제",
            "Shards in stock" to "보유 조각", "Data check before recommendation" to "추천 전 데이터 확인",
            "WARNING — UNVERIFIED ADVICE" to "경고 — 검증되지 않은 조언", "Internet sources, photos & dates" to "인터넷 출처, 사진 및 날짜",
            "Clear history?" to "기록을 삭제하시겠습니까?", "Player and alliance profile" to "플레이어 및 동맹 프로필",
            "Membership requests · R4 / R5" to "가입 요청 · R4 / R5", "Accept" to "수락", "Decline" to "거절",
            "Add member" to "멤버 추가", "Player name" to "플레이어 이름", "Alliance rank" to "동맹 직급",
            "Invitation code" to "초대 코드", "Confirm R5 transfer" to "R5 이전 확인",
            "Suggest an improvement" to "개선 제안", "Suggestion title" to "제안 제목",
            "Describe your idea or the problem" to "아이디어 또는 문제를 설명하세요", "Send my suggestion" to "제안 보내기",
            "Developer response" to "개발자 답변", "Review this suggestion" to "이 제안 검토",
            "Keep the floating button above the game" to "게임 위에 플로팅 버튼 유지",
            "Create this alliance in the cloud" to "이 동맹을 클라우드에 만들기", "Refresh R4 list" to "R4 목록 새로고침",
            "No R4 members are available in the cloud list." to "클라우드 목록에 사용 가능한 R4 멤버가 없습니다.",
            "Generate invitation code (max. 105 members)" to "초대 코드 생성(최대 105명)",
            "Invitation code to join an alliance" to "동맹 가입 초대 코드",
            "Close queue (100%)" to "대기열 닫기(100%)", "Server (e.g. 311)" to "서버(예: 311)",
            "Summary" to "요약", "Clear" to "지우기", "Your current rank" to "현재 직급",
            "For reliable advice, enter level, stars, power and War / Arrest / Equipment skills. Missing fields are never guessed." to "정확한 조언을 위해 레벨, 별, 전투력 및 War / Arrest / 장비 스킬을 입력하세요. 누락된 항목은 추측하지 않습니다.",
            "Catalog data is community reference information. Only values detected in your screenshots describe your account." to "카탈로그 데이터는 커뮤니티 참고 정보입니다. 스크린샷에서 감지된 값만 실제 계정 정보를 나타냅니다.",
            "Personal skills are not available. Scan this hero's skill pages to capture their actual effects and levels." to "개인 스킬 정보가 없습니다. 영웅의 스킬 화면을 스캔하여 실제 효과와 레벨을 확인하세요.",
            "Skills: type | name | level | description (war / arrest / equipment / unknown)" to "스킬: 유형 | 이름 | 레벨 | 설명(War / Arrest / 장비 / 알 수 없음)",
            "No resources have been captured yet. Use “Building Calculator” or “Hero Calculator” above to calculate your next upgrade levels." to "아직 수집된 자원이 없습니다. 위의 ‘건물 계산기’ 또는 ‘영웅 계산기’를 사용하여 다음 업그레이드 단계를 계산하세요.",
            "This data is independent of other profiles. Enter bonuses exactly as shown in the game; no stats are guessed." to "이 데이터는 다른 프로필과 별개입니다. 게임에 표시된 보너스를 그대로 입력하세요. 능력치를 추측하지 않습니다.",
            "Note: Mystery Tomes are required from level 12→13. Hero skills require Arrest & War Skill Books depending on rarity." to "참고: 12→13 레벨부터 Mystery Tomes가 필요합니다. 영웅 스킬에는 희귀도에 따라 Arrest 및 War Skill Books가 필요합니다.",
            "Incomplete robots: enter their bonuses and skills before comparing them." to "미완성 로봇은 비교하기 전에 보너스와 스킬을 입력하세요.",
            "Reference ratios: always check the leader's instructions and the rules shown in the event." to "참고 비율입니다. 항상 지휘관의 지시와 이벤트에 표시된 규칙을 확인하세요.",
            "Selection is based on skills recognized in this profile. It is not a power ranking or combat simulation." to "이 프로필에서 인식된 스킬을 기반으로 선택합니다. 전투력 순위나 전투 시뮬레이션이 아닙니다.",
            "Selection is based on the bonuses and skills you entered. It is not a simulation or a guaranteed ranking." to "입력한 보너스와 스킬을 기반으로 선택합니다. 시뮬레이션이나 보장된 순위가 아닙니다.",
            "All analyses saved in history will be deleted. This action cannot be undone." to "기록에 저장된 모든 분석이 삭제됩니다. 이 작업은 되돌릴 수 없습니다.",
            "History is empty. Tap “Analyze screen” to save your first capture." to "기록이 비어 있습니다. ‘화면 분석’을 눌러 첫 캡처를 저장하세요.",
            "Sign in to sync your player profile and heroes to secure cloud storage." to "로그인하여 플레이어 프로필과 영웅을 안전한 클라우드 저장소에 동기화하세요.",
            "Tokens are encrypted with Android Keystore. Profile sync starts from the player form below." to "토큰은 Android Keystore로 암호화됩니다. 프로필 동기화는 아래 플레이어 양식에서 시작됩니다.",
            "Create an account" to "계정 만들기", "I already have an account" to "이미 계정이 있습니다",
            "This information is saved when your account is created. You won't need to register again in the Alliance area." to "이 정보는 계정 생성 시 저장되므로 동맹 화면에서 다시 등록할 필요가 없습니다.",
            "Land of Jail username" to "Land of Jail 사용자 이름", "Alliance tag" to "동맹 태그",
            "Choose R5 only if you are creating a new alliance space. To join an existing alliance, enter your current rank; your request will be sent to its officers." to "새 동맹 공간을 만들 때만 R5를 선택하세요. 기존 동맹에 가입하려면 현재 직급을 입력하세요. 요청이 동맹 간부에게 전송됩니다.",
            "Refreshing…" to "새로고침 중…", "The R5 role is transferred by appointing an R4." to "R4를 임명하면 R5 역할이 이전됩니다.",
            "Remove from roster" to "명단에서 제거", "Run simulation (R4 / R5)" to "시뮬레이션 실행(R4 / R5)",
            "Shared alliance online" to "동맹 클라우드 공유 중",
            "Create your alliance's cloud space or join another player's using an invitation code. The creator's R5 rank is assigned by the server." to "동맹 클라우드 공간을 만들거나 초대 코드로 다른 플레이어의 동맹에 가입하세요. 생성자의 R5 직급은 서버에서 지정됩니다.",
            "Sign in under “Account & cloud backup” first to use these features." to "이 기능을 사용하려면 먼저 ‘계정 및 클라우드 백업’에서 로그인하세요.",
            "Confirm transfer" to "이전 확인",
            "Share an idea, report a bug or suggest an improvement. You can follow the developer's response here." to "아이디어를 공유하고 버그를 신고하거나 개선 사항을 제안하세요. 개발자의 답변도 여기서 확인할 수 있습니다.",
            "Sign in to your account to send a suggestion." to "제안을 보내려면 로그인하세요.",
            "Package (com.justgame.jails)" to "패키지(com.justgame.jails)",
            "1. Usage access: Not allowed yet" to "1. 사용 정보 접근: 아직 허용되지 않음",
            "1. Usage access: Allowed" to "1. 사용 정보 접근: 허용됨",
            "2. Display over the game: Not allowed yet" to "2. 게임 위 표시: 아직 허용되지 않음",
            "2. Display over the game: Allowed" to "2. 게임 위 표시: 허용됨",
            "If you are the R5 creating the alliance cloud space, you become R5 immediately without approval. For an existing alliance, join as a member first, then ask the current R5 to transfer the role to you." to "동맹 클라우드 공간을 만드는 R5라면 승인 없이 즉시 R5가 됩니다. 기존 동맹에 가입하려면 먼저 일반 멤버로 참여한 뒤 현재 R5에게 직책 이전을 요청하세요.",
            "Requests from players in your alliance appear here. Only permissions confirmed by an officer are applied." to "동맹 플레이어의 요청이 여기에 표시됩니다. 간부가 확인한 권한만 적용됩니다.",
            "Land of Jail detected in the foreground." to "Land of Jail이 전면에서 감지되었습니다.",
            "Synced profiles are loaded from the cloud according to alliance-rank visibility permissions. Manual additions here remain stored locally on this device." to "동기화된 프로필은 동맹 직급의 공개 권한에 따라 클라우드에서 불러옵니다. 여기서 직접 추가한 정보는 이 기기에 저장됩니다.",
            "War heroes and skills (copy details)" to "War 영웅 및 스킬(세부 정보 복사)",
            "Refresh cloud link after signing in" to "로그인 후 클라우드 연결 새로고침"
        )
        else -> emptyMap()
    }
    nativeUi.forEach { (from, to) -> translated = translated.replace(from, to) }
    return translated
}

private fun resourceUiText(language: AppLanguage, key: String): String {
    val translations = mapOf(
        "power" to listOf("Puissance actuelle", "Current power", "Aktuelle Macht", "Mevcut güç", "Текущая мощь", "当前战力"),
        "not_captured" to listOf("Non capturée", "Not captured", "Nicht erfasst", "Yakalanmadı", "Не зафиксировано", "未采集"),
        "no_resources" to listOf("Aucune ressource capturée pour l’instant.", "No resources captured yet.", "Noch keine Ressourcen erfasst.", "Henüz kaynak kaydedilmedi.", "Ресурсы пока не зафиксированы.", "尚未记录资源。"),
        "robot_inventory" to listOf("Inventaire des robots du profil", "Profile robot inventory", "Roboterinventar des Profils", "Profil robot envanteri", "Инвентарь роботов профиля", "个人资料机器人库存"),
        "robot_name" to listOf("Nom du robot", "Robot name", "Robotername", "Robot adı", "Название робота", "机器人名称"),
        "level" to listOf("Niveau", "Level", "Stufe", "Seviye", "Уровень", "等级"),
        "rarity_stars" to listOf("Rareté / étoiles", "Rarity / stars", "Seltenheit / Sterne", "Nadirlik / yıldız", "Редкость / звёзды", "稀有度 / 星级"),
        "power_optional" to listOf("Puissance (facultatif)", "Power (optional)", "Macht (optional)", "Güç (isteğe bağlı)", "Мощь (необязательно)", "战力（可选）"),
        "active_bonuses" to listOf("Bonus actifs / statistiques", "Active bonuses / stats", "Aktive Boni / Werte", "Aktif bonuslar / istatistikler", "Активные бонусы / характеристики", "生效加成 / 属性"),
        "skills_effects" to listOf("Compétences / effets (facultatif)", "Skills / effects (optional)", "Fähigkeiten / Effekte (optional)", "Beceriler / etkiler (isteğe bağlı)", "Навыки / эффекты (необязательно)", "技能 / 效果（可选）"),
        "save_robot" to listOf("Ajouter / mettre à jour le robot", "Add / update robot", "Roboter hinzufügen / aktualisieren", "Robot ekle / güncelle", "Добавить / обновить робота", "添加 / 更新机器人"),
        "no_robot" to listOf("Aucun robot enregistré dans ce profil.", "No robot saved in this profile.", "Keine Roboter in diesem Profil gespeichert.", "Bu profilde kayıtlı robot yok.", "В этом профиле нет сохранённых роботов.", "此档案尚未保存机器人。"),
        "remove" to listOf("Retirer", "Remove", "Entfernen", "Kaldır", "Удалить", "移除"),
        "event_journal" to listOf("Journal des événements du profil", "Profile event log", "Ereignisprotokoll des Profils", "Profil etkinlik günlüğü", "Журнал событий профиля", "个人资料活动记录"),
        "save_result" to listOf("Enregistrer le résultat", "Save result", "Ergebnis speichern", "Sonucu kaydet", "Сохранить результат", "保存结果"),
        "no_event" to listOf("Aucun résultat d’événement enregistré pour ce profil.", "No event results saved for this profile.", "Keine Ereignisergebnisse für dieses Profil gespeichert.", "Bu profil için etkinlik sonucu kaydedilmedi.", "Для этого профиля нет сохранённых результатов событий.", "此档案尚无活动结果记录。"),
        "prerequisites" to listOf("Prérequis", "Prerequisites", "Voraussetzungen", "Ön koşullar", "Требования", "前置条件"),
        "food" to listOf("Nourriture", "Food", "Nahrung", "Yiyecek", "Еда", "食物"),
        "wood" to listOf("Bois", "Wood", "Holz", "Odun", "Дерево", "木材"),
        "steel" to listOf("Acier", "Steel", "Stahl", "Çelik", "Сталь", "钢材"),
        "gasoline" to listOf("Essence", "Gasoline", "Benzin", "Benzin", "Бензин", "汽油"),
        "verified_source" to listOf("Source : Wiki / lojxlab vérifié", "Source: verified Wiki / lojxlab", "Quelle: geprüftes Wiki / lojxlab", "Kaynak: doğrulanmış Wiki / lojxlab", "Источник: проверенная Wiki / lojxlab", "来源：已核实 Wiki / lojxlab"),
        "estimated_source" to listOf("Source : Estimation (à confirmer en jeu)", "Source: estimate (confirm in game)", "Quelle: Schätzung (im Spiel prüfen)", "Kaynak: tahmin (oyunda doğrulayın)", "Источник: оценка (проверьте в игре)", "来源：估算（请在游戏中确认）"),
        "start" to listOf("Démarrer", "Start", "Starten", "Başlat", "Запустить", "开始"),
        "start_cycles" to listOf("Démarrer tous les cycles actifs", "Start all active cycles", "Alle aktiven Zyklen starten", "Tüm etkin döngüleri başlat", "Запустить все активные циклы", "启动所有启用的计时器"),
        "custom_duration" to listOf("Durée personnalisée (minutes)", "Custom duration (minutes)", "Benutzerdefinierte Dauer (Minuten)", "Özel süre (dakika)", "Своя длительность (минуты)", "自定义时长（分钟）"),
        "duration_range" to listOf("De 1 à 10 080 minutes (7 jours)", "From 1 to 10,080 minutes (7 days)", "Von 1 bis 10.080 Minuten (7 Tage)", "1–10.080 dakika (7 gün)", "От 1 до 10 080 минут (7 дней)", "1 至 10,080 分钟（7 天）")
    )
    val index = when (language) {
        AppLanguage.FR -> 0
        AppLanguage.EN -> 1
        AppLanguage.JA, AppLanguage.KO -> 1
        AppLanguage.DE -> 2
        AppLanguage.TR -> 3
        AppLanguage.RU -> 4
        AppLanguage.ZH -> 5
        AppLanguage.IT -> 6
    }
    val italian = if (language == AppLanguage.IT) mapOf(
        "power" to "Potenza attuale", "not_captured" to "Non acquisita",
        "no_resources" to "Nessuna risorsa acquisita per ora.", "robot_inventory" to "Inventario robot del profilo",
        "robot_name" to "Nome robot", "level" to "Livello", "rarity_stars" to "Rarità / stelle",
        "power_optional" to "Potenza (facoltativa)", "active_bonuses" to "Bonus attivi / statistiche",
        "skills_effects" to "Abilità / effetti (facoltativo)", "save_robot" to "Aggiungi / aggiorna robot",
        "no_robot" to "Nessun robot salvato in questo profilo.", "remove" to "Rimuovi",
        "event_journal" to "Registro eventi del profilo", "save_result" to "Salva risultato",
        "no_event" to "Nessun risultato evento salvato per questo profilo.", "prerequisites" to "Prerequisiti",
        "food" to "Cibo", "wood" to "Legno", "steel" to "Acciaio", "gasoline" to "Benzina",
        "verified_source" to "Fonte: Wiki / lojxlab verificata", "estimated_source" to "Fonte: stima (da confermare nel gioco)",
        "start" to "Avvia", "start_cycles" to "Avvia tutti i cicli attivi",
        "custom_duration" to "Durata personalizzata (minuti)", "duration_range" to "Da 1 a 10.080 minuti (7 giorni)"
    )[key] else null
    val native = when (language) {
        AppLanguage.JA -> mapOf(
            "power" to "現在の戦力", "not_captured" to "未取得",
            "no_resources" to "資源はまだ記録されていません。", "robot_inventory" to "プロフィールのロボット一覧",
            "robot_name" to "ロボット名", "level" to "レベル", "rarity_stars" to "レア度 / 星",
            "power_optional" to "戦力（任意）", "active_bonuses" to "有効なボーナス / ステータス",
            "skills_effects" to "スキル / 効果（任意）", "save_robot" to "ロボットを追加 / 更新",
            "no_robot" to "このプロフィールにはロボットが登録されていません。", "remove" to "削除",
            "event_journal" to "プロフィールのイベント履歴", "save_result" to "結果を保存",
            "no_event" to "このプロフィールにはイベント結果がありません。", "prerequisites" to "必要条件",
            "food" to "食料", "wood" to "木材", "steel" to "鋼材", "gasoline" to "ガソリン",
            "verified_source" to "出典：確認済み Wiki / lojxlab", "estimated_source" to "出典：推定（ゲーム内で確認）",
            "start" to "開始", "start_cycles" to "有効なサイクルをすべて開始",
            "custom_duration" to "時間を指定（分）", "duration_range" to "1～10,080分（7日間）"
        )[key]
        AppLanguage.KO -> mapOf(
            "power" to "현재 전투력", "not_captured" to "미수집",
            "no_resources" to "아직 기록된 자원이 없습니다.", "robot_inventory" to "프로필 로봇 목록",
            "robot_name" to "로봇 이름", "level" to "레벨", "rarity_stars" to "희귀도 / 별",
            "power_optional" to "전투력(선택 사항)", "active_bonuses" to "활성 보너스 / 능력치",
            "skills_effects" to "스킬 / 효과(선택 사항)", "save_robot" to "로봇 추가 / 업데이트",
            "no_robot" to "이 프로필에 등록된 로봇이 없습니다.", "remove" to "삭제",
            "event_journal" to "프로필 이벤트 기록", "save_result" to "결과 저장",
            "no_event" to "이 프로필에 저장된 이벤트 결과가 없습니다.", "prerequisites" to "필수 조건",
            "food" to "식량", "wood" to "목재", "steel" to "강철", "gasoline" to "휘발유",
            "verified_source" to "출처: 확인된 Wiki / lojxlab", "estimated_source" to "출처: 추정치(게임에서 확인)",
            "start" to "시작", "start_cycles" to "활성 주기 모두 시작",
            "custom_duration" to "사용자 지정 시간(분)", "duration_range" to "1~10,080분(7일)"
        )[key]
        else -> null
    }
    return native ?: italian ?: translations[key]?.getOrNull(index)
        ?: translations[key]?.getOrNull(1)
        ?: key
}

private enum class AssistantTab {
    TABLEAU, HEROS, ROBOTS, RESSOURCES, CONSEILS, ALLIANCE, HISTORIQUE, AMELIORATIONS, CODES, PARAMETRES;

    fun titleFor(lang: AppLanguage): String = when (this) {
        TABLEAU -> when (lang) {
            AppLanguage.FR -> "Tableau"
            AppLanguage.TR -> "Ana Sayfa"
            AppLanguage.RU -> "Главная"
            AppLanguage.ZH -> "主页"
            AppLanguage.DE -> "Start"
            AppLanguage.EN -> "Home"
            AppLanguage.JA -> "ホーム"
            AppLanguage.KO -> "홈"
            AppLanguage.IT -> "Home"
        }
        HEROS -> when (lang) {
            AppLanguage.FR -> "Héros"
            AppLanguage.TR -> "Kahraman"
            AppLanguage.RU -> "Герои"
            AppLanguage.ZH -> "英雄"
            AppLanguage.DE -> "Helden"
            AppLanguage.EN -> "Heroes"
            AppLanguage.JA -> "英雄"
            AppLanguage.KO -> "영웅"
            AppLanguage.IT -> "Eroi"
        }
        ROBOTS -> when (lang) {
            AppLanguage.FR -> "Robots"
            AppLanguage.TR -> "Robotlar"
            AppLanguage.RU -> "Роботы"
            AppLanguage.ZH -> "机器人"
            AppLanguage.DE -> "Roboter"
            AppLanguage.EN -> "Robots"
            AppLanguage.JA -> "ロボット"
            AppLanguage.KO -> "로봇"
            AppLanguage.IT -> "Robot"
        }
        RESSOURCES -> when (lang) {
            AppLanguage.FR -> "Ressources"
            AppLanguage.TR -> "Kaynaklar"
            AppLanguage.RU -> "Ресурсы"
            AppLanguage.ZH -> "资源"
            AppLanguage.DE -> "Ressourcen"
            AppLanguage.EN -> "Resources"
            AppLanguage.JA -> "資源"
            AppLanguage.KO -> "자원"
            AppLanguage.IT -> "Risorse"
        }
        CONSEILS -> when (lang) {
            AppLanguage.FR -> "Événements"
            AppLanguage.TR -> "Etkinlik"
            AppLanguage.RU -> "События"
            AppLanguage.ZH -> "活动"
            AppLanguage.DE -> "Events"
            AppLanguage.EN -> "Events"
            AppLanguage.JA -> "イベント"
            AppLanguage.KO -> "이벤트"
            AppLanguage.IT -> "Eventi"
        }
        ALLIANCE -> when (lang) {
            AppLanguage.FR -> "Alliance"
            AppLanguage.TR -> "İttifak"
            AppLanguage.RU -> "Альянс"
            AppLanguage.ZH -> "联盟"
            AppLanguage.DE -> "Allianz"
            AppLanguage.EN -> "Alliance"
            AppLanguage.JA -> "同盟"
            AppLanguage.KO -> "동맹"
            AppLanguage.IT -> "Alleanza"
        }
        HISTORIQUE -> when (lang) {
            AppLanguage.FR -> "Historique"
            AppLanguage.TR -> "Geçmiş"
            AppLanguage.RU -> "История"
            AppLanguage.ZH -> "记录"
            AppLanguage.DE -> "Verlauf"
            AppLanguage.EN -> "History"
            AppLanguage.JA -> "履歴"
            AppLanguage.KO -> "기록"
            AppLanguage.IT -> "Cronologia"
        }
        CODES -> when (lang) {
            AppLanguage.FR -> "Codes"
            AppLanguage.EN -> "Codes"
            AppLanguage.JA -> "コード"
            AppLanguage.KO -> "쿠폰"
            AppLanguage.DE -> "Codes"
            AppLanguage.TR -> "Kodlar"
            AppLanguage.RU -> "Коды"
            AppLanguage.ZH -> "兑换码"
            AppLanguage.IT -> "Codici"
        }
        AMELIORATIONS -> when (lang) {
            AppLanguage.FR -> "Idées"
            AppLanguage.TR -> "Fikirler"
            AppLanguage.RU -> "Идеи"
            AppLanguage.ZH -> "建议"
            AppLanguage.DE -> "Ideen"
            AppLanguage.EN -> "Ideas"
            AppLanguage.JA -> "提案"
            AppLanguage.KO -> "제안"
            AppLanguage.IT -> "Idee"
        }
        PARAMETRES -> when (lang) {
            AppLanguage.FR -> "Paramètres"
            AppLanguage.EN -> "Settings"
            AppLanguage.JA -> "設定"
            AppLanguage.KO -> "설정"
            AppLanguage.DE -> "Einstellungen"
            AppLanguage.TR -> "Ayarlar"
            AppLanguage.RU -> "Настройки"
            AppLanguage.ZH -> "设置"
            AppLanguage.IT -> "Impostazioni"
        }
    }
}

private enum class ResourceSubTab {
    INVENTAIRE, ROBOTS, EVENEMENTS, BATIMENTS, HEROS_OBJETS, DEVELOPPEMENTS, ROUTINE, PROGRESSION, SVS;

    fun labelFor(lang: AppLanguage): String = when (this) {
        INVENTAIRE -> when (lang) {
            AppLanguage.FR -> "Inventaire"
            AppLanguage.TR -> "Envanter"
            AppLanguage.RU -> "Инвентарь"
            AppLanguage.ZH -> "库存"
            AppLanguage.DE -> "Inventar"
            AppLanguage.EN -> "Inventory"
            AppLanguage.JA -> "在庫"
            AppLanguage.KO -> "인벤토리"
            AppLanguage.IT -> "Inventario"
        }
        BATIMENTS -> when (lang) {
            AppLanguage.FR -> "Calcul Bâtiments"
            AppLanguage.TR -> "Bina Hesabı"
            AppLanguage.RU -> "Кальк. зданий"
            AppLanguage.ZH -> "建筑计算"
            AppLanguage.DE -> "Gebäude"
            AppLanguage.EN -> "Buildings Calc"
            AppLanguage.JA -> "建物計算"
            AppLanguage.KO -> "건물 계산"
            AppLanguage.IT -> "Calcolo edifici"
        }
        HEROS_OBJETS -> when (lang) {
            AppLanguage.FR -> "Calcul Héros"
            AppLanguage.TR -> "Kahraman Hesabı"
            AppLanguage.RU -> "Кальк. героев"
            AppLanguage.ZH -> "英雄计算"
            AppLanguage.DE -> "Helden-Rechner"
            AppLanguage.EN -> "Hero Calc"
            AppLanguage.JA -> "英雄計算"
            AppLanguage.KO -> "영웅 계산"
            AppLanguage.IT -> "Calcolo eroi"
        }
        DEVELOPPEMENTS -> when (lang) {
            AppLanguage.FR -> "Développements"
            AppLanguage.TR -> "Gelişim"
            AppLanguage.RU -> "Развитие"
            AppLanguage.ZH -> "发展"
            AppLanguage.DE -> "Entwicklung"
            AppLanguage.EN -> "Development"
            AppLanguage.JA -> "開発"
            AppLanguage.KO -> "개발"
            AppLanguage.IT -> "Sviluppo"
        }
        ROUTINE -> when (lang) {
            AppLanguage.FR -> "Routine Hors-Jeu"
            AppLanguage.TR -> "Çevrimdışı Rutin"
            AppLanguage.RU -> "Авто-таймеры"
            AppLanguage.ZH -> "离线循环"
            AppLanguage.DE -> "Offline-Routine"
            AppLanguage.EN -> "Offline Routine"
            AppLanguage.JA -> "オフラインルーティン"
            AppLanguage.KO -> "오프라인 루틴"
            AppLanguage.IT -> "Routine offline"
        }
        PROGRESSION -> when (lang) {
            AppLanguage.FR -> "Objectifs"
            AppLanguage.TR -> "Hedefler"
            AppLanguage.RU -> "Цели"
            AppLanguage.ZH -> "目标"
            AppLanguage.DE -> "Ziele"
            AppLanguage.EN -> "Goals"
            AppLanguage.JA -> "目標"
            AppLanguage.KO -> "목표"
            AppLanguage.IT -> "Obiettivi"
        }
        SVS -> when (lang) {
            AppLanguage.FR -> "Prépa SVS"
            AppLanguage.TR -> "SvS Planı"
            AppLanguage.RU -> "План SvS"
            AppLanguage.ZH -> "SVS计划"
            AppLanguage.DE -> "SvS-Plan"
            AppLanguage.EN -> "SvS Prep"
            AppLanguage.JA -> "SvS準備"
            AppLanguage.KO -> "SvS 준비"
            AppLanguage.IT -> "Piano SvS"
        }
        ROBOTS -> when (lang) {
            AppLanguage.FR -> "Robots"
            AppLanguage.TR -> "Robotlar"
            AppLanguage.RU -> "Роботы"
            AppLanguage.ZH -> "机器人"
            AppLanguage.DE -> "Roboter"
            AppLanguage.EN -> "Robots"
            AppLanguage.JA -> "ロボット"
            AppLanguage.KO -> "로봇"
            AppLanguage.IT -> "Robot"
        }
        EVENEMENTS -> when (lang) {
            AppLanguage.FR -> "Suivi événements"
            AppLanguage.TR -> "Etkinlik takibi"
            AppLanguage.RU -> "События"
            AppLanguage.ZH -> "活动记录"
            AppLanguage.DE -> "Eventverlauf"
            AppLanguage.EN -> "Event tracking"
            AppLanguage.JA -> "イベント履歴"
            AppLanguage.KO -> "이벤트 기록"
            AppLanguage.IT -> "Monitoraggio eventi"
        }
    }
}

private data class AndroidRoutineItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val minutes: Int,
    val enabled: Boolean,
    val endsAtMs: Long?,
    val pausedRemainingMs: Long? = null,
    val durationInput: String = minutes.toString()
)

private data class AndroidQueuedUri(
    val id: String,
    val uri: Uri,
    val label: String,
    val progress: Int = 0,
    val status: String = "waiting",
    val summary: String? = null
)

private data class AndroidCaptureQueueRestore(
    val items: List<AndroidQueuedUri>,
    val corruptSnapshot: String? = null
)

private data class WardenLevelReq(
    val level: Int,
    val prereqs: String,
    val food: Long,
    val wood: Long,
    val steel: Long,
    val gasoline: Long,
    val verified: Boolean
)

private val WARDEN_LEVELS_TABLE = listOf(
    WardenLevelReq(2, "Cuisine Niv. 1", 0, 350, 0, 0, true),
    WardenLevelReq(3, "Cellule 1 Niv. 2", 0, 1_600, 0, 0, true),
    WardenLevelReq(4, "Usine Niv. 3", 0, 3_600, 700, 0, true),
    WardenLevelReq(5, "Cellule 3 Niv. 3", 0, 15_000, 3_000, 0, true),
    WardenLevelReq(6, "Approvisionnement 1 · Douches 5", 0, 40_000, 8_000, 2_000, true),
    WardenLevelReq(7, "Cour Niv. 5", 0, 140_000, 28_000, 2_000, true),
    WardenLevelReq(8, "Caserne Shieldbearers Niv. 7", 0, 240_000, 48_000, 12_000, true),
    WardenLevelReq(9, "Comms Niv. 8 · Infirmerie 1", 0, 500_000, 100_000, 25_000, true),
    WardenLevelReq(10, "Caserne Shooters 9 · Labo 1", 0, 900_000, 180_000, 45_000, true),
    WardenLevelReq(11, "Comms 10 · Caserne Bombers 10", 2_500_000, 2_500_000, 500_000, 125_000, true),
    WardenLevelReq(12, "Comms 11 · Commandement 1", 3_000_000, 3_000_000, 600_000, 150_000, true),
    WardenLevelReq(13, "Comms 12 · Caserne Shieldbearers 12", 4_500_000, 4_500_000, 900_000, 225_000, true),
    WardenLevelReq(14, "Comms 13 · Caserne Shooters 13", 6_000_000, 6_000_000, 1_200_000, 300_000, true),
    WardenLevelReq(15, "Comms 14 · Caserne Bombers 14", 9_000_000, 9_000_000, 1_800_000, 450_000, true),
    WardenLevelReq(16, "Comms 15 · Shieldbearers 15 (Crystal Clash)", 18_000_000, 18_000_000, 3_600_000, 900_000, true),
    WardenLevelReq(17, "Comms 16 · Shooters 16", 25_000_000, 25_000_000, 5_000_000, 1_200_000, true),
    WardenLevelReq(18, "Comms 17 · Bombers 17", 30_000_000, 30_000_000, 6_000_000, 1_500_000, true),
    WardenLevelReq(19, "Comms 18 · Caserne Niv. 18 (Estimé)", 35_000_000, 35_000_000, 7_000_000, 1_750_000, false),
    WardenLevelReq(20, "Comms 19 · Laboratoire 19", 40_000_000, 40_000_000, 8_000_000, 2_000_000, true),
    WardenLevelReq(21, "Comms 20 · Caserne 20 (Estimé)", 55_000_000, 55_000_000, 11_000_000, 2_750_000, false),
    WardenLevelReq(22, "Comms 21 · Caserne 21 (Estimé)", 75_000_000, 75_000_000, 15_000_000, 3_750_000, false),
    WardenLevelReq(23, "Comms 22 · Caserne 22 (Estimé)", 100_000_000, 100_000_000, 20_000_000, 5_000_000, false),
    WardenLevelReq(24, "Comms 23 · Labo/Caserne 23 (Estimé)", 130_000_000, 130_000_000, 26_000_000, 6_500_000, false),
    WardenLevelReq(25, "Comms 24 · Bâtiment Niv. 24", 160_000_000, 160_000_000, 32_000_000, 8_000_000, true),
    WardenLevelReq(26, "Comms 25 · Caserne 25 (Estimé)", 210_000_000, 210_000_000, 42_000_000, 10_500_000, false),
    WardenLevelReq(27, "Comms 26 · Caserne 26 (Estimé)", 270_000_000, 270_000_000, 54_000_000, 13_500_000, false),
    WardenLevelReq(28, "Comms 27 · Labo 27 (Estimé)", 340_000_000, 340_000_000, 68_000_000, 17_000_000, false),
    WardenLevelReq(29, "Comms 28 · Caserne 28 (Estimé)", 430_000_000, 430_000_000, 86_000_000, 21_500_000, false),
    WardenLevelReq(30, "Comms 29 · Bâtiment 29 → Débloque Forticlad", 550_000_000, 550_000_000, 110_000_000, 27_500_000, false)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LandsOfJailAssistantApp(
    repository: GeminiAssistantRepository,
    sharedScreenshotUri: Uri?,
    onConsumeSharedUri: () -> Unit,
    capturedScreenPayload: CapturedScreenPayload?,
    onConsumeCapturedScreen: () -> Unit,
    openAllianceNotifications: Boolean = false
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var availableAppUpdate by remember { mutableStateOf<com.landsofjail.assistant.update.AppUpdateInfo?>(null) }
    LaunchedEffect(Unit) {
        availableAppUpdate = withContext(Dispatchers.IO) {
            AppUpdateChecker.check(context)
        }
    }

    var currentLang by remember(context) {
        mutableStateOf(
            runCatching {
                val savedCode = context.getSharedPreferences(
                    "lands_of_jail_account_v1",
                    Context.MODE_PRIVATE
                ).getString("app_language_code", AppLanguage.FR.code)
                AppLanguage.entries.firstOrNull { it.code == savedCode } ?: AppLanguage.FR
            }.getOrDefault(AppLanguage.FR)
        )
    }
    LaunchedEffect(currentLang) {
        context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
            .edit()
            .putString("app_language_code", currentLang.code)
            .apply()
    }
    var languageMenuExpanded by remember { mutableStateOf(false) }
    var currentTab by remember { mutableStateOf(if (openAllianceNotifications) AssistantTab.ALLIANCE else AssistantTab.TABLEAU) }
    LaunchedEffect(openAllianceNotifications) {
        if (openAllianceNotifications) currentTab = AssistantTab.ALLIANCE
    }
    val giftCodeJson = remember { Json { ignoreUnknownKeys = true } }
    val giftCodePrefs = remember(context) { context.getSharedPreferences("gift_codes_cache_v1", Context.MODE_PRIVATE) }
    var giftCodeSnapshot by remember {
        mutableStateOf(runCatching {
            giftCodeJson.decodeFromString<GiftCodeSnapshot>(giftCodePrefs.getString("snapshot", "") ?: "")
        }.getOrElse { GiftCodeRepository.initialSnapshot() })
    }
    var giftCodesRefreshing by remember { mutableStateOf(false) }
    // Le callback de cycle de vie reste enregistré entre les recompositions :
    // lire le snapshot le plus récent évite d'écraser les codes ajoutés depuis
    // la première ouverture de l'écran.
    val latestGiftCodeSnapshot = rememberUpdatedState(giftCodeSnapshot)
    val giftCodeRefreshMutex = remember { kotlinx.coroutines.sync.Mutex() }
    fun toggleGiftCodeUsed(code: String, used: Boolean) {
        val updated = GiftCodeRepository.markAsUsed(latestGiftCodeSnapshot.value, code, used)
        giftCodeSnapshot = updated
        giftCodePrefs.edit().putString("snapshot", giftCodeJson.encodeToString(updated)).apply()
    }
    suspend fun refreshGiftCodesSafely(): Boolean {
        if (!giftCodeRefreshMutex.tryLock()) return false
        giftCodesRefreshing = true
        return try {
            val previous = latestGiftCodeSnapshot.value
            val refreshed = withContext(Dispatchers.IO) { GiftCodeRepository.refresh(previous) }
            giftCodeSnapshot = refreshed
            giftCodePrefs.edit().putString("snapshot", giftCodeJson.encodeToString(refreshed)).apply()
            // An unchanged timestamp means every source failed; allow an earlier retry.
            refreshed.updatedAt != previous.updatedAt
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            giftCodeSnapshot = latestGiftCodeSnapshot.value.copy(
                sourceErrors = listOf(if (currentLang == AppLanguage.FR) "Actualisation impossible." else error.message ?: "Actualisation impossible")
            )
            false
        } finally {
            giftCodesRefreshing = false
            giftCodeRefreshMutex.unlock()
        }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                // Première ouverture puis au maximum une vérification automatique toutes les 6 h.
                // Le bouton d'actualisation manuelle reste toujours disponible.
                val now = System.currentTimeMillis()
                val lastAutoRefresh = giftCodePrefs.getLong("last_auto_refresh_at_ms", 0L)
                if (GiftCodeRepository.shouldAutoRefresh(lastAutoRefresh, now)) {
                    lifecycleOwner.lifecycleScope.launch {
                        if (refreshGiftCodesSafely()) {
                            giftCodePrefs.edit()
                                .putLong("last_auto_refresh_at_ms", System.currentTimeMillis())
                                .apply()
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var playerRole by remember { mutableStateOf(PlayerRole.POLYVALENT_F2P) }
    var packageFilter by remember { mutableStateOf(UsageStatsDetector.DEFAULT_GAME_PACKAGE_KEYWORD) }
    var alwaysKeepOverlay by remember { mutableStateOf(true) }

    var hasUsagePermission by remember { mutableStateOf(UsageStatsDetector.hasUsageStatsPermission(context)) }
    var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    val isMonitoringRunning by GameForegroundMonitorService.isRunning.collectAsState()
    val isGameForeground by GameForegroundMonitorService.detectedGameForeground.collectAsState()
    val isAutoCapturing by GameForegroundMonitorService.isAutoCapturing.collectAsState()
    var autoCaptureIntervalSeconds by remember { mutableIntStateOf(10) }

    val accountPrefs = remember(context) {
        context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
    }
    val accountJson = remember { Json { ignoreUnknownKeys = true } }
    val profileAuth = remember(context) { SupabaseAuthRepository(context) }
    var accountDataLoaded by remember { mutableStateOf(false) }
    var allianceWorkspace by remember {
        mutableStateOf(runCatching {
            accountJson.decodeFromString<AllianceWorkspace>(
                accountPrefs.getString("alliance_workspace", "{}") ?: "{}"
            )
        }.getOrDefault(AllianceWorkspace()))
    }

    // Player identity and alliance details are now collected directly in account signup.
    var showAllianceOnboarding by remember { mutableStateOf(false) }
    var onboardingPlayerName by remember { mutableStateOf(allianceWorkspace.ownProfile.playerName) }
    var onboardingServer by remember { mutableStateOf(allianceWorkspace.server) }
    var onboardingAllianceTag by remember { mutableStateOf(allianceWorkspace.allianceName) }
    var onboardingRank by remember { mutableStateOf(allianceWorkspace.ownProfile.rank) }

    var analyses by remember {
        mutableStateOf(runCatching {
            accountJson.decodeFromString<List<ScreenshotAnalysis>>(
                accountPrefs.getString("analyses", "[]") ?: "[]"
            )
        }.getOrDefault(emptyList()))
    }
    var heroes by remember {
        mutableStateOf(runCatching {
            accountJson.decodeFromString<List<HeroRecord>>(
                accountPrefs.getString("heroes", "[]") ?: "[]"
            )
        }.getOrDefault(emptyList()))
    }
    var resources by remember {
        mutableStateOf(runCatching {
            com.landsofjail.assistant.model.mergeResourceRecords(
                accountJson.decodeFromString<List<ResourceRecord>>(
                    accountPrefs.getString("resources", "[]") ?: "[]"
                ),
                emptyList()
            )
        }.getOrDefault(emptyList()))
    }
    var robots by remember { mutableStateOf(emptyList<RobotRecord>()) }
    var eventRecords by remember { mutableStateOf(emptyList<EventProgressRecord>()) }
    var currentPower by remember {
        mutableStateOf(runCatching {
            accountJson.decodeFromString<PowerMetric?>(
                accountPrefs.getString("current_power", "null") ?: "null"
            )
        }.getOrNull())
    }

    var localProfiles by remember {
        mutableStateOf(runCatching {
            accountJson.decodeFromString<List<LocalGameAccountProfile>>(
                accountPrefs.getString("local_game_profiles_v1", "[]") ?: "[]"
            )
        }.getOrDefault(emptyList()))
    }
    var activeProfileId by remember {
        mutableStateOf(accountPrefs.getString("active_game_profile_v1", null).orEmpty())
    }
    var showProfileDialog by remember { mutableStateOf(false) }
    var editingProfileId by remember { mutableStateOf<String?>(null) }
    var profileNameInput by remember { mutableStateOf("") }
    var deletingProfileId by remember { mutableStateOf<String?>(null) }
    var isProfileSyncing by remember { mutableStateOf(false) }
    var selectedAdviceMode by remember { mutableStateOf(AdviceMode.TRIAL_CAGE) }
    var adviceResult by remember { mutableStateOf<TacticalAdviceResult?>(null) }
    val gameIntelPrefs = remember(context) {
        context.getSharedPreferences("game_intel_cache_v1", Context.MODE_PRIVATE)
    }
    var gameIntel by remember {
        mutableStateOf(runCatching {
            gameIntelPrefs.getString("snapshot", null)?.let {
                accountJson.decodeFromString<GameIntelSnapshot>(it)
            }
        }.getOrNull())
    }
    var gameIntelLoading by remember { mutableStateOf(false) }
    var gameIntelError by remember { mutableStateOf<String?>(null) }
    var routineRevision by remember { mutableIntStateOf(0) }

    // Une seule actualisation à l'ouverture, uniquement si un backend est configuré.
    // En mode local-first (backend vide), aucune requête réseau inutile n'est lancée :
    // le dernier instantané sauvegardé reste disponible hors ligne.
    LaunchedEffect(Unit) {
        if (repository.isRemoteBackendEnabled) {
            gameIntelLoading = true
            repository.fetchGameIntel(forceRefresh = false)
                .onSuccess { snapshot ->
                    gameIntel = snapshot
                    gameIntelPrefs.edit()
                        .putString("snapshot", accountJson.encodeToString(snapshot))
                        .putLong("saved_at", System.currentTimeMillis())
                        .apply()
                }
                .onFailure { gameIntelError = if (currentLang == AppLanguage.FR) "Veille indisponible." else it.message ?: "Veille indisponible." }
            gameIntelLoading = false
        } else {
            gameIntelLoading = false
            gameIntelError = null
        }
    }

    fun readRoutineState(profileId: String): Map<String, String> {
        val prefs = context.getSharedPreferences("offline_routine_" + profileId, Context.MODE_PRIVATE)
        return prefs.all.mapNotNull { (key, value) ->
            val encoded = when (value) {
                is String -> "S|" + value
                is Int -> "I|" + value
                is Long -> "L|" + value
                is Boolean -> "B|" + value
                is Float -> "F|" + value
                is Set<*> -> "SS|" + value.filterIsInstance<String>().joinToString("\u001F")
                else -> null
            }
            encoded?.let { key to it }
        }.toMap()
    }

    fun restoreRoutineState(profileId: String, state: Map<String, String>, clearWhenEmpty: Boolean = false) {
        // Older snapshots did not contain routine data: preserve local timers for those.
        // Versioned snapshots may intentionally contain no timers and must clear stale state.
        if (state.isEmpty() && !clearWhenEmpty) return
        val prefs = context.getSharedPreferences("offline_routine_" + profileId, Context.MODE_PRIVATE)
        val editor = prefs.edit().clear()
        state.forEach { (key, encoded) ->
            val separator = encoded.indexOf('|')
            if (separator > 0) {
                val type = encoded.substring(0, separator)
                val value = encoded.substring(separator + 1)
                when (type) {
                    "S" -> editor.putString(key, value)
                    "I" -> value.toIntOrNull()?.let { editor.putInt(key, it) }
                    "L" -> value.toLongOrNull()?.let { editor.putLong(key, it) }
                    "B" -> editor.putBoolean(key, value.toBoolean())
                    "F" -> value.toFloatOrNull()?.let { editor.putFloat(key, it) }
                    "SS" -> editor.putStringSet(key, value.split("\u001F").filter { it.isNotEmpty() }.toSet())
                }
            }
        }
        editor.commit()
    }

    fun currentProfileSnapshot() = LocalGameProfileSnapshot(
        allianceWorkspace = allianceWorkspace,
        analyses = analyses.take(50),
        heroes = heroes,
        resources = resources,
        robots = robots,
        eventRecords = eventRecords,
        currentPower = currentPower,
        adviceMode = selectedAdviceMode.name,
        adviceResult = adviceResult,
        playerRole = playerRole.name,
        routineState = if (activeProfileId.isNotBlank()) readRoutineState(activeProfileId) else emptyMap(),
        schemaVersion = 2
    )

    fun saveActiveProfile() {
        if (activeProfileId.isBlank()) return
        val snapshotJson = accountJson.encodeToString(currentProfileSnapshot())
        localProfiles = localProfiles.map { profile ->
            if (profile.id == activeProfileId) profile.copy(
                stateJson = snapshotJson,
                updatedAtIso = Instant.now().toString()
            ) else profile
        }
    }

    // Snapshot the live Compose state as well as inactive profile/routine stores.
    // The sync operation uses this fingerprint to avoid applying a stale cloud
    // merge over edits made locally while network requests are in flight.
    fun currentLocalSyncFingerprint(): String = buildString {
        localProfiles.forEach { profile ->
            val isActive = profile.id == activeProfileId
            val snapshot = if (isActive) {
                currentProfileSnapshot()
            } else {
                runCatching {
                    accountJson.decodeFromString<LocalGameProfileSnapshot>(profile.stateJson)
                }.getOrDefault(LocalGameProfileSnapshot())
            }.copy(routineState = readRoutineState(profile.id))
            val values = listOf(
                profile.id,
                profile.name,
                if (isActive) "" else profile.stateJson,
                accountJson.encodeToString(snapshot)
            )
            values.forEach { value -> append(value.length).append(':').append(value) }
        }
    }

    LaunchedEffect(Unit) {
        if (localProfiles.isEmpty()) {
            // One-time, additive migration: copy the existing account data into profile 1.
            // Legacy keys remain untouched as a recovery copy.
            val id = UUID.randomUUID().toString()
            val first = LocalGameAccountProfile(
                id = id,
                name = "Profil 1",
                stateJson = accountJson.encodeToString(currentProfileSnapshot()),
                updatedAtIso = Instant.now().toString()
            )
            localProfiles = listOf(first)
            activeProfileId = id
            accountPrefs.edit()
                .putString("local_game_profiles_v1", accountJson.encodeToString(listOf(first)))
                .putString("active_game_profile_v1", id)
                .putBoolean("local_game_profiles_migrated_v1", true)
                .commit()
        } else {
            val selected = localProfiles.firstOrNull { it.id == activeProfileId }
                ?: localProfiles.first()
            activeProfileId = selected.id
            runCatching {
                val snapshot = accountJson.decodeFromString<LocalGameProfileSnapshot>(selected.stateJson)
                allianceWorkspace = snapshot.allianceWorkspace
                analyses = snapshot.analyses
                heroes = snapshot.heroes
                resources = snapshot.resources
                                             robots = snapshot.robots
                                             eventRecords = snapshot.eventRecords
                currentPower = snapshot.currentPower
                selectedAdviceMode = runCatching { AdviceMode.valueOf(snapshot.adviceMode) }.getOrDefault(AdviceMode.TRIAL_CAGE)
                adviceResult = snapshot.adviceResult
                playerRole = runCatching { PlayerRole.valueOf(snapshot.playerRole) }.getOrDefault(PlayerRole.POLYVALENT_F2P)
                restoreRoutineState(selected.id, snapshot.routineState, clearWhenEmpty = snapshot.schemaVersion != null && snapshot.schemaVersion >= 2)
                routineRevision += 1
            }
            accountPrefs.edit().putString("active_game_profile_v1", selected.id).commit()
        }
        accountDataLoaded = true
    }

    LaunchedEffect(allianceWorkspace, analyses, heroes, resources, robots, eventRecords, currentPower, selectedAdviceMode, adviceResult, playerRole, activeProfileId, accountDataLoaded) {
        if (accountDataLoaded && activeProfileId.isNotBlank()) {
            val snapshotJson = accountJson.encodeToString(currentProfileSnapshot())
            localProfiles = localProfiles.map { profile ->
                if (profile.id == activeProfileId && profile.stateJson != snapshotJson) profile.copy(
                    stateJson = snapshotJson,
                    updatedAtIso = Instant.now().toString()
                ) else profile
            }
            accountPrefs.edit()
                .putString("local_game_profiles_v1", accountJson.encodeToString(localProfiles))
                .putString("active_game_profile_v1", activeProfileId)
                .commit()
        }
    }

    LaunchedEffect(localProfiles, accountDataLoaded) {
        if (accountDataLoaded) {
            accountPrefs.edit()
                .putString("local_game_profiles_v1", accountJson.encodeToString(localProfiles))
                .commit()
        }
    }

    LaunchedEffect(allianceWorkspace) {
        accountPrefs.edit()
            .putString("alliance_workspace", accountJson.encodeToString(allianceWorkspace))
            .apply()
    }

    LaunchedEffect(analyses, heroes, resources, currentPower) {
        accountPrefs.edit()
            .putString("analyses", accountJson.encodeToString(analyses.take(50)))
            .putString("heroes", accountJson.encodeToString(heroes))
            .putString("resources", accountJson.encodeToString(resources))
            .putString("current_power", accountJson.encodeToString(currentPower))
            .apply()
    }

    var isAnalyzing by remember { mutableStateOf(false) }
    var singleAnalysisPercent by remember { mutableIntStateOf(0) }
    // Images are copied into app-private storage before queueing: gallery/share URI
    // grants may otherwise expire when Android recreates or kills the activity.
    val captureQueuePrefs = remember(context) {
        context.getSharedPreferences("capture_queue_v1", Context.MODE_PRIVATE)
    }
    val restoredCaptureQueue = remember(captureQueuePrefs) {
        val rawSnapshot = captureQueuePrefs.getString("pending", "[]") ?: "[]"
        runCatching {
            val saved = org.json.JSONArray(rawSnapshot)
            val queueDir = File(context.filesDir, "queued_captures").canonicalFile
            buildList {
                for (index in 0 until saved.length()) {
                    val item = saved.optJSONObject(index)
                        ?: throw IllegalArgumentException("Entrée de capture invalide à l’index $index")
                    val rawPath = item.optString("path")
                    val candidate = runCatching { File(rawPath).canonicalFile }.getOrNull()
                    // Never restore an arbitrary path from preferences as a deletable capture.
                    val isOwnedQueueFile = candidate?.parentFile == queueDir
                    val file = if (isOwnedQueueFile) candidate!! else File(queueDir, "missing-capture-$index")
                    val available = isOwnedQueueFile && file.isFile && file.length() > 0L
                    add(AndroidQueuedUri(
                        id = item.optString("id").ifBlank { UUID.randomUUID().toString() },
                        uri = Uri.fromFile(file),
                        label = item.optString("label").ifBlank { "Capture restaurée" },
                        progress = 0,
                        status = if (available) "waiting" else "missing",
                        summary = if (available) null else "Fichier de capture introuvable ou invalide après restauration."
                    ))
                }
            }
        }.fold(
            onSuccess = { AndroidCaptureQueueRestore(it) },
            onFailure = { AndroidCaptureQueueRestore(emptyList(), rawSnapshot) }
        )
    }
    var analysisQueue by remember(captureQueuePrefs) {
        mutableStateOf(restoredCaptureQueue.items)
    }
    var hasCorruptQueueSnapshot by remember(captureQueuePrefs) {
        mutableStateOf(restoredCaptureQueue.corruptSnapshot != null)
    }
    var hasQueueSnapshotSaveError by remember { mutableStateOf(false) }
    var isQueueRunning by remember { mutableStateOf(false) }
    // A generation token guarantees a worker restart even if true -> false -> true
    // is coalesced into one Compose frame while new captures arrive at shutdown.
    var queueWorkerGeneration by remember { mutableIntStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isFetchingAdvice by remember { mutableStateOf(false) }

    fun deleteQueuedImage(uri: Uri) {
        runCatching {
            val queueDir = File(context.filesDir, "queued_captures").canonicalFile
            val candidate = File(uri.path.orEmpty()).canonicalFile
            if (candidate.parentFile == queueDir) candidate.delete()
        }
    }

    // Persist only unfinished work. A task interrupted during analysis is restored
    // as waiting and safely retried; completed analyses already live in history.
    LaunchedEffect(analysisQueue.map { "${it.id}|${it.status}|${it.uri}" }, hasCorruptQueueSnapshot) {
        if (hasCorruptQueueSnapshot) return@LaunchedEffect
        val pending = org.json.JSONArray()
        analysisQueue.filter { it.status != "done" }.forEach { item ->
            val file = runCatching { File(item.uri.path.orEmpty()).canonicalFile }.getOrNull()
            val queueDir = File(context.filesDir, "queued_captures").canonicalFile
            if (file != null && file.parentFile == queueDir) {
                // Keep missing-file records too, so restart does not silently erase
                // the user's notice that a queued capture could not be restored.
                pending.put(org.json.JSONObject()
                    .put("id", item.id)
                    .put("path", file.absolutePath)
                    .put("label", item.label))
            }
        }
        val saved = withContext(Dispatchers.IO) {
            captureQueuePrefs.edit().putString("pending", pending.toString()).commit()
        }
        hasQueueSnapshotSaveError = !saved
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasUsagePermission = UsageStatsDetector.hasUsageStatsPermission(context)
                hasOverlayPermission = Settings.canDrawOverlays(context)

                // Check pending alliance requests when the app starts or returns to foreground.
                val linkedAllianceId = accountPrefs.getString("cloud_alliance_id", "").orEmpty()
                if (profileAuth.currentSession() != null && linkedAllianceId.isNotBlank()) {
                    // This observer outlives individual recompositions; use the Activity lifecycle scope.
                    lifecycleOwner.lifecycleScope.launch {
                        profileAuth.fetchPendingAllianceJoinRequests(linkedAllianceId).onSuccess { pending ->
                            val previousIds = accountPrefs.getStringSet("notified_join_request_ids", emptySet()).orEmpty().toSet()
                            val currentIds = pending.map { it.id }.toSet()
                            val newCount = (currentIds - previousIds).size
                            if (newCount > 0) notifyAllianceJoinRequests(context, newCount)
                            accountPrefs.edit().putStringSet("notified_join_request_ids", previousIds + currentIds).apply()
                        }
                    }
                }

            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun normalizedKey(value: String): String =
        value.lowercase().trim().replace(Regex("\\s+"), " ")

    fun mergeHeroRecords(existing: List<HeroRecord>, incoming: List<HeroRecord>): List<HeroRecord> {
        val merged = existing.toMutableList()
        incoming.forEach { fresh ->
            val key = normalizedKey(fresh.nom)
            if (key.isBlank()) return@forEach
            val existingIndex = merged.indexOfFirst { normalizedKey(it.nom) == key }
            val previous = merged.getOrNull(existingIndex)
            if (previous == null) {
                val initialUncertainFields = if (fresh.incertain && fresh.champsIncertains.isEmpty()) {
                    listOf("niveau", "rarete", "etoiles", "rolehero", "puissancehero")
                } else fresh.champsIncertains
                merged.add(fresh.copy(
                    champsIncertains = initialUncertainFields,
                    incertain = fresh.incertain || initialUncertainFields.isNotEmpty()
                ))
            } else {
                val freshUncertainFields = if (fresh.incertain && fresh.champsIncertains.isEmpty()) {
                    setOf("niveau", "rarete", "etoiles", "rolehero", "puissancehero")
                } else fresh.champsIncertains.map { it.trim().lowercase() }.toSet()
                fun freshFieldReliable(field: String): Boolean = field !in freshUncertainFields
                fun chooseTextField(field: String, oldValue: String?, newValue: String?): String? = when {
                    freshFieldReliable(field) && !newValue.isNullOrBlank() -> newValue
                    !oldValue.isNullOrBlank() -> oldValue
                    else -> newValue
                }
                val unresolvedFields = unresolvedHeroFields(previous, fresh)
                val skills = mergeHeroSkills(previous.competences, fresh.competences)
                merged[existingIndex] = previous.copy(
                    niveau = if (freshFieldReliable("niveau")) fresh.niveau ?: previous.niveau else previous.niveau ?: fresh.niveau,
                    niveauTexte = if (freshFieldReliable("niveau")) {
                        fresh.niveauTexte.takeIf {
                            it.isNotBlank() && !it.contains("non lu", true) && !it.contains("inconnu", true)
                        } ?: previous.niveauTexte
                    } else previous.niveauTexte.ifBlank { fresh.niveauTexte },
                    rarete = chooseTextField("rarete", previous.rarete, fresh.rarete),
                    etoiles = chooseTextField("etoiles", previous.etoiles, fresh.etoiles),
                    roleHero = chooseTextField("rolehero", previous.roleHero, fresh.roleHero),
                    puissanceHero = chooseTextField("puissancehero", previous.puissanceHero, fresh.puissanceHero),
                    imageUrl = fresh.imageUrl ?: previous.imageUrl,
                    avatarUrl = fresh.avatarUrl ?: previous.avatarUrl,
                    titre = fresh.titre ?: previous.titre,
                    typeTroupe = fresh.typeTroupe ?: previous.typeTroupe,
                    categorie = fresh.categorie ?: previous.categorie,
                    saison = fresh.saison ?: previous.saison,
                    puissanceMax5Etoiles = fresh.puissanceMax5Etoiles ?: previous.puissanceMax5Etoiles,
                    resumeBio = fresh.resumeBio ?: previous.resumeBio,
                    idealPour = fresh.idealPour ?: previous.idealPour,
                    wikiUrl = fresh.wikiUrl ?: previous.wikiUrl,
                    champsIncertains = unresolvedFields,
                    competences = skills,
                    incertain = unresolvedFields.isNotEmpty(),
                    raisonIncertitude = if (unresolvedFields.isNotEmpty()) {
                        fresh.raisonIncertitude ?: previous.raisonIncertitude
                    } else null
                )
            }
        }
        return merged
    }


    fun mergeRobotRecords(existing: List<RobotRecord>, incoming: List<RobotRecord>): List<RobotRecord> =
        mergeRobotProfileRecords(existing, incoming)

    fun mergeNewAnalysis(result: ScreenshotAnalysis) {
        // Stable queue IDs make retries idempotent across process restarts.
        analyses = prependOrReplaceById(analyses, result, ScreenshotAnalysis::id, 50)
        result.puissance?.let {
            currentPower = preferPowerMetric(currentPower, it)
        }
        heroes = mergeHeroRecords(heroes, result.heros)
        resources = com.landsofjail.assistant.model.mergeResourceRecords(resources, result.ressources)
        robots = mergeRobotRecords(robots, result.robots)
    }

    /**
     * Les images choisies dans la galerie sont traitées uniquement sur l'appareil.
     * Une image n'est conservée dans filesDir/import_review que si le décodage/OCR
     * échoue ou si aucune donnée exploitable n'a pu être extraite.
     */
    fun keepImportedImageForReview(uri: Uri): String? = runCatching {
        val reviewDir = File(context.filesDir, "import_review").apply { mkdirs() }
        val reviewFile = File(reviewDir, "capture-${UUID.randomUUID()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(reviewFile).use { output -> input.copyTo(output) }
        } ?: throw IllegalStateException("Impossible de lire le fichier source")
        Uri.fromFile(reviewFile).toString()
    }.getOrNull()

    suspend fun analyzeSingleUriInternal(uri: Uri, onProgress: (Int) -> Unit): ScreenshotAnalysis {
        onProgress(5)
        val timestamp = Instant.now().toString()

        // Deux lectures complémentaires : OCR local ML Kit et vision Gemini en ligne.
        // L'analyse distante est tentée même si le décodage local échoue.
        // Le décodage d'une image volumineuse ne doit jamais bloquer le fil UI.
        val localImage = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull()
        }

        // ML Kit travaille de façon asynchrone ; isoler son orchestration du fil UI
        // évite aussi que les traitements de préparation ne perturbent Compose.
        val ocrResult = if (localImage != null) {
            try {
                onProgress(20)
                withContext(Dispatchers.Default) {
                    LandsOfJailOcrParser.recognizeBitmapDetailed(localImage, context)
                }
            } catch (_: Throwable) {
                null
            } finally {
                localImage.recycle()
            }
        } else null
        val ocrRaw = ocrResult?.text.orEmpty()

        val localExtraction = withContext(Dispatchers.Default) {
            LandsOfJailOcrParser.parseLocalOcrText(
                ocrRaw,
                ocrResult?.boxes.orEmpty(),
                ocrResult?.imageWidth ?: 0,
                ocrResult?.imageHeight ?: 0,
                homePowerBadgeBackgroundConfirmed = ocrResult?.homePowerBadgeBackgroundConfirmed ?: false
            )
        }
        onProgress(45)

        val remoteResult = runCatching {
            repository.analyzeSharedScreenshot(
                context = context,
                imageUri = uri,
                playerRole = playerRole,
                note = buildString {
                    append("Analyse d'une capture partagée depuis le jeu. ")
                    append("OCR local complémentaire : ")
                    append(ocrRaw.take(1200).ifBlank { "indisponible" })
                    append(". Vérifie visuellement les données et distingue les faits lisibles des incertitudes.")
                }
            ).getOrThrow()
        }.getOrNull()

        onProgress(85)
        if (remoteResult != null) {
            // La vision en ligne est prioritaire pour les valeurs lues sur l'image.
            // L'OCR local complète les éléments que le modèle distant aurait manqués.
            val combined = remoteResult.copy(
                id = UUID.randomUUID().toString(),
                analyzedAtIso = timestamp,
                imageUriString = "",
                puissance = preferPowerMetric(remoteResult.puissance, localExtraction.power),
                ressources = mergeResourceRecords(localExtraction.resources, remoteResult.ressources),
                heros = mergeHeroRecords(localExtraction.heroes, remoteResult.heros),
                robots = mergeRobotRecords(localExtraction.robots, remoteResult.robots),
                equipements = (remoteResult.equipements + localExtraction.equipment).distinctBy {
                    (it.piece + it.niveau).lowercase()
                },
                resourceStatsRows = localExtraction.resourceStatsRows,
                buildingLevels = localExtraction.buildingLevels,
                champsIncertains = (remoteResult.champsIncertains + localExtraction.uncertainItems)
                    .distinctBy { normalizedKey(it.champ) + normalizedKey(it.valeurObservee) }
            )
            onProgress(100)
            return combined
        }

        // Si Internet ou Gemini est indisponible, ne pas perdre le résultat local.
        val hasLocalData = localExtraction.power != null ||
            localExtraction.heroes.isNotEmpty() ||
            localExtraction.resources.isNotEmpty() ||
            localExtraction.robots.isNotEmpty() ||
            localExtraction.equipment.isNotEmpty() ||
            localExtraction.buildingLevels.isNotEmpty() ||
            localExtraction.detectedCategory == "robots" ||
            localExtraction.detectedCategory == "ressources" ||
            localExtraction.detectedCategory == "equipements"

        if (hasLocalData) {
            onProgress(100)
            return ScreenshotAnalysis(
                id = UUID.randomUUID().toString(),
                analyzedAtIso = timestamp,
                imageUriString = "",
                typeCapture = localExtraction.detectedCategory,
                resumeCapture = "Analyse locale de secours (serveur en ligne indisponible) · " +
                    buildList {
                        localExtraction.power?.let { add("Puissance : ${it.puissanceTotaleTexte}") }
                        if (localExtraction.heroes.isNotEmpty()) add("${localExtraction.heroes.size} héros")
                        if (localExtraction.resources.isNotEmpty()) add("${localExtraction.resources.size} ressource(s)")
                        if (localExtraction.robots.isNotEmpty()) add("${localExtraction.robots.size} robot(s)")
                        if (localExtraction.equipment.isNotEmpty()) add("${localExtraction.equipment.size} pièce(s) d'équipement")
                    }.joinToString(" · "),
                puissance = localExtraction.power,
                ressources = localExtraction.resources,
                heros = localExtraction.heroes,
                robots = localExtraction.robots,
                equipements = localExtraction.equipment,
                resourceStatsRows = localExtraction.resourceStatsRows,
                buildingLevels = localExtraction.buildingLevels,
                champsIncertains = localExtraction.uncertainItems + UncertainItem(
                    "Analyse en ligne",
                    "Indisponible",
                    "La capture a été lue localement, mais l'analyse visuelle en ligne n'a pas répondu. Certaines données peuvent manquer."
                )
            )
        }

        // Aucun résultat exploitable : conserver une copie privée pour permettre une vérification.
        val retainedUri = keepImportedImageForReview(uri).orEmpty()
        val reason = when {
            localImage == null -> "Le décodage local a échoué"
            ocrRaw.isBlank() -> "Aucun texte lisible détecté"
            else -> "Aucune donnée structurée exploitable détectée"
        }
        return ScreenshotAnalysis(
            id = UUID.randomUUID().toString(),
            analyzedAtIso = timestamp,
            imageUriString = retainedUri,
            typeCapture = "lecture_a_verifier",
            resumeCapture = "$reason. L'analyse en ligne n'a pas abouti. " +
                if (retainedUri.isNotBlank()) "Image conservée localement pour vérification." else "La copie locale n'a pas pu être conservée.",
            champsIncertains = localExtraction.uncertainItems + UncertainItem(
                "Analyse de capture",
                "Lecture incomplète",
                "$reason ; le service en ligne est également indisponible."
            )
        ).also { onProgress(100) }
    }

    fun enqueueUrisSequentially(uris: List<Uri>) {
        if (uris.isEmpty()) return
        if (hasCorruptQueueSnapshot) {
            errorMessage = "La file précédente doit être archivée ou restaurée avant d'ajouter de nouvelles captures."
            return
        }
        // Copy immediately while the temporary picker/share grant is still valid.
        // The worker will only ever read durable files owned by this application.
        lifecycleOwner.lifecycleScope.launch {
            // Track every successful copy immediately. If this coroutine is cancelled
            // before the queue snapshot is committed, no unreferenced image is left behind.
            val copiedFiles = mutableListOf<File>()
            var queueSnapshotCommitted = false
            try {
                val added = uris.mapIndexedNotNull { index, sourceUri ->
                    val copied = withContext(Dispatchers.IO) {
                        val queueDir = File(context.filesDir, "queued_captures").apply { mkdirs() }
                        val target = File(queueDir, "capture-${UUID.randomUUID()}.jpg")
                        try {
                            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                                FileOutputStream(target).use { output -> input.copyTo(output) }
                            } ?: throw IllegalStateException("Impossible de lire la capture sélectionnée")
                            if (target.length() <= 0L) throw IllegalStateException("La capture est vide")
                            target
                        } catch (cancelled: CancellationException) {
                            target.delete()
                            throw cancelled
                        } catch (_: Throwable) {
                            target.delete()
                            null
                        }
                    }
                    copied?.let { file ->
                        copiedFiles += file
                        AndroidQueuedUri(
                            id = UUID.randomUUID().toString(),
                            uri = Uri.fromFile(file),
                            label = sourceUri.lastPathSegment ?: "Capture #${index + 1}",
                            progress = 0,
                            status = "waiting"
                        )
                    }
                }
                val failedCopies = uris.size - added.size
                if (added.isNotEmpty()) {
                    // Commit the new file references before exposing them to the worker.
                    // This closes the small process-death window between enqueue and the
                    // Compose persistence effect running.
                    val durableQueue = analysisQueue.filter { it.status != "done" } + added
                    val durableSnapshot = org.json.JSONArray()
                    val queueFiles = durableQueue.map { item -> item to File(item.uri.path.orEmpty()) }
                    if (queueFiles.any { (item, file) ->
                            item.status != "missing" && (!file.isFile || file.length() <= 0L)
                        }) {
                        errorMessage = "Une image de la file n'est plus disponible. Les nouvelles captures n'ont pas été ajoutées."
                        return@launch
                    }
                    queueFiles.forEach { (item, file) ->
                        durableSnapshot.put(org.json.JSONObject()
                            .put("id", item.id)
                            .put("path", file.absolutePath)
                            .put("label", item.label))
                    }
                    if (durableSnapshot.length() != durableQueue.size) {
                        errorMessage = "Le suivi de la file est incomplet. Les nouvelles captures n'ont pas été ajoutées."
                        return@launch
                    }
                    val queueSaved = withContext(Dispatchers.IO) {
                        captureQueuePrefs.edit()
                            .putString("pending", durableSnapshot.toString())
                            .commit()
                    }
                    if (!queueSaved) {
                        // Never expose files to the worker until their complete queue
                        // snapshot has been durably committed. The finally block removes
                        // only the new copies; the previous queue remains untouched.
                        errorMessage = "Impossible d'enregistrer durablement la file. Les nouvelles captures n'ont pas été ajoutées."
                        return@launch
                    }
                    queueSnapshotCommitted = true
                    analysisQueue = analysisQueue + added
                    if (failedCopies > 0) {
                        snackbarHostState.showSnackbar(
                            "$failedCopies capture(s) n'ont pas pu être copiées et ajoutées à la file."
                        )
                    }
                    if (!isQueueRunning) {
                        isQueueRunning = true
                        queueWorkerGeneration++
                    }
                } else {
                    errorMessage = "Impossible de copier les captures sélectionnées. Vérifie leur accès puis réessaie."
                }
            } finally {
                if (!queueSnapshotCommitted) {
                    withContext(NonCancellable + Dispatchers.IO) {
                        copiedFiles.forEach { file -> runCatching { file.delete() } }
                    }
                }
            }
        }
    }

    DisposableEffect(queueWorkerGeneration, lifecycleOwner) {
        // Le traitement de la file appartient au cycle de vie de l'activité,
        // pas à la composition : un changement d'écran ne doit pas annuler l'analyse.
        lifecycleOwner.lifecycleScope.launch {
        if (!isQueueRunning && analysisQueue.none { it.status == "waiting" }) return@launch
        if (!isQueueRunning) isQueueRunning = true
        isAnalyzing = true
        errorMessage = null
        try {
            while (true) {
                val nextItem = analysisQueue.firstOrNull { it.status == "waiting" } ?: break
                analysisQueue = analysisQueue.map {
                    if (it.id == nextItem.id) it.copy(status = "analyzing", progress = 15) else it
                }
                val result = try {
                    Result.success(
                        analyzeSingleUriInternal(nextItem.uri) { pct ->
                            analysisQueue = analysisQueue.map {
                                if (it.id == nextItem.id) it.copy(progress = pct) else it
                            }
                        }
                    )
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Throwable) {
                    Result.failure(error)
                }
                result.onSuccess { analysis ->
                    // The queue item's UUID becomes the history UUID. If Android
                    // kills the process after saving the result but before the
                    // queue file is removed, replay is idempotent on next launch.
                    val committedAnalysis = analysis.copy(id = nextItem.id)
                    mergeNewAnalysis(committedAnalysis)
                    // The capture file is the recovery source until the analysis
                    // and its derived player data have been synchronously persisted.
                    val analysesSnapshot = accountJson.encodeToString(analyses.take(50))
                    val heroesSnapshot = accountJson.encodeToString(heroes)
                    val resourcesSnapshot = accountJson.encodeToString(resources)
                    val powerSnapshot = accountJson.encodeToString(currentPower)
                    // Persist the complete active profile too: OCR can update robots,
                    // which are stored inside LocalGameProfileSnapshot rather than the
                    // four legacy standalone preference keys below.
                    val profileSnapshotReady = accountDataLoaded && activeProfileId.isNotBlank()
                    if (profileSnapshotReady) saveActiveProfile()
                    val profilesSnapshot = if (profileSnapshotReady) {
                        accountJson.encodeToString(localProfiles)
                    } else null
                    val analysisDurable = profileSnapshotReady && runCatching {
                        withContext(Dispatchers.IO) {
                            accountPrefs.edit()
                                .putString("analyses", analysesSnapshot)
                                .putString("heroes", heroesSnapshot)
                                .putString("resources", resourcesSnapshot)
                                .putString("current_power", powerSnapshot)
                                .putString("local_game_profiles_v1", profilesSnapshot)
                                .putString("active_game_profile_v1", activeProfileId)
                                .commit()
                        }
                    }.getOrDefault(false)
                    val completedQueue = analysisQueue.map {
                        if (it.id == nextItem.id) {
                            it.copy(status = "done", progress = 100, summary = committedAnalysis.resumeCapture)
                        } else it
                    }
                    // Commit the updated queue snapshot before deleting the source image.
                    // If this write fails, the image and stable ID remain available for replay.
                    val queueSnapshotDurable = if (analysisDurable) runCatching {
                        withContext(Dispatchers.IO) {
                            val pending = org.json.JSONArray()
                            val queueDir = File(context.filesDir, "queued_captures").canonicalFile
                            completedQueue.filter { it.status != "done" }.forEach { item ->
                                val file = runCatching { File(item.uri.path.orEmpty()).canonicalFile }.getOrNull()
                                if (file != null && file.parentFile == queueDir) {
                                    pending.put(org.json.JSONObject()
                                        .put("id", item.id)
                                        .put("path", file.absolutePath)
                                        .put("label", item.label))
                                }
                            }
                            captureQueuePrefs.edit().putString("pending", pending.toString()).commit()
                        }
                    }.getOrDefault(false) else false
                    if (analysisDurable && queueSnapshotDurable) {
                        deleteQueuedImage(nextItem.uri)
                        analysisQueue = completedQueue
                    } else {
                        // Keep the image and stable queue ID if either durable write fails.
                        val failureSummary = if (!analysisDurable) {
                            "Résultat non sauvegardé : capture conservée pour réessayer."
                        } else {
                            "File non sauvegardée : capture conservée pour réessayer."
                        }
                        analysisQueue = analysisQueue.map {
                            if (it.id == nextItem.id) {
                                it.copy(status = "error", progress = 0, summary = failureSummary)
                            } else it
                        }
                    }
                }.onFailure { err ->
                    analysisQueue = analysisQueue.map {
                        if (it.id == nextItem.id) {
                            it.copy(status = "error", progress = 0, summary = if (currentLang == AppLanguage.FR) "Analyse impossible." else err.message ?: "Erreur")
                        } else it
                    }
                }
            }
            val doneCount = analysisQueue.count { it.status == "done" }
            if (doneCount > 0) {
                currentTab = AssistantTab.TABLEAU
                snackbarHostState.showSnackbar(localizedUiText(currentLang, "File terminée (100 %) : $doneCount capture(s) analysée(s)", "Queue complete (100%): $doneCount capture(s) analyzed", "Warteschlange abgeschlossen (100 %): $doneCount Aufnahme(n) analysiert", "Kuyruk tamamlandı (%100): $doneCount ekran görüntüsü analiz edildi", "Очередь завершена (100 %): проанализировано снимков: $doneCount", "队列已完成（100%）：已分析 $doneCount 张截图", "Coda completata (100%): analisi di $doneCount schermate"))
            }
        } finally {
            isQueueRunning = false
            isAnalyzing = false
            // A capture can be enqueued after the worker's last empty-queue
            // check (for example while the completion snackbar is visible).
            // Re-arm with a new key so the next worker cannot be lost to
            // Compose state-update coalescing.
            if (analysisQueue.any { it.status == "waiting" }) {
                isQueueRunning = true
                queueWorkerGeneration++
            }
        }
        }
        onDispose {
            // Le lifecycleScope poursuit le traitement tant que l'activité existe.
            // Android annule le job à la destruction de l'activité.
        }
    }

    DisposableEffect(capturedScreenPayload, lifecycleOwner) {
        val payload = capturedScreenPayload
        if (payload != null) {
            // L'analyse appartient au cycle de vie de l'activité, pas à la composition Compose.
            lifecycleOwner.lifecycleScope.launch {
            // Ne supprimer la capture persistée qu'après l'enregistrement du résultat.
            // Une annulation liée à la composition doit laisser la capture récupérable.
            var analysisCommitted = false
            isAnalyzing = true
            singleAnalysisPercent = 20
            errorMessage = null
            try {
                val ocrResult = runCatching {
                    withContext(Dispatchers.Default) {
                        LandsOfJailOcrParser.recognizeBitmapDetailed(payload.bitmap, context)
                    }
                }.getOrNull()
                val ocrRaw = ocrResult?.text.orEmpty()
                singleAnalysisPercent = 50
                val localExtraction = withContext(Dispatchers.Default) {
                    LandsOfJailOcrParser.parseLocalOcrText(
                        ocrRaw,
                        ocrResult?.boxes.orEmpty(),
                        ocrResult?.imageWidth ?: 0,
                        ocrResult?.imageHeight ?: 0,
                        homePowerBadgeBackgroundConfirmed = ocrResult?.homePowerBadgeBackgroundConfirmed ?: false
                    )
                }
                val localImageUri = payload.imageFileUri

                val result = runCatching {
                    repository.analyzeBase64Screenshot(
                        imageBase64 = payload.base64Jpeg,
                        mimeType = "image/jpeg",
                        imageLabel = localImageUri.ifBlank { "capture-ecran-autorisee.jpg" },
                        playerRole = playerRole,
                        note = "OCR local : ${ocrRaw.take(400)}",
                        language = currentLang
                    ).let { remote ->
                        remote.copy(
                            puissance = preferPowerMetric(remote.puissance, localExtraction.power),
                            ressources = mergeResourceRecords(remote.ressources, localExtraction.resources),
                            heros = mergeHeroRecords(remote.heros, localExtraction.heroes),
                            robots = mergeRobotRecords(remote.robots, localExtraction.robots),
                            equipements = (remote.equipements + localExtraction.equipment).distinctBy {
                                (it.piece + it.niveau).lowercase()
                            },
                            resourceStatsRows = localExtraction.resourceStatsRows,
                            buildingLevels = localExtraction.buildingLevels,
                            champsIncertains = (remote.champsIncertains + localExtraction.uncertainItems)
                                .distinctBy { normalizedKey(it.champ) + normalizedKey(it.valeurObservee) }
                        )
                    }
                }.getOrElse {
                    val foundParts = buildList {
                        localExtraction.power?.let { add("Puissance : ${it.puissanceTotaleTexte}") }
                        if (localExtraction.heroes.isNotEmpty()) {
                            add("${localExtraction.heroes.size} héros (${localExtraction.heroes.take(3).joinToString { it.nom }})")
                        }
                        if (localExtraction.resources.isNotEmpty()) {
                            add("${localExtraction.resources.size} ressource(s)")
                        }
                        if (localExtraction.robots.isNotEmpty()) {
                            add("${localExtraction.robots.size} robot(s)")
                        }
                        if (localExtraction.equipment.isNotEmpty()) {
                            add("${localExtraction.equipment.size} pièce(s) d'équipement")
                        }
                    }
                    val summaryLine = if (foundParts.isNotEmpty()) {
                        "${foundParts.joinToString(" · ")} — ${localExtraction.ocrSnippet}"
                    } else {
                        "Capture enregistrée · OCR : ${localExtraction.ocrSnippet}"
                    }
                    ScreenshotAnalysis(
                        id = UUID.randomUUID().toString(),
                        analyzedAtIso = Instant.now().toString(),
                        imageUriString = localImageUri,
                        typeCapture = localExtraction.detectedCategory,
                        resumeCapture = summaryLine,
                        puissance = localExtraction.power,
                        ressources = localExtraction.resources,
                        heros = localExtraction.heroes,
                        robots = localExtraction.robots,
                        equipements = localExtraction.equipment,
                        resourceStatsRows = localExtraction.resourceStatsRows,
                        buildingLevels = localExtraction.buildingLevels,
                        champsIncertains = localExtraction.uncertainItems
                    )
                }

                singleAnalysisPercent = 100
                mergeNewAnalysis(result)
                analysisCommitted = true
                AdviceMode.entries.firstOrNull { it.apiId == result.typeCapture }?.let {
                    selectedAdviceMode = it
                }

                val autoModeStillActive = GameForegroundMonitorService.isAutoCapturing.value
                if (!autoModeStillActive) {
                    currentTab = AssistantTab.TABLEAU
                    snackbarHostState.showSnackbar(
                        localizedUiText(currentLang, "Capture analysée 100 % (${result.heros.size} héros, ${result.robots.size} robot(s), ${result.ressources.size} ressource(s))", "Capture analyzed 100% (${result.heros.size} heroes, ${result.robots.size} robot(s), ${result.ressources.size} resource(s))", "Aufnahme zu 100 % analysiert (${result.heros.size} Helden, ${result.robots.size} Roboter, ${result.ressources.size} Ressourcen)", "Ekran görüntüsü %100 analiz edildi (${result.heros.size} kahraman, ${result.robots.size} robot, ${result.ressources.size} kaynak)", "Снимок проанализирован на 100 % (${result.heros.size} героев, ${result.robots.size} роботов, ${result.ressources.size} ресурсов)", "截图已完成 100% 分析（${result.heros.size} 位英雄、${result.robots.size} 个机器人、${result.ressources.size} 项资源）", "Schermata analizzata al 100% (${result.heros.size} eroi, ${result.robots.size} robot, ${result.ressources.size} risorse)")
                    )
                }

                isFetchingAdvice = true
                repository.fetchTacticalAdvice(
                    mode = selectedAdviceMode,
                    language = currentLang,
                    playerRole = playerRole,
                    heroes = heroes,
                    powerText = currentPower?.puissanceTotaleTexte,
                    robots = robots
                ).onSuccess { adviceResult = it }
                isFetchingAdvice = false
            } catch (e: CancellationException) {
                // La capture reste dans le stockage local : elle sera restaurée à la reprise.
                throw e
            } catch (e: Throwable) {
                errorMessage = if (currentLang == AppLanguage.FR) "Erreur pendant l'analyse OCR. Vérifie la capture et réessaie." else e.message ?: localizedUiText(currentLang, "Erreur pendant l'analyse OCR.", "Error during OCR analysis.", "Fehler bei der OCR-Analyse.", "OCR analizi sırasında hata oluştu.", "Ошибка при распознавании текста.", "OCR 分析时出错。", "Errore durante l'analisi OCR.")
            } finally {
                if (analysisCommitted) onConsumeCapturedScreen()
                isAnalyzing = false
                singleAnalysisPercent = 0
            }
            }
        }
        onDispose {
            // Ne pas annuler l'analyse lorsque l'interface se recompose ou passe en arrière-plan.
        }
    }

    LaunchedEffect(sharedScreenshotUri) {
        if (sharedScreenshotUri != null) {
            enqueueUrisSequentially(listOf(sharedScreenshotUri))
            onConsumeSharedUri()
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) enqueueUrisSequentially(uris)
    }

    // Palette saisonnière calculée depuis le calendrier local du téléphone.
    val seasonMonth = Calendar.getInstance().get(Calendar.MONTH) + 1
    val seasonPalette = when (seasonMonth) {
        12, 1, 2 -> listOf(
            Color(0xFF79C9F2), Color(0xFFC7E8F7), Color(0xFF07111C),
            Color(0xFF101E2B), Color(0xFF172B3B), Color(0xFFEAF6FC),
            Color(0xFFAFC7D8), Color(0xFF29465B), Color(0xFF0B1A29)
        )
        3, 4, 5 -> listOf(
            Color(0xFF73C58A), Color(0xFFB7E3A1), Color(0xFF09150F),
            Color(0xFF122219), Color(0xFF1B3023), Color(0xFFF0F8EC),
            Color(0xFFB4C9B2), Color(0xFF304B38), Color(0xFF102018)
        )
        6, 7, 8 -> listOf(
            Color(0xFFF2B94B), Color(0xFFFFD77A), Color(0xFF171006),
            Color(0xFF241A0D), Color(0xFF352611), Color(0xFFFFF6E5),
            Color(0xFFD8C39C), Color(0xFF594321), Color(0xFF201608)
        )
        else -> listOf(
            Color(0xFFD9824B), Color(0xFFE9AD70), Color(0xFF170E0B),
            Color(0xFF241712), Color(0xFF35221A), Color(0xFFFFF1E8),
            Color(0xFFD0B4A5), Color(0xFF56382B), Color(0xFF20130F)
        )
    }
    val seasonName = when (seasonMonth) {
        12, 1, 2 -> when (currentLang) {
            AppLanguage.FR -> "HIVER"
            AppLanguage.EN -> "WINTER"
            AppLanguage.DE -> "WINTER"
            AppLanguage.TR -> "KIŞ"
            AppLanguage.RU -> "ЗИМА"
            AppLanguage.ZH -> "冬季"
            AppLanguage.IT -> "INVERNO"
            AppLanguage.JA -> "冬"
            AppLanguage.KO -> "겨울"
        }
        3, 4, 5 -> when (currentLang) {
            AppLanguage.FR -> "PRINTEMPS"
            AppLanguage.EN -> "SPRING"
            AppLanguage.DE -> "FRÜHLING"
            AppLanguage.TR -> "İLKBAHAR"
            AppLanguage.RU -> "ВЕСНА"
            AppLanguage.ZH -> "春季"
            AppLanguage.IT -> "PRIMAVERA"
            AppLanguage.JA -> "春"
            AppLanguage.KO -> "봄"
        }
        6, 7, 8 -> when (currentLang) {
            AppLanguage.FR -> "ÉTÉ"
            AppLanguage.EN -> "SUMMER"
            AppLanguage.DE -> "SOMMER"
            AppLanguage.TR -> "YAZ"
            AppLanguage.RU -> "ЛЕТО"
            AppLanguage.ZH -> "夏季"
            AppLanguage.IT -> "ESTATE"
            AppLanguage.JA -> "夏"
            AppLanguage.KO -> "여름"
        }
        else -> when (currentLang) {
            AppLanguage.FR -> "AUTOMNE"
            AppLanguage.EN -> "AUTUMN"
            AppLanguage.DE -> "HERBST"
            AppLanguage.TR -> "SONBAHAR"
            AppLanguage.RU -> "ОСЕНЬ"
            AppLanguage.ZH -> "秋季"
            AppLanguage.IT -> "AUTUNNO"
            AppLanguage.JA -> "秋"
            AppLanguage.KO -> "가을"
        }
    }
    val seasonLabel = when (seasonMonth) {
        12, 1, 2 -> "❄ $seasonName"
        3, 4, 5 -> "🌿 $seasonName"
        6, 7, 8 -> "☀ $seasonName"
        else -> "🍂 $seasonName"
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = seasonPalette[0],
            onPrimary = Color(0xFF030405),
            secondary = seasonPalette[1],
            background = seasonPalette[2],
            surface = seasonPalette[3],
            surfaceVariant = seasonPalette[4],
            onBackground = seasonPalette[5],
            onSurface = seasonPalette[5],
            onSurfaceVariant = seasonPalette[6],
            outline = seasonPalette[7]
        ),
        shapes = Shapes(
            small = RoundedCornerShape(4.dp),
            medium = RoundedCornerShape(4.dp),
            large = RoundedCornerShape(4.dp)
        )
    ) {
        CompositionLocalProvider(LocalAssistantLanguage provides currentLang) {
        if (showProfileDialog) {
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            title = { Text(localizedUiText(currentLang, "Profils de jeu", "Game profiles", "Spielprofile", "Oyun profilleri", "Игровые профили", "游戏档案", "Profili di gioco")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(localizedUiText(currentLang, "Chaque profil conserve séparément ses héros, robots, ressources, puissance, événements, minuteries et historique. Renomme-les selon le personnage ou le compte pour les retrouver facilement.", "Each profile keeps its heroes, robots, resources, power, events, timers and history separate. Rename profiles by character or account to find them easily.", "Jedes Profil speichert Helden, Roboter, Ressourcen, Stärke, Ereignisse, Timer und Verlauf getrennt. Benenne Profile nach Charakter oder Konto, damit du sie leichter findest.", "Her profil kahramanları, robotları, kaynakları, gücü, etkinlikleri, zamanlayıcıları ve geçmişi ayrı tutar. Kolay bulmak için profilleri karaktere veya hesaba göre yeniden adlandır.", "В каждом профиле отдельно хранятся герои, роботы, ресурсы, сила, события, таймеры и история. Переименуйте профиль по персонажу или аккаунту, чтобы его было легче найти.", "每个档案分别保存英雄、机器人、资源、战力、活动、计时器和历史记录。可按角色或账号重命名，方便查找。", "Ogni profilo conserva separatamente eroi, robot, risorse, potenza, eventi, timer e cronologia. Rinomina i profili per personaggio o account per trovarli facilmente."))
                    localProfiles.forEach { profile ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                profile.name,
                                fontWeight = if (profile.id == activeProfileId) FontWeight.Bold else FontWeight.Normal
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(enabled = !isAnalyzing && !isAutoCapturing, onClick = {
                                    if (profile.id != activeProfileId) {
                                        saveActiveProfile()
                                        runCatching {
                                            val snapshot = accountJson.decodeFromString<LocalGameProfileSnapshot>(profile.stateJson)
                                            allianceWorkspace = snapshot.allianceWorkspace
                                            analyses = snapshot.analyses
                                            heroes = snapshot.heroes
                                            resources = snapshot.resources
                                             robots = snapshot.robots
                                             eventRecords = snapshot.eventRecords
                                            currentPower = snapshot.currentPower
                                            selectedAdviceMode = runCatching { AdviceMode.valueOf(snapshot.adviceMode) }.getOrDefault(AdviceMode.TRIAL_CAGE)
                                            adviceResult = snapshot.adviceResult
                                            playerRole = runCatching { PlayerRole.valueOf(snapshot.playerRole) }.getOrDefault(PlayerRole.POLYVALENT_F2P)
                                            restoreRoutineState(profile.id, snapshot.routineState, clearWhenEmpty = snapshot.schemaVersion != null && snapshot.schemaVersion >= 2)
                                            routineRevision += 1
                                            activeProfileId = profile.id
                                            accountPrefs.edit().putString("active_game_profile_v1", profile.id).commit()
                                        }.onFailure { errorMessage = localizedUiText(currentLang, "Impossible d'ouvrir ce profil. Vérifie que ses données sont valides.", "Could not open this profile: ${it.message}", "Dieses Profil konnte nicht geöffnet werden: ${it.message}", "Bu profil açılamadı: ${it.message}", "Не удалось открыть этот профиль: ${it.message}", "无法打开此档案：${it.message}", "Impossibile aprire questo profilo: ${it.message}") }
                                    }
                                    showProfileDialog = false
                                }) { Text(if (profile.id == activeProfileId) localizedUiText(currentLang, "Actif", "Active", "Aktiv", "Etkin", "Активен", "当前", "Attivo") else localizedUiText(currentLang, "Ouvrir", "Open", "Öffnen", "Aç", "Открыть", "打开", "Apri")) }
                                TextButton(enabled = !isAnalyzing && !isAutoCapturing, onClick = {
                                    editingProfileId = profile.id
                                    profileNameInput = profile.name
                                }) { Text(localizedUiText(currentLang, "Renommer", "Rename", "Umbenennen", "Yeniden adlandır", "Переименовать", "重命名", "Rinomina")) }
                                TextButton(
                                    enabled = localProfiles.size > 1 && !isAnalyzing && !isAutoCapturing,
                                    onClick = { deletingProfileId = profile.id }
                                ) { Text(localizedUiText(currentLang, "Supprimer", "Delete", "Löschen", "Sil", "Удалить", "删除", "Elimina")) }
                            }
                        }
                    }
                    TextButton(
                        enabled = !isAnalyzing && !isAutoCapturing,
                        onClick = {
                            saveActiveProfile()
                            val id = UUID.randomUUID().toString()
                            val number = generateSequence(1) { it + 1 }.first { candidate ->
                                localProfiles.none { profile -> profile.name.equals("Profil $candidate", ignoreCase = true) }
                            }
                            val fresh = LocalGameAccountProfile(
                                id = id,
                                name = "Profil $number",
                                stateJson = accountJson.encodeToString(LocalGameProfileSnapshot(schemaVersion = 2)),
                                updatedAtIso = Instant.now().toString()
                            )
                            localProfiles = localProfiles + fresh
                            activeProfileId = id
                            allianceWorkspace = AllianceWorkspace()
                            analyses = emptyList()
                            heroes = emptyList()
                            resources = emptyList()
                            robots = emptyList()
                            eventRecords = emptyList()
                            currentPower = null
                            selectedAdviceMode = AdviceMode.TRIAL_CAGE
                            adviceResult = null
                            playerRole = PlayerRole.POLYVALENT_F2P
                            accountPrefs.edit().putString("active_game_profile_v1", id).commit()
                            showProfileDialog = false
                        }
                    ) { Text(localizedAppText(localizedAppText("+ ")) + localizedUiText(currentLang, "Ajouter un profil", "Add a profile", "Profil hinzufügen", "Profil ekle", "Добавить профиль", "添加档案", "Aggiungi un profilo")) }
                    TextButton(
                        enabled = !isProfileSyncing && !isAnalyzing && !isAutoCapturing,
                        onClick = {
                            val startingSession = profileAuth.currentSession()
                            val ownerMarker = accountPrefs.getString("local_game_profiles_owner_v1", null)
                            val ownership = LocalProfileOwnershipPolicy.parse(
                                ownerMarker,
                                hasLocalData = localProfiles.isNotEmpty()
                            )
                            if (startingSession == null) {
                                errorMessage = localizedUiText(currentLang, "Connecte-toi à ton compte dans l’onglet Compte avant la synchronisation.", "Sign in to your account in the Account tab before syncing.", "Melde dich vor der Synchronisierung im Konto-Tab an.", "Eşitlemeden önce Hesap sekmesinden hesabına giriş yap.", "Перед синхронизацией войдите в аккаунт на вкладке «Аккаунт».", "同步前，请先在“账户”选项卡登录。", "Accedi al tuo account nella scheda Account prima di sincronizzare.")
                            } else if (!LocalProfileOwnershipPolicy.canSync(ownership, startingSession.user_id)) {
                                errorMessage = localizedUiText(
                                    currentLang,
                                    "Synchronisation bloquée : ces profils locaux ne sont pas encore associés de façon sûre à ce compte. Tes données restent sur cet appareil.",
                                    "Sync blocked: these local profiles are not safely assigned to this account yet. Your data remains on this device.",
                                    "Synchronisierung blockiert: Diese lokalen Profile sind diesem Konto noch nicht sicher zugeordnet.",
                                    "Eşitleme engellendi: Bu yerel profiller henüz bu hesaba güvenli şekilde bağlanmadı.",
                                    "Синхронизация заблокирована: локальные профили ещё не привязаны к этому аккаунту безопасным способом.",
                                    "同步已阻止：这些本地档案尚未安全关联到此账户。",
                                    "Sincronizzazione bloccata: questi profili locali non sono ancora associati in modo sicuro a questo account."
                                )
                            } else {
                                val startingLocalFingerprint = currentLocalSyncFingerprint()
                                scope.launch {
                                    isProfileSyncing = true
                                    try {
                                        fun ensureSameAccount() {
                                            val currentUserId = profileAuth.currentSession()?.user_id
                                            check(currentUserId == startingSession.user_id &&
                                                LocalProfileOwnershipPolicy.canSync(ownership, currentUserId)) {
                                                "Le compte connecté a changé pendant la synchronisation. Opération interrompue."
                                            }
                                            check(currentLocalSyncFingerprint() == startingLocalFingerprint) {
                                                "Les données locales ont changé pendant la synchronisation. Aucune fusion distante ne sera appliquée ; relance la synchronisation."
                                            }
                                        }
                                        ensureSameAccount()
                                        val localWithRoutine = localProfiles.map { profile ->
                                            val snapshot = if (profile.id == activeProfileId) {
                                                currentProfileSnapshot()
                                            } else {
                                                runCatching {
                                                    accountJson.decodeFromString<LocalGameProfileSnapshot>(profile.stateJson)
                                                }.getOrDefault(LocalGameProfileSnapshot())
                                            }
                                            val routineState = readRoutineState(profile.id)
                                            val profileTime = runCatching { Instant.parse(profile.updatedAtIso) }.getOrNull()
                                            val routineTime = routineState["updated_at"]?.substringAfter("|")
                                                ?.let { runCatching { Instant.parse(it) }.getOrNull() }
                                            profile.copy(
                                                stateJson = accountJson.encodeToString(
                                                    snapshot.copy(routineState = routineState)
                                                ),
                                                updatedAtIso = if (profile.id == activeProfileId) Instant.now().toString()
                                                    else listOfNotNull(profileTime, routineTime).maxOrNull()?.toString()
                                                        ?: profile.updatedAtIso
                                            )
                                        }
                                        // Persist and reread a versioned, account-bound backup before any cloud operation.
                                        // Keep the legacy v1 key untouched for backward recovery.
                                        val backupEnvelope = LocalProfileBackup.create(
                                            profiles = localWithRoutine,
                                            targetUserId = startingSession.user_id,
                                            createdAtIso = Instant.now().toString(),
                                            json = accountJson
                                        )
                                        val backupJson = accountJson.encodeToString(backupEnvelope)
                                        check(
                                            accountPrefs.edit()
                                                .putString("local_game_profiles_backup_v2", backupJson)
                                                .commit()
                                        ) { "Impossible d'enregistrer la sauvegarde locale vérifiable." }
                                        val persistedBackup = accountPrefs.getString("local_game_profiles_backup_v2", null)
                                            ?: error("La sauvegarde locale n'a pas pu être relue.")
                                        val verifiedBackup = LocalProfileBackup.verify(
                                            accountJson.decodeFromString<LocalProfileBackupEnvelope>(persistedBackup),
                                            startingSession.user_id,
                                            accountJson
                                        )
                                        check(verifiedBackup == localWithRoutine) {
                                            "La sauvegarde locale relue ne correspond pas aux profils à synchroniser."
                                        }
                                        ensureSameAccount()
                                        val remote = profileAuth.fetchGameAccountProfiles().getOrThrow()
                                        ensureSameAccount()
                                        val remoteById = remote.associateBy { it.profileId }
                                        val merged = localWithRoutine.toMutableList()
                                        remote.forEach { cloud ->
                                            val index = merged.indexOfFirst { it.id == cloud.profileId }
                                            if (index < 0) {
                                                merged.add(
                                                    LocalGameAccountProfile(
                                                        id = cloud.profileId,
                                                        name = cloud.profileName.ifBlank { "Profil synchronisé" },
                                                        stateJson = cloud.stateJson,
                                                        updatedAtIso = cloud.updatedAt
                                                    )
                                                )
                                            } else {
                                                val local = merged[index]
                                                val localTime = runCatching { Instant.parse(local.updatedAtIso) }.getOrNull()
                                                val cloudTime = runCatching { Instant.parse(cloud.updatedAt) }.getOrNull()
                                                if (cloudTime != null && (localTime == null || cloudTime.isAfter(localTime))) {
                                                    merged[index] = local.copy(
                                                        name = cloud.profileName.ifBlank { local.name },
                                                        stateJson = cloud.stateJson,
                                                        updatedAtIso = cloud.updatedAt
                                                    )
                                                }
                                            }
                                        }
                                        merged.forEach { local ->
                                            ensureSameAccount()
                                            val cloud = remoteById[local.id]
                                            val localTime = runCatching { Instant.parse(local.updatedAtIso) }.getOrNull()
                                            val cloudTime = cloud?.let { runCatching { Instant.parse(it.updatedAt) }.getOrNull() }
                                            if (cloud == null || (localTime != null && (cloudTime == null || !cloudTime.isAfter(localTime)))) {
                                                ensureSameAccount()
                                                profileAuth.syncGameAccountProfile(local.id, local.name, local.stateJson).getOrThrow()
                                                ensureSameAccount()
                                            }
                                        }
                                        ensureSameAccount()
                                        localProfiles = merged
                                        accountPrefs.edit()
                                            .putString("local_game_profiles_v1", accountJson.encodeToString(merged))
                                            .commit()
                                        merged.firstOrNull { it.id == activeProfileId }?.let { active ->
                                            val snapshot = accountJson.decodeFromString<LocalGameProfileSnapshot>(active.stateJson)
                                            allianceWorkspace = snapshot.allianceWorkspace
                                            analyses = snapshot.analyses
                                            heroes = snapshot.heroes
                                            resources = snapshot.resources
                                             robots = snapshot.robots
                                             eventRecords = snapshot.eventRecords
                                            currentPower = snapshot.currentPower
                                            selectedAdviceMode = runCatching { AdviceMode.valueOf(snapshot.adviceMode) }.getOrDefault(AdviceMode.TRIAL_CAGE)
                                            adviceResult = snapshot.adviceResult
                                            playerRole = runCatching { PlayerRole.valueOf(snapshot.playerRole) }.getOrDefault(PlayerRole.POLYVALENT_F2P)
                                            restoreRoutineState(active.id, snapshot.routineState, clearWhenEmpty = snapshot.schemaVersion != null && snapshot.schemaVersion >= 2)
                                            routineRevision += 1
                                        }
                                        snackbarHostState.showSnackbar(localizedUiText(currentLang, "Synchronisation terminée. Aucune sauvegarde distante n’a été supprimée.", "Sync complete. No remote backup was deleted.", "Synchronisierung abgeschlossen. Kein Remote-Backup wurde gelöscht.", "Senkronizasyon tamamlandı. Hiçbir uzak yedek silinmedi.", "Синхронизация завершена. Ни одна удалённая резервная копия не удалена.", "同步完成。没有删除任何远程备份。", "Sincronizzazione completata. Nessun backup remoto è stato eliminato."))
                                    } catch (error: Exception) {
                                        errorMessage = localizedUiText(currentLang, "Synchronisation interrompue. La copie locale de secours est conservée. Vérifie ta connexion puis réessaie.", "Sync interrupted: ${error.message ?: "unknown error"}. The local backup is preserved.", "Synchronisierung unterbrochen: ${error.message ?: "unbekannter Fehler"}. Die lokale Sicherung bleibt erhalten.", "Eşitleme kesildi: ${error.message ?: "bilinmeyen hata"}. Yerel yedek korundu.", "Синхронизация прервана: ${error.message ?: "неизвестная ошибка"}. Локальная резервная копия сохранена.", "同步中断：${error.message ?: "未知错误"}。本地备份已保留。", "Sincronizzazione interrotta: ${error.message ?: "errore sconosciuto"}. Il backup locale è stato conservato.")
                                    } finally {
                                        isProfileSyncing = false
                                    }
                                }
                            }
                        }
                    ) { Text(if (isProfileSyncing) localizedAppText(localizedAppText("Synchronisation…")) else localizedAppText(localizedAppText("Synchroniser avec le cloud"))) }
                }
            },
            confirmButton = { TextButton(onClick = { showProfileDialog = false }) { Text(localizedUiText(currentLang, "Fermer", "Close", "Schließen", "Kapat", "Закрыть", "关闭", "Chiudi")) } }
        )
    }
    if (editingProfileId != null) {
        AlertDialog(
            onDismissRequest = { editingProfileId = null },
            title = { Text(localizedUiText(currentLang, "Renommer le profil", "Rename profile", "Profil umbenennen", "Profili yeniden adlandır", "Переименовать профиль", "重命名档案", "Rinomina profilo")) },
            text = {
                OutlinedTextField(
                    value = profileNameInput,
                    onValueChange = { profileNameInput = it.take(32) },
                    label = { Text(localizedUiText(currentLang, "Nom du profil", "Profile name", "Profilname", "Profil adı", "Название профиля", "档案名称", "Nome del profilo")) },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = profileNameInput.trim().take(32)
                    if (name.isNotEmpty()) {
                        localProfiles = localProfiles.map { profile ->
                            if (profile.id == editingProfileId) profile.copy(name = name, updatedAtIso = Instant.now().toString()) else profile
                        }
                    }
                    editingProfileId = null
                }, enabled = profileNameInput.trim().isNotEmpty()) { Text(localizedUiText(currentLang, "Enregistrer", "Save", "Speichern", "Kaydet", "Сохранить", "保存", "Salva")) }
            },
            dismissButton = { TextButton(onClick = { editingProfileId = null }) { Text(localizedUiText(currentLang, "Annuler", "Cancel", "Abbrechen", "İptal", "Отмена", "取消", "Annulla")) } }
        )
    }
    if (deletingProfileId != null) {
        val target = localProfiles.firstOrNull { it.id == deletingProfileId }
        AlertDialog(
            onDismissRequest = { deletingProfileId = null },
            title = { Text(localizedUiText(currentLang, "Supprimer ce profil ?", "Delete this profile?", "Dieses Profil löschen?", "Bu profil silinsin mi?", "Удалить этот профиль?", "删除此档案？", "Eliminare questo profilo?")) },
            text = { Text(localizedUiText(currentLang, "Les données locales de « ${target?.name.orEmpty()} » seront supprimées de cet appareil. Cette action ne supprime aucune sauvegarde distante.", "The local data for “${target?.name.orEmpty()}” will be deleted from this device. This does not delete any cloud backup.", "Die lokalen Daten von „${target?.name.orEmpty()}“ werden von diesem Gerät gelöscht. Cloud-Sicherungen bleiben erhalten.", "“${target?.name.orEmpty()}” profilinin yerel verileri bu cihazdan silinecek. Bulut yedekleri silinmez.", "Локальные данные профиля «${target?.name.orEmpty()}» будут удалены с этого устройства. Облачные копии не удаляются.", "“${target?.name.orEmpty()}”的本地数据将从此设备删除。此操作不会删除云端备份。", "I dati locali di “${target?.name.orEmpty()}” verranno eliminati da questo dispositivo. Il backup sul cloud non verrà eliminato.")) },
            confirmButton = {
                TextButton(onClick = {
                    if (target != null && localProfiles.size > 1) {
                        if (target.id == activeProfileId) {
                            val next = localProfiles.first { it.id != target.id }
                            runCatching {
                                val snapshot = accountJson.decodeFromString<LocalGameProfileSnapshot>(next.stateJson)
                                allianceWorkspace = snapshot.allianceWorkspace
                                analyses = snapshot.analyses
                                heroes = snapshot.heroes
                                resources = snapshot.resources
                                             robots = snapshot.robots
                                             eventRecords = snapshot.eventRecords
                                currentPower = snapshot.currentPower
                                selectedAdviceMode = runCatching { AdviceMode.valueOf(snapshot.adviceMode) }.getOrDefault(AdviceMode.TRIAL_CAGE)
                                adviceResult = snapshot.adviceResult
                                playerRole = runCatching { PlayerRole.valueOf(snapshot.playerRole) }.getOrDefault(PlayerRole.POLYVALENT_F2P)
                                restoreRoutineState(next.id, snapshot.routineState, clearWhenEmpty = snapshot.schemaVersion != null && snapshot.schemaVersion >= 2)
                                routineRevision += 1
                                activeProfileId = next.id
                                accountPrefs.edit().putString("active_game_profile_v1", next.id).commit()
                                localProfiles = localProfiles.filterNot { it.id == target.id }
                            }.onFailure { errorMessage = localizedUiText(currentLang, "Suppression impossible. Vérifie le profil et réessaie.", "Could not delete: ${it.message}", "Löschen nicht möglich: ${it.message}", "Silinemedi: ${it.message}", "Не удалось удалить: ${it.message}", "无法删除：${it.message}", "Impossibile eliminare: ${it.message}") }
                        } else {
                            localProfiles = localProfiles.filterNot { it.id == target.id }
                        }
                    }
                    deletingProfileId = null
                }) { Text(localizedUiText(currentLang, "Supprimer", "Delete", "Löschen", "Sil", "Удалить", "删除", "Elimina")) }
            },
            dismissButton = { TextButton(onClick = { deletingProfileId = null }) { Text(localizedAppText(localizedAppText("Annuler"))) } }
        )
    }

    Scaffold(
            containerColor = seasonPalette[2],
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = seasonPalette[8],
                        titleContentColor = seasonPalette[5],
                        actionIconContentColor = seasonPalette[1]
                    ),
                    title = {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                localizedAppText("LANDS OF JAIL"),
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.1.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                localizedAppText("ASSISTANT TACTIQUE") + "  ·  " + seasonLabel,
                                color = seasonPalette[1],
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.sp
                            )
                        }
                    },
                    actions = {
                        Box {
                            TextButton(onClick = { languageMenuExpanded = true }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
                                Text(
                                    when (currentLang) {
                                        AppLanguage.FR -> "FR"
                                        AppLanguage.EN -> "EN"
                                        AppLanguage.DE -> "DE"
                                        AppLanguage.TR -> "TR"
                                        AppLanguage.RU -> "RU"
                                        AppLanguage.ZH -> "中文"
                                        AppLanguage.IT -> "IT"
                                        AppLanguage.JA -> "日本語"
                                        AppLanguage.KO -> "한국어"
                                    },
                                    color = seasonPalette[1],
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Icon(Icons.Outlined.ArrowDropDown, contentDescription = localizedUiText(currentLang, "Choisir la langue", "Choose language", "Sprache wählen", "Dil seç", "Выбрать язык", "选择语言", "Scegli lingua"), tint = seasonPalette[1])
                            }
                            DropdownMenu(expanded = languageMenuExpanded, onDismissRequest = { languageMenuExpanded = false }) {
                                listOf(AppLanguage.FR, AppLanguage.EN, AppLanguage.DE, AppLanguage.TR, AppLanguage.RU, AppLanguage.ZH, AppLanguage.IT, AppLanguage.JA, AppLanguage.KO).forEach { lang ->
                                    val label = when (lang) {
                                        AppLanguage.FR -> "Français"
                                        AppLanguage.EN -> "English"
                                        AppLanguage.JA -> "日本語"
                                        AppLanguage.KO -> "한국어"
                                        AppLanguage.DE -> "Deutsch"
                                        AppLanguage.TR -> "Türkçe"
                                        AppLanguage.RU -> "Русский"
                                        AppLanguage.ZH -> "中文"
                                        AppLanguage.IT -> "Italiano"
                                    }
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        leadingIcon = { if (currentLang == lang) Icon(Icons.Outlined.Check, contentDescription = null) },
                                        onClick = {
                                            languageMenuExpanded = false
                                            currentLang = lang
                                        }
                                    )
                                }
                            }
                        }
                        TextButton(enabled = !isAnalyzing && !isAutoCapturing, onClick = { showProfileDialog = true }) {
                            Text(
                                localProfiles.firstOrNull { it.id == activeProfileId }?.name ?: "Profil",
                                maxLines = 1,
                                fontSize = 11.sp,
                                color = Color(0xFFFFC18A)
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                context.startActivity(
                                    Intent(context, ScreenCaptureConsentActivity::class.java).apply {
                                    }
                                )
                            },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0xFF5B2D1D),
                                contentColor = Color(0xFFFF9A55)
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Icon(Icons.Outlined.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                when (currentLang) {
                                    AppLanguage.FR -> "Analyser"
                                    AppLanguage.TR -> "Tara"
                                    AppLanguage.RU -> "Сканировать"
                                    AppLanguage.ZH -> "扫描"
                                    AppLanguage.DE -> "Scannen"
                                    AppLanguage.EN -> "Scan"
                                    AppLanguage.IT -> "Scansiona"
                                    AppLanguage.JA, AppLanguage.KO -> "Scan"
                                },
                                maxLines = 1,
                                fontSize = 12.sp
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                )
            },
            bottomBar = {
                Surface(
                    color = Color(0xFF0B0D13),
                    tonalElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 4.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AssistantTab.entries.forEach { tab ->
                            val icon = when (tab) {
                                AssistantTab.TABLEAU -> Icons.Outlined.Dashboard
                                AssistantTab.HEROS -> Icons.Outlined.Groups
                                AssistantTab.ROBOTS -> Icons.Outlined.Android
                                AssistantTab.RESSOURCES -> Icons.Outlined.Inventory2
                                AssistantTab.CONSEILS -> Icons.Outlined.MilitaryTech
                                AssistantTab.ALLIANCE -> Icons.Outlined.Groups
                                AssistantTab.HISTORIQUE -> Icons.Outlined.History
                                AssistantTab.AMELIORATIONS -> Icons.Outlined.Lightbulb
                                AssistantTab.CODES -> Icons.Outlined.CardGiftcard
                                AssistantTab.PARAMETRES -> Icons.Outlined.Settings
                            }
                            val selected = currentTab == tab
                            Column(
                                modifier = Modifier
                                    .width(108.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { currentTab = tab }
                                    .padding(horizontal = 3.dp, vertical = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    icon,
                                    contentDescription = tab.titleFor(currentLang),
                                    tint = if (selected) Color(0xFFFF9A55) else Color(0xFF6E7785),
                                    modifier = Modifier.size(21.dp)
                                )
                                Text(
                                    text = tab.titleFor(currentLang),
                                    modifier = Modifier.fillMaxWidth(),
                                    maxLines = 2,
                                    softWrap = true,
                                    overflow = TextOverflow.Clip,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) Color(0xFFFF9A55) else Color(0xFF6E7785)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                if (analysisQueue.isNotEmpty() || hasCorruptQueueSnapshot || hasQueueSnapshotSaveError) {
                    val total = analysisQueue.size
                    val done = analysisQueue.count { it.status == "done" }
                    val waiting = analysisQueue.count { it.status == "waiting" }
                    val failed = analysisQueue.count { it.status == "error" }
                    val missing = analysisQueue.count { it.status == "missing" }
                    val pct = if (total > 0) (analysisQueue.sumOf { if (it.status == "done") 100 else it.progress } / total).coerceIn(0, 100) else 0
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF161E2E)),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    when {
                                        isQueueRunning -> "File : $done/$total ($waiting en attente)"
                                        hasCorruptQueueSnapshot -> "File à récupérer"
                                        hasQueueSnapshotSaveError -> "Sauvegarde de la file à vérifier"
                                        failed > 0 -> "File en pause : $failed erreur(s)"
                                        missing > 0 -> "File à vérifier : $missing capture(s) manquante(s)"
                                        else -> "File terminée : $done/$total"
                                    },
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (pct == 100) Color(0xFF34D399) else Color(0xFFF59E0B)
                                )
                                Text(
                                    localizedAppText("$pct %"),
                                    fontWeight = FontWeight.Bold,
                                    color = if (pct == 100) Color(0xFF34D399) else Color(0xFFF59E0B)
                                )
                            }
                            LinearProgressIndicator(
                                progress = { pct / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (hasQueueSnapshotSaveError) {
                                Text(
                                    localizedAppText("Impossible de sauvegarder automatiquement la file. Les captures restent conservées."),
                                    color = Color(0xFFFCA5A5)
                                )
                            }
                            if (hasCorruptQueueSnapshot) {
                                Text(
                                    localizedAppText("Le fichier de suivi de la file est illisible. Le contenu original est conservé."),
                                    color = Color(0xFFFCA5A5)
                                )
                                TextButton(onClick = {
                                    val raw = captureQueuePrefs.getString("pending", "[]") ?: "[]"
                                    // Never overwrite an earlier recovery archive.
                                    var backupKey = "pending_corrupt_backup"
                                    var backupSuffix = 1
                                    while (captureQueuePrefs.contains(backupKey)) {
                                        backupKey = "pending_corrupt_backup_$backupSuffix"
                                        backupSuffix++
                                    }
                                    val archived = captureQueuePrefs.edit()
                                        .putString(backupKey, raw)
                                        .commit()
                                    val reset = archived && captureQueuePrefs.edit()
                                        .putString("pending", "[]")
                                        .commit()
                                    if (reset) {
                                        analysisQueue = emptyList()
                                        hasCorruptQueueSnapshot = false
                                    } else {
                                        errorMessage = "Impossible d'archiver/réinitialiser la file corrompue. Le contenu original reste conservé."
                                    }
                                }) {
                                    Text(localizedAppText("Archiver le suivi illisible et réinitialiser la file"))
                                }
                            }
                            if (missing > 0) {
                                Text(
                                    localizedAppText("$missing référence(s) de capture sans fichier — elles ne seront pas relancées."),
                                    color = Color(0xFFFCA5A5)
                                )
                                if (!isQueueRunning) {
                                    TextButton(onClick = {
                                        analysisQueue = analysisQueue.filter { it.status != "missing" }
                                    }) {
                                        Text(localizedAppText("Effacer les références cassées"))
                                    }
                                }
                            }
                            if (!isQueueRunning && failed > 0) {
                                Text(
                                    localizedAppText("$failed capture(s) en erreur — fichiers conservés pour réessayer."),
                                    color = Color(0xFFFCA5A5)
                                )
                                TextButton(onClick = {
                                    analysisQueue = analysisQueue.map {
                                        if (it.status == "error") it.copy(status = "waiting", progress = 0, summary = null) else it
                                    }
                                    isQueueRunning = true
                                    queueWorkerGeneration++
                                }) {
                                    Text(localizedAppText("Réessayer les erreurs"))
                                }
                            }
                            if (!isQueueRunning) {
                                TextButton(onClick = {
                                    analysisQueue.filter { it.status == "done" }.forEach { deleteQueuedImage(it.uri) }
                                    analysisQueue = analysisQueue.filter { it.status != "done" }
                                }) {
                                    Text(localizedAppText("Retirer les captures terminées"))
                                }
                            }
                        }
                    }
                } else if (isAnalyzing) {
                    val pct = singleAnalysisPercent.coerceIn(0, 100)
                    LinearProgressIndicator(
                        progress = { pct / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        when (currentLang) {
                            AppLanguage.FR -> "Analyse OCR en cours : $pct %"
                            AppLanguage.TR -> "OCR ekran analizi: %$pct"
                            AppLanguage.RU -> "OCR-анализ: $pct %"
                            AppLanguage.ZH -> "OCR 截图分析进度：$pct%"
                            AppLanguage.DE -> "OCR-Analyse läuft: $pct %"
                            AppLanguage.EN -> "OCR screen analysis: $pct%"
                            AppLanguage.IT -> "Analisi OCR dello schermo: $pct%"
                            AppLanguage.JA, AppLanguage.KO -> "OCR screen analysis: $pct%"
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                errorMessage?.let { msg ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF451A1A)),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                    ) {
                        Text(msg, modifier = Modifier.padding(12.dp), color = Color(0xFFFCA5A5))
                    }
                }

                when (currentTab) {
                    AssistantTab.TABLEAU -> DashboardScreen(
                        currentLang = currentLang,
                        hasUsagePermission = hasUsagePermission,
                        hasOverlayPermission = hasOverlayPermission,
                        alwaysKeepOverlay = alwaysKeepOverlay,
                        onToggleAlwaysKeepOverlay = { alwaysKeepOverlay = it },
                        isMonitoringRunning = isMonitoringRunning,
                        isGameForeground = isGameForeground,
                        isAutoCapturing = isAutoCapturing,
                        isAnalyzing = isAnalyzing,
                        isProfileSyncing = isProfileSyncing,
                        autoCaptureIntervalSeconds = autoCaptureIntervalSeconds,
                        onChangeAutoCaptureInterval = { autoCaptureIntervalSeconds = it },
                        onStartAutoCapture = {
                            context.startActivity(
                                Intent(context, ScreenCaptureConsentActivity::class.java).apply {
                                    putExtra(ScreenCaptureConsentActivity.EXTRA_AUTO_CAPTURE, true)
                                    putExtra(ScreenCaptureConsentActivity.EXTRA_INTERVAL_MILLIS, autoCaptureIntervalSeconds * 1000L)
                                }
                            )
                        },
                        onStopAutoCapture = { GameForegroundMonitorService.stopAutoCapture(context) },
                        packageFilter = packageFilter,
                        onPackageFilterChange = { packageFilter = it },
                        onOpenUsageSettings = { UsageStatsDetector.openUsageAccessSettings(context) },
                        onOpenOverlaySettings = { UsageStatsDetector.openOverlaySettings(context) },
                        onStartMonitoring = {
                            GameForegroundMonitorService.start(
                                context = context,
                                packageFilter = packageFilter,
                                alwaysShowFloating = alwaysKeepOverlay
                            )
                        },
                        onStopMonitoring = {
                            GameForegroundMonitorService.stop(context)
                        },
                        onAnalyzeScreenNow = {
                            context.startActivity(
                                Intent(context, ScreenCaptureConsentActivity::class.java).apply {
                                }
                            )
                        },
                        playerRole = playerRole,
                        onSelectRole = { playerRole = it },
                        currentPower = currentPower,
                        analyses = analyses,
                        eventRecords = eventRecords,
                        heroesCount = heroes.size,
                        resourcesCount = resources.size,
                        heroes = heroes,
                        resources = resources,
                        robots = robots,
                        gameIntel = gameIntel,
                        gameIntelLoading = gameIntelLoading,
                        gameIntelError = gameIntelError,
                        onPickImage = { imagePicker.launch("image/*") },
                        onNavigateToTab = { destination -> currentTab = destination }
                    )
                    AssistantTab.HEROS -> HeroesScreen(
                        language = currentLang,
                        heroes = heroes,
                        onAddHero = { entry ->
                            val newHero = HeroRecord(
                                nom = entry.nom,
                                niveauTexte = "",
                                rarete = entry.rarete,
                                typeTroupe = entry.typeTroupe,
                                saison = entry.saison,
                                champsIncertains = listOf("niveau", "etoiles", "puissanceHero"),
                                incertain = true,
                                raisonIncertitude = "Niveau, étoiles et puissance à renseigner depuis le jeu."
                            )
                            heroes = heroes + newHero
                            newHero
                        },
                        onUpdateHero = { original, updated ->
                            heroes = replaceHeroRecord(heroes, original, updated)
                        }
                    )
                    AssistantTab.ROBOTS -> RobotsScreen(
                        language = currentLang,
                        profileId = activeProfileId,
                        robots = robots,
                        onSaveRobots = { robots = it }
                    )
                    AssistantTab.RESSOURCES -> ResourcesScreen(
                        currentLang, currentPower, resources, activeProfileId,
                        analyses = analyses,
                        robots = robots,
                        eventRecords = eventRecords,
                        onSaveRobots = { robots = it },
                        onSaveEventRecords = { eventRecords = it },
                        migrateLegacyRoutine = localProfiles.firstOrNull()?.id == activeProfileId,
                        routineRevision = routineRevision
                    )
                    AssistantTab.CONSEILS -> AdviceScreen(
                        heroes = heroes,
                        robots = robots,
                        currentLang = currentLang,
                        selectedMode = selectedAdviceMode,
                        onSelectMode = {
                            selectedAdviceMode = it
                            adviceResult = null
                        },
                        playerRole = playerRole,
                        advice = adviceResult,
                        isLoading = isFetchingAdvice,
                        onGenerateAdvice = {
                            scope.launch {
                                isFetchingAdvice = true
                                errorMessage = null
                                repository.fetchTacticalAdvice(
                                    mode = selectedAdviceMode,
                                    language = currentLang,
                                    playerRole = playerRole,
                                    heroes = heroes,
                                    powerText = currentPower?.puissanceTotaleTexte,
                                    robots = robots
                                ).onSuccess { adviceResult = it }
                                    .onFailure { errorMessage = if (currentLang == AppLanguage.FR) "Service de conseils indisponible." else it.message }
                                isFetchingAdvice = false
                            }
                        }
                    )
                    AssistantTab.ALLIANCE -> AllianceScreen(
                        language = currentLang,
                        onChangeLanguage = { currentLang = it },
                        workspace = allianceWorkspace,
                        heroes = heroes,
                        robots = robots,
                        currentPowerText = currentPower?.puissanceTotaleTexte.orEmpty(),
                        onSaveWorkspace = { allianceWorkspace = it }
                    )
                    AssistantTab.AMELIORATIONS -> ImprovementRequestsScreen(auth = profileAuth)
                    AssistantTab.PARAMETRES -> SettingsScreen(
                        currentLang = currentLang,
                        onChangeLanguage = { currentLang = it },
                        auth = profileAuth,
                        onOpenAccount = { currentTab = AssistantTab.ALLIANCE }
                    )
                    AssistantTab.CODES -> GiftCodesScreen(
                        language = currentLang,
                        snapshot = giftCodeSnapshot,
                        refreshing = giftCodesRefreshing,
                        onRefresh = { scope.launch { refreshGiftCodesSafely() } },
                        onToggleUsed = ::toggleGiftCodeUsed
                    )
                    AssistantTab.HISTORIQUE -> HistoryScreen(analyses, onClearHistory = {
                            analyses.forEach { analysis ->
                                if (analysis.imageUriString.startsWith("file:")) {
                                    runCatching { File(Uri.parse(analysis.imageUriString).path.orEmpty()).delete() }
                                }
                            }
                            File(context.filesDir, "import_review").listFiles()?.forEach { it.delete() }
                            analyses = emptyList()
                        })
                }
            }

        }
    }

    if (showAllianceOnboarding) {
        AlertDialog(
            onDismissRequest = {
                showAllianceOnboarding = false
                accountPrefs.edit().putBoolean("alliance_onboarding_completed_v1", true).apply()
            },
            title = { Text(localizedAppText(localizedAppText("Bienvenue · Inscription joueur"))) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        localizedAppText("Renseigne ton identité dans Land of Jail. Ces informations seront enregistrées sur cet appareil et pourront être transmises aux officiers de ton alliance après connexion."),
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = onboardingPlayerName,
                        onValueChange = { onboardingPlayerName = it.take(40) },
                        label = { Text(localizedAppText(localizedAppText("Pseudo dans le jeu"))) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = onboardingServer,
                        onValueChange = { onboardingServer = it.filter(Char::isDigit).take(6) },
                        label = { Text(localizedAppText(localizedAppText("Serveur (ex. 311)"))) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = onboardingAllianceTag,
                        onValueChange = { onboardingAllianceTag = it.take(12) },
                        label = { Text(localizedAppText(localizedAppText("Initiales / tag de l'alliance"))) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(localizedAppText(localizedAppText("Ton rang déclaré")), style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(AllianceRank.entries) { item ->
                            FilterChip(
                                selected = onboardingRank == item,
                                onClick = { onboardingRank = item },
                                label = { Text(item.name) }
                            )
                        }
                    }
                    Text(
                        localizedAppText("Si tu es le R5 qui crée l'espace cloud de l'alliance, tu deviens directement R5 sans validation. Pour une alliance déjà créée, rejoins-la d'abord comme membre puis demande au R5 actuel de te transférer le poste."),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFBBF24)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val player = AlliancePlayerProfile(
                            id = allianceWorkspace.ownProfile.id.ifBlank { UUID.randomUUID().toString() },
                            playerName = onboardingPlayerName.trim(),
                            server = onboardingServer.trim(),
                            allianceName = onboardingAllianceTag.trim(),
                            rank = onboardingRank,
                            powerText = allianceWorkspace.ownProfile.powerText,
                            heroSkillSummary = allianceWorkspace.ownProfile.heroSkillSummary,
                            robotSummary = allianceWorkspace.ownProfile.robotSummary,
                            updatedAtIso = Instant.now().toString()
                        )
                        allianceWorkspace = allianceWorkspace.copy(
                            server = onboardingServer.trim(),
                            allianceName = onboardingAllianceTag.trim(),
                            ownProfile = player
                        )
                        accountPrefs.edit().putBoolean("alliance_onboarding_completed_v1", true).apply()
                        showAllianceOnboarding = false
                        currentTab = AssistantTab.ALLIANCE
                        if (profileAuth.currentSession() != null &&
                            onboardingPlayerName.isNotBlank() &&
                            onboardingServer.isNotBlank() &&
                            onboardingAllianceTag.isNotBlank() &&
                            accountPrefs.getString("cloud_alliance_id", "").isNullOrBlank()
                        ) {
                            scope.launch {
                                val isInitialR5 = onboardingRank == AllianceRank.R5
                                val result = if (isInitialR5) {
                                    profileAuth.createAlliance(onboardingServer, onboardingAllianceTag)
                                } else {
                                    profileAuth.submitAllianceJoinRequest(
                                        onboardingServer, onboardingAllianceTag, onboardingPlayerName, onboardingRank.name
                                    )
                                }
                                result.onSuccess { id ->
                                    if (isInitialR5) {
                                        accountPrefs.edit().putString("cloud_alliance_id", id).apply()
                                        snackbarHostState.showSnackbar(localizedUiText(currentLang, "Espace créé : tu es directement R5, sans validation.", "Workspace created: you are R5 immediately, without approval.", "Bereich erstellt: Du bist sofort R5, ohne Bestätigung.", "Alan oluşturuldu: onay gerekmeden doğrudan R5 oldun.", "Пространство создано: вы сразу становитесь R5 без подтверждения.", "空间已创建：你直接成为 R5，无需审核。", "Spazio creato: sei subito R5, senza approvazione."))
                                    } else {
                                        snackbarHostState.showSnackbar(localizedUiText(currentLang, "Demande envoyée aux R4/R5 de l'alliance.", "Request sent to the alliance R4/R5 officers.", "Anfrage an die R4/R5 der Allianz gesendet.", "İstek ittifakın R4/R5 yetkililerine gönderildi.", "Запрос отправлен офицерам R4/R5 альянса.", "申请已发送给联盟 R4/R5 管理员。", "Richiesta inviata agli ufficiali R4/R5 dell'alleanza."))
                                    }
                                }.onFailure { failure ->
                                    val fallbackMessage = if (isInitialR5) {
                                        localizedUiText(currentLang, "Création de l'espace R5 impossible. Si l'alliance existe déjà, rejoins-la avec un code d'invitation.", "Could not create the R5 workspace. If the alliance already exists, join it with an invitation code.", "Der R5-Bereich konnte nicht erstellt werden. Wenn die Allianz bereits besteht, tritt ihr mit einem Einladungscode bei.", "R5 alanı oluşturulamadı. İttifak zaten varsa davet koduyla katıl.", "Не удалось создать пространство R5. Если альянс уже существует, вступите в него по коду приглашения.", "无法创建 R5 空间。如果联盟已存在，请使用邀请码加入。", "Impossibile creare lo spazio R5. Se l'alleanza esiste già, unisciti usando un codice d'invito.")
                                    } else {
                                        localizedUiText(currentLang, "Demande non envoyée. Vérifie le compte et le tag.", "Request not sent. Check the account and alliance tag.", "Anfrage nicht gesendet. Überprüfe das Konto und das Allianz-Tag.", "İstek gönderilmedi. Hesabı ve ittifak etiketini kontrol et.", "Запрос не отправлен. Проверьте аккаунт и тег альянса.", "申请未发送。请检查账号和联盟标签。", "Richiesta non inviata. Controlla l'account e il tag dell'alleanza.")
                                    }
                                    val message = if (currentLang == AppLanguage.FR) fallbackMessage else failure.message ?: fallbackMessage
                                    snackbarHostState.showSnackbar(message)
                                }
                            }
                        } else {
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    if (onboardingRank == AllianceRank.R5) {
                                        localizedUiText(currentLang, "Profil enregistré. Connecte-toi pour créer l'espace de l'alliance et devenir R5.", "Profile saved. Sign in to create the alliance workspace and become R5.", "Profil gespeichert. Melde dich an, um den Allianzbereich zu erstellen und R5 zu werden.", "Profil kaydedildi. İttifak alanını oluşturup R5 olmak için giriş yap.", "Профиль сохранён. Войдите, чтобы создать пространство альянса и стать R5.", "档案已保存。请登录以创建联盟空间并成为 R5。", "Profilo salvato. Accedi per creare lo spazio dell'alleanza e diventare R5.")
                                    } else {
                                        localizedUiText(currentLang, "Profil enregistré. Connecte-toi pour transmettre la demande aux officiers.", "Profile saved. Sign in to send the request to the officers.", "Profil gespeichert. Melde dich an, um die Anfrage an die Offiziere zu senden.", "Profil kaydedildi. İsteği yetkililere iletmek için giriş yap.", "Профиль сохранён. Войдите, чтобы отправить запрос офицерам.", "档案已保存。请登录以向管理人员提交申请。", "Profilo salvato. Accedi per inviare la richiesta agli ufficiali.")
                                    }
                                )
                            }
                        }
                    },
                    enabled = onboardingPlayerName.isNotBlank() && onboardingServer.isNotBlank() && onboardingAllianceTag.isNotBlank()
                ) { Text(localizedAppText(localizedAppText("Enregistrer et continuer"))) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAllianceOnboarding = false
                        accountPrefs.edit().putBoolean("alliance_onboarding_completed_v1", true).apply()
                    }
                ) { Text(localizedAppText(localizedAppText("Plus tard"))) }
            }
        )
    }
        }

    availableAppUpdate?.let { update ->
        val updateTitle = when (currentLang) {
            AppLanguage.FR -> "Mise à jour disponible"
            AppLanguage.EN -> "Update available"
            AppLanguage.JA -> "アップデートがあります"
            AppLanguage.KO -> "업데이트 가능"
            AppLanguage.DE -> "Update verfügbar"
            AppLanguage.TR -> "Güncelleme mevcut"
            AppLanguage.RU -> "Доступно обновление"
            AppLanguage.ZH -> "发现新版本"
            AppLanguage.IT -> "Aggiornamento disponibile"
        }
        val updateDescription = when (currentLang) {
            AppLanguage.FR -> "Une nouvelle version (${update.versionName}) est disponible.\n\n${update.releaseNotes}\n\nLe téléchargement ne commencera que si tu l'acceptes. Après le téléchargement, Android te demandera de confirmer l'installation."
            AppLanguage.EN -> "A new version (${update.versionName}) is available.\n\n${update.releaseNotes}\n\nThe download starts only if you accept. Android will ask you to confirm installation after downloading."
            AppLanguage.JA -> "新しいバージョン（${update.versionName}）が利用できます。\n\n${update.releaseNotes}\n\n承認した場合にのみダウンロードが開始されます。ダウンロード後、Androidでインストールを確認してください。"
            AppLanguage.KO -> "새 버전(${update.versionName})을 사용할 수 있습니다.\n\n${update.releaseNotes}\n\n동의한 경우에만 다운로드가 시작됩니다. 다운로드 후 Android에서 설치를 확인해야 합니다."
            AppLanguage.DE -> "Eine neue Version (${update.versionName}) ist verfügbar.\n\n${update.releaseNotes}\n\nDer Download startet erst nach deiner Zustimmung. Android fragt dich anschließend nach der Installationsbestätigung."
            AppLanguage.TR -> "Yeni bir sürüm (${update.versionName}) mevcut.\n\n${update.releaseNotes}\n\nİndirme yalnızca onayından sonra başlar. İndirdikten sonra Android kurulumu onaylamanı ister."
            AppLanguage.RU -> "Доступна новая версия (${update.versionName}).\n\n${update.releaseNotes}\n\nЗагрузка начнётся только после вашего согласия. После загрузки Android попросит подтвердить установку."
            AppLanguage.ZH -> "发现新版本（${update.versionName}）。\n\n${update.releaseNotes}\n\n只有你确认后才会开始下载。下载完成后，Android 会要求你确认安装。"
            AppLanguage.IT -> "È disponibile una nuova versione (${update.versionName}).\n\n${update.releaseNotes}\n\nIl download inizierà solo dopo la tua conferma. Al termine, Android ti chiederà di confermare l'installazione."
        }
        AlertDialog(
            onDismissRequest = { availableAppUpdate = null },
            title = { Text(updateTitle) },
            text = { Text(updateDescription) },
            confirmButton = {
                TextButton(onClick = {
                    availableAppUpdate = null
                    runCatching {
                        com.landsofjail.assistant.update.AppUpdateDownload.enqueue(context, update)
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                when (currentLang) {
                                    AppLanguage.FR -> "Téléchargement de la mise à jour lancé."
                                    AppLanguage.EN -> "Update download started."
                                    AppLanguage.DE -> "Update-Download gestartet."
                                    AppLanguage.TR -> "Güncelleme indirmesi başladı."
                                    AppLanguage.RU -> "Загрузка обновления началась."
                                    AppLanguage.ZH -> "已开始下载更新。"
                                    AppLanguage.IT -> "Download dell'aggiornamento avviato."
                                    AppLanguage.JA -> "アップデートのダウンロードを開始しました。"
                                    AppLanguage.KO -> "업데이트 다운로드를 시작했습니다."
                                }
                            )
                        }
                    }.onFailure {
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                when (currentLang) {
                                    AppLanguage.FR -> "Impossible d'ouvrir le téléchargement."
                                    AppLanguage.RU -> "Не удалось открыть загрузку."
                                    AppLanguage.IT -> "Impossibile aprire il download."
                                    AppLanguage.JA -> "ダウンロードを開けませんでした。"
                                    AppLanguage.KO -> "다운로드를 열 수 없습니다."
                                    else -> "Could not open the download."
                                }
                            )
                        }
                    }
                }) {
                    Text(when (currentLang) {
                        AppLanguage.FR -> "Accepter et télécharger"
                        AppLanguage.EN -> "Accept and download"
                        AppLanguage.JA -> "承認してダウンロード"
                        AppLanguage.KO -> "동의하고 다운로드"
                        AppLanguage.DE -> "Akzeptieren und herunterladen"
                        AppLanguage.TR -> "Kabul et ve indir"
                        AppLanguage.RU -> "Принять и скачать"
                        AppLanguage.ZH -> "接受并下载"
                        AppLanguage.IT -> "Accetta e scarica"
                    })
                }
            },
            dismissButton = {
                TextButton(onClick = { availableAppUpdate = null }) {
                    Text(when (currentLang) {
                        AppLanguage.FR -> "Plus tard"
                        AppLanguage.EN -> "Later"
                        AppLanguage.JA -> "後で"
                        AppLanguage.KO -> "나중에"
                        AppLanguage.DE -> "Später"
                        AppLanguage.TR -> "Daha sonra"
                        AppLanguage.RU -> "Позже"
                        AppLanguage.ZH -> "稍后"
                        AppLanguage.IT -> "Più tardi"
                    })
                }
            }
        )
    }

}

@Composable
private fun LanguageSelectorRow(
    currentLang: AppLanguage,
    onChangeLang: (AppLanguage) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val languageName = when (currentLang) {
        AppLanguage.FR -> "Français"
        AppLanguage.EN -> "English"
        AppLanguage.DE -> "Deutsch"
        AppLanguage.TR -> "Türkçe"
        AppLanguage.RU -> "Русский"
        AppLanguage.ZH -> "中文"
        AppLanguage.IT -> "Italiano"
        AppLanguage.JA -> "日本語"
        AppLanguage.KO -> "한국어"
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(languageName, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Start)
            Icon(Icons.Outlined.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.fillMaxWidth(0.92f)
        ) {
            listOf(AppLanguage.DE, AppLanguage.EN, AppLanguage.FR, AppLanguage.IT, AppLanguage.RU, AppLanguage.TR, AppLanguage.ZH, AppLanguage.JA, AppLanguage.KO).forEach { lang ->
                val label = when (lang) {
                    AppLanguage.FR -> "Français"
                    AppLanguage.EN -> "English"
                    AppLanguage.JA -> "日本語"
                    AppLanguage.KO -> "한국어"
                    AppLanguage.DE -> "Deutsch"
                    AppLanguage.TR -> "Türkçe"
                    AppLanguage.RU -> "Русский"
                    AppLanguage.ZH -> "中文"
                    AppLanguage.IT -> "Italiano"
                }
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        expanded = false
                        if (currentLang != lang) onChangeLang(lang)
                    },
                    leadingIcon = {
                        if (currentLang == lang) Icon(Icons.Outlined.Check, contentDescription = null)
                    }
                )
            }
        }
    }
}

@Composable
private fun DashboardScreen(
    currentLang: AppLanguage,
    hasUsagePermission: Boolean,
    hasOverlayPermission: Boolean,
    alwaysKeepOverlay: Boolean,
    onToggleAlwaysKeepOverlay: (Boolean) -> Unit,
    isMonitoringRunning: Boolean,
    isGameForeground: Boolean,
    isAutoCapturing: Boolean,
    isAnalyzing: Boolean,
    isProfileSyncing: Boolean,
    autoCaptureIntervalSeconds: Int,
    onChangeAutoCaptureInterval: (Int) -> Unit,
    onStartAutoCapture: () -> Unit,
    onStopAutoCapture: () -> Unit,
    packageFilter: String,
    onPackageFilterChange: (String) -> Unit,
    onOpenUsageSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onStartMonitoring: () -> Unit,
    onStopMonitoring: () -> Unit,
    onAnalyzeScreenNow: () -> Unit,
    playerRole: PlayerRole,
    onSelectRole: (PlayerRole) -> Unit,
    currentPower: PowerMetric?,
    analyses: List<ScreenshotAnalysis>,
    eventRecords: List<EventProgressRecord>,
    heroesCount: Int,
    resourcesCount: Int,
    heroes: List<HeroRecord>,
    resources: List<ResourceRecord>,
    robots: List<RobotRecord>,
    gameIntel: GameIntelSnapshot?,
    gameIntelLoading: Boolean,
    gameIntelError: String?,
    onPickImage: () -> Unit,
    onNavigateToTab: (AssistantTab) -> Unit
) {
    var showCaptureSettings by remember { mutableStateOf(false) }
    var showAutoIntervalMenu by remember { mutableStateOf(false) }
    val allPermissionsGranted = hasUsagePermission && hasOverlayPermission

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Tableau de bord visuel : identité non supposée, chiffres issus du profil actif.
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF071B35)),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                localizedUiText(currentLang, "TABLEAU DE BORD", "PLAYER DASHBOARD", "SPIELER-DASHBOARD", "OYUNCU PANELİ", "ПАНЕЛЬ ИГРОКА", "玩家面板", "PANNELLO GIOCATORE"),
                                color = Color(0xFF65C8FF),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                localizedUiText(currentLang, "Vue d’ensemble du profil", "Player overview", "Profilübersicht", "Profil özeti", "Обзор профиля", "玩家概览", "Panoramica profilo"),
                                color = Color.White,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Icon(Icons.Outlined.MilitaryTech, contentDescription = null, tint = Color(0xFFFFC857), modifier = Modifier.size(34.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF123C68),
                            modifier = Modifier.size(58.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Person, contentDescription = null, tint = Color(0xFFBDE7FF), modifier = Modifier.size(34.dp))
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                localizedUiText(currentLang, "Profil joueur actif", "Active player profile", "Aktives Spielerprofil", "Etkin oyuncu profili", "Активный профиль игрока", "当前玩家档案", "Profilo giocatore attivo"),
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                currentPower?.niveauPrisonOuQG?.takeIf { it.isNotBlank() }?.let {
                                    localizedUiText(currentLang, "QG / Prison niveau $it", "HQ / Prison level $it", "HQ / Gefängnis Stufe $it", "Karargâh / Cezaevi seviye $it", "Штаб / тюрьма уровень $it", "总部 / 监狱等级 $it", "QG / Prigione livello $it")
                                } ?: localizedUiText(currentLang, "Identité et niveau à compléter", "Identity and level not recorded", "Identität und Stufe fehlen", "Kimlik ve seviye girilmedi", "Имя и уровень не указаны", "尚未记录名称和等级", "Identità e livello non registrati"),
                                color = Color(0xFFB7C9DC),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF0D2B4D),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    localizedUiText(currentLang, "PUISSANCE", "POWER", "KAMPFKRAFT", "GÜÇ", "МОЩЬ", "战力", "POTENZA"),
                                    color = Color(0xFF8FCFFF),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    currentPower?.puissanceTotaleTexte?.takeIf { it.isNotBlank() } ?: "—",
                                    color = Color.White,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                if (currentPower?.incertain == true) {
                                    Text(
                                        localizedUiText(currentLang, "Mesure à confirmer", "Measurement needs confirmation", "Messwert bestätigen", "Ölçüm doğrulanmalı", "Измерение нужно подтвердить", "数据待确认", "Misura da confermare"),
                                        color = Color(0xFFFFC857),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            Icon(Icons.Outlined.Bolt, contentDescription = null, tint = Color(0xFFFFC857), modifier = Modifier.size(38.dp))
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Triple(Icons.Outlined.Star, localizedUiText(currentLang, "Héros", "Heroes", "Helden", "Kahramanlar", "Герои", "英雄", "Eroi"), heroesCount.toString()),
                            Triple(Icons.Outlined.Inventory2, localizedUiText(currentLang, "Ressources", "Resources", "Ressourcen", "Kaynaklar", "Ресурсы", "资源", "Risorse"), resourcesCount.toString()),
                            Triple(Icons.Outlined.SmartToy, localizedUiText(currentLang, "Robots", "Robots", "Roboter", "Robotlar", "Роботы", "机器人", "Robot"), robots.size.toString())
                        ).forEach { (icon, label, value) ->
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(13.dp),
                                color = Color(0xFF102E50)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(icon, contentDescription = null, tint = Color(0xFF65C8FF), modifier = Modifier.size(20.dp))
                                    Text(value, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                    Text(label, color = Color(0xFFB7C9DC), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Carte capture & autorisations (les autorisations disparaissent dès qu'elles sont accordées)
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (allPermissionsGranted) {
                                when (currentLang) {
                                    AppLanguage.FR -> "Capture & Détection prêtes"
                                    AppLanguage.TR -> "Yakalama ve Algılama Hazır"
                                    AppLanguage.RU -> "Захват и поиск готовы"
                                    AppLanguage.ZH -> "截图与检测已就绪"
                                    AppLanguage.DE -> "Erfassung & Erkennung bereit"
                                    AppLanguage.EN -> "Capture & Detection Ready"
                                    AppLanguage.IT -> "Acquisizione e rilevamento pronti"
                                    AppLanguage.JA, AppLanguage.KO -> "Capture & Detection Ready"
                                }
                            } else {
                                when (currentLang) {
                                    AppLanguage.FR -> "Configuration requise (1 fois)"
                                    AppLanguage.TR -> "İlk Kurulum Gerekli"
                                    AppLanguage.RU -> "Требуется настройка"
                                    AppLanguage.ZH -> "需要初始授权"
                                    AppLanguage.DE -> "Einmalige Einrichtung"
                                    AppLanguage.EN -> "Required Setup (once)"
                                    AppLanguage.IT -> "Configurazione richiesta (una sola volta)"
                                    AppLanguage.JA, AppLanguage.KO -> "Required Setup (once)"
                                }
                            },
                            fontWeight = FontWeight.SemiBold
                        )
                        if (allPermissionsGranted) {
                            IconButton(
                                onClick = { showCaptureSettings = !showCaptureSettings },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Settings,
                                    contentDescription = localizedAppText(localizedAppText("Réglages capture"))
                                )
                            }
                        }
                    }

                    // Afficher les boutons d'autorisation UNIQUEMENT s'il manque une permission ou si Settings est ouvert
                    if (!allPermissionsGranted || showCaptureSettings) {
                        if (!hasUsagePermission) {
                            Text(
                                localizedAppText("1. Statistiques d'utilisation : À autoriser"),
                                color = Color(0xFFFBBF24),
                                fontWeight = FontWeight.Medium
                            )
                            Button(onClick = onOpenUsageSettings) {
                                Text(localizedAppText(localizedAppText("Autoriser Statistiques d'utilisation")))
                            }
                        } else {
                            Text(
                                localizedAppText("1. Statistiques d'utilisation : Autorisées"),
                                color = Color(0xFF34D399),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        if (!hasOverlayPermission) {
                            Text(
                                localizedAppText("2. Superposition au-dessus du jeu : À autoriser"),
                                color = Color(0xFFFBBF24),
                                fontWeight = FontWeight.Medium
                            )
                            Button(onClick = onOpenOverlaySettings) {
                                Text(localizedAppText(localizedAppText("Autoriser affichage par-dessus les applis")))
                            }
                        } else {
                            Text(
                                localizedAppText("2. Superposition au-dessus du jeu : Autorisée"),
                                color = Color(0xFF34D399),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                localizedAppText("Garder le bouton flottant au-dessus du jeu"),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = alwaysKeepOverlay,
                                onCheckedChange = onToggleAlwaysKeepOverlay
                            )
                        }

                        OutlinedTextField(
                            value = packageFilter,
                            onValueChange = onPackageFilterChange,
                            label = { Text(localizedAppText(localizedAppText("Package (com.justgame.jails)"))) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!isMonitoringRunning) {
                            Button(
                                onClick = onStartMonitoring,
                                enabled = hasUsagePermission || hasOverlayPermission
                            ) {
                                Text(
                                    when (currentLang) {
                                        AppLanguage.FR -> "Démarrer sur le jeu"
                                        AppLanguage.TR -> "Oyunda Başlat"
                                        AppLanguage.RU -> "Запуск в игре"
                                        AppLanguage.ZH -> "游戏内启动"
                                        AppLanguage.DE -> "Im Spiel starten"
                                        AppLanguage.EN -> "Start on Game"
                                        AppLanguage.IT -> "Avvia nel gioco"
                                        AppLanguage.JA, AppLanguage.KO -> "Start on Game"
                                    }
                                )
                            }
                        } else {
                            OutlinedButton(onClick = onStopMonitoring) {
                                Text(
                                    when (currentLang) {
                                        AppLanguage.FR -> "Arrêter la détection"
                                        AppLanguage.TR -> "Algılamayı Durdur"
                                        AppLanguage.RU -> "Остановить"
                                        AppLanguage.ZH -> "停止检测"
                                        AppLanguage.DE -> "Stoppen"
                                        AppLanguage.EN -> "Stop detection"
                                        AppLanguage.IT -> "Interrompi rilevamento"
                                        AppLanguage.JA, AppLanguage.KO -> "Stop detection"
                                    }
                                )
                            }
                        }
                    }

                    if (isGameForeground) {
                        Text(
                            localizedAppText("Lands of Jail détecté au premier plan."),
                            color = Color(0xFF34D399),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = onAnalyzeScreenNow, enabled = !isAnalyzing && !isAutoCapturing) {
                            Text(
                                when (currentLang) {
                                    AppLanguage.FR -> "Analyser l’écran"
                                    AppLanguage.TR -> "Ekranı Tara"
                                    AppLanguage.RU -> "Сканировать"
                                    AppLanguage.ZH -> "扫描屏幕"
                                    AppLanguage.DE -> "Bildschirm scannen"
                                    AppLanguage.EN -> "Scan screen"
                                    AppLanguage.IT -> "Scansiona schermata"
                                    AppLanguage.JA, AppLanguage.KO -> "Scan screen"
                                }
                            )
                        }
                        TextButton(enabled = !isAnalyzing && !isAutoCapturing, onClick = onPickImage) {
                            Text(
                                when (currentLang) {
                                    AppLanguage.FR -> "Importer image"
                                    AppLanguage.TR -> "Resim Seç"
                                    AppLanguage.RU -> "Загрузить фото"
                                    AppLanguage.ZH -> "导入图片"
                                    AppLanguage.DE -> "Bild wählen"
                                    AppLanguage.EN -> "Import image"
                                    AppLanguage.IT -> "Importa immagine"
                                    AppLanguage.JA, AppLanguage.KO -> "Import image"
                                }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                when (currentLang) {
                                    AppLanguage.FR -> "Analyse automatique"
                                    AppLanguage.TR -> "Otomatik analiz"
                                    AppLanguage.RU -> "Автоанализ"
                                    AppLanguage.ZH -> "自动分析"
                                    AppLanguage.DE -> "Automatische Analyse"
                                    AppLanguage.EN -> "Automatic analysis"
                                    AppLanguage.IT -> "Analisi automatica"
                                    AppLanguage.JA, AppLanguage.KO -> "Automatic analysis"
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                when (currentLang) {
                                    AppLanguage.FR -> "Capture et analyse uniquement quand le jeu est au premier plan."
                                    AppLanguage.TR -> "Yalnızca oyun öndeyken yakala ve analiz et."
                                    AppLanguage.RU -> "Снимок и анализ только когда игра открыта."
                                    AppLanguage.ZH -> "仅在游戏位于前台时截图和分析。"
                                    AppLanguage.DE -> "Aufnahme und Analyse nur bei geöffnetem Spiel."
                                    AppLanguage.EN -> "Capture and analyze only while the game is in the foreground."
                                    AppLanguage.IT -> "Acquisisci e analizza solo mentre il gioco è in primo piano."
                                    AppLanguage.JA, AppLanguage.KO -> "Capture and analyze only while the game is in the foreground."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isAutoCapturing) {
                            FilledTonalButton(onClick = onStopAutoCapture) {
                                Text(
                                    when (currentLang) {
                                        AppLanguage.FR -> "Arrêter"
                                        AppLanguage.TR -> "Durdur"
                                        AppLanguage.RU -> "Стоп"
                                        AppLanguage.ZH -> "停止"
                                        AppLanguage.DE -> "Stoppen"
                                        AppLanguage.EN -> "Stop"
                                        AppLanguage.IT -> "Interrompi"
                                        AppLanguage.JA, AppLanguage.KO -> "Stop"
                                    }
                                )
                            }
                        } else {
                            Box {
                                OutlinedButton(
                                    onClick = { showAutoIntervalMenu = true },
                                    enabled = isMonitoringRunning && hasUsagePermission && !isAnalyzing && !isProfileSyncing && !isAnalyzing && !isProfileSyncing
                                ) {
                                    Text(localizedAppText(localizedAppText("${autoCaptureIntervalSeconds}s")))
                                }
                                DropdownMenu(
                                    expanded = showAutoIntervalMenu,
                                    onDismissRequest = { showAutoIntervalMenu = false }
                                ) {
                                    listOf(10, 20, 30, 60).forEach { seconds ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    when (currentLang) {
                                                        AppLanguage.FR -> "${seconds} secondes"
                                                        AppLanguage.TR -> "${seconds} sn"
                                                        AppLanguage.RU -> "${seconds} с"
                                                        AppLanguage.ZH -> "${seconds} 秒"
                                                        AppLanguage.DE -> "${seconds} Sekunden"
                                                        AppLanguage.EN -> "${seconds} seconds"
                                                        AppLanguage.IT -> "${seconds} secondi"
                                                        AppLanguage.JA, AppLanguage.KO -> "${seconds} seconds"
                                                    }
                                                )
                                            },
                                            onClick = {
                                                onChangeAutoCaptureInterval(seconds)
                                                showAutoIntervalMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                            FilledTonalButton(
                                onClick = onStartAutoCapture,
                                enabled = isMonitoringRunning && hasUsagePermission
                            ) {
                                Text(
                                    when (currentLang) {
                                        AppLanguage.FR -> "Démarrer"
                                        AppLanguage.TR -> "Başlat"
                                        AppLanguage.RU -> "Старт"
                                        AppLanguage.ZH -> "开始"
                                        AppLanguage.DE -> "Start"
                                        AppLanguage.EN -> "Start"
                                        AppLanguage.IT -> "Avvia"
                                        AppLanguage.JA, AppLanguage.KO -> "Start"
                                    }
                                )
                            }
                        }
                    }
                    Text(
                        when (currentLang) {
                            AppLanguage.FR -> if (!isMonitoringRunning || !hasUsagePermission) "Active d’abord la détection du jeu et l’accès aux statistiques d’utilisation." else if (isAutoCapturing) "Actif : une analyse à la fois; les écrans quasi identiques sont ignorés. Le profil reste verrouillé pour éviter tout mélange. Arrête quand tu as terminé." else "Intervalle cible : 10 à 60 s. Une seule analyse à la fois; si elle dure plus longtemps, la suivante attend sa fin. Chaque analyse utilise le réseau et le quota IA."
                            AppLanguage.TR -> if (!isMonitoringRunning || !hasUsagePermission) "Önce oyun algılamayı ve kullanım erişimini etkinleştir." else if (isAutoCapturing) "Etkin: aynı anda tek analiz; benzer ekranlar atlanır. Veri karışmasını önlemek için profil kilitli." else "Hedef aralık: 10–60 sn. Analizler çakışmaz; her analiz internet ve yapay zekâ kotası kullanır."
                            AppLanguage.RU -> if (!isMonitoringRunning || !hasUsagePermission) "Сначала включите обнаружение игры и доступ к статистике использования." else if (isAutoCapturing) "Активно: по одному анализу; похожие экраны пропускаются. Профиль заблокирован, чтобы не смешивать данные." else "Целевой интервал: 10–60 с. Анализы не перекрываются и расходуют лимит ИИ."
                            AppLanguage.ZH -> if (!isMonitoringRunning || !hasUsagePermission) "请先启用游戏检测和使用情况访问权限。" else if (isAutoCapturing) "已启用：一次只运行一个分析；相似画面会跳过。为避免数据混合，当前配置已锁定。" else "目标间隔：10–60 秒。分析不会重叠，每次都会使用 AI 配额。"
                            AppLanguage.DE -> if (!isMonitoringRunning || !hasUsagePermission) "Aktiviere zuerst die Spielerkennung und den Nutzungszugriff." else if (isAutoCapturing) "Aktiv: immer nur eine Analyse; nahezu identische Bildschirme werden übersprungen. Das Profil bleibt gesperrt, damit keine Daten vermischt werden." else "Zielintervall: 10–60 s. Analysen überlappen sich nicht und nutzen das KI-Kontingent."
                            AppLanguage.EN -> if (!isMonitoringRunning || !hasUsagePermission) "Enable game detection and usage access first." else if (isAutoCapturing) "Active: one analysis at a time; near-identical screens are skipped. The profile stays locked to prevent data mixing." else "Target interval: 10–60 s. Analyses never overlap; each uses network and AI quota."
                            AppLanguage.IT -> if (!isMonitoringRunning || !hasUsagePermission) "Attiva prima il rilevamento del gioco e l'accesso ai dati di utilizzo." else if (isAutoCapturing) "Attivo: una sola analisi alla volta; le schermate quasi identiche vengono ignorate. Il profilo resta bloccato per evitare di mescolare i dati." else "Intervallo previsto: 10–60 s. Le analisi non si sovrappongono; ognuna utilizza la rete e la quota IA."
                            AppLanguage.JA, AppLanguage.KO -> if (!isMonitoringRunning || !hasUsagePermission) "Enable game detection and usage access first." else if (isAutoCapturing) "Active: one analysis at a time; near-identical screens are skipped. The profile stays locked to prevent data mixing." else "Target interval: 10–60 s. Analyses never overlap; each uses network and AI quota."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Objectifs calculés à partir des données réellement enregistrées pour ce profil.
        val heroesToComplete = heroes.filter { hero -> com.landsofjail.assistant.model.missingHeroProfileFields(hero).isNotEmpty() }
        // Keep the most recent OCR observation for each building. This is a
        // detected-level inventory, not a guessed max-level target catalogue.
        val detectedBuildings = analyses
            .sortedByDescending { it.analyzedAtIso }
            .flatMap { it.buildingLevels }
            // OCR may name the same building differently across languages or
            // captures (e.g. Inventory / Warehouse / Entrepôt). Deduplicate by
            // the shared canonical ID while retaining the newest observation.
            .distinctBy { com.landsofjail.assistant.model.canonicalProgressionBuildingId(it.nom) }
            .sortedBy { com.landsofjail.assistant.model.canonicalProgressionBuildingId(it.nom) }
        val currentWardenLevel = currentPower?.confirmedWardenLevel()
        val nextWardenRequirement = currentWardenLevel?.let { current -> WARDEN_LEVELS_TABLE.firstOrNull { requirement -> requirement.level == current + 1 } }

        item {
            val dashboardShortcuts = listOf(
                Triple(AssistantTab.HEROS, Icons.Outlined.Groups, localizedUiText(currentLang, "Héros", "Heroes", "Helden", "Kahramanlar", "Герои", "英雄", "Eroi")),
                Triple(AssistantTab.ROBOTS, Icons.Outlined.Android, localizedUiText(currentLang, "Robots", "Robots", "Roboter", "Robotlar", "Роботы", "机器人", "Robot")),
                Triple(AssistantTab.RESSOURCES, Icons.Outlined.Inventory2, localizedUiText(currentLang, "Ressources", "Resources", "Ressourcen", "Kaynaklar", "Ресурсы", "资源", "Risorse")),
                Triple(AssistantTab.AMELIORATIONS, Icons.Outlined.Lightbulb, localizedUiText(currentLang, "Améliorations", "Upgrades", "Verbesserungen", "Geliştirmeler", "Улучшения", "升级", "Miglioramenti"))
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    localizedUiText(currentLang, "ACCÈS RAPIDES", "QUICK ACCESS", "SCHNELLZUGRIFF", "HIZLI ERİŞİM", "БЫСТРЫЙ ДОСТУП", "快捷入口", "ACCESSO RAPIDO"),
                    color = Color(0xFF75CEFF),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
                dashboardShortcuts.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { (destination, shortcutIcon, label) ->
                            Surface(
                                modifier = Modifier.weight(1f).clickable { onNavigateToTab(destination) },
                                color = Color(0xFF102E4D),
                                shape = RoundedCornerShape(13.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF24618B))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                                ) {
                                    Icon(shortcutIcon, contentDescription = null, tint = Color(0xFF75CEFF), modifier = Modifier.size(23.dp))
                                    Text(label, color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            val recentAnalyses = analyses
                .filter { it.analyzedAtIso.isNotBlank() }
                .sortedByDescending { it.analyzedAtIso }
                .take(3)
            val measuredPowerHistory = analyses
                .filter { analysis ->
                    val metric = analysis.puissance
                    analysis.analyzedAtIso.isNotBlank() &&
                        metric != null && !metric.incertain && metric.puissanceTotaleNumerique != null
                }
                .sortedByDescending { it.analyzedAtIso }
            val latestMeasuredPower = measuredPowerHistory.firstOrNull()?.puissance
            val previousMeasuredPower = measuredPowerHistory.drop(1).firstOrNull()?.puissance
            val powerDelta = if (latestMeasuredPower != null && previousMeasuredPower != null) {
                latestMeasuredPower.puissanceTotaleNumerique!! - previousMeasuredPower.puissanceTotaleNumerique!!
            } else null

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0A223C)),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Icon(Icons.Outlined.History, contentDescription = null, tint = Color(0xFF75CEFF))
                        Text(
                            localizedUiText(currentLang, "ACTIVITÉ RÉCENTE", "RECENT ACTIVITY", "LETZTE AKTIVITÄT", "SON ETKİNLİK", "ПОСЛЕДНЯЯ АКТИВНОСТЬ", "最近活动", "ATTIVITÀ RECENTE"),
                            color = Color(0xFF75CEFF),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    if (latestMeasuredPower != null) {
                        Text(
                            localizedUiText(currentLang, "Dernière puissance confirmée : ${latestMeasuredPower.puissanceTotaleTexte}", "Latest confirmed power: ${latestMeasuredPower.puissanceTotaleTexte}", "Letzte bestätigte Stärke: ${latestMeasuredPower.puissanceTotaleTexte}", "Son doğrulanmış güç: ${latestMeasuredPower.puissanceTotaleTexte}", "Последняя подтверждённая мощь: ${latestMeasuredPower.puissanceTotaleTexte}", "最近确认战力：${latestMeasuredPower.puissanceTotaleTexte}", "Ultima potenza confermata: ${latestMeasuredPower.puissanceTotaleTexte}"),
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (powerDelta != null) {
                            val deltaLabel = if (powerDelta >= 0) "+${powerDelta}" else powerDelta.toString()
                            Text(
                                localizedUiText(currentLang, "Écart depuis la mesure précédente : $deltaLabel", "Change since previous reading: $deltaLabel", "Änderung seit letzter Messung: $deltaLabel", "Önceki ölçüme göre fark: $deltaLabel", "Изменение с прошлого замера: $deltaLabel", "与上次测量相比：$deltaLabel", "Differenza dall'ultima misurazione: $deltaLabel"),
                                color = if (powerDelta >= 0) Color(0xFF70D6A5) else Color(0xFFFFB36B),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    } else {
                        Text(
                            localizedUiText(currentLang, "Aucune mesure de puissance confirmée.", "No confirmed power reading yet.", "Noch keine bestätigte Stärkemessung.", "Henüz doğrulanmış güç ölçümü yok.", "Пока нет подтверждённого замера мощи.", "暂无已确认的战力测量。", "Nessuna misurazione di potenza confermata."),
                            color = Color(0xFFB8CDE0),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (recentAnalyses.isNotEmpty()) {
                        HorizontalDivider(color = Color(0xFF24476A))
                        recentAnalyses.forEach { analysis ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    analysis.resumeCapture.ifBlank {
                                        localizedUiText(currentLang, "Capture analysée", "Analyzed capture", "Analysierter Screenshot", "Analiz edilen ekran görüntüsü", "Анализ снимка", "已分析截图", "Schermata analizzata")
                                    },
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${analysis.analyzedAtIso.substringBefore('T').ifBlank { analysis.analyzedAtIso }} · ${analysis.typeCapture}",
                                    color = Color(0xFF9BB5CC),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    } else {
                        Text(
                            localizedUiText(currentLang, "Aucune capture récente enregistrée.", "No recent capture recorded.", "Keine aktuellen Aufnahmen gespeichert.", "Kaydedilmiş yakın tarihli ekran görüntüsü yok.", "Недавних сохранённых снимков нет.", "没有已记录的近期截图。", "Nessuna acquisizione recente registrata."),
                            color = Color(0xFFB8CDE0),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    val recentEvents = eventRecords
                        .filter { it.eventName.isNotBlank() && (it.updatedAtIso.isNotBlank() || it.date.isNotBlank()) }
                        .sortedByDescending { it.updatedAtIso.ifBlank { it.date } }
                        .take(3)
                    if (recentEvents.isNotEmpty()) {
                        HorizontalDivider(color = Color(0xFF24476A))
                        Text(
                            localizedUiText(currentLang, "ÉVÉNEMENTS ENREGISTRÉS", "RECORDED EVENTS", "GESPEICHERTE EVENTS", "KAYITLI ETKİNLİKLER", "СОХРАНЁННЫЕ СОБЫТИЯ", "已记录活动", "EVENTI REGISTRATI"),
                            color = Color(0xFFFFC857),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelSmall
                        )
                        recentEvents.forEach { event ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(event.eventName, color = Color.White, style = MaterialTheme.typography.bodySmall)
                                val eventDetails = listOf(event.date, event.score, event.notes)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                if (eventDetails.isNotBlank()) {
                                    Text(eventDetails, color = Color(0xFF9BB5CC), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        val nextAction = when {
            currentWardenLevel == null -> localizedUiText(
                currentLang, "Mesurer le QG / la prison", "Measure HQ / Prison", "HQ / Gefängnis erfassen",
                "Karargâh / Cezaevini ölç", "Определить уровень штаба / тюрьмы", "识别总部 / 监狱等级", "Rileva QG / Prigione"
            ) to localizedUiText(
                currentLang, "Importe une capture du bâtiment principal pour débloquer un objectif de niveau fiable.",
                "Import a screenshot of the main building to unlock a reliable level goal.",
                "Importiere einen Screenshot des Hauptgebäudes für ein verlässliches Stufenziel.",
                "Güvenilir seviye hedefi için ana binanın ekran görüntüsünü içe aktar.",
                "Импортируйте снимок главного здания, чтобы определить достоверную цель уровня.",
                "导入主建筑截图，以获得可靠的等级目标。",
                "Importa uno screenshot dell'edificio principale per definire un obiettivo affidabile."
            )
            nextWardenRequirement != null -> localizedUiText(
                currentLang, "Préparer le niveau ${nextWardenRequirement.level}", "Prepare level ${nextWardenRequirement.level}",
                "Stufe ${nextWardenRequirement.level} vorbereiten", " ${nextWardenRequirement.level}. seviyeye hazırlan",
                "Подготовить уровень ${nextWardenRequirement.level}", "准备等级 ${nextWardenRequirement.level}",
                "Preparare il livello ${nextWardenRequirement.level}"
            ) to localizedUiText(
                currentLang, "Vérifie les prérequis et les stocks confirmés avant de lancer l'amélioration.",
                "Check prerequisites and confirmed stock before starting the upgrade.",
                "Prüfe Voraussetzungen und bestätigte Bestände vor dem Ausbau.",
                "Yükseltmeden önce ön koşulları ve doğrulanmış stokları kontrol et.",
                "Перед улучшением проверьте требования и подтверждённые запасы.",
                "升级前检查前置条件和已确认库存。",
                "Controlla i requisiti e le scorte confermate prima del miglioramento."
            )
            heroesToComplete.isNotEmpty() -> localizedUiText(
                currentLang, "Compléter les profils héros", "Complete hero profiles", "Heldenprofile vervollständigen",
                "Kahraman profillerini tamamla", "Заполнить профили героев", "补全英雄档案", "Completa i profili eroi"
            ) to localizedUiText(
                currentLang, "${heroesToComplete.size} profil(s) ont encore des informations manquantes.",
                "${heroesToComplete.size} profile(s) still have missing information.",
                "${heroesToComplete.size} Profil(e) enthalten noch fehlende Angaben.",
                "${heroesToComplete.size} profilde eksik bilgi var.",
                "В ${heroesToComplete.size} профилях не хватает данных.",
                "还有 ${heroesToComplete.size} 个档案缺少信息。",
                "${heroesToComplete.size} profili hanno ancora dati mancanti."
            )
            resources.isEmpty() -> localizedUiText(
                currentLang, "Renseigner les ressources", "Record resource stocks", "Ressourcenbestände erfassen",
                "Kaynak stoklarını kaydet", "Заполнить запасы ресурсов", "记录资源库存", "Registra le scorte"
            ) to localizedUiText(
                currentLang, "Ajoute une capture de l'inventaire pour comparer tes stocks aux coûts.",
                "Add an inventory screenshot to compare stock with upgrade costs.",
                "Füge einen Inventar-Screenshot hinzu, um Bestände mit Ausbaukosten zu vergleichen.",
                "Stokları yükseltme maliyetleriyle karşılaştırmak için envanter ekranı ekle.",
                "Добавьте снимок запасов для сравнения с затратами на улучшения.",
                "添加库存截图，以便比较资源与升级消耗。",
                "Aggiungi uno screenshot dell'inventario per confrontare le scorte con i costi."
            )
            robots.isEmpty() -> localizedUiText(
                currentLang, "Compléter le profil robot", "Complete robot profile", "Roboterprofil vervollständigen",
                "Robot profilini tamamla", "Заполнить профиль робота", "补全机器人档案", "Completa il profilo robot"
            ) to localizedUiText(
                currentLang, "Importe les écrans du robot, de ses bonus et de ses compétences.",
                "Import the robot screens showing bonuses and skills.",
                "Importiere die Roboteransichten mit Boni und Fähigkeiten.",
                "Bonusları ve becerileri gösteren robot ekranlarını içe aktar.",
                "Импортируйте экраны робота с бонусами и навыками.",
                "导入机器人加成和技能页面。",
                "Importa le schermate del robot con bonus e abilità."
            )
            else -> localizedUiText(
                currentLang, "Affiner les objectifs tactiques", "Refine tactical goals", "Taktische Ziele verfeinern",
                "Taktik hedefleri netleştir", "Уточнить тактические цели", "细化战术目标", "Affina gli obiettivi tattici"
            ) to localizedUiText(
                currentLang, "Consulte les événements et les conseils pour choisir la prochaine priorité.",
                "Review Events and Advice to choose the next priority.",
                "Prüfe Ereignisse und Tipps, um die nächste Priorität zu wählen.",
                "Sonraki önceliği seçmek için Etkinlikler ve Tavsiyeler'e bak.",
                "Изучите события и советы, чтобы выбрать следующий приоритет.",
                "查看活动和建议，选择下一项优先任务。",
                "Consulta Eventi e Consigli per scegliere la prossima priorità."
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0A2744)),
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(15.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF16466B), modifier = Modifier.size(48.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.RocketLaunch, contentDescription = null, tint = Color(0xFFFFC857), modifier = Modifier.size(29.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            localizedUiText(currentLang, "PROCHAINE ÉTAPE", "NEXT STEP", "NÄCHSTER SCHRITT", "SONRAKİ ADIM", "СЛЕДУЮЩИЙ ШАГ", "下一步", "PROSSIMO PASSO"),
                            color = Color(0xFF75CEFF),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(nextAction.first, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text(nextAction.second, color = Color(0xFFB8CDE0), style = MaterialTheme.typography.bodySmall)
                    }
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Color(0xFFFFC857))
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0D2947)),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Surface(shape = RoundedCornerShape(11.dp), color = Color(0xFF24476A), modifier = Modifier.size(38.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.EmojiEvents, contentDescription = null, tint = Color(0xFFFFC857), modifier = Modifier.size(23.dp))
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                localizedUiText(currentLang, "OBJECTIFS EN COURS", "ACTIVE GOALS", "LAUFENDE ZIELE", "AKTİF HEDEFLER", "ТЕКУЩИЕ ЦЕЛИ", "当前目标", "OBIETTIVI ATTIVI"),
                                color = Color(0xFF75CEFF),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                localizedUiText(currentLang, "Objectifs à atteindre", "Goals to reach", "Zu erreichende Ziele", "Ulaşılacak hedefler", "Цели для достижения", "待完成目标", "Obiettivi da raggiungere"),
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Icon(Icons.Outlined.Star, contentDescription = null, tint = Color(0xFFFFC857))
                    }
                    Text(
                        localizedUiText(
                            currentLang,
                            "Priorités calculées depuis les données de ce profil. Les valeurs absentes ou incertaines ne sont jamais considérées comme acquises.",
                            "Priorities are calculated from this profile. Missing or uncertain values are never treated as confirmed.",
                            "Prioritäten basieren auf diesem Profil. Fehlende oder unsichere Werte gelten nicht als bestätigt.",
                            "Öncelikler bu profile göre hesaplanır. Eksik veya belirsiz değerler doğrulanmış sayılmaz.",
                            "Приоритеты рассчитаны по этому профилю. Отсутствующие и сомнительные значения не считаются подтверждёнными.",
                            "根据此档案计算优先事项。缺失或不确定的数据不会被视为已确认。"
                        , "Le priorità sono calcolate in base a questo profilo. I valori mancanti o incerti non sono mai considerati confermati."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (heroes.isNotEmpty()) {
                        val completedHeroProfiles = (heroes.size - heroesToComplete).coerceIn(0, heroes.size)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                localizedUiText(currentLang, "Profils héros complétés", "Completed hero profiles", "Vollständige Heldenprofile", "Tamamlanan kahraman profilleri", "Заполненные профили героев", "已完善英雄档案", "Profili eroi completati"),
                                color = Color(0xFFB8D7F0),
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "$completedHeroProfiles / ${heroes.size}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        LinearProgressIndicator(
                            progress = { completedHeroProfiles.toFloat() / heroes.size.toFloat() },
                            modifier = Modifier.fillMaxWidth(),
                            color = Color(0xFF35D49A),
                            trackColor = Color(0xFF24415E)
                        )
                    }
                    if (currentWardenLevel == null) {
                        Text(
                            localizedUiText(currentLang, "• Niveau du QG / prison à mesurer", "• Measure HQ / Warden Office level", "• HQ-/Gefängnisstufe erfassen", "• Karargâh / Müdürlük seviyesini ölç", "• Определить уровень штаба / тюрьмы", "• 先识别总部 / 典狱长办公室等级", "• Rileva il livello del QG / Ufficio del Direttore"),
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            localizedUiText(
                                currentLang,
                                "À faire : importer une capture du bâtiment principal pour identifier le niveau et calculer la prochaine amélioration.",
                                "Next: import a screenshot of the main building to identify its level and calculate the next upgrade.",
                                "Nächster Schritt: Screenshot des Hauptgebäudes importieren, um die Stufe und das nächste Upgrade zu ermitteln.",
                                "Sonraki adım: seviyeyi belirlemek ve sonraki yükseltmeyi hesaplamak için ana bina ekran görüntüsünü içe aktar.",
                                "Далее: импортируйте снимок главного здания, чтобы определить уровень и рассчитать улучшение.",
                                "下一步：导入主建筑截图，以识别等级并计算下一次升级。"
                            , "Prossimo passo: importa uno screenshot dell'edificio principale per identificarne il livello e calcolare il prossimo miglioramento."),
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else if (nextWardenRequirement != null) {
                        Text(
                            localizedUiText(currentLang, "• Prochain objectif bâtiment : niveau ${nextWardenRequirement.level}", "• Next building goal: level ${nextWardenRequirement.level}", "• Nächstes Gebäudeziel: Stufe ${nextWardenRequirement.level}", "• Sonraki bina hedefi: seviye ${nextWardenRequirement.level}", "• Следующая цель здания: уровень ${nextWardenRequirement.level}", "• 下一个建筑目标：等级 ${nextWardenRequirement.level}", "• Prossimo obiettivo edificio: livello ${nextWardenRequirement.level}"),
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            localizedUiText(currentLang, "Prérequis : ${nextWardenRequirement.prereqs}", "Requirements: ${nextWardenRequirement.prereqs}", "Voraussetzungen: ${nextWardenRequirement.prereqs}", "Ön koşullar: ${nextWardenRequirement.prereqs}", "Требования: ${nextWardenRequirement.prereqs}", "前置条件：${nextWardenRequirement.prereqs}", "Requisiti: ${nextWardenRequirement.prereqs}"),
                            style = MaterialTheme.typography.bodySmall
                        )
                        val requiredResources = listOf(
                            Triple("food", nextWardenRequirement.food, localizedUiText(currentLang, "Nourriture", "Food", "Nahrung", "Yiyecek", "Еда", "食物", "Cibo")),
                            Triple("wood", nextWardenRequirement.wood, localizedUiText(currentLang, "Bois", "Wood", "Holz", "Odun", "Дерево", "木材", "Legno")),
                            Triple("steel", nextWardenRequirement.steel, localizedUiText(currentLang, "Acier", "Steel", "Stahl", "Çelik", "Сталь", "钢材", "Acciaio")),
                            Triple("gasoline", nextWardenRequirement.gasoline, localizedUiText(currentLang, "Essence", "Gasoline", "Benzin", "Benzin", "Бензин", "汽油", "Benzina"))
                        ).filter { it.second > 0L }
                        requiredResources.forEach { (resourceKey, required, label) ->
                            val matchingStocks = resources.filter { resource ->
                                ResourceNameMatcher.matchesWardenCost(resource.nom, resourceKey)
                            }
                            // Different localized labels can refer to the same stock.
                            // Use a quantity only when every confirmed match agrees.
                            val confirmedQuantities = matchingStocks.mapNotNull { it.confirmedQuantity() }.distinct()
                            val available = confirmedQuantities.singleOrNull()
                            val stockUncertain = matchingStocks.any { it.incertain } ||
                                (matchingStocks.isNotEmpty() && available == null)
                            val shortage = available?.let { (required.toDouble() - it).coerceAtLeast(0.0).toLong() }
                            Text(
                                when (currentLang) {
                                    AppLanguage.FR -> "$label : requis ${required} · disponible ${available?.toLong()?.toString() ?: "à confirmer"} · manque ${shortage?.toString() ?: "inconnu"}${if (stockUncertain) " (lecture à confirmer)" else ""}"
                                    AppLanguage.EN -> "$label: required ${required} · available ${available?.toLong()?.toString() ?: "unconfirmed"} · shortfall ${shortage?.toString() ?: "unknown"}${if (stockUncertain) " (verify reading)" else ""}"
                                    AppLanguage.IT -> "$label: richiesti ${required} · disponibili ${available?.toLong()?.toString() ?: "da confermare"} · mancanti ${shortage?.toString() ?: "sconosciuti"}${if (stockUncertain) " (verifica la lettura)" else ""}"
                                    AppLanguage.DE -> "$label: benötigt ${required} · vorhanden ${available?.toLong()?.toString() ?: "unbestätigt"} · fehlend ${shortage?.toString() ?: "unbekannt"}"
                                    AppLanguage.TR -> "$label: gereken ${required} · mevcut ${available?.toLong()?.toString() ?: "doğrulanmadı"} · eksik ${shortage?.toString() ?: "bilinmiyor"}"
                                    AppLanguage.RU -> "$label: нужно ${required} · есть ${available?.toLong()?.toString() ?: "не подтверждено"} · не хватает ${shortage?.toString() ?: "неизвестно"}"
                                    AppLanguage.ZH -> "$label：需要 ${required} · 当前 ${available?.toLong()?.toString() ?: "未确认"} · 缺少 ${shortage?.toString() ?: "未知"}"
                                    AppLanguage.JA, AppLanguage.KO -> "$label: required ${required} · available ${available?.toLong()?.toString() ?: "unconfirmed"} · shortfall ${shortage?.toString() ?: "unknown"}${if (stockUncertain) " (verify reading)" else ""}"
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (!nextWardenRequirement.verified) {
                            Text(
                                localizedUiText(currentLang, "Coûts / prérequis estimés : à confirmer dans le jeu.", "Estimated costs / requirements: confirm in-game.", "Geschätzte Kosten / Voraussetzungen: im Spiel prüfen.", "Tahmini maliyetler / ön koşullar: oyunda doğrulayın.", "Расчётные затраты / требования: проверьте в игре.", "估算费用 / 前置条件：请在游戏内确认。", "Costi / requisiti stimati: verifica nel gioco."),
                                color = Color(0xFFFBBF24),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    } else if (currentWardenLevel >= 30) {
                        Text(localizedUiText(currentLang, "• Objectif bâtiment : niveau maximum actuellement référencé (30).", "• Building goal: currently documented maximum level (30).", "• Gebäudeziel: derzeit dokumentierte Höchststufe (30).", "• Bina hedefi: şu anda belgelenen en yüksek seviye (30).", "• Цель здания: максимальный уровень в текущих данных (30).", "• 建筑目标：当前资料记录的最高等级（30）。", "• Obiettivo edificio: livello massimo attualmente documentato (30)."), style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text(localizedUiText(currentLang, "• Données de prérequis manquantes pour le niveau ${(currentWardenLevel ?: 0) + 1}.", "• Requirements are not documented for level ${(currentWardenLevel ?: 0) + 1}.", "• Voraussetzungen für Stufe ${(currentWardenLevel ?: 0) + 1} fehlen.", "• ${(currentWardenLevel ?: 0) + 1}. seviye için ön koşul verisi yok.", "• Нет данных о требованиях для уровня ${(currentWardenLevel ?: 0) + 1}.", "• 缺少等级 ${(currentWardenLevel ?: 0) + 1} 的前置条件数据。", "• I requisiti per il livello ${(currentWardenLevel ?: 0) + 1} non sono documentati."), style = MaterialTheme.typography.bodySmall)
                    }
                    if (detectedBuildings.isNotEmpty()) {
                        Text(
                            localizedUiText(currentLang, "• Bâtiments détectés : ${detectedBuildings.size}", "• Buildings detected: ${detectedBuildings.size}", "• Erkannte Gebäude: ${detectedBuildings.size}", "• Algılanan binalar: ${detectedBuildings.size}", "• Обнаружено зданий: ${detectedBuildings.size}", "• 已识别建筑：${detectedBuildings.size}", "• Edifici rilevati: ${detectedBuildings.size}"),
                            fontWeight = FontWeight.SemiBold
                        )
                        detectedBuildings.take(8).forEach { building ->
                            Text(
                                "${building.nom} · ${localizedUiText(currentLang, "niveau", "level", "Stufe", "seviye", "уровень", "等级", "livello")} ${building.niveau}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(
                            localizedUiText(currentLang, "Les niveaux détectés sont issus des captures. Les objectifs maximum des autres bâtiments ne sont pas encore documentés : aucun niveau cible n’est inventé.", "Detected levels come from screenshots. Maximum targets for other buildings are not documented yet, so no target level is guessed.", "Erkannte Stufen stammen aus Screenshots. Maximalziele anderer Gebäude sind noch nicht dokumentiert; es wird kein Ziel erfunden.", "Algılanan seviyeler ekran görüntülerinden gelir. Diğer binaların maksimum hedefleri henüz belgelenmedi; hedef uydurulmaz.", "Обнаруженные уровни получены со снимков. Максимальные цели для остальных зданий пока не задокументированы; уровни не выдумываются.", "识别等级来自截图。其他建筑的最高目标尚无资料，因此不会虚构目标等级。", "I livelli rilevati provengono dagli screenshot. I livelli massimi degli altri edifici non sono ancora documentati: non vengono inventati obiettivi."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            localizedUiText(currentLang, "• Autres bâtiments : données à détecter", "• Other buildings: data not detected yet", "• Weitere Gebäude: Daten noch nicht erkannt", "• Diğer binalar: veriler henüz algılanmadı", "• Остальные здания: данные ещё не обнаружены", "• 其他建筑：尚未识别数据", "• Altri edifici: dati non ancora rilevati"),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (heroesToComplete.isNotEmpty()) {
                        Text(
                            localizedUiText(currentLang, "• Héros à compléter : ${heroesToComplete.size}", "• Heroes to complete: ${heroesToComplete.size}", "• Zu ergänzende Helden: ${heroesToComplete.size}", "• Tamamlanacak kahraman: ${heroesToComplete.size}", "• Героев для заполнения: ${heroesToComplete.size}", "• 待补全英雄：${heroesToComplete.size}", "• Eroi da completare: ${heroesToComplete.size}"),
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            heroesToComplete.take(4).joinToString(" · ") { hero ->
                                val missing = com.landsofjail.assistant.model.missingHeroProfileFields(hero)
                                "${hero.nom} (${missing.joinToString(", ")})"
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            localizedUiText(currentLang, "À faire : ouvrir Héros et compléter les champs manquants avec les captures du jeu.", "Next: open Heroes and complete missing fields using game screenshots.", "Nächster Schritt: Helden öffnen und fehlende Felder anhand von Spiel-Screenshots ergänzen.", "Sonraki adım: Kahramanlar bölümünü açıp eksik alanları oyun ekran görüntüleriyle tamamlayın.", "Далее: откройте героев и заполните пропуски по игровым снимкам.", "下一步：打开英雄页面，使用游戏截图补全缺失字段。", "Prossimo passo: apri Eroi e completa i campi mancanti usando gli screenshot del gioco."),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (resources.isEmpty()) {
                        Text(localizedUiText(currentLang, "• Inventaire à renseigner", "• Resource inventory missing", "• Ressourceninventar fehlt", "• Kaynak envanteri eksik", "• Не заполнен запас ресурсов", "• 尚未记录资源库存", "• Inventario risorse mancante"), fontWeight = FontWeight.SemiBold)
                        Text(localizedUiText(currentLang, "À faire : importer une capture de l'inventaire pour comparer tes stocks aux prochains coûts.", "Next: import an inventory screenshot to compare your stock with upcoming costs.", "Nächster Schritt: Screenshot des Inventars importieren und Bestände mit künftigen Kosten vergleichen.", "Sonraki adım: stokları sonraki maliyetlerle karşılaştırmak için envanter ekranını içe aktarın.", "Далее: импортируйте снимок запасов, чтобы сравнить их с будущими затратами.", "下一步：导入库存截图，将现有资源与后续升级费用比较。", "Prossimo passo: importa uno screenshot dell'inventario per confrontare le scorte con i costi futuri."), style = MaterialTheme.typography.bodySmall)
                    }
                    if (robots.isEmpty()) {
                        Text(localizedUiText(currentLang, "• Profil robot à renseigner", "• Robot profile missing", "• Roboterprofil fehlt", "• Robot profili eksik", "• Не заполнен профиль робота", "• 尚未记录机器人资料", "• Profilo robot mancante"), fontWeight = FontWeight.SemiBold)
                        Text(localizedUiText(currentLang, "À faire : importer les écrans du robot, de ses bonus et de ses compétences.", "Next: import the robot screens showing its bonuses and skills.", "Nächster Schritt: Screenshots des Roboters mit Boni und Fähigkeiten importieren.", "Sonraki adım: robotun bonuslarını ve becerilerini gösteren ekranları içe aktarın.", "Далее: импортируйте экраны робота, его бонусов и навыков.", "下一步：导入机器人、加成和技能页面。", "Prossimo passo: importa le schermate del robot che mostrano bonus e abilità."), style = MaterialTheme.typography.bodySmall)
                    }
                    if (heroesToComplete.isEmpty() && resources.isNotEmpty() && robots.isNotEmpty() && currentWardenLevel != null) {
                        Text(localizedUiText(currentLang, "Les principales données du profil sont renseignées. Consulte Événements et Conseils pour définir tes prochains objectifs tactiques.", "The main profile data is complete. Check Events and Advice to set your next tactical goals.", "Die wichtigsten Profildaten sind erfasst. Prüfe Ereignisse und Tipps für deine nächsten taktischen Ziele.", "Profilin temel verileri tamamlandı. Sonraki taktik hedefler için Etkinlikler ve Tavsiyeler'e bakın.", "Основные данные профиля заполнены. Откройте события и советы, чтобы определить следующие тактические цели.", "主要档案数据已填写。请查看活动和建议，制定下一步战术目标。", "I dati principali del profilo sono completi. Controlla Eventi e Consigli per definire i prossimi obiettivi tattici."), color = Color(0xFF34D399), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        // Résumé du compte
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        localizedAppText("Puissance : ${currentPower?.puissanceTotaleTexte ?: "Non mesurée"}"),
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!currentPower?.niveauPrisonOuQG.isNullOrBlank()) {
                        Text(
                            localizedUiText(
                                LocalAssistantLanguage.current,
                                "Prison / QG", "Prison / HQ", "Gefängnis / HQ",
                                "Cezaevi / HQ", "Тюрьма / Штаб", "监狱 / 总部", "Prigione / QG"
                            ) + " : ${currentPower?.niveauPrisonOuQG}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (!currentPower?.niveauLaboratoireForticlad.isNullOrBlank()) {
                        Text(
                            localizedUiText(
                                LocalAssistantLanguage.current,
                                "Laboratoire Forticlad", "Forticlad Lab", "Forticlad-Labor",
                                "Forticlad Laboratuvarı", "Лаборатория Forticlad", "Forticlad 实验室", "Laboratorio Forticlad"
                            ) + " : ${currentPower?.niveauLaboratoireForticlad}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (currentPower?.incertain == true) {
                        Text(
                            localizedAppText("Incertain : ${currentPower.raisonIncertitude ?: "lecture partielle"}"),
                            color = Color(0xFFFBBF24),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Text(localizedAppText(localizedAppText("Héros suivis : $heroesCount · Ressources : $resourcesCount")))
                }
            }
        }

        item {
            Text(localizedAppText(localizedAppText("Rôle du joueur")), fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            PlayerRole.entries.forEach { role ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { onSelectRole(role) }
                ) {
                    RadioButton(selected = role == playerRole, onClick = { onSelectRole(role) })
                    Column {
                        Text(role.labelFor(currentLang), fontWeight = FontWeight.Medium)
                        Text(role.descriptionFor(currentLang), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}


private fun localizedHeroClassName(language: AppLanguage, rawClass: String?): String {
    val key = rawClass.orEmpty().trim().lowercase()
    val index = when (key) {
        "shieldbearer", "shieldbearers", "shield bearer", "shield bearers", "déflecteur", "déflecteurs" -> 0
        "bomber", "bombers", "bombardier", "bombardiers" -> 1
        "shooter", "shooters", "tireur", "tireurs" -> 2
        else -> return rawClass.orEmpty()
    }
    return when (language) {
        AppLanguage.FR -> listOf("Déflecteur", "Bombardier", "Tireur")[index]
        AppLanguage.EN -> listOf("Shieldbearer", "Bomber", "Shooter")[index]
        AppLanguage.JA, AppLanguage.KO -> listOf("Shieldbearer", "Bomber", "Shooter")[index]
        AppLanguage.DE -> listOf("Schildträger", "Bomber", "Schütze")[index]
        AppLanguage.TR -> listOf("Kalkanlı", "Bombacı", "Nişancı")[index]
        AppLanguage.RU -> listOf("Щитоносец", "Бомбардировщик", "Стрелок")[index]
        AppLanguage.ZH -> listOf("盾卫", "轰炸兵", "射手")[index]
        AppLanguage.IT -> listOf("Difensore", "Bombardiere", "Tiratore")[index]
    }
}

@Composable
private fun HeroPortraitFallback(typeTroupe: String?) {
    val classIcon = when (typeTroupe) {
        "Shieldbearer" -> "🛡️"
        "Shooter" -> "🎯"
        "Bomber" -> "💥"
        else -> "⭐"
    }
    Box(
        modifier = Modifier.size(58.dp).clip(RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(classIcon, fontSize = 28.sp)
    }
}

@Composable
private fun HeroesScreen(
    language: AppLanguage,
    heroes: List<HeroRecord>,
    onAddHero: (HeroCatalogEntry) -> HeroRecord,
    onUpdateHero: (HeroRecord, HeroRecord) -> Unit
) {
    val uriHandler = LocalUriHandler.current
    var editingHero by remember { mutableStateOf<HeroRecord?>(null) }
    var search by remember { mutableStateOf("") }
    var selectedClass by remember { mutableStateOf("Tous") }
    var expandedHeroName by remember { mutableStateOf<String?>(null) }
    val profileByName = remember(heroes) { heroes.associateBy { it.nom.trim().lowercase() } }
    val verifiedHeroes = heroes.count { hero ->
        !hero.niveauTexte.isBlank() && !hero.etoiles.isNullOrBlank() &&
            !hero.puissanceHero.isNullOrBlank() && hero.competences.isNotEmpty()
    }
    val heroesToComplete = heroes.count { hero ->
        hero.niveauTexte.isBlank() || hero.etoiles.isNullOrBlank() ||
            hero.puissanceHero.isNullOrBlank() || hero.competences.isEmpty()
    }
    val visibleHeroes = remember(search, selectedClass, heroes) {
        HeroCatalog.entries.filter { entry ->
            (search.isBlank() || entry.nom.contains(search.trim(), ignoreCase = true)) &&
                (selectedClass == "Tous" || entry.typeTroupe == selectedClass)
        }.sortedByDescending { entry -> profileByName.containsKey(entry.nom.trim().lowercase()) }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(localizedUiText(language, "Catalogue des héros", "Hero catalogue", "Heldenkatalog", "Kahraman kataloğu", "Каталог героев", "英雄目录", "Catalogo eroi"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    localizedAppText("${HeroCatalog.entries.size} héros référencés · ${heroes.size} héros suivis sur ton compte"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(localizedUiText(language, "Progression de ton profil héros", "Hero profile progress", "Fortschritt deines Heldenprofils", "Kahraman profil ilerlemesi", "Прогресс профиля героев", "英雄档案进度", "Progressi del profilo eroi"), fontWeight = FontWeight.SemiBold)
                        Text(localizedAppText(localizedAppText("$verifiedHeroes profil(s) suffisamment renseigné(s) · $heroesToComplete à compléter")))
                        LinearProgressIndicator(
                            progress = { if (heroes.isEmpty()) 0f else verifiedHeroes.toFloat() / heroes.size.toFloat() },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            localizedAppText("Pour obtenir des conseils fiables, renseigne niveau, étoiles, puissance et compétences War / Arrest / Équipement. Les champs absents ne sont jamais devinés."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text(localizedUiText(language, "Rechercher un héros", "Search heroes", "Helden suchen", "Kahraman ara", "Поиск героев", "搜索英雄", "Cerca eroi")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val classFilters = listOf(
                    "Tous" to localizedUiText(language, "Tous", "All", "Alle", "Tümü", "Все", "全部", "Tutti"),
                    "Shieldbearer" to localizedHeroClassName(language, "Shieldbearer"),
                    "Shooter" to localizedHeroClassName(language, "Shooter"),
                    "Bomber" to localizedHeroClassName(language, "Bomber")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(classFilters) { (troopClass, label) ->
                        FilterChip(
                            selected = selectedClass == troopClass,
                            onClick = { selectedClass = troopClass },
                            label = { Text(label) }
                        )
                    }
                }
                Text(
                    localizedAppText("Les données du catalogue sont des références communautaires. Seules les valeurs détectées sur tes captures décrivent ton compte."),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFBBF24)
                )
            }
        }
        item {
            Text(
                localizedUiText(language, "Profils détectés en priorité · Catalogue complet ensuite", "Detected profiles first · Full catalogue below", "Erkannte Profile zuerst · Vollständiger Katalog darunter", "Önce algılanan profiller · Ardından tam katalog", "Сначала обнаруженные профили · Затем полный каталог", "优先显示已识别档案 · 下方为完整目录", "Prima i profili rilevati · Catalogo completo sotto"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        items(visibleHeroes, key = { it.nom }) { entry ->
            val hero = profileByName[entry.nom.trim().lowercase()]
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!entry.portraitUrl.isNullOrBlank()) {
                            SubcomposeAsyncImage(
                                model = entry.portraitUrl,
                                contentDescription = "Portrait de ${entry.nom}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(58.dp).clip(RoundedCornerShape(10.dp)),
                                loading = { HeroPortraitFallback(entry.typeTroupe) },
                                error = { HeroPortraitFallback(entry.typeTroupe) },
                                success = { SubcomposeAsyncImageContent() }
                            )
                        } else {
                            HeroPortraitFallback(entry.typeTroupe)
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(entry.nom, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (hero != null) localizedUiText(language, "Profil détecté", "Profile detected", "Profil erkannt", "Profil algılandı", "Профиль обнаружен", "已识别档案", "Profilo rilevato") else localizedUiText(language, "Catalogue", "Catalogue", "Katalog", "Katalog", "Каталог", "目录", "Catalogo"),
                                color = if (hero != null) Color(0xFF34D399) else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    Text(
                        localizedAppText("${entry.rarete} · ${entry.saison} · ${localizedHeroClassName(language, entry.typeTroupe)}"),
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (hero != null) {
                        Text(
                            listOfNotNull(
                                hero.niveauTexte.takeIf { it.isNotBlank() },
                                hero.etoiles,
                                hero.puissanceHero?.let { "Puissance $it" }
                            ).joinToString(" · "),
                            fontWeight = FontWeight.Medium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { editingHero = hero }) {
                                Text(localizedUiText(language, "Modifier mon héros", "Edit my hero", "Meinen Helden bearbeiten", "Kahramanımı düzenle", "Изменить героя", "编辑我的英雄", "Modifica il mio eroe"))
                            }
                            TextButton(onClick = { expandedHeroName = if (expandedHeroName == entry.nom) null else entry.nom }) {
                                Text(if (expandedHeroName == entry.nom) localizedAppText(localizedAppText("Masquer la fiche")) else localizedAppText(localizedAppText("Fiche complète")))
                            }
                        }
                        if (!hero.rarete.isNullOrBlank() && !hero.rarete.equals(entry.rarete, true)) {
                            Text(localizedAppText(localizedAppText("Rareté lue sur capture : ${hero.rarete}")), style = MaterialTheme.typography.bodySmall)
                        }
                        if (hero.incertain) {
                            Text(
                                localizedAppText("À vérifier : ${hero.raisonIncertitude ?: "données de capture incomplètes"}"),
                                color = Color(0xFFFBBF24),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (hero.champsIncertains.isNotEmpty()) {
                            val fieldLabels = hero.champsIncertains.map { field ->
                                when (field.lowercase()) {
                                    "niveau" -> "niveau"
                                    "rarete" -> "rareté"
                                    "etoiles" -> "étoiles"
                                    "rolehero" -> "rôle"
                                    "puissancehero" -> "puissance"
                                    else -> field
                                }
                            }
                            Text(
                                localizedAppText("Champs précis à vérifier : ${fieldLabels.joinToString(" · ")}"),
                                color = Color(0xFFFBBF24),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        hero.competences.forEach { skill ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(
                                    imageVector = if (skill.type.equals("equipment", true)) {
                                        Icons.Outlined.Shield
                                    } else {
                                        Icons.Outlined.AutoAwesome
                                    },
                                    contentDescription = if (skill.type.equals("equipment", true)) {
                                        localizedUiText(language, "Équipement exclusif", "Exclusive equipment", "Exklusive Ausrüstung", "Özel ekipman", "Эксклюзивное снаряжение", "专属装备", "Equipaggiamento esclusivo")
                                    } else {
                                        localizedUiText(language, "Compétence", "Skill", "Fähigkeit", "Beceri", "Навык", "技能", "Abilità")
                                    },
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    localizedAppText("${when (skill.type.lowercase()) { "war" -> "War"; "arrest" -> "Arrest"; "equipment" -> "Équipement exclusif"; else -> "Type à confirmer" }} — ${skill.nom} (${skill.niveau})${if (skill.incertain) " · Incertain" else ""}"),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (!skill.description.isNullOrBlank()) {
                                Text(skill.description, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    } else {
                        Text(localizedAppText(localizedAppText("Niveau, étoiles et compétences personnels : à scanner ou saisir depuis le jeu.")), style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { editingHero = onAddHero(entry) }) {
                            Text(localizedUiText(language, "Ajouter à mon profil", "Add to my profile", "Zu meinem Profil hinzufügen", "Profilime ekle", "Добавить в профиль", "添加到我的档案", "Aggiungi al mio profilo"))
                        }
                        TextButton(onClick = { expandedHeroName = if (expandedHeroName == entry.nom) null else entry.nom }) {
                            Text(if (expandedHeroName == entry.nom) localizedAppText(localizedAppText("Masquer la fiche")) else localizedAppText(localizedAppText("Voir la fiche complète")))
                        }
                    }
                    if (expandedHeroName == entry.nom) {
                        HorizontalDivider()
                        Text(localizedAppText(localizedAppText("Fiche de référence")), fontWeight = FontWeight.SemiBold)
                        Text(localizedAppText(localizedAppText("Rareté : ${entry.rarete} · Saison : ${entry.saison} · Classe : ${localizedHeroClassName(language, entry.typeTroupe)}")))
                        Text(localizedAppText(localizedAppText("Source : ${entry.sourceNiveau}")))
                        entry.usageWarObserve?.let { Text(localizedAppText(localizedAppText("Spécialité observée : $it"))) }
                        if (hero == null || hero.competences.isEmpty()) {
                            Text(
                                localizedAppText("Compétences personnelles non renseignées. Scanne les pages de compétences de ce héros pour obtenir ses effets et niveaux réels."),
                                color = Color(0xFFFBBF24),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        hero?.competences?.forEach { skill ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (skill.type.equals("equipment", true)) Icons.Outlined.Shield else Icons.Outlined.AutoAwesome,
                                            contentDescription = if (skill.type.equals("equipment", true)) {
                                                localizedUiText(language, "Équipement exclusif", "Exclusive equipment", "Exklusive Ausrüstung", "Özel ekipman", "Эксклюзивное снаряжение", "专属装备", "Equipaggiamento esclusivo")
                                            } else {
                                                localizedUiText(language, "Compétence", "Skill", "Fähigkeit", "Beceri", "Навык", "技能", "Abilità")
                                            },
                                            modifier = Modifier.size(20.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            localizedAppText("${skill.type.uppercase()} · ${skill.nom} · Niv. ${skill.niveau}"),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Text(skill.description ?: localizedAppText(localizedAppText("Description non disponible")), style = MaterialTheme.typography.bodySmall)
                                    if (skill.incertain) Text(localizedAppText(localizedAppText("À vérifier")), color = Color(0xFFFBBF24), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        TextButton(onClick = { uriHandler.openUri(entry.sourceUrl) }) {
                            Text(localizedAppText(localizedAppText("Consulter la source du catalogue")))
                        }
                    }
                    entry.usageWarObserve?.let {
                        Text(localizedAppText(localizedAppText("War / équipement observé : $it")), style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        if (entry.sourceNiveau == "Observé en jeu") "Référence : LOJ XLab · données observées en jeu"
                        else "Référence : LOJ Strats / Wiki · à confirmer dans ton jeu",
                        color = if (entry.sourceNiveau == "Observé en jeu") Color(0xFF34D399) else Color(0xFFFBBF24),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
        if (visibleHeroes.isEmpty()) {
            item {
                Text(localizedUiText(language, "Aucun héros ne correspond à cette recherche.", "No heroes match this search.", "Keine Helden entsprechen dieser Suche.", "Bu aramayla eşleşen kahraman yok.", "Герои не найдены.", "没有符合此搜索的英雄。", "Nessun eroe corrisponde a questa ricerca."))
            }
        }
        val detectedOutsideCatalog = heroes.filter { detected ->
            HeroCatalog.entries.none { it.nom.equals(detected.nom, ignoreCase = true) }
        }
        if (detectedOutsideCatalog.isNotEmpty()) {
            item { Text(localizedAppText(localizedAppText("Autres héros détectés")), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(detectedOutsideCatalog, key = { "detected-" + it.nom }) { hero ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(hero.nom, fontWeight = FontWeight.SemiBold)
                        Text(listOfNotNull(hero.niveauTexte.takeIf { it.isNotBlank() }, hero.etoiles, hero.puissanceHero).joinToString(" · "))
                        TextButton(onClick = { editingHero = hero }) { Text(localizedAppText(localizedAppText("Modifier les données détectées"))) }
                    }
                }
            }
        }
    }
    editingHero?.let { original ->
        HeroEditDialog(
            hero = original,
            onDismiss = { editingHero = null },
            onSave = { updated ->
                onUpdateHero(original, updated)
                editingHero = null
            }
        )
    }
}


@Composable
private fun RobotsScreen(
    language: AppLanguage,
    profileId: String,
    robots: List<RobotRecord>,
    onSaveRobots: (List<RobotRecord>) -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            RobotsProfileSection(
                language = language,
                profileId = profileId,
                robots = robots,
                onSaveRobots = onSaveRobots
            )
        }
    }
}

@Composable
private fun RobotsProfileSection(
    language: AppLanguage,
    profileId: String,
    robots: List<RobotRecord>,
    onSaveRobots: (List<RobotRecord>) -> Unit
) {
    var robotName by remember(profileId) { mutableStateOf("") }
    var robotLevel by remember(profileId) { mutableStateOf("") }
    var robotRarity by remember(profileId) { mutableStateOf("") }
    var robotPower by remember(profileId) { mutableStateOf("") }
    var robotBonus by remember(profileId) { mutableStateOf("") }
    var robotSkills by remember(profileId) { mutableStateOf("") }
    var robotPortraitUri by remember(profileId) { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val robotPortraitPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            robotPortraitUri = uri.toString()
        }
    }
    var editingRobotId by remember(profileId) { mutableStateOf<String?>(null) }
    var robotFormError by remember(profileId) { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            localizedUiText(language, "Robots de ton profil", "Your profile robots", "Roboter deines Profils", "Profil robotların", "Роботы профиля", "个人档案机器人", "Robot del tuo profilo"),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            localizedUiText(language, "Mon inventaire de robots", "My robot inventory", "Mein Roboterbestand", "Robot envanterim", "Мой список роботов", "我的机器人库存", "Il mio inventario di robot"),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            localizedUiText(language, "Ces fiches reprennent uniquement les données de ton profil. Les conseils du catalogue sont affichés séparément.", "These cards show only your profile data. Catalogue recommendations are kept separate.", "Diese Karten zeigen nur deine Profildaten. Katalogempfehlungen werden getrennt angezeigt.", "Bu kartlar yalnızca profil verilerini gösterir. Katalog önerileri ayrı tutulur.", "В этих карточках указаны только данные вашего профиля. Советы каталога отображаются отдельно.", "这些卡片仅显示个人档案数据。目录建议会单独显示。", "Queste schede mostrano solo i dati del tuo profilo. I consigli del catalogo sono separati."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick = { robotPortraitPicker.launch(arrayOf("image/*")) }) {
            Text(localizedUiText(language, "Choisir un portrait depuis la galerie", "Choose a portrait from gallery", "Porträt aus Galerie wählen", "Galeriden portre seç", "Выбрать портрет из галереи", "从图库选择头像", "Scegli un ritratto dalla galleria"))
        }
        if (!robotPortraitUri.isNullOrBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AsyncImage(model = Uri.parse(robotPortraitUri.orEmpty()), contentDescription = robotName.ifBlank { "Robot" }, modifier = Modifier.size(48.dp), contentScale = ContentScale.Crop)
                TextButton(onClick = { robotPortraitUri = "" }) {
                    Text(localizedUiText(language, "Retirer le portrait", "Remove portrait", "Porträt entfernen", "Portreyi kaldır", "Удалить портрет", "移除头像", "Rimuovi ritratto"))
                }
            }
        }
        val capturedRobots = robots.filter { it.source != "saisie_manuel" }
        val manuallyAddedRobots = robots.filter { it.source == "saisie_manuel" }
        if (robots.isEmpty()) {
            Text(resourceUiText(language, "no_robot"), style = MaterialTheme.typography.bodySmall)
        } else {
            listOf(
                localizedUiText(language, "Détectés depuis le jeu", "Detected from the game", "Im Spiel erkannt", "Oyunda algılandı", "Обнаружены в игре", "游戏中识别", "Rilevati nel gioco") to capturedRobots,
                localizedUiText(language, "Ajoutés manuellement", "Added manually", "Manuell hinzugefügt", "Manuel eklendi", "Добавлены вручную", "手动添加", "Aggiunti manualmente") to manuallyAddedRobots
            ).forEach { (groupTitle, groupRobots) ->
                if (groupRobots.isNotEmpty()) {
                    Text(groupTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    groupRobots.forEach { robot ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (robot.portraitUri.isNotBlank()) {
                                AsyncImage(
                                    model = Uri.parse(robot.portraitUri),
                                    contentDescription = robot.nom,
                                    modifier = Modifier.size(56.dp),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Text("🤖", fontSize = 28.sp)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(robot.nom, fontWeight = FontWeight.SemiBold)
                                if (robot.niveau.isNotBlank()) Text("Niv. ${robot.niveau}", style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = {
                                editingRobotId = robot.id
                                robotFormError = null
                                robotName = robot.nom
                                robotLevel = robot.niveau
                                robotRarity = robot.rarete
                                robotPower = robot.puissance
                                robotBonus = robot.bonus
                                robotSkills = robot.competences
                                robotPortraitUri = robot.portraitUri
                            }) {
                                Text(localizedUiText(language, "Modifier", "Edit", "Bearbeiten", "Düzenle", "Изменить", "编辑", "Modifica"))
                            }
                            TextButton(onClick = {
                                onSaveRobots(removeRobotRecordById(robots, robot.id))
                                if (editingRobotId == robot.id) {
                                    editingRobotId = null
                                    robotFormError = null
                                    robotName = ""; robotLevel = ""; robotRarity = ""
                                    robotPower = ""; robotBonus = ""; robotSkills = ""
                                    robotPortraitUri = null
                                }
                            }) {
                                Text(resourceUiText(language, "remove"))
                            }
                        }
                        val meta = listOf(robot.rarete, robot.puissance.takeIf { it.isNotBlank() }?.let { "Puissance $it" }).filterNotNull()
                        if (meta.isNotEmpty()) Text(meta.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                        if (robot.bonus.isNotBlank()) Text("Bonus : ${robot.bonus}", style = MaterialTheme.typography.bodySmall)
                        if (robot.competences.isNotBlank()) Text("Compétences : ${robot.competences}", style = MaterialTheme.typography.bodySmall)
                        val missingRobotFields = buildList {
                            if (robot.niveau.isBlank()) add(localizedUiText(language, "niveau", "level", "Stufe", "seviye", "уровень", "等级", "livello"))
                            if (robot.rarete.isBlank()) add(localizedUiText(language, "rareté", "rarity", "Seltenheit", "nadirlik", "редкость", "稀有度", "rarità"))
                            if (robot.puissance.isBlank()) add(localizedUiText(language, "puissance", "power", "Kampfkraft", "güç", "мощь", "战力", "potenza"))
                            if (robot.bonus.isBlank()) add(localizedUiText(language, "bonus", "bonuses", "Boni", "bonuslar", "бонусы", "加成", "bonus"))
                            if (robot.competences.isBlank()) add(localizedUiText(language, "compétences", "skills", "Fähigkeiten", "beceriler", "навыки", "技能", "abilità"))
                        }
                        if (missingRobotFields.isNotEmpty()) {
                            Text(
                                localizedUiText(
                                    language,
                                    "À compléter : ${missingRobotFields.joinToString(" · ")}",
                                    "Missing: ${missingRobotFields.joinToString(" · ")}",
                                    "Fehlt: ${missingRobotFields.joinToString(" · ")}",
                                    "Eksik: ${missingRobotFields.joinToString(" · ")}",
                                    "Не заполнено: ${missingRobotFields.joinToString(" · ")}",
                                    "待补充：${missingRobotFields.joinToString(" · ")}",
                                    "Da completare: ${missingRobotFields.joinToString(" · ")}"
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        RobotCatalog.find(robot.nom)?.let { reference ->
                            val referenceDetails = listOfNotNull(
                                reference.troopType.takeIf { it.isNotBlank() },
                                reference.recommendedLevel.takeIf { it.isNotBlank() }?.let { "Conseil niv. $it" },
                                reference.mode.takeIf { it.isNotBlank() }
                            )
                            if (referenceDetails.isNotEmpty()) {
                                Text(
                                    localizedUiText(language, "Référence : ", "Reference: ", "Referenz: ", "Referans: ", "Справка: ", "参考：", "Riferimento: ") + referenceDetails.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (reference.maxWarSkill.isNotBlank()) Text("Conseil War : ${reference.maxWarSkill}", style = MaterialTheme.typography.bodySmall)
                            if (reference.maxPilotSkill.isNotBlank()) Text("Conseil Pilot : ${reference.maxPilotSkill}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (robot.incertain) Text(
                            localizedUiText(language, "Données à vérifier sur l’écran du jeu.", "Data must be checked against the game screen.", "Daten müssen im Spiel überprüft werden.", "Veriler oyun ekranında doğrulanmalı.", "Данные нужно сверить с экраном игры.", "数据需要与游戏画面核对。", "I dati devono essere verificati nel gioco."),
                            color = Color(0xFFFBBF24),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                    }
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(resourceUiText(language, "robot_inventory"), fontWeight = FontWeight.Bold)
                Text(
                    localizedUiText(language,
                        "Les robots disposent maintenant de leur propre onglet. Renseigne les bonus tels qu’ils apparaissent en jeu ; aucune statistique n’est devinée.",
                        "Robots now have their own tab. Enter bonuses exactly as shown in game; no statistics are guessed.",
                        "Roboter haben jetzt einen eigenen Tab. Trage Boni wie im Spiel ein; Werte werden nicht erraten.",
                        "Robotların artık ayrı bir sekmesi var. Bonusları oyunda göründüğü gibi gir; hiçbir istatistik tahmin edilmez.",
                        "У роботов теперь отдельная вкладка. Вводите бонусы точно как в игре; характеристики не додумываются.",
                        "机器人现在有独立标签页。请按游戏显示填写加成，不会猜测任何数据。",
                        "I robot ora hanno una scheda dedicata. Inserisci i bonus come appaiono nel gioco; nessuna statistica viene inventata."),
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(robotName, { robotName = it; robotFormError = null }, label = { Text(resourceUiText(language, "robot_name")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(robotLevel, { robotLevel = it }, label = { Text(resourceUiText(language, "level")) }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(robotRarity, { robotRarity = it }, label = { Text(resourceUiText(language, "rarity_stars")) }, modifier = Modifier.weight(1f), singleLine = true)
                }
                OutlinedTextField(robotPower, { robotPower = it }, label = { Text(resourceUiText(language, "power_optional")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(robotBonus, { robotBonus = it }, label = { Text(resourceUiText(language, "active_bonuses")) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                OutlinedTextField(robotSkills, { robotSkills = it }, label = { Text(resourceUiText(language, "skills_effects")) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                Button(
                    enabled = robotName.isNotBlank(),
                    onClick = {
                        val now = Instant.now().toString()
                        val normalizedName = robotName.trim()
                        if (editingRobotId != null && findRobotIdentityMatch(robots, normalizedName, editingRobotId) != null) {
                            robotFormError = localizedUiText(language,
                                "Ce nom est déjà utilisé par un autre robot. Choisis un autre nom pour éviter d’écraser sa fiche.",
                                "Another robot already uses this name. Choose a different name to avoid overwriting its profile.",
                                "Ein anderer Roboter verwendet diesen Namen. Wähle einen anderen Namen, um sein Profil nicht zu überschreiben.",
                                "Bu adı başka bir robot kullanıyor. Profilinin üzerine yazmamak için farklı bir ad seç.",
                                "Это имя уже используется другим роботом. Выберите другое, чтобы не перезаписать его профиль.",
                                "另一个机器人已使用此名称。请更换名称，以免覆盖其档案。",
                                "Un altro robot usa già questo nome. Scegline uno diverso per non sovrascrivere la sua scheda.")
                            return@Button
                        }
                        robotFormError = null
                        val previous = robots.firstOrNull { it.id == editingRobotId }
                            ?: findRobotIdentityMatch(robots, normalizedName)
                        val fieldsToCheck = when {
                            previous == null -> setOf("niveau", "rarete", "bonus", "competences", "puissance")
                            previous.incertain && previous.champsIncertains.isEmpty() ->
                                setOf("niveau", "rarete", "bonus", "competences", "puissance")
                            else -> previous.champsIncertains.map { it.lowercase() }.toSet()
                        }
                        val remaining = fieldsToCheck.filter { field ->
                            when (field) {
                                "niveau" -> robotLevel.isBlank()
                                "rarete" -> robotRarity.isBlank()
                                "bonus" -> robotBonus.isBlank()
                                "competences" -> robotSkills.isBlank()
                                "puissance" -> robotPower.isBlank()
                                else -> true
                            }
                        }
                        val updated = RobotRecord(
                            id = previous?.id ?: UUID.randomUUID().toString(),
                            nom = normalizedName,
                            niveau = robotLevel.trim().ifBlank { previous?.niveau.orEmpty() },
                            rarete = robotRarity.trim().ifBlank { previous?.rarete.orEmpty() },
                            bonus = robotBonus.trim().ifBlank { previous?.bonus.orEmpty() },
                            competences = robotSkills.trim().ifBlank { previous?.competences.orEmpty() },
                            puissance = robotPower.trim().ifBlank { previous?.puissance.orEmpty() },
                            champsIncertains = remaining,
                            incertain = remaining.isNotEmpty(),
                            raisonIncertitude = if (remaining.isNotEmpty()) "Certains champs du robot restent à vérifier." else null,
                            source = "saisie_manuel",
                            updatedAtIso = now,
                            portraitUri = robotPortraitUri ?: previous?.portraitUri.orEmpty()
                        )
                        onSaveRobots(robots.filterNot {
                            it.id == previous?.id || it.nom.equals(normalizedName, ignoreCase = true)
                        } + updated)
                        editingRobotId = null
                        robotFormError = null
                        robotName = ""; robotLevel = ""; robotRarity = ""
                        robotPower = ""; robotBonus = ""; robotSkills = ""; robotPortraitUri = null
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (editingRobotId == null) resourceUiText(language, "save_robot") else
                        localizedUiText(language, "Enregistrer les modifications", "Save changes", "Änderungen speichern", "Değişiklikleri kaydet", "Сохранить изменения", "保存修改", "Salva modifiche"))
                }
                robotFormError?.let { Text(it, color = Color(0xFFFCA5A5), style = MaterialTheme.typography.bodySmall) }
                if (editingRobotId != null) {
                    TextButton(onClick = {
                        editingRobotId = null
                        robotFormError = null
                        robotName = ""; robotLevel = ""; robotRarity = ""
                        robotPower = ""; robotBonus = ""; robotSkills = ""; robotPortraitUri = null
                    }) {
                        Text(localizedUiText(language, "Annuler la modification", "Cancel editing", "Bearbeitung abbrechen", "Düzenlemeyi iptal et", "Отменить редактирование", "取消编辑", "Annulla modifica"))
                    }
                }
            }
        }
        Text(
            localizedUiText(language, "Référentiel des robots", "Robot reference", "Roboter-Referenz", "Robot referansı", "Справочник роботов", "机器人参考目录", "Catalogo robot"),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            localizedUiText(language,
                "Les niveaux et compétences indiqués sont des recommandations communautaires, pas tes données personnelles. Sélectionne un robot pour renseigner son nom ; consulte ses conseils séparément.",
                "Listed levels are community recommendations, not your actual level. Select a robot to prefill its name and documented bonuses.",
                "Die angegebenen Stufen sind Community-Empfehlungen, nicht dein tatsächlicher Stand. Wähle einen Roboter, um Namen und dokumentierte Boni zu übernehmen.",
                "Listelenen seviyeler topluluk önerisidir, gerçek seviyen değildir. Adı ve belgelenmiş bonusları doldurmak için robot seç.",
                "Указанные уровни — рекомендации сообщества, а не ваш реальный уровень. Выберите робота, чтобы подставить имя и известные бонусы.",
                "所列等级是社区建议，并非你的实际等级。选择机器人可预填名称和已有记录的加成。",
                "I livelli indicati sono consigli della community, non il tuo livello reale. Seleziona un robot per compilare nome e bonus documentati."),
            style = MaterialTheme.typography.bodySmall
        )
        RobotCatalog.entries.forEach { entry ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(entry.name, fontWeight = FontWeight.SemiBold)
                        val recommendation = listOfNotNull(
                            entry.troopType,
                            entry.recommendedLevel.takeIf { it.isNotBlank() }?.let {
                                localizedUiText(language, "Conseil niv. $it", "Suggested Lv. $it", "Empf. Stufe $it", "Öneri Sv. $it", "Совет ур. $it", "建议等级 $it", "Consiglio liv. $it")
                            },
                            entry.mode.takeIf { it.isNotBlank() }
                        ).joinToString(" · ")
                        if (recommendation.isNotBlank()) Text(recommendation, style = MaterialTheme.typography.bodySmall)
                        if (entry.maxWarSkill.isNotBlank()) Text("War: ${entry.maxWarSkill}", style = MaterialTheme.typography.bodySmall)
                        if (entry.maxPilotSkill.isNotBlank()) Text("Pilot: ${entry.maxPilotSkill}", style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = {
                        // Le catalogue décrit des recommandations, pas les statistiques possédées.
                        // Ne jamais copier ses valeurs dans la fiche personnelle du joueur.
                        robotName = entry.name
                    }) {
                        Text(localizedUiText(language, "Choisir", "Select", "Wählen", "Seç", "Выбрать", "选择", "Scegli"))
                    }
                }
            }
        }

    }
}

@Composable
private fun HeroEditDialog(
    hero: HeroRecord,
    onDismiss: () -> Unit,
    onSave: (HeroRecord) -> Unit
) {
    var name by remember(hero) { mutableStateOf(hero.nom) }
    var level by remember(hero) { mutableStateOf(hero.niveauTexte.ifBlank { hero.niveau?.toString().orEmpty() }) }
    var rarity by remember(hero) { mutableStateOf(hero.rarete.orEmpty()) }
    var stars by remember(hero) { mutableStateOf(hero.etoiles.orEmpty()) }
    var power by remember(hero) { mutableStateOf(hero.puissanceHero.orEmpty()) }
    var skills by remember(hero) {
        mutableStateOf(hero.competences.joinToString("\n") { it.type + " | " + it.nom + " | " + it.niveau + " | " + it.description.orEmpty() })
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(localizedAppText(localizedAppText("Corriger le héros détecté"))) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(localizedAppText(localizedAppText("Nom du héros"))) }, singleLine = true)
                OutlinedTextField(level, { level = it }, label = { Text(localizedAppText(localizedAppText("Niveau"))) }, singleLine = true)
                OutlinedTextField(rarity, { rarity = it }, label = { Text(localizedAppText(localizedAppText("Rareté"))) }, singleLine = true)
                OutlinedTextField(stars, { stars = it }, label = { Text(localizedAppText(localizedAppText("Étoiles"))) }, singleLine = true)
                OutlinedTextField(power, { power = it }, label = { Text(localizedAppText(localizedAppText("Puissance"))) }, singleLine = true)
                OutlinedTextField(
                    skills,
                    { skills = it },
                    label = { Text(localizedAppText(localizedAppText("Compétences : type | nom | niveau | description (war / arrest / equipment / inconnu)"))) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(localizedAppText(localizedAppText("Les corrections manuelles remplacent les valeurs incertaines de la capture.")), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val oldSkills = hero.competences.associateBy { it.nom.trim().lowercase() }
                    val correctedSkills = skills.lines().mapNotNull { line ->
                        val parts = line.split("|", limit = 4).map { it.trim() }
                        val explicitType = parts.getOrNull(0)?.lowercase()?.takeIf {
                            it in setOf("war", "arrest", "equipment", "inconnu")
                        }
                        val skillName = if (explicitType != null) parts.getOrNull(1).orEmpty() else parts.getOrNull(0).orEmpty()
                        val levelIndex = if (explicitType != null) 2 else 1
                        val descriptionIndex = if (explicitType != null) 3 else 2
                        if (skillName.isBlank()) null else {
                            val previous = oldSkills[skillName.lowercase()]
                            HeroSkill(
                                nom = skillName,
                                niveau = parts.getOrNull(levelIndex)?.takeIf { it.isNotBlank() } ?: previous?.niveau.orEmpty(),
                                description = parts.getOrNull(descriptionIndex)?.takeIf { it.isNotBlank() } ?: previous?.description,
                                type = explicitType ?: previous?.type ?: "inconnu",
                                incertain = false
                            )
                        }
                    }
                    val fieldsToCheck = if (hero.incertain && hero.champsIncertains.isEmpty()) {
                        listOf("niveau", "rarete", "etoiles", "roleHero", "puissanceHero")
                    } else hero.champsIncertains
                    val remainingUncertainFields = fieldsToCheck.filter { field ->
                        when (field.lowercase()) {
                            "niveau" -> level.isBlank()
                            "rarete" -> rarity.isBlank()
                            "etoiles" -> stars.isBlank()
                            "puissancehero" -> power.isBlank()
                            else -> true
                        }
                    }
                    onSave(
                        hero.copy(
                            nom = name.trim(),
                            niveau = level.filter { it.isDigit() }.toIntOrNull(),
                            niveauTexte = level.trim(),
                            rarete = rarity.trim().ifBlank { null },
                            etoiles = stars.trim().ifBlank { null },
                            puissanceHero = power.trim().ifBlank { null },
                            competences = correctedSkills,
                            champsIncertains = remainingUncertainFields,
                            incertain = remainingUncertainFields.isNotEmpty(),
                            raisonIncertitude = hero.raisonIncertitude.takeIf { remainingUncertainFields.isNotEmpty() }
                        )
                    )
                },
                enabled = name.isNotBlank()
            ) { Text(localizedAppText(localizedAppText("Enregistrer"))) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(localizedAppText(localizedAppText("Annuler"))) } }

    )
}

@Composable
private fun GiftCodesScreen(
    language: AppLanguage,
    snapshot: GiftCodeSnapshot,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onToggleUsed: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    var filter by remember { mutableStateOf("ALL") }
    val labels = when (language) {
        AppLanguage.FR -> listOf("Tous", "Codes répertoriés", "À vérifier", "Expirés", "Actualiser", "Dernière vérification indiquée par une source", "Date de publication", "Expiration", "Source", "Copier", "Copié", "Ouvrir Discord", "Utiliser les codes", "Aucun code dans cette catégorie.", "Certaines sources sont indisponibles. Les données enregistrées restent visibles.", "Non testé dans le jeu", "Pas de date d’expiration annoncée", "Actualisation de l’application", "Déjà utilisés", "Retirer le statut déjà utilisé")
        AppLanguage.EN -> listOf("All", "Listed codes", "Needs checking", "Expired", "Refresh", "Latest source-reported check date", "Published", "Expires", "Source", "Copy", "Copied", "Open Discord", "Redeem codes", "No codes in this category.", "Some sources are unavailable. Previously saved data remains visible.", "Not tested in game", "No expiry date announced", "App refresh", "Already used", "Remove used mark")
        AppLanguage.JA -> listOf("すべて", "掲載コード", "要確認", "期限切れ", "更新", "情報源が公表した最新の確認日", "公開日", "有効期限", "情報源", "コピー", "コピーしました", "Discordを開く", "コードを使用", "このカテゴリにコードはありません。", "一部の情報源にアクセスできません。保存済みデータを表示しています。", "ゲーム内未検証", "有効期限未発表", "アプリ更新", "使用済み", "使用済みマークを解除")
        AppLanguage.KO -> listOf("전체", "등록된 코드", "확인 필요", "만료됨", "새로고침", "출처가 공개한 최신 확인 날짜", "게시일", "만료일", "출처", "복사", "복사됨", "Discord 열기", "코드 사용", "이 범주에 코드가 없습니다.", "일부 출처에 접근할 수 없습니다. 저장된 데이터는 계속 표시됩니다.", "게임 내 테스트 안 됨", "만료일 미공개", "앱 업데이트", "이미 사용함", "사용 표시 해제")
        AppLanguage.DE -> listOf("Alle", "Gelistete Codes", "Zu prüfen", "Abgelaufen", "Aktualisieren", "Letzter von einer Quelle angegebener Prüftermin", "Veröffentlicht", "Läuft ab", "Quelle", "Kopieren", "Kopiert", "Discord öffnen", "Codes einlösen", "Keine Codes in dieser Kategorie.", "Einige Quellen sind nicht erreichbar. Gespeicherte Daten bleiben sichtbar.", "Nicht im Spiel getestet", "Kein Ablaufdatum angegeben", "App-Aktualisierung", "Bereits verwendet", "Markierung entfernen")
        AppLanguage.TR -> listOf("Tümü", "Listelenen kodlar", "Kontrol edilmeli", "Süresi doldu", "Yenile", "Kaynağın bildirdiği en son kontrol tarihi", "Yayın tarihi", "Son kullanma", "Kaynak", "Kopyala", "Kopyalandı", "Discord’u aç", "Kodları kullan", "Bu kategoride kod yok.", "Bazı kaynaklara erişilemiyor. Kaydedilen veriler görünür kalır.", "Oyunda test edilmedi", "Son kullanma tarihi açıklanmadı", "Uygulama yenilemesi", "Zaten kullanıldı", "Kullanıldı işaretini kaldır")
        AppLanguage.RU -> listOf("Все", "В списке сообщества", "Проверить", "Истекли", "Обновить", "Последняя дата проверки, указанная источником", "Опубликован", "Истекает", "Источник", "Копировать", "Скопировано", "Открыть Discord", "Активировать коды", "В этой категории нет кодов.", "Некоторые источники недоступны. Сохранённые данные остаются видимыми.", "Не проверено в игре", "Срок действия не указан", "Обновление приложения", "Уже использован", "Снять отметку")
        AppLanguage.ZH -> listOf("全部", "社区收录", "待核实", "已过期", "刷新", "来源公布的最近核查日期", "发布日期", "过期日期", "来源", "复制", "已复制", "打开 Discord", "兑换代码", "此类别暂无代码。", "部分来源不可用，仍显示已保存的数据。", "未在游戏中测试", "未公布过期日期", "应用刷新时间", "已使用", "取消已使用标记")
        AppLanguage.IT -> listOf("Tutti", "Codici segnalati", "Da verificare", "Scaduti", "Aggiorna", "Ultima data di verifica indicata da una fonte", "Pubblicato", "Scade", "Fonte", "Copia", "Copiato", "Apri Discord", "Riscatta codici", "Nessun codice in questa categoria.", "Alcune fonti non sono disponibili. I dati salvati restano visibili.", "Non testato nel gioco", "Nessuna scadenza annunciata", "Aggiornamento dell’app", "Già utilizzato", "Rimuovi contrassegno")
    }
    val updatedLabel = runCatching {
        java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            .withZone(java.time.ZoneId.systemDefault()).format(Instant.parse(snapshot.updatedAt))
    }.getOrDefault("—")
    val filtered = snapshot.entries.filter {
        when (filter) {
            "LISTED" -> it.status == "COMMUNITY_LISTED"
            "CHECK" -> it.status == "UNVERIFIED" || it.status == "NEEDS_REVIEW"
            "EXPIRED" -> it.status == "EXPIRED" && it.playerStatus != "ALREADY_USED"
            "USED" -> it.playerStatus == "ALREADY_USED"
            else -> true
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF151D2B))) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        localizedUiText(language, "Codes cadeaux Land of Jail", "Land of Jail gift codes", "Land of Jail Geschenkcodes", "Land of Jail hediye kodları", "Подарочные коды Land of Jail", "Land of Jail 礼包码", "Codici regalo Land of Jail"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(labels[17] + " : " + updatedLabel, style = MaterialTheme.typography.bodySmall)
                    Text(
                        localizedUiText(language,
                            "Les codes répertoriés proviennent de sources communautaires. L’application ne les teste pas dans le jeu : leur validité reste à confirmer. « Déjà utilisé » ne signifie pas expiré.",
                            "Listed codes come from community sources. The app does not redeem them in game, so validity remains unconfirmed. “Already used” does not mean expired.",
                            "Gelistete Codes stammen aus Community-Quellen. Die App testet sie nicht im Spiel; ihre Gültigkeit muss bestätigt werden.",
                            "Listelenen kodlar topluluk kaynaklarından gelir. Uygulama kodları oyunda denemez; geçerlilik doğrulanmalıdır.",
                            "Коды взяты из источников сообщества. Приложение не проверяет их в игре; действительность нужно подтвердить.",
                            "收录的代码来自社区来源。应用不会在游戏内兑换测试，因此有效性仍需确认。",
                            "I codici segnalati provengono da fonti della community. L’app non li prova nel gioco; la validità resta da confermare."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onRefresh, enabled = !refreshing) {
                            if (refreshing) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            else Icon(Icons.Outlined.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(labels[4])
                        }
                    }
                    if (snapshot.sourceErrors.isNotEmpty()) {
                        Text(labels[14], color = Color(0xFFFFC18A), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                items(listOf("ALL" to labels[0], "LISTED" to labels[1], "CHECK" to labels[2], "EXPIRED" to labels[3], "USED" to labels[18])) { (key, label) ->
                    FilterChip(selected = filter == key, onClick = { filter = key }, label = { Text(label, maxLines = 1) })
                }
            }
        }
        if (filtered.isEmpty()) {
            item { Text(labels[13], color = Color(0xFFCBD5E1), modifier = Modifier.padding(12.dp)) }
        }
        items(filtered, key = { it.code.lowercase() }) { entry ->
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF111827))) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(entry.code, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        val statusText = when {
                            entry.playerStatus == "ALREADY_USED" -> labels[18]
                            entry.status == "COMMUNITY_LISTED" -> labels[1]
                            entry.status == "EXPIRED" -> labels[3]
                            else -> labels[2]
                        }
                        Text(statusText, color = Color(0xFFFFC18A), style = MaterialTheme.typography.labelSmall)
                    }
                    if (entry.firstSeen.isNotBlank()) Text(labels[6] + " : " + entry.firstSeen, style = MaterialTheme.typography.bodySmall)
                    if (entry.lastChecked.isNotBlank()) Text(labels[5] + " : " + entry.lastChecked, style = MaterialTheme.typography.bodySmall)
                    Text(labels[7] + " : " + entry.expiresAt.ifBlank { labels[16] }, style = MaterialTheme.typography.bodySmall)
                    if (entry.reward.isNotBlank()) Text(localizedUiText(language, "Récompenses : ", "Rewards: ", "Belohnungen: ", "Ödüller: ", "Награды: ", "奖励：", "Ricompense: ") + entry.reward, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Land of Jail code", entry.code))
                        }) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(labels[9])
                        }
                        TextButton(onClick = {
                            onToggleUsed(entry.code, entry.playerStatus != "ALREADY_USED")
                        }) {
                            Text(if (entry.playerStatus == "ALREADY_USED") labels[19] else labels[18])
                        }
                    }
                }
            }
        }
        item {
            Text(
                localizedUiText(language, "Les codes « à vérifier » ne sont jamais présentés comme actifs. Après saisie dans le jeu, vérifie le message : succès, déjà utilisé ou expiré.",
                    "Unverified codes are never presented as active. After trying one in game, check the response: successful, already used, or expired.",
                    "Nicht bestätigte Codes werden nicht als aktiv angezeigt. Prüfe nach dem Einlösen die Spielmeldung.",
                    "Doğrulanmamış kodlar aktif olarak gösterilmez. Oyundaki yanıtı kontrol et.",
                    "Непроверенные коды не помечаются активными. Проверяйте ответ игры.",
                    "未核实代码不会显示为有效。请以游戏兑换结果为准。",
                    "I codici non verificati non vengono indicati come attivi. Controlla la risposta del gioco."),
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF94A3B8)
            )
        }
    }
}

@Composable
private fun ResourcesScreen(
    currentLang: AppLanguage,
    power: PowerMetric?,
    resources: List<ResourceRecord>,
    profileId: String,
    analyses: List<ScreenshotAnalysis>,
    robots: List<RobotRecord>,
    eventRecords: List<EventProgressRecord>,
    onSaveRobots: (List<RobotRecord>) -> Unit,
    onSaveEventRecords: (List<EventProgressRecord>) -> Unit,
    migrateLegacyRoutine: Boolean,
    routineRevision: Int
) {
    val context = LocalContext.current
    val routinePrefs = remember(context, profileId) {
        context.getSharedPreferences("offline_routine_" + profileId, Context.MODE_PRIVATE)
    }
    LaunchedEffect(profileId, migrateLegacyRoutine) {
        val migrationPrefs = context.getSharedPreferences("offline_routine_profile_migration_v1", Context.MODE_PRIVATE)
        if (migrateLegacyRoutine && !migrationPrefs.getBoolean("done", false)) {
            val legacy = context.getSharedPreferences("offline_routine", Context.MODE_PRIVATE)
            val editor = routinePrefs.edit()
            legacy.all.forEach { (key, value) ->
                when (value) {
                    is String -> editor.putString(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is Boolean -> editor.putBoolean(key, value)
                    is Float -> editor.putFloat(key, value)
                    is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
                }
            }
            editor.commit()
            migrationPrefs.edit().putBoolean("done", true).commit()
        }
    }
    var subTab by remember(profileId) { mutableStateOf(ResourceSubTab.INVENTAIRE) }
    var targetBuildingLvl by remember(profileId) { mutableIntStateOf(16) }
    var starFrom by remember(profileId) { mutableIntStateOf(0) }
    var starTo by remember(profileId) { mutableIntStateOf(4) }
    var ownedShardsText by remember(profileId) { mutableStateOf("0") }
    var tomeFrom by remember(profileId) { mutableIntStateOf(0) }
    var tomeTo by remember(profileId) { mutableIntStateOf(5) }
    var robotName by remember(profileId) { mutableStateOf("") }
    var robotLevel by remember(profileId) { mutableStateOf("") }
    var robotRarity by remember(profileId) { mutableStateOf("") }
    var robotPower by remember(profileId) { mutableStateOf("") }
    var robotBonus by remember(profileId) { mutableStateOf("") }
    var robotSkills by remember(profileId) { mutableStateOf("") }
    var selectedTrackedEvent by remember(profileId) { mutableStateOf(AdviceMode.TRIAL_CAGE) }
    var eventDateInput by remember(profileId) { mutableStateOf("") }
    var eventScoreInput by remember(profileId) { mutableStateOf("") }
    var eventNotesInput by remember(profileId) { mutableStateOf("") }
    val developmentPrefs = remember(context, profileId) {
        context.getSharedPreferences("development_tracker_" + profileId, Context.MODE_PRIVATE)
    }
    var fcBuildingKey by remember(profileId) { mutableStateOf(developmentPrefs.getString("fc_building", "warden_office") ?: "warden_office") }
    val restoredFcCurrentLevel = ForticladSelection.normalizeCurrentLevel(developmentPrefs.getInt("fc_current_level", 1))
    val restoredFcTargetLevel = developmentPrefs.getInt("fc_target_level", 2)
    var fcCurrentLevel by remember(profileId) { mutableIntStateOf(restoredFcCurrentLevel) }
    var fcCurrentProgress by remember(profileId) { mutableIntStateOf(ForticladSelection.normalizeCompletedSteps(developmentPrefs.getInt("fc_current_progress", 0))) }
    var fcTargetLevel by remember(profileId) { mutableIntStateOf(ForticladSelection.targetAfterCurrentChange(restoredFcCurrentLevel, restoredFcTargetLevel)) }
    var fcCoresOwned by remember(profileId) { mutableStateOf(developmentPrefs.getString("fc_cores_owned", "0") ?: "0") }
    var fcAdvancedOwned by remember(profileId) { mutableStateOf(developmentPrefs.getString("fc_advanced_owned", "0") ?: "0") }
    var gearFromTier by remember(profileId) { mutableIntStateOf(developmentPrefs.getInt("gear_from", 0).coerceIn(0, 9)) }
    var gearToTier by remember(profileId) { mutableIntStateOf(developmentPrefs.getInt("gear_to", 1).coerceIn(1, 10)) }
    var gearExpOwned by remember(profileId) { mutableStateOf(developmentPrefs.getString("gear_exp", "0") ?: "0") }
    var gearMagnetsOwned by remember(profileId) { mutableStateOf(developmentPrefs.getString("gear_magnets", "0") ?: "0") }
    var gearCoilsOwned by remember(profileId) { mutableStateOf(developmentPrefs.getString("gear_coils", "0") ?: "0") }
    var gearPrecisionOwned by remember(profileId) { mutableStateOf(developmentPrefs.getString("gear_precision", "0") ?: "0") }
    var armorCoreTier by remember(profileId) { mutableIntStateOf(developmentPrefs.getInt("armor_core_tier", 1).coerceIn(1, 5)) }
    var armorCoreModule by remember(profileId) { mutableStateOf(developmentPrefs.getString("armor_core_module", "Solo") ?: "Solo") }
    var armorCoreModulesCount by remember(profileId) { mutableIntStateOf(developmentPrefs.getInt("armor_core_modules_count", 1).coerceIn(1, 3)) }
    var armorCoreChipsOwned by remember(profileId) { mutableStateOf(developmentPrefs.getString("armor_core_chips", "0") ?: "0") }
    var hyperalloyOwned by remember(profileId) { mutableStateOf(developmentPrefs.getString("hyperalloy_owned", "0") ?: "0") }
    var hyperalloyPlan by remember(profileId) { mutableStateOf(developmentPrefs.getString("hyperalloy_plan", "bastion") ?: "bastion") }
    var satelliteRarity by remember(profileId) { mutableStateOf(developmentPrefs.getString("satellite_rarity", "SSR") ?: "SSR") }
    var satelliteCurrentMilestone by remember(profileId) { mutableIntStateOf(developmentPrefs.getInt("satellite_current", 0).coerceIn(0, 80)) }
    var satelliteTargetMilestone by remember(profileId) { mutableIntStateOf(developmentPrefs.getInt("satellite_target", 10).coerceIn(10, 90)) }
    var satelliteDisksOwned by remember(profileId) { mutableStateOf(developmentPrefs.getString("satellite_disks", "0") ?: "0") }
    var satelliteCoinsOwned by remember(profileId) { mutableStateOf(developmentPrefs.getString("satellite_coins", "0") ?: "0") }
    LaunchedEffect(fcBuildingKey, fcCurrentLevel, fcCurrentProgress, fcTargetLevel, fcCoresOwned, fcAdvancedOwned, gearFromTier, gearToTier, gearExpOwned, gearMagnetsOwned, gearCoilsOwned, gearPrecisionOwned, armorCoreTier, armorCoreModule, armorCoreModulesCount, armorCoreChipsOwned, hyperalloyOwned, hyperalloyPlan, satelliteRarity, satelliteCurrentMilestone, satelliteTargetMilestone, satelliteDisksOwned, satelliteCoinsOwned) {
        developmentPrefs.edit()
            .putString("fc_building", fcBuildingKey)
            .putInt("fc_current_level", fcCurrentLevel)
            .putInt("fc_current_progress", fcCurrentProgress)
            .putInt("fc_target_level", fcTargetLevel)
            .putString("fc_cores_owned", fcCoresOwned)
            .putString("fc_advanced_owned", fcAdvancedOwned)
            .putInt("gear_from", gearFromTier)
            .putInt("gear_to", gearToTier)
            .putString("gear_exp", gearExpOwned)
            .putString("gear_magnets", gearMagnetsOwned)
            .putString("gear_coils", gearCoilsOwned)
            .putString("gear_precision", gearPrecisionOwned)
            .putInt("armor_core_tier", armorCoreTier)
            .putString("armor_core_module", armorCoreModule)
            .putInt("armor_core_modules_count", armorCoreModulesCount)
            .putString("armor_core_chips", armorCoreChipsOwned)
            .putString("hyperalloy_owned", hyperalloyOwned)
            .putString("hyperalloy_plan", hyperalloyPlan)
            .putString("satellite_rarity", satelliteRarity)
            .putInt("satellite_current", satelliteCurrentMilestone)
            .putInt("satellite_target", satelliteTargetMilestone)
            .putString("satellite_disks", satelliteDisksOwned)
            .putString("satellite_coins", satelliteCoinsOwned)
            .apply()
    }

    var routineItems by remember(routinePrefs, routineRevision) {
        mutableStateOf(
            listOf(
                AndroidRoutineItem("g1", "Marche Récolte #1 (Vivres/Bois/Acier/Essence)", "Lancer avant de quitter le jeu", 120, true, null),
                AndroidRoutineItem("g2", "Marche Récolte #2 / Mine d'Alliance", "Garder les 2 slots occupés", 240, true, null),
                AndroidRoutineItem("tr", "Entraînement Casernes", "Collecter et relancer selon le stock", 180, true, null),
                AndroidRoutineItem("aj", "Aide Alliance, Dons & Auto-Join Ralliement", "Renouveler avant expiration", 480, true, null),
                AndroidRoutineItem("vip", "VIP, Courrier, Arrestation & Distributrice", "Collecte quotidienne", 1440, true, null),
                AndroidRoutineItem("sh", "Alerte Bouclier (8h)", "Rappel avant fin de protection", 480, true, null)
            ).map { item ->
                val savedEnd = routinePrefs.getLong("end_${item.id}", -1L).takeIf { it >= 0L }
                val savedPaused = routinePrefs.getLong("paused_${item.id}", -1L).takeIf { it >= 0L }
                val savedMinutes = routinePrefs.getInt("minutes_${item.id}", item.minutes).coerceIn(1, 10080)
                item.copy(
                    minutes = savedMinutes,
                    enabled = routinePrefs.getBoolean("enabled_${item.id}", item.enabled),
                    endsAtMs = savedEnd,
                    pausedRemainingMs = savedPaused,
                    durationInput = routinePrefs.getString("duration_${item.id}", savedMinutes.toString()) ?: savedMinutes.toString()
                )
            }
        )
    }
    LaunchedEffect(routineItems) {
        val editor = routinePrefs.edit()
            .putString("updated_at", Instant.now().toString())
        routineItems.forEach { item ->
            editor.putInt("minutes_${item.id}", item.minutes)
            editor.putString("duration_${item.id}", item.durationInput)
            editor.putBoolean("enabled_${item.id}", item.enabled)
            if (item.endsAtMs != null) editor.putLong("end_${item.id}", item.endsAtMs) else editor.remove("end_${item.id}")
            if (item.pausedRemainingMs != null) editor.putLong("paused_${item.id}", item.pausedRemainingMs) else editor.remove("paused_${item.id}")
        }
        editor.apply()
    }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(subTab) {
        while (true) {
            nowMs = System.currentTimeMillis()
            kotlinx.coroutines.delay(1000L)
        }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ResourceSubTab.entries.filterNot { it == ResourceSubTab.ROBOTS }) { t ->
                    FilterChip(
                        selected = subTab == t,
                        onClick = { subTab = t },
                        label = { Text(t.labelFor(currentLang), maxLines = 1) }
                    )
                }
            }
        }

        when (subTab) {
            ResourceSubTab.SVS -> { item { SvSPreparationScreen(language = currentLang) } }
            ResourceSubTab.INVENTAIRE -> {
                item {
                    Text(
                        localizedAppText("Puissance actuelle : ${power?.puissanceTotaleTexte ?: "Non capturée"}"),
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (resources.isEmpty()) {
                    item {
                        Text(
                            localizedAppText("Aucune ressource capturée pour l’instant. Utilisez « Calcul Bâtiments » ou « Calcul Héros » ci-dessus pour calculer vos prochains paliers."),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else {
                    items(resources) { res ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(resourceIcon(res.nom), fontSize = 26.sp)
                                    Column(Modifier.weight(1f)) {
                                        Text(localizedResourceName(currentLang, res.nom), fontWeight = FontWeight.Medium)
                                        Text(res.quantiteTexte, style = MaterialTheme.typography.titleMedium)
                                    }
                                }
                                if (res.incertain) {
                                    Text(
                                        localizedUiText(currentLang, "Incertain : ${res.raisonIncertitude ?: "affichage tronqué"}", "Uncertain: ${res.raisonIncertitude ?: "truncated display"}", "Unsicher: ${res.raisonIncertitude ?: "Anzeige abgeschnitten"}", "Belirsiz: ${res.raisonIncertitude ?: "görüntü kesildi"}", "Неточно: ${res.raisonIncertitude ?: "данные обрезаны"}", "不确定：${res.raisonIncertitude ?: "显示内容被截断"}", "Incerto: ${res.raisonIncertitude ?: "visualizzazione troncata"}"),
                                        color = Color(0xFFFBBF24),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ResourceSubTab.ROBOTS -> {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(resourceUiText(currentLang, "robot_inventory"), fontWeight = FontWeight.Bold)
                            Text(localizedAppText(localizedAppText("Ces données sont indépendantes des autres profils. Renseigne les bonus tels qu’ils apparaissent en jeu ; aucune statistique n’est devinée.")), style = MaterialTheme.typography.bodySmall)
                            OutlinedTextField(robotName, { robotName = it }, label = { Text(resourceUiText(currentLang, "robot_name")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(robotLevel, { robotLevel = it }, label = { Text(resourceUiText(currentLang, "level")) }, modifier = Modifier.weight(1f), singleLine = true)
                                OutlinedTextField(robotRarity, { robotRarity = it }, label = { Text(resourceUiText(currentLang, "rarity_stars")) }, modifier = Modifier.weight(1f), singleLine = true)
                            }
                            OutlinedTextField(robotPower, { robotPower = it }, label = { Text(resourceUiText(currentLang, "power_optional")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            OutlinedTextField(robotBonus, { robotBonus = it }, label = { Text(resourceUiText(currentLang, "active_bonuses")) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                            OutlinedTextField(robotSkills, { robotSkills = it }, label = { Text(resourceUiText(currentLang, "skills_effects")) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                            Button(
                                enabled = robotName.isNotBlank(),
                                onClick = {
                                    val now = Instant.now().toString()
                                    val normalizedName = robotName.trim()
                                    val robotIdentity = canonicalRobotIdentity(normalizedName)
                                    val previous = findRobotIdentityMatch(robots, normalizedName)
                                    val fieldsToCheck = when {
                                        previous == null -> setOf("niveau", "rarete", "bonus", "competences", "puissance")
                                        previous.incertain && previous.champsIncertains.isEmpty() ->
                                            setOf("niveau", "rarete", "bonus", "competences", "puissance")
                                        else -> previous.champsIncertains.map { it.lowercase() }.toSet()
                                    }
                                    val remainingRobotFields = fieldsToCheck.filter { field ->
                                        when (field) {
                                            "niveau" -> robotLevel.isBlank()
                                            "rarete" -> robotRarity.isBlank()
                                            "bonus" -> robotBonus.isBlank()
                                            "competences" -> robotSkills.isBlank()
                                            "puissance" -> robotPower.isBlank()
                                            else -> true
                                        }
                                    }
                                    val updatedRobot = RobotRecord(
                                        id = previous?.id ?: UUID.randomUUID().toString(),
                                        nom = normalizedName,
                                        niveau = robotLevel.trim().ifBlank { previous?.niveau.orEmpty() },
                                        rarete = robotRarity.trim().ifBlank { previous?.rarete.orEmpty() },
                                        bonus = robotBonus.trim().ifBlank { previous?.bonus.orEmpty() },
                                        competences = robotSkills.trim().ifBlank { previous?.competences.orEmpty() },
                                        puissance = robotPower.trim().ifBlank { previous?.puissance.orEmpty() },
                                        champsIncertains = remainingRobotFields,
                                        incertain = remainingRobotFields.isNotEmpty(),
                                        raisonIncertitude = if (remainingRobotFields.isNotEmpty()) {
                                            "Certains champs du robot restent à vérifier."
                                        } else null,
                                        source = "saisie_manuel",
                                        updatedAtIso = now,
                                        portraitUri = previous?.portraitUri.orEmpty()
                                    )
                                    onSaveRobots(robots.filterNot { canonicalRobotIdentity(it.nom) == robotIdentity } + updatedRobot)
                                    robotName = ""; robotLevel = ""; robotRarity = ""
                                    robotPower = ""; robotBonus = ""; robotSkills = ""
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(resourceUiText(currentLang, "save_robot")) }
                        }
                    }
                }
                if (robots.isEmpty()) {
                    item { Text(resourceUiText(currentLang, "no_robot"), style = MaterialTheme.typography.bodySmall) }
                } else {
                    items(robots, key = { it.id }) { robot ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (robot.portraitUri.isNotBlank()) {
                                        AsyncImage(
                                            model = Uri.parse(robot.portraitUri),
                                            contentDescription = robot.nom,
                                            modifier = Modifier.size(56.dp),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Text("🤖", fontSize = 28.sp)
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(robot.nom, fontWeight = FontWeight.SemiBold)
                                        if (robot.niveau.isNotBlank()) {
                                            Text(localizedUiText(currentLang, "Niveau ${robot.niveau}", "Level ${robot.niveau}", "Stufe ${robot.niveau}", "Seviye ${robot.niveau}", "Уровень ${robot.niveau}", "等级 ${robot.niveau}", "Livello ${robot.niveau}"), style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                                val meta = listOf(robot.rarete, robot.puissance.takeIf { it.isNotBlank() }?.let { localizedUiText(currentLang, "Puissance $it", "Power $it", "Macht $it", "Güç $it", "Мощь $it", "战力 $it", "Potenza $it") }).filterNotNull()
                                if (meta.isNotEmpty()) Text(meta.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                                if (robot.bonus.isNotBlank()) Text(localizedUiText(currentLang, "Bonus : ${robot.bonus}", "Bonus: ${robot.bonus}", "Bonus: ${robot.bonus}", "Bonus: ${robot.bonus}", "Бонус: ${robot.bonus}", "加成：${robot.bonus}", "Bonus: ${robot.bonus}"), style = MaterialTheme.typography.bodySmall)
                                if (robot.competences.isNotBlank()) Text(localizedUiText(currentLang, "Compétences : ${robot.competences}", "Skills: ${robot.competences}", "Fähigkeiten: ${robot.competences}", "Beceriler: ${robot.competences}", "Навыки: ${robot.competences}", "技能：${robot.competences}", "Abilità: ${robot.competences}"), style = MaterialTheme.typography.bodySmall)
                                val missingRobotFields = buildList {
                                    if (robot.niveau.isBlank()) add(localizedUiText(currentLang, "niveau", "level", "Stufe", "seviye", "уровень", "等级", "livello"))
                                    if (robot.rarete.isBlank()) add(localizedUiText(currentLang, "rareté", "rarity", "Seltenheit", "nadirlik", "редкость", "稀有度", "rarità"))
                                    if (robot.puissance.isBlank()) add(localizedUiText(currentLang, "puissance", "power", "Kampfkraft", "güç", "мощь", "战力", "potenza"))
                                    if (robot.bonus.isBlank()) add(localizedUiText(currentLang, "bonus", "bonuses", "Boni", "bonuslar", "бонусы", "加成", "bonus"))
                                    if (robot.competences.isBlank()) add(localizedUiText(currentLang, "compétences", "skills", "Fähigkeiten", "beceriler", "навыки", "技能", "abilità"))
                                }
                                if (missingRobotFields.isNotEmpty()) {
                                    Text(
                                        localizedUiText(
                                            currentLang,
                                            "À compléter : ${missingRobotFields.joinToString(" · ")}",
                                            "Missing: ${missingRobotFields.joinToString(" · ")}",
                                            "Fehlt: ${missingRobotFields.joinToString(" · ")}",
                                            "Eksik: ${missingRobotFields.joinToString(" · ")}",
                                            "Не заполнено: ${missingRobotFields.joinToString(" · ")}",
                                            "待补充：${missingRobotFields.joinToString(" · ")}",
                                            "Da completare: ${missingRobotFields.joinToString(" · ")}"
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                if (robot.incertain) {
                                    Text(
                                        robot.raisonIncertitude?.takeIf { it.isNotBlank() }?.let { localizedUiText(currentLang, "Nom du robot reconnu, niveau non lu explicitement", "Robot name recognized; level not read explicitly", "Robotername erkannt; Stufe nicht eindeutig gelesen", "Robot adı tanındı; seviye açıkça okunamadı", "Название робота распознано, уровень не прочитан", "已识别机器人名称，但未明确读取等级", "Nome del robot riconosciuto; livello non letto esplicitamente") } ?: localizedUiText(currentLang, "Données détectées à vérifier sur l’écran du jeu.", "Detected data must be checked against the game screen.", "Erkannte Daten müssen im Spiel überprüft werden.", "Algılanan veriler oyun ekranında doğrulanmalı.", "Распознанные данные нужно проверить по экрану игры.", "识别的数据需要与游戏画面核对。", "I dati rilevati devono essere verificati sulla schermata del gioco."),
                                        color = Color(0xFFFBBF24),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                if (robot.champsIncertains.isNotEmpty()) {
                                    val robotFieldLabels = robot.champsIncertains.map { field ->
                                        when (field.lowercase()) {
                                            "niveau" -> resourceUiText(currentLang, "level")
                                            "rarete" -> resourceUiText(currentLang, "rarity_stars")
                                            "bonus" -> resourceUiText(currentLang, "active_bonuses")
                                            "competences" -> resourceUiText(currentLang, "skills_effects")
                                            "puissance" -> resourceUiText(currentLang, "power_optional")
                                            else -> field
                                        }
                                    }
                                    Text(
                                        localizedAppText("Champs à vérifier : ${robotFieldLabels.joinToString(" · ")}"),
                                        color = Color(0xFFFBBF24),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                TextButton(onClick = { onSaveRobots(robots.filterNot { it.id == robot.id }) }) { Text(resourceUiText(currentLang, "remove")) }
                            }
                        }
                    }
                }
            }

            ResourceSubTab.DEVELOPPEMENTS -> {
                val fcCosts = mapOf(
                    "warden_office" to (listOf(250, 320, 490, 720, 360, 400, 460, 510, 630) to listOf(0, 0, 0, 0, 24, 36, 48, 72, 168)),
                    "shield_barracks" to (listOf(130, 150, 230, 300, 160, 180, 210, 230, 290) to listOf(0, 0, 0, 0, 10, 15, 22, 32, 75)),
                    "bomber_barracks" to (listOf(130, 150, 230, 300, 160, 180, 210, 230, 290) to listOf(0, 0, 0, 0, 10, 15, 22, 32, 75)),
                    "shooter_barracks" to (listOf(130, 150, 230, 300, 160, 180, 210, 230, 290) to listOf(0, 0, 0, 0, 10, 15, 22, 32, 75)),
                    "comms_center" to (listOf(50, 60, 80, 130, 90, 100, 110, 130, 160) to listOf(0, 0, 0, 0, 5, 8, 12, 17, 41)),
                    "command_center" to (listOf(50, 60, 80, 130, 70, 80, 90, 100, 130) to listOf(0, 0, 0, 0, 5, 8, 12, 14, 34)),
                    "medical_station" to (listOf(50, 60, 80, 130, 70, 80, 90, 100, 130) to listOf(0, 0, 0, 0, 5, 8, 12, 14, 34)),
                    "forticlad_lab" to (listOf(150, 200, 250, 300, 160, 190, 220, 270, 270) to listOf(0, 0, 0, 0, 10, 15, 22, 30, 72))
                )
                val buildingLabels = listOf(
                    "warden_office" to "🏛️ " + localizedUiText(currentLang, "Bureau du directeur", "Warden Office", "Direktorbüro", "Müdür Ofisi", "Кабинет надзирателя", "典狱长办公室", "Ufficio del Direttore"),
                    "shield_barracks" to "🛡️ " + localizedUiText(currentLang, "Caserne Shieldbearer", "Shieldbearer Barracks", "Schildträger-Kaserne", "Kalkanlı Kışlası", "Казарма щитоносцев", "盾卫兵营", "Caserma degli Scudieri"),
                    "bomber_barracks" to "💥 " + localizedUiText(currentLang, "Caserne Bomber", "Bomber Barracks", "Bomber-Kaserne", "Bombacı Kışlası", "Казарма бомбардировщиков", "轰炸兵营", "Caserma dei Bombardieri"),
                    "shooter_barracks" to "🎯 " + localizedUiText(currentLang, "Caserne Shooter", "Shooter Barracks", "Schützen-Kaserne", "Nişancı Kışlası", "Казарма стрелков", "射手兵营", "Caserma dei Tiratori"),
                    "comms_center" to "📡 " + localizedUiText(currentLang, "Centre de communications", "Communication Center", "Kommunikationszentrum", "İletişim Merkezi", "Центр связи", "通讯中心", "Centro comunicazioni"),
                    "command_center" to "🚩 " + localizedUiText(currentLang, "Centre de commandement", "Command Center", "Kommandozentrale", "Komuta Merkezi", "Командный центр", "指挥中心", "Centro di comando"),
                    "medical_station" to "➕ " + localizedUiText(currentLang, "Poste médical", "Medical Station", "Sanitätsstation", "Sağlık İstasyonu", "Медицинский пункт", "医疗站", "Infermeria"),
                    "forticlad_lab" to "🧪 " + localizedUiText(currentLang, "Laboratoire Forticlad", "Forticlad Lab", "Forticlad-Labor", "Forticlad Laboratuvarı", "Лаборатория Forticlad", "Forticlad 实验室", "Laboratorio Forticlad")
                )
                val selectedCosts = fcCosts[fcBuildingKey] ?: fcCosts.getValue("warden_office")
                val startStep = (fcCurrentLevel - 1) * 5 + fcCurrentProgress
                val targetStep = (fcTargetLevel - 1) * 5
                var requiredCores = 0
                var requiredAdvanced = 0
                for (step in startStep until targetStep) {
                    val levelIndex = (step / 5).coerceIn(0, 8)
                    requiredCores += selectedCosts.first[levelIndex]
                    requiredAdvanced += selectedCosts.second[levelIndex]
                }
                val ownedCores = fcCoresOwned.toIntOrNull() ?: 0
                val ownedAdvanced = fcAdvancedOwned.toIntOrNull() ?: 0
                val missingCores = (requiredCores - ownedCores).coerceAtLeast(0)
                val missingAdvanced = (requiredAdvanced - ownedAdvanced).coerceAtLeast(0)
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("🔷 " + localizedUiText(currentLang, "Calculateur Forticlad · 8 bâtiments", "Forticlad calculator · 8 buildings", "Forticlad-Rechner · 8 Gebäude", "Forticlad hesaplayıcı · 8 bina", "Калькулятор Forticlad · 8 зданий", "Forticlad 计算器 · 8 栋建筑", "Calcolatore Forticlad · 8 edifici"), fontWeight = FontWeight.Bold)
                            Text(
                                localizedUiText(currentLang, "Chaque niveau comporte 5 étapes. Les coûts par étape proviennent des tableaux GuideLOJ/LOJ Wiki ; le coût du Poste médical sur le dernier palier est estimé à partir du Centre de commande. Vérifie les valeurs en jeu avant de dépenser.", "Each level has 5 steps. Per-step costs come from GuideLOJ/LOJ Wiki tables; the Medical Station cost at the final tier is estimated from the Command Center. Verify in-game before spending.", "Jede Stufe hat 5 Schritte. Die Kosten stammen aus GuideLOJ/LOJ-Wiki-Tabellen; die Kosten der Sanitätsstation auf der letzten Stufe sind vom Kommandozentrum abgeleitet. Vor dem Ausgeben im Spiel prüfen.", "Her seviyede 5 aşama vardır. Aşama maliyetleri GuideLOJ/LOJ Wiki tablolarından alınmıştır; son kademedeki Sağlık İstasyonu maliyeti Komuta Merkezi'nden tahmin edilmiştir. Harcamadan önce oyunda doğrula.", "Каждый уровень состоит из 5 этапов. Стоимость взята из таблиц GuideLOJ/LOJ Wiki; стоимость медпункта на последнем этапе оценена по командному центру. Перед тратой проверьте в игре.", "每级有 5 个阶段。每阶段成本来自 GuideLOJ/LOJ Wiki；最后阶段的医疗站成本按指挥中心估算。消耗前请在游戏中核对。", "Ogni livello comprende 5 fasi. I costi per fase provengono dalle tabelle GuideLOJ/LOJ Wiki; il costo dell'Infermeria all'ultimo grado è stimato in base al Centro di comando. Verifica nel gioco prima di spendere."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(buildingLabels) { (key, label) ->
                                    FilterChip(
                                        selected = fcBuildingKey == key,
                                        onClick = { fcBuildingKey = key },
                                        label = { Text(label, maxLines = 1) }
                                    )
                                }
                            }
                            var currentLevelMenu by remember { mutableStateOf(false) }
                            var currentProgressMenu by remember { mutableStateOf(false) }
                            var targetLevelMenu by remember { mutableStateOf(false) }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(resourceUiText(currentLang, "level"), style = MaterialTheme.typography.labelSmall)
                                    Box {
                                        OutlinedButton(onClick = { currentLevelMenu = true }, modifier = Modifier.fillMaxWidth()) {
                                            Text(fcCurrentLevel.toString())
                                        }
                                        DropdownMenu(expanded = currentLevelMenu, onDismissRequest = { currentLevelMenu = false }) {
                                            ForticladSelection.currentLevels().forEach { level ->
                                                DropdownMenuItem(
                                                    text = { Text(level.toString()) },
                                                    onClick = {
                                                        fcCurrentLevel = level
                                                        fcTargetLevel = ForticladSelection.targetAfterCurrentChange(level, fcTargetLevel)
                                                        currentLevelMenu = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(localizedUiText(currentLang, "Étapes terminées (0–4)", "Completed steps (0–4)", "Abgeschlossene Schritte (0–4)", "Tamamlanan aşama (0–4)", "Завершённые этапы (0–4)", "已完成阶段（0–4）", "Fasi completate (0–4)"), style = MaterialTheme.typography.labelSmall)
                                    Box {
                                        OutlinedButton(onClick = { currentProgressMenu = true }, modifier = Modifier.fillMaxWidth()) {
                                            Text(fcCurrentProgress.toString())
                                        }
                                        DropdownMenu(expanded = currentProgressMenu, onDismissRequest = { currentProgressMenu = false }) {
                                            ForticladSelection.completedSteps().forEach { progress ->
                                                DropdownMenuItem(
                                                    text = { Text(progress.toString()) },
                                                    onClick = { fcCurrentProgress = progress; currentProgressMenu = false }
                                                )
                                            }
                                        }
                                    }
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(localizedUiText(currentLang, "Niveau cible", "Target level", "Zielstufe", "Hedef seviye", "Целевой уровень", "目标等级", "Livello obiettivo"), style = MaterialTheme.typography.labelSmall)
                                    Box {
                                        OutlinedButton(onClick = { targetLevelMenu = true }, modifier = Modifier.fillMaxWidth()) {
                                            Text(fcTargetLevel.toString())
                                        }
                                        DropdownMenu(expanded = targetLevelMenu, onDismissRequest = { targetLevelMenu = false }) {
                                            ForticladSelection.targetLevels(fcCurrentLevel).forEach { level ->
                                                DropdownMenuItem(
                                                    text = { Text(level.toString()) },
                                                    onClick = { fcTargetLevel = level; targetLevelMenu = false }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = fcCoresOwned,
                                onValueChange = { fcCoresOwned = it.filter(Char::isDigit).take(9) },
                                label = { Text("🔷 " + localizedUiText(currentLang, "Noyaux Forticlad possédés", "Forticlad Cores owned", "Forticlad-Kerne vorhanden", "Mevcut Forticlad Çekirdekleri", "Ядра Forticlad в наличии", "现有 Forticlad 核心", "Nuclei Forticlad posseduti")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = fcAdvancedOwned,
                                onValueChange = { fcAdvancedOwned = it.filter(Char::isDigit).take(9) },
                                label = { Text("💠 " + localizedUiText(currentLang, "Noyaux Forticlad avancés possédés", "Advanced Forticlad Cores owned", "Erweiterte Forticlad-Kerne vorhanden", "Mevcut Gelişmiş Forticlad Çekirdekleri", "Улучшенные ядра Forticlad в наличии", "现有高级 Forticlad 核心", "Nuclei Forticlad avanzati posseduti")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Divider()
                            Text(buildingLabels.firstOrNull { it.first == fcBuildingKey }?.second ?: "", fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = Color(0xFF172333))) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text("🔷 " + localizedUiText(currentLang, "Noyaux requis", "Cores required", "Benötigte Kerne", "Gerekli çekirdek", "Требуется ядер", "所需核心", "Nuclei necessari"), style = MaterialTheme.typography.labelSmall)
                                        Text(formatCompactFr(requiredCores.toLong()), style = MaterialTheme.typography.titleLarge)
                                        Text(localizedUiText(currentLang, "Manquants : ${formatCompactFr(missingCores.toLong())}", "Missing: ${formatCompactFr(missingCores.toLong())}", "Fehlend: ${formatCompactFr(missingCores.toLong())}", "Eksik: ${formatCompactFr(missingCores.toLong())}", "Не хватает: ${formatCompactFr(missingCores.toLong())}", "缺少：${formatCompactFr(missingCores.toLong())}", "Mancanti: ${formatCompactFr(missingCores.toLong())}"), style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = Color(0xFF172333))) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text("💠 " + localizedUiText(currentLang, "Avancés requis", "Advanced required", "Erweiterte benötigt", "Gelişmiş gerekli", "Улучшенных требуется", "所需高级核心", "Nuclei avanzati necessari"), style = MaterialTheme.typography.labelSmall)
                                        Text(formatCompactFr(requiredAdvanced.toLong()), style = MaterialTheme.typography.titleLarge)
                                        Text(localizedUiText(currentLang, "Manquants : ${formatCompactFr(missingAdvanced.toLong())}", "Missing: ${formatCompactFr(missingAdvanced.toLong())}", "Fehlend: ${formatCompactFr(missingAdvanced.toLong())}", "Eksik: ${formatCompactFr(missingAdvanced.toLong())}", "Не хватает: ${formatCompactFr(missingAdvanced.toLong())}", "缺少：${formatCompactFr(missingAdvanced.toLong())}", "Mancanti: ${formatCompactFr(missingAdvanced.toLong())}"), style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    val gearSteps = listOf(
                        Triple(2300, 20, 0), Triple(6980, 40, 0), Triple(19220, 120, 0),
                        Triple(41140, 200, 0), Triple(77000, 400, 0), Triple(117000, 600, 20),
                        Triple(157000, 1000, 40), Triple(197000, 1000, 60),
                        Triple(258000, 2000, 80), Triple(338200, 2000, 100)
                    )
                    val gearStart = gearFromTier.coerceIn(0, 9)
                    val gearEnd = gearToTier.coerceIn(gearStart + 1, 10)
                    val gearRange = gearSteps.subList(gearStart, gearEnd)
                    val requiredExp = gearRange.sumOf { it.first }
                    val requiredMagnets = gearRange.sumOf { it.second }
                    val requiredCoils = gearRange.sumOf { it.third }
                    val ownedExp = gearExpOwned.toIntOrNull() ?: 0
                    val ownedMagnets = gearMagnetsOwned.toIntOrNull() ?: 0
                    val ownedCoils = gearCoilsOwned.toIntOrNull() ?: 0
                    val ownedPrecision = gearPrecisionOwned.toIntOrNull() ?: 0
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("🛡️ " + localizedUiText(currentLang, "Arsenal · Équipements de héros", "Arsenal · Hero equipment", "Arsenal · Heldenausrüstung", "Cephanelik · Kahraman ekipmanı", "Арсенал · Снаряжение героев", "军械库 · 英雄装备", "Arsenale · Equipaggiamento eroi"), fontWeight = FontWeight.Bold)
                            Text(localizedUiText(currentLang, "Calcule l’EXP, les aimants et les bobines potentielles pour faire évoluer une pièce de niveau 0 à 200. Le niveau de réforme est suivi séparément.", "Calculate EXP, Magnets and Potential Coils to upgrade one piece from level 0 to 200. Reform level is tracked separately.", "Berechne EXP, Magnete und Potenzialspulen für ein Ausrüstungsteil von Stufe 0 bis 200. Reformstufen werden separat verfolgt.", "Bir ekipmanı 0'dan 200'e yükseltmek için EXP, Mıknatıs ve Potansiyel Bobinleri hesapla. Reform seviyesi ayrı izlenir.", "Рассчитайте опыт, магниты и потенциальные катушки для улучшения предмета с 0 до 200. Уровень перековки учитывается отдельно.", "计算单件装备从 0 升至 200 所需经验、磁铁和潜能线圈。重铸等级单独跟踪。", "Calcola EXP, magneti e bobine di potenziale per migliorare un pezzo dal livello 0 al 200. Il livello di riforgiatura viene monitorato separatamente."), style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(localizedUiText(currentLang, "Palier de départ (0–9)", "Starting tier (0–9)", "Startstufe (0–9)", "Başlangıç kademesi (0–9)", "Начальный этап (0–9)", "起始阶段（0–9）", "Grado iniziale (0–9)"), style = MaterialTheme.typography.labelSmall)
                                    OutlinedTextField(gearFromTier.toString(), { gearFromTier = (it.toIntOrNull() ?: 0).coerceIn(0, 9); if (gearToTier <= gearFromTier) gearToTier = gearFromTier + 1 }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(localizedUiText(currentLang, "Palier cible (1–10)", "Target tier (1–10)", "Zielstufe (1–10)", "Hedef kademe (1–10)", "Целевой этап (1–10)", "目标阶段（1–10）", "Grado obiettivo (1–10)"), style = MaterialTheme.typography.labelSmall)
                                    OutlinedTextField(gearToTier.toString(), { gearToTier = (it.toIntOrNull() ?: (gearFromTier + 1)).coerceIn(gearFromTier + 1, 10) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                }
                            }
                            OutlinedTextField(gearExpOwned, { gearExpOwned = it.filter(Char::isDigit).take(10) }, label = { Text("📘 " + localizedUiText(currentLang, "EXP équipement possédée", "Equipment EXP owned", "Ausrüstungs-EXP vorhanden", "Mevcut Ekipman EXP", "Опыт снаряжения в наличии", "现有装备经验", "EXP equipaggiamento posseduta")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(gearMagnetsOwned, { gearMagnetsOwned = it.filter(Char::isDigit).take(9) }, label = { Text("🧲 " + localizedUiText(currentLang, "Aimants", "Magnets", "Magnete", "Mıknatıs", "Магниты", "磁铁", "Magneti")) }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(gearCoilsOwned, { gearCoilsOwned = it.filter(Char::isDigit).take(9) }, label = { Text("🌀 " + localizedUiText(currentLang, "Bobines potentielles", "Potential Coils", "Potenzialspulen", "Potansiyel Bobin", "Потенциальные катушки", "潜能线圈", "Bobine di potenziale")) }, singleLine = true, modifier = Modifier.weight(1f))
                            }
                            OutlinedTextField(gearPrecisionOwned, { gearPrecisionOwned = it.filter(Char::isDigit).take(9) }, label = { Text("⚙️ " + localizedUiText(currentLang, "Engrenages de précision (réforme)", "Precision Gears (reform)", "Präzisionszahnräder (Reform)", "Hassas Dişliler (reform)", "Точные шестерни (перековка)", "精密齿轮（重铸）", "Ingranaggi di precisione (riforgiatura)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Divider()
                            Text(localizedUiText(currentLang, "Nécessaire pour cette plage", "Required for this range", "Für diesen Bereich benötigt", "Bu aralık için gerekli", "Требуется для этого диапазона", "此阶段所需", "Necessario per questo intervallo"), fontWeight = FontWeight.SemiBold)
                            Text("📘 EXP : ${formatCompactFr(requiredExp.toLong())} · ${localizedUiText(currentLang, "manquant", "missing", "fehlend", "eksik", "не хватает", "缺少", "mancante")} ${formatCompactFr((requiredExp - ownedExp).coerceAtLeast(0).toLong())}")
                            Text("🧲 Aimants : ${formatCompactFr(requiredMagnets.toLong())} · ${localizedUiText(currentLang, "manquants", "missing", "fehlend", "eksik", "не хватает", "缺少", "mancante")} ${formatCompactFr((requiredMagnets - ownedMagnets).coerceAtLeast(0).toLong())}")
                            Text("🌀 Bobines : ${formatCompactFr(requiredCoils.toLong())} · ${localizedUiText(currentLang, "manquantes", "missing", "fehlend", "eksik", "не хватает", "缺少", "mancante")} ${formatCompactFr((requiredCoils - ownedCoils).coerceAtLeast(0).toLong())}")
                            Text(localizedUiText(currentLang, "Réforme complète 0→20 : 11 000 aimants + 4 200 engrenages de précision. Ton stock : ${formatCompactFr(ownedMagnets.toLong())} aimants et ${formatCompactFr(ownedPrecision.toLong())} engrenages.", "Full reform 0→20: 11,000 Magnets + 4,200 Precision Gears. Your stock: ${formatCompactFr(ownedMagnets.toLong())} Magnets and ${formatCompactFr(ownedPrecision.toLong())} Gears.", "Vollständige Reform 0→20: 11.000 Magnete + 4.200 Präzisionszahnräder. Bestand: ${formatCompactFr(ownedMagnets.toLong())} Magnete und ${formatCompactFr(ownedPrecision.toLong())} Zahnräder.", "Tam reform 0→20: 11.000 Mıknatıs + 4.200 Hassas Dişli. Stok: ${formatCompactFr(ownedMagnets.toLong())} Mıknatıs ve ${formatCompactFr(ownedPrecision.toLong())} Dişli.", "Полная перековка 0→20: 11 000 магнитов + 4 200 точных шестерён. В наличии: ${formatCompactFr(ownedMagnets.toLong())} магнитов и ${formatCompactFr(ownedPrecision.toLong())} шестерён.", "完整重铸 0→20：11,000 磁铁 + 4,200 精密齿轮。库存：${formatCompactFr(ownedMagnets.toLong())} 磁铁、${formatCompactFr(ownedPrecision.toLong())} 齿轮。", "Riforgiatura completa 0→20: 11.000 magneti + 4.200 ingranaggi di precisione. Le tue scorte: ${formatCompactFr(ownedMagnets.toLong())} magneti e ${formatCompactFr(ownedPrecision.toLong())} ingranaggi."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item {
                    val chipsPerTier = listOf(3640, 7180, 19320, 36360, 49960)
                    val requiredChips = chipsPerTier[armorCoreTier - 1] * armorCoreModulesCount
                    val ownedChips = armorCoreChipsOwned.toIntOrNull() ?: 0
                    val missingChips = (requiredChips - ownedChips).coerceAtLeast(0)
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("🤖 " + localizedUiText(currentLang, "Robots · Noyaux I–V", "Robots · Cores I–V", "Roboter · Kerne I–V", "Robotlar · Çekirdekler I–V", "Роботы · Ядра I–V", "机器人 · 核心 I–V", "Robot · Nuclei I–V"), fontWeight = FontWeight.Bold)
                            Text(localizedUiText(currentLang, "Planifie les puces de noyau des robots pour les modules Solo, Formation ou Barrière. Le coût affiché est celui d’un module complet du palier choisi.", "Plan robot Core Chips for Solo, Formation or Barrier modules. The displayed cost is for one complete module at the selected tier.", "Plane Roboter-Kernchips für Solo-, Formations- oder Barriere-Module. Die Kosten gelten für ein vollständiges Modul der gewählten Stufe.", "Solo, Formasyon veya Bariyer robot modülleri için Çekirdek Çiplerini planla. Maliyet seçilen kademedeki bir tam modül içindir.", "Планируйте чипы ядер роботов для модулей «Соло», «Формирование» или «Барьер». Указана стоимость одного полного модуля выбранного уровня.", "规划机器人单人、编队或屏障模块的核心芯片。显示的是所选等级单个完整模块的成本。", "Pianifica i chip nucleo dei robot per i moduli Singolo, Formazione o Barriera. Il costo mostrato si riferisce a un modulo completo al grado selezionato."), style = MaterialTheme.typography.bodySmall)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(listOf("Solo", "Formation", "Barrier")) { module ->
                                    FilterChip(selected = armorCoreModule == module, onClick = { armorCoreModule = module }, label = {
                                        Text(when (module) {
                                            "Solo" -> localizedUiText(currentLang, "Solo", "Solo", "Solo", "Solo", "Соло", "单人", "Singolo")
                                            "Formation" -> localizedUiText(currentLang, "Formation", "Formation", "Formation", "Formasyon", "Формирование", "编队", "Formazione")
                                            else -> localizedUiText(currentLang, "Barrière", "Barrier", "Barriere", "Bariyer", "Барьер", "屏障", "Barriera")
                                        })
                                    })
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(localizedUiText(currentLang, "Noyau I–V", "Core I–V", "Kern I–V", "Çekirdek I–V", "Ядро I–V", "核心 I–V", "Nucleo I–V"), style = MaterialTheme.typography.labelSmall)
                                    OutlinedTextField(armorCoreTier.toString(), { armorCoreTier = (it.toIntOrNull() ?: 1).coerceIn(1, 5) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(localizedUiText(currentLang, "Nombre de modules", "Number of modules", "Anzahl Module", "Modül sayısı", "Количество модулей", "模块数量", "Numero di moduli"), style = MaterialTheme.typography.labelSmall)
                                    OutlinedTextField(armorCoreModulesCount.toString(), { armorCoreModulesCount = (it.toIntOrNull() ?: 1).coerceIn(1, 3) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                }
                            }
                            OutlinedTextField(armorCoreChipsOwned, { armorCoreChipsOwned = it.filter(Char::isDigit).take(10) }, label = { Text("🔹 " + localizedUiText(currentLang, "Puces de noyau possédées", "Core Chips owned", "Kernchips vorhanden", "Mevcut Çekirdek Çipleri", "Чипы ядра в наличии", "现有核心芯片", "Chip nucleo posseduti")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Divider()
                            Text(localizedUiText(currentLang, "Coût : ${formatCompactFr(requiredChips.toLong())} puces · Manquantes : ${formatCompactFr(missingChips.toLong())}", "Cost: ${formatCompactFr(requiredChips.toLong())} chips · Missing: ${formatCompactFr(missingChips.toLong())}", "Kosten: ${formatCompactFr(requiredChips.toLong())} Chips · Fehlend: ${formatCompactFr(missingChips.toLong())}", "Maliyet: ${formatCompactFr(requiredChips.toLong())} çip · Eksik: ${formatCompactFr(missingChips.toLong())}", "Стоимость: ${formatCompactFr(requiredChips.toLong())} чипов · Не хватает: ${formatCompactFr(missingChips.toLong())}", "成本：${formatCompactFr(requiredChips.toLong())} 芯片 · 缺少：${formatCompactFr(missingChips.toLong())}", "Costo: ${formatCompactFr(requiredChips.toLong())} chip · Mancanti: ${formatCompactFr(missingChips.toLong())}"), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                item {
                    val hyperalloyRequired = when (hyperalloyPlan) {
                        "one_type" -> 48150
                        "three_types" -> 144450
                        else -> 25730
                    }
                    val hyperalloyMissing = (hyperalloyRequired - (hyperalloyOwned.toIntOrNull() ?: 0)).coerceAtLeast(0)
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("🔬 " + localizedUiText(currentLang, "Laboratoire Forticlad · Hyperalliage", "Forticlad Lab · Hyperalloy", "Forticlad-Labor · Hyperlegierung", "Forticlad Laboratuvarı · Hiperalaşım", "Лаборатория Forticlad · Гиперсплав", "Forticlad 实验室 · 超合金", "Laboratorio Forticlad · Iperlega"), fontWeight = FontWeight.Bold)
                            Text(localizedUiText(currentLang, "Objectifs documentés : débloquer les troupes niveau 11 Bastion, terminer un type de troupe ou les trois types.", "Documented goals: unlock Bastion level 11 troops, complete one troop type, or all three types.", "Dokumentierte Ziele: Bastion-Truppen Stufe 11 freischalten, einen Truppentyp oder alle drei abschließen.", "Belgelenen hedefler: 11. seviye Bastion birliklerini açmak, bir birlik türünü veya üçünü tamamlamak.", "Цели: открыть войска Bastion 11-го уровня, завершить один или все три типа войск.", "已记录目标：解锁 11 级 Bastion 部队、完成一种或全部三种部队科技。", "Obiettivi documentati: sbloccare le truppe Bastion di livello 11, completare un tipo di truppa oppure tutti e tre i tipi."), style = MaterialTheme.typography.bodySmall)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(listOf("bastion", "one_type", "three_types")) { plan ->
                                    FilterChip(
                                        selected = hyperalloyPlan == plan,
                                        onClick = { hyperalloyPlan = plan },
                                        label = {
                                            Text(when (plan) {
                                                "bastion" -> localizedUiText(currentLang, "Débloquer Bastion Niv. 11", "Unlock Bastion Lv. 11", "Bastion Stufe 11 freischalten", "Bastion Sv. 11 aç", "Открыть Bastion ур. 11", "解锁 Bastion 11 级", "Sblocca Bastion Liv. 11")
                                                "one_type" -> localizedUiText(currentLang, "1 type de troupe", "1 troop type", "1 Truppentyp", "1 birlik türü", "1 тип войск", "1 种部队", "1 tipo di truppa")
                                                else -> localizedUiText(currentLang, "3 types de troupe", "3 troop types", "3 Truppentypen", "3 birlik türü", "3 типа войск", "3 种部队", "3 tipi di truppa")
                                            })
                                        }
                                    )
                                }
                            }
                            OutlinedTextField(hyperalloyOwned, { hyperalloyOwned = it.filter(Char::isDigit).take(9) }, label = { Text("🧩 " + localizedUiText(currentLang, "Hyperalliage possédé", "Hyperalloy owned", "Hyperlegierung vorhanden", "Mevcut Hiperalaşım", "Гиперсплав в наличии", "现有超合金", "Iperlega posseduta")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Divider()
                            Text(localizedUiText(currentLang, "Requis : ${formatCompactFr(hyperalloyRequired.toLong())} · Manquant : ${formatCompactFr(hyperalloyMissing.toLong())}", "Required: ${formatCompactFr(hyperalloyRequired.toLong())} · Missing: ${formatCompactFr(hyperalloyMissing.toLong())}", "Benötigt: ${formatCompactFr(hyperalloyRequired.toLong())} · Fehlend: ${formatCompactFr(hyperalloyMissing.toLong())}", "Gerekli: ${formatCompactFr(hyperalloyRequired.toLong())} · Eksik: ${formatCompactFr(hyperalloyMissing.toLong())}", "Требуется: ${formatCompactFr(hyperalloyRequired.toLong())} · Не хватает: ${formatCompactFr(hyperalloyMissing.toLong())}", "需要：${formatCompactFr(hyperalloyRequired.toLong())} · 缺少：${formatCompactFr(hyperalloyMissing.toLong())}", "Necessari: ${formatCompactFr(hyperalloyRequired.toLong())} · Mancanti: ${formatCompactFr(hyperalloyMissing.toLong())}"), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                item {
                    val satelliteBands = when (satelliteRarity) {
                        "R" -> listOf(1565 to 10, 2840 to 20, 4730 to 40, 7480 to 60)
                        "SR" -> listOf(1740 to 20, 3125 to 40, 5205 to 60, 8225 to 100, 12350 to 150, 17565 to 200)
                        else -> listOf(1785 to 30, 3180 to 60, 5310 to 100, 8380 to 150, 12555 to 210, 17820 to 280, 24130 to 360, 29025 to 450, 32855 to 500)
                    }
                    val satelliteMax = satelliteBands.size * 10
                    val satelliteStart = satelliteCurrentMilestone.coerceIn(0, satelliteMax - 10) / 10
                    val satelliteEnd = satelliteTargetMilestone.coerceIn((satelliteStart + 1) * 10, satelliteMax) / 10
                    val satelliteRange = satelliteBands.subList(satelliteStart, satelliteEnd)
                    val requiredDisks = satelliteRange.sumOf { it.first }
                    val requiredPlanetCoins = satelliteRange.sumOf { it.second }
                    val missingDisks = (requiredDisks - (satelliteDisksOwned.toIntOrNull() ?: 0)).coerceAtLeast(0)
                    val missingCoins = (requiredPlanetCoins - (satelliteCoinsOwned.toIntOrNull() ?: 0)).coerceAtLeast(0)
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("🛰️ " + localizedUiText(currentLang, "Cosmos Hub · Calculateur de satellites", "Cosmos Hub · Satellite calculator", "Kosmos-Zentrum · Satellitenrechner", "Kozmos Merkezi · Uydu hesaplayıcı", "Космический центр · Калькулятор спутников", "宇宙中心 · 卫星计算器", "Centro cosmico · Calcolatore satelliti"), fontWeight = FontWeight.Bold)
                            Text(localizedUiText(currentLang, "Calcule les disques de données et pièces planétaires pour les paliers de 10 niveaux. Les coûts R, SR et SSR sont issus des tableaux communautaires XLab ; les niveaux intermédiaires ne sont pas calculés.", "Calculate Data Disks and Planet Coins for 10-level milestones. R, SR and SSR costs come from community XLab tables; intermediate levels are not calculated.", "Berechne Datendisks und Planet-Münzen für 10-Level-Meilensteine. R-, SR- und SSR-Kosten stammen aus Community-XLab-Tabellen; Zwischenstufen werden nicht berechnet.", "10 seviyelik aşamalar için Veri Diski ve Gezegen Parası hesapla. R, SR ve SSR maliyetleri topluluk XLab tablolarından alınmıştır; ara seviyeler hesaplanmaz.", "Рассчитайте диски данных и планетные монеты для этапов по 10 уровней. Стоимость R, SR и SSR взята из таблиц сообщества XLab; промежуточные уровни не рассчитываются.", "计算每 10 级阶段所需的数据盘和行星币。R、SR、SSR 成本来自社区 XLab 表格；不计算中间等级。", "Calcola dischi dati e monete planetarie per traguardi di 10 livelli. I costi R, SR e SSR provengono dalle tabelle XLab della community; i livelli intermedi non vengono calcolati."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(listOf("R", "SR", "SSR")) { rarity ->
                                    FilterChip(selected = satelliteRarity == rarity, onClick = {
                                        satelliteRarity = rarity
                                        val maxLevel = when (rarity) { "R" -> 40; "SR" -> 60; else -> 90 }
                                        satelliteCurrentMilestone = satelliteCurrentMilestone.coerceAtMost(maxLevel - 10)
                                        satelliteTargetMilestone = satelliteTargetMilestone.coerceIn(satelliteCurrentMilestone + 10, maxLevel)
                                    }, label = { Text(rarity) })
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(localizedUiText(currentLang, "Palier actuel", "Current milestone", "Aktueller Meilenstein", "Mevcut aşama", "Текущий этап", "当前阶段", "Traguardo attuale"), style = MaterialTheme.typography.labelSmall)
                                    OutlinedTextField(value = satelliteCurrentMilestone.toString(), onValueChange = {
                                        val maxLevel = when (satelliteRarity) { "R" -> 40; "SR" -> 60; else -> 90 }
                                        satelliteCurrentMilestone = ((it.toIntOrNull() ?: 0).coerceIn(0, maxLevel - 10) / 10) * 10
                                        if (satelliteTargetMilestone <= satelliteCurrentMilestone) satelliteTargetMilestone = satelliteCurrentMilestone + 10
                                    }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(localizedUiText(currentLang, "Palier cible", "Target milestone", "Ziel-Meilenstein", "Hedef aşama", "Целевой этап", "目标阶段", "Traguardo obiettivo"), style = MaterialTheme.typography.labelSmall)
                                    OutlinedTextField(value = satelliteTargetMilestone.toString(), onValueChange = {
                                        val maxLevel = when (satelliteRarity) { "R" -> 40; "SR" -> 60; else -> 90 }
                                        satelliteTargetMilestone = ((it.toIntOrNull() ?: satelliteCurrentMilestone + 10).coerceIn(satelliteCurrentMilestone + 10, maxLevel) / 10) * 10
                                    }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                }
                            }
                            OutlinedTextField(satelliteDisksOwned, { satelliteDisksOwned = it.filter(Char::isDigit).take(10) }, label = { Text("💿 " + localizedUiText(currentLang, "Disques de données possédés", "Data Disks owned", "Datendisks vorhanden", "Mevcut Veri Diskleri", "Диски данных в наличии", "现有数据盘", "Dischi dati posseduti")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(satelliteCoinsOwned, { satelliteCoinsOwned = it.filter(Char::isDigit).take(10) }, label = { Text("🪙 " + localizedUiText(currentLang, "Pièces planétaires possédées", "Planet Coins owned", "Planet-Münzen vorhanden", "Mevcut Gezegen Paraları", "Планетные монеты в наличии", "现有行星币", "Monete planetarie possedute")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Divider()
                            Text(localizedUiText(currentLang, "À réunir pour cette plage", "Required for this range", "Für diesen Bereich benötigt", "Bu aralık için gereken", "Требуется для этого диапазона", "此范围所需", "Necessario per questo intervallo"), fontWeight = FontWeight.SemiBold)
                            Text("💿 " + localizedUiText(currentLang, "Disques : ", "Disks: ", "Disks: ", "Disk: ", "Диски: ", "数据盘：", "Dischi: ") + formatCompactFr(requiredDisks.toLong()) + " · " + localizedUiText(currentLang, "manquants", "missing", "fehlend", "eksik", "не хватает", "缺少", "mancante") + " " + formatCompactFr(missingDisks.toLong()))
                            Text("🪙 " + localizedUiText(currentLang, "Pièces planétaires : ", "Planet Coins: ", "Planet-Münzen: ", "Gezegen Parası: ", "Планетные монеты: ", "行星币：", "Monete planetarie: ") + formatCompactFr(requiredPlanetCoins.toLong()) + " · " + localizedUiText(currentLang, "manquantes", "missing", "fehlend", "eksik", "не хватает", "缺少", "mancante") + " " + formatCompactFr(missingCoins.toLong()))
                            Text(localizedUiText(currentLang, "Repère documenté : un satellite SSR du niveau 0 au niveau 90 demande 135 040 disques et 2 140 pièces planétaires selon la somme des paliers publiés.", "Documented reference: one SSR satellite from level 0 to 90 requires 135,040 disks and 2,140 Planet Coins when summing the published milestones.", "Dokumentierter Richtwert: Ein SSR-Satellit von Stufe 0 bis 90 benötigt laut Summe der veröffentlichten Meilensteine 135.040 Disks und 2.140 Planet-Münzen.", "Belgelenen referans: yayımlanan aşamaların toplamına göre 0–90 SSR uydu için 135.040 disk ve 2.140 Gezegen Parası gerekir.", "Справочный показатель: для SSR-спутника с 0 до 90 требуется 135 040 дисков и 2 140 планетных монет по сумме опубликованных этапов.", "参考数据：根据已发布阶段汇总，SSR 卫星从 0 升至 90 需要 135,040 数据盘和 2,140 行星币。", "Riferimento documentato: un satellite SSR dal livello 0 al 90 richiede 135.040 dischi e 2.140 monete planetarie, sommando le tappe pubblicate."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item {
                    Text(localizedUiText(currentLang, "Autres systèmes à suivre", "Other systems to track", "Weitere Systeme", "Diğer sistemler", "Другие системы", "其他系统", "Altri sistemi da monitorare"), fontWeight = FontWeight.Bold)
                }
                item {
                    val systems = listOf(
                        Triple("🛡️", localizedUiText(currentLang, "Arsenal", "Arsenal", "Arsenal", "Cephanelik", "Арсенал", "军械库", "Arsenale"), localizedUiText(currentLang, "Niv. 15 · Équipement héros : EXP, aimants, bobines potentielles et engrenages de précision", "Lv. 15 · Hero equipment: EXP, Magnets, Potential Coils and Precision Gears", "Stufe 15 · Heldenausrüstung: EXP, Magnete, Potenzialspulen und Präzisionszahnräder", "Sv. 15 · Kahraman ekipmanı: EXP, Mıknatıs, Potansiyel Bobin ve Hassas Dişli", "Ур. 15 · Снаряжение героев: опыт, магниты, потенциальные катушки и точные шестерни", "15级 · 英雄装备：经验、磁铁、潜能线圈和精密齿轮", "Liv. 15 · Equipaggiamento eroi: EXP, magneti, bobine di potenziale e ingranaggi di precisione")),
                        Triple("🧪", localizedUiText(currentLang, "Laboratoire", "Lab", "Labor", "Laboratuvar", "Лаборатория", "实验室", "Laboratorio"), localizedUiText(currentLang, "Niv. 9 · Recherches Logistique, Économie et Militaire", "Lv. 9 · Logistics, Economy and Military research", "Stufe 9 · Forschung in Logistik, Wirtschaft und Militär", "Sv. 9 · Lojistik, Ekonomi ve Askerî araştırmalar", "Ур. 9 · Исследования логистики, экономики и военного дела", "9级 · 后勤、经济和军事研究", "Liv. 9 · Ricerche di logistica, economia e militari")),
                        Triple("🤖", localizedUiText(currentLang, "Hangar d’armure de puissance", "Power Armor Hangar", "Power-Armor-Hangar", "Güç Zırhı Hangarı", "Ангар силовой брони", "动力装甲机库", "Hangar delle armature potenziate"), localizedUiText(currentLang, "Niv. 25 · Armure du prisonnier, données d’armure, modules et noyaux I–V", "Lv. 25 · Prisoner Armor, Armor Data, modules and Core I–V", "Stufe 25 · Gefangenenrüstung, Rüstungsdaten, Module und Kerne I–V", "Sv. 25 · Mahkûm Zırhı, zırh verisi, modüller ve Çekirdek I–V", "Ур. 25 · Броня заключённого, данные брони, модули и ядра I–V", "25级 · 囚犯动力装甲、装甲数据、模块和核心 I–V", "Liv. 25 · Armatura dei prigionieri, dati armatura, moduli e nuclei I–V")),
                        Triple("🛰️", localizedUiText(currentLang, "Centre cosmique (Cosmos Hub)", "Cosmos Hub", "Kosmos-Zentrum", "Kozmos Merkezi", "Космический центр", "宇宙中心", "Centro cosmico"), localizedUiText(currentLang, "Niv. 20 · Satellites, disques de données et puces", "Lv. 20 · Satellites, Data Disks and chips", "Stufe 20 · Satelliten, Datendisks und Chips", "Sv. 20 · Uydular, Veri Diskleri ve çipler", "Ур. 20 · Спутники, диски данных и чипы", "20级 · 卫星、数据盘和芯片", "Liv. 20 · Satelliti, dischi dati e chip")),
                        Triple("🏰", localizedUiText(currentLang, "Donjon · Bureau et surveillance", "Dungeon · Office and Surveillance", "Verlies · Büro und Überwachung", "Zindan · Ofis ve Gözetim", "Подземелье · офис и наблюдение", "地牢 · 办公室与监控", "Prigione · Ufficio e sorveglianza"), localizedUiText(currentLang, "Suivi des prisonniers fugitifs et criminels, avec les salles du donjon", "Track fugitive and criminal prisoners and dungeon rooms", "Flüchtige und kriminelle Gefangene sowie Verliesräume verfolgen", "Kaçak ve suçlu mahkûmları ve zindan odalarını takip et", "Учёт беглых и преступных заключённых и помещений подземелья", "追踪逃犯、罪犯囚犯及地牢房间", "Monitora i prigionieri fuggitivi e criminali e le stanze della prigione")),
                        Triple("⚡", localizedUiText(currentLang, "Station d’énergie Forticlad", "Forticlad Energy Station", "Forticlad-Energiestation", "Forticlad Enerji İstasyonu", "Энергостанция Forticlad", "Forticlad 能源站", "Stazione energetica Forticlad"), localizedUiText(currentLang, "Niv. 30 · Production quotidienne de noyaux Forticlad", "Lv. 30 · Daily Forticlad Core supply", "Stufe 30 · Tägliche Versorgung mit Forticlad-Kernen", "Sv. 30 · Günlük Forticlad Çekirdeği üretimi", "Ур. 30 · Ежедневная выдача ядер Forticlad", "30级 · 每日供应 Forticlad 核心", "Liv. 30 · Fornitura giornaliera di nuclei Forticlad")),
                        Triple("🔬", localizedUiText(currentLang, "Laboratoire Forticlad", "Forticlad Lab", "Forticlad-Labor", "Forticlad Laboratuvarı", "Лаборатория Forticlad", "Forticlad 实验室", "Laboratorio Forticlad"), localizedUiText(currentLang, "Niv. 30 · Technologie Forticlad et Hyperalliage pour les troupes", "Lv. 30 · Forticlad Technology and Hyperalloy for troops", "Stufe 30 · Forticlad-Technologie und Hyperlegierung für Truppen", "Sv. 30 · Birlikler için Forticlad Teknolojisi ve Hiperalaşım", "Ур. 30 · Технология Forticlad и гиперсплав для войск", "30级 · 部队 Forticlad 科技和超合金", "Liv. 30 · Tecnologia Forticlad e iperlega per le truppe"))
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        systems.forEach { (icon, name, description) ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(icon, fontSize = 24.sp)
                                    Column(Modifier.weight(1f)) {
                                        Text(name, fontWeight = FontWeight.SemiBold)
                                        Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ResourceSubTab.EVENEMENTS -> {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(resourceUiText(currentLang, "event_journal"), fontWeight = FontWeight.Bold)
                            Text(localizedAppText(localizedAppText("Conserve tes résultats, scores et observations pour comparer tes propres performances entre les sessions.")), style = MaterialTheme.typography.bodySmall)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(AdviceMode.entries) { event ->
                                    FilterChip(
                                        selected = selectedTrackedEvent == event,
                                        onClick = { selectedTrackedEvent = event },
                                        label = { Text(event.titleFor(currentLang), maxLines = 1) }
                                    )
                                }
                            }
                            OutlinedTextField(eventDateInput, { eventDateInput = it }, label = { Text(localizedAppText(localizedAppText("Date (ex. 23/11/2026)"))) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(eventScoreInput, { eventScoreInput = it }, label = { Text(localizedAppText(localizedAppText("Score / dégâts / classement"))) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(eventNotesInput, { eventNotesInput = it }, label = { Text(localizedAppText(localizedAppText("Composition, ratio, remarques"))) }, minLines = 3, modifier = Modifier.fillMaxWidth())
                            Button(
                                enabled = eventDateInput.isNotBlank() || eventScoreInput.isNotBlank() || eventNotesInput.isNotBlank(),
                                onClick = {
                                    val now = Instant.now().toString()
                                    val eventId = selectedTrackedEvent.name
                                    val existing = eventRecords.firstOrNull { it.eventId == eventId && it.date == eventDateInput.trim() }
                                    val record = EventProgressRecord(
                                        id = existing?.id ?: UUID.randomUUID().toString(),
                                        eventId = eventId,
                                        eventName = selectedTrackedEvent.titleFor(currentLang),
                                        date = eventDateInput.trim(),
                                        score = eventScoreInput.trim(),
                                        notes = eventNotesInput.trim(),
                                        updatedAtIso = now
                                    )
                                    onSaveEventRecords((eventRecords.filterNot { it.id == record.id } + record).sortedByDescending { it.updatedAtIso })
                                    eventDateInput = ""; eventScoreInput = ""; eventNotesInput = ""
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(resourceUiText(currentLang, "save_result")) }
                        }
                    }
                }
                if (eventRecords.isEmpty()) {
                    item { Text(resourceUiText(currentLang, "no_event"), style = MaterialTheme.typography.bodySmall) }
                } else {
                    items(eventRecords.sortedByDescending { it.updatedAtIso }, key = { it.id }) { record ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(record.eventName, fontWeight = FontWeight.SemiBold)
                                Text(listOf(record.date, record.score).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                                if (record.notes.isNotBlank()) Text(record.notes, style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = { onSaveEventRecords(eventRecords.filterNot { it.id == record.id }) }) { Text(localizedAppText(localizedAppText("Supprimer l’entrée"))) }
                            }
                        }
                    }
                }
            }

            ResourceSubTab.BATIMENTS -> {
                val req = WARDEN_LEVELS_TABLE.firstOrNull { it.level == targetBuildingLvl }
                    ?: WARDEN_LEVELS_TABLE.first()
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                localizedAppText("Bureau du directeur (Warden Office) → Niv. $targetBuildingLvl"),
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                localizedAppText("Règle d'or dès Niv. 9 : gardez le Centre de communications à Niv. ${targetBuildingLvl - 1}."),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFBBF24)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { if (targetBuildingLvl > 2) targetBuildingLvl-- },
                                    enabled = targetBuildingLvl > 2
                                ) { Text(localizedAppText(localizedAppText("-1 Niveau"))) }
                                Button(
                                    onClick = { if (targetBuildingLvl < 30) targetBuildingLvl++ },
                                    enabled = targetBuildingLvl < 30
                                ) { Text(localizedAppText(localizedAppText("+1 Niveau"))) }
                            }
                            Text(localizedAppText("${resourceUiText(currentLang, "prerequisites")} : ${req.prereqs}"), fontWeight = FontWeight.Medium)
                            Text(localizedAppText("${resourceUiText(currentLang, "food")} : ${formatCompactFr(req.food)}"))
                            Text(localizedAppText("${resourceUiText(currentLang, "wood")} : ${formatCompactFr(req.wood)}"))
                            Text(localizedAppText("${resourceUiText(currentLang, "steel")} : ${formatCompactFr(req.steel)}"))
                            Text(localizedAppText("${resourceUiText(currentLang, "gasoline")} : ${formatCompactFr(req.gasoline)}"))
                            Text(
                                if (req.verified) resourceUiText(currentLang, "verified_source")
                                else resourceUiText(currentLang, "estimated_source"),
                                color = if (req.verified) Color(0xFF34D399) else Color(0xFFFBBF24),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            ResourceSubTab.HEROS_OBJETS -> {
                val shardCosts = mapOf(1 to 20, 2 to 40, 3 to 115, 4 to 300, 5 to 600)
                val unlockCost = if (starFrom == 0) 10 else 0
                val totalShards = unlockCost + ((starFrom + 1)..starTo).sumOf { shardCosts[it] ?: 0 }
                val owned = ownedShardsText.toIntOrNull() ?: 0
                val missing = (totalShards - owned).coerceAtLeast(0)

                val wisdomMap = mapOf(1 to 10, 2 to 50, 3 to 90, 4 to 160, 5 to 270, 6 to 380)
                val knowledgeMap = mapOf(1 to 10, 2 to 60, 3 to 110, 4 to 200, 5 to 330, 6 to 460)
                val totalWisdom = ((tomeFrom + 1)..tomeTo).sumOf { wisdomMap[it] ?: 0 }
                val totalKnowledge = ((tomeFrom + 1)..tomeTo).sumOf { knowledgeMap[it] ?: 0 }

                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(localizedAppText(localizedAppText("Éclats de héros ($starFrom★ → $starTo★)")), fontWeight = FontWeight.SemiBold)
                            Text(localizedAppText(localizedAppText("Total 1★→5★ : 1 075 éclats (+10 recrutement). Seuil 4★ recommandé : 475 éclats.")))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    starFrom = (starFrom + 1) % 5
                                    if (starTo <= starFrom) starTo = starFrom + 1
                                }) { Text(localizedAppText(localizedAppText("Départ : $starFrom★"))) }
                                Button(onClick = {
                                    starTo = if (starTo >= 5) starFrom + 1 else starTo + 1
                                }) { Text(localizedAppText(localizedAppText("Cible : $starTo★"))) }
                            }
                            OutlinedTextField(
                                value = ownedShardsText,
                                onValueChange = { ownedShardsText = it.filter { ch -> ch.isDigit() } },
                                label = { Text(localizedAppText(localizedAppText("Éclats en stock"))) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(localizedAppText(localizedAppText("Requis : $totalShards éclats · Manquants : $missing")), fontWeight = FontWeight.Medium)
                        }
                    }
                }
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(localizedAppText(localizedAppText("Tomes de troupes (Niv. $tomeFrom → $tomeTo)")), fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    tomeFrom = (tomeFrom + 1) % 6
                                    if (tomeTo <= tomeFrom) tomeTo = tomeFrom + 1
                                }) { Text(localizedAppText(localizedAppText("De : $tomeFrom"))) }
                                Button(onClick = {
                                    tomeTo = if (tomeTo >= 6) tomeFrom + 1 else tomeTo + 1
                                }) { Text(localizedAppText(localizedAppText("À : $tomeTo"))) }
                            }
                            Text(localizedAppText(localizedAppText("Seal of Wisdom : $totalWisdom")))
                            Text(localizedAppText(localizedAppText("Seal of Knowledge : $totalKnowledge")))
                            Text(
                                localizedAppText("Note : Mystery Tomes requis à partir du palier 12→13. Pour les compétences héros : Arrest & War Skill Books selon rareté."),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            ResourceSubTab.ROUTINE -> {
                item {
                    Button(
                        onClick = {
                            val base = System.currentTimeMillis()
                            routineItems = routineItems.map {
                                if (it.enabled) {
                                    it.copy(
                                        minutes = (it.durationInput.toIntOrNull() ?: it.minutes).coerceIn(1, 10080),
                                        endsAtMs = base + (it.durationInput.toIntOrNull() ?: it.minutes).coerceIn(1, 10080) * 60_000L,
                                        pausedRemainingMs = null
                                    )
                                } else {
                                    it
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            when (currentLang) {
                                AppLanguage.FR -> "Démarrer tous les cycles actifs"
                                AppLanguage.TR -> "Aktif Tüm Döngüleri Başlat"
                                AppLanguage.RU -> "Запустить все активные циклы"
                                AppLanguage.ZH -> "启动所有已启用计时器"
                                AppLanguage.DE -> "Alle aktiven Zyklen starten"
                                AppLanguage.EN -> "Start All Active Cycles"
                                AppLanguage.IT -> "Avvia tutti i cicli attivi"
                                AppLanguage.JA, AppLanguage.KO -> "Start All Active Cycles"
                            }
                        )
                    }
                }
                items(routineItems) { task ->
                    val isPaused = !task.enabled
                    val rem = if (task.enabled) {
                        task.endsAtMs?.minus(nowMs)
                    } else {
                        task.pausedRemainingMs
                    }
                    val isDue = task.enabled && rem != null && rem <= 0L
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(task.title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Switch(
                                    checked = task.enabled,
                                    onCheckedChange = { checked ->
                                        val now = System.currentTimeMillis()
                                        routineItems = routineItems.map { item ->
                                            if (item.id != task.id) return@map item
                                            if (!checked) {
                                                val frozen = item.endsAtMs?.minus(now)?.coerceAtLeast(0L)
                                                    ?: item.pausedRemainingMs
                                                item.copy(
                                                    enabled = false,
                                                    endsAtMs = null,
                                                    pausedRemainingMs = frozen
                                                )
                                            } else {
                                                val resumedEndsAt = item.pausedRemainingMs?.let { now + it }
                                                item.copy(
                                                    enabled = true,
                                                    endsAtMs = resumedEndsAt,
                                                    pausedRemainingMs = null
                                                )
                                            }
                                        }
                                    }
                                )
                            }
                            Text(task.subtitle, style = MaterialTheme.typography.bodySmall)
                            OutlinedTextField(
                                value = task.durationInput,
                                onValueChange = { value ->
                                    routineItems = routineItems.map { item ->
                                        if (item.id == task.id) item.copy(durationInput = value.filter { ch -> ch.isDigit() }.take(5)) else item
                                    }
                                },
                                label = { Text(resourceUiText(currentLang, "custom_duration")) },
                                supportingText = { Text(resourceUiText(currentLang, "duration_range")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val configuredMinutes = task.durationInput.toIntOrNull()?.coerceIn(1, 10080) ?: task.minutes
                                val labelTime = when {
                                    isDue -> "PRÊT / À COLLECTER"
                                    isPaused && rem != null -> {
                                        val sec = (rem / 1000L).coerceAtLeast(0L)
                                        String.format("%02d:%02d:%02d · PAUSE", sec / 3600, (sec % 3600) / 60, sec % 60)
                                    }
                                    rem != null -> {
                                        val sec = (rem / 1000L).coerceAtLeast(0L)
                                        String.format("%02d:%02d:%02d", sec / 3600, (sec % 3600) / 60, sec % 60)
                                    }
                                    else -> "${configuredMinutes / 60}h ($configuredMinutes min)"
                                }
                                Text(
                                    labelTime,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        isDue -> Color(0xFF34D399)
                                        isPaused -> Color(0xFF94A3B8)
                                        else -> Color(0xFFF59E0B)
                                    }
                                )
                                Button(
                                    enabled = task.durationInput.toIntOrNull() in 1..10080,
                                    onClick = {
                                    val base = System.currentTimeMillis()
                                    routineItems = routineItems.map {
                                        if (it.id == task.id) {
                                            it.copy(
                                                enabled = true,
                                                minutes = (it.durationInput.toIntOrNull() ?: it.minutes).coerceIn(1, 10080),
                                                endsAtMs = base + (it.durationInput.toIntOrNull() ?: it.minutes).coerceIn(1, 10080) * 60_000L,
                                                pausedRemainingMs = null
                                            )
                                        } else {
                                            it
                                        }
                                    }
                                }) {
                                    Text(resourceUiText(currentLang, "start"))
                                }
                            }
                        }
                    }
                }
            }
            ResourceSubTab.PROGRESSION -> {
                item {
                    ProgressionCoachScreen(
                        profileId = profileId.ifBlank { "default" },
                        language = currentLang,
                        resources = resources,
                        buildingObservations = analyses.flatMap { analysis ->
                            val observedAt = runCatching { Instant.parse(analysis.analyzedAtIso).toEpochMilli() }
                                .getOrDefault(0L)
                            analysis.buildingLevels.mapNotNull { building ->
                                val level = Regex("""\d+""").find(building.niveau)?.value?.toIntOrNull()
                                if (level == null) null else ProgressionLevelRecord(
                                    canonicalProgressionBuildingId(building.id),
                                    level,
                                    confirmed = false,
                                    updatedAtEpochMillis = observedAt
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}

private fun formatCompactFr(value: Long): String = when {
    value >= 1_000_000_000L -> String.format("%.2f B", value / 1_000_000_000.0)
    value >= 1_000_000L -> String.format("%.1f M", value / 1_000_000.0)
    value >= 1_000L -> String.format("%.0f K", value / 1_000.0)
    else -> value.toString()
}

@Composable
private fun AdviceScreen(
    heroes: List<HeroRecord>,
    robots: List<RobotRecord>,
    currentLang: AppLanguage,
    selectedMode: AdviceMode,
    onSelectMode: (AdviceMode) -> Unit,
    playerRole: PlayerRole,
    advice: TacticalAdviceResult?,
    isLoading: Boolean,
    onGenerateAdvice: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Spacer(Modifier.height(6.dp))
             Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AdviceMode.entries) { mode ->
                    FilterChip(
                        selected = selectedMode == mode,
                        onClick = { onSelectMode(mode) },
                        label = { Text(mode.titleFor(currentLang), maxLines = 1) }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161E2E))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        selectedMode.titleFor(currentLang),
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFF59E0B)
                    )
                    Text(
                        selectedMode.briefFor(currentLang),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(localizedUiText(currentLang, "Rôle : ${playerRole.labelFor(currentLang)}", "Role: ${playerRole.labelFor(currentLang)}", "Rolle: ${playerRole.labelFor(currentLang)}", "Rol: ${playerRole.labelFor(currentLang)}", "Роль: ${playerRole.labelFor(currentLang)}", "角色：${playerRole.labelFor(currentLang)}", "Ruolo: ${playerRole.labelFor(currentLang)}"), style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(6.dp))
            val heroesWithWarSkills = heroes.count { hero ->
                hero.competences.any { skill ->
                    skill.type.contains("war", ignoreCase = true) ||
                        skill.type.contains("guerre", ignoreCase = true)
                }
            }
            val heroesWithUncertainSkills = heroes.count { hero ->
                hero.competences.isEmpty() || hero.competences.any { it.incertain }
            }
            val robotsWithDetails = robots.count { robot ->
                robot.bonus.isNotBlank() || robot.competences.isNotBlank()
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(localizedAppText(localizedAppText("Contrôle des données avant recommandation")), fontWeight = FontWeight.SemiBold)
                    Text(
                        localizedAppText("Profil : ${heroes.size} héros · ${heroesWithWarSkills} avec compétence War identifiée · ${robots.size} robots · ${robotsWithDetails} avec bonus ou compétence renseigné."),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        when {
                            heroes.isEmpty() -> "Données insuffisantes : scanne tes héros pour obtenir des propositions personnalisées. Les conseils affichés resteront génériques."
                            heroesWithWarSkills == 0 -> "Compétences War non identifiées : aucune composition de héros ne sera présentée comme optimale."
                            heroesWithUncertainSkills > 0 -> "Certaines compétences sont absentes ou incertaines : les correspondances seront à confirmer dans le jeu."
                            else -> "Compétences War détectées. Cela permet des correspondances, mais pas de prouver un classement optimal sans tests de combat."
                        },
                        color = Color(0xFFFBBF24),
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (robots.isNotEmpty() && robotsWithDetails < robots.size) {
                        Text(
                            localizedAppText("Robots incomplets : renseigne leurs bonus et compétences avant de les comparer."),
                            color = Color(0xFFFBBF24),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Button(onClick = onGenerateAdvice, enabled = !isLoading) {
                Text(
                    if (isLoading) {
                        when (currentLang) {
                            AppLanguage.FR -> "Recherche Internet & photos…"
                            AppLanguage.TR -> "İnternet rehberleri aranıyor…"
                            AppLanguage.RU -> "Поиск гайдов и фото…"
                            AppLanguage.ZH -> "正在搜索攻略与图片…"
                            AppLanguage.DE -> "Suche Guides & Fotos…"
                            AppLanguage.EN -> "Searching Internet & photos…"
                            AppLanguage.IT -> "Ricerca di guide e foto su Internet…"
                            AppLanguage.JA, AppLanguage.KO -> "Searching Internet & photos…"
                        }
                    } else {
                        when (currentLang) {
                            AppLanguage.FR -> "Obtenir les conseils & photos Internet"
                            AppLanguage.TR -> "İnternet Rehberi ve Fotoğrafları Al"
                            AppLanguage.RU -> "Получить гайды и фото"
                            AppLanguage.ZH -> "获取网络攻略与图片"
                            AppLanguage.DE -> "Internet-Guides & Fotos abrufen"
                            AppLanguage.EN -> "Get Internet Guides & Photos"
                            AppLanguage.IT -> "Carica guide e foto da Internet"
                            AppLanguage.JA, AppLanguage.KO -> "Get Internet Guides & Photos"
                        }
                    }
                )
            }
        }

        advice?.let { res ->
            val adviceDate = res.generatedAt.ifBlank { res.generatedAtIso }
            val photoSources = res.sources.filter { !it.imageUrl.isNullOrBlank() }

            // Galerie horizontale de photos des guides trouvés sur Internet
            if (photoSources.isNotEmpty()) {
                item {
                    Text(
                        when (currentLang) {
                            AppLanguage.FR -> "Photos des guides Internet"
                            AppLanguage.TR -> "İnternet Rehber Fotoğrafları"
                            AppLanguage.RU -> "Фотографии из гайдов"
                            AppLanguage.ZH -> "攻略图片"
                            AppLanguage.DE -> "Fotos aus Guides"
                            AppLanguage.EN -> "Photos from Internet Guides"
                            AppLanguage.IT -> "Foto dalle guide online"
                            AppLanguage.JA, AppLanguage.KO -> "Photos from Internet Guides"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(photoSources) { src ->
                            Card(
                                modifier = Modifier
                                    .width(230.dp)
                                    .clickable { uriHandler.openUri(src.url) }
                            ) {
                                Column {
                                    AsyncImage(
                                        model = src.imageUrl,
                                        contentDescription = src.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(124.dp)
                                    )
                                    Column(Modifier.padding(10.dp)) {
                                        Text(
                                            src.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        src.detectedDate?.let { dt ->
                                            Text(
                                                dt,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF94A3B8)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(localizedAppText(localizedAppText("Synthèse (${adviceDate.take(10)})")), fontWeight = FontWeight.SemiBold)
                        Text(res.synthese)
                        Text(localizedAppText(localizedAppText("Composition : ${res.compositionRecommandee}")))
                    }
                }
            }

            if (res.troopRatioProfiles.isNotEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Text(res.troopRatioTitle ?: localizedAppText(localizedAppText("Ratios de troupes")), fontWeight = FontWeight.SemiBold)
                            Text(
                                localizedAppText("Ratios de référence : vérifie toujours les consignes du chef et les règles affichées dans l’événement."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            res.troopRatioProfiles.forEach { ratio ->
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(ratio.label, fontWeight = FontWeight.Medium)
                                    val ratioTotal = ratio.shieldbearer + ratio.bomber + ratio.shooter
                                    Text(
                                        if (ratioTotal == 100) "Total : 100 % · ratio de référence"
                                        else "Total calculé : ${ratioTotal} % · ratio incomplet à vérifier",
                                        color = if (ratioTotal == 100) Color(0xFF86EFAC) else Color(0xFFFBBF24),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    Text(
                                        localizedAppText("${ratio.shieldbearer}% Shieldbearers · ${ratio.bomber}% Bombers · ${ratio.shooter}% Shooters"),
                                        color = Color(0xFFFBBF24),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    if (ratio.roleLabel.isNotBlank()) {
                                        Text(ratio.roleLabel, style = MaterialTheme.typography.labelSmall)
                                    }
                                    if (ratio.note.isNotBlank()) {
                                        Text(ratio.note, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (res.heroRecommendations.isNotEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(localizedAppText(localizedAppText("Héros du profil — compétences correspondantes")), fontWeight = FontWeight.SemiBold)
                            Text(
                                localizedAppText("Sélection fondée sur les compétences reconnues dans ce profil. Ce n’est pas un classement de puissance ni une simulation de combat."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            res.heroRecommendations.forEach { hero ->
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(hero.titre, fontWeight = FontWeight.Medium)
                                    Text(hero.detail, style = MaterialTheme.typography.bodySmall)
                                    hero.raisonIncertitude?.let {
                                        Text(localizedAppText(localizedAppText("À vérifier : $it")), color = Color(0xFFFBBF24), style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (res.robotRecommendations.isNotEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(localizedAppText(localizedAppText("Robots du profil — correspondances à vérifier")), fontWeight = FontWeight.SemiBold)
                            Text(
                                localizedAppText("Sélection basée sur les bonus et compétences que tu as saisis. Ce n’est pas une simulation ni un classement garanti."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            res.robotRecommendations.forEach { robot ->
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(robot.titre, fontWeight = FontWeight.Medium)
                                    Text(robot.detail, style = MaterialTheme.typography.bodySmall)
                                    robot.raisonIncertitude?.let {
                                        Text(localizedAppText(localizedAppText("À vérifier : $it")), color = Color(0xFFFBBF24), style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            items(res.recommandations) { rec ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        if (!rec.imageUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = rec.imageUrl,
                                contentDescription = rec.titre,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(145.dp)
                            )
                        }
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(rec.titre, fontWeight = FontWeight.SemiBold)
                            Text(rec.detail, style = MaterialTheme.typography.bodySmall)
                            if (rec.incertain && !rec.raisonIncertitude.isNullOrBlank()) {
                                Text(
                                    localizedAppText("Incertain : ${rec.raisonIncertitude}"),
                                    color = Color(0xFFEF4444),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            if (res.informationsIncertaines.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF450A0A)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(localizedAppText(localizedAppText("AVERTISSEMENT — CONSEILS NON VÉRIFIÉS")), fontWeight = FontWeight.Bold, color = Color(0xFFFF5252))
                            res.informationsIncertaines.forEach { info ->
                                Text(localizedAppText(localizedAppText("• $info")), color = Color(0xFFFFCDD2))
                            }
                        }
                    }
                }
            }

            item {
                Text(localizedAppText(localizedAppText("Sources Internet, Photos & Dates")), fontWeight = FontWeight.SemiBold)
            }
            items(res.sources) { src ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { uriHandler.openUri(src.url) }
                ) {
                    Row(
                        Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!src.imageUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = src.imageUrl,
                                contentDescription = src.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                src.title,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFFFBBF24),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                localizedAppText("Date : ${src.detectedDate ?: adviceDate.take(10)}"),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryScreen(
    analyses: List<ScreenshotAnalysis>,
    onClearHistory: () -> Unit
) {
    val currentLang = LocalAssistantLanguage.current
    var showClearConfirmation by remember { mutableStateOf(false) }

    if (showClearConfirmation) {
        AlertDialog(
            onDismissRequest = { showClearConfirmation = false },
            title = { Text(localizedAppText(localizedAppText("Effacer l’historique ?"))) },
            text = { Text(localizedAppText(localizedAppText("Toutes les analyses enregistrées dans l’historique seront supprimées. Cette action est irréversible."))) },
            confirmButton = {
                TextButton(onClick = {
                    onClearHistory()
                    showClearConfirmation = false
                }) { Text(localizedAppText(localizedAppText("Effacer"))) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmation = false }) { Text(localizedAppText(localizedAppText("Annuler"))) }
            }
        )
    }

    if (analyses.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(localizedAppText(localizedAppText("Historique vide. Appuyez sur « Analyser l’écran » pour enregistrer votre première capture.")))
        }
        return
    }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = { showClearConfirmation = true }) {
                Icon(Icons.Outlined.DeleteSweep, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(localizedAppText(localizedAppText("Effacer l’historique")))
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
                        Text(localizedCaptureCategory(currentLang, item.typeCapture), fontWeight = FontWeight.SemiBold)
                        Text(
                            item.analyzedAtIso.take(19).replace('T', ' '),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF94A3B8)
                        )
                        Text(localizedCaptureSummary(item, currentLang), style = MaterialTheme.typography.bodySmall)
                        if (item.champsIncertains.isNotEmpty()) {
                            Text(
                                localizedAppText("${item.champsIncertains.size} champ(s) incertain(s)"),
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
}


@Composable
private fun SettingsScreen(
    currentLang: AppLanguage,
    onChangeLanguage: (AppLanguage) -> Unit,
    auth: SupabaseAuthRepository,
    onOpenAccount: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var session by remember { mutableStateOf(auth.currentSession()) }
    var busy by remember { mutableStateOf(false) }
    var showSignOutConfirmation by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        session = auth.currentSession()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF151C27)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        localizedUiText(currentLang, "Langue de l’application", "App language", "App-Sprache", "Uygulama dili", "Язык приложения", "应用语言", "Lingua dell’app"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        localizedUiText(currentLang, "Choisis la langue utilisée dans l’application. Ton choix est enregistré automatiquement sur cet appareil.", "Choose the language used in the app. Your choice is saved automatically on this device.", "Wähle die Sprache der App. Deine Auswahl wird automatisch auf diesem Gerät gespeichert.", "Uygulama dilini seç. Seçimin bu cihaza otomatik kaydedilir.", "Выберите язык приложения. Выбор автоматически сохраняется на этом устройстве.", "选择应用语言。你的选择会自动保存在此设备上。", "Scegli la lingua dell’app. La scelta viene salvata automaticamente su questo dispositivo."),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB8C3D1)
                    )
                    LanguageSelectorRow(currentLang = currentLang, onChangeLang = onChangeLanguage)
                }
            }
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF151C27)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        localizedUiText(currentLang, "Compte de connexion", "Login account", "Anmeldekonto", "Giriş hesabı", "Аккаунт входа", "登录账户", "Account di accesso"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (session != null) {
                        Text(
                            localizedUiText(currentLang, "Connecté avec : ${session?.email.orEmpty()}", "Signed in as: ${session?.email.orEmpty()}", "Angemeldet als: ${session?.email.orEmpty()}", "${session?.email.orEmpty()} olarak giriş yapıldı", "Вы вошли как: ${session?.email.orEmpty()}", "当前账号：${session?.email.orEmpty()}", "Connesso come: ${session?.email.orEmpty()}"),
                            color = Color(0xFF86EFAC),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            localizedUiText(currentLang, "La déconnexion ne supprime pas tes données de jeu enregistrées sur cet appareil. Tu pourras ensuite te connecter avec un autre compte.", "Signing out does not delete game data saved on this device. You can then sign in with another account.", "Beim Abmelden werden lokal gespeicherte Spieldaten nicht gelöscht. Danach kannst du dich mit einem anderen Konto anmelden.", "Çıkış yapmak bu cihazda kayıtlı oyun verilerini silmez. Ardından başka bir hesapla giriş yapabilirsin.", "Выход не удаляет игровые данные, сохранённые на устройстве. После этого можно войти в другой аккаунт.", "退出登录不会删除保存在此设备上的游戏数据。之后可以使用其他账号登录。", "La disconnessione non elimina i dati di gioco salvati su questo dispositivo. Potrai poi accedere con un altro account."),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFB8C3D1)
                        )
                        OutlinedButton(
                            onClick = { showSignOutConfirmation = true },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (busy) CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp)
                            else Icon(Icons.Outlined.Logout, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(localizedUiText(currentLang, "Se déconnecter", "Sign out", "Abmelden", "Çıkış yap", "Выйти", "退出登录", "Disconnetti"))
                        }
                    } else {
                        Text(
                            localizedUiText(currentLang, "Aucun compte connecté. Ouvre la rubrique Alliance pour te connecter ou créer un compte.", "No account is signed in. Open the Alliance section to sign in or create an account.", "Kein Konto angemeldet. Öffne den Bereich Allianz, um dich anzumelden oder ein Konto zu erstellen.", "Giriş yapılmış hesap yok. Giriş yapmak veya hesap oluşturmak için İttifak bölümünü aç.", "Нет подключённого аккаунта. Откройте раздел «Альянс», чтобы войти или создать аккаунт.", "当前没有登录账号。请打开联盟栏目登录或创建账号。", "Nessun account connesso. Apri la sezione Alleanza per accedere o creare un account."),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFB8C3D1)
                        )
                        Button(onClick = onOpenAccount, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Outlined.AccountCircle, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(localizedUiText(currentLang, "Se connecter / changer de compte", "Sign in / change account", "Anmelden / Konto wechseln", "Giriş yap / hesap değiştir", "Войти / сменить аккаунт", "登录 / 切换账号", "Accedi / cambia account"))
                        }
                    }
                    message?.let {
                        Text(it, color = if (isError) Color(0xFFFCA5A5) else Color(0xFF86EFAC), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }

    if (showSignOutConfirmation) {
        AlertDialog(
            onDismissRequest = { if (!busy) showSignOutConfirmation = false },
            title = { Text(localizedUiText(currentLang, "Confirmer la déconnexion", "Confirm sign out", "Abmeldung bestätigen", "Çıkışı onayla", "Подтвердите выход", "确认退出登录", "Conferma disconnessione")) },
            text = { Text(localizedUiText(currentLang, "Veux-tu vraiment te déconnecter de ce compte ?", "Do you really want to sign out of this account?", "Möchtest du dich wirklich von diesem Konto abmelden?", "Bu hesaptan çıkış yapmak istiyor musun?", "Вы действительно хотите выйти из этого аккаунта?", "确定要退出此账号吗？", "Vuoi davvero disconnetterti da questo account?")) },
            confirmButton = {
                Button(
                    enabled = !busy,
                    onClick = {
                        showSignOutConfirmation = false
                        scope.launch {
                            busy = true
                            auth.signOut()
                                .onSuccess {
                                    session = null
                                    message = localizedUiText(currentLang, "Déconnexion effectuée. Tu peux maintenant choisir un autre compte.", "Signed out. You can now choose another account.", "Abmeldung abgeschlossen. Du kannst jetzt ein anderes Konto auswählen.", "Çıkış yapıldı. Artık başka bir hesap seçebilirsin.", "Вы вышли из аккаунта. Теперь можно выбрать другой.", "已退出登录。现在可以选择其他账号。", "Disconnessione effettuata. Ora puoi scegliere un altro account.")
                                    isError = false
                                }
                                .onFailure {
                                    message = localizedFailureMessage(currentLang, it, "Déconnexion impossible.")
                                    isError = true
                                }
                            busy = false
                        }
                    }
                ) { Text(localizedUiText(currentLang, "Confirmer", "Confirm", "Bestätigen", "Onayla", "Подтвердить", "确认", "Conferma")) }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirmation = false }, enabled = !busy) {
                    Text(localizedUiText(currentLang, "Annuler", "Cancel", "Abbrechen", "İptal", "Отмена", "取消", "Annulla"))
                }
            }
        )
    }
}

@Composable
private fun SupabaseAccountCard(onChangeLanguage: (AppLanguage) -> Unit) {
    val currentLang = LocalAssistantLanguage.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = remember(context) { SupabaseAuthRepository(context) }
    val profilePrefs = remember(context) { context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE) }
    val profileJson = remember { Json { ignoreUnknownKeys = true } }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var session by remember { mutableStateOf(auth.currentSession()) }
    var createAccount by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    val savedAllianceAtStart = remember {
        runCatching {
            profileJson.decodeFromString<AllianceWorkspace>(
                profilePrefs.getString("alliance_workspace", "{}") ?: "{}"
            )
        }.getOrDefault(AllianceWorkspace())
    }
    var signupPlayerName by remember { mutableStateOf(savedAllianceAtStart.ownProfile.playerName) }
    var signupServer by remember { mutableStateOf(savedAllianceAtStart.server) }
    var signupAllianceTag by remember { mutableStateOf(savedAllianceAtStart.allianceName) }
    var signupRank by remember { mutableStateOf(savedAllianceAtStart.ownProfile.rank) }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF151C27)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text(localizedAppText(localizedAppText("Compte & sauvegarde cloud")), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                localizedAppText("Connecte ton compte pour synchroniser ton profil de joueur et tes héros dans l'espace cloud sécurisé."),
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFB8C3D1)
            )
            if (session != null) {
                Text(localizedAppText(localizedAppText("Session enregistrée : ${session?.email.orEmpty()}")), color = Color(0xFF86EFAC), style = MaterialTheme.typography.bodyMedium)
                Text(
                    localizedAppText("Les jetons sont chiffrés avec Android Keystore. La synchronisation du profil se lance depuis le formulaire joueur ci-dessous."),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFBBF24)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                busy = true
                                auth.refreshSession()
                                    .onSuccess { session = it; message = localizedUiText(currentLang, "Session actualisée.", "Session refreshed.", "Sitzung aktualisiert.", "Oturum yenilendi.", "Сеанс обновлён.", "会话已刷新。", "Sessione aggiornata."); isError = false }
                                    .onFailure { message = localizedFailureMessage(currentLang, it, "Actualisation impossible."); isError = true }
                                busy = false
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) { Text(localizedAppText(localizedAppText("Actualiser"))) }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                busy = true
                                auth.signOut()
                                    .onSuccess { session = null; message = localizedUiText(currentLang, "Déconnexion effectuée.", "Signed out.", "Abgemeldet.", "Oturum kapatıldı.", "Вы вышли из аккаунта.", "已退出登录。", "Disconnessione effettuata."); isError = false }
                                    .onFailure { message = localizedFailureMessage(currentLang, it, "Déconnexion impossible."); isError = true }
                                busy = false
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) { Text(localizedAppText(localizedAppText("Déconnexion"))) }
                }
            } else {
                Text(localizedUiText(currentLang, "Langue de l’application", "App language", "App-Sprache", "Uygulama dili", "Язык приложения", "应用语言", "Lingua dell’app"), style = MaterialTheme.typography.labelLarge)
                LanguageSelectorRow(currentLang = currentLang, onChangeLang = onChangeLanguage)
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.trim() },
                    label = { Text(localizedAppText(localizedAppText("Adresse e-mail"))) },
                    singleLine = true,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(localizedAppText(localizedAppText("Mot de passe (8 caractères minimum)"))) },
                    singleLine = true,
                    enabled = !busy,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (createAccount) {
                    HorizontalDivider(color = Color(0xFF334155))
                    Text(localizedAppText(localizedAppText("Profil joueur et alliance")), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(localizedAppText(localizedAppText("Ces informations sont enregistrées pendant la création du compte. Tu n'auras pas à refaire une inscription dans l'espace Alliance.")), style = MaterialTheme.typography.bodySmall, color = Color(0xFFB8C3D1))
                    OutlinedTextField(
                        value = signupPlayerName,
                        onValueChange = { signupPlayerName = it.take(40) },
                        label = { Text(localizedAppText(localizedAppText("Pseudo dans Land of Jail"))) },
                        singleLine = true,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = signupServer,
                        onValueChange = { signupServer = it.filter(Char::isDigit).take(6) },
                        label = { Text(localizedAppText(localizedAppText("Serveur (ex. 311)"))) },
                        singleLine = true,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = signupAllianceTag,
                        onValueChange = { signupAllianceTag = it.take(12) },
                        label = { Text(localizedAppText(localizedAppText("Tag de l'alliance"))) },
                        singleLine = true,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(localizedAppText(localizedAppText("Ton rang actuel")), style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(AllianceRank.entries) { rank ->
                            FilterChip(
                                selected = signupRank == rank,
                                onClick = { signupRank = rank },
                                enabled = !busy,
                                label = { Text(rank.name) }
                            )
                        }
                    }
                    Text(localizedAppText(localizedAppText("Choisis R5 uniquement si tu crées un nouvel espace d'alliance. Pour rejoindre une alliance existante, indique ton rang actuel : ta demande sera transmise aux responsables.")), style = MaterialTheme.typography.bodySmall, color = Color(0xFFFBBF24))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { createAccount = !createAccount; message = null }, enabled = !busy) {
                        Text(if (createAccount) localizedAppText(localizedAppText("J'ai déjà un compte")) else localizedAppText(localizedAppText("Créer un compte")))
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            scope.launch {
                                busy = true
                                message = null
                                if (createAccount) {
                                    val player = savedAllianceAtStart.ownProfile.copy(
                                        id = savedAllianceAtStart.ownProfile.id.ifBlank { UUID.randomUUID().toString() },
                                        playerName = signupPlayerName.trim(),
                                        server = signupServer.trim(),
                                        allianceName = signupAllianceTag.trim(),
                                        rank = signupRank,
                                        updatedAtIso = Instant.now().toString()
                                    )
                                    val signupWorkspace = savedAllianceAtStart.copy(
                                        server = signupServer.trim(),
                                        allianceName = signupAllianceTag.trim(),
                                        ownProfile = player
                                    )
                                    profilePrefs.edit()
                                        .putString("alliance_workspace", profileJson.encodeToString(signupWorkspace))
                                        .apply()
                                }
                                val result = if (createAccount) auth.signUp(email, password) else auth.signIn(email, password)
                                result.onSuccess { outcome ->
                                    session = outcome.session ?: auth.currentSession()
                                    message = outcome.message
                                    isError = false
                                    val activeSession = session
                                    val savedAlliance = runCatching {
                                        profileJson.decodeFromString<AllianceWorkspace>(
                                            profilePrefs.getString("alliance_workspace", "{}") ?: "{}"
                                        )
                                    }.getOrDefault(AllianceWorkspace())
                                    if (activeSession != null &&
                                        profilePrefs.getString("cloud_alliance_id", "").isNullOrBlank() &&
                                        savedAlliance.ownProfile.playerName.isNotBlank() &&
                                        savedAlliance.server.isNotBlank() &&
                                        savedAlliance.allianceName.isNotBlank()
                                    ) {
                                        val isInitialR5 = savedAlliance.ownProfile.rank == AllianceRank.R5
                                        val registration = if (isInitialR5) {
                                            auth.createAlliance(savedAlliance.server, savedAlliance.allianceName)
                                        } else {
                                            auth.submitAllianceJoinRequest(
                                                savedAlliance.server,
                                                savedAlliance.allianceName,
                                                savedAlliance.ownProfile.playerName,
                                                savedAlliance.ownProfile.rank.name
                                            )
                                        }
                                        registration.onSuccess { id ->
                                            if (isInitialR5) {
                                                profilePrefs.edit().putString("cloud_alliance_id", id).apply()
                                                message = localizedUiText(currentLang, "Compte connecté. Espace créé : tu es directement R5.", "Account connected. Workspace created: you are now R5.", "Konto verbunden. Bereich erstellt: Du bist jetzt R5.", "Hesap bağlandı. Alan oluşturuldu: artık R5'sin.", "Аккаунт подключён. Пространство создано: теперь вы R5.", "账户已连接。空间已创建：你现在是 R5。", "Account collegato. Spazio creato: ora sei R5.")
                                            } else {
                                                message = localizedUiText(currentLang, "Compte connecté. Demande envoyée aux R4/R5 de ${savedAlliance.allianceName}.", "Account connected. Request sent to the R4/R5 officers of ${savedAlliance.allianceName}.", "Konto verbunden. Anfrage an die R4/R5-Offiziere von ${savedAlliance.allianceName} gesendet.", "Hesap bağlandı. ${savedAlliance.allianceName} ittifakının R4/R5 yetkililerine istek gönderildi.", "Аккаунт подключён. Запрос отправлен офицерам R4/R5 альянса ${savedAlliance.allianceName}.", "账户已连接。申请已发送给 ${savedAlliance.allianceName} 联盟的 R4/R5 管理员。", "Account collegato. Richiesta inviata agli ufficiali R4/R5 di ${savedAlliance.allianceName}.")
                                            }
                                        }.onFailure {
                                            message = localizedUiText(currentLang, "Compte connecté. Profil conservé ; inscription d'alliance impossible. Vérifie le serveur et le tag.", "Account connected. Profile saved; alliance registration failed. Check the server and alliance tag.", "Konto verbunden. Profil gespeichert; die Allianzregistrierung ist fehlgeschlagen. Prüfe Server und Tag.", "Hesap bağlandı. Profil kaydedildi; ittifak kaydı başarısız. Sunucuyu ve etiketi kontrol et.", "Аккаунт подключён. Профиль сохранён; не удалось зарегистрировать альянс. Проверьте сервер и тег.", "账户已连接。档案已保存；联盟注册失败。请检查服务器和标签。", "Account collegato. Profilo salvato; registrazione dell'alleanza non riuscita. Controlla server e tag.")
                                            isError = true
                                        }
                                    }
                                }.onFailure {
                                    message = localizedFailureMessage(currentLang, it, "Une erreur est survenue.")
                                    isError = true
                                }
                                busy = false
                            }
                        },
                        enabled = !busy && email.isNotBlank() && password.length >= 8 &&
                            (!createAccount || (signupPlayerName.isNotBlank() && signupServer.isNotBlank() && signupAllianceTag.isNotBlank()))
                    ) {
                        if (busy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Text(if (createAccount) localizedAppText(localizedAppText("S'inscrire")) else localizedAppText(localizedAppText("Se connecter")))
                        }
                    }
                }
                if (email.contains("@")) {
                    TextButton(
                        onClick = {
                            scope.launch {
                                busy = true
                                message = null
                                auth.resendSignupConfirmation(email)
                                    .onSuccess { message = it; isError = false }
                                    .onFailure { message = localizedFailureMessage(currentLang, it, "Renvoi impossible."); isError = true }
                                busy = false
                            }
                        },
                        enabled = !busy
                    ) {
                        Text(localizedAppText(localizedAppText("Renvoyer l'e-mail de confirmation")))
                    }
                }
            }
            message?.let {
                Text(
                    it,
                    color = if (isError) Color(0xFFFCA5A5) else Color(0xFF86EFAC),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}


private data class AllianceMessageTemplate(
    val category: String,
    val title: String,
    val description: String,
    val body: String
)

private val ALLIANCE_MESSAGE_TEMPLATES = listOf(
    AllianceMessageTemplate("recruitment", "Recrutement YRo · Serveur 311", "Présentation chaleureuse de l'alliance avec dessin ASCII.", """[color=#F4C2C2,AAAAAA] ┻┳|―-∩
┳┻|　　ヽ
┻┳|　●   |
┳┻|▼) _ノ Alliance Top,SBD,PRO,
┻┳|￣　)  YRO,TRK Serveur 311
┻ﾐ(￣  ／Entraide,famille.
┻┳T￣| serveur, tranquille .viens nous voir!!!"""),
    AllianceMessageTemplate("welcome", "Bienvenue dans YRo", "Accueil simple pour un nouveau membre.", """[color=#F4C2C2,AAAAAA]Bienvenue chez YRo !
Ici, on avance ensemble, on s'entraide et on garde une bonne ambiance.
Installe-toi, pose tes questions et amuse-toi avec nous !"""),
    AllianceMessageTemplate("help", "Entraide entre membres", "Encourager les questions et les coups de main.", """[color=#F4C2C2,AAAAAA]Chez YRo, personne n'est laissé de côté !
Besoin d'un conseil, d'un coup de main ou d'une info ?
Écris dans le chat : on est là pour s'entraider."""),
    AllianceMessageTemplate("motivation", "Motivation de l'équipe", "Petit message positif pour faire vivre le chat.", """[color=#F4C2C2,AAAAAA]Une alliance forte, c'est une équipe qui joue ensemble !
Partageons nos astuces, nos réussites et nos questions.
Chaque participation compte. Merci à tous pour votre énergie !"""),
    AllianceMessageTemplate("cage", "Rappel · Événement de la Cage", "Rappel à adapter selon les consignes du R5.", """[color=#FF0011,AAAAAA]NESSUN RADUNO DI BESTIE DURANTE L'EVENTO DELLA GABBIA! GRAZIE

   ∧,,∧
（´･ω･)      ∧_∧
⊂( ⊆ ￣ つ*))'Д'  )
　＼　 ／  ⊂ ⊂~ﾉ
　　と丿 ⊂と_ノ"""),
    AllianceMessageTemplate("event", "Annonce d'événement", "Modèle neutre : complète l'heure et les consignes.", """[color=#F4C2C2,AAAAAA]Rappel événement !
Rendez-vous : [heure à compléter]
Préparation / consignes : [à compléter]
Merci de vérifier les annonces et de prévenir l'alliance si tu ne peux pas participer.""")
)

@Composable
private fun AllianceMessageTemplatesCard(language: AppLanguage) {
    val context = LocalContext.current
    var category by remember { mutableStateOf("all") }
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var selectedTemplate by remember { mutableStateOf<AllianceMessageTemplate?>(null) }
    var draft by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }
    val categoryOptions = listOf(
        "all" to localizedUiText(language, "Toutes les catégories", "All categories", "Alle Kategorien", "Tüm kategoriler", "Все категории", "所有类别", "Tutte le categorie"),
        "recruitment" to localizedUiText(language, "Recrutement", "Recruitment", "Rekrutierung", "Üye alımı", "Набор", "招募", "Reclutamento"),
        "welcome" to localizedUiText(language, "Bienvenue", "Welcome", "Willkommen", "Hoş geldin", "Приветствие", "欢迎", "Benvenuto"),
        "help" to localizedUiText(language, "Entraide", "Mutual help", "Gegenseitige Hilfe", "Yardımlaşma", "Взаимопомощь", "互助", "Aiuto reciproco"),
        "motivation" to localizedUiText(language, "Motivation", "Motivation", "Motivation", "Motivasyon", "Мотивация", "鼓励", "Motivazione"),
        "cage" to localizedUiText(language, "Cage et règles", "Cage and rules", "Käfig und Regeln", "Kafes ve kurallar", "Клетка и правила", "试炼笼与规则", "Gabbia e regole"),
        "event" to localizedUiText(language, "Événements", "Events", "Events", "Etkinlikler", "События", "活动", "Eventi")
    )
    val visibleTemplates = ALLIANCE_MESSAGE_TEMPLATES.filter { category == "all" || it.category == category }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(localizedUiText(language, "Suggestions de messages", "Message suggestions", "Nachrichtenvorschläge", "Mesaj önerileri", "Предложения сообщений", "消息建议", "Suggerimenti di messaggi"), fontWeight = FontWeight.Bold)
            Text(
                localizedUiText(language, "Des modèles prêts à copier dans le chat du jeu. Tu peux les charger, les modifier et conserver les couleurs BBCode ainsi que les dessins ASCII.", "Ready-to-copy templates for the game chat. Load and edit them while keeping BBCode colors and ASCII art.", "Vorlagen zum Kopieren in den Spielchat. Du kannst sie laden und bearbeiten; BBCode-Farben und ASCII-Zeichnungen bleiben erhalten.", "Oyun sohbetine kopyalanmaya hazır şablonlar. BBCode renklerini ve ASCII çizimlerini koruyarak düzenleyebilirsin.", "Шаблоны для игрового чата. Их можно загрузить и изменить, сохранив цвета BBCode и ASCII-рисунки.", "可复制到游戏聊天的模板。你可以编辑，同时保留 BBCode 颜色和 ASCII 图案。", "Modelli pronti da copiare nella chat del gioco. Puoi caricarli e modificarli mantenendo colori BBCode e disegni ASCII."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Box {
                OutlinedButton(onClick = { categoryMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(categoryOptions.firstOrNull { it.first == category }?.second ?: categoryOptions.first().second)
                }
                DropdownMenu(expanded = categoryMenuExpanded, onDismissRequest = { categoryMenuExpanded = false }) {
                    categoryOptions.forEach { option ->
                        DropdownMenuItem(text = { Text(option.second) }, onClick = {
                            category = option.first
                            categoryMenuExpanded = false
                        })
                    }
                }
            }
            visibleTemplates.forEach { template ->
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF202B3A))) {
                    Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(template.title, fontWeight = FontWeight.SemiBold)
                        Text(template.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(onClick = {
                            selectedTemplate = template
                            draft = template.body
                            notice = null
                        }, modifier = Modifier.align(Alignment.End)) {
                            Icon(Icons.Outlined.Edit, contentDescription = null)
                            Spacer(Modifier.width(5.dp))
                            Text(localizedUiText(language, "Charger et modifier", "Load and edit", "Laden und bearbeiten", "Yükle ve düzenle", "Загрузить и изменить", "载入并编辑", "Carica e modifica"))
                        }
                    }
                }
            }
            if (selectedTemplate != null || draft.isNotBlank()) {
                Text(selectedTemplate?.title ?: localizedUiText(language, "Message personnalisé", "Custom message", "Eigene Nachricht", "Özel mesaj", "Своё сообщение", "自定义消息", "Messaggio personalizzato"), fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(2000) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 5,
                    maxLines = 14,
                    label = { Text(localizedUiText(language, "Texte à copier", "Text to copy", "Zu kopierender Text", "Kopyalanacak metin", "Текст для копирования", "要复制的文本", "Testo da copiare")) }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = {
                        draft = ""
                        selectedTemplate = null
                        notice = null
                    }, modifier = Modifier.weight(1f)) {
                        Text(localizedUiText(language, "Effacer", "Clear", "Leeren", "Temizle", "Очистить", "清空", "Pulisci"))
                    }
                    Button(onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Suggestion alliance", draft))
                        notice = localizedUiText(language, "Message copié. Tu peux le coller dans le jeu.", "Message copied. You can paste it in the game.", "Nachricht kopiert. Du kannst sie im Spiel einfügen.", "Mesaj kopyalandı. Oyuna yapıştırabilirsin.", "Сообщение скопировано. Его можно вставить в игру.", "消息已复制，可以粘贴到游戏中。", "Messaggio copiato. Puoi incollarlo nel gioco.")
                    }, enabled = draft.isNotBlank(), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                        Spacer(Modifier.width(5.dp))
                        Text(localizedUiText(language, "Copier", "Copy", "Kopieren", "Kopyala", "Копировать", "复制", "Copia"))
                    }
                }
                notice?.let { Text(it, color = Color(0xFF86EFAC), style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}


@Composable
private fun AllianceScreen(
    language: AppLanguage,
    onChangeLanguage: (AppLanguage) -> Unit,
    workspace: AllianceWorkspace,
    heroes: List<HeroRecord>,
    robots: List<RobotRecord>,
    currentPowerText: String,
    onSaveWorkspace: (AllianceWorkspace) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cloudAuth = remember(context) { SupabaseAuthRepository(context) }
    val accountPrefs = remember(context) {
        context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
    }
    var cloudRosterBusy by remember { mutableStateOf(false) }
    var cloudRosterMessage by remember { mutableStateOf<String?>(null) }
    var cloudRosterError by remember { mutableStateOf(false) }
    var cloudCanManageRanks by remember { mutableStateOf(false) }
    var cloudMemberIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var cloudVerificationRoster by remember { mutableStateOf<List<AlliancePlayerProfile>>(emptyList()) }
    var cloudProfileVerifications by remember { mutableStateOf<List<SupabaseAuthRepository.AllianceProfileVerification>>(emptyList()) }
    var profileVerificationBusyFor by remember { mutableStateOf<String?>(null) }
    var profileVerificationMessage by remember { mutableStateOf<String?>(null) }
    var profileVerificationError by remember { mutableStateOf(false) }
    var expandedRankMenuFor by remember { mutableStateOf<String?>(null) }
    var rankChangeBusyFor by remember { mutableStateOf<String?>(null) }
    var rankChangeMessage by remember { mutableStateOf<String?>(null) }
    var rankChangeError by remember { mutableStateOf(false) }
    var cloudSyncBusy by remember { mutableStateOf(false) }
    var cloudSyncMessage by remember { mutableStateOf<String?>(null) }
    var cloudSyncError by remember { mutableStateOf(false) }
    var joinRequests by remember { mutableStateOf<List<SupabaseAuthRepository.AllianceJoinRequest>>(emptyList()) }
    var joinRequestsBusy by remember { mutableStateOf(false) }
    var joinRequestsMessage by remember { mutableStateOf<String?>(null) }
    var joinRequestBusy by remember { mutableStateOf(false) }
    var joinRequestError by remember { mutableStateOf(false) }
    var joinRequestMessage by remember { mutableStateOf<String?>(null) }
    var allianceMessages by remember { mutableStateOf<List<SupabaseAuthRepository.AllianceMessage>>(emptyList()) }
    var allianceMemberNotifications by remember { mutableStateOf<List<SupabaseAuthRepository.AllianceMemberNotification>>(emptyList()) }
    var allianceNotificationsNotice by remember { mutableStateOf<String?>(null) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            FcmPushManager.syncToken(context)
            allianceNotificationsNotice = "Notifications push activées sur cet appareil."
        } else {
            allianceNotificationsNotice = "Les annonces restent dans la boîte de réception, mais les notifications push sont désactivées."
        }
    }
    var allianceSendToAllDraft by remember { mutableStateOf(false) }
    var allianceMessageTitleDraft by remember { mutableStateOf("") }
    var allianceMessageCategory by remember { mutableStateOf("general") }
    var allianceMessagePinnedDraft by remember { mutableStateOf(false) }
    var allianceCategoryMenuExpanded by remember { mutableStateOf(false) }
    var allianceMessageDraft by remember { mutableStateOf("") }
    var allianceMessagesBusy by remember { mutableStateOf(false) }
    var allianceMessagesNotice by remember { mutableStateOf<String?>(null) }
    var allianceMessagesError by remember { mutableStateOf(false) }
    var cloudMyRank by remember { mutableStateOf<String?>(null) }
    var appDeveloper by remember { mutableStateOf(false) }
    var joinRequestsError by remember { mutableStateOf(false) }
    var playerName by remember(workspace.ownProfile.playerName) { mutableStateOf(workspace.ownProfile.playerName) }
    var server by remember(workspace.server) { mutableStateOf(workspace.server) }
    var allianceName by remember(workspace.allianceName) { mutableStateOf(workspace.allianceName) }
    var rank by remember(workspace.ownProfile.rank) { mutableStateOf(workspace.ownProfile.rank) }
    var ownRobotSummary by remember(workspace.ownProfile.robotSummary) { mutableStateOf(workspace.ownProfile.robotSummary) }
    var showAddMember by remember { mutableStateOf(false) }
    var memberName by remember { mutableStateOf("") }
    var memberPower by remember { mutableStateOf("") }
    var memberRank by remember { mutableStateOf(AllianceRank.R1) }
    var memberSkills by remember { mutableStateOf("") }
    var memberRobots by remember { mutableStateOf("") }
    var selectedEvent by remember { mutableStateOf(AdviceMode.TRIAL_CAGE) }
    var simulation by remember { mutableStateOf<List<String>>(emptyList()) }
    val isOfficer = rank == AllianceRank.R5 || rank == AllianceRank.R4
    val ownHeroSummary = remember(heroes) {
        heroes.sortedByDescending { it.competences.size }.joinToString("\n") { hero ->
            val skills = hero.competences.joinToString("; ") { skill ->
                listOf(skill.nom, skill.niveau, skill.description.orEmpty()).filter { it.isNotBlank() }.joinToString(" ")
            }
            "${hero.nom}: ${skills.ifBlank { "compétences non renseignées" }}"
        }
    }

    LaunchedEffect(cloudAuth.currentSession()?.user_id) {
        if (cloudAuth.currentSession() != null) {
            FcmPushManager.syncToken(context)
        }
    }

    LaunchedEffect(isOfficer) {
        val linkedAllianceId = accountPrefs.getString("cloud_alliance_id", "").orEmpty()
        if (isOfficer && cloudAuth.currentSession() != null && linkedAllianceId.isNotBlank()) {
            cloudAuth.fetchPendingAllianceJoinRequests(linkedAllianceId).onSuccess { pending ->
                joinRequests = pending
                val previousIds = accountPrefs.getStringSet("notified_join_request_ids", emptySet()).orEmpty().toSet()
                val currentIds = pending.map { it.id }.toSet()
                val newCount = (currentIds - previousIds).size
                if (newCount > 0) notifyAllianceJoinRequests(context, newCount)
                accountPrefs.edit().putStringSet("notified_join_request_ids", previousIds + currentIds).apply()
            }
        }
    }

    LaunchedEffect(cloudAuth.currentSession() != null, accountPrefs.getString("cloud_alliance_id", "")) {
        val linkedAllianceId = accountPrefs.getString("cloud_alliance_id", "").orEmpty()
        if (cloudAuth.currentSession() != null && linkedAllianceId.isNotBlank()) {
            val developer = cloudAuth.isAppDeveloper().getOrDefault(false)
            val cloudRank = cloudAuth.fetchMyAllianceRank(linkedAllianceId).getOrNull()
            cloudMyRank = cloudRank
            appDeveloper = developer
            val canManage = cloudRank == "R5" || (developer && cloudRank == "R4")
            cloudCanManageRanks = canManage
            cloudAuth.fetchAllianceMessages(linkedAllianceId)
                .onSuccess {
                    allianceMessages = it
                    allianceMessagesNotice = null
                }
                .onFailure {
                    allianceMessagesNotice = localizedFailureMessage(language, it, "Chargement des messages impossible.")
                    allianceMessagesError = true
                }
            cloudAuth.fetchAllianceMemberNotifications(linkedAllianceId)
                .onSuccess {
                    allianceMemberNotifications = it
                    allianceNotificationsNotice = null
                }
                .onFailure {
                    allianceNotificationsNotice = localizedFailureMessage(language, it, "Chargement des notifications impossible.")
                }
            cloudAuth.fetchAllianceRoster(linkedAllianceId).onSuccess { cloudMembers ->
                cloudVerificationRoster = cloudMembers
                cloudMemberIds = cloudMembers.map { it.id }.toSet()
                if (canManage) {
                    val cloudNames = cloudMembers.map { it.playerName.lowercase() }.toSet()
                    val mergedMembers = cloudMembers.map { cloudMember ->
                        val local = workspace.members.firstOrNull {
                            it.playerName.equals(cloudMember.playerName, ignoreCase = true)
                        }
                        val resolved = if (cloudMember.playerName == "Profil non synchronisé" && local != null) {
                            cloudMember.copy(
                                playerName = local.playerName,
                                powerText = local.powerText,
                                heroSkillSummary = local.heroSkillSummary,
                                robotSummary = local.robotSummary
                            )
                        } else cloudMember
                        resolved.copy(server = server, allianceName = allianceName)
                    } + workspace.members.filterNot { it.playerName.lowercase() in cloudNames }
                    onSaveWorkspace(workspace.copy(members = mergedMembers))
                }
            }
            cloudAuth.fetchAllianceProfileVerifications(linkedAllianceId)
                .onSuccess { cloudProfileVerifications = it }
                .onFailure {
                    profileVerificationMessage = localizedFailureMessage(language, it, "Chargement des vérifications impossible.")
                    profileVerificationError = true
                }
        } else {
            cloudCanManageRanks = false
            cloudMemberIds = emptySet()
            cloudVerificationRoster = emptyList()
            cloudProfileVerifications = emptyList()
            cloudMyRank = null
            appDeveloper = false
            allianceMessages = emptyList()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        item { SupabaseAccountCard(onChangeLanguage = onChangeLanguage) }
        item { AllianceCloudControls(server = server, allianceName = allianceName) }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(localizedAppText(localizedAppText("Demandes d'adhésion · R4 / R5")), fontWeight = FontWeight.Bold)
                    Text(
                        localizedAppText("Les demandes des joueurs de ton alliance apparaissent ici. Seuls les droits confirmés par un officier sont appliqués."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            val allianceId = accountPrefs.getString("cloud_alliance_id", "").orEmpty()
                            if (!isOfficer) {
                                joinRequestsMessage = "La consultation est réservée aux R4/R5 validés par le serveur."
                                joinRequestsError = true
                            } else if (allianceId.isBlank()) {
                                joinRequestsMessage = "L'alliance cloud n'est pas encore liée. Rejoins-la ou crée son espace cloud."
                                joinRequestsError = true
                            } else {
                                scope.launch {
                                    joinRequestsBusy = true
                                    joinRequestsMessage = null
                                    cloudAuth.fetchPendingAllianceJoinRequests(allianceId)
                                        .onSuccess {
                                            joinRequests = it
                                            joinRequestsMessage = if (it.isEmpty()) "Aucune nouvelle demande." else "${it.size} demande(s) en attente."
                                            joinRequestsError = false
                                        }
                                        .onFailure {
                                            joinRequestsMessage = localizedFailureMessage(language, it, "Lecture des demandes impossible.")
                                            joinRequestsError = true
                                        }
                                    joinRequestsBusy = false
                                }
                            }
                        },
                        enabled = !joinRequestsBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (joinRequestsBusy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Outlined.NotificationsActive, contentDescription = null)
                        Spacer(Modifier.width(7.dp))
                        Text(if (joinRequestsBusy) localizedAppText(localizedAppText("Actualisation…")) else localizedAppText(localizedAppText("Voir les nouvelles demandes")))
                    }
                    joinRequestsMessage?.let {
                        Text(it, color = if (joinRequestsError) Color(0xFFFCA5A5) else Color(0xFF86EFAC), style = MaterialTheme.typography.bodySmall)
                    }
                    joinRequests.forEach { request ->
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF202B3A))) {
                            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(request.playerName, fontWeight = FontWeight.Bold)
                                Text(localizedAppText(localizedAppText("Rang demandé : ${request.requestedRank} · ${request.createdAt.take(10)}")), style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                joinRequestsBusy = true
                                                val rankToGrant = if (request.requestedRank == "R5") "R4" else request.requestedRank
                                                cloudAuth.reviewAllianceJoinRequest(request.id, true, rankToGrant)
                                                    .onSuccess {
                                                        joinRequests = joinRequests.filterNot { it.id == request.id }
                                                        joinRequestsMessage = if (request.requestedRank == "R5") {
                                                            "Demande acceptée comme R4. Le R5 actuel peut ensuite lui transférer le poste."
                                                        } else {
                                                            "Demande acceptée. Rang $rankToGrant appliqué."
                                                        }
                                                        joinRequestsError = false
                                                    }
                                                    .onFailure {
                                                        joinRequestsMessage = localizedFailureMessage(language, it, "Validation impossible.")
                                                        joinRequestsError = true
                                                    }
                                                joinRequestsBusy = false
                                            }
                                        },
                                        enabled = !joinRequestsBusy,
                                        modifier = Modifier.weight(1f)
                                    ) { Text(localizedAppText(localizedAppText("Accepter"))) }
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                joinRequestsBusy = true
                                                cloudAuth.reviewAllianceJoinRequest(request.id, false)
                                                    .onSuccess {
                                                        joinRequests = joinRequests.filterNot { it.id == request.id }
                                                        joinRequestsMessage = "Demande refusée."
                                                        joinRequestsError = false
                                                    }
                                                    .onFailure {
                                                        joinRequestsMessage = localizedFailureMessage(language, it, "Refus impossible.")
                                                        joinRequestsError = true
                                                    }
                                                joinRequestsBusy = false
                                            }
                                        },
                                        enabled = !joinRequestsBusy,
                                        modifier = Modifier.weight(1f)
                                    ) { Text(localizedAppText(localizedAppText("Refuser"))) }
                                }
                            }
                        }
                    }
                }
            }
        }
        item { AllianceMessageTemplatesCard(language) }
        if (cloudMyRank == "R4" || cloudMyRank == "R5") {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(localizedUiText(language, "Messages importants · R4 / R5", "Important messages · R4 / R5", "Wichtige Nachrichten · R4 / R5", "Önemli mesajlar · R4 / R5", "Важные сообщения · R4 / R5", "重要消息 · R4 / R5", "Messaggi importanti · R4 / R5"), fontWeight = FontWeight.Bold)
                    Text(
                        localizedUiText(language, "Les R4 et R5 peuvent publier les consignes importantes de l'alliance. Les messages sont conservés dans le cloud et visibles par les membres. Seul le R5 ou le développeur de l'application peut les supprimer.", "R4 and R5 can publish important alliance instructions. Messages are saved in the cloud and visible to members. Only the R5 or the app developer can delete them.", "R4 und R5 können wichtige Allianz-Anweisungen veröffentlichen. Nachrichten werden in der Cloud gespeichert und sind für Mitglieder sichtbar. Nur R5 oder der App-Entwickler können sie löschen.", "R4 ve R5 önemli ittifak talimatlarını yayınlayabilir. Mesajlar bulutta saklanır ve üyeler tarafından görülür. Bunları yalnızca R5 veya uygulama geliştiricisi silebilir.", "R4 и R5 могут публиковать важные указания альянса. Сообщения сохраняются в облаке и видны участникам. Удалять их может только R5 или разработчик приложения.", "R4 和 R5 可以发布联盟重要通知。消息保存在云端，所有成员可见。只有 R5 或应用开发者可以删除消息。", "R4 e R5 possono pubblicare comunicazioni importanti dell’alleanza. I messaggi vengono salvati nel cloud e sono visibili ai membri. Solo R5 o lo sviluppatore dell’app possono eliminarli."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (cloudMyRank == "R4" || cloudMyRank == "R5") {
                        OutlinedTextField(
                            value = allianceMessageTitleDraft,
                            onValueChange = { allianceMessageTitleDraft = it.take(120) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(localizedUiText(language, "Titre de l'annonce", "Announcement title", "Titel der Ankündigung", "Duyuru başlığı", "Заголовок объявления", "公告标题", "Titolo dell'annuncio")) },
                            singleLine = true
                        )
                        Box {
                            OutlinedButton(
                                onClick = { allianceCategoryMenuExpanded = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    localizedUiText(language, "Catégorie : ", "Category: ", "Kategorie: ", "Kategori: ", "Категория: ", "类别：", "Categoria: ") +
                                        when (allianceMessageCategory) {
                                            "event" -> localizedUiText(language, "Événement", "Event", "Event", "Etkinlik", "Событие", "活动", "Evento")
                                            "war" -> localizedUiText(language, "Guerre", "War", "Krieg", "Savaş", "Война", "战争", "Guerra")
                                            "rules" -> localizedUiText(language, "Règles", "Rules", "Regeln", "Kurallar", "Правила", "规则", "Regole")
                                            "recruitment" -> localizedUiText(language, "Recrutement", "Recruitment", "Rekrutierung", "Üye alımı", "Набор", "招募", "Reclutamento")
                                            else -> localizedUiText(language, "Général", "General", "Allgemein", "Genel", "Общее", "一般", "Generale")
                                        }
                                )
                            }
                            DropdownMenu(
                                expanded = allianceCategoryMenuExpanded,
                                onDismissRequest = { allianceCategoryMenuExpanded = false }
                            ) {
                                listOf(
                                    "general" to localizedUiText(language, "Général", "General", "Allgemein", "Genel", "Общее", "一般", "Generale"),
                                    "event" to localizedUiText(language, "Événement", "Event", "Event", "Etkinlik", "Событие", "活动", "Evento"),
                                    "war" to localizedUiText(language, "Guerre", "War", "Krieg", "Savaş", "Война", "战争", "Guerra"),
                                    "rules" to localizedUiText(language, "Règles", "Rules", "Regeln", "Kurallar", "Правила", "规则", "Regole"),
                                    "recruitment" to localizedUiText(language, "Recrutement", "Recruitment", "Rekrutierung", "Üye alımı", "Набор", "招募", "Reclutamento")
                                ).forEach { (key, label) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            allianceMessageCategory = key
                                            allianceCategoryMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        if (cloudMyRank == "R5" || appDeveloper) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = allianceMessagePinnedDraft,
                                    onCheckedChange = { allianceMessagePinnedDraft = it }
                                )
                                Text(localizedUiText(language, "Épingler en haut de la liste", "Pin to top of the list", "Oben in der Liste anheften", "Listenin en üstüne sabitle", "Закрепить вверху списка", "置顶显示", "Fissa in cima all'elenco"))
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = allianceSendToAllDraft,
                                onCheckedChange = { allianceSendToAllDraft = it }
                            )
                            Text(
                                localizedUiText(language, "Diffuser à tous les membres", "Share with all members", "Mit allen Mitgliedern teilen", "Tüm üyelerle paylaş", "Разослать всем участникам", "发送给所有成员", "Diffondi a tutti i membri")
                            )
                        }
                        OutlinedTextField(
                            value = allianceMessageDraft,
                            onValueChange = { allianceMessageDraft = it.take(2000) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(localizedUiText(language, "Nouveau message important", "New important message", "Neue wichtige Nachricht", "Yeni önemli mesaj", "Новое важное сообщение", "新的重要消息", "Nuovo messaggio importante")) },
                            placeholder = { Text(localizedUiText(language, "Écris une consigne à conserver…", "Write an instruction to save…", "Schreibe eine Anweisung zum Speichern…", "Kaydedilecek bir talimat yaz…", "Напишите указание для сохранения…", "写下需要保存的通知…", "Scrivi una comunicazione da conservare…")) },
                            minLines = 4,
                            maxLines = 10
                        )
                        TextButton(onClick = {
                            allianceMessageDraft = DEFAULT_ALLIANCE_NOTICE
                            if (allianceMessageTitleDraft.isBlank()) allianceMessageTitleDraft = "Rappel · Événement de la Cage"
                            allianceMessageCategory = "event"
                        }) {
                            Text(localizedUiText(language, "Charger le message modèle de la Cage", "Load the Cage message template", "Käfig-Nachrichtenvorlage laden", "Kafes mesaj şablonunu yükle", "Загрузить шаблон сообщения для Клетки", "载入试炼笼消息模板", "Carica il modello di messaggio della Gabbia"))
                        }
                        Button(
                            onClick = {
                                val linkedAllianceId = accountPrefs.getString("cloud_alliance_id", "").orEmpty()
                                scope.launch {
                                    allianceMessagesBusy = true
                                    allianceMessagesNotice = null
                                    cloudAuth.postAllianceAnnouncement(
                                        linkedAllianceId,
                                        allianceMessageTitleDraft,
                                        allianceMessageDraft,
                                        allianceMessageCategory,
                                        allianceMessagePinnedDraft,
                                        allianceSendToAllDraft
                                    ).onSuccess { messageId ->
                                            val wasBroadcast = allianceSendToAllDraft
                                            allianceMessageTitleDraft = ""
                                            allianceMessageDraft = ""
                                            allianceMessageCategory = "general"
                                            allianceMessagePinnedDraft = false
                                            allianceSendToAllDraft = false
                                            cloudAuth.fetchAllianceMessages(linkedAllianceId).onSuccess { allianceMessages = it }
                                            cloudAuth.fetchAllianceMemberNotifications(linkedAllianceId).onSuccess { allianceMemberNotifications = it }
                                            if (wasBroadcast) {
                                                allianceMessagesNotice = "Annonce diffusée à tous les membres. Envoi des notifications push…"
                                                cloudAuth.sendAlliancePush(messageId)
                                                    .onSuccess { allianceMessagesNotice = "Annonce diffusée et notifications push envoyées." }
                                                    .onFailure { allianceMessagesNotice = "Annonce diffusée et conservée dans la boîte de réception, mais l'envoi push a échoué." }
                                            } else {
                                                allianceMessagesNotice = "Message conservé dans l'espace officier."
                                            }
                                            allianceMessagesError = false
                                        }
                                        .onFailure {
                                            allianceMessagesNotice = localizedFailureMessage(language, it, "Enregistrement du message impossible.")
                                            allianceMessagesError = true
                                        }
                                    allianceMessagesBusy = false
                                }
                            },
                            enabled = !allianceMessagesBusy && allianceMessageTitleDraft.isNotBlank() && allianceMessageDraft.isNotBlank() &&
                                accountPrefs.getString("cloud_alliance_id", "").orEmpty().isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (allianceMessagesBusy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            else Icon(Icons.Outlined.Save, contentDescription = null)
                            Spacer(Modifier.width(7.dp))
                            Text(if (allianceMessagesBusy) localizedUiText(language, "Enregistrement…", "Saving…", "Speichern…", "Kaydediliyor…", "Сохранение…", "正在保存…", "Salvataggio…") else localizedUiText(language, "Enregistrer le message", "Save message", "Nachricht speichern", "Mesajı kaydet", "Сохранить сообщение", "保存消息", "Salva messaggio"))
                        }
                    } else {
                        Text(
                            localizedUiText(language, "Lecture seule : la publication est réservée aux R4 et R5 confirmés par le serveur.", "Read only: publishing is restricted to R4 and R5 confirmed by the server.", "Nur Lesen: Veröffentlichen dürfen nur vom Server bestätigte R4 und R5.", "Salt okunur: yayınlama yalnızca sunucu tarafından doğrulanan R4 ve R5 üyelerine açıktır.", "Только чтение: публикация доступна только подтверждённым сервером R4 и R5.", "只读：仅服务器确认的 R4 和 R5 可以发布消息。", "Sola lettura: la pubblicazione è riservata ai membri R4 e R5 confermati dal server."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val linkedAllianceId = accountPrefs.getString("cloud_alliance_id", "").orEmpty()
                            if (linkedAllianceId.isNotBlank()) scope.launch {
                                allianceMessagesBusy = true
                                cloudAuth.fetchAllianceMessages(linkedAllianceId)
                                    .onSuccess {
                                        allianceMessages = it
                                        allianceMessagesNotice = localizedUiText(language, "Messages actualisés.", "Messages refreshed.", "Nachrichten aktualisiert.", "Mesajlar yenilendi.", "Сообщения обновлены.", "消息已刷新。", "Messaggi aggiornati.")
                                        allianceMessagesError = false
                                    }
                                    .onFailure {
                                        allianceMessagesNotice = localizedFailureMessage(language, it, "Actualisation impossible.")
                                        allianceMessagesError = true
                                    }
                                allianceMessagesBusy = false
                            }
                        },
                        enabled = !allianceMessagesBusy && accountPrefs.getString("cloud_alliance_id", "").orEmpty().isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null)
                        Spacer(Modifier.width(7.dp))
                        Text(localizedUiText(language, "Actualiser les messages", "Refresh messages", "Nachrichten aktualisieren", "Mesajları yenile", "Обновить сообщения", "刷新消息", "Aggiorna messaggi"))
                    }
                    allianceMessagesNotice?.let {
                        Text(it, color = if (allianceMessagesError) Color(0xFFFCA5A5) else Color(0xFF86EFAC), style = MaterialTheme.typography.bodySmall)
                    }
                    if (allianceMessages.isEmpty()) {
                        Text(localizedUiText(language, "Aucun message enregistré pour le moment.", "No messages saved yet.", "Noch keine Nachrichten gespeichert.", "Henüz kaydedilmiş mesaj yok.", "Пока нет сохранённых сообщений.", "目前没有已保存的消息。", "Nessun messaggio salvato."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        allianceMessages.forEach { message ->
                            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF202B3A))) {
                                Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(message.authorName, fontWeight = FontWeight.SemiBold)
                                            Text(message.createdAt.replace("T", " ").take(16), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        TextButton(
                                            onClick = {
                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                clipboard.setPrimaryClip(ClipData.newPlainText("Message alliance", message.body))
                                                allianceMessagesNotice = localizedUiText(language, "Message copié dans le presse-papiers.", "Message copied to clipboard.", "Nachricht in die Zwischenablage kopiert.", "Mesaj panoya kopyalandı.", "Сообщение скопировано в буфер обмена.", "消息已复制到剪贴板。", "Messaggio copiato negli appunti.")
                                                allianceMessagesError = false
                                            }
                                        ) {
                                            Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                                            Spacer(Modifier.width(4.dp))
                                            Text(localizedUiText(language, "Copier", "Copy", "Kopieren", "Kopyala", "Копировать", "复制", "Copia"))
                                        }
                                        if (cloudMyRank == "R5" || appDeveloper) {
                                            TextButton(
                                                onClick = {
                                                    scope.launch {
                                                        allianceMessagesBusy = true
                                                        cloudAuth.setAllianceMessagePinned(message.id, !message.isPinned)
                                                            .onSuccess {
                                                                val linkedAllianceId = accountPrefs.getString("cloud_alliance_id", "").orEmpty()
                                                                cloudAuth.fetchAllianceMessages(linkedAllianceId).onSuccess { allianceMessages = it }
                                                                allianceMessagesNotice = if (message.isPinned) localizedUiText(language, "Message désépinglé.", "Message unpinned.", "Nachricht gelöst.", "Sabitleme kaldırıldı.", "Закрепление снято.", "已取消置顶。", "Messaggio rimosso dai fissati.") else localizedUiText(language, "Message épinglé en haut.", "Message pinned to top.", "Nachricht oben angeheftet.", "Mesaj en üste sabitlendi.", "Сообщение закреплено сверху.", "消息已置顶。", "Messaggio fissato in cima.")
                                                                allianceMessagesError = false
                                                            }
                                                            .onFailure {
                                                                allianceMessagesNotice = localizedFailureMessage(language, it, "Modification du message impossible.")
                                                                allianceMessagesError = true
                                                            }
                                                        allianceMessagesBusy = false
                                                    }
                                                },
                                                enabled = !allianceMessagesBusy
                                            ) {
                                                Text(if (message.isPinned) localizedUiText(language, "Désépingler", "Unpin", "Lösen", "Sabitlemeyi kaldır", "Открепить", "取消置顶", "Rimuovi") else localizedUiText(language, "Épingler", "Pin", "Anheften", "Sabitle", "Закрепить", "置顶", "Fissa"))
                                            }
                                        }
                                        if (cloudMyRank == "R5" || appDeveloper) {
                                            TextButton(
                                                onClick = {
                                                    scope.launch {
                                                        allianceMessagesBusy = true
                                                        cloudAuth.deleteAllianceMessage(message.id)
                                                            .onSuccess {
                                                                allianceMessages = allianceMessages.filterNot { it.id == message.id }
                                                                allianceMessagesNotice = localizedUiText(language, "Message supprimé.", "Message deleted.", "Nachricht gelöscht.", "Mesaj silindi.", "Сообщение удалено.", "消息已删除。", "Messaggio eliminato.")
                                                                allianceMessagesError = false
                                                            }
                                                            .onFailure {
                                                                allianceMessagesNotice = localizedFailureMessage(language, it, "Suppression refusée.")
                                                                allianceMessagesError = true
                                                            }
                                                        allianceMessagesBusy = false
                                                    }
                                                },
                                                enabled = !allianceMessagesBusy
                                            ) {
                                                Icon(Icons.Outlined.Delete, contentDescription = null)
                                                Spacer(Modifier.width(4.dp))
                                                Text(localizedUiText(language, "Supprimer", "Delete", "Löschen", "Sil", "Удалить", "删除", "Elimina"))
                                            }
                                        }
                                    }
                                    val messageCategoryLabel = when (message.category) {
                                        "event" -> localizedUiText(language, "Événement", "Event", "Event", "Etkinlik", "Событие", "活动", "Evento")
                                        "war" -> localizedUiText(language, "Guerre", "War", "Krieg", "Savaş", "Война", "战争", "Guerra")
                                        "rules" -> localizedUiText(language, "Règles", "Rules", "Regeln", "Kurallar", "Правила", "规则", "Regole")
                                        "recruitment" -> localizedUiText(language, "Recrutement", "Recruitment", "Rekrutierung", "Üye alımı", "Набор", "招募", "Reclutamento")
                                        else -> localizedUiText(language, "Général", "General", "Allgemein", "Genel", "Общее", "一般", "Generale")
                                    }
                                    Text(
                                        if (message.isPinned) localizedUiText(language, "ÉPINGLÉ · $messageCategoryLabel", "PINNED · $messageCategoryLabel", "ANGEHEFTET · $messageCategoryLabel", "SABİTLENDİ · $messageCategoryLabel", "ЗАКРЕПЛЕНО · $messageCategoryLabel", "已置顶 · $messageCategoryLabel", "FISSATO · $messageCategoryLabel")
                                        else messageCategoryLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (message.isPinned) Color(0xFFFBBF24) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (message.title.isNotBlank()) {
                                        Text(message.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    }
                                    Text(message.body, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
        }
        item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text(
                            localizedUiText(language, "Boîte de réception de l'alliance", "Alliance inbox", "Allianz-Posteingang", "İttifak gelen kutusu", "Входящие альянса", "联盟收件箱", "Posta alleanza"),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            localizedUiText(language, "Seules les annonces diffusées par les R4/R5 apparaissent ici. Elles restent disponibles après fermeture de l'application.", "Only announcements shared by R4/R5 appear here. They remain available after you close the app.", "Hier erscheinen nur von R4/R5 geteilte Mitteilungen. Sie bleiben nach dem Schließen der App verfügbar.", "Burada yalnızca R4/R5 tarafından paylaşılan duyurular görünür. Uygulamayı kapattıktan sonra da kullanılabilir.", "Здесь отображаются только объявления, распространённые R4/R5. Они сохраняются после закрытия приложения.", "这里只显示由 R4/R5 发布的公告。关闭应用后仍可查看。", "Qui compaiono solo gli avvisi diffusi da R4/R5. Restano disponibili anche dopo la chiusura dell'app."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (FcmPushManager.isConfigured(context)) {
                            OutlinedButton(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        !FcmPushManager.hasNotificationPermission(context)
                                    ) {
                                        notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        FcmPushManager.syncToken(context)
                                        allianceNotificationsNotice = "Enregistrement de cet appareil pour les notifications push."
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.NotificationsActive, contentDescription = null)
                                Spacer(Modifier.width(7.dp))
                                Text(localizedUiText(language, "Activer les notifications push", "Enable push notifications", "Push-Benachrichtigungen aktivieren", "Anlık bildirimleri etkinleştir", "Включить push-уведомления", "启用推送通知", "Attiva le notifiche push"))
                            }
                        } else {
                            Text(
                                "Les notifications push seront disponibles après ajout de la configuration Firebase de l'application.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                val linkedAllianceId = accountPrefs.getString("cloud_alliance_id", "").orEmpty()
                                if (linkedAllianceId.isNotBlank()) scope.launch {
                                    allianceMessagesBusy = true
                                    cloudAuth.fetchAllianceMemberNotifications(linkedAllianceId)
                                        .onSuccess {
                                            allianceMemberNotifications = it
                                            allianceNotificationsNotice = localizedUiText(language, "Notifications actualisées.", "Notifications refreshed.", "Benachrichtigungen aktualisiert.", "Bildirimler yenilendi.", "Уведомления обновлены.", "通知已刷新。", "Notifiche aggiornate.")
                                        }
                                        .onFailure {
                                            allianceNotificationsNotice = localizedFailureMessage(language, it, "Actualisation impossible.")
                                        }
                                    allianceMessagesBusy = false
                                }
                            },
                            enabled = !allianceMessagesBusy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null)
                            Spacer(Modifier.width(7.dp))
                            Text(localizedUiText(language, "Actualiser les notifications", "Refresh notifications", "Benachrichtigungen aktualisieren", "Bildirimleri yenile", "Обновить уведомления", "刷新通知", "Aggiorna notifiche"))
                        }
                        allianceNotificationsNotice?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (allianceMemberNotifications.isEmpty()) {
                            Text(localizedUiText(language, "Aucune annonce diffusée pour le moment.", "No shared announcements yet.", "Noch keine geteilten Mitteilungen.", "Henüz paylaşılmış duyuru yok.", "Пока нет распространённых объявлений.", "目前没有已发布的公告。", "Nessun avviso diffuso al momento."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            allianceMemberNotifications.forEach { notification ->
                                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF202B3A))) {
                                    Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(notification.title, fontWeight = FontWeight.Bold)
                                                Text(
                                                    "${notification.authorName} · ${notification.createdAt.replace("T", " ").take(16)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (notification.readAt == null) {
                                                Text(localizedUiText(language, "NOUVEAU", "NEW", "NEU", "YENİ", "НОВОЕ", "新", "NUOVO"), color = Color(0xFF34D399), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        Text(notification.body, style = MaterialTheme.typography.bodyMedium)
                                        if (notification.readAt == null) {
                                            TextButton(
                                                onClick = {
                                                    scope.launch {
                                                        cloudAuth.markAllianceNotificationRead(notification.id)
                                                            .onSuccess {
                                                                allianceMemberNotifications = allianceMemberNotifications.map {
                                                                    if (it.id == notification.id) it.copy(readAt = java.time.Instant.now().toString()) else it
                                                                }
                                                            }
                                                            .onFailure {
                                                                allianceNotificationsNotice = localizedFailureMessage(language, it, "Impossible de marquer comme lu.")
                                                            }
                                                    }
                                                }
                                            ) {
                                                Text(localizedUiText(language, "Marquer comme lu", "Mark as read", "Als gelesen markieren", "Okundu olarak işaretle", "Отметить как прочитанное", "标记为已读", "Segna come letto"))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(localizedUiText(language, "Espace Alliance", "Alliance Space", "Allianzbereich", "İttifak Alanı", "Пространство альянса", "联盟空间", "Spazio alleanza"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    localizedUiText(language, "Ton profil vient de ton compte. Consulte le roster et prépare les événements avec les capacités de tes membres.", "Your profile comes from your account. Check the roster and prepare events using your members’ capabilities.", "Dein Profil stammt aus deinem Konto. Sieh dir die Mitgliederliste an und bereite Events anhand der Fähigkeiten deiner Mitglieder vor.", "Profilin hesabından gelir. Kadroyu incele ve üyelerinin yetenekleriyle etkinliklere hazırlan.", "Ваш профиль связан с аккаунтом. Просматривайте состав и готовьтесь к событиям с учётом возможностей участников.", "你的个人资料来自账号。查看成员名单，并根据成员能力准备活动。", "Il tuo profilo proviene dal tuo account. Consulta l'elenco dei membri e prepara gli eventi in base alle loro capacità."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(localizedUiText(language, "Roster de l'alliance", "Alliance roster", "Allianzmitglieder", "İttifak kadrosu", "Состав альянса", "联盟成员名单", "Elenco membri dell'alleanza"), fontWeight = FontWeight.Bold)
                        Text(localizedAppText(localizedAppText("${workspace.members.size + if (workspace.ownProfile.playerName.isNotBlank()) 1 else 0} joueur(s)")),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall)
                    }
                    Text(
                        localizedAppText("Serveur ${workspace.server.ifBlank { "—" }} · Alliance ${workspace.allianceName.ifBlank { "—" }}"),
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (workspace.ownProfile.playerName.isNotBlank()) {
                        Text(
                            localizedAppText("Toi : ${workspace.ownProfile.playerName} · ${workspace.ownProfile.rank.labelFor(language)} · ${heroes.size} héros analysés"),
                            color = Color(0xFF34D399),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (isOfficer) {
                        Button(onClick = { showAddMember = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Outlined.PersonAdd, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(localizedUiText(language, "Ajouter un membre au roster", "Add a member to the roster", "Mitglied zur Liste hinzufügen", "Kadorya üye ekle", "Добавить участника в состав", "添加联盟成员", "Aggiungi un membro all'elenco"))
                        }
                    } else {
                        Text(localizedUiText(language, "Demande à un R4/R5 d'ajouter les profils des membres.", "Ask an R4/R5 to add member profiles.", "Bitte einen R4/R5, die Mitgliederprofile hinzuzufügen.", "Üye profillerini eklemesi için bir R4/R5'ten yardım iste.", "Попросите R4/R5 добавить профили участников.", "请联系 R4/R5 添加成员资料。", "Chiedi a un R4/R5 di aggiungere i profili dei membri."), style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton(
                        onClick = {
                            val linkedAllianceId = accountPrefs.getString("cloud_alliance_id", "").orEmpty()
                            if (linkedAllianceId.isBlank()) {
                                cloudRosterMessage = "Crée ou rejoins d'abord une alliance cloud avec le code d'invitation."
                                cloudRosterError = true
                            } else {
                                scope.launch {
                                    cloudRosterBusy = true
                                    cloudRosterMessage = null
                                    cloudAuth.fetchAllianceRoster(linkedAllianceId)
                                        .onSuccess { cloudMembers ->
                                            cloudVerificationRoster = cloudMembers
                                            cloudMemberIds = cloudMembers.map { it.id }.toSet()
                                            val cloudNames = cloudMembers.map { it.playerName.lowercase() }.toSet()
                                            val mergedMembers = cloudMembers.map { cloudMember ->
                                                val local = workspace.members.firstOrNull {
                                                    it.playerName.equals(cloudMember.playerName, ignoreCase = true)
                                                }
                                                val resolved = if (cloudMember.playerName == "Profil non synchronisé" && local != null) {
                                                    cloudMember.copy(
                                                        playerName = local.playerName,
                                                        powerText = local.powerText,
                                                        heroSkillSummary = local.heroSkillSummary,
                                                        robotSummary = local.robotSummary
                                                    )
                                                } else cloudMember
                                                resolved.copy(server = workspace.server, allianceName = workspace.allianceName)
                                            } + workspace.members.filterNot { local ->
                                                cloudNames.contains(local.playerName.lowercase())
                                            }
                                            onSaveWorkspace(workspace.copy(members = mergedMembers))
                                            cloudAuth.fetchAllianceProfileVerifications(linkedAllianceId)
                                                .onSuccess { cloudProfileVerifications = it }
                                                .onFailure {
                                                    profileVerificationMessage = localizedFailureMessage(language, it, "Chargement des vérifications impossible.")
                                                    profileVerificationError = true
                                                }
                                            cloudRosterMessage = "Roster cloud actualisé : ${cloudMembers.size} membre(s) récupéré(s). Les profils masqués par les droits de rang restent non détaillés."
                                            cloudRosterError = false
                                            simulation = emptyList()
                                        }
                                        .onFailure {
                                            cloudRosterMessage = localizedFailureMessage(language, it, "Chargement de la liste des membres impossible.")
                                            cloudRosterError = true
                                        }
                                    cloudRosterBusy = false
                                }
                            }
                        },
                        enabled = !cloudRosterBusy && cloudAuth.currentSession() != null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (cloudRosterBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (cloudRosterBusy) localizedUiText(language, "Chargement de la liste…", "Loading roster…", "Liste wird geladen…", "Liste yükleniyor…", "Загрузка списка…", "正在加载成员列表…", "Caricamento dell'elenco…") else localizedUiText(language, "Actualiser depuis le cloud", "Refresh from cloud", "Aus der Cloud aktualisieren", "Buluttan yenile", "Обновить из облака", "从云端刷新", "Aggiorna dal cloud"))
                    }
                    cloudRosterMessage?.let {
                        Text(
                            it,
                            color = if (cloudRosterError) Color(0xFFFCA5A5) else Color(0xFF86EFAC),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    rankChangeMessage?.let {
                        Text(
                            it,
                            color = if (rankChangeError) Color(0xFFFCA5A5) else Color(0xFF86EFAC),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
        items(workspace.members, key = { it.id }) { member ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(member.playerName, fontWeight = FontWeight.SemiBold)
                        Text(member.rank.labelFor(language), color = Color(0xFFFFB36B), style = MaterialTheme.typography.labelSmall)
                    }
                    val memberPowerLabel = localizedAppText(localizedAppText("Puissance :")) + " " + member.powerText.ifBlank { localizedAppText(localizedAppText("non renseignée")) }
                    Text(memberPowerLabel, style = MaterialTheme.typography.bodySmall)
                    if (member.heroSkillSummary.isNotBlank()) Text(localizedAppText(localizedAppText("Héros / compétences : ${member.heroSkillSummary}")), style = MaterialTheme.typography.bodySmall)
                    if (member.robotSummary.isNotBlank()) Text(localizedAppText(localizedAppText("Robot : ${member.robotSummary}")), style = MaterialTheme.typography.bodySmall)
                    if (cloudCanManageRanks && member.id in cloudMemberIds) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box {
                                OutlinedButton(
                                    onClick = { expandedRankMenuFor = member.id },
                                    enabled = rankChangeBusyFor == null,
                                    modifier = Modifier.heightIn(min = 36.dp)
                                ) {
                                    Text(if (rankChangeBusyFor == member.id) localizedAppText(localizedAppText("Mise à jour…")) else localizedAppText(localizedAppText("Changer le rang · ${member.rank.name}")))
                                }
                                DropdownMenu(
                                    expanded = expandedRankMenuFor == member.id,
                                    onDismissRequest = { expandedRankMenuFor = null }
                                ) {
                                    AllianceRank.entries
                                        .filter { it != member.rank && (it != AllianceRank.R5 || member.rank == AllianceRank.R4) }
                                        .forEach { newRank ->
                                            DropdownMenuItem(
                                                text = { Text(newRank.name) },
                                                onClick = {
                                                    expandedRankMenuFor = null
                                                    val linkedAllianceId = accountPrefs.getString("cloud_alliance_id", "").orEmpty()
                                                    scope.launch {
                                                        rankChangeBusyFor = member.id
                                                        rankChangeMessage = null
                                                        cloudAuth.setAllianceMemberRank(linkedAllianceId, member.id, newRank.name)
                                                            .onSuccess {
                                                                val developer = cloudAuth.isAppDeveloper().getOrDefault(false)
                                                                val myCloudRank = cloudAuth.fetchMyAllianceRank(linkedAllianceId).getOrNull()
                                                                cloudCanManageRanks = myCloudRank == "R5" || (developer && myCloudRank == "R4")
                                                                cloudAuth.fetchAllianceRoster(linkedAllianceId).onSuccess { latest ->
                                                                    cloudMemberIds = latest.map { it.id }.toSet()
                                                                    val latestById = latest.associateBy { it.id }
                                                                    onSaveWorkspace(workspace.copy(
                                                                        members = workspace.members.map { existing ->
                                                                            latestById[existing.id]?.let { existing.copy(rank = it.rank) } ?: existing
                                                                        }
                                                                    ))
                                                                }
                                                                rankChangeMessage = "${member.playerName} est maintenant ${newRank.name}."
                                                                rankChangeError = false
                                                            }
                                                            .onFailure {
                                                                rankChangeMessage = localizedFailureMessage(language, it, "Modification du rang impossible.")
                                                                rankChangeError = true
                                                            }
                                                        rankChangeBusyFor = null
                                                    }
                                                }
                                            )
                                        }
                                }
                            }
                            if (member.rank == AllianceRank.R5) {
                                Text(localizedAppText(localizedAppText("Le R5 se remplace en nommant un R4.")), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    if (isOfficer) {
                        TextButton(onClick = {
                            onSaveWorkspace(workspace.copy(members = workspace.members.filterNot { it.id == member.id }))
                            simulation = emptyList()
                        }) { Text(localizedAppText(localizedAppText("Retirer du roster"))) }
                    }
                }
            }
        }
        if (cloudVerificationRoster.isNotEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(localizedUiText(language, "Vérification collaborative des profils", "Collaborative profile verification", "Gemeinsame Profilprüfung", "Ortak profil doğrulaması", "Совместная проверка профилей", "成员资料协作验证", "Verifica collaborativa dei profili"), fontWeight = FontWeight.Bold)
                        Text(localizedUiText(language, "Deux membres distincts valident un profil. Maximum cinq confirmations par version du profil.", "Two distinct members verify a profile. Maximum five confirmations per profile version.", "Zwei verschiedene Mitglieder bestätigen ein Profil. Maximal fünf Bestätigungen je Profilversion.", "İki farklı üye profili doğrular. Profil sürümü başına en fazla beş onay.", "Два разных участника подтверждают профиль. Не более пяти подтверждений на версию профиля.", "两名不同成员确认资料。每个资料版本最多五次确认。", "Due membri distinti verificano un profilo. Massimo cinque conferme per versione del profilo."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        profileVerificationMessage?.let {
                            Text(it, color = if (profileVerificationError) Color(0xFFFCA5A5) else Color(0xFF86EFAC), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            items(cloudVerificationRoster, key = { "cloud-verification-${it.id}" }) { member ->
                val verification = cloudProfileVerifications.firstOrNull { it.memberUserId == member.id }
                val currentUserId = cloudAuth.currentSession()?.user_id.orEmpty()
                val alreadyConfirmed = verification?.confirmations?.any { it.verifierUserId == currentUserId } == true
                val count = verification?.confirmationCount ?: 0
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(member.playerName, fontWeight = FontWeight.SemiBold)
                            Text(
                                when {
                                    verification?.verified == true -> localizedUiText(language, "Vérifié", "Verified", "Verifiziert", "Doğrulandı", "Проверено", "已验证", "Verificato")
                                    verification?.profileUpdatedAt.isNullOrBlank() -> localizedUiText(language, "Profil absent", "No profile", "Kein Profil", "Profil yok", "Нет профиля", "无资料", "Profilo assente")
                                    else -> localizedUiText(language, "À vérifier · $count/5", "Needs verification · $count/5", "Zu prüfen · $count/5", "Doğrulanmalı · $count/5", "Требует проверки · $count/5", "待验证 · $count/5", "Da verificare · $count/5")
                                },
                                color = if (verification?.verified == true) Color(0xFF34D399) else Color(0xFFFBBF24),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        verification?.confirmations.orEmpty().forEach { confirmation ->
                            Text(
                                "${confirmation.verifierName} · ${formatAllianceVerificationTimestamp(confirmation.verifiedAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (verification?.profileUpdatedAt.isNullOrBlank()) {
                            Text(localizedUiText(language, "Aucun profil synchronisé à vérifier.", "No synchronized profile to verify.", "Kein synchronisiertes Profil zum Prüfen.", "Doğrulanacak eşitlenmiş profil yok.", "Нет синхронизированного профиля для проверки.", "没有可验证的同步资料。", "Nessun profilo sincronizzato da verificare."), style = MaterialTheme.typography.bodySmall)
                        } else if (member.id != currentUserId) {
                            OutlinedButton(
                                onClick = {
                                    val linkedAllianceId = accountPrefs.getString("cloud_alliance_id", "").orEmpty()
                                    scope.launch {
                                        profileVerificationBusyFor = member.id
                                        profileVerificationMessage = null
                                        try {
                                            cloudAuth.verifyAllianceMemberProfile(linkedAllianceId, member.id)
                                                .onSuccess { result ->
                                                    profileVerificationMessage = if (result.alreadyConfirmed) {
                                                        localizedUiText(language, "Ta confirmation était déjà enregistrée.", "Your confirmation was already recorded.", "Deine Bestätigung war bereits gespeichert.", "Onayın zaten kaydedilmişti.", "Ваше подтверждение уже было сохранено.", "你的确认已记录。", "La tua conferma era già registrata.")
                                                    } else {
                                                        localizedUiText(language, "Confirmation enregistrée : ${result.confirmationCount}/5.", "Confirmation saved: ${result.confirmationCount}/5.", "Bestätigung gespeichert: ${result.confirmationCount}/5.", "Onay kaydedildi: ${result.confirmationCount}/5.", "Подтверждение сохранено: ${result.confirmationCount}/5.", "确认已保存：${result.confirmationCount}/5。", "Conferma salvata: ${result.confirmationCount}/5.")
                                                    }
                                                    profileVerificationError = false
                                                    cloudAuth.fetchAllianceProfileVerifications(linkedAllianceId)
                                                        .onSuccess { cloudProfileVerifications = it }
                                                        .onFailure {
                                                            profileVerificationMessage = localizedUiText(language, "Confirmation enregistrée, mais actualisation impossible. Réessaie de recharger la liste.", "Confirmation saved, but refresh failed. Reload the list.", "Bestätigung gespeichert, aber Aktualisierung fehlgeschlagen. Lade die Liste erneut.", "Onay kaydedildi ancak yenileme başarısız. Listeyi yeniden yükle.", "Подтверждение сохранено, но обновить список не удалось. Повторите загрузку.", "确认已保存，但刷新失败。请重新加载列表。", "Conferma salvata, ma aggiornamento non riuscito. Ricarica l'elenco.")
                                                            profileVerificationError = true
                                                        }
                                                }
                                                .onFailure {
                                                    profileVerificationMessage = localizedFailureMessage(language, it, "Confirmation impossible.")
                                                    profileVerificationError = true
                                                }
                                        } finally {
                                            profileVerificationBusyFor = null
                                        }
                                    }
                                },
                                enabled = profileVerificationBusyFor == null && !alreadyConfirmed && count < 5
                            ) {
                                Text(
                                    when {
                                        profileVerificationBusyFor == member.id -> localizedUiText(language, "Enregistrement…", "Saving…", "Wird gespeichert…", "Kaydediliyor…", "Сохранение…", "正在保存…", "Salvataggio…")
                                        alreadyConfirmed -> localizedUiText(language, "Déjà confirmé par toi", "Already confirmed by you", "Von dir bereits bestätigt", "Zaten sen onayladın", "Уже подтверждено вами", "你已确认", "Già confermato da te")
                                        count >= 5 -> localizedUiText(language, "Maximum atteint", "Maximum reached", "Maximum erreicht", "Sınıra ulaşıldı", "Достигнут максимум", "已达上限", "Limite raggiunto")
                                        else -> localizedUiText(language, "Confirmer ce profil", "Verify this profile", "Dieses Profil bestätigen", "Bu profili doğrula", "Подтвердить профиль", "确认此资料", "Verifica questo profilo")
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(localizedUiText(language, "Simulateur de performance", "Performance simulator", "Leistungssimulator", "Performans simülatörü", "Симулятор эффективности", "战力模拟器", "Simulatore delle prestazioni"), fontWeight = FontWeight.Bold)
                    Text(
                        localizedUiText(language, "Compare les profils disponibles et propose une répartition des rôles. Les données manquantes ne sont pas inventées.", "Compares available profiles and suggests role assignments. Missing data is never invented.", "Vergleicht verfügbare Profile und schlägt Rollenverteilungen vor. Fehlende Daten werden nicht erfunden.", "Mevcut profilleri karşılaştırır ve rol dağılımı önerir. Eksik veriler uydurulmaz.", "Сравнивает доступные профили и предлагает распределение ролей. Отсутствующие данные не выдумываются.", "比较现有档案并建议角色分配，不会编造缺失数据。", "Confronta i profili disponibili e suggerisce l'assegnazione dei ruoli. I dati mancanti non vengono mai inventati."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AdviceMode.entries) { event ->
                            FilterChip(
                                selected = selectedEvent == event,
                                onClick = { selectedEvent = event; simulation = emptyList() },
                                label = { Text(event.titleFor(language), maxLines = 1) }
                            )
                        }
                    }
                    Button(
                        onClick = {
                            val roster = buildList {
                                if (workspace.ownProfile.playerName.isNotBlank()) {
                                    val robotInventorySummary = robots.joinToString("; ") { robot ->
                                        listOf(
                                            robot.nom,
                                            robot.niveau.takeIf { it.isNotBlank() }?.let { "niv. $it" },
                                            robot.bonus,
                                            robot.competences
                                        ).filterNotNull().filter { it.isNotBlank() }.joinToString(" ")
                                    }
                                    add(workspace.ownProfile.copy(
                                        server = workspace.server,
                                        allianceName = workspace.allianceName,
                                        powerText = currentPowerText.ifBlank { workspace.ownProfile.powerText },
                                        heroSkillSummary = ownHeroSummary,
                                        robotSummary = robotInventorySummary.ifBlank { workspace.ownProfile.robotSummary }
                                    ))
                                }
                                addAll(workspace.members)
                            }
                            if (roster.isEmpty()) {
                                simulation = listOf("Aucun joueur enregistré. Inscris ton profil et ajoute les membres.")
                            } else {
                                val power = { p: AlliancePlayerProfile ->
                                    p.powerText.filter(Char::isDigit).toLongOrNull() ?: 0L
                                }
                                val lower = { p: AlliancePlayerProfile ->
                                    (p.heroSkillSummary + " " + p.robotSummary).lowercase()
                                }
                                val cageTags = listOf(
                                    "def reduction" to listOf("réduction de def", "baisse de def", "def ennemie", "defense reduction", "def reduction"),
                                    "dégâts" to listOf("dégât", "damage", "dmg"),
                                    "attaque" to listOf("attaque", "atk", "attack"),
                                    "létalité" to listOf("létalité", "lethality", "letalite"),
                                    "critique" to listOf("critique", "critical", "crit")
                                )
                                val turmoilTags = listOf(
                                    "défense" to listOf("défense", "defense", "def"),
                                    "points de vie" to listOf("pv", "hp", "santé", "health"),
                                    "renfort" to listOf("renfort", "reinforce", "garnison", "garrison"),
                                    "contrôle" to listOf("contrôle", "control", "étourdissement", "stun"),
                                    "attaque" to listOf("attaque", "atk", "attack", "dégât", "damage")
                                )
                                val tags: List<Pair<String, List<String>>> = when (selectedEvent) {
                                    AdviceMode.TRIAL_CAGE -> cageTags
                                    AdviceMode.TURMOIL_SURGE -> turmoilTags
                                    else -> listOf(
                                        "attaque / dégâts" to listOf("attaque", "atk", "attack", "dégât", "damage"),
                                        "défense / résistance" to listOf("défense", "defense", "résistance", "resistance", "hp", "pv"),
                                        "contrôle / soutien" to listOf("contrôle", "control", "soin", "heal", "stun", "étourdissement"),
                                        "mobilité / tactique" to listOf("mobilité", "movement", "vitesse", "speed", "tactique", "tactical")
                                    )
                                }
                                val leader: AlliancePlayerProfile? = if (selectedEvent == AdviceMode.TRIAL_CAGE) {
                                    roster
                                        .filter { candidate -> trialCageLeaderOffensiveScore(candidate) > 0 }
                                        .maxWithOrNull(
                                            compareBy<AlliancePlayerProfile> { trialCageLeaderOffensiveScore(it) }
                                                .thenBy { power(it) }
                                        )
                                } else {
                                    roster.maxByOrNull { candidate: AlliancePlayerProfile -> power(candidate) }
                                }
                                val joiners: List<AlliancePlayerProfile> = if (selectedEvent == AdviceMode.TRIAL_CAGE) {
                                    trialCageParticipantCandidates(roster, leader?.id, maxParticipants = 4)
                                } else {
                                    roster.filter { candidate: AlliancePlayerProfile -> candidate.id != leader?.id }
                                        .sortedByDescending { member: AlliancePlayerProfile ->
                                            val memberText: String = lower(member)
                                            val matchedTags: Int = tags.fold(0) { total: Int, tag: Pair<String, List<String>> ->
                                                total + if (tag.second.any { word: String -> memberText.contains(word) }) 10 else 0
                                            }
                                            matchedTags + (power(member).coerceAtMost(9_999_999_999L) / 1_000_000_000L).toInt()
                                        }
                                }
                                val output = mutableListOf<String>()
                                output += "Événement : ${selectedEvent.titleFor(language)}"
                                output += "Effectif analysé : ${roster.size} membre(s)"
                                leader?.let {
                                    output += "LEADER proposé : ${it.playerName} (${it.rank.labelFor(language)}) — puissance ${it.powerText.ifBlank { "non renseignée" }}"
                                    if (selectedEvent == AdviceMode.TRIAL_CAGE) {
                                        output += "Indices offensifs des trois héros identifiés : ${trialCageLeaderOffensiveScore(it)}"
                                    }
                                    if (it.heroSkillSummary.isNotBlank()) output += "Capacités du leader : ${it.heroSkillSummary.take(420)}"
                                    if (it.robotSummary.isNotBlank()) output += "Robot du leader : ${it.robotSummary}"
                                }
                                if (selectedEvent == AdviceMode.TRIAL_CAGE && leader == null) {
                                    output += "Aucun leader Cage proposé : aucun profil ne confirme la première compétence War du premier héros pour la Cage. Vérifie le héros, la compétence W1 et son effet."
                                }
                                if (selectedEvent == AdviceMode.TRIAL_CAGE) {
                                    joiners.forEachIndexed { index, member ->
                                        val level = trialCageFirstWarSkillLevel(member)
                                        output += "Participant Cage ${index + 1} — ${member.playerName} : première compétence War du premier héros, niveau ${level.takeIf { it > 0 }?.toString() ?: "non renseigné"}; ${member.heroSkillSummary.take(220)}"
                                    }
                                    if (joiners.isEmpty()) {
                                        output += "Aucun participant Cage confirmé : indique pour chaque joueur la première compétence War du premier héros, avec son niveau et la confirmation Cage W1."
                                    }
                                } else {
                                    val used = mutableSetOf<String>()
                                    joiners.forEach { member ->
                                        val text = lower(member)
                                        val tag = tags.firstOrNull { (tagName, words) ->
                                            words.any(text::contains) && itTagNotUsed(used, tagName)
                                        }?.first
                                        if (tag != null && used.add(tag)) {
                                            output += "Soutien ${used.size} — ${member.playerName} : rôle ${tag}; ${member.heroSkillSummary.take(220)}"
                                        }
                                        if (used.size >= 4) return@forEach
                                    }
                                    if (used.isEmpty()) {
                                        output += "Aucun bonus distinct identifiable : complète les compétences War et les données du robot pour obtenir une répartition fiable."
                                    }
                                }
                                output += "À confirmer : simulation basée sur les informations saisies/scannées, pas sur des tests de combat de cette alliance."
                                simulation = output
                            }
                        },
                        enabled = isOfficer && (workspace.ownProfile.playerName.isNotBlank() || workspace.members.isNotEmpty()),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(localizedAppText(localizedAppText("Lancer la simulation (R4 / R5)")))
                    }
                    simulation.forEach { line ->
                        Text(line, style = MaterialTheme.typography.bodySmall, color = if (line.startsWith("À confirmer")) Color(0xFFFBBF24) else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        item {
            Text(
                localizedAppText("Les profils synchronisés sont chargés depuis le cloud selon les droits de visibilité du rang dans l'alliance. Les ajouts manuels effectués ici restent enregistrés localement sur cet appareil."),
                color = Color(0xFFFBBF24),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }

    if (showAddMember) {
        AlertDialog(
            onDismissRequest = { showAddMember = false },
            title = { Text(localizedAppText(localizedAppText("Ajouter un membre"))) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    OutlinedTextField(memberName, { memberName = it }, label = { Text(localizedAppText(localizedAppText("Pseudo du joueur"))) }, singleLine = true)
                    OutlinedTextField(memberPower, { memberPower = it }, label = { Text(localizedAppText(localizedAppText("Puissance (facultatif)"))) }, singleLine = true)
                    Text(localizedAppText(localizedAppText("Rang dans l'alliance")), style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(AllianceRank.entries) { item ->
                            FilterChip(selected = memberRank == item, onClick = { memberRank = item }, label = { Text(item.name) })
                        }
                    }
                    OutlinedTextField(
                        memberSkills, { memberSkills = it },
                        label = { Text(localizedAppText(localizedAppText("Héros et compétences War (copier les infos)"))) },
                        minLines = 3, modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Pour la Cage : un participant ne compte que la compétence War W1 du 1er héros (« 1er héros : Nom — Cage W1 niv. 5: effet »). Pour le chef de ralliement, les compétences War des trois héros comptent : indique une ligne distincte par compétence confirmée, par exemple « 1er héros : Nom — Cage W1 niv. 5: effet », puis W2/W3 si elles sont présentes, et fais de même pour les 2e et 3e héros. Les effets non confirmés, bonus d'équipement et bonus de robot ne doivent pas être recopiés comme compétences Cage.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        memberRobots, { memberRobots = it },
                        label = { Text(localizedAppText(localizedAppText("Robot / bonus (facultatif)"))) },
                        minLines = 2, modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val newMember = AlliancePlayerProfile(
                            id = UUID.randomUUID().toString(),
                            playerName = memberName.trim(),
                            server = workspace.server,
                            allianceName = workspace.allianceName,
                            rank = memberRank,
                            powerText = memberPower.trim(),
                            heroSkillSummary = memberSkills.trim(),
                            robotSummary = memberRobots.trim(),
                            updatedAtIso = Instant.now().toString()
                        )
                        onSaveWorkspace(workspace.copy(members = workspace.members.filterNot { it.playerName.equals(newMember.playerName, true) } + newMember))
                        memberName = ""; memberPower = ""; memberSkills = ""; memberRobots = ""
                        memberRank = AllianceRank.R1
                        showAddMember = false
                        simulation = emptyList()
                    },
                    enabled = memberName.isNotBlank() && isOfficer
                ) { Text(localizedAppText(localizedAppText("Enregistrer"))) }
            },
            dismissButton = {
                TextButton(onClick = { showAddMember = false }) { Text(localizedAppText(localizedAppText("Annuler"))) }
            }
        )
    }
}

private fun itTagNotUsed(used: Set<String>, tag: String): Boolean = tag !in used

private fun notifyImprovementUpdate(context: Context, title: String, status: String) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val channelId = "app_improvement_updates"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        manager.createNotificationChannel(
            NotificationChannel(channelId, "Réponses aux propositions", NotificationManager.IMPORTANCE_DEFAULT)
        )
    }
    val statusText = when (status) {
        "accepted" -> "Ta proposition a été acceptée."
        "rejected" -> "Ta proposition a été refusée."
        "needs_info" -> "Le développeur demande des précisions."
        "in_progress" -> "Ta proposition est en cours de développement."
        "implemented" -> "L'amélioration est maintenant intégrée."
        else -> "Le statut de ta proposition a changé."
    }
    val notification = NotificationCompat.Builder(context, channelId)
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle("Réponse à : $title")
        .setContentText(statusText)
        .setAutoCancel(true)
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .build()
    manager.notify((title + status).hashCode(), notification)
}

private fun notifyAllianceJoinRequests(context: Context, count: Int) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val channelId = "alliance_join_requests"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        manager.createNotificationChannel(
            NotificationChannel(channelId, "Demandes de l'alliance", NotificationManager.IMPORTANCE_DEFAULT)
        )
    }
    val notification = NotificationCompat.Builder(context, channelId)
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle("Nouvelle demande dans ton alliance")
        .setContentText(if (count == 1) "1 joueur attend la validation d'un R4/R5." else "$count joueurs attendent la validation d'un R4/R5.")
        .setAutoCancel(true)
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .build()
    manager.notify(7301, notification)
}



@Composable
private fun AllianceCloudControls(server: String, allianceName: String) {
    val currentLang = LocalAssistantLanguage.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = remember(context) { SupabaseAuthRepository(context) }
    val prefs = remember(context) {
        context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
    }
    var allianceId by remember {
        mutableStateOf(prefs.getString("cloud_alliance_id", "").orEmpty())
    }
    var inviteInput by remember { mutableStateOf("") }
    var inviteCode by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var myCloudRank by remember { mutableStateOf("") }
    var r4Members by remember { mutableStateOf(emptyList<AlliancePlayerProfile>()) }
    var selectedR4 by remember { mutableStateOf<AlliancePlayerProfile?>(null) }
    var transferBusy by remember { mutableStateOf(false) }
    var transferMessage by remember { mutableStateOf<String?>(null) }
    var transferError by remember { mutableStateOf(false) }
    var isAppDeveloper by remember { mutableStateOf(false) }
    val signedIn = auth.currentSession() != null

    LaunchedEffect(allianceId, signedIn) {
        val developer = if (signedIn) {
            auth.isAppDeveloper().getOrDefault(false)
        } else {
            false
        }
        isAppDeveloper = developer
        if (signedIn && allianceId.isNotBlank()) {
            auth.fetchMyAllianceRank(allianceId).onSuccess { currentRank ->
                myCloudRank = currentRank.orEmpty()
                if (currentRank == "R5" || (developer && currentRank == "R4")) {
                    auth.fetchAllianceRoster(allianceId).onSuccess { roster ->
                        r4Members = roster.filter { it.rank == AllianceRank.R4 }
                    }
                } else {
                    r4Members = emptyList()
                }
            }
        } else {
            myCloudRank = ""
            r4Members = emptyList()
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF172333))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text(localizedAppText(localizedAppText("Alliance partagée en ligne")), fontWeight = FontWeight.Bold)
            Text(
                localizedAppText("Crée l'espace cloud de ton alliance ou rejoins celui d'un autre joueur avec un code d'invitation. Le rang R5 du créateur est attribué côté serveur."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!signedIn) {
                Text(localizedAppText(localizedAppText("Connecte-toi d'abord dans « Compte & sauvegarde cloud » pour utiliser ces fonctions.")),
                    color = Color(0xFFFBBF24), style = MaterialTheme.typography.bodySmall)
            } else {
                if (allianceId.isBlank()) {
                    OutlinedButton(
                        onClick = {
                            allianceId = prefs.getString("cloud_alliance_id", "").orEmpty()
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(localizedAppText(localizedAppText("Actualiser le lien cloud après connexion"))) }
                    Button(
                        onClick = {
                            scope.launch {
                                busy = true
                                message = null
                                auth.createAlliance(server, allianceName)
                                    .onSuccess { id ->
                                        allianceId = id
                                        prefs.edit().putString("cloud_alliance_id", id).apply()
                                        message = localizedUiText(currentLang, "Alliance créée en ligne. Tu es enregistré comme R5.", "Alliance created online. You are registered as R5.", "Allianz online erstellt. Du bist als R5 registriert.", "İttifak çevrimiçi oluşturuldu. R5 olarak kaydedildin.", "Альянс создан онлайн. Вы зарегистрированы как R5.", "联盟已在线创建。你已登记为 R5。", "Alleanza creata online. Sei registrato come R5.")
                                        isError = false
                                    }
                                    .onFailure {
message = localizedFailureMessage(currentLang, it, "Création impossible.")
                                        isError = true
                                    }
                                busy = false
                            }
                        },
                        enabled = !busy && server.isNotBlank() && allianceName.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (busy) localizedAppText(localizedAppText("Création…")) else localizedAppText(localizedAppText("Créer cette alliance dans le cloud"))) }
                } else {
                    Text(localizedAppText(localizedAppText("Alliance cloud liée : $allianceId")), style = MaterialTheme.typography.bodySmall)
                    if (myCloudRank.isNotBlank()) {
                        Text(localizedAppText(localizedAppText("Ton rang confirmé dans le cloud : $myCloudRank")), color = Color(0xFF86EFAC), style = MaterialTheme.typography.bodySmall)
                    }
                    if (myCloudRank == "R5" || (isAppDeveloper && myCloudRank == "R4")) {
                        Divider()
                        Text(
                            if (isAppDeveloper && myCloudRank == "R4") {
                                localizedUiText(currentLang, "Privilèges développeur · Gestion R5", "Developer privileges · R5 management", "Entwicklerrechte · R5-Verwaltung", "Geliştirici ayrıcalıkları · R5 yönetimi", "Права разработчика · управление R5", "开发者权限 · R5 管理", "Privilegi sviluppatore · Gestione R5")
                            } else {
                                localizedUiText(currentLang, "Transférer le poste de R5", "Transfer R5 leadership", "R5-Führung übertragen", "R5 liderliğini devret", "Передать руководство R5", "转让 R5 职位", "Trasferisci la leadership R5")
                            },
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (isAppDeveloper && myCloudRank == "R4") {
                                localizedUiText(currentLang, "Ton rang d'alliance reste R4. En tant que développeur unique de l'application, tu peux aussi gérer les fonctions R5. Choisis un membre R4 pour lui transférer le poste R5.", "Your alliance rank remains R4. As the app's sole developer, you can also manage R5 functions. Choose an R4 member to transfer R5 leadership to them.", "Dein Allianzrang bleibt R4. Als alleiniger App-Entwickler kannst du auch R5-Funktionen verwalten. Wähle ein R4-Mitglied, dem du die R5-Führung überträgst.", "İttifak rütben R4 olarak kalır. Uygulamanın tek geliştiricisi olarak R5 işlevlerini de yönetebilirsin. R5 liderliğini devretmek için bir R4 üyesi seç.", "Ваш ранг в альянсе останется R4. Как единственный разработчик приложения, вы также можете управлять функциями R5. Выберите участника R4 для передачи руководства.", "你的联盟职位仍为 R4。作为应用唯一开发者，你也可以管理 R5 功能。选择一名 R4 成员，将 R5 职位转交给他。", "Il tuo grado nell'alleanza resta R4. In qualità di unico sviluppatore dell'app, puoi anche gestire le funzioni R5. Scegli un membro R4 a cui trasferire la leadership R5.")
                            } else {
                                localizedUiText(currentLang, "Choisis un membre déjà R4. Après confirmation, il deviendra R5 et ton compte passera R4.", "Choose an existing R4 member. After confirmation, they become R5 and your account moves to R4.", "Wähle ein bestehendes R4-Mitglied. Nach der Bestätigung wird es R5 und dein Konto wechselt zu R4.", "Mevcut bir R4 üyesi seç. Onaydan sonra R5 olur ve hesabın R4'e geçer.", "Выберите действующего участника R4. После подтверждения он станет R5, а ваш аккаунт перейдёт на R4.", "选择一名现有 R4 成员。确认后，该成员将成为 R5，你的账号将变为 R4。", "Scegli un membro R4 esistente. Dopo la conferma, diventerà R5 e il tuo account passerà a R4.")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    transferBusy = true
                                    auth.fetchAllianceRoster(allianceId).onSuccess { roster ->
                                        r4Members = roster.filter { it.rank == AllianceRank.R4 }
                                        transferMessage = localizedUiText(currentLang, "Liste des R4 actualisée.", "R4 list refreshed.", "R4-Liste aktualisiert.", "R4 listesi yenilendi.", "Список R4 обновлён.", "R4 列表已刷新。", "Elenco R4 aggiornato.")
                                        transferError = false
                                    }.onFailure {
transferMessage = localizedFailureMessage(currentLang, it, "Chargement des R4 impossible.")
                                        transferError = true
                                    }
                                    transferBusy = false
                                }
                            },
                            enabled = !transferBusy,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(localizedAppText(localizedAppText("Actualiser la liste des R4"))) }
                        if (r4Members.isEmpty()) {
                            Text(localizedAppText(localizedAppText("Aucun membre R4 disponible dans la liste cloud.")), style = MaterialTheme.typography.bodySmall)
                        } else {
                            r4Members.forEach { member ->
                                OutlinedButton(
                                    onClick = { selectedR4 = member },
                                    enabled = !transferBusy,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(localizedAppText(localizedAppText("${member.playerName} · R4")))
                                }
                            }
                        }
                        transferMessage?.let {
                            Text(it, color = if (transferError) Color(0xFFFCA5A5) else Color(0xFF86EFAC), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                busy = true
                                message = null
                                auth.createAllianceInvite(allianceId, 105)
                                    .onSuccess {
                                        inviteCode = it
                                        message = localizedUiText(currentLang, "Code créé. Transmets-le uniquement aux membres de ton alliance.", "Code created. Share it only with members of your alliance.", "Code erstellt. Teile ihn nur mit Mitgliedern deiner Allianz.", "Kod oluşturuldu. Yalnızca ittifak üyelerinle paylaş.", "Код создан. Передавайте его только участникам своего альянса.", "邀请码已创建。请仅与联盟成员分享。", "Codice creato. Condividilo solo con i membri della tua alleanza.")
                                        isError = false
                                    }
                                    .onFailure {
message = localizedFailureMessage(currentLang, it, "Création du code impossible.")
                                        isError = true
                                    }
                                busy = false
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (busy) localizedAppText(localizedAppText("Génération…")) else localizedAppText(localizedAppText("Générer un code d'invitation (105 membres max.)"))) }
                }
                if (inviteCode.isNotBlank()) {
                    OutlinedTextField(
                        value = inviteCode,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(localizedAppText(localizedAppText("Code d'invitation"))) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = inviteInput,
                    onValueChange = { inviteInput = it.trim().take(256) },
                    label = { Text(localizedAppText(localizedAppText("Code reçu pour rejoindre une alliance"))) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            busy = true
                            message = null
                            auth.acceptAllianceInvite(inviteInput)
                                .onSuccess { id ->
                                    allianceId = id
                                    prefs.edit().putString("cloud_alliance_id", id).apply()
                                    inviteCode = ""
                                    message = localizedUiText(currentLang, "Invitation acceptée. Ton compte a rejoint l'alliance.", "Invitation accepted. Your account has joined the alliance.", "Einladung angenommen. Dein Konto ist der Allianz beigetreten.", "Davet kabul edildi. Hesabın ittifaka katıldı.", "Приглашение принято. Ваш аккаунт вступил в альянс.", "邀请已接受。你的账户已加入联盟。", "Invito accettato. Il tuo account è entrato nell'alleanza.")
                                    isError = false
                                }
                                .onFailure {
message = localizedFailureMessage(currentLang, it, "Invitation refusée.")
                                    isError = true
                                }
                            busy = false
                        }
                    },
                    enabled = !busy && inviteInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (busy) localizedAppText(localizedAppText("Vérification…")) else localizedAppText(localizedAppText("Rejoindre avec ce code"))) }
            }
            message?.let {
                Text(it, color = if (isError) Color(0xFFFCA5A5) else Color(0xFF86EFAC),
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    selectedR4?.let { candidate ->
        AlertDialog(
            onDismissRequest = { if (!transferBusy) selectedR4 = null },
            title = { Text(localizedUiText(currentLang, "Confirmer le transfert du R5", "Confirm R5 leadership transfer", "Übertragung der R5-Führung bestätigen", "R5 liderlik devrini onayla", "Подтвердить передачу руководства R5", "确认转让 R5 职位", "Conferma il trasferimento della leadership R5")) },
            text = {
                Text(localizedUiText(currentLang, "Confirmer que ${candidate.playerName} devient R5 ? Ton propre rang passera automatiquement à R4.", "Confirm that ${candidate.playerName} becomes R5? Your rank will automatically move to R4.", "Bestätigen, dass ${candidate.playerName} R5 wird? Dein Rang wechselt automatisch zu R4.", " ${candidate.playerName} R5 olsun mu? Senin rütben otomatik olarak R4'e düşecek.", "Подтвердить, что ${candidate.playerName} станет R5? Ваш ранг автоматически изменится на R4.", "确认让 ${candidate.playerName} 成为 R5？你的职位将自动变为 R4。", "Confermi che ${candidate.playerName} diventi R5? Il tuo grado passerà automaticamente a R4."))
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            transferBusy = true
                            transferMessage = null
                            auth.transferAllianceR5(allianceId, candidate.id)
                                .onSuccess {
                                    myCloudRank = "R4"
                                    r4Members = emptyList()
                                    transferMessage = localizedUiText(currentLang, "Transfert effectué. ${candidate.playerName} est le nouveau R5.", "Transfer complete. ${candidate.playerName} is the new R5.", "Übertragung abgeschlossen. ${candidate.playerName} ist der neue R5.", "Devir tamamlandı. Yeni R5: ${candidate.playerName}.", "Передача завершена. ${candidate.playerName} теперь R5.", "转让完成。${candidate.playerName} 现在是新的 R5。", "Trasferimento completato. ${candidate.playerName} è il nuovo R5.")
                                    transferError = false
                                    selectedR4 = null
                                }
                                .onFailure {
transferMessage = localizedFailureMessage(currentLang, it, "Transfert impossible.")
                                    transferError = true
                                }
                            transferBusy = false
                        }
                    },
                    enabled = !transferBusy
                ) { Text(if (transferBusy) localizedAppText(localizedAppText("Transfert…")) else localizedAppText(localizedAppText("Confirmer le transfert"))) }
            },
            dismissButton = {
                TextButton(onClick = { selectedR4 = null }, enabled = !transferBusy) { Text(localizedAppText(localizedAppText("Annuler"))) }
            }
        )
    }
}

@Composable
private fun ImprovementRequestsScreen(auth: SupabaseAuthRepository) {
    val currentLang = LocalAssistantLanguage.current
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember(context) { context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val session = auth.currentSession()
    var isDeveloper by remember { mutableStateOf(false) }
    var requests by remember { mutableStateOf<List<SupabaseAuthRepository.ImprovementRequest>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedPhoto by remember { mutableStateOf<Uri?>(null) }
    var pendingPhotoRequestId by remember { mutableStateOf(prefs.getString("pending_idea_photo_request_id", null)) }
    var pendingPhotoMime by remember { mutableStateOf(prefs.getString("pending_idea_photo_mime", null)) }
    var pendingPhotoBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingPhotoLoading by remember { mutableStateOf(pendingPhotoRequestId != null) }
    var openingPhoto by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf("idea") }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<SupabaseAuthRepository.ImprovementRequest?>(null) }
    var reply by remember { mutableStateOf("") }
    var reviewBusy by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<SupabaseAuthRepository.ImprovementRequest?>(null) }
    var deleteBusy by remember { mutableStateOf(false) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        selectedPhoto = uri
    }

    LaunchedEffect(pendingPhotoRequestId) {
        val requestId = pendingPhotoRequestId
        if (requestId == null) {
            pendingPhotoBytes = null
            pendingPhotoLoading = false
        } else {
            pendingPhotoLoading = true
            val restoredBytes = withContext(Dispatchers.IO) {
                runCatching {
                    File(context.filesDir, "pending_idea_photo_$requestId.bin")
                        .takeIf { it.isFile }
                        ?.readBytes()
                }.getOrNull()
            }
            pendingPhotoBytes = restoredBytes
            pendingPhotoLoading = false
        }
    }

    LaunchedEffect(pendingPhotoRequestId, pendingPhotoBytes, pendingPhotoLoading) {
        if (!pendingPhotoLoading && pendingPhotoRequestId != null && pendingPhotoBytes == null) {
            prefs.edit()
                .remove("pending_idea_photo_request_id")
                .remove("pending_idea_photo_mime")
                .apply()
            pendingPhotoRequestId = null
            pendingPhotoMime = null
            message = localizedUiText(
                currentLang,
                "La photo à joindre n'est plus disponible sur cet appareil. Sélectionne-la à nouveau pour l'envoyer.",
                "The pending photo is no longer available on this device. Select it again to upload it.",
                "Das ausstehende Foto ist auf diesem Gerät nicht mehr verfügbar. Wähle es erneut aus.",
                "Bekleyen fotoğraf artık bu cihazda bulunmuyor. Yüklemek için yeniden seç.",
                "Фото для прикрепления больше недоступно на устройстве. Выберите его заново.",
                "待附加的照片已不在此设备上，请重新选择并上传。",
                "La foto in sospeso non è più disponibile sul dispositivo. Selezionala di nuovo."
            )
            isError = true
        }
    }

    fun refresh() {
        scope.launch {
            loading = true
            val developerAccess = auth.isAppDeveloper().getOrDefault(false)
            isDeveloper = developerAccess
            auth.fetchAppImprovementRequests(includeAuthorNames = developerAccess).onSuccess { updated ->
                if (!isDeveloper) {
                    updated.forEach { request ->
                        val key = "improvement_status_${request.id}"
                        val previous = prefs.getString(key, null)
                        if (previous != null && previous != request.status) {
                            notifyImprovementUpdate(context, request.title, request.status)
                        }
                        prefs.edit().putString(key, request.status).apply()
                    }
                }
                requests = updated
            }.onFailure { message = localizedFailureMessage(currentLang, it, "Chargement des propositions impossible."); isError = true }
            loading = false
        }
    }

    DisposableEffect(session?.user_id, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && session != null) refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(session?.user_id) {
        if (session != null) refresh()
    }

    val categoryLabels = mapOf(
        "bug" to localizedUiText(currentLang, "Bug / problème", "Bug / issue", "Fehler / Problem", "Hata / sorun", "Ошибка / проблема", "错误 / 问题", "Bug / problema"),
        "idea" to localizedUiText(currentLang, "Nouvelle idée", "New idea", "Neue Idee", "Yeni fikir", "Новая идея", "新想法", "Nuova idea"),
        "game_data" to localizedUiText(currentLang, "Données du jeu", "Game data", "Spieldaten", "Oyun verileri", "Данные игры", "游戏数据", "Dati di gioco"),
        "interface" to localizedUiText(currentLang, "Interface", "Interface", "Oberfläche", "Arayüz", "Интерфейс", "界面", "Interfaccia"),
        "performance" to localizedUiText(currentLang, "Performance", "Performance", "Leistung", "Performans", "Производительность", "性能", "Prestazioni"),
        "other" to localizedUiText(currentLang, "Autre", "Other", "Sonstiges", "Diğer", "Другое", "其他", "Altro")
    )
    val statusLabels = mapOf(
        "pending" to localizedUiText(currentLang, "En attente", "Pending", "Ausstehend", "Beklemede", "Ожидает", "待处理", "In attesa"),
        "accepted" to localizedUiText(currentLang, "Acceptée", "Accepted", "Angenommen", "Kabul edildi", "Принято", "已接受", "Accettato"),
        "rejected" to localizedUiText(currentLang, "Refusée", "Rejected", "Abgelehnt", "Reddedildi", "Отклонено", "已拒绝", "Rifiutato"),
        "needs_info" to localizedUiText(currentLang, "Précisions demandées", "More information needed", "Weitere Informationen erforderlich", "Ek bilgi gerekli", "Требуется уточнение", "需要补充信息", "Servono altre informazioni"),
        "in_progress" to localizedUiText(currentLang, "En développement", "In progress", "In Entwicklung", "Geliştiriliyor", "В разработке", "开发中", "In corso"),
        "implemented" to localizedUiText(currentLang, "Installée dans l'application", "Implemented in the app", "In der App umgesetzt", "Uygulamaya eklendi", "Добавлено в приложение", "已在应用中实现", "Implementato nell'app")
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF151C27)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(localizedAppText(localizedAppText("Proposer une amélioration")), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        localizedAppText("Partage une idée, signale un bug ou propose une amélioration. Tu pourras suivre la réponse du développeur ici."),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB8C3D1)
                    )
                    if (session == null) {
                        Text(localizedAppText(localizedAppText("Connecte-toi à ton compte pour envoyer une proposition.")), color = Color(0xFFFBBF24))
                    } else {
                        OutlinedTextField(
                            value = title, onValueChange = { title = it.take(120) },
                            label = { Text(localizedAppText(localizedAppText("Titre de la proposition"))) },
                            supportingText = { Text(localizedAppText(localizedAppText("${title.length}/120"))) },
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                        var expanded by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(categoryLabels[category] ?: localizedAppText(localizedAppText("Catégorie")))
                            }
                            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                categoryLabels.forEach { (key, label) ->
                                    DropdownMenuItem(text = { Text(label) }, onClick = { category = key; expanded = false })
                                }
                            }
                        }
                        OutlinedTextField(
                            value = description, onValueChange = { description = it.take(4000) },
                            label = { Text(localizedAppText(localizedAppText("Décris ton idée ou le problème"))) },
                            supportingText = { Text(localizedAppText(localizedAppText("${description.length}/4000 — ajoute des exemples si possible."))) },
                            minLines = 4, modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = { photoPicker.launch("image/*") },
                            enabled = !sending,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (selectedPhoto == null) "Joindre une photo (JPEG, PNG, WebP · 5 Mo max.)" else "Modifier la photo jointe")
                        }
                        selectedPhoto?.let { uri ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AsyncImage(
                                    model = uri,
                                    contentDescription = "Aperçu de la photo jointe",
                                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Text("Photo sélectionnée", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                TextButton(onClick = { selectedPhoto = null }, enabled = !sending) { Text("Retirer") }
                            }
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    sending = true
                                    message = null
                                    val photoUri = selectedPhoto
                                    val photoData = runCatching {
                                        photoUri?.let { uri ->
                                            val mime = context.contentResolver.getType(uri)?.lowercase()
                                                ?: error("Format de photo inconnu.")
                                            require(mime in setOf("image/jpeg", "image/png", "image/webp")) {
                                                "Choisis une image JPEG, PNG ou WebP."
                                            }
                                            val bytes = withContext(Dispatchers.IO) {
                                                context.contentResolver.openInputStream(uri)?.use { input ->
                                                    val output = ByteArrayOutputStream()
                                                    val buffer = ByteArray(8192)
                                                    var total = 0
                                                    while (true) {
                                                        val count = input.read(buffer)
                                                        if (count < 0) break
                                                        total += count
                                                        require(total <= 5 * 1024 * 1024) { "La photo dépasse la limite de 5 Mo." }
                                                        output.write(buffer, 0, count)
                                                    }
                                                    output.toByteArray()
                                                } ?: error("Impossible de lire la photo sélectionnée.")
                                            }
                                            Triple(mime, bytes, uri)
                                        }
                                    }
                                    if (photoData.isFailure) {
                                        message = localizedFailureMessage(currentLang, photoData.exceptionOrNull(), "Photo invalide.")
                                        isError = true
                                        sending = false
                                        return@launch
                                    }
                                    auth.submitAppImprovement(
                                        title, description, category,
                                        aiSummary = "",
                                        aiCategory = category,
                                        aiQuestions = emptyList(),
                                        sourceLanguage = currentLang.code
                                    ).onSuccess { requestId ->
                                        var attachmentFailed = false
                                        photoData.getOrNull()?.let { (mime, bytes) ->
                                            val savedForRetry = runCatching {
                                                withContext(Dispatchers.IO) {
                                                    File(context.filesDir, "pending_idea_photo_$requestId.bin").writeBytes(bytes)
                                                }
                                                prefs.edit()
                                                    .putString("pending_idea_photo_request_id", requestId)
                                                    .putString("pending_idea_photo_mime", mime)
                                                    .apply()
                                                pendingPhotoRequestId = requestId
                                                pendingPhotoMime = mime
                                                pendingPhotoBytes = bytes
                                                true
                                            }.getOrDefault(false)
                                            auth.uploadAppImprovementAttachment(requestId, mime, bytes)
                                                .onSuccess {
                                                    File(context.filesDir, "pending_idea_photo_$requestId.bin").delete()
                                                    prefs.edit()
                                                        .remove("pending_idea_photo_request_id")
                                                        .remove("pending_idea_photo_mime")
                                                        .apply()
                                                    pendingPhotoRequestId = null
                                                    pendingPhotoMime = null
                                                    pendingPhotoBytes = null
                                                }
                                                .onFailure { failure ->
                                                    attachmentFailed = true
                                                    message = if (savedForRetry) {
                                                        if (currentLang == AppLanguage.FR) {
                                                            "Proposition envoyée, mais la photo n'a pas pu être jointe. Tu pourras réessayer même après avoir fermé l'application."
                                                        } else {
                                                            "Proposition envoyée, mais la photo n'a pas pu être jointe : ${failure.message ?: "erreur inconnue"}. Tu pourras réessayer même après avoir fermé l'application."
                                                        }
                                                    } else {
                                                        "Proposition envoyée, mais la photo n'a pas pu être jointe et sa sauvegarde locale a échoué. Sélectionne à nouveau la photo pour réessayer."
                                                    }
                                                    if (!savedForRetry) {
                                                        pendingPhotoRequestId = null
                                                        pendingPhotoMime = null
                                                        pendingPhotoBytes = null
                                                    }
                                                    isError = true
                                                }
                                        }
                                        title = ""
                                        description = ""
                                        selectedPhoto = null
                                        if (!attachmentFailed) {
                                            message = localizedUiText(currentLang, "Proposition envoyée. Tu recevras la réponse dans cette rubrique.", "Suggestion sent. You will receive the response in this section.", "Vorschlag gesendet. Du erhältst die Antwort in diesem Bereich.", "Öneri gönderildi. Yanıtı bu bölümde alacaksın.", "Предложение отправлено. Ответ появится в этом разделе.", "建议已发送。你将在此栏目收到回复。", "Suggerimento inviato. Riceverai la risposta in questa sezione.")
                                            isError = false
                                        }
                                        refresh()
                                    }.onFailure {
message = localizedFailureMessage(currentLang, it, "Envoi impossible.")
                                        isError = true
                                    }
                                    sending = false
                                }
                            },
                            enabled = !sending && pendingPhotoRequestId == null && title.trim().length >= 5 && description.trim().length >= 15,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (sending) CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp)
                            else Text(localizedAppText(localizedAppText("Envoyer ma proposition")))
                        }
                    }
                    if (pendingPhotoRequestId != null && pendingPhotoMime != null && pendingPhotoBytes != null) {
                        OutlinedButton(
                            onClick = {
                                val requestId = pendingPhotoRequestId
                                val mime = pendingPhotoMime
                                val bytes = pendingPhotoBytes
                                if (requestId != null && mime != null && bytes != null) {
                                    scope.launch {
                                        sending = true
                                        auth.uploadAppImprovementAttachment(requestId, mime, bytes)
                                            .onSuccess {
                                                File(context.filesDir, "pending_idea_photo_$requestId.bin").delete()
                                                prefs.edit()
                                                    .remove("pending_idea_photo_request_id")
                                                    .remove("pending_idea_photo_mime")
                                                    .apply()
                                                pendingPhotoRequestId = null
                                                pendingPhotoMime = null
                                                pendingPhotoBytes = null
                                                message = localizedUiText(currentLang, "Photo jointe avec succès à ta proposition.", "Photo successfully attached to your suggestion.", "Foto erfolgreich an deinen Vorschlag angehängt.", "Fotoğraf önerine başarıyla eklendi.", "Фотография успешно прикреплена к предложению.", "照片已成功附加到建议。", "Foto allegata correttamente al suggerimento.")
                                                isError = false
                                                refresh()
                                            }
                                            .onFailure {
                                                message = localizedFailureMessage(currentLang, it, "Nouvel essai impossible. Réessaie plus tard.")
                                                isError = true
                                            }
                                        sending = false
                                    }
                                }
                            },
                            enabled = !sending,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (sending) "Nouvel essai…" else localizedUiText(currentLang, "Réessayer de joindre la photo", "Retry attaching photo", "Foto erneut anhängen", "Fotoğrafı yeniden ekle", "Повторить прикрепление фото", "重试附加照片", "Riprova ad allegare la foto"))
                        }
                    }
                    message?.let { Text(it, color = if (isError) Color(0xFFFCA5A5) else Color(0xFF86EFAC), style = MaterialTheme.typography.bodySmall) }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (isDeveloper) localizedAppText(localizedAppText("Toutes les propositions · Développeur")) else localizedAppText(localizedAppText("Mes propositions")), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { refresh() }, enabled = !loading) {
                    if (loading) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp) else Text(localizedAppText(localizedAppText("Actualiser")))
                }
            }
        }

        if (session != null && requests.isEmpty() && !loading) {
            item { Text(localizedAppText(localizedAppText("Aucune proposition pour le moment.")), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }

        items(requests, key = { it.id }) { item ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF151C27)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TranslatedIdeaText(
                            originalText = item.title,
                            sourceLanguage = item.sourceLanguage,
                            targetLanguage = currentLang,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.weight(1f)
                        )
                        Text(statusLabels[item.status] ?: item.status, color = when (item.status) {
                            "accepted", "implemented" -> Color(0xFF86EFAC)
                            "rejected" -> Color(0xFFFCA5A5)
                            "needs_info" -> Color(0xFFFBBF24)
                            else -> Color(0xFFB8C3D1)
                        }, style = MaterialTheme.typography.labelSmall)
                    }
                    Text(categoryLabels[item.category] ?: item.category, style = MaterialTheme.typography.labelSmall, color = Color(0xFFFFC18A))
                    TranslatedIdeaText(
                        originalText = item.description,
                        sourceLanguage = item.sourceLanguage,
                        targetLanguage = currentLang,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (item.attachmentPath.isNotBlank()) {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    openingPhoto = true
                                    auth.createAppImprovementAttachmentUrl(item.attachmentPath).onSuccess { url ->
                                        runCatching { uriHandler.openUri(url) }
                                            .onFailure { message = "Impossible d'ouvrir la photo."; isError = true }
                                    }.onFailure {
                                        message = localizedFailureMessage(currentLang, it, "Photo indisponible.")
                                        isError = true
                                    }
                                    openingPhoto = false
                                }
                            },
                            enabled = !openingPhoto
                        ) {
                            Text(if (openingPhoto) "Ouverture…" else "Voir la photo jointe")
                        }
                    }
                    if (isDeveloper) {
                        Text(localizedAppText(localizedAppText("Joueur : ${item.authorName}")), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (item.aiSummary.isNotBlank()) {
                            Text(localizedAppText(localizedAppText("Pré-analyse IA : ${item.aiSummary}")), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (item.replyHistory.isNotEmpty()) {
                        Text(localizedAppText(localizedAppText("Historique des réponses")), fontWeight = FontWeight.SemiBold, color = Color(0xFFFFC18A))
                        item.replyHistory.forEachIndexed { replyIndex, historicalReply ->
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    localizedAppText(localizedAppText("Réponse du développeur #${replyIndex + 1}")),
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.labelMedium
                                )
                                TranslatedIdeaText(
                                    originalText = historicalReply.text,
                                    sourceLanguage = historicalReply.language,
                                    targetLanguage = currentLang,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    historicalReply.createdAt,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else if (item.developerReply.isNotBlank()) {
                        Text(localizedAppText(localizedAppText("Réponse du développeur")), fontWeight = FontWeight.SemiBold, color = Color(0xFFFFC18A))
                        TranslatedIdeaText(
                            originalText = item.developerReply,
                            sourceLanguage = item.developerReplyLanguage,
                            targetLanguage = currentLang,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (isDeveloper) {
                        OutlinedButton(
                            onClick = { selected = item; reply = item.developerReply },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(localizedAppText(localizedAppText("Traiter cette proposition"))) }
                        OutlinedButton(
                            onClick = { deleteTarget = item },
                            enabled = !deleteBusy,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(localizedAppText(localizedAppText("Supprimer cette proposition"))) }
                    }
                }
            }
        }
    }


    deleteTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { if (!deleteBusy) deleteTarget = null },
            title = { Text(localizedAppText(localizedAppText("Supprimer définitivement ?"))) },
            text = {
                Text(localizedUiText(
                    currentLang,
                    "Cette action supprimera la proposition de tous les utilisateurs. Seul le développeur peut confirmer cette suppression.",
                    "This will permanently remove the suggestion for all users. Only the developer can confirm this deletion.",
                    "Dieser Vorschlag wird für alle Nutzer endgültig gelöscht. Nur der Entwickler kann dies bestätigen.",
                    "Bu öneri tüm kullanıcılardan kalıcı olarak silinir. Bu silme işlemini yalnızca geliştirici onaylayabilir.",
                    "Предложение будет окончательно удалено для всех пользователей. Подтвердить удаление может только разработчик.",
                    "此建议将从所有用户处永久删除。只有开发者可以确认删除。",
                    "La proposta verrà eliminata definitivamente per tutti gli utenti. Solo lo sviluppatore può confermare l'eliminazione."
                ))
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            deleteBusy = true
                            auth.deleteAppImprovement(item.id)
                                .onSuccess {
                                    requests = requests.filterNot { it.id == item.id }
                                    deleteTarget = null
                                    message = localizedUiText(currentLang, "Proposition supprimée.", "Suggestion deleted.", "Vorschlag gelöscht.", "Öneri silindi.", "Предложение удалено.", "建议已删除。", "Proposta eliminata.")
                                    isError = false
                                }
                                .onFailure {
message = localizedFailureMessage(currentLang, it, "Suppression impossible.")
                                    isError = true
                                }
                            deleteBusy = false
                        }
                    },
                    enabled = !deleteBusy
                ) { Text(if (deleteBusy) localizedAppText(localizedAppText("Suppression…")) else localizedAppText(localizedAppText("Supprimer"))) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }, enabled = !deleteBusy) {
                    Text(localizedAppText(localizedAppText("Annuler")))
                }
            }
        )
    }

    selected?.let { item ->
        var status by remember(item.id) { mutableStateOf(item.status.takeIf { it != "pending" } ?: "accepted") }
        AlertDialog(
            onDismissRequest = { if (!reviewBusy) selected = null },
            title = { Text(localizedAppText(localizedAppText("Répondre à la proposition"))) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TranslatedIdeaText(
                        originalText = item.title,
                        sourceLanguage = item.sourceLanguage,
                        targetLanguage = currentLang,
                        style = MaterialTheme.typography.titleSmall
                    )
                    TranslatedIdeaText(
                        originalText = item.description,
                        sourceLanguage = item.sourceLanguage,
                        targetLanguage = currentLang,
                        style = MaterialTheme.typography.bodySmall
                    )
                    var expanded by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(statusLabels[status] ?: status)
                        }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            listOf("accepted", "rejected", "needs_info", "in_progress", "implemented").forEach { key ->
                                DropdownMenuItem(text = { Text(statusLabels[key] ?: key) }, onClick = { status = key; expanded = false })
                            }
                        }
                    }
                    OutlinedTextField(
                        value = reply, onValueChange = { reply = it.take(3000) },
                        label = { Text(localizedAppText(localizedAppText("Ta réponse au joueur"))) },
                        minLines = 3, modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            reviewBusy = true
                            auth.reviewAppImprovement(
                                item.id,
                                status,
                                reply,
                                replyLanguage = OnDeviceIdeaTranslator.resolveReplyLanguage(
                                    item.developerReply, item.developerReplyLanguage, reply, currentLang.code
                                )
                            )
                                .onSuccess {
                                    message = localizedUiText(currentLang, "Réponse enregistrée et visible par le joueur.", "Reply saved and visible to the player.", "Antwort gespeichert und für den Spieler sichtbar.", "Yanıt kaydedildi ve oyuncu tarafından görülebilir.", "Ответ сохранён и виден игроку.", "回复已保存，玩家可以查看。", "Risposta salvata e visibile al giocatore.")
                                    isError = false
                                    selected = null
                                    refresh()
                                }
                                .onFailure {
message = localizedFailureMessage(currentLang, it, "Enregistrement impossible.")
                                    isError = true
                                }
                            reviewBusy = false
                        }
                    },
                    enabled = !reviewBusy
                ) { Text(if (reviewBusy) localizedAppText(localizedAppText("Enregistrement…")) else localizedAppText(localizedAppText("Envoyer la réponse"))) }
            },
            dismissButton = {
                TextButton(onClick = { selected = null }, enabled = !reviewBusy) { Text(localizedAppText(localizedAppText("Annuler"))) }
            }
        )
    }
}
