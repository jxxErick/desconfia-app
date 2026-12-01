package br.dev.erick.scamradar.payment.service;

import br.dev.erick.scamradar.payment.model.Bank;
import br.dev.erick.scamradar.payment.parser.ParticipantsCsv;
import br.dev.erick.scamradar.shared.service.FileStorageService;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Bank names by COMPE code (RF15). Starts from the copy kept on the files volume (refreshed weekly) or, on the first
 * run, from the copy shipped in the jar, so it works offline.
 */
@Service
public class BankService {

    static final String STORED_COPY = "bcb/ParticipantesSTR.csv";
    private static final String SHIPPED_COPY = "/bcb/ParticipantesSTR.csv";
    private static final Logger log = LoggerFactory.getLogger(BankService.class);

    private final FileStorageService files;
    private volatile Map<String, Bank> byCode;

    public BankService(FileStorageService files) {
        this.files = files;
        this.byCode = index(initialBanks());
    }

    public Optional<Bank> byCode(String code) {
        return Optional.ofNullable(byCode.get(code));
    }

    public Optional<String> nameOf(String code) {
        return byCode(code).map(Bank::fullName);
    }

    public int size() {
        return byCode.size();
    }

    /** Swaps the whole list at once and keeps a copy for the next start. */
    public void replace(String csv) {
        List<Bank> banks = ParticipantsCsv.parse(csv);
        byCode = index(banks);
        files.write(STORED_COPY, csv.getBytes(StandardCharsets.UTF_8));
        log.info("Bank list refreshed: {} banks", banks.size());
    }

    private List<Bank> initialBanks() {
        if (files.exists(STORED_COPY)) {
            return ParticipantsCsv.parse(new String(files.read(STORED_COPY), StandardCharsets.UTF_8));
        }
        try (InputStream shipped = BankService.class.getResourceAsStream(SHIPPED_COPY)) {
            if (shipped == null) {
                throw new IllegalStateException("missing " + SHIPPED_COPY);
            }
            return ParticipantsCsv.parse(new String(shipped.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Map<String, Bank> index(List<Bank> banks) {
        return banks.stream().collect(Collectors.toUnmodifiableMap(Bank::code, Function.identity(), (a, b) -> a));
    }
}
