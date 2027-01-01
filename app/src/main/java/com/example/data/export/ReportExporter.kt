package com.example.data.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.model.EnergyChartPoint
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportExporter {

    const val CO2_KG_PER_KWH = 0.42f // Average grid emission factor (kg CO₂ per kWh)
    const val KG_CO2_PER_TREE_YEAR = 21.7f

    fun calculateCo2SavedKg(generatedKwh: Float): Float = (generatedKwh * CO2_KG_PER_KWH).coerceAtLeast(0f)

    fun calculateEquivalentTrees(co2Kg: Float): Float = (co2Kg / KG_CO2_PER_TREE_YEAR).coerceAtLeast(0f)

    fun exportAndShareCsv(
        context: Context,
        periodLabel: String,
        points: List<EnergyChartPoint>,
        tariffPerKwh: Float,
        currency: String
    ): Boolean {
        return runCatching {
            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val file = File(dir, "MY_HOME_${periodLabel}_$stamp.csv")

            val sb = StringBuilder()
            sb.appendLine("Periodo,Generado_kWh,Consumido_kWh,Ahorro_$currency,CO2_Evitado_kg")
            points.forEach { p ->
                val savings = p.generated * tariffPerKwh
                val co2 = calculateCo2SavedKg(p.generated)
                sb.appendLine(
                    "${p.label},${formatNum(p.generated)},${formatNum(p.consumed)},${formatNum(savings)},${formatNum(co2)}"
                )
            }
            val totalGen = points.sumOf { it.generated.toDouble() }.toFloat()
            val totalCons = points.sumOf { it.consumed.toDouble() }.toFloat()
            sb.appendLine(
                "TOTAL,${formatNum(totalGen)},${formatNum(totalCons)},${formatNum(totalGen * tariffPerKwh)},${formatNum(calculateCo2SavedKg(totalGen))}"
            )
            file.writeText(sb.toString())

            shareFile(context, file, "text/csv", "Compartir reporte CSV • MY HOME")
            true
        }.getOrDefault(false)
    }

    fun exportAndSharePdf(
        context: Context,
        periodLabel: String,
        dtuModel: String,
        points: List<EnergyChartPoint>,
        tariffPerKwh: Float,
        currency: String,
        isDemoData: Boolean
    ): Boolean {
        return runCatching {
            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val file = File(dir, "MY_HOME_Reporte_${periodLabel}_$stamp.pdf")

            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            // Midnight navy header banner
            val headerPaint = Paint().apply { color = Color.parseColor("#0B1220") }
            canvas.drawRect(0f, 0f, 595f, 128f, headerPaint)

            val accentPaint = Paint().apply { color = Color.parseColor("#22D3EE") }
            canvas.drawRect(0f, 124f, 595f, 128f, accentPaint)

            val titlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 26f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val subPaint = Paint().apply {
                color = Color.parseColor("#67E8F9")
                textSize = 13f
                isAntiAlias = true
            }
            canvas.drawText("MY HOME — Reporte de Energía", 36f, 56f, titlePaint)
            canvas.drawText(
                "Equipo: $dtuModel  •  Período: $periodLabel  •  ${SimpleDateFormat("d MMM yyyy HH:mm", Locale("es")).format(Date())}",
                36f,
                84f,
                subPaint
            )
            if (isDemoData) {
                canvas.drawText("Aviso: reporte generado con datos ilustrativos (Modo Demo).", 36f, 108f, subPaint)
            }

            val totalGen = points.sumOf { it.generated.toDouble() }.toFloat()
            val totalCons = points.sumOf { it.consumed.toDouble() }.toFloat()
            val savings = totalGen * tariffPerKwh
            val co2 = calculateCo2SavedKg(totalGen)
            val trees = calculateEquivalentTrees(co2)

            val labelPaint = Paint().apply {
                color = Color.parseColor("#334B42")
                textSize = 12f
                isAntiAlias = true
            }
            val valuePaint = Paint().apply {
                color = Color.parseColor("#06261B")
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val cardPaint = Paint().apply { color = Color.parseColor("#EFF8F3") }

            val summaryItems = listOf(
                Triple("Generación total", "${formatNum(totalGen)} kWh", 36f),
                Triple("Consumo total", "${formatNum(totalCons)} kWh", 214f),
                Triple("Ahorro estimado", "$currency ${formatNum(savings)}", 392f)
            )
            summaryItems.forEach { (lbl, valStr, x) ->
                canvas.drawRoundRect(x, 152f, x + 166f, 224f, 12f, 12f, cardPaint)
                canvas.drawText(lbl, x + 14f, 178f, labelPaint)
                canvas.drawText(valStr, x + 14f, 206f, valuePaint)
            }

            // Environmental impact card
            canvas.drawRoundRect(36f, 240f, 558f, 298f, 12f, 12f, cardPaint)
            canvas.drawText(
                "Impacto ambiental: ${formatNum(co2)} kg de CO₂ evitados (equivalente a ~${formatNum(trees)} árboles/año).",
                52f,
                274f,
                Paint().apply {
                    color = Color.parseColor("#0A6E3E")
                    textSize = 13f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    isAntiAlias = true
                }
            )

            // Data table
            var y = 340f
            val tableHeaderBg = Paint().apply { color = Color.parseColor("#0B3A29") }
            canvas.drawRect(36f, y - 22f, 558f, y + 8f, tableHeaderBg)
            val thPaint = Paint().apply {
                color = Color.WHITE
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            canvas.drawText("Período", 48f, y - 3f, thPaint)
            canvas.drawText("Generado (kWh)", 168f, y - 3f, thPaint)
            canvas.drawText("Consumido (kWh)", 300f, y - 3f, thPaint)
            canvas.drawText("CO₂ (kg)", 456f, y - 3f, thPaint)

            y += 28f
            val rowPaint = Paint().apply {
                color = Color.parseColor("#1B2D26")
                textSize = 12f
                isAntiAlias = true
            }
            points.take(18).forEachIndexed { idx, p ->
                if (idx % 2 == 1) {
                    canvas.drawRect(36f, y - 16f, 558f, y + 8f, Paint().apply { color = Color.parseColor("#F4FAF7") })
                }
                canvas.drawText(p.label, 48f, y, rowPaint)
                canvas.drawText(formatNum(p.generated), 168f, y, rowPaint)
                canvas.drawText(formatNum(p.consumed), 300f, y, rowPaint)
                canvas.drawText(formatNum(calculateCo2SavedKg(p.generated)), 456f, y, rowPaint)
                y += 24f
            }

            // Footer
            canvas.drawText(
                "Generado con MY HOME • Control inteligente de energía solar",
                36f,
                806f,
                labelPaint
            )

            doc.finishPage(page)
            FileOutputStream(file).use { doc.writeTo(it) }
            doc.close()

            shareFile(context, file, "application/pdf", "Compartir reporte PDF • MY HOME")
            true
        }.getOrDefault(false)
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun formatNum(value: Float): String = String.format(Locale.US, "%.2f", value)
}
