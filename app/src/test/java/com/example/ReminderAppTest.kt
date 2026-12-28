package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.data.ReminderDatabase
import com.example.data.ReminderLogEntity
import com.example.data.ReminderPreferences
import com.example.model.ReminderSlot
import com.example.model.ReminderSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReminderAppTest {

    private fun millisAt(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance().apply {
            set(year, month, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `next trigger schedules today before 09h and next day after 09h`() {
        val beforeNine = millisAt(2026, Calendar.DECEMBER, 24, 8, 15)
        val expectedToday = millisAt(2026, Calendar.DECEMBER, 24, 9, 0)
        assertEquals(expectedToday, ReminderScheduler.calculateNextTriggerMillis(9, 0, beforeNine))

        val afterNine = millisAt(2026, Calendar.DECEMBER, 24, 9, 1)
        val expectedTomorrow = millisAt(2026, Calendar.DECEMBER, 25, 9, 0)
        assertEquals(expectedTomorrow, ReminderScheduler.calculateNextTriggerMillis(9, 0, afterNine))
    }

    @Test
    fun `findNextReminder picks 18h30 between 09h and 18h30 and returns null when both paused`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ReminderPreferences(context)
        prefs.resetDefaults()

        val midday = millisAt(2026, Calendar.DECEMBER, 24, 12, 30)
        val state = prefs.load()
        assertEquals(18, state.evening.hour)
        assertEquals(30, state.evening.minute)
        assertEquals("18:30", state.evening.formattedTime)
        val next = ReminderScheduler.findNextReminder(context, state, midday)
        assertNotNull(next)
        assertEquals(ReminderSlot.EVENING, next?.slot)
        assertTrue(next?.isToday == true)

        val at1815 = millisAt(2026, Calendar.DECEMBER, 24, 18, 15)
        val stillEvening = ReminderScheduler.findNextReminder(context, state, at1815)
        assertEquals(ReminderSlot.EVENING, stillEvening?.slot)
        assertTrue(stillEvening?.isToday == true)

        val at1831 = millisAt(2026, Calendar.DECEMBER, 24, 18, 31)
        val nextMorning = ReminderScheduler.findNextReminder(context, state, at1831)
        assertEquals(ReminderSlot.MORNING, nextMorning?.slot)
        assertFalse(nextMorning?.isToday == true)

        prefs.setSlotEnabled(ReminderSlot.MORNING, false)
        prefs.setSlotEnabled(ReminderSlot.EVENING, false)
        val pausedNext = ReminderScheduler.findNextReminder(context, prefs.load(), midday)
        assertNull(pausedNext)
    }

    @Test
    fun `alternating messages switch between A and B by day and respect per-slot delivery keys`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ReminderPreferences(context)
        prefs.resetDefaults()
        val config = prefs.load().morning

        val oddDay = Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, 1, 9, 0, 0) // dayOfYear = 1 (odd -> A)
        }.timeInMillis
        val evenDay = Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, 2, 9, 0, 0) // dayOfYear = 2 (even -> B)
        }.timeInMillis

        val (msgOdd, isBOdd) = prefs.resolveMessage(config, alternatingEnabled = true, oddDay)
        val (msgEven, isBEven) = prefs.resolveMessage(config, alternatingEnabled = true, evenDay)
        assertFalse(isBOdd)
        assertTrue(isBEven)
        assertEquals(config.messageA, msgOdd)
        assertEquals(config.messageB, msgEven)

        val morningKey = prefs.buildDeliveryKey(ReminderSlot.MORNING, oddDay)
        val eveningKey = prefs.buildDeliveryKey(ReminderSlot.EVENING, oddDay)
        prefs.recordDeliveredKey(ReminderSlot.MORNING, morningKey)
        assertEquals(morningKey, prefs.getLastDeliveredKey(ReminderSlot.MORNING))
        assertEquals("", prefs.getLastDeliveredKey(ReminderSlot.EVENING))
        assertFalse(morningKey == eveningKey)
    }

    @Test
    fun `database inserts, updates completion, and clears reminder logs`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dao = ReminderDatabase.getInstance(context).reminderLogDao()
        dao.deleteAll()

        val id = dao.insert(
            ReminderLogEntity(
                slotId = ReminderSlot.MORNING.id,
                title = "Lembrete das 09:00",
                message = "Teste de ciclo",
                triggeredAtMillis = 1_700_000_000_000L,
                source = ReminderSource.TEST.code,
                completed = false,
            ),
        )
        var items = dao.observeAll().first()
        assertEquals(1, items.size)
        assertFalse(items.first().completed)

        dao.updateCompleted(id, true)
        items = dao.observeAll().first()
        assertTrue(items.first().completed)

        dao.deleteAll()
        assertTrue(dao.observeAll().first().isEmpty())
    }

    @Test
    fun `boot receiver handles reboot and time change intents without throwing`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runCatching {
            androidx.work.WorkManager.initialize(
                context,
                androidx.work.Configuration.Builder().build(),
            )
        }
        val receiver = BootReceiver()
        receiver.onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        receiver.onReceive(context, Intent(Intent.ACTION_TIME_CHANGED))
        receiver.onReceive(context, Intent(Intent.ACTION_TIMEZONE_CHANGED))

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        val shadowAlarm = org.robolectric.Shadows.shadowOf(alarmManager)
        assertTrue(shadowAlarm.scheduledAlarms.size >= 2)
    }

    @Test
    fun `morning and evening defaults always include turn on and turn off water messages`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ReminderPreferences(context)
        prefs.resetDefaults()

        // Simulate legacy boilerplate saved before the water message update
        prefs.updateSlotConfig(
            slot = ReminderSlot.MORNING,
            minute = 0,
            title = "Lembrete das 09:00",
            messageA = "Bom dia! Comece sua rotina com foco nas prioridades de hoje.",
            messageB = "Manhã de consistência: revise seu objetivo principal do dia.",
        )

        val state = prefs.load()
        assertTrue(state.morning.title.contains("ligar a água", ignoreCase = true))
        assertTrue(state.evening.title.contains("desligar a água", ignoreCase = true))

        val oddDay = millisAt(2026, Calendar.JANUARY, 1, 9, 0)
        val evenDay = millisAt(2026, Calendar.JANUARY, 2, 9, 0)

        listOf(oddDay, evenDay).forEach { day ->
            val (morningMsg, _) = prefs.resolveMessage(state.morning, alternatingEnabled = true, day)
            val (eveningMsg, _) = prefs.resolveMessage(state.evening, alternatingEnabled = true, day)
            assertTrue(morningMsg.contains("é hora de ligar a água", ignoreCase = true))
            assertTrue(eveningMsg.contains("é hora de desligar a água", ignoreCase = true))
        }
    }

    @Test
    fun `app update checker detects newer GitHub release and extracts apk asset`() {
        assertTrue(AppUpdateChecker.isRemoteVersionNewer("v1.2.0-b20", "1.1.0"))
        assertFalse(AppUpdateChecker.isRemoteVersionNewer("v1.1.0-b16", "1.1.0"))
        assertFalse(AppUpdateChecker.isRemoteVersionNewer("v1.0.15-1", "1.1.0"))

        val sampleJson = """
            {
              "tag_name": "v1.2.0-b20",
              "name": "Ciclo da Água (v1.2.0-b20)",
              "html_url": "https://github.com/robsonsilvadosanjos/Ciclo-da-gua/releases/tag/v1.2.0-b20",
              "body": "Melhorias no ciclo",
              "assets": [
                {
                  "name": "ciclo-da-agua-debug.apk",
                  "size": 10485760,
                  "browser_download_url": "https://github.com/robsonsilvadosanjos/Ciclo-da-gua/releases/download/v1.2.0-b20/ciclo-da-agua-debug.apk"
                }
              ]
            }
        """.trimIndent()

        val available = AppUpdateChecker.parseReleaseJson(sampleJson, "1.1.0")
        assertTrue(available is UpdateCheckState.UpdateAvailable)
        val parsed = available as UpdateCheckState.UpdateAvailable
        assertEquals("v1.2.0-b20", parsed.latestTag)
        assertTrue(parsed.downloadUrl.endsWith(".apk"))
        assertEquals("10,0 MB", AppUpdateChecker.formatApkSizeMb(parsed.apkSizeBytes))

        val upToDate = AppUpdateChecker.parseReleaseJson(sampleJson, "1.2.0")
        assertTrue(upToDate is UpdateCheckState.UpToDate)
    }

    @Test
    fun `in-app updater validates apk header and builds fileprovider install intent`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val updatesDir = java.io.File(context.cacheDir, "updates").apply { mkdirs() }
        val validApk = java.io.File(updatesDir, "test-valid.apk").apply {
            writeBytes(byteArrayOf('P'.code.toByte(), 'K'.code.toByte(), 3, 4, 0, 0))
        }
        val invalidFile = java.io.File(updatesDir, "test-invalid.apk").apply {
            writeText("<html>not an apk</html>")
        }

        assertTrue(AppUpdateChecker.hasZipMagicHeader(validApk))
        assertFalse(AppUpdateChecker.hasZipMagicHeader(invalidFile))

        val installIntent = AppUpdateChecker.buildInstallApkIntent(context, validApk)
        assertEquals(Intent.ACTION_VIEW, installIntent.action)
        assertEquals("application/vnd.android.package-archive", installIntent.type)
        assertTrue(installIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertEquals("${context.packageName}.fileprovider", installIntent.data?.authority)

        val exportsDir = java.io.File(context.cacheDir, "exports").apply { mkdirs() }
        val exportCsv = java.io.File(exportsDir, "ciclo-da-agua-historico.csv").apply {
            writeText("ID,Período\n1,Manhã")
        }
        val csvUri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            exportCsv,
        )
        assertEquals("${context.packageName}.fileprovider", csvUri.authority)

        val exportPdf = com.example.data.HistoryPdfExporter.outputFile(context).apply {
            writeText("%PDF-1.4\n")
        }
        assertEquals("ciclo-da-agua-historico.pdf", exportPdf.name)
        assertEquals("exports", exportPdf.parentFile?.name)
        val pdfUri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            exportPdf,
        )
        assertEquals("${context.packageName}.fileprovider", pdfUri.authority)

        val shareChooser = com.example.data.HistoryPdfExporter.buildSharePdfIntent(
            context = context,
            pdfFile = exportPdf,
            chooserTitle = "Compartilhar relatório em PDF",
        )
        assertEquals(Intent.ACTION_CHOOSER, shareChooser.action)
        assertTrue(shareChooser.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        @Suppress("DEPRECATION")
        val targetIntent = shareChooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
        assertNotNull(targetIntent)
        assertEquals(Intent.ACTION_SEND, targetIntent?.action)
        assertEquals("application/pdf", targetIntent?.type)
        assertEquals("ciclo-da-agua-historico.pdf", targetIntent?.getStringExtra(Intent.EXTRA_TITLE))
        assertNotNull(targetIntent?.clipData)
        assertTrue((targetIntent?.flags ?: 0) and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)

        val prefs = ReminderPreferences(context)
        val generatedCsv = prefs.exportHistoryCsv(
            context,
            listOf(
                ReminderLogEntity(
                    id = 1L,
                    slotId = ReminderSlot.EVENING.id,
                    title = "=SUM(A1:A2)",
                    message = "Teste de exportação",
                    triggeredAtMillis = millisAt(2026, Calendar.DECEMBER, 24, 19, 15),
                    source = ReminderSource.ALARM.code,
                    completed = true,
                ),
            ),
        )
        val csvContent = generatedCsv.readText(Charsets.UTF_8)
        assertTrue(csvContent.startsWith("\uFEFF"))
        assertTrue(csvContent.contains("\"Fim de tarde\""))
        assertFalse(csvContent.contains("(18:00)"))
        assertFalse(csvContent.contains("(18:30)"))
        assertTrue(csvContent.contains("\"'=SUM(A1:A2)\""))
    }

    @Test
    fun `app update checker compares build suffix, restricts GitHub hosts, and verifies sha256`() {
        assertTrue(AppUpdateChecker.isRemoteVersionNewer("v1.1.2-b5", "1.1.2", localVersionCode = 4))
        assertFalse(AppUpdateChecker.isRemoteVersionNewer("v1.1.2-b4", "1.1.2", localVersionCode = 4))
        assertFalse(AppUpdateChecker.isRemoteVersionNewer("v1.1.2-b3", "1.1.2", localVersionCode = 4))
        assertTrue(AppUpdateChecker.isRemoteVersionNewer("v1.1.2-b5", "1.1.2-b4"))
        assertFalse(AppUpdateChecker.isRemoteVersionNewer("v1.1.2-b4", "1.1.2-b4"))

        assertNotNull(
            AppUpdateChecker.sanitizeTrustedGitHubHttpsUrl(
                "https://github.com/robsonsilvadosanjos/Ciclo-da-gua/releases/download/v1.1.2-b5/ciclo-da-agua-debug.apk",
            ),
        )
        assertNotNull(
            AppUpdateChecker.sanitizeTrustedGitHubHttpsUrl(
                "https://objects.githubusercontent.com/github-production-release-asset/12345",
            ),
        )
        assertNull(
            AppUpdateChecker.sanitizeTrustedGitHubHttpsUrl(
                "http://github.com/robsonsilvadosanjos/Ciclo-da-gua/releases",
            ),
        )
        assertNull(
            AppUpdateChecker.sanitizeTrustedGitHubHttpsUrl(
                "https://evil.example.com/fake.apk",
            ),
        )

        val context = ApplicationProvider.getApplicationContext<Context>()
        val updatesDir = java.io.File(context.cacheDir, "updates").apply { mkdirs() }
        val payloadFile = java.io.File(updatesDir, "sha-test.apk").apply {
            writeText("ciclo-da-agua-payload")
        }
        val expectedHex = java.security.MessageDigest.getInstance("SHA-256")
            .digest("ciclo-da-agua-payload".toByteArray())
            .joinToString("") { "%02x".format(it) }

        val jsonWithDigest = """
            {
              "tag_name": "v1.1.2-b5",
              "name": "Ciclo da Água (v1.1.2-b5)",
              "html_url": "https://github.com/robsonsilvadosanjos/Ciclo-da-gua/releases/tag/v1.1.2-b5",
              "assets": [
                {
                  "name": "ciclo-da-agua-debug.apk",
                  "size": ${payloadFile.length()},
                  "digest": "sha256:$expectedHex",
                  "browser_download_url": "https://github.com/robsonsilvadosanjos/Ciclo-da-gua/releases/download/v1.1.2-b5/ciclo-da-agua-debug.apk"
                }
              ]
            }
        """.trimIndent()

        val parsed = AppUpdateChecker.parseReleaseJson(jsonWithDigest, "1.1.2", currentVersionCode = 4)
        assertTrue(parsed is UpdateCheckState.UpdateAvailable)
        val available = parsed as UpdateCheckState.UpdateAvailable
        assertEquals(expectedHex, available.sha256Digest)
        assertTrue(AppUpdateChecker.verifyFileSha256(payloadFile, expectedHex))
        assertFalse(AppUpdateChecker.verifyFileSha256(payloadFile, "0".repeat(64)))

        assertFalse(AppUpdateChecker.isRemoteVersionNewer("v1.1.2-b10", "1.1.3", localVersionCode = 11))
        assertFalse(AppUpdateChecker.isRemoteVersionNewer("v1.1.3-b11", "1.1.3", localVersionCode = 11))
        assertTrue(AppUpdateChecker.isRemoteVersionNewer("v1.1.3-b12", "1.1.3", localVersionCode = 11))
        assertEquals(
            "Versão oficial Ciclo da Água (app.apk).",
            AppUpdateChecker.cleanReleaseNotes("Versão oficial **Ciclo da Água** (`app.apk`)."),
        )
    }

    @Test
    fun `custom hour, weekdays, and travel pause compute exact next trigger`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ReminderPreferences(context)
        prefs.resetDefaults()

        // Thursday Dec 24, 2026 at 10:00
        val thursdayMorning = millisAt(2026, Calendar.DECEMBER, 24, 10, 0)
        // Schedule only on Mondays and Fridays at 08:30
        val nextTrigger = ReminderScheduler.calculateNextTriggerMillis(
            hour = 8,
            minute = 30,
            nowMillis = thursdayMorning,
            daysOfWeek = setOf(Calendar.MONDAY, Calendar.FRIDAY),
        )
        val expectedFriday = millisAt(2026, Calendar.DECEMBER, 25, 8, 30)
        assertEquals(expectedFriday, nextTrigger)

        // Pause until Dec 27 00:00 skips Friday Dec 25 and lands on Monday Dec 28
        val pauseUntil = millisAt(2026, Calendar.DECEMBER, 27, 0, 0)
        val afterPauseTrigger = ReminderScheduler.calculateNextTriggerMillis(
            hour = 8,
            minute = 30,
            nowMillis = thursdayMorning,
            daysOfWeek = setOf(Calendar.MONDAY, Calendar.FRIDAY),
            notBeforeMillis = pauseUntil,
        )
        val expectedMonday = millisAt(2026, Calendar.DECEMBER, 28, 8, 30)
        assertEquals(expectedMonday, afterPauseTrigger)
    }

    @Test
    fun `daily completion updates streak and 7 day summary accurately`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ReminderPreferences(context)
        prefs.resetDefaults()
        prefs.clearCompletedHistory()

        val today = millisAt(2026, Calendar.DECEMBER, 24, 12, 0)
        val yesterday = millisAt(2026, Calendar.DECEMBER, 23, 12, 0)
        val state = prefs.load()

        assertEquals(0, prefs.calculateCurrentStreak(state, today))

        // Mark both morning and evening completed yesterday and today -> streak = 2
        prefs.setSlotCompletedForDate(ReminderSlot.MORNING, true, yesterday)
        prefs.setSlotCompletedForDate(ReminderSlot.EVENING, true, yesterday)
        prefs.setSlotCompletedForDate(ReminderSlot.MORNING, true, today)
        prefs.setSlotCompletedForDate(ReminderSlot.EVENING, true, today)

        assertEquals(2, prefs.calculateCurrentStreak(state, today))

        val summary = prefs.buildLast7DaysSummary(state, today)
        assertEquals(7, summary.size)
        assertTrue(summary.last().isToday)
        assertTrue(summary.last().morningCompleted)
        assertTrue(summary.last().eveningCompleted)
    }

    @Test
    fun `andarai bahia realtime clock uses America Bahia UTC-3 regardless of device timezone`() {
        val bahiaTz = java.util.TimeZone.getTimeZone("America/Bahia")
        assertEquals("America/Bahia", bahiaTz.id)
        assertEquals(-3 * 60 * 60 * 1000, bahiaTz.rawOffset)
        assertFalse(bahiaTz.useDaylightTime())

        val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.DECEMBER, 25, 19, 37, 45)
            set(Calendar.MILLISECOND, 0)
        }
        val formatter = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.forLanguageTag("pt-BR")).apply {
            timeZone = bahiaTz
        }
        val formattedTime = formatter.format(utcCal.time)
        // 19:37:45 UTC == 16:37:45 em Andaraí - BA (UTC-03:00)
        assertEquals("16:37:45", formattedTime)

        val parts = com.example.ui.components.formatAndaraiClockParts(utcCal.timeInMillis)
        assertEquals("16:37", parts.hourMinute)
        assertEquals("45", parts.seconds)
        assertEquals("16:37:45", parts.fullTime)
        assertEquals("PM", parts.period)

        val morningUtc = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.DECEMBER, 25, 12, 15, 0)
            set(Calendar.MILLISECOND, 0)
        }
        // 12:15:00 UTC == 09:15:00 em Andaraí - BA (UTC-03:00)
        val morningParts = com.example.ui.components.formatAndaraiClockParts(morningUtc.timeInMillis)
        assertEquals("09:15", morningParts.hourMinute)
        assertEquals("AM", morningParts.period)

        val nextSecondMillis = utcCal.timeInMillis + 1_000L
        val nextParts = com.example.ui.components.formatAndaraiClockParts(nextSecondMillis)
        assertEquals("16:37", nextParts.hourMinute)
        assertEquals("46", nextParts.seconds)
        assertEquals("PM", nextParts.period)
    }

    @Test
    fun `evening 18h00 migrates once to 18h30 while preserving custom time`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rawPrefs = context.getSharedPreferences("ritmo_reminder_prefs", Context.MODE_PRIVATE)

        // Simula instalação antiga com 18:00 salvo antes da migração
        rawPrefs.edit()
            .putInt("evening_hour", 18)
            .putInt("evening_minute", 0)
            .putBoolean("migrated_evening_1830", false)
            .commit()

        val prefs = ReminderPreferences(context)
        val migratedState = prefs.load()
        assertEquals(18, migratedState.evening.hour)
        assertEquals(30, migratedState.evening.minute)
        assertEquals("18:30", migratedState.evening.formattedTime)
        assertTrue(rawPrefs.getBoolean("migrated_evening_1830", false))

        // Se o usuário escolher outro horário após a migração, ele deve ser preservado
        rawPrefs.edit()
            .putInt("evening_hour", 18)
            .putInt("evening_minute", 0)
            .commit()
        val userChosenState = prefs.load()
        assertEquals(18, userChosenState.evening.hour)
        assertEquals(0, userChosenState.evening.minute)

        // Se instalação antiga tinha horário personalizado (ex: 19:15), não sobrescreve
        rawPrefs.edit()
            .putInt("evening_hour", 19)
            .putInt("evening_minute", 15)
            .putBoolean("migrated_evening_1830", false)
            .commit()
        val customState = prefs.load()
        assertEquals(19, customState.evening.hour)
        assertEquals(15, customState.evening.minute)
    }

    @Test
    fun `history pdf exporter computes summary accurately and exposes shareable fileprovider uri`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sampleLogs = listOf(
            ReminderLogEntity(
                id = 1L,
                slotId = ReminderSlot.MORNING.id,
                title = "Hora de ligar a água!",
                message = "Ciclo da manhã",
                triggeredAtMillis = millisAt(2026, Calendar.DECEMBER, 26, 9, 0),
                source = ReminderSource.ALARM.code,
                completed = true,
            ),
            ReminderLogEntity(
                id = 2L,
                slotId = ReminderSlot.EVENING.id,
                title = "Hora de desligar a água!",
                message = "Ciclo da tarde",
                triggeredAtMillis = millisAt(2026, Calendar.DECEMBER, 26, 18, 30),
                source = ReminderSource.WORKER.code,
                completed = false,
            ),
            ReminderLogEntity(
                id = 3L,
                slotId = ReminderSlot.MORNING.id,
                title = "Teste manual",
                message = "Ignorado na taxa",
                triggeredAtMillis = millisAt(2026, Calendar.DECEMBER, 27, 10, 0),
                source = ReminderSource.TEST.code,
                completed = true,
            ),
        )

        val summary = com.example.data.HistoryPdfExporter.computeSummary(sampleLogs)
        assertEquals(2, summary.realTotal)
        assertEquals(1, summary.realCompleted)
        assertEquals(50, summary.completionRate)
        assertEquals(1, summary.testCount)
    }

    @Test
    fun `liquid glass adaptive contrast flips ink between dark and white by backdrop luminance`() {
        val lightScheme = androidx.compose.material3.lightColorScheme(
            background = androidx.compose.ui.graphics.Color(0xFFF6F8FB),
            surface = androidx.compose.ui.graphics.Color(0xFFFCFDFF),
        )
        val darkScheme = androidx.compose.material3.darkColorScheme(
            background = androidx.compose.ui.graphics.Color(0xFF0E1319),
            surface = androidx.compose.ui.graphics.Color(0xFF141B24),
        )

        // Bright light theme backdrop -> chooses deep dark ink for readability
        val lightGlass = com.example.ui.components.resolveAdaptiveGlassPalette(
            baseScheme = lightScheme,
            glassTint = lightScheme.surface,
            fillAlpha = 0.28f,
            underlyingLuminance = null,
        )
        assertFalse(lightGlass.useLightInk)

        // Dark theme backdrop -> chooses crisp white ink
        val darkGlass = com.example.ui.components.resolveAdaptiveGlassPalette(
            baseScheme = darkScheme,
            glassTint = darkScheme.surface,
            fillAlpha = 0.24f,
            underlyingLuminance = null,
        )
        assertTrue(darkGlass.useLightInk)

        // Glass pill sitting over dark artwork even in Light Mode -> flips to crisp white ink
        val heroOverlayInLightMode = com.example.ui.components.resolveAdaptiveGlassPalette(
            baseScheme = lightScheme,
            glassTint = androidx.compose.ui.graphics.Color.White,
            fillAlpha = 0.22f,
            underlyingLuminance = 0.08f,
        )
        assertTrue(heroOverlayInLightMode.useLightInk)
    }

    @Test
    fun `delivery key differentiates edited schedule time on same day and countdown rounds sub-minute`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ReminderPreferences(context)
        val day = millisAt(2026, Calendar.DECEMBER, 27, 8, 0)

        val key8am = prefs.buildDeliveryKey(ReminderSlot.MORNING, day, 8, 0)
        val key10am = prefs.buildDeliveryKey(ReminderSlot.MORNING, day, 10, 0)
        assertFalse(key8am == key10am)
        assertTrue(key8am.endsWith("-morning-08:00"))
        assertTrue(key10am.endsWith("-morning-10:00"))

        val target = millisAt(2026, Calendar.DECEMBER, 27, 9, 0)
        assertEquals("agora", com.example.ui.components.formatCountdown(target, target))
        assertEquals("agora", com.example.ui.components.formatCountdown(target, target + 1_000L))
        assertEquals("1min", com.example.ui.components.formatCountdown(target, target - 30_000L))
        assertEquals("1h 15min", com.example.ui.components.formatCountdown(target, target - 75L * 60_000L))
    }

    @Test
    fun `voice alert selector prefers offline soft female pt-BR voice and strips emojis`() {
        val candidates = listOf(
            VoiceAlertSpeaker.VoiceCandidate(
                name = "pt-br-x-ptd-local",
                language = "pt",
                country = "BR",
                quality = android.speech.tts.Voice.QUALITY_VERY_HIGH,
                isNetworkRequired = false,
            ),
            VoiceAlertSpeaker.VoiceCandidate(
                name = "pt-br-x-afs-network",
                language = "pt",
                country = "BR",
                quality = android.speech.tts.Voice.QUALITY_VERY_HIGH,
                isNetworkRequired = true,
            ),
            VoiceAlertSpeaker.VoiceCandidate(
                name = "pt-br-x-afs-local",
                language = "pt",
                country = "BR",
                quality = android.speech.tts.Voice.QUALITY_HIGH,
                isNetworkRequired = false,
            ),
            VoiceAlertSpeaker.VoiceCandidate(
                name = "en-us-x-sfg-female-local",
                language = "en",
                country = "US",
                quality = android.speech.tts.Voice.QUALITY_VERY_HIGH,
                isNetworkRequired = false,
                features = setOf("gender=female"),
            ),
        )

        assertEquals("pt-br-x-afs-local", VoiceAlertSpeaker.selectBestSoftFemaleVoiceName(candidates))
        assertNull(
            VoiceAlertSpeaker.selectBestSoftFemaleVoiceName(
                candidates.filter { it.language == "en" },
            ),
        )
        assertEquals(
            "Olá, está na hora de ligar a água!",
            VoiceAlertSpeaker.sanitizeForSpeech("💧  Olá,   está na hora de ligar a água! 🚰"),
        )

        val uninstalledPreferred = listOf(
            VoiceAlertSpeaker.VoiceCandidate(
                name = "pt-br-x-afs-local",
                language = "pt",
                country = "BR",
                quality = android.speech.tts.Voice.QUALITY_VERY_HIGH,
                isNetworkRequired = false,
                features = setOf("notInstalled"),
            ),
            VoiceAlertSpeaker.VoiceCandidate(
                name = "pt-br-x-ptc-local",
                language = "pt",
                country = "BR",
                quality = android.speech.tts.Voice.QUALITY_HIGH,
                isNetworkRequired = false,
            ),
        )
        assertEquals(
            "pt-br-x-ptc-local",
            VoiceAlertSpeaker.selectBestSoftFemaleVoiceName(uninstalledPreferred),
        )

        val fallbackOrder = VoiceAlertSpeaker.buildEngineAttemptOrder(
            defaultEngine = "com.samsung.SMT",
            installedEngines = listOf("com.samsung.SMT", "com.vendor.tts", "com.google.android.tts"),
        )
        assertEquals(listOf(null, "com.google.android.tts", "com.vendor.tts"), fallbackOrder)

        val preferredOrder = VoiceAlertSpeaker.buildEngineAttemptOrder(
            defaultEngine = "com.samsung.SMT",
            installedEngines = listOf("com.samsung.SMT", "com.vendor.tts", "com.google.android.tts"),
            preferredEngine = "com.google.android.tts",
        )
        assertEquals(listOf("com.google.android.tts", null, "com.vendor.tts"), preferredOrder)
    }

    @Test
    fun `voice alert preference defaults to enabled persists and resets cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ReminderPreferences(context)
        prefs.resetDefaults()
        assertTrue(prefs.load().voiceAlertEnabled)

        prefs.setVoiceAlertEnabled(false)
        assertFalse(prefs.load().voiceAlertEnabled)

        prefs.resetDefaults()
        assertTrue(prefs.load().voiceAlertEnabled)
    }
}
