package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.ExpenseEntity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfExporter {

    fun generatePdfReport(context: Context, expenses: List<ExpenseEntity>, currencySymbol: String, monthTitle: String): File? {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 size: 595 x 842
        val page = pdfDocument.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val titlePaint = Paint().apply {
            color = android.graphics.Color.BLACK
            textSize = 20f
            isFakeBoldText = true
            isAntiAlias = true
        }

        val subtitlePaint = Paint().apply {
            color = android.graphics.Color.DKGRAY
            textSize = 12f
            isAntiAlias = true
        }

        val headerPaint = Paint().apply {
            color = android.graphics.Color.BLACK
            textSize = 10f
            isFakeBoldText = true
            isAntiAlias = true
        }

        val rowPaint = Paint().apply {
            color = android.graphics.Color.DKGRAY
            textSize = 10f
            isAntiAlias = true
        }

        val linePaint = Paint().apply {
            color = android.graphics.Color.LTGRAY
            strokeWidth = 1f
            isAntiAlias = true
        }

        var y = 50f
        val startX = 40f
        val rightX = 555f

        // Title
        canvas.drawText("DhanaSetu Financial Report", startX, y, titlePaint)
        y += 20f
        canvas.drawText("Period: $monthTitle", startX, y, subtitlePaint)
        y += 30f

        // Table Header
        canvas.drawLine(startX, y, rightX, y, linePaint)
        y += 18f
        canvas.drawText("Date", startX, y, headerPaint)
        canvas.drawText("Title", startX + 80f, y, headerPaint)
        canvas.drawText("Category", startX + 260f, y, headerPaint)
        canvas.drawText("Method", startX + 380f, y, headerPaint)
        canvas.drawText("Amount", rightX - 60f, y, headerPaint)
        y += 8f
        canvas.drawLine(startX, y, rightX, y, linePaint)
        y += 20f

        val dateFormat = SimpleDateFormat("MMM d, yyyy", Locale.US)

        for (item in expenses) {
            if (y > 780f) {
                break
            }
            val dateStr = dateFormat.format(Date(item.timestamp))
            val amountStr = "${if (item.isIncome) "+" else "-"}$currencySymbol${String.format(Locale.US, "%.2f", item.amount)}"

            canvas.drawText(dateStr, startX, y, rowPaint)
            canvas.drawText(item.title.take(28), startX + 80f, y, rowPaint)
            canvas.drawText(item.categoryName.take(18), startX + 260f, y, rowPaint)
            canvas.drawText(item.paymentMethod.take(10), startX + 380f, y, rowPaint)
            canvas.drawText(amountStr, rightX - 60f, y, rowPaint)

            y += 22f
            canvas.drawLine(startX, y - 5f, rightX, y - 5f, linePaint)
        }

        pdfDocument.finishPage(page)

        val exportDir = File(context.cacheDir, "exports")
        if (!exportDir.exists()) {
            exportDir.mkdirs()
        }
        val file = File(exportDir, "DhanaSetu_Report.pdf")
        try {
            FileOutputStream(file).use { fos ->
                pdfDocument.writeTo(fos)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            pdfDocument.close()
            return null
        }

        pdfDocument.close()
        return file
    }

    fun sharePdfFile(context: Context, file: File, title: String) {
        val authority = "${context.packageName}.fileprovider"
        val uri = try {
            FileProvider.getUriForFile(context, authority, file)
        } catch (_: Exception) {
            Uri.fromFile(file)
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, "Here is my financial report PDF from DhanaSetu.")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Financial Report PDF")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }
}
