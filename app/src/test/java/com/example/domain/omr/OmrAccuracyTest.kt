package com.example.domain.omr

import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import kotlin.random.Random

/**
 * OMR aniqligini o'lchash: namunaviy to'ldirilgan blankalar yaratilib, skaner
 * ularni qanchalik to'g'ri o'qishi hisoblanadi. Natija test chiqishida chiqadi.
 *
 * Bu haqiqiy kamera rasmlari o'rnini bosmaydi, faqat algoritm barqarorligini
 * nazorat qiladi.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OmrAccuracyTest {

    @Test
    fun sampleSheetsAreReadWithHighAccuracy() {
        val options = listOf("A", "B", "C", "D")
        val questionCount = 30
        val sheets = 30
        val rnd = Random(42)

        var correct = 0
        var total = 0
        var uncertain = 0

        repeat(sheets) { sheetIdx ->
            val answers = List(questionCount) { options[rnd.nextInt(options.size)] }
            val bitmap = OmrProcessor.generateSampleFilledBitmap(
                questionCount = questionCount,
                optionCount = 4,
                selectedAnswers = answers
            )
            val result = OmrProcessor.processBitmap(
                bitmap = bitmap,
                questionCount = questionCount,
                optionCount = 4
            )
            result.detections.forEachIndexed { i, det ->
                total++
                if (det.uncertain) uncertain++
                if (det.detectedOption == answers.getOrNull(i)) correct++
            }
            check(result.detections.size == questionCount) {
                "Sheet $sheetIdx: ${result.detections.size} ta savol o'qildi, $questionCount kutilgan edi"
            }
        }

        val accuracy = if (total == 0) 0.0 else correct.toDouble() / total
        println(
            "OMR_ACCURACY: to'g'ri=$correct/$total (${"%.2f".format(accuracy * 100)}%), " +
                "noaniq=$uncertain"
        )
        assertTrue("OMR aniqligi past: ${"%.2f".format(accuracy * 100)}%", accuracy >= 0.90)
    }
}
