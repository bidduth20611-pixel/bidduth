package com.example.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.CustomerSummary
import com.example.data.ShopProfile
import com.example.data.TransactionEntity
import com.example.data.TransactionTypes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object ReceiptPdfGenerator {

    private const val PAGE_WIDTH = 595   // A4 width at 72 dpi
    private const val PAGE_HEIGHT = 842  // A4 height at 72 dpi
    private const val MARGIN = 36f

    suspend fun generateCustomerReceiptPdf(
        context: Context,
        shopProfile: ShopProfile,
        customer: CustomerSummary,
        transactions: List<TransactionEntity>
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val boldFace = ResourcesCompat.getFont(context, R.font.hind_siliguri)
                ?.let { Typeface.create(it, Typeface.BOLD) }
                ?: Typeface.DEFAULT_BOLD
            val regularFace = ResourcesCompat.getFont(context, R.font.noto_sans_bengali)
                ?: Typeface.DEFAULT

            val emerald = Color.parseColor("#006A4E")
            val emeraldLight = Color.parseColor("#E3F3EC")
            val crimson = Color.parseColor("#C62828")
            val payGreen = Color.parseColor("#147A3C")
            val inkDark = Color.parseColor("#0F2119")
            val inkMuted = Color.parseColor("#435A4F")
            val dividerColor = Color.parseColor("#D9E6DF")

            val document = PdfDocument()
            var pageNumber = 1
            var page = document.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            )
            var canvas = page.canvas

            // Paints
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1f
                color = dividerColor
            }
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = boldFace
                textSize = 22f
                color = Color.WHITE
            }
            val subtitleWhitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = regularFace
                textSize = 11.5f
                color = Color.parseColor("#E3F3EC")
            }
            val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = boldFace
                textSize = 14f
                color = inkDark
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = regularFace
                textSize = 11.5f
                color = inkDark
            }
            val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = regularFace
                textSize = 10.5f
                color = inkMuted
            }
            val amountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = boldFace
                textSize = 12f
                textAlign = Paint.Align.RIGHT
            }

            // Header Banner
            val headerHeight = 108f
            fillPaint.color = emerald
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), headerHeight, fillPaint)

            var y = 36f
            canvas.drawText(shopProfile.displayShopName, MARGIN, y, titlePaint)
            y += 20f
            val ownerAndPhone = buildList {
                if (shopProfile.ownerName.isNotBlank()) add("প্রোঃ ${shopProfile.ownerName.trim()}")
                if (shopProfile.phone.isNotBlank()) add("মোবাইল: ${BanglaFormatters.formatPhoneForDisplay(shopProfile.phone)}")
            }.joinToString("  |  ")
            if (ownerAndPhone.isNotBlank()) {
                canvas.drawText(ownerAndPhone, MARGIN, y, subtitleWhitePaint)
                y += 17f
            }
            if (shopProfile.address.isNotBlank()) {
                canvas.drawText("ঠিকানা: ${shopProfile.address.trim()}", MARGIN, y, subtitleWhitePaint)
            }

            // Receipt date on top right
            val dateRightPaint = Paint(subtitleWhitePaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText(
                "তারিখ: ${BanglaFormatters.formatBanglaDateFull(System.currentTimeMillis())}",
                PAGE_WIDTH - MARGIN,
                34f,
                dateRightPaint
            )
            canvas.drawText("বাকি ও জমার রিসিট", PAGE_WIDTH - MARGIN, 52f, dateRightPaint)

            // Customer Info Section
            y = headerHeight + 28f
            canvas.drawText("কাস্টমারের তথ্য", MARGIN, y, headingPaint)
            y += 18f
            canvas.drawText("নাম: ${customer.name}", MARGIN, y, bodyPaint)
            y += 16f
            canvas.drawText(
                "মোবাইল: ${BanglaFormatters.formatPhoneForDisplay(customer.phone)}",
                MARGIN,
                y,
                bodyPaint
            )

            // Summary Box
            y += 18f
            val boxTop = y
            val boxHeight = 64f
            fillPaint.color = emeraldLight
            canvas.drawRoundRect(MARGIN, boxTop, PAGE_WIDTH - MARGIN, boxTop + boxHeight, 10f, 10f, fillPaint)

            val colWidth = (PAGE_WIDTH - MARGIN * 2) / 3f
            val labels = listOf("মোট বাকি দিলাম", "মোট টাকা পেলাম", "বর্তমান বাকি")
            val values = listOf(
                BanglaFormatters.formatTaka(customer.totalCredit),
                BanglaFormatters.formatTaka(customer.totalPayment),
                BanglaFormatters.formatTaka(maxOf(0.0, customer.totalDue))
            )
            val valColors = listOf(crimson, payGreen, if (customer.totalDue > 0.004) crimson else payGreen)

            for (i in 0..2) {
                val centerX = MARGIN + colWidth * i + colWidth / 2f
                val lblP = Paint(mutedPaint).apply { textAlign = Paint.Align.CENTER }
                val valP = Paint(headingPaint).apply {
                    textAlign = Paint.Align.CENTER
                    textSize = 15f
                    color = valColors[i]
                }
                canvas.drawText(labels[i], centerX, boxTop + 24f, lblP)
                canvas.drawText(values[i], centerX, boxTop + 48f, valP)
            }

            // Transaction History Table Header
            y = boxTop + boxHeight + 28f
            canvas.drawText("লেনদেনের বিবরণ", MARGIN, y, headingPaint)
            y += 12f
            fillPaint.color = emerald
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 24f, fillPaint)

            val tableHeaderPaint = Paint(subtitleWhitePaint).apply {
                typeface = boldFace
                color = Color.WHITE
            }
            val tableHeaderRight = Paint(tableHeaderPaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("তারিখ", MARGIN + 8f, y + 16f, tableHeaderPaint)
            canvas.drawText("ধরন", MARGIN + 118f, y + 16f, tableHeaderPaint)
            canvas.drawText("বিবরণ", MARGIN + 204f, y + 16f, tableHeaderPaint)
            canvas.drawText("টাকা", PAGE_WIDTH - MARGIN - 8f, y + 16f, tableHeaderRight)
            y += 38f

            val footerReservedHeight = 92f

            fun drawFooterOnCurrentPage() {
                val footerTop = PAGE_HEIGHT - footerReservedHeight
                canvas.drawLine(MARGIN, footerTop, PAGE_WIDTH - MARGIN, footerTop, strokePaint)
                var fy = footerTop + 20f
                val footerTitle = Paint(headingPaint).apply {
                    textSize = 12.5f
                    color = emerald
                }
                canvas.drawText(shopProfile.displayShopName, MARGIN, fy, footerTitle)
                fy += 16f
                if (shopProfile.address.isNotBlank()) {
                    canvas.drawText("ঠিকানা: ${shopProfile.address.trim()}", MARGIN, fy, mutedPaint)
                    fy += 15f
                }
                if (shopProfile.phone.isNotBlank()) {
                    canvas.drawText(
                        "যোগাযোগ: ${BanglaFormatters.formatPhoneForDisplay(shopProfile.phone)}",
                        MARGIN,
                        fy,
                        mutedPaint
                    )
                }
                val thankYouRight = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }
                canvas.drawText(
                    "ধন্যবাদ — আবার আসবেন",
                    PAGE_WIDTH - MARGIN,
                    footerTop + 20f,
                    thankYouRight
                )
            }

            if (transactions.isEmpty()) {
                canvas.drawText("কোনো লেনদেন নেই।", MARGIN + 8f, y, mutedPaint)
            } else {
                for (txn in transactions) {
                    if (y > PAGE_HEIGHT - footerReservedHeight - 28f) {
                        drawFooterOnCurrentPage()
                        document.finishPage(page)
                        pageNumber += 1
                        page = document.startPage(
                            PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                        )
                        canvas = page.canvas
                        y = MARGIN + 20f
                    }

                    val isCredit = txn.type == TransactionTypes.CREDIT
                    val typeText = if (isCredit) "বাকি দিলাম" else "টাকা পেলাম"
                    val dateText = BanglaFormatters.formatBanglaDateFull(txn.dateMillis)
                    val noteSummary = txn.note.ifBlank {
                        if (txn.productName != null && txn.quantity != null) {
                            "${txn.productName} (${BanglaFormatters.formatQuantity(txn.quantity)} ${txn.unit ?: ""})"
                        } else {
                            "—"
                        }
                    }.take(34)

                    canvas.drawText(dateText, MARGIN + 8f, y, bodyPaint)
                    val typePaint = Paint(bodyPaint).apply {
                        typeface = boldFace
                        color = if (isCredit) crimson else payGreen
                    }
                    canvas.drawText(typeText, MARGIN + 118f, y, typePaint)
                    canvas.drawText(noteSummary, MARGIN + 204f, y, bodyPaint)

                    amountPaint.color = if (isCredit) crimson else payGreen
                    val sign = if (isCredit) "+ " else "- "
                    canvas.drawText(
                        sign + BanglaFormatters.formatTaka(txn.amount),
                        PAGE_WIDTH - MARGIN - 8f,
                        y,
                        amountPaint
                    )

                    y += 10f
                    canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, strokePaint)
                    y += 18f
                }
            }

            drawFooterOnCurrentPage()
            document.finishPage(page)

            val receiptsDir = File(context.cacheDir, "receipts").apply { mkdirs() }
            val safeCustomerName = customer.name.replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").take(24)
            val file = File(receiptsDir, "receipt_${safeCustomerName}_${System.currentTimeMillis()}.pdf")
            FileOutputStream(file).use { out ->
                document.writeTo(out)
            }
            document.close()

            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
    }

    suspend fun generateCashMemoPdf(
        context: Context,
        shopProfile: ShopProfile,
        cashSale: com.example.data.CashSaleEntity
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val boldFace = ResourcesCompat.getFont(context, R.font.hind_siliguri)
                ?.let { Typeface.create(it, Typeface.BOLD) }
                ?: Typeface.DEFAULT_BOLD
            val regularFace = ResourcesCompat.getFont(context, R.font.noto_sans_bengali)
                ?: Typeface.DEFAULT

            val emerald = Color.parseColor("#006A4E")
            val emeraldLight = Color.parseColor("#E3F3EC")
            val payGreen = Color.parseColor("#147A3C")
            val inkDark = Color.parseColor("#0F2119")
            val inkMuted = Color.parseColor("#435A4F")
            val dividerColor = Color.parseColor("#D9E6DF")

            val document = PdfDocument()
            val page = document.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            )
            val canvas = page.canvas

            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1f
                color = dividerColor
            }
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = boldFace
                textSize = 22f
                color = Color.WHITE
            }
            val subtitleWhitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = regularFace
                textSize = 11.5f
                color = Color.parseColor("#E3F3EC")
            }
            val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = boldFace
                textSize = 14f
                color = inkDark
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = regularFace
                textSize = 12f
                color = inkDark
            }
            val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = regularFace
                textSize = 10.5f
                color = inkMuted
            }

            // Emerald Header Banner
            val headerHeight = 108f
            fillPaint.color = emerald
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), headerHeight, fillPaint)

            var y = 36f
            canvas.drawText(shopProfile.displayShopName, MARGIN, y, titlePaint)
            y += 20f
            val ownerAndPhone = buildList {
                if (shopProfile.ownerName.isNotBlank()) add("প্রোঃ ${shopProfile.ownerName.trim()}")
                if (shopProfile.phone.isNotBlank()) add("মোবাইল: ${BanglaFormatters.formatPhoneForDisplay(shopProfile.phone)}")
            }.joinToString("  |  ")
            if (ownerAndPhone.isNotBlank()) {
                canvas.drawText(ownerAndPhone, MARGIN, y, subtitleWhitePaint)
                y += 17f
            }
            if (shopProfile.address.isNotBlank()) {
                canvas.drawText("ঠিকানা: ${shopProfile.address.trim()}", MARGIN, y, subtitleWhitePaint)
            }

            val dateRightPaint = Paint(subtitleWhitePaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText(
                "তারিখ: ${BanglaFormatters.formatBanglaDateFull(cashSale.dateMillis)}",
                PAGE_WIDTH - MARGIN,
                34f,
                dateRightPaint
            )
            canvas.drawText(
                "নগদ ক্যাশ মেমো #${BanglaFormatters.toBanglaDigits(cashSale.id.toString())}",
                PAGE_WIDTH - MARGIN,
                54f,
                dateRightPaint
            )

            // Customer & Sale Info
            y = headerHeight + 32f
            canvas.drawText("ক্রেতার তথ্য", MARGIN, y, headingPaint)
            y += 20f
            val buyerName = cashSale.customerName.ifBlank { "নগদ ক্রেতা" }
            canvas.drawText("নাম: $buyerName", MARGIN, y, bodyPaint)
            y += 18f
            if (cashSale.customerPhone.isNotBlank()) {
                canvas.drawText(
                    "মোবাইল: ${BanglaFormatters.formatPhoneForDisplay(cashSale.customerPhone)}",
                    MARGIN,
                    y,
                    bodyPaint
                )
                y += 18f
            }
            canvas.drawText(
                "সময়: ${BanglaFormatters.formatBanglaDateTime(cashSale.dateMillis)}",
                MARGIN,
                y,
                mutedPaint
            )

            // Itemized Table
            y += 28f
            fillPaint.color = emerald
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 26f, fillPaint)
            val tableHeaderPaint = Paint(subtitleWhitePaint).apply {
                typeface = boldFace
                color = Color.WHITE
            }
            val tableHeaderRight = Paint(tableHeaderPaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("পণ্যের বিবরণ", MARGIN + 10f, y + 17f, tableHeaderPaint)
            canvas.drawText("পরিমাণ", MARGIN + 260f, y + 17f, tableHeaderPaint)
            canvas.drawText("দর", MARGIN + 360f, y + 17f, tableHeaderPaint)
            canvas.drawText("মোট টাকা", PAGE_WIDTH - MARGIN - 10f, y + 17f, tableHeaderRight)

            y += 46f
            val rightBoldPaint = Paint(headingPaint).apply {
                textAlign = Paint.Align.RIGHT
                color = payGreen
            }
            canvas.drawText(cashSale.productName.take(36), MARGIN + 10f, y, bodyPaint)
            canvas.drawText(
                "${BanglaFormatters.formatQuantity(cashSale.quantity)} ${cashSale.unit}",
                MARGIN + 260f,
                y,
                bodyPaint
            )
            canvas.drawText(
                BanglaFormatters.formatTaka(cashSale.unitSellingPrice),
                MARGIN + 360f,
                y,
                bodyPaint
            )
            canvas.drawText(
                BanglaFormatters.formatTaka(cashSale.totalAmount),
                PAGE_WIDTH - MARGIN - 10f,
                y,
                rightBoldPaint
            )

            y += 14f
            canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, strokePaint)

            if (cashSale.note.isNotBlank()) {
                y += 22f
                canvas.drawText("নোট: ${cashSale.note}", MARGIN + 8f, y, mutedPaint)
            }

            // Grand Total Box
            y += 30f
            fillPaint.color = emeraldLight
            canvas.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 66f, 12f, 12f, fillPaint)
            val totalLabelPaint = Paint(headingPaint).apply {
                textSize = 15f
                color = emerald
            }
            val totalValuePaint = Paint(headingPaint).apply {
                textSize = 20f
                color = payGreen
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText("মোট নগদ পরিশোধ (পরিশোধিত)", MARGIN + 16f, y + 40f, totalLabelPaint)
            canvas.drawText(
                BanglaFormatters.formatTaka(cashSale.totalAmount),
                PAGE_WIDTH - MARGIN - 16f,
                y + 42f,
                totalValuePaint
            )

            // Footer with Shop Profile
            val footerTop = PAGE_HEIGHT - 96f
            canvas.drawLine(MARGIN, footerTop, PAGE_WIDTH - MARGIN, footerTop, strokePaint)
            var fy = footerTop + 22f
            val footerTitle = Paint(headingPaint).apply {
                textSize = 13f
                color = emerald
            }
            canvas.drawText(shopProfile.displayShopName, MARGIN, fy, footerTitle)
            fy += 16f
            if (shopProfile.ownerName.isNotBlank()) {
                canvas.drawText("প্রোঃ ${shopProfile.ownerName.trim()}", MARGIN, fy, mutedPaint)
                fy += 15f
            }
            if (shopProfile.address.isNotBlank()) {
                canvas.drawText("ঠিকানা: ${shopProfile.address.trim()}", MARGIN, fy, mutedPaint)
                fy += 15f
            }
            if (shopProfile.phone.isNotBlank()) {
                canvas.drawText(
                    "মোবাইল: ${BanglaFormatters.formatPhoneForDisplay(shopProfile.phone)}",
                    MARGIN,
                    fy,
                    mutedPaint
                )
            }
            val thankYouRight = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("ধন্যবাদ — আবার আসবেন", PAGE_WIDTH - MARGIN, footerTop + 22f, thankYouRight)

            document.finishPage(page)

            val receiptsDir = File(context.cacheDir, "receipts").apply { mkdirs() }
            val file = File(receiptsDir, "cash_memo_${cashSale.id}_${System.currentTimeMillis()}.pdf")
            FileOutputStream(file).use { out ->
                document.writeTo(out)
            }
            document.close()

            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
    }
}
