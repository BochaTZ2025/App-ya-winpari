package com.example.ui.qr

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.content.FileProvider
import com.example.domain.BetRow
import com.example.domain.MoneyFormatter
import com.example.domain.TimeFormatter
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

object TicketReceiptShareHelper {

    fun renderReceiptBitmap(bet: BetRow, qrBitmap: ImageBitmap?): Bitmap {
        val ticketId = bet.betCode ?: bet.id.take(8)
        val verifyCode = bet.verificationCode.ifBlank { "${bet.countryPrefix}$ticketId" }
        val width = 840
        val legsCount = bet.legs.size
        val rowH = 92
        val height = 700 + (legsCount * rowH) + if (qrBitmap != null) 210 else 60
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        canvas.drawColor(Color.parseColor("#0B1018"))

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#141D29") }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (bet.status == "won") Color.parseColor("#18B768") else Color.parseColor("#2A3648")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F5B400") }
        val greenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#18B768") }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E6ECF4")
            textSize = 26f
        }
        val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9BA8BC")
            textSize = 23f
        }

        val outer = RectF(28f, 28f, width - 28f, height - 28f)
        canvas.drawRoundRect(outer, 28f, 28f, cardPaint)
        canvas.drawRoundRect(outer, 28f, 28f, borderPaint)

        val headerRect = RectF(28f, 28f, width - 28f, 154f)
        canvas.drawRoundRect(headerRect, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A2434")
        })
        canvas.drawText("WINPARI", 64f, 94f, titlePaint)
        canvas.drawText(
            if (bet.status == "won") "OFFICIAL WINNING SLIP" else "OFFICIAL SPORTSBOOK SLIP",
            64f,
            130f,
            Paint(mutedPaint).apply {
                color = if (bet.status == "won") Color.parseColor("#18B768") else Color.parseColor("#F5B400")
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        )

        val statusColor = when (bet.status) {
            "won", "cashed_out" -> Color.parseColor("#18B768")
            "lost" -> Color.parseColor("#E04545")
            else -> Color.parseColor("#F5B400")
        }
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = statusColor }
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B1018")
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val badgeRect = RectF(width - 260f, 60f, width - 60f, 114f)
        canvas.drawRoundRect(badgeRect, 14f, 14f, badgePaint)
        canvas.drawText(bet.status.uppercase(Locale.ROOT), badgeRect.centerX(), badgeRect.centerY() + 9f, badgeTextPaint)

        var y = 204f
        canvas.drawText("Ticket ID: #$ticketId", 64f, y, boldBodyPaint)
        canvas.drawText("Winner: ${bet.holderLabel}", width - 64f, y, Paint(mutedPaint).apply {
            textAlign = Paint.Align.RIGHT
            color = Color.parseColor("#CBD5E1")
        })
        y += 38f
        canvas.drawText("Verify Code: $verifyCode", 64f, y, Paint(boldBodyPaint).apply {
            color = Color.parseColor("#F5B400")
        })
        y += 34f
        canvas.drawText("Placed: ${TimeFormatter.ticketTime(bet.placedAt)}", 64f, y, mutedPaint)

        y += 32f
        canvas.drawLine(64f, y, width - 64f, y, Paint(borderPaint).apply { strokeWidth = 2f })
        y += 40f

        bet.legs.forEach { leg ->
            val prefixMark = if (leg.result == "won") "✓ " else "• "
            canvas.drawText("$prefixMark${leg.matchLabel.take(40)}", 64f, y, boldBodyPaint)
            val priceStr = "@${String.format(Locale.US, "%.2f", leg.price)}"
            canvas.drawText(priceStr, width - 64f, y, Paint(boldBodyPaint).apply {
                color = Color.parseColor("#F5B400")
                textAlign = Paint.Align.RIGHT
            })
            canvas.drawText("${leg.marketName}: ${leg.selectionLabel}", 64f, y + 32f, mutedPaint)
            canvas.drawText(leg.result.uppercase(Locale.ROOT), width - 64f, y + 32f, Paint(mutedPaint).apply {
                textAlign = Paint.Align.RIGHT
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                color = when (leg.result) {
                    "won" -> Color.parseColor("#18B768")
                    "lost" -> Color.parseColor("#E04545")
                    else -> Color.parseColor("#9BA8BC")
                }
            })
            y += rowH
        }

        y += 12f
        val sumRect = RectF(56f, y, width - 56f, y + 230f)
        canvas.drawRoundRect(sumRect, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F1621")
        })
        var sy = y + 46f
        fun drawSumRow(label: String, value: String, valueColor: Int = Color.WHITE) {
            canvas.drawText(label, 84f, sy, bodyPaint)
            canvas.drawText(value, width - 84f, sy, Paint(boldBodyPaint).apply {
                color = valueColor
                textAlign = Paint.Align.RIGHT
            })
            sy += 42f
        }

        drawSumRow("Total Odds", String.format(Locale.US, "%.2f", bet.totalOdds), goldPaint.color)
        drawSumRow(
            if (bet.freeBetAmount > 0.0) "Free Bet Stake" else "Total Stake",
            "TZS ${MoneyFormatter.tsh(bet.stake)}"
        )
        drawSumRow("Win Bonus", "TZS ${MoneyFormatter.tsh(bet.winBonus)}")
        val finalLabel = if (bet.status == "won" || bet.status == "cashed_out") "Total Payout" else "Potential Payout"
        val finalVal = if (bet.status == "won" || bet.status == "cashed_out") bet.payout else bet.finalPayout
        drawSumRow(finalLabel, "TZS ${MoneyFormatter.tsh(finalVal)}", greenPaint.color)

        y = sumRect.bottom + 32f
        if (qrBitmap != null) {
            val androidQr = qrBitmap.asAndroidBitmap()
            val qrSize = 150
            val qrLeft = (width - qrSize) / 2f
            val qrBg = RectF(qrLeft - 12f, y - 12f, qrLeft + qrSize + 12f, y + qrSize + 12f)
            canvas.drawRoundRect(qrBg, 14f, 14f, Paint().apply { color = Color.WHITE })
            canvas.drawBitmap(
                Bitmap.createScaledBitmap(androidQr, qrSize, qrSize, false),
                qrLeft,
                y,
                null
            )
            y += qrSize + 34f
        }
        canvas.drawText("Verify Code: $verifyCode", width / 2f, y, Paint(mutedPaint).apply {
            textAlign = Paint.Align.CENTER
            color = Color.parseColor("#CBD5E1")
        })
        return bmp
    }

    fun shareBetReceiptImage(
        context: Context,
        bet: BetRow,
        qrBitmap: ImageBitmap?
    ): Boolean {
        return runCatching {
            val ticketId = bet.betCode ?: bet.id.take(8)
            val verifyCode = bet.verificationCode.ifBlank { "${bet.countryPrefix}$ticketId" }
            val bmp = renderReceiptBitmap(bet, qrBitmap)

            val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
            val outFile = File(dir, "winpari_receipt_${verifyCode.filter(Char::isLetterOrDigit)}.png")
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 96, fos)
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val msg = if (bet.status == "won") {
                "Nimeshinda TZS ${MoneyFormatter.tsh(bet.payout)} kwenye WinPari! Ticket #$ticketId · Verify Code: $verifyCode"
            } else {
                "WinPari Tiketi #$ticketId · Verify Code: $verifyCode"
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, msg)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Slip Image"))
            true
        }.getOrDefault(false)
    }

    fun downloadReceiptPng(
        context: Context,
        bet: BetRow,
        qrBitmap: ImageBitmap?
    ): Boolean {
        return runCatching {
            val ticketId = bet.betCode ?: bet.id.take(8)
            val verifyCode = bet.verificationCode.ifBlank { "${bet.countryPrefix}$ticketId" }
            val filename = "winpari_slip_${verifyCode}_${System.currentTimeMillis()}.png"
            val bmp = renderReceiptBitmap(bet, qrBitmap)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/WinPari")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching false
                resolver.openOutputStream(uri)?.use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 96, out)
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            } else {
                val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
                val outFile = File(dir, filename)
                FileOutputStream(outFile).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 96, fos)
                }
                true
            }
        }.getOrDefault(false)
    }
}
