package com.tekome.vcman.data

import com.tekome.vcman.domain.Rubric
import com.tekome.vcman.domain.RubricQuestion
import com.tekome.vcman.domain.RubricSection

object SampleRubrics {
    private const val CRYPTO_BENCH_ID = "crypto-bench-score"

    val cryptoBenchScore =
        Rubric(
            id = CRYPTO_BENCH_ID,
            title = "Crypto Bench Score",
            description =
                "Score the subject project against 5 sections (0-10 per question, weighted). " +
                    "Compare it to well-known benchmarks (e.g. BTC, ETH). Scale: 9-10 excellent, " +
                    "verifiable evidence beating the benchmark; 7-8 good; 5-6 average, incomplete data; " +
                    "3-4 weak or red flags; 1-2 very weak or abandoned; 0 nothing found or not verifiable. " +
                    "Do not guess: score unavailable data 0 and say it is not available in the comment.",
            sections =
                listOf(
                    section(
                        "V",
                        "V - Value",
                        question("Public whitepaper or technical document exists.", 0.6),
                        question("Whitepaper has clear technical content.", 0.6),
                        question("Working testnet or prototype exists, with real and maintained usage.", 0.6),
                        question("Mainnet is active, decentralized, and secure.", 0.6),
                        question("Token is listed on a tier-1 exchange and has real utility in its ecosystem.", 0.6),
                    ),
                    section(
                        "C",
                        "C - Community",
                        question("Founders/lead devs, validators/miners, investors, and holders are identifiable.", 0.6),
                        question(
                            "Journalists/KOLs cover the project; it has organic cultural momentum and " +
                                "resilience through bear markets.",
                            0.6,
                        ),
                        question("Governance process is clear, documented, and it is known who makes final decisions.", 0.6),
                        question("Technical and cultural mission are distinct from competitors.", 0.5),
                        question(
                            "Exchange listings: more/larger exchanges score higher.",
                            0.6,
                            guidance = "Binance/Coinbase highest, DEX-only listings lowest.",
                        ),
                    ),
                    section(
                        "M",
                        "M - Money",
                        question(
                            "Funding raised is enough for the product stage.",
                            1.0,
                            guidance =
                                "~\$1-2M is enough for a prototype/PoC, ~\$5M for a working " +
                                    "mainnet/testnet, \$10M+ for a production-ready stage.",
                        ),
                    ),
                    section(
                        "A",
                        "A - Attention & Adoption",
                        question("Dedicated comms/media, business development, and community management staff exist.", 1.0),
                    ),
                    section(
                        "N",
                        "N - Need",
                        question("The problem being solved is legitimate and the market is genuinely underserved.", 1.0),
                        question("The niche is difficult to replicate (scale, technical difficulty, timing).", 0.75),
                        question("The project has first-mover advantage and dominates its niche.", 0.75),
                    ),
                ),
            updatedAtEpochMillis = 0L,
        )

    private class SeedQuestion(
        val text: String,
        val weight: Double,
        val guidance: String,
    )

    private fun question(
        text: String,
        weight: Double,
        guidance: String = "",
    ) = SeedQuestion(text, weight, guidance)

    private fun section(
        key: String,
        name: String,
        vararg questions: SeedQuestion,
    ): RubricSection {
        val sectionId = "$CRYPTO_BENCH_ID.$key"
        return RubricSection(
            id = sectionId,
            name = name,
            questions =
                questions.mapIndexed { index, question ->
                    RubricQuestion(
                        id = "$sectionId${index + 1}",
                        text = question.text,
                        weight = question.weight,
                        guidance = question.guidance,
                    )
                },
        )
    }
}
