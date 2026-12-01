package br.dev.erick.scamradar.shared.text;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TextNormalizerTest {

    @Test
    void foldsCaseAccentsAndSpaces() {
        assertThat(TextNormalizer.normalize("  Olá,   MÃE!\n Tô  aqui ")).isEqualTo("ola, mae! to aqui");
    }

    @Test
    void dropsInvisibleCharactersUsedToDodgeFilters() {
        assertThat(TextNormalizer.normalize("p​i­x﻿")).isEqualTo("pix");
    }

    @Test
    void treatsNonBreakingSpaceAsSpace() {
        assertThat(TextNormalizer.normalize("R$ 150,00")).isEqualTo("r$ 150,00");
    }

    @Test
    void mapsFoldedRangesBackToTheOriginalText() {
        String original = "Oi  MÃE 🙏, troquei de número";
        NormalizedText folded = TextNormalizer.normalizeWithOffsets(original);
        int start = folded.value().indexOf("numero");
        int end = start + "numero".length();

        assertThat(original.substring(folded.originalStart(start), folded.originalEnd(end)))
                .isEqualTo("número");
    }

    @Test
    void keepsEmojiWhole() {
        String original = "ok 🙏 pix";
        NormalizedText folded = TextNormalizer.normalizeWithOffsets(original);
        int start = folded.value().indexOf("🙏");

        assertThat(original.substring(folded.originalStart(start), folded.originalEnd(start + 2)))
                .isEqualTo("🙏");
    }

    @Test
    void handlesEmptyText() {
        NormalizedText folded = TextNormalizer.normalizeWithOffsets("   ");

        assertThat(folded.value()).isEmpty();
        assertThat(folded.originalEnd(0)).isZero();
    }
}
