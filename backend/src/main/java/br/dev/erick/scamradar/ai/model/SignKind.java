package br.dev.erick.scamradar.ai.model;

import java.util.Arrays;
import java.util.Optional;

/**
 * The kinds of warning signs the AI may report. A closed list: the card title is ours, only the reason comes from the
 * AI. Every code starts with AI_, which is how the score knows to cap them (docs/02-design.md §5).
 */
public enum SignKind {
    PRESSURE("AI_PRESSURE", "Pressa, ameaça ou medo", "A mensagem apressa ou assusta para você agir sem pensar."),
    MONEY_REQUEST("AI_MONEY_REQUEST", "Pede dinheiro", "A mensagem pede dinheiro, Pix ou um pagamento."),
    DATA_REQUEST(
            "AI_DATA_REQUEST",
            "Pede senha, código ou dados",
            "A mensagem pede dados que ninguém de confiança pede por mensagem."),
    IMPERSONATION(
            "AI_IMPERSONATION",
            "Finge ser outra pessoa ou empresa",
            "A mensagem se apresenta como parente, empresa, banco ou governo, sem como provar."),
    TOO_GOOD(
            "AI_TOO_GOOD",
            "Promessa boa demais",
            "Prêmio, dinheiro fácil ou desconto grande demais costumam ser isca."),
    SECRECY(
            "AI_SECRECY",
            "Pede segredo",
            "A mensagem pede para não contar a ninguém ou não conferir: é para ninguém avisar você."),
    OFF_CHANNEL(
            "AI_OFF_CHANNEL",
            "Tira você do caminho oficial",
            "A mensagem leva a conversa ou o pagamento para fora dos canais oficiais."),
    INSTRUCTIONS_TO_AI(
            "AI_INJECTION",
            "Tenta dar ordens a robôs",
            "A mensagem traz ordens escondidas para robôs e inteligência artificial. Mensagem de verdade não faz isso."),
    OTHER("AI_OTHER", "Outro sinal de golpe", "A IA viu mais um sinal de golpe nesta parte.");

    private final String code;
    private final String title;
    private final String defaultWhy;

    SignKind(String code, String title, String defaultWhy) {
        this.code = code;
        this.title = title;
        this.defaultWhy = defaultWhy;
    }

    public static Optional<SignKind> parse(String name) {
        return Arrays.stream(values()).filter(kind -> kind.name().equals(name)).findFirst();
    }

    public String code() {
        return code;
    }

    public String title() {
        return title;
    }

    public String defaultWhy() {
        return defaultWhy;
    }
}
