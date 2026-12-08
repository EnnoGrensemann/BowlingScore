package de.ennogrensemann.bowlingscore.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import de.ennogrensemann.bowlingscore.data.local.MatchDayWithScores
import de.ennogrensemann.bowlingscore.data.local.entity.PlayerScoreEntity
import de.ennogrensemann.bowlingscore.domain.BowlingCalculator
import de.ennogrensemann.bowlingscore.domain.MatchCalculation
import de.ennogrensemann.bowlingscore.domain.PlayerRoundInput
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object SpielberichtExporter {

    private val dateFormatter = SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY)

    fun calculateForMatch(match: MatchDayWithScores): Triple<List<PlayerScoreEntity>, List<PlayerScoreEntity>, MatchCalculation> {
        val own = match.scores.filter { !it.isOpponent }.sortedBy { it.slotIndex }
        val opp = match.scores.filter { it.isOpponent }.sortedBy { it.slotIndex }

        val calc = BowlingCalculator.calculateMatch(
            ownPlayers = own.map { PlayerRoundInput(it.slotIndex, it.playerName, it.round1, it.round2, it.round3) },
            oppPlayers = opp.map { PlayerRoundInput(it.slotIndex, it.playerName, it.round1, it.round2, it.round3) },
            opponentAbsent = match.matchDay.opponentAbsent
        )
        return Triple(own, opp, calc)
    }

    fun formatWhatsAppSummary(match: MatchDayWithScores): String {
        val (own, _, calc) = calculateForMatch(match)
        val dateStr = dateFormatter.format(Date(match.matchDay.dateMillis))
        if (match.matchDay.isTraining) {
            val games = match.matchDay.trainingGameCount
            return buildString {
                appendLine("*Bowling Training* ($dateStr)")
                appendLine("${match.matchDay.opponentTeam} • Bahn ${match.matchDay.lane} • $games Spiele")
                appendLine()
                own.forEach { p ->
                    val roundsText = (1..games).joinToString(" / ") { r -> p.getRoundScore(r)?.toString() ?: "-" }
                    val sum = p.totalForGames(games)
                    appendLine("• ${p.playerName}: $roundsText = *$sum*")
                }
            }.trim()
        }
        return buildString {
            appendLine("*Spielbericht Bowling* ($dateStr)")
            if (match.matchDay.leagueClass.isNotBlank()) {
                appendLine("Spielklasse: ${match.matchDay.leagueClass}")
            }
            appendLine("${match.matchDay.ownTeamName} vs. ${match.matchDay.opponentTeam} (Bahn ${match.matchDay.lane})")
            if (match.matchDay.opponentAbsent) {
                appendLine("_Hinweis: Gegner nicht angetreten_")
            }
            appendLine()
            appendLine("*Ergebnis: ${calc.ownTotalPins} : ${calc.oppTotalPins} Pins*")
            appendLine("*Punkte: ${calc.ownTotalPoints} : ${calc.oppTotalPoints}*")
            appendLine()
            calc.rounds.forEach { r ->
                appendLine("Runde ${r.roundNumber}: ${r.ownPins} : ${r.oppPins} Pins (${r.ownPoints}:${r.oppPoints} Pkt)")
            }
            appendLine()
            appendLine("*Einzelergebnisse (${match.matchDay.ownTeamName}):*")
            own.filter { it.round1 != null || it.round2 != null || it.round3 != null }.forEach { p ->
                val sum = (p.round1 ?: 0) + (p.round2 ?: 0) + (p.round3 ?: 0)
                appendLine("• ${p.playerName}: ${p.round1 ?: "-"} / ${p.round2 ?: "-"} / ${p.round3 ?: "-"} = *$sum*")
            }
        }.trim()
    }

    fun shareText(context: Context, match: MatchDayWithScores) {
        val text = formatWhatsAppSummary(match)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Spielbericht teilen"))
    }

    fun sharePdf(context: Context, match: MatchDayWithScores) {
        val pdfFile = generatePdf(context, match)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "PDF-Spielbericht teilen"))
    }

    private val fileTimestampFormatter = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.GERMANY)

    fun shareCsv(context: Context, csvContent: String) {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val ts = fileTimestampFormatter.format(Date())
        val file = File(reportsDir, "BowlingScore_Export_$ts.csv")
        file.writeText(csvContent, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "CSV für Google Sheets teilen"))
    }

    private fun generatePdf(context: Context, match: MatchDayWithScores): File {
        val (own, opp, calc) = calculateForMatch(match)
        val document = PdfDocument()
        // A4 in 72 dpi: 595 x 842
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.BLACK
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subtitlePaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val headerPaint = Paint().apply {
            color = Color.BLACK
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint().apply {
            color = Color.BLACK
            textSize = 10.5f
        }
        val droppedPaint = Paint().apply {
            color = Color.GRAY
            textSize = 10.5f
            flags = Paint.STRIKE_THRU_TEXT_FLAG
        }
        val linePaint = Paint().apply {
            color = Color.BLACK
            strokeWidth = 1f
            style = Paint.Style.STROKE
        }

        var y = 44f
        canvas.drawText("BETRIEBSSPORTVERBAND NORDEN e. V.", 297.5f, y, subtitlePaint)
        y += 24f
        canvas.drawText("Spielbericht-Bowling", 297.5f, y, titlePaint)
        y += 28f

        val dateStr = dateFormatter.format(Date(match.matchDay.dateMillis))
        canvas.drawText("Spielklasse: ${match.matchDay.leagueClass.ifBlank { "-" }}", 45f, y, bodyPaint)
        canvas.drawText("Datum: $dateStr", 400f, y, bodyPaint)
        y += 24f

        fun drawTeamSection(
            teamTitle: String,
            teamName: String,
            players: List<PlayerScoreEntity>,
            isOpponent: Boolean
        ) {
            canvas.drawText("$teamTitle: $teamName", 45f, y, headerPaint)
            canvas.drawText("Bahn: ${match.matchDay.lane}", 260f, y, bodyPaint)
            val totalPins = if (isOpponent) calc.oppTotalPins else calc.ownTotalPins
            val totalPts = if (isOpponent) calc.oppTotalPoints else calc.ownTotalPoints
            canvas.drawText("Pins: $totalPins", 400f, y, headerPaint)
            canvas.drawText("Punkte: $totalPts", 480f, y, headerPaint)
            y += 14f

            val left = 45f
            val colName = 240f
            val col1 = 305f
            val col2 = 370f
            val col3 = 435f
            val right = 545f
            val rowH = 20f

            // Header row
            canvas.drawText("Spieler: Vor- und Nachname", left + 4, y + 14, headerPaint)
            canvas.drawText("1. Spiel", colName + 6, y + 14, headerPaint)
            canvas.drawText("2. Spiel", col1 + 6, y + 14, headerPaint)
            canvas.drawText("3. Spiel", col2 + 6, y + 14, headerPaint)
            canvas.drawText("Gesamt", col3 + 6, y + 14, headerPaint)
            y += rowH

            val tableTop = y
            players.forEachIndexed { idx, p ->
                val rowY = y + idx * rowH
                canvas.drawRect(left, rowY, right, rowY + rowH, linePaint)
                listOf(colName, col1, col2, col3).forEach { x ->
                    canvas.drawLine(x, rowY, x, rowY + rowH, linePaint)
                }
                val label = if (p.isSecondTeamSub) "${idx + 1}. ${p.playerName} (2. M.)" else "${idx + 1}. ${p.playerName}"
                canvas.drawText(label.take(30), left + 4, rowY + 14, bodyPaint)

                val r1Dropped = (if (isOpponent) calc.rounds[0].oppDroppedSlot else calc.rounds[0].ownDroppedSlot) == p.slotIndex
                val r2Dropped = (if (isOpponent) calc.rounds[1].oppDroppedSlot else calc.rounds[1].ownDroppedSlot) == p.slotIndex
                val r3Dropped = (if (isOpponent) calc.rounds[2].oppDroppedSlot else calc.rounds[2].ownDroppedSlot) == p.slotIndex

                canvas.drawText(p.round1?.toString() ?: "", colName + 14, rowY + 14, if (r1Dropped) droppedPaint else bodyPaint)
                canvas.drawText(p.round2?.toString() ?: "", col1 + 14, rowY + 14, if (r2Dropped) droppedPaint else bodyPaint)
                canvas.drawText(p.round3?.toString() ?: "", col2 + 14, rowY + 14, if (r3Dropped) droppedPaint else bodyPaint)
                val pSum = (p.round1 ?: 0) + (p.round2 ?: 0) + (p.round3 ?: 0)
                canvas.drawText(if (pSum > 0) pSum.toString() else "", col3 + 14, rowY + 14, headerPaint)
            }
            y = tableTop + players.size * rowH

            // Pins summary row
            canvas.drawRect(left, y, right, y + rowH, linePaint)
            listOf(colName, col1, col2, col3).forEach { x -> canvas.drawLine(x, y, x, y + rowH, linePaint) }
            canvas.drawText("Pins (gewertet):", left + 4, y + 14, headerPaint)
            calc.rounds.forEachIndexed { i, r ->
                val x = when (i) { 0 -> colName; 1 -> col1; else -> col2 }
                val pins = if (isOpponent) r.oppPins else r.ownPins
                canvas.drawText(pins.toString(), x + 14, y + 14, headerPaint)
            }
            canvas.drawText(totalPins.toString(), col3 + 14, y + 14, headerPaint)
            y += rowH

            // Points summary row
            canvas.drawRect(left, y, right, y + rowH, linePaint)
            listOf(colName, col1, col2, col3).forEach { x -> canvas.drawLine(x, y, x, y + rowH, linePaint) }
            canvas.drawText("Punkte:", left + 4, y + 14, headerPaint)
            calc.rounds.forEachIndexed { i, r ->
                val x = when (i) { 0 -> colName; 1 -> col1; else -> col2 }
                val pts = if (isOpponent) r.oppPoints else r.ownPoints
                canvas.drawText(pts.toString(), x + 14, y + 14, headerPaint)
            }
            canvas.drawText(totalPts.toString(), col3 + 14, y + 14, headerPaint)
            y += rowH + 28f
        }

        drawTeamSection("Mannschaft 1", match.matchDay.ownTeamName, own, isOpponent = false)
        drawTeamSection("Mannschaft 2", match.matchDay.opponentTeam, opp, isOpponent = true)

        canvas.drawText("Hinweis: Durchgestrichene Werte = automatisches Streichergebnis.", 45f, y, bodyPaint)

        document.finishPage(page)

        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safeOpponent = match.matchDay.opponentTeam.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(reportsDir, "Spielbericht_${safeOpponent}_${dateStr}.pdf")
        FileOutputStream(file).use { out -> document.writeTo(out) }
        document.close()
        return file
    }
}
