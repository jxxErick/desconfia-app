package br.dev.erick.scamradar.intake.extractor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import br.dev.erick.scamradar.analysis.spi.Submission;
import br.dev.erick.scamradar.analysis.spi.SubmittedFile;
import br.dev.erick.scamradar.analysis.spi.Tokenizer;
import br.dev.erick.scamradar.intake.config.OcrProperties;
import br.dev.erick.scamradar.intake.service.OcrProvider;
import br.dev.erick.scamradar.intake.service.TesseractOcrService;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/**
 * The OCR spike (T5.4): how well real prints are read, to decide between Tesseract alone and the Claude vision (Marco
 * 6). The prints stay in a private folder that never enters the repository, such as corpus-private/ocr; next to each
 * picture or PDF goes a .txt of the same name with what it really says, typed by hand. Runs only when OCR_SPIKE_DIR
 * names the folder and writes ocr-report.md into it; the console gets only the totals, since the prints are family
 * messages.
 */
class OcrSpikeTest {

    static final String FOLDER = "OCR_SPIKE_DIR";

    private static final Map<String, String> MEDIA_TYPES = Map.of(
            "png", "image/png",
            "jpg", "image/jpeg",
            "jpeg", "image/jpeg",
            "webp", "image/webp",
            "pdf", PdfExtractor.MEDIA_TYPE);
    // as PaymentEvidence finds Pix copy-and-paste codes in the text
    private static final Pattern PIX_CODE = Pattern.compile("000201.*?6304[0-9A-Fa-f]{4}");
    private static final Pattern SPACES = Pattern.compile("\\s+");

    @Test
    @EnabledIfEnvironmentVariable(named = FOLDER, matches = ".+")
    void measuresHowWellRealPrintsAreRead() throws IOException {
        Path folder = Path.of(Objects.requireNonNull(System.getenv(FOLDER)));
        // the same reader and time limit as the app (application.yml)
        var tesseract = new TesseractOcrService(new OcrProperties(true, "tesseract", "por", Duration.ofSeconds(20)));
        assertThat(tesseract.isOn())
                .as("Tesseract with the Portuguese model on this machine")
                .isTrue();

        List<Result> results =
                prints(folder).stream().map(print -> measure(print, tesseract)).toList();
        assertThat(results)
                .as("pictures or PDFs with a .txt of the same name in " + folder)
                .isNotEmpty();

        var totals = Totals.of(results);
        Files.writeString(folder.resolve("ocr-report.md"), report("Tesseract", results, totals));
        System.out.println(totals.line());
    }

    @Test
    void scoresTheReadingWithoutCountingTheLayout() {
        assertThat(accuracy("Oi mãe, troquei\nde número", "Oi mãe,  troquei de número"))
                .isEqualTo(1);
        assertThat(accuracy("Pague hoje", "Paguc hoje")).isCloseTo(0.9, within(1e-9));
        assertThat(accuracy("abc", "")).isZero();
        assertThat(accuracy("", "")).isEqualTo(1);
        assertThat(distance("kitten", "sitting")).isEqualTo(3);
    }

    @Test
    void factsAreWhatTheAppRecognizes() {
        String text = "Acesse itau-premio.com e pague 34191.79001 01043.510047\n79102.015009 1 16500000015000";

        assertThat(facts(text))
                .containsExactly("DIGITS 34191790010104351004779102015009116500000015000", "URL itau-premio.com");
    }

    private static Result measure(Print print, OcrProvider ocr) {
        long started = System.nanoTime();
        String read = new OcrExtractor(ocr)
                .extract(new Submission("", List.of(print.file())))
                .text();
        var took = Duration.ofNanos(System.nanoTime() - started);
        return new Result(print.file().name(), accuracy(print.text(), read), facts(print.text()), facts(read), took);
    }

    /** 1 − edit distance ÷ length of the real text; line breaks and spacing are layout, not reading mistakes. */
    static double accuracy(String expected, String read) {
        String want = flat(expected);
        String got = flat(read);
        if (want.isEmpty()) {
            return got.isEmpty() ? 1 : 0;
        }
        return Math.max(0, 1 - (double) distance(want, got) / want.length());
    }

    static int distance(String from, String to) {
        int[] previous = new int[to.length() + 1];
        int[] current = new int[to.length() + 1];
        for (int j = 0; j <= to.length(); j++) {
            previous[j] = j;
        }
        for (int i = 1; i <= from.length(); i++) {
            current[0] = i;
            for (int j = 1; j <= to.length(); j++) {
                int replace = previous[j - 1] + (from.charAt(i - 1) == to.charAt(j - 1) ? 0 : 1);
                current[j] = Math.min(replace, Math.min(previous[j], current[j - 1]) + 1);
            }
            int[] swap = previous;
            previous = current;
            current = swap;
        }
        return previous[to.length()];
    }

    /** Links, phones, e-mails, long numbers, amounts and Pix codes, as the detectors get them from the text. */
    static Set<String> facts(String text) {
        Set<String> facts = new TreeSet<>();
        Tokenizer.tokenize(text).forEach(token -> facts.add(token.kind() + " " + token.value()));
        Matcher pix = PIX_CODE.matcher(text);
        while (pix.find()) {
            facts.add("PIX " + pix.group());
        }
        return facts;
    }

