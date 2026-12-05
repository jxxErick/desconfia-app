package br.dev.erick.scamradar.ai;

import br.dev.erick.scamradar.ai.model.AiQuestion;
import br.dev.erick.scamradar.ai.service.AiCallException;
import br.dev.erick.scamradar.ai.service.AiClient;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Plays Claude in tests: answers from a function of the text it was sent, and keeps every question. */
public final class FakeAi implements AiClient {

    private static final Pattern BETWEEN_TAGS = Pattern.compile("(?s)<(message_[0-9a-f]+)>\\n(.*)\\n</\\1>$");

    public final List<AiQuestion> asked = new ArrayList<>();
    private boolean ready = true;
    private Function<String, Object> answer = text -> {
        throw new AiCallException("sem resposta combinada");
    };

    public FakeAi answering(Function<String, Object> answer) {
        this.answer = answer;
        return this;
    }

    public FakeAi notReady() {
        this.ready = false;
        return this;
    }

    @Override
    public boolean ready() {
        return ready;
    }

    @Override
    public <T> T ask(AiQuestion question, Class<T> answerType) {
        asked.add(question);
        return answerType.cast(answer.apply(sentText(question)));
    }

    /** The text between the random tags, exactly as it would leave home. */
    public static String sentText(AiQuestion question) {
        Matcher found = BETWEEN_TAGS.matcher(question.message());
        if (!found.find()) {
            throw new IllegalStateException("the message is not between tags");
        }
        return found.group(2);
    }
}
