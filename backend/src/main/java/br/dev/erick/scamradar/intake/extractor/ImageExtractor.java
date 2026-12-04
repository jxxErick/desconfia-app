package br.dev.erick.scamradar.intake.extractor;

import br.dev.erick.scamradar.analysis.spi.ContentExtractor;
import br.dev.erick.scamradar.analysis.spi.DecodedCode;
import br.dev.erick.scamradar.analysis.spi.Extraction;
import br.dev.erick.scamradar.analysis.spi.Submission;
import br.dev.erick.scamradar.analysis.spi.SubmittedFile;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.imageio.ImageIO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Prints and photos (RF02, RF03): QR codes (Pix, links) and boleto bars become codes of the evidence. */
@Component
@Order(2)
public class ImageExtractor implements ContentExtractor {

    private static final Logger log = LoggerFactory.getLogger(ImageExtractor.class);
    private static final String IMAGE = "image/";

    public ImageExtractor() {
        // inside Spring Boot's jar ImageIO only sees the WebP reader after a scan; no temp files for pictures
        ImageIO.scanForPlugins();
        ImageIO.setUseCache(false);
    }

    @Override
    public boolean supports(Submission submission) {
        return submission.files().stream().anyMatch(ImageExtractor::isImage);
    }

    @Override
    public Extraction extract(Submission submission) {
        var codes = new ArrayList<DecodedCode>();
        for (SubmittedFile file : submission.files()) {
            if (isImage(file)) {
                codes.addAll(codesOf(file));
            }
        }
        return new Extraction("", codes);
    }

    @Override
    public Optional<String> problemWith(SubmittedFile file) {
        if (!isImage(file)) {
            return Optional.empty();
        }
        Optional<Pictures.Size> size = Pictures.sizeOf(file.bytes());
        if (size.isEmpty()) {
            return Optional.of("Não consegui abrir a imagem \"" + file.name()
                    + "\": ela pode estar danificada. Tire o print de novo e mande outra vez.");
        }
        if (size.get().pixels() > Pictures.MAX_PIXELS) {
            return Optional.of("A imagem \"" + file.name()
                    + "\" é grande demais. Mande um print da tela ou uma foto em tamanho normal.");
        }
        return Optional.empty();
    }

    static boolean isImage(SubmittedFile file) {
        return file.mediaType().startsWith(IMAGE);
    }

    private static List<DecodedCode> codesOf(SubmittedFile file) {
        try {
            return CodeReader.read(Pictures.read(file.bytes()));
        } catch (IOException | RuntimeException e) {
            log.warn("Could not read a picture: {}", e.getClass().getSimpleName());
            return List.of();
        }
    }
}