    private static String flat(String text) {
        return SPACES.matcher(Normalizer.normalize(text, Normalizer.Form.NFC))
                .replaceAll(" ")
                .strip();
    }

    private static List<Print> prints(Path folder) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(file -> MEDIA_TYPES.containsKey(extension(file)) && Files.isRegularFile(sidecar(file)))
                    .sorted()
                    .map(OcrSpikeTest::print)
                    .toList();
        }
    }

    private static Print print(Path file) {
        try {
            var submitted = new SubmittedFile(
                    String.valueOf(file.getFileName()),
                    Objects.requireNonNull(MEDIA_TYPES.get(extension(file))),
                    Files.readAllBytes(file));
            return new Print(submitted, Files.readString(sidecar(file)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String extension(Path file) {
        String name = String.valueOf(file.getFileName());
        return name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }

    private static Path sidecar(Path file) {
        String name = String.valueOf(file.getFileName());
        return file.resolveSibling(name.substring(0, name.lastIndexOf('.')) + ".txt");
    }

    private static String report(String reader, List<Result> results, Totals totals) {
        var report = new StringBuilder();
        report.append("# Spike do OCR: ").append(reader).append("\n\n");
        report.append(
                "| Prints | Caracteres certos | Mediana | Fatos achados | Fatos inventados | Tempo por print |\n");
        report.append("|---|---|---|---|---|---|\n");
        report.append(String.format(
                Locale.ROOT,
                "| %d | %.1f%% | %.1f%% | %d de %d | %d | %.1f s |%n%n",
                totals.prints(),
                totals.meanAccuracy() * 100,
                totals.medianAccuracy() * 100,
                totals.hits(),
                totals.facts(),
                totals.invented(),
                totals.meanSeconds()));
        report.append("| Print | Caracteres certos | Fatos achados | Faltaram | Inventados | Tempo |\n");
        report.append("|---|---|---|---|---|---|\n");
        for (Result result : results) {
            report.append(String.format(
                    Locale.ROOT,
                    "| %s | %.1f%% | %d de %d | %s | %s | %.1f s |%n",
                    cell(result.name()),
                    result.accuracy() * 100,
                    result.hits(),
                    result.expected().size(),
                    cell(String.join("<br>", result.missed())),
                    cell(String.join("<br>", result.invented())),
                    result.took().toMillis() / 1000.0));
        }
        report.append("\nCaracteres certos: 1 − distância de edição ÷ tamanho do texto real, sem contar quebras de")
                .append(" linha e espaços. Fatos: links, telefones, e-mails, números longos (linha digitável, CPF...),")
                .append(" valores e códigos Pix, do jeito que os detectores os recebem. Inventado é o fato que o OCR")
                .append(" leu e o print não tem, quase sempre um dígito trocado.\n");
        return report.toString();
    }

    private static String cell(String text) {
        return text.replace("|", "/").replace("\n", " ");
    }

    private record Print(SubmittedFile file, String text) {}

    private record Result(String name, double accuracy, Set<String> expected, Set<String> found, Duration took) {

        Set<String> missed() {
            Set<String> missed = new TreeSet<>(expected);
            missed.removeAll(found);
            return missed;
        }

        Set<String> invented() {
            Set<String> invented = new TreeSet<>(found);
            invented.removeAll(expected);
            return invented;
        }

        int hits() {
            return expected.size() - missed().size();
        }
    }

    private record Totals(
            int prints,
            double meanAccuracy,
            double medianAccuracy,
            int hits,
            int facts,
            int invented,
            double meanSeconds) {

        static Totals of(List<Result> results) {
            List<Double> accuracies = results.stream()
                    .map(Result::accuracy)
                    .sorted(Comparator.naturalOrder())
                    .toList();
            int middle = accuracies.size() / 2;
            double median = accuracies.size() % 2 == 1
                    ? accuracies.get(middle)
                    : (accuracies.get(middle - 1) + accuracies.get(middle)) / 2;
            return new Totals(
                    results.size(),
                    accuracies.stream()
                            .mapToDouble(Double::doubleValue)
                            .average()
                            .orElse(0),
                    median,
                    results.stream().mapToInt(Result::hits).sum(),
                    results.stream()
                            .mapToInt(result -> result.expected().size())
                            .sum(),
                    results.stream()
                            .mapToInt(result -> result.invented().size())
                            .sum(),
                    results.stream()
                                    .mapToLong(result -> result.took().toMillis())
                                    .average()
                                    .orElse(0)
                            / 1000.0);
        }

        String line() {
            return String.format(
                    Locale.ROOT,
                    "OCR spike: %d prints, %.1f%% of the characters right (median %.1f%%), %d of %d facts found,"
                            + " %d invented, %.1f s per print",
                    prints,
                    meanAccuracy * 100,
                    medianAccuracy * 100,
                    hits,
                    facts,
                    invented,
                    meanSeconds);
        }
    }
}
