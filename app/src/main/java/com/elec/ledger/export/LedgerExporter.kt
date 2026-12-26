package com.elec.ledger.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.elec.ledger.model.ClientJob
import java.util.Locale

object LedgerExporter {

    private fun fmt(v: Double): String = String.format(Locale.US, "%,.0f", v)

    fun exportCsv(context: Context, job: ClientJob): Uri? {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine("التاريخ,البيان / التفاصيل,له (تكلفة العمل),عليه (المسحوب),الرصيد")

        var running = 0.0
        var totalCost = 0.0
        var totalWithdrawn = 0.0

        job.entries.forEach { e ->
            totalCost += e.workCost
            totalWithdrawn += e.withdrawn
            running += (e.workCost - e.withdrawn)
            val safeDesc = "\"${e.description.replace("\"", "\"\"")}\""
            sb.appendLine("${e.dateText},$safeDesc,${e.workCost},${e.withdrawn},$running")
        }
        sb.appendLine("الإجمالي,,$totalCost,$totalWithdrawn,${totalCost - totalWithdrawn}")

        val safeName = job.clientName.trim().replace(" ", "_")
        val fileName = "كشف_${safeName}_${System.currentTimeMillis()}.csv"
        return saveToDownloads(context, fileName, "text/csv", sb.toString().toByteArray(Charsets.UTF_8))
    }

    fun buildStatementHtml(job: ClientJob): String {
        var running = 0.0
        var totalCost = 0.0
        var totalWithdrawn = 0.0

        val rowsHtml = buildString {
            job.entries.forEach { e ->
                totalCost += e.workCost
                totalWithdrawn += e.withdrawn
                running += (e.workCost - e.withdrawn)
                val balanceColor = if (running < 0) "#C62828" else "#1B5E20"
                append(
                    """
                    <tr>
                        <td class="date">${escapeHtml(e.dateText)}</td>
                        <td class="num" style="color:$balanceColor">${fmt(running)}</td>
                        <td class="num red">${if (e.withdrawn > 0) fmt(e.withdrawn) else ""}</td>
                        <td class="num green">${if (e.workCost > 0) fmt(e.workCost) else ""}</td>
                        <td class="desc">${escapeHtml(e.description)}</td>
                    </tr>
                    """.trimIndent()
                )
            }
        }

        val diff = totalCost - totalWithdrawn

        return """
        <!DOCTYPE html>
        <html lang="ar" dir="rtl">
        <head>
            <meta charset="UTF-8">
            <style>
                body { font-family: sans-serif; background: #eef2f5; margin: 0; padding: 16px; color: #1f2937; }
                .sheet { background: #fff; border: 1px solid #cfd8dc; padding: 18px; max-width: 780px; margin: auto; }
                .meta { display: flex; justify-content: space-between; margin-bottom: 14px; font-size: 13px; }
                .meta div { line-height: 1.7; }
                .banner { background: #c62828; color: #fff; text-align: center; padding: 9px; font-weight: bold; font-size: 16px; margin-bottom: 10px; }
                table { width: 100%; border-collapse: collapse; font-size: 12px; }
                th, td { border: 1px solid #b0bec5; padding: 7px 6px; vertical-align: middle; }
                th { background: #eceff1; font-weight: bold; text-align: center; }
                .desc { text-align: right; }
                .num { text-align: center; white-space: nowrap; font-weight: 600; }
                .date { text-align: center; white-space: nowrap; font-size: 11px; color: #455a64; }
                .red { color: #c62828; }
                .green { color: #1b5e20; }
                .totals td { background: #f8fafc; font-weight: bold; font-size: 13px; }
                .final td { background: #fff8e1; font-weight: bold; font-size: 14px; text-align: center; }
                .footer { display: flex; justify-content: space-between; margin-top: 12px; font-size: 11px; color: #607d8b; }
            </style>
        </head>
        <body>
            <div class="sheet">
                <div class="meta">
                    <div>
                        <div><b>الاسم:</b> ${escapeHtml(job.clientName)}</div>
                        <div><b>نوع العمل:</b> ${escapeHtml(job.jobType)}</div>
                        <div><b>الهاتف:</b> ${escapeHtml(job.phone.ifBlank { "-" })}</div>
                        <div><b>العنوان:</b> ${escapeHtml(job.address.ifBlank { "-" })}</div>
                    </div>
                    <div style="text-align:left">
                        <div><b>سجلات وحسابات كهربائية</b></div>
                        <div>العملة: ${escapeHtml(job.currency)}</div>
                    </div>
                </div>
                <div class="banner">كشف حساب ${escapeHtml(job.clientName)} - ${escapeHtml(job.jobType)}</div>
                <table>
                    <thead>
                        <tr>
                            <th>التاريخ</th>
                            <th>الرصيد</th>
                            <th>عليه (مسحوب)</th>
                            <th>له (تكلفة)</th>
                            <th>البيان / التفاصيل</th>
                        </tr>
                    </thead>
                    <tbody>
                        $rowsHtml
                        <tr class="totals">
                            <td colspan="2">إجمالي العمليات</td>
                            <td class="num red">${fmt(totalWithdrawn)}</td>
                            <td class="num green">${fmt(totalCost)}</td>
                            <td class="desc">مجموع تكلفة العمل والمبالغ المسحوبة</td>
                        </tr>
                        <tr class="final">
                            <td colspan="2">${fmt(diff)} ${escapeHtml(job.currency)}</td>
                            <td colspan="3">إجمالي الفرق النهائي (التكلفة - المسحوب)</td>
                        </tr>
                    </tbody>
                </table>
                <div class="footer">
                    <span>Page 1/1</span>
                    <span>${escapeHtml(job.entries.lastOrNull()?.dateText ?: "")}</span>
                </div>
            </div>
        </body>
        </html>
        """.trimIndent()
    }

    fun shareCsvText(context: Context, job: ClientJob) {
        val sb = StringBuilder()
        sb.appendLine("كشف حساب: ${job.clientName} (${job.jobType})")
        var totalCost = 0.0
        var totalWithdrawn = 0.0
        job.entries.forEach { e ->
            totalCost += e.workCost
            totalWithdrawn += e.withdrawn
            sb.appendLine("${e.dateText} | ${e.description} | تكلفة: ${fmt(e.workCost)} | مسحوب: ${fmt(e.withdrawn)}")
        }
        sb.appendLine("إجمالي التكلفة: ${fmt(totalCost)} ${job.currency}")
        sb.appendLine("إجمالي المسحوب: ${fmt(totalWithdrawn)} ${job.currency}")
        sb.appendLine("الفرق النهائي: ${fmt(totalCost - totalWithdrawn)} ${job.currency}")

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "كشف حساب ${job.clientName}")
            putExtra(Intent.EXTRA_TEXT, sb.toString())
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة الكشف").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun escapeHtml(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

    private fun saveToDownloads(context: Context, fileName: String, mimeType: String, bytes: ByteArray): Uri? {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Downloads.RELATIVE_PATH, "Download/ElecLedger")
            }
        }
        val resolver = context.contentResolver
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Downloads.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Files.getContentUri("external")
        }
        val uri = resolver.insert(collection, values) ?: return null
        resolver.openOutputStream(uri)?.use { it.write(bytes) }
        return uri
    }
}
