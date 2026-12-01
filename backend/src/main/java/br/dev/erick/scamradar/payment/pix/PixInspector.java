package br.dev.erick.scamradar.payment.pix;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** Builds the Pix x-ray from the decoded code; no network (a dynamic code's URL is never opened here). */
public class PixInspector {

    private static final String NO_TXID = "***";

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
