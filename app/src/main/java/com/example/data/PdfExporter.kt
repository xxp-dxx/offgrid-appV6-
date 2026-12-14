package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfExporter {
    private const val TAG = "PdfExporter"

    /**
     * Exports entries into a styled PDF document and launches the Android share sheet.
     */
    fun exportEntriesToPdf(
        context: Context,
        diaryTitle: String,
        entries: List<DiaryEntry>
    ): File? {
        if (entries.isEmpty()) {
            Toast.makeText(context, "No entries to export.", Toast.LENGTH_SHORT).show()
            return null
        }

        try {
            val pdfDoc = PdfDocument()
            val pageWidth = 595 // A4 standard width (pt)
            val pageHeight = 842 // A4 standard height (pt)
            val margin = 54
            val contentWidth = pageWidth - (margin * 2)

            val sortedEntries = entries.sortedByDescending { it.date }

            var pageNumber = 1
            var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            var page = pdfDoc.startPage(pageInfo)
            var canvas = page.canvas

            val titlePaint = TextPaint().apply {
                color = Color.rgb(20, 24, 33)
                textSize = 22f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                isAntiAlias = true
            }

            val subtitlePaint = TextPaint().apply {
                color = Color.rgb(120, 125, 135)
                textSize = 11f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                isAntiAlias = true
            }

            val entryTitlePaint = TextPaint().apply {
                color = Color.rgb(30, 40, 55)
                textSize = 15f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                isAntiAlias = true
            }

            val entryDatePaint = TextPaint().apply {
                color = Color.rgb(180, 95, 45) // Offgrid terracotta
                textSize = 10f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
                isAntiAlias = true
            }

            val bodyPaint = TextPaint().apply {
                color = Color.rgb(45, 50, 60)
                textSize = 11f
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                isAntiAlias = true
            }

            val linePaint = Paint().apply {
                color = Color.rgb(225, 230, 238)
                strokeWidth = 1f
            }

            var yOffset = margin.toFloat()

            // Header Cover on first page
            canvas.drawText(diaryTitle, margin.toFloat(), yOffset + 24f, titlePaint)
            yOffset += 40f
            val dateStr = SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(Date())
            canvas.drawText("OFFGRID ARCHIVE • EXPORTED ON $dateStr • ${entries.size} ENTRIES", margin.toFloat(), yOffset, subtitlePaint)
            yOffset += 18f
            canvas.drawLine(margin.toFloat(), yOffset, (pageWidth - margin).toFloat(), yOffset, linePaint)
            yOffset += 28f

            for (entry in sortedEntries) {
                // Approximate needed height for entry
                val bodyLayout = createStaticLayout(entry.content, bodyPaint, contentWidth)
                val estimatedHeight = 50f + bodyLayout.height + 25f

                if (yOffset + estimatedHeight > (pageHeight - margin)) {
                    // Finish current page and start a new page
                    pdfDoc.finishPage(page)
                    pageNumber++
                    pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                    page = pdfDoc.startPage(pageInfo)
                    canvas = page.canvas
                    yOffset = margin.toFloat()

                    // Header on continuation pages
                    canvas.drawText("$diaryTitle — Page $pageNumber", margin.toFloat(), yOffset, subtitlePaint)
                    yOffset += 16f
                    canvas.drawLine(margin.toFloat(), yOffset, (pageWidth - margin).toFloat(), yOffset, linePaint)
                    yOffset += 24f
                }

                // Draw Entry Date
                canvas.drawText(entry.date.uppercase(), margin.toFloat(), yOffset, entryDatePaint)
                yOffset += 16f

                // Draw Entry Title
                val title = entry.title.ifBlank { "Untitled Entry" }
                canvas.drawText(title, margin.toFloat(), yOffset, entryTitlePaint)
                yOffset += 18f

                // Draw Entry Body Text
                canvas.save()
                canvas.translate(margin.toFloat(), yOffset)
                bodyLayout.draw(canvas)
                canvas.restore()

                yOffset += bodyLayout.height + 22f

                // Separator
                canvas.drawLine(margin.toFloat(), yOffset, (pageWidth - margin).toFloat(), yOffset, linePaint)
                yOffset += 24f
            }

            pdfDoc.finishPage(page)

            // Save PDF to cache directory
            val exportDir = File(context.cacheDir, "exports")
            if (!exportDir.exists()) exportDir.mkdirs()

            val sanitizedTitle = diaryTitle.replace("\\s+".toRegex(), "_").replace("[^a-zA-Z0-9_]".toRegex(), "")
            val timeStamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
            val file = File(exportDir, "Offgrid_${sanitizedTitle}_$timeStamp.pdf")

            val outputStream = FileOutputStream(file)
            pdfDoc.writeTo(outputStream)
            outputStream.flush()
            outputStream.close()
            pdfDoc.close()

            return file
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate PDF", e)
            Toast.makeText(context, "Export error: ${e.message}", Toast.LENGTH_LONG).show()
            return null
        }
    }

    /**
     * Share a generated file using FileProvider.
     */
    fun sharePdfFile(context: Context, file: File, title: String) {
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, "Exported journal from Offgrid.")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            context.startActivity(Intent.createChooser(shareIntent, "Share Journal PDF"))
        } catch (e: Exception) {
            Log.e(TAG, "Share PDF intent failed", e)
            Toast.makeText(context, "Could not share PDF: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    @Suppress("DEPRECATION")
    private fun createStaticLayout(text: CharSequence, paint: TextPaint, width: Int): StaticLayout {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(3f, 1.15f)
                .setIncludePad(false)
                .build()
        } else {
            StaticLayout(
                text,
                paint,
                width,
                Layout.Alignment.ALIGN_NORMAL,
                1.15f,
                3f,
                false
            )
        }
    }
}
