package br.dev.erick.scamradar.testing;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.type.TypeReference;
import tools.jackson.dataformat.yaml.YAMLMapper;

/** The labeled messages of src/test/resources/corpus/messages.yml (synthetic, see the file header). */
public final class Corpus {

    private static final List<Message> MESSAGES = load();

    private Corpus() {}

    /** One labeled message; {@code type} is the scam type expected for scams. */
    public record Message(boolean scam, @Nullable String type, String text) {}

    public static List<Message> messages() {
        return MESSAGES;
    }

    /** For {@code @MethodSource("br.dev.erick.scamradar.testing.Corpus#allMessages")}. */
    public static Stream<String> allMessages() {
        return MESSAGES.stream().map(Message::text);
    }

    public static Stream<String> scams() {
        return MESSAGES.stream().filter(Message::scam).map(Message::text);
    }

    public static Stream<String> legitimate() {
        return MESSAGES.stream().filter(message -> !message.scam()).map(Message::text);
    }

    private static List<Message> load() {
        try (InputStream yaml = Corpus.class.getResourceAsStream("/corpus/messages.yml")) {
            if (yaml == null) {
                throw new IllegalStateException("missing corpus/messages.yml");
            }
            return List.copyOf(YAMLMapper.builder().build().readValue(yaml, new TypeReference<List<Message>>() {}));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
