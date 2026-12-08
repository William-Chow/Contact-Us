package com.kotlin.mvvm.contact.reach

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.model.Contact
import com.kotlin.mvvm.contact.model.Wishes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * A birthday card picture with the user's message on it, to send instead of plain text. A picture
 * stands out in a chat, and its small footer is how the people who receive one hear of the app.
 */
object BirthdayCard {

    /** 4:5, the shape chat apps and Instagram show without cropping. */
    private const val WIDTH = 1080
    private const val HEIGHT = 1350
    private const val SIDE = 90f
    private const val DIR = "cards"

    /**
     * Top and bottom colours of the background, one per message template, so "Another message"
     * changes the card as well. All dark enough for white text.
     */
    private val palettes = listOf(
        0xFFFF8C00.toInt() to 0xFFD9480F.toInt(), // the app's orange
        0xFFE8487A.toInt() to 0xFF9C2A5C.toInt(), // rose
        0xFF7B61FF.toInt() to 0xFF4527A0.toInt(), // violet
        0xFF00A3B4.toInt() to 0xFF00626E.toInt(), // teal
        0xFF2F80ED.toInt() to 0xFF1A4FA0.toInt(), // blue
        0xFFD4731C.toInt() to 0xFF8A3A12.toInt()  // amber
    )

    /**
     * Draws the card for [contact] with [message] and opens the share sheet with it. Rendering
     * and saving take a moment, so they run off the main thread.
     */
    suspend fun shareIntent(context: Context, contact: Contact, message: String, style: Int): Intent {
        val title = context.getString(R.string.card_title)
        val footer = context.getString(R.string.card_footer)
        val chooserTitle = context.getString(R.string.wish_share_title)
        val uri = withContext(Dispatchers.Default) {
            val bitmap = render(Wishes.greetingName(contact), title, message, footer, style)
            try {
                save(context, bitmap)
            } finally {
                bitmap.recycle()
            }
        }
        val send = Intent(Intent.ACTION_SEND)
            .setType("image/jpeg")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // ClipData lets the share sheet show a preview and passes the read grant on to the app picked.
        send.clipData = ClipData.newRawUri("", uri)
        return Intent.createChooser(send, chooserTitle)
    }

    fun render(name: String, title: String, message: String, footer: String, style: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val (top, bottom) = palettes[Math.floorMod(style, palettes.size)]

        canvas.drawRect(
            0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(),
            Paint().apply { shader = LinearGradient(0f, 0f, WIDTH * 0.4f, HEIGHT.toFloat(), top, bottom, Shader.TileMode.CLAMP) }
        )
        drawConfetti(canvas, Random(name.hashCode() * 31 + style))

        val width = (WIDTH - 2 * SIDE).toInt()
        val cake = layout("🎂", textPaint(190f, Typeface.DEFAULT, shadow = false), width, 1)
        val titleLayout = fitted(title, Typeface.create("sans-serif-black", Typeface.NORMAL), 96f, 64f, width, 2, 240)
        val nameLayout = if (name.isBlank()) null
        else fitted(name, Typeface.create("cursive", Typeface.BOLD), 140f, 80f, width, 1, 200)
        val messageLayout = fitted(message, Typeface.create("sans-serif-medium", Typeface.NORMAL), 52f, 34f, width, 12, 520)

        val gapAfterCake = 24f
        val gapAfterName = 46f
        val rule = 6f
        val gapAfterRule = 46f
        val blockHeight = cake.height + gapAfterCake + titleLayout.height +
            (nameLayout?.height ?: 0) + gapAfterName + rule + gapAfterRule + messageLayout.height
        // Centred in the space above the footer.
        var y = 80f + ((HEIGHT - 200f) - blockHeight) / 2f

        y = drawAt(canvas, cake, y) + gapAfterCake
        y = drawAt(canvas, titleLayout, y)
        if (nameLayout != null) y = drawAt(canvas, nameLayout, y)
        y += gapAfterName
        val ruleWidth = 120f
        canvas.drawRoundRect(
            RectF((WIDTH - ruleWidth) / 2f, y, (WIDTH + ruleWidth) / 2f, y + rule), rule, rule,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xB3FFFFFF.toInt() }
        )
        y += rule + gapAfterRule
        drawAt(canvas, messageLayout, y)

        val footerPaint = textPaint(30f, Typeface.create("sans-serif-medium", Typeface.NORMAL), shadow = false)
            .apply { alpha = 190 }
        val footerLayout = layout(footer, footerPaint, width, 1)
        drawAt(canvas, footerLayout, HEIGHT - 60f - footerLayout.height)
        return bitmap
    }

    /** Soft dots and streamers in the background, the same for the same person and style. */
    private fun drawConfetti(canvas: Canvas, random: Random) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val colours = intArrayOf(0xFFFFFFFF.toInt(), 0xFFFFE066.toInt(), 0xFFFFB3C7.toInt(), 0xFFB3F0FF.toInt())
        repeat(46) {
            paint.color = colours[random.nextInt(colours.size)]
            paint.alpha = 40 + random.nextInt(80)
            val x = random.nextFloat() * WIDTH
            val y = random.nextFloat() * HEIGHT
            if (random.nextBoolean()) {
                canvas.drawCircle(x, y, 5f + random.nextFloat() * 12f, paint)
            } else {
                canvas.save()
                canvas.rotate(random.nextFloat() * 180f, x, y)
                val w = 8f + random.nextFloat() * 10f
                val h = 22f + random.nextFloat() * 24f
                canvas.drawRoundRect(RectF(x - w / 2, y - h / 2, x + w / 2, y + h / 2), 4f, 4f, paint)
                canvas.restore()
            }
        }
    }

    private fun textPaint(size: Float, typeface: Typeface, shadow: Boolean = true) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = size
            this.typeface = typeface
            if (shadow) setShadowLayer(10f, 0f, 3f, 0x59000000)
        }

    private fun layout(text: String, paint: TextPaint, width: Int, maxLines: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setLineSpacing(0f, 1.12f)
            .setIncludePad(true)
            .build()

    /** [text] at the largest size from [max] down to [min] that fits [maxHeight] in [maxLines]. */
    private fun fitted(
        text: String, typeface: Typeface, max: Float, min: Float, width: Int, maxLines: Int, maxHeight: Int
    ): StaticLayout {
        var size = max
        while (true) {
            val candidate = layout(text, textPaint(size, typeface), width, Int.MAX_VALUE)
            if ((candidate.lineCount <= maxLines && candidate.height <= maxHeight) || size <= min) {
                return if (candidate.lineCount <= maxLines) candidate
                else layout(text, textPaint(size, typeface), width, maxLines)
            }
            size -= 4f
        }
    }

    /** Draws [layout] with its top at [y], centred across the card; returns where it ends. */
    private fun drawAt(canvas: Canvas, layout: StaticLayout, y: Float): Float {
        canvas.save()
        canvas.translate(SIDE, y)
        layout.draw(canvas)
        canvas.restore()
        return y + layout.height
    }

    /** Saves [bitmap] where the FileProvider serves it, and clears out cards from earlier days. */
    private fun save(context: Context, bitmap: Bitmap): Uri {
        val dir = File(context.cacheDir, DIR).apply { mkdirs() }
        val dayAgo = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1)
        dir.listFiles()?.filter { it.lastModified() < dayAgo }?.forEach { it.delete() }
        val file = File(dir, "birthday-${System.currentTimeMillis()}.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        return FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }
}
