package br.dev.erick.scamradar.identity.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class InviteTokenTest {

    @Test
    void isRandomAndSafeForALink() {
        var first = InviteToken.generate();
        var second = InviteToken.generate();

        assertThat(first.value()).isNotEqualTo(second.value()).hasSize(43).matches("[A-Za-z0-9_-]+");
    }

    @Test
    void keepsOnlyTheHash() {
        var token = InviteToken.generate();

        assertThat(token.hash()).isEqualTo(InviteToken.hashOf(token.value())).hasSize(64);
        assertThat(token.toString()).doesNotContain(token.value());
    }
}
