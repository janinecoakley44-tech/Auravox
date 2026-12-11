package com.example.ai

/**
 * Multi-layer Anti-Looping Guard:
 * - Prevents streamed sentence repetition inside a single turn.
 * - Detects near-duplicate or circular memory synthesis.
 * - Guards against repetitive back-to-back assistant replies.
 */
object AntiLoopGuard {

    private val NON_ALPHANUMERIC_REGEX = Regex("[^a-z0-9\\s]")
    private val WHITESPACE_REGEX = Regex("\\s+")

    fun normalize(text: String): String {
        return text.lowercase()
            .replace(NON_ALPHANUMERIC_REGEX, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
    }

    fun tokenSimilarity(a: String, b: String): Double {
        val tokensA = normalize(a).split(' ').filter { it.length > 2 }.toSet()
        val tokensB = normalize(b).split(' ').filter { it.length > 2 }.toSet()
        if (tokensA.isEmpty() || tokensB.isEmpty()) return 0.0
        val intersection = tokensA.intersect(tokensB).size.toDouble()
        val union = tokensA.union(tokensB).size.toDouble()
        return if (union == 0.0) 0.0 else intersection / union
    }

    /**
     * Tracks emitted sentences in a turn and returns true if [candidateSentence]
     * is repeating an earlier sentence or stuck in a phrase loop.
     */
    class TurnLoopTracker(private val maxSentencesPerTurn: Int = 10) {
        private val seenNormalized = mutableListOf<String>()
        private var consecutiveRepeatCount = 0

        fun shouldSkipOrBreak(candidateSentence: String): LoopDecision {
            if (seenNormalized.size >= maxSentencesPerTurn) {
                return LoopDecision.BREAK_LOOP
            }
            val norm = normalize(candidateSentence)
            if (norm.isEmpty()) return LoopDecision.SKIP_SENTENCE

            val isDuplicate = seenNormalized.any { prev ->
                prev == norm || (norm.length >= 18 && tokenSimilarity(prev, norm) >= 0.78)
            }

            return if (isDuplicate) {
                consecutiveRepeatCount++
                if (consecutiveRepeatCount >= 2) {
                    LoopDecision.BREAK_LOOP
                } else {
                    LoopDecision.SKIP_SENTENCE
                }
            } else {
                consecutiveRepeatCount = 0
                seenNormalized.add(norm)
                LoopDecision.ACCEPT
            }
        }
    }

    enum class LoopDecision {
        ACCEPT,
        SKIP_SENTENCE,
        BREAK_LOOP
    }

    fun isDuplicateMemory(candidateFact: String, existingFacts: List<String>): Boolean {
        val normCandidate = normalize(candidateFact)
        if (normCandidate.length < 6) return true
        return existingFacts.any { existing ->
            val normExisting = normalize(existing)
            normExisting == normCandidate ||
                normExisting.contains(normCandidate) ||
                normCandidate.contains(normExisting) ||
                tokenSimilarity(normExisting, normCandidate) >= 0.55
        }
    }
}
