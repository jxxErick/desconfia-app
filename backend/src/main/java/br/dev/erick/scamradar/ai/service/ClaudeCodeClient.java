package br.dev.erick.scamradar.ai.service;

import br.dev.erick.scamradar.ai.config.AiProperties;
import br.dev.erick.scamradar.ai.model.AiQuestion;
import br.dev.erick.scamradar.ai.model.Command;
import br.dev.erick.scamradar.ai.model.CommandResult;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.resilience.annotation.ConcurrencyLimit;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Claude through the official Claude Code CLI ({@code claude -p}), the same scheme as the Finanças app: no tools, no
 * settings, no saved session, and an answer that must follow a JSON schema. Signed in with the owner's subscription
 * token or, when there is one, an API key. One call at a time (the next waits its turn), with a daily limit.
 */
@Component
public class ClaudeCodeClient implements AiClient {

    static final String TOKEN_VARIABLE = "CLAUDE_CODE_OAUTH_TOKEN";
    static final String API_KEY_VARIABLE = "ANTHROPIC_API_KEY";
    // the CLI prefers an API key (even an empty one) to the token, so every credential is set on purpose
    static final Set<String> CREDENTIALS = Set.of(TOKEN_VARIABLE, API_KEY_VARIABLE, "ANTHROPIC_AUTH_TOKEN");

    private static final Logger log = LoggerFactory.getLogger(ClaudeCodeClient.class);
    private static final int UNAUTHORIZED = 401;

    private final AiProperties properties;
    private final AiSettingsService settings;
    private final DailyQuota quota;
    private final CommandRunner runner;
    private final JsonMapper json;

    public ClaudeCodeClient(
            AiProperties properties,
            AiSettingsService settings,
            DailyQuota quota,
            CommandRunner runner,
            JsonMapper json) {
        this.properties = properties;
        this.settings = settings;
        this.quota = quota;
        this.runner = runner;
        this.json = json;
    }

    @Override
    public boolean ready() {
        return properties.configured() && settings.enabled() && quota.hasRoom();
    }

    @Override
    @ConcurrencyLimit(1)
    public <T> T ask(AiQuestion question, Class<T> answerType) {
        if (!properties.configured()) {
            throw new AiCallException("A IA não está configurada: falta o token do Claude Code no .env.");
        }
        if (!quota.tryTake()) {
            throw new AiCallException("A IA já fez as " + quota.limit() + " consultas de hoje.");
        }
        long started = System.nanoTime();
        CommandResult result = runner.run(command(question));
        T answer = answer(result, answerType);
        log.info(
                "AI answered in {} ms",
                Duration.ofNanos(System.nanoTime() - started).toMillis());
        return answer;
    }

    Command command(AiQuestion question) {
        List<String> arguments = List.of(
                properties.command(),
                "-p",
                "--model",
                properties.model(),
                "--effort",
                question.effort().cliValue(),
                "--output-format",
                "json",
                "--json-schema",
                question.schema(),
                "--system-prompt",
                question.system(),
                "--tools",
                "",
                "--setting-sources",
                "",
                "--strict-mcp-config",
                "--disable-slash-commands",
                "--no-session-persistence");
        return new Command(arguments, environment(), CREDENTIALS, question.message(), properties.timeout());
    }

    private Map<String, String> environment() {
        String variable = properties.usesApiKey() ? API_KEY_VARIABLE : TOKEN_VARIABLE;
        String credential = properties.usesApiKey() ? properties.apiKey() : properties.token();
        return Map.of(
                variable,
                credential.strip(),
                "CLAUDE_CODE_DISABLE_NONESSENTIAL_TRAFFIC",
                "1",
                "DISABLE_AUTOUPDATER",
                "1");
    }

    /** The CLI's JSON result: {@code structured_output} when it worked, an error flag and status otherwise. */
    <T> T answer(CommandResult result, Class<T> answerType) {
        if (result.stdout().isBlank()) {
            log.warn("AI gave no answer (exit code {})", result.exitCode());
            throw new AiCallException("O Claude Code não respondeu (código " + result.exitCode() + ").");
        }
        JsonNode root = readTree(result);
        if (root.path("api_error_status").asInt(0) == UNAUTHORIZED) {
            log.warn("AI refused the credentials");
            throw new AiCallException(
                    "Token do Claude Code inválido ou vencido: rode \"claude setup-token\" de novo e troque no .env.");
        }
        JsonNode structured = root.path("structured_output");
        if (root.path("is_error").asBoolean(false) || structured.isMissingNode() || structured.isNull()) {
            String subtype = root.path("subtype").asString("unknown");
            log.warn("AI answered without the structured output ({}, exit code {})", subtype, result.exitCode());
            throw new AiCallException("O Claude Code não deu a resposta pedida (" + subtype + ").");
        }
        try {
            return json.treeToValue(structured, answerType);
        } catch (JacksonException e) {
            throw new AiCallException("A resposta da IA veio fora do formato combinado.");
        }
    }

    private JsonNode readTree(CommandResult result) {
        try {
            return json.readTree(result.stdout());
        } catch (JacksonException e) {
            log.warn("AI answer is not JSON (exit code {})", result.exitCode());
            throw new AiCallException("Resposta do Claude Code ilegível (código " + result.exitCode() + ").");
        }
    }
}
