package com.kotlin.mvvm.contact.reach

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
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
import kotlin.math.roundToInt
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

    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val SOFT_SHADOW = 0x59000000

    /**
     * Draws the card for [contact] with [message] and opens the share sheet with it. Rendering
     * and saving take a moment, so they run off the main thread.
     */
    suspend fun shareIntent(context: Context, contact: Contact, message: String, design: CardDesign): Intent {
        val title = context.getString(R.string.card_title)
        val footer = context.getString(R.string.card_footer)
        val chooserTitle = context.getString(R.string.wish_share_title)
        val uri = withContext(Dispatchers.Default) {
            val bitmap = render(Wishes.greetingName(contact), title, message, footer, design)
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

    /**
     * The card at [scale] of its full 1080x1350 size: 1 for sending, less for the previews in the
     * wish dialog. The drawing is the same at every scale.
     */
    fun render(
        name: String,
        title: String,
        message: String,
        footer: String,
        design: CardDesign,
        scale: Float = 1f
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(
            (WIDTH * scale).roundToInt().coerceAtLeast(1),
            (HEIGHT * scale).roundToInt().coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)
        val look = lookOf(design)
        look.background(canvas, Random(name.hashCode() * 31 + design.ordinal))

        val width = (WIDTH - 2 * SIDE).toInt()
        val emoji = layout(look.emoji, textPaint(190f, Typeface.DEFAULT, WHITE), width, 1)
        val titleLayout = fitted(title, look.title, 96f, 64f, width, 2, 240)
        look.titleShader?.let { shader -> titleLayout.paint.shader = shader(titleLayout.height.toFloat()) }
        val nameLayout = if (name.isBlank()) null
        else fitted(name, look.name, 140f, 80f, width, 1, 200)
        val messageLayout = fitted(message, look.message, 52f, 34f, width, 12, 520)

        val gapAfterEmoji = 24f
        val gapAfterName = 46f
        val rule = 6f
        val gapAfterRule = 46f
        val blockHeight = emoji.height + gapAfterEmoji + titleLayout.height +
            (nameLayout?.height ?: 0) + gapAfterName + rule + gapAfterRule + messageLayout.height
        // Centred in the space above the footer.
        var y = 80f + ((HEIGHT - 200f) - blockHeight) / 2f

        y = drawAt(canvas, emoji, y) + gapAfterEmoji
        y = drawAt(canvas, titleLayout, y)
        if (nameLayout != null) y = drawAt(canvas, nameLayout, y)
        y += gapAfterName
        val ruleWidth = 120f
        canvas.drawRoundRect(
            RectF((WIDTH - ruleWidth) / 2f, y, (WIDTH + ruleWidth) / 2f, y + rule), rule, rule,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = look.rule }
        )
        y += rule + gapAfterRule
        drawAt(canvas, messageLayout, y)

        val footerPaint = textPaint(30f, Typeface.create("sans-serif-medium", Typeface.NORMAL), look.footer)
        val footerLayout = layout(footer, footerPaint, width, 1)
        drawAt(canvas, footerLayout, HEIGHT - 60f - footerLayout.height)
        return bitmap
    }

    // --- Looks ----------------------------------------------------------------------------------

    private class TextStyle(
        val typeface: Typeface,
        val color: Int,
        val shadow: Int? = SOFT_SHADOW,
        /** A coloured glow instead of a drop shadow (neon). */
        val glow: Int? = null
    )

    private class Look(
        val emoji: String,
        val title: TextStyle,
        val name: TextStyle,
        val message: TextStyle,
        val rule: Int,
        val footer: Int,
        val background: (Canvas, Random) -> Unit,
        /** Paints the title with a gradient, given the title's height. */
        val titleShader: ((Float) -> Shader)? = null
    )

    private val black: Typeface get() = Typeface.create("sans-serif-black", Typeface.NORMAL)
    private val medium: Typeface get() = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val script: Typeface get() = Typeface.create("cursive", Typeface.BOLD)
    private val serifBold: Typeface get() = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    private val serifItalic: Typeface get() = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
    private val serif: Typeface get() = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
    private val condensed: Typeface get() = Typeface.create("sans-serif-condensed", Typeface.BOLD)

    /** Top and bottom colours of the free designs, in [CardDesign.free] order; all dark enough for white text. */
    private val freePalettes = listOf(
        0xFFFF8C00.toInt() to 0xFFD9480F.toInt(), // the app's orange
        0xFFE8487A.toInt() to 0xFF9C2A5C.toInt(), // rose
        0xFF7B61FF.toInt() to 0xFF4527A0.toInt(), // violet
        0xFF00A3B4.toInt() to 0xFF00626E.toInt(), // teal
        0xFF2F80ED.toInt() to 0xFF1A4FA0.toInt(), // blue
        0xFFD4731C.toInt() to 0xFF8A3A12.toInt()  // amber
    )

    private fun lookOf(design: CardDesign): Look = when (design) {
        CardDesign.GOLD -> Look(
            emoji = "🥂",
            title = TextStyle(serifBold, 0xFFF5C451.toInt(), shadow = 0x80000000.toInt()),
            name = TextStyle(script, 0xFFF5C451.toInt(), shadow = 0x80000000.toInt()),
            message = TextStyle(serif, 0xFFFFF6E0.toInt()),
            rule = 0xCCF5C451.toInt(),
            footer = 0xB3F5C451.toInt(),
            background = ::goldBackground,
            titleShader = { height ->
                LinearGradient(0f, 0f, 0f, height, 0xFFFFE7A3.toInt(), 0xFFC8922A.toInt(), Shader.TileMode.CLAMP)
            }
        )
        CardDesign.BALLOONS -> Look(
            emoji = "🎁",
            title = TextStyle(black, 0xFF1F2A44.toInt(), shadow = null),
            name = TextStyle(script, 0xFFD6336C.toInt(), shadow = null),
            message = TextStyle(medium, 0xFF1F2A44.toInt(), shadow = null),
            rule = 0x991F2A44.toInt(),
            footer = 0x991F2A44.toInt(),
            background = ::balloonsBackground
        )
        CardDesign.STARRY_NIGHT -> Look(
            emoji = "🌟",
            title = TextStyle(serifBold, WHITE),
            name = TextStyle(script, 0xFFFFE29A.toInt()),
            message = TextStyle(medium, 0xFFEFF2FF.toInt()),
            rule = 0xB3FFE29A.toInt(),
            footer = 0xB3FFFFFF.toInt(),
            background = ::nightBackground
        )
        CardDesign.BLOSSOM -> Look(
            emoji = "🌸",
            title = TextStyle(serifItalic, 0xFF8C1D40.toInt(), shadow = null),
            name = TextStyle(script, 0xFFC2185B.toInt(), shadow = null),
            message = TextStyle(serif, 0xFF5A1630.toInt(), shadow = null),
            rule = 0x99C2185B.toInt(),
            footer = 0x995A1630.toInt(),
            background = ::blossomBackground
        )
        CardDesign.NEON -> Look(
            emoji = "🎉",
            title = TextStyle(condensed, 0xFFFF7BE5.toInt(), shadow = null, glow = 0xFFFF4FD8.toInt()),
            name = TextStyle(condensed, 0xFF7DFFF2.toInt(), shadow = null, glow = 0xFF39FFEA.toInt()),
            message = TextStyle(Typeface.create("sans-serif-condensed", Typeface.NORMAL), WHITE, shadow = null, glow = 0x8839FFEA.toInt()),
            rule = 0xFF39FFEA.toInt(),
            footer = 0x99FFFFFF.toInt(),
            background = ::neonBackground
        )
        CardDesign.PARTY -> Look(
            emoji = "🥳",
            title = TextStyle(black, 0xFFFF6A00.toInt(), shadow = null),
            name = TextStyle(script, 0xFF6A4CFF.toInt(), shadow = null),
            message = TextStyle(medium, 0xFF2B2B2B.toInt(), shadow = null),
            rule = 0x99FF6A00.toInt(),
            footer = 0x992B2B2B.toInt(),
            background = ::partyBackground
        )
        else -> {
            val (top, bottom) = freePalettes[CardDesign.free.indexOf(design).coerceAtLeast(0)]
            Look(
                emoji = "🎂",
                title = TextStyle(black, WHITE),
                name = TextStyle(script, WHITE),
                message = TextStyle(medium, WHITE),
                rule = 0xB3FFFFFF.toInt(),
                footer = 0xBEFFFFFF.toInt(),
                background = { canvas, random ->
                    fillGradient(canvas, top, bottom)
                    drawConfetti(canvas, random)
                }
            )
        }
    }

    // --- Backgrounds ----------------------------------------------------------------------------

    private fun fillGradient(canvas: Canvas, top: Int, bottom: Int) {
        canvas.drawRect(
            0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(),
            Paint().apply { shader = LinearGradient(0f, 0f, WIDTH * 0.4f, HEIGHT.toFloat(), top, bottom, Shader.TileMode.CLAMP) }
        )
    }

    /** A point near the edges, so decorations frame the text instead of sitting under it. */
    private fun edgePoint(random: Random): Pair<Float, Float> {
        while (true) {
            val x = random.nextFloat() * WIDTH
            val y = random.nextFloat() * HEIGHT
            val inMiddle = x > WIDTH * 0.16f && x < WIDTH * 0.84f && y > HEIGHT * 0.16f && y < HEIGHT * 0.84f
            if (!inMiddle) return x to y
        }
    }

    /** Soft dots and streamers in the background, the same for the same person and design. */
    private fun drawConfetti(canvas: Canvas, random: Random) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val colours = intArrayOf(WHITE, 0xFFFFE066.toInt(), 0xFFFFB3C7.toInt(), 0xFFB3F0FF.toInt())
        repeat(46) {
            paint.color = colours[random.nextInt(colours.size)]
            paint.alpha = 40 + random.nextInt(80)
            val x = random.nextFloat() * WIDTH
            val y = random.nextFloat() * HEIGHT
            if (random.nextBoolean()) {
                canvas.drawCircle(x, y, 5f + random.nextFloat() * 12f, paint)
            } else {
                drawStreamer(canvas, x, y, random, paint)
            }
        }
    }

    private fun drawStreamer(canvas: Canvas, x: Float, y: Float, random: Random, paint: Paint) {
        canvas.save()
        canvas.rotate(random.nextFloat() * 180f, x, y)
        val w = 8f + random.nextFloat() * 10f
        val h = 22f + random.nextFloat() * 24f
        canvas.drawRoundRect(RectF(x - w / 2, y - h / 2, x + w / 2, y + h / 2), 4f, 4f, paint)
        canvas.restore()
    }

    /** A four-pointed twinkle. */
    private fun drawSparkle(canvas: Canvas, cx: Float, cy: Float, r: Float, paint: Paint) {
        val path = Path().apply {
            moveTo(cx, cy - r)
            quadTo(cx, cy, cx + r, cy)
            quadTo(cx, cy, cx, cy + r)
            quadTo(cx, cy, cx - r, cy)
            quadTo(cx, cy, cx, cy - r)
            close()
        }
        canvas.drawPath(path, paint)
    }

    private fun goldBackground(canvas: Canvas, random: Random) {
        fillGradient(canvas, 0xFF2A2340.toInt(), 0xFF0D0A16.toInt())
        val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF5C451.toInt() }
        repeat(70) {
            gold.alpha = 50 + random.nextInt(170)
            val (x, y) = if (random.nextInt(3) == 0) {
                random.nextFloat() * WIDTH to random.nextFloat() * HEIGHT
            } else edgePoint(random)
            drawSparkle(canvas, x, y, 4f + random.nextFloat() * 16f, gold)
        }
        val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xCCF5C451.toInt()
            strokeWidth = 5f
        }
        canvas.drawRoundRect(RectF(36f, 36f, WIDTH - 36f, HEIGHT - 36f), 28f, 28f, frame)
        frame.strokeWidth = 2f
        frame.alpha = 120
        canvas.drawRoundRect(RectF(54f, 54f, WIDTH - 54f, HEIGHT - 54f), 20f, 20f, frame)
    }

    private fun balloonsBackground(canvas: Canvas, random: Random) {
        fillGradient(canvas, 0xFFBDE7FF.toInt(), 0xFFEFF9FF.toInt())
        val colours = intArrayOf(
            0xFFFF5C7A.toInt(), 0xFFFFC43D.toInt(), 0xFF4CC38A.toInt(),
            0xFF8E7CFF.toInt(), 0xFFFF8C42.toInt(), 0xFF3FA7F5.toInt()
        )
        // Fixed spots along both sides, coloured per person.
        val spots = listOf(
            0.10f to 0.12f, 0.90f to 0.10f, 0.06f to 0.42f, 0.94f to 0.38f,
            0.12f to 0.72f, 0.88f to 0.70f, 0.30f to 0.05f, 0.70f to 0.04f
        )
        val offset = random.nextInt(colours.size)
        spots.forEachIndexed { i, (fx, fy) ->
            val r = 58f + random.nextFloat() * 26f
            drawBalloon(canvas, fx * WIDTH, fy * HEIGHT, r, colours[(i + offset) % colours.size])
        }
        val dots = Paint(Paint.ANTI_ALIAS_FLAG)
        repeat(30) {
            dots.color = colours[random.nextInt(colours.size)]
            dots.alpha = 90 + random.nextInt(80)
            val (x, y) = edgePoint(random)
            canvas.drawCircle(x, y, 4f + random.nextFloat() * 7f, dots)
        }
    }

    private fun drawBalloon(canvas: Canvas, cx: Float, cy: Float, r: Float, colour: Int) {
        val string = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = 0x996B7A90.toInt()
        }
        val bottom = cy + r * 1.15f
        canvas.drawPath(Path().apply {
            moveTo(cx, bottom)
            cubicTo(cx - r * 0.4f, bottom + r * 0.6f, cx + r * 0.4f, bottom + r * 1.1f, cx - r * 0.1f, bottom + r * 1.8f)
        }, string)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colour }
        canvas.drawOval(RectF(cx - r * 0.9f, cy - r * 1.15f, cx + r * 0.9f, bottom), fill)
        canvas.drawPath(Path().apply {
            moveTo(cx, bottom - 4f)
            lineTo(cx - 12f, bottom + 14f)
            lineTo(cx + 12f, bottom + 14f)
            close()
        }, fill)
        val shine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66FFFFFF }
        canvas.drawOval(RectF(cx - r * 0.55f, cy - r * 0.85f, cx - r * 0.15f, cy - r * 0.25f), shine)
    }

    private fun nightBackground(canvas: Canvas, random: Random) {
        canvas.drawRect(
            0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(),
            Paint().apply {
                shader = LinearGradient(
                    0f, 0f, 0f, HEIGHT.toFloat(),
                    intArrayOf(0xFF0B1026.toInt(), 0xFF1B2A5A.toInt(), 0xFF3B3F7C.toInt()),
                    null, Shader.TileMode.CLAMP
                )
            }
        )
        val star = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = WHITE }
        repeat(140) {
            star.alpha = 60 + random.nextInt(195)
            canvas.drawCircle(random.nextFloat() * WIDTH, random.nextFloat() * HEIGHT, 1.5f + random.nextFloat() * 2.8f, star)
        }
        val twinkle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFF4D2.toInt() }
        repeat(12) {
            twinkle.alpha = 150 + random.nextInt(105)
            val (x, y) = edgePoint(random)
            drawSparkle(canvas, x, y, 10f + random.nextFloat() * 16f, twinkle)
        }
        // A crescent moon, top right, with a faint halo.
        val mx = WIDTH * 0.83f
        val my = 175f
        val mr = 72f
        canvas.drawCircle(mx, my, mr * 1.9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x14FFF1C1 })
        val moon = Path().apply {
            addCircle(mx, my, mr, Path.Direction.CW)
            op(Path().apply { addCircle(mx + mr * 0.45f, my - mr * 0.3f, mr * 0.9f, Path.Direction.CW) }, Path.Op.DIFFERENCE)
        }
        canvas.drawPath(moon, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFE9A8.toInt() })
    }

    private fun blossomBackground(canvas: Canvas, random: Random) {
        fillGradient(canvas, 0xFFFFF1F6.toInt(), 0xFFFFCFDD.toInt())
        val petalColours = intArrayOf(WHITE, 0xFFFF9EBB.toInt(), 0xFFFFC2D4.toInt(), 0xFFF783AC.toInt())
        val loose = Paint(Paint.ANTI_ALIAS_FLAG)
        repeat(26) {
            loose.color = petalColours[random.nextInt(petalColours.size)]
            loose.alpha = 70 + random.nextInt(90)
            val (x, y) = edgePoint(random)
            canvas.save()
            canvas.rotate(random.nextFloat() * 180f, x, y)
            canvas.drawOval(RectF(x - 9f, y - 16f, x + 9f, y + 16f), loose)
            canvas.restore()
        }
        repeat(14) {
            val (x, y) = edgePoint(random)
            drawFlower(canvas, x, y, 26f + random.nextFloat() * 30f, petalColours[random.nextInt(petalColours.size)], random)
        }
    }

    private fun drawFlower(canvas: Canvas, cx: Float, cy: Float, size: Float, colour: Int, random: Random) {
        val petal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colour
            alpha = 215
        }
        val turn = random.nextFloat() * 72f
        for (i in 0 until 5) {
            canvas.save()
            canvas.rotate(turn + i * 72f, cx, cy)
            canvas.drawOval(RectF(cx - size * 0.32f, cy - size, cx + size * 0.32f, cy - size * 0.08f), petal)
            canvas.restore()
        }
        canvas.drawCircle(cx, cy, size * 0.22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFD43B.toInt() })
    }

    private fun neonBackground(canvas: Canvas, random: Random) {
        fillGradient(canvas, 0xFF160A2C.toInt(), 0xFF04040A.toInt())
        val pink = 0xFFFF4FD8.toInt()
        val cyan = 0xFF39FFEA.toInt()
        val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = pink
            setShadowLayer(22f, 0f, 0f, pink)
        }
        canvas.drawRoundRect(RectF(48f, 48f, WIDTH - 48f, HEIGHT - 48f), 40f, 40f, frame)
        frame.strokeWidth = 3f
        frame.color = cyan
        frame.setShadowLayer(16f, 0f, 0f, cyan)
        canvas.drawRoundRect(RectF(70f, 70f, WIDTH - 70f, HEIGHT - 70f), 30f, 30f, frame)
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        repeat(16) {
            val colour = if (random.nextBoolean()) pink else cyan
            ring.color = colour
            ring.setShadowLayer(12f, 0f, 0f, colour)
            val (x, y) = edgePoint(random)
            canvas.drawCircle(x, y, 6f + random.nextFloat() * 12f, ring)
        }
    }

    private fun partyBackground(canvas: Canvas, random: Random) {
        fillGradient(canvas, 0xFFFFF9EE.toInt(), 0xFFFFEBD2.toInt())
        val colours = intArrayOf(
            0xFFFF6A00.toInt(), 0xFF6A4CFF.toInt(), 0xFF00B8D9.toInt(),
            0xFFFF4F8B.toInt(), 0xFFFFC300.toInt(), 0xFF2ECC71.toInt()
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        repeat(150) {
            paint.color = colours[random.nextInt(colours.size)]
            paint.alpha = 170 + random.nextInt(85)
            val (x, y) = edgePoint(random)
            when (random.nextInt(3)) {
                0 -> canvas.drawCircle(x, y, 5f + random.nextFloat() * 9f, paint)
                else -> drawStreamer(canvas, x, y, random, paint)
            }
        }
    }

    // --- Text -----------------------------------------------------------------------------------

    private fun textPaint(size: Float, typeface: Typeface, color: Int) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            this.typeface = typeface
        }

    private fun textPaint(size: Float, style: TextStyle) =
        textPaint(size, style.typeface, style.color).apply {
            when {
                style.glow != null -> setShadowLayer(size * 0.28f, 0f, 0f, style.glow)
                style.shadow != null -> setShadowLayer(10f, 0f, 3f, style.shadow)
            }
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
        text: String, style: TextStyle, max: Float, min: Float, width: Int, maxLines: Int, maxHeight: Int
    ): StaticLayout {
        var size = max
        while (true) {
            val candidate = layout(text, textPaint(size, style), width, Int.MAX_VALUE)
            if ((candidate.lineCount <= maxLines && candidate.height <= maxHeight) || size <= min) {
                return if (candidate.lineCount <= maxLines) candidate
                else layout(text, textPaint(size, style), width, maxLines)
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
