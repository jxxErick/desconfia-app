package br.dev.erick.scamradar.family.service;

import br.dev.erick.scamradar.analysis.AnalysisOverview;
import br.dev.erick.scamradar.analysis.spi.Verdict;
import br.dev.erick.scamradar.family.model.HelpAnswer;
import br.dev.erick.scamradar.family.model.HelpRequest;
import br.dev.erick.scamradar.notification.Notice;
import br.dev.erick.scamradar.shared.config.SiteProperties;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * The words of the help e-mails (pt-BR). They say who asked and where to answer, never the analyzed message: that
 * stays in the Desconfia.
 */
@Component
class HelpNotices {

    private final SiteProperties site;

    HelpNotices(SiteProperties site) {
        this.site = site;
    }

    Notice requested(
            String guardianEmail, String requesterName, HelpRequest request, @Nullable AnalysisOverview analysis) {
        var text = new StringBuilder();
        text.append(requesterName).append(" pediu sua ajuda com uma mensagem que recebeu.\n");
        if (request.automatic()) {
            text.append("O pedido foi automático: o Desconfia achou a mensagem suspeita.\n");
        }
        if (request.note() != null) {
            text.append("Recado: \"").append(request.note()).append("\"\n");
        }
        Verdict verdict = analysis == null ? null : analysis.verdict();
        if (analysis != null && verdict != null) {
            text.append("\nO Desconfia deu: ")
                    .append(label(verdict))
                    .append(" (nota ")
                    .append(Objects.requireNonNullElse(analysis.score(), 0))
                    .append(").\n");
        }
        text.append("\nResponda pelo app (É golpe, Pode seguir ou Me liga):\n")
                .append(site.link("/ajuda"))
                .append("\n\nA mensagem em si não vai neste e-mail; ela fica só no Desconfia.\n");
        return new Notice(guardianEmail, "Desconfia: " + requesterName + " pediu ajuda", text.toString());
    }

    Notice answered(String requesterEmail, String guardianName, HelpRequest request) {
        HelpAnswer answer = Objects.requireNonNull(request.answer(), "answered request without answer");
        var text = new StringBuilder();
        text.append(guardianName)
                .append(" respondeu seu pedido de ajuda: ")
                .append(answer.label())
                .append(".\n");
        if (request.answerNote() != null) {
            text.append("Recado: \"").append(request.answerNote()).append("\"\n");
        }
        text.append("\nVeja no app: ").append(site.link("/respostas")).append('\n');
        return new Notice(requesterEmail, "Desconfia: " + guardianName + " respondeu", text.toString());
    }

    static String label(Verdict verdict) {
        return switch (verdict) {
            case NO_SIGNS -> "Nenhum sinal de golpe encontrado";
            case SUSPICIOUS -> "Suspeito";
            case LIKELY_SCAM -> "Golpe provável";
            case INCONCLUSIVE -> "Não deu para analisar";
        };
    }
}
