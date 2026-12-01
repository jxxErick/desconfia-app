package br.dev.erick.scamradar.payment.service;

import br.dev.erick.scamradar.payment.dto.PixXray;
import br.dev.erick.scamradar.payment.model.BrCode;
import br.dev.erick.scamradar.payment.model.PixKey;
import br.dev.erick.scamradar.payment.parser.BrCodeParser;
import br.dev.erick.scamradar.shared.exception.BusinessException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** The Pix x-ray (RF19): who really gets the money. A dynamic code's URL is never opened. */
@Service
public class PixService {

    private static final String NO_TXID = "***";

    /** The x-ray of a pasted "Pix copia e cola". */
    public PixXray inspect(String pasted) {
        return BrCodeParser.parse(pasted)
                .map(this::inspect)
                .orElseThrow(() -> new BusinessException(
                        "Isso não parece um Pix copia e cola: o código começa com 000201 e tem br.gov.bcb.pix."));
    }

    public PixXray inspect(BrCode code) {
        Optional<PixKey> key = code.key() == null ? Optional.empty() : PixKey.parse(code.key());
        BigDecimal amount = code.amountValue();
        return new PixXray(
                code.crcValid(),
                code.crc(),
                code.expectedCrc(),
                code.receiverName(),
                code.receiverCity(),
                amount,
                code.key(),
                key.map(PixKey::type).orElse(null),
                key.map(PixKey::label).orElse(null),
                key.map(PixKey::isPersonal).orElse(false),
                NO_TXID.equals(code.txid()) ? null : code.txid(),
                code.description(),
                code.isDynamic(),
                host(code.url()),
                code.isSingleUse(),
                problems(code, key, amount));
    }

    private static List<String> problems(BrCode code, Optional<PixKey> key, @Nullable BigDecimal amount) {
        var problems = new ArrayList<String>();
        if (!code.crcValid()) {
            problems.add("O código de verificação (CRC) não confere: este Pix foi alterado ou está incompleto.");
        }
        if (!code.isDynamic() && key.isEmpty()) {
            problems.add("A chave Pix deste código não é válida.");
        }
        if (code.receiverName() == null || code.receiverName().isBlank()) {
            problems.add("O código não diz quem recebe o dinheiro.");
        }
        if (code.currency() != null && !"986".equals(code.currency())) {
            problems.add("A moeda do código não é o real.");
        }
        if (code.amount() != null && amount == null) {
            problems.add("O valor do código está em um formato inválido.");
        }
        return List.copyOf(problems);
    }

    private static @Nullable String host(@Nullable String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        String withoutScheme = url.replaceFirst("(?i)^https?://", "");
        int slash = withoutScheme.indexOf('/');
        return (slash < 0 ? withoutScheme : withoutScheme.substring(0, slash)).toLowerCase(Locale.ROOT);
    }
}
