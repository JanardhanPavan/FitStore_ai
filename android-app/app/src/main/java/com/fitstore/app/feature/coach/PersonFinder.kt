package com.fitstore.app.feature.coach

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import com.fitstore.app.core.domain.PersonBox
import com.fitstore.app.core.domain.PersonDecoder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.tensorflow.lite.Interpreter

/** Looks for people in a camera picture, on the phone. Use it from one thread only. */
class PersonFinder(context: Context) : AutoCloseable {
    private val network: Interpreter
    private val scoresAt: Int
    private val boxesAt: Int
    private val side = PersonDecoder.INPUT
    private val square = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(square)
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val pixels = IntArray(side * side)
    private val input = direct(side * side * 3)
    private val scores = direct(PersonDecoder.count * PersonDecoder.LABELS * 4)
    private val boxes = direct(PersonDecoder.count * 4 * 4)

    init {
        val model = context.assets.open("person_detector.tflite").use { it.readBytes() }
        network = Interpreter(direct(model.size).apply { put(model); rewind() }, Interpreter.Options().setNumThreads(2))
        scoresAt = (0 until network.outputTensorCount).first { network.getOutputTensor(it).shape().last() == PersonDecoder.LABELS }
        boxesAt = (0 until network.outputTensorCount).first { network.getOutputTensor(it).shape().last() == 4 }
    }

    /** [turn] is how many degrees the picture must rotate clockwise to stand upright. */
    fun find(picture: Bitmap, turn: Int): List<PersonBox> {
        val sideways = turn == 90 || turn == 270
        val w = (if (sideways) picture.height else picture.width).toFloat()
        val h = (if (sideways) picture.width else picture.height).toFloat()
        canvas.drawBitmap(
            picture,
            Matrix().apply {
                postTranslate(-picture.width / 2f, -picture.height / 2f)
                postRotate(turn.toFloat())
                postTranslate(w / 2, h / 2)
                postScale(side / w, side / h)
            },
            paint,
        )
        square.getPixels(pixels, 0, side, 0, 0, side, side)
        input.rewind()
        for (p in pixels) {
            input.put((p shr 16).toByte())
            input.put((p shr 8).toByte())
            input.put(p.toByte())
        }
        input.rewind()
        scores.rewind()
        boxes.rewind()
        network.runForMultipleInputsOutputs(arrayOf<Any>(input), mapOf(scoresAt to scores, boxesAt to boxes))
        // Label 0 is "person".
        return PersonDecoder.decode({ scores.getFloat(it * PersonDecoder.LABELS * 4) }, { i, k -> boxes.getFloat((i * 4 + k) * 4) }, aspect = w / h)
    }

    override fun close() = network.close()

    private fun direct(bytes: Int) = ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder())
}
