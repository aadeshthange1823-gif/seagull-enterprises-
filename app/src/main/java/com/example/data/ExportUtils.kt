package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

object ExportUtils {
    private const val PAGE_WIDTH = 595 // A4 pt
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f

    private fun createNavyGoldHeader(canvas: android.graphics.Canvas, subtitle: String): Float {
        val navyPaint = Paint().apply { color = Color.rgb(11, 37, 64) }
        val goldPaint = Paint().apply { color = Color.rgb(212, 175, 55) }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 96f, navyPaint)
        canvas.drawRect(0f, 96f, PAGE_WIDTH.toFloat(), 100f, goldPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(243, 227, 166)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val docPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        canvas.drawText("SEAGULL ENTERPRISES PRIVATE FINANCE", MARGIN, 34f, titlePaint)
        canvas.drawText("SANTOSH . S. HARCHANDE  |  Contact: 9867365562", MARGIN, 54f, subPaint)
        canvas.drawText(subtitle, MARGIN, 78f, docPaint)
        return 126f
    }

    private fun wrapTextLines(text: String, paint: Paint, maxWidth: Float): List<String> {
        val result = mutableListOf<String>()
        text.split("\n").forEach { paragraph ->
            if (paragraph.isBlank()) {
                result.add("")
                return@forEach
            }
            val words = paragraph.split(" ")
            val line = StringBuilder()
            for (word in words) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    line.clear()
                    line.append(candidate)
                } else {
                    if (line.isNotEmpty()) result.add(line.toString())
                    line.clear()
                    line.append(word)
                }
            }
            if (line.isNotEmpty()) result.add(line.toString())
        }
        return result
    }

    fun generateTextPdf(
        context: Context,
        fileName: String,
        documentTitle: String,
        bodyContent: String
    ): Result<File> {
        return try {
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val pdfFile = File(exportsDir, fileName.ifBlank { "document.pdf" })
            val pdf = PdfDocument()

            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(18, 32, 48)
                textSize = 10.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(110, 128, 150)
                textSize = 8.5f
            }

            val lines = wrapTextLines(bodyContent, bodyPaint, PAGE_WIDTH - MARGIN * 2)
            var pageNum = 1
            var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
            var page = pdf.startPage(pageInfo)
            var y = createNavyGoldHeader(page.canvas, documentTitle)

            for (line in lines) {
                if (y > PAGE_HEIGHT - 55f) {
                    page.canvas.drawText(
                        "Page $pageNum  •  Generated ${DateFormatUtils.formatDisplayDate()} ${DateFormatUtils.formatTimeLabel()}",
                        MARGIN,
                        PAGE_HEIGHT - 24f,
                        footerPaint
                    )
                    pdf.finishPage(page)
                    pageNum++
                    pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
                    page = pdf.startPage(pageInfo)
                    y = createNavyGoldHeader(page.canvas, "$documentTitle (Contd.)")
                }
                page.canvas.drawText(line, MARGIN, y, bodyPaint)
                y += 15.5f
            }

            page.canvas.drawText(
                "Page $pageNum  •  Generated ${DateFormatUtils.formatDisplayDate()} ${DateFormatUtils.formatTimeLabel()}",
                MARGIN,
                PAGE_HEIGHT - 24f,
                footerPaint
            )
            pdf.finishPage(page)

            FileOutputStream(pdfFile).use { pdf.writeTo(it) }
            pdf.close()
            Result.success(pdfFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun generateReceiptPdf(context: Context, payment: PaymentRecord): Result<File> {
        val text = buildString {
            appendLine("OFFICIAL PAYMENT RECEIPT")
            appendLine("====================================================")
            appendLine("Receipt Number    : ${payment.receiptNumber}")
            appendLine("Payment Date      : ${payment.paymentDate}")
            appendLine("Status            : ${payment.status.label}")
            appendLine("")
            appendLine("Customer Name     : ${payment.customerName}")
            appendLine("Mobile Number     : ${payment.mobile}")
            appendLine("")
            appendLine("Amount Received   : ${DateFormatUtils.formatInr(payment.amountReceived)}")
            appendLine("Payment Mode      : ${payment.mode.label}")
            appendLine("Reference / Notes : ${payment.referenceNumber.ifBlank { "-" }}")
            appendLine("Additional Notes  : ${payment.notes.ifBlank { "-" }}")
            appendLine("")
            appendLine("Recorded By       : ${payment.createdByName}")
            if (payment.verifiedByName.isNotBlank()) {
                appendLine("Verified By       : ${payment.verifiedByName}")
            }
            appendLine("====================================================")
            appendLine("Thank you for your payment.")
            appendLine("SEAGULL ENTERPRISES PRIVATE FINANCE")
            appendLine("SANTOSH . S. HARCHANDE | 9867365562")
        }
        return generateTextPdf(
            context = context,
            fileName = "receipt_${payment.receiptNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.pdf",
            documentTitle = "Payment Receipt • ${payment.receiptNumber}",
            bodyContent = text
        )
    }

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun printPdfFile(context: Context, file: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                try {
                    file.inputStream().use { input ->
                        FileOutputStream(destination?.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }

    fun writeCsvFile(context: Context, fileName: String, headers: List<String>, rows: List<List<String>>): Result<File> {
        return try {
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val csvFile = File(exportsDir, fileName)
            FileOutputStream(csvFile).use { out ->
                // UTF-8 BOM for proper Marathi & English rendering in Excel
                out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                out.write((headers.joinToString(",") { SecurityUtils.csvCell(it) } + "\n").toByteArray(Charsets.UTF_8))
                rows.forEach { row ->
                    out.write((row.joinToString(",") { SecurityUtils.csvCell(it) } + "\n").toByteArray(Charsets.UTF_8))
                }
            }
            Result.success(csvFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun writeBackupJson(
        outputStream: OutputStream,
        companyConfig: CompanyConfig?,
        staff: List<StaffMember>,
        customers: List<Customer>,
        enquiries: List<Enquiry>,
        draft: AgreementDraft?,
        agreements: List<AgreementRecord>,
        attendance: List<AttendanceRecord>,
        visits: List<MarketingVisit>,
        payments: List<PaymentRecord>
    ) {
        val root = JSONObject().apply {
            put("app", "SEAGULL ENTERPRISES PRIVATE FINANCE")
            put("exportedAt", DateFormatUtils.formatDisplayDate() + " " + DateFormatUtils.formatTimeLabel())
            put("version", 1)
            companyConfig?.let {
                put("companyConfig", JSONObject().apply {
                    put("companyName", it.companyName)
                    put("publicName", it.publicName)
                    put("contactPhone", it.contactPhone)
                    put("preferredLanguage", it.preferredLanguage)
                })
            }
            draft?.let {
                put("agreementDraft", JSONObject().apply {
                    put("title", it.title)
                    put("bodyText", it.bodyText)
                })
            }
            put("staff", JSONArray().apply {
                staff.forEach { s ->
                    put(JSONObject().apply {
                        put("username", s.username)
                        put("fullName", s.fullName)
                        put("role", s.role)
                        put("googleEmail", s.googleEmail)
                        put("mobile", s.mobile)
                        put("designation", s.designation)
                        put("fieldMarketing", s.fieldMarketing)
                        put("active", s.active)
                        put("canGenerateAgreement", s.canGenerateAgreement)
                        put("canEditOwnVisit", s.canEditOwnVisit)
                        put("canViewAllCustomers", s.canViewAllCustomers)
                    })
                }
            })
            put("customers", JSONArray().apply {
                customers.forEach { c ->
                    put(JSONObject().apply {
                        put("fullName", c.fullName)
                        put("mobile", c.mobile)
                        put("address", c.address)
                        put("vehicleNumber", c.vehicleNumber)
                        put("vehicleDetails", c.vehicleDetails)
                        put("financeCategory", c.financeCategory)
                        put("notes", c.notes)
                    })
                }
            })
            put("enquiries", JSONArray().apply {
                enquiries.forEach { e ->
                    put(JSONObject().apply {
                        put("customerName", e.customerName)
                        put("mobile", e.mobile)
                        put("serviceRequired", e.serviceRequired)
                        put("enquiryDate", e.enquiryDate)
                        put("followUpDate", e.followUpDate)
                        put("notes", e.notes)
                        put("status", e.status)
                    })
                }
            })
            put("agreements", JSONArray().apply {
                agreements.forEach { a ->
                    put(JSONObject().apply {
                        put("agreementNumber", a.agreementNumber)
                        put("customerId", a.customerId)
                        put("customerName", a.customerName)
                        put("mobile", a.mobile)
                        put("vehicleNumber", a.vehicleNumber)
                        put("financeCategory", a.financeCategory)
                        put("agreementDate", a.agreementDate)
                        put("renderedContent", a.renderedContent)
                    })
                }
            })
            put("attendance", JSONArray().apply {
                attendance.forEach { a ->
                    put(JSONObject().apply {
                        put("employeeName", a.employeeName)
                        put("dateKey", a.dateKey)
                        put("inTimeLabel", a.inTimeLabel)
                        put("outTimeLabel", a.outTimeLabel)
                        put("status", a.status)
                        put("workingDurationMinutes", a.workingDurationMinutes)
                    })
                }
            })
            put("marketingVisits", JSONArray().apply {
                visits.forEach { v ->
                    put(JSONObject().apply {
                        put("employeeName", v.employeeName)
                        put("shopName", v.shopName)
                        put("ownerName", v.ownerName)
                        put("mobile", v.mobile)
                        put("area", v.area)
                        put("address", v.address)
                        put("visitDate", v.visitDate)
                        put("visitTimeLabel", v.visitTimeLabel)
                        put("purpose", v.purpose)
                        put("discussionNotes", v.discussionNotes)
                        put("followUpRequired", v.followUpRequired)
                        put("followUpDate", v.followUpDate)
                        put("hasPhoto", v.hasPhoto)
                    })
                }
            })
            put("payments", JSONArray().apply {
                payments.forEach { p ->
                    put(JSONObject().apply {
                        put("receiptNumber", p.receiptNumber)
                        put("customerId", p.customerId)
                        put("customerName", p.customerName)
                        put("mobile", p.mobile)
                        put("amountReceived", p.amountReceived)
                        put("paymentDate", p.paymentDate)
                        put("paymentMode", p.paymentMode)
                        put("referenceNumber", p.referenceNumber)
                        put("notes", p.notes)
                        put("verificationStatus", p.verificationStatus)
                    })
                }
            })
        }
        outputStream.use { it.write(root.toString(2).toByteArray(Charsets.UTF_8)) }
    }
}
