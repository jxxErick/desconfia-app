package br.dev.erick.scamradar.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import br.dev.erick.scamradar.ai.config.AiProperties;
import br.dev.erick.scamradar.ai.model.AiEffort;
import br.dev.erick.scamradar.ai.model.AiQuestion;
import br.dev.erick.scamradar.ai.model.Command;
import br.dev.erick.scamradar.ai.model.CommandResult;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class ClaudeCodeClientTest {

    private static final AiQuestion QUESTION =
            new AiQuestion("You read messages.", "{\"type\":\"object\"}", "<message_x>oi</message_x>", AiEffort.MEDIUM);
    private static final String ANSWER =
            "{\"type\":\"result\",\"subtype\":\"success\",\"is_error\":false,\"result\":\"\","
                    + "\"structured_output\":{\"word\":\"oi\",\"count\":2}}";

    private final AiSettingsService settings = mock(AiSettingsService.class);
    private final FakeRunner runner = new FakeRunner();

    record Answer(String word, int count) {}

    @BeforeEach
    void switchedOn() {
        when(settings.enabled()).thenReturn(true);
    }

    @Test
    void runsTheCliWithNoToolsNoSettingsAndNoSavedSession() {
        runner.answer(ANSWER);

        client(properties("token-123", "", 50)).ask(QUESTION, Answer.class);

        Command command = runner.last();
        assertThat(command.arguments())
                .startsWith("claude", "-p", "--model", "claude-opus-5-5", "--effort", "medium")
                .containsSubsequence("--output-format", "json")
                .containsSubsequence("--json-schema", "{\"type\":\"object\"}")
                .containsSubsequence("--system-prompt", "You read messages.")
                .containsSubsequence("--tools", "")
                .containsSubsequence("--setting-sources", "")
                .contains("--strict-mcp-config", "--disable-slash-commands", "--no-session-persistence");
        // the message goes by the standard input, never as an argument (arguments show up in the process list)
        assertThat(command.arguments()).doesNotContain(QUESTION.message());
        assertThat(command.input()).isEqualTo(QUESTION.message());
        assertThat(command.timeout()).isEqualTo(Duration.ofSeconds(60));
    }

    @Test
    void signsInWithTheSubscriptionTokenAndHidesEveryOtherCredential() {
        runner.answer(ANSWER);

        client(properties(" token-123 ", "", 50)).ask(QUESTION, Answer.class);

        Command command = runner.last();
        assertThat(command.environment())
                .containsEntry("CLAUDE_CODE_OAUTH_TOKEN", "token-123")
                .containsEntry("CLAUDE_CODE_DISABLE_NONESSENTIAL_TRAFFIC", "1")
                .doesNotContainKey("ANTHROPIC_API_KEY");
        assertThat(command.removedVariables())
                .contains("ANTHROPIC_API_KEY", "ANTHROPIC_AUTH_TOKEN", "CLAUDE_CODE_OAUTH_TOKEN");
    }

    @Test
    void prefersTheApiKeyWhenThereIsOne() {
        runner.answer(ANSWER);

        client(properties("token-123", "key-456", 50)).ask(QUESTION, Answer.class);

        assertThat(runner.last().environment())
                .containsEntry("ANTHROPIC_API_KEY", "key-456")
                .doesNotContainKey("CLAUDE_CODE_OAUTH_TOKEN");
    }

    @Test
    void readsTheStructuredAnswer() {
        runner.answer(ANSWER);

        Answer answer = client(properties("token-123", "", 50)).ask(QUESTION, Answer.class);

        assertThat(answer).isEqualTo(new Answer("oi", 2));
    }

    @Test
    void tellsTheOwnerToRenewAnExpiredToken() {
        runner.answer("{\"type\":\"result\",\"is_error\":true,\"api_error_status\":401,\"result\":\"Invalid\"}");

        assertThatThrownBy(() -> client(properties("old", "", 50)).ask(QUESTION, Answer.class))
                .isInstanceOf(AiCallException.class)
                .hasMessageContaining("claude setup-token");
    }

    @Test
    void failsWhenTheAnswerDoesNotFollowTheSchema() {
        runner.answer("{\"type\":\"result\",\"subtype\":\"error_max_structured_output_retries\",\"is_error\":true}");

        assertThatThrownBy(() -> client(properties("token-123", "", 50)).ask(QUESTION, Answer.class))
                .isInstanceOf(AiCallException.class)
                .hasMessageContaining("error_max_structured_output_retries");
    }

    @Test
    void failsOnAnswersThatAreEmptyBrokenOrOfAnotherShape() {
        var client = client(properties("token-123", "", 50));

        runner.answer("");
        assertThatThrownBy(() -> client.ask(QUESTION, Answer.class)).isInstanceOf(AiCallException.class);
        runner.answer("not json");
        assertThatThrownBy(() -> client.ask(QUESTION, Answer.class)).isInstanceOf(AiCallException.class);
        runner.answer("{\"is_error\":false,\"structured_output\":{\"word\":[1,2]}}");
        assertThatThrownBy(() -> client.ask(QUESTION, Answer.class))
                .isInstanceOf(AiCallException.class)
                .hasMessageContaining("fora do formato");
    }

    @Test
    void stopsAtTheDailyLimitWithoutCallingAgain() {
        var client = client(properties("token-123", "", 2));
        runner.answer(ANSWER);

        client.ask(QUESTION, Answer.class);
        client.ask(QUESTION, Answer.class);

        assertThat(client.ready()).isFalse();
        assertThatThrownBy(() -> client.ask(QUESTION, Answer.class))
                .isInstanceOf(AiCallException.class)
                .hasMessageContaining("2 consultas de hoje");
        assertThat(runner.calls).hasSize(2);
    }

    @Test
    void isReadyOnlyWithCredentialsAndTheSwitchOn() {
        assertThat(client(properties("", "", 50)).ready()).isFalse();
        assertThat(client(properties("token-123", "", 50)).ready()).isTrue();

        when(settings.enabled()).thenReturn(false);

        assertThat(client(properties("token-123", "", 50)).ready()).isFalse();
    }

    @Test
    void neverCallsWithoutCredentials() {
        assertThatThrownBy(() -> client(properties("", "", 50)).ask(QUESTION, Answer.class))
                .isInstanceOf(AiCallException.class)
                .hasMessageContaining("não está configurada");
        assertThat(runner.calls).isEmpty();
    }

    @Test
    void neverPrintsTheTokenOrTheKey() {
        assertThat(properties("token-123", "key-456", 50).toString())
                .doesNotContain("token-123", "key-456")
                .contains("configured=true");
    }

    private ClaudeCodeClient client(AiProperties properties) {
        return new ClaudeCodeClient(
                properties,
                settings,
                new DailyQuota(Clock.systemDefaultZone(), properties),
                runner,
                JsonMapper.builder().build());
    }

    static AiProperties properties(String token, String apiKey, int dailyLimit) {
        return new AiProperties(token, apiKey, "claude", "claude-opus-5-5", Duration.ofSeconds(60), dailyLimit);
    }

    /** Answers with a fixed CLI output and keeps what it was asked to run. */
    static final class FakeRunner implements CommandRunner {

        final List<Command> calls = new ArrayList<>();
        private String stdout = "";

        void answer(String stdout) {
            this.stdout = stdout;
        }

        Command last() {
            return calls.getLast();
        }

        @Override
        public CommandResult run(Command command) {
            calls.add(command);
            return new CommandResult(0, stdout, "");
        }
    }
}
