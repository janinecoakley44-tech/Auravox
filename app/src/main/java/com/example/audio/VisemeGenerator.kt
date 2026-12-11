package com.example.audio

import com.example.model.SpeechChunkPayload
import com.example.model.VisemeFrame
import com.example.model.VisemeType
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

object VisemeGenerator {

    fun buildSpeechChunk(sentence: String, speechRate: Float): SpeechChunkPayload {
        val clean = sentence.trim()
        val rate = speechRate.coerceIn(0.6f, 1.8f)
        val baseStepSec = 0.068 / rate
        val frames = mutableListOf<VisemeFrame>()

        var t = 0.0
        var i = 0
        while (i < clean.length) {
            val ch = clean[i].lowercaseChar()
            val next = if (i + 1 < clean.length) clean[i + 1].lowercaseChar() else ' '
            val digraph = "$ch$next"

            val (viseme, weight, stepMult, advance) = when {
                ch == ' ' -> Quad(VisemeType.REST, 0.12f, 0.7f, 1)
                ch == ',' || ch == ';' -> Quad(VisemeType.REST, 0.05f, 2.0f, 1)
                ch == '.' || ch == '!' || ch == '?' -> Quad(VisemeType.REST, 0.0f, 2.8f, 1)
                digraph == "oo" || digraph == "ou" || digraph == "ow" ->
                    Quad(VisemeType.OO, 0.88f, 1.35f, 2)
                digraph == "ee" || digraph == "ea" || digraph == "ie" ->
                    Quad(VisemeType.EE, 0.86f, 1.3f, 2)
                digraph == "oa" || digraph == "oh" ->
                    Quad(VisemeType.OH, 0.90f, 1.3f, 2)
                digraph == "ph" ->
                    Quad(VisemeType.FV, 0.80f, 1.0f, 2)
                digraph == "th" || digraph == "sh" || digraph == "ch" ->
                    Quad(VisemeType.IH, 0.72f, 1.1f, 2)
                ch == 'a' -> Quad(VisemeType.AA, 0.92f, 1.2f, 1)
                ch == 'e' -> Quad(VisemeType.EE, 0.78f, 1.05f, 1)
                ch == 'i' || ch == 'y' -> Quad(VisemeType.IH, 0.76f, 1.0f, 1)
                ch == 'o' -> Quad(VisemeType.OH, 0.88f, 1.2f, 1)
                ch == 'u' || ch == 'w' || ch == 'q' -> Quad(VisemeType.OO, 0.82f, 1.05f, 1)
                ch == 'f' || ch == 'v' -> Quad(VisemeType.FV, 0.78f, 0.95f, 1)
                ch == 'm' || ch == 'b' || ch == 'p' -> Quad(VisemeType.MBP, 0.94f, 0.95f, 1)
                ch == 'l' || ch == 'r' || ch == 'n' || ch == 'd' || ch == 't' ->
                    Quad(VisemeType.L, 0.68f, 0.85f, 1)
                ch.isLetter() -> Quad(VisemeType.IH, 0.56f, 0.82f, 1)
                else -> Quad(VisemeType.REST, 0.08f, 0.5f, 1)
            }

            // Avoid redundant identical consecutive rest frames
            val prev = frames.lastOrNull()
            if (prev == null || prev.viseme != viseme || viseme != VisemeType.REST) {
                frames.add(
                    VisemeFrame(
                        t = (t * 1000.0).roundToInt() / 1000.0,
                        viseme = viseme,
                        weight = weight,
                        charOffset = i
                    )
                )
            }

            t += baseStepSec * stepMult
            i += advance
        }

        val totalDuration = max(0.35, t)
        frames.add(
            VisemeFrame(
                t = (totalDuration * 1000.0).roundToInt() / 1000.0,
                viseme = VisemeType.REST,
                weight = 0.0f,
                charOffset = clean.length
            )
        )

        // 16kHz 16-bit mono PCM byte estimate for telemetry payload parity
        val estimatedPcmBytes = (totalDuration * 16_000 * 2).roundToInt()

        return SpeechChunkPayload(
            id = UUID.randomUUID().toString(),
            text = clean,
            audioByteCount = estimatedPcmBytes,
            estimatedDurationSec = (totalDuration * 100.0).roundToInt() / 100.0,
            visemes = frames
        )
    }

    private data class Quad(
        val viseme: VisemeType,
        val weight: Float,
        val stepMult: Float,
        val advance: Int
    )
}
