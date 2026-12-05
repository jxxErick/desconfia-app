package br.dev.erick.scamradar.ai.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Claude through the official Claude Code CLI (docs/02-design.md §9). Empty token and key = no AI.
 *
 * @param token the owner's subscription token, from "claude setup-token" (CLAUDE_CODE_OAUTH_TOKEN)
 * @param apiKey an API key, billed per use; wins over the token when both are there (ANTHROPIC_API_KEY)
 * @param command the Claude Code program
 * @param model the Claude model
 * @param timeout per call
 * @param dailyLimit calls per day (an analysis takes one or two), so a loop can't use up the subscription
 */
@Validated
@ConfigurationProperties("scamradar.ai")
public record AiProperties(
        String token,
        String apiKey,
        @NotBlank String command,
        @NotBlank String model,
        @NotNull Duration timeout,
        @Min(1) int dailyLimit) {

    public boolean configured() {
        return !token.isBlank() || !apiKey.isBlank();
    }

    public boolean usesApiKey() {
        return !apiKey.isBlank();
    }

    /** Never prints the token or the key. */
    @Override
    public String toString() {
        return "AiProperties[configured=" + configured() + ", command=" + command + ", model=" + model + ", timeout="
                + timeout + ", dailyLimit=" + dailyLimit + "]";
    }
}
