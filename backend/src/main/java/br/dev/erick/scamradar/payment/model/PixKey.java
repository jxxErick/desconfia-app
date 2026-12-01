package br.dev.erick.scamradar.payment.model;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/** The five kinds of Pix key. A new kind is a compile error in every switch, on purpose. */
public sealed interface PixKey {

    String value();

    record Cpf(String value) implements PixKey {}

    record Cnpj(String value) implements PixKey {}

    record Phone(String value) implements PixKey {}

    record Email(String value) implements PixKey {}

    record RandomKey(String value) implements PixKey {}

    Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    Pattern PHONE = Pattern.compile("\\+55[1-9][0-9]{9,10}");
    Pattern RANDOM = Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    Pattern PUNCTUATION = Pattern.compile("[.\\-/\\s]");
    Set<String> FREE_EMAIL_DOMAINS = Set.of(
            "gmail.com",
            "hotmail.com",
            "outlook.com",
            "live.com",
            "yahoo.com",
            "yahoo.com.br",
            "icloud.com",
            "bol.com.br",
            "uol.com.br",
            "terra.com.br",
            "ig.com.br",
            "protonmail.com",
            "proton.me");

    /** Empty when the text is not a valid key of any kind (a red flag inside a Pix code). */
    static Optional<PixKey> parse(String raw) {
        String key = raw.strip();
        if (EMAIL.matcher(key).matches()) {
            return Optional.of(new Email(key.toLowerCase(Locale.ROOT)));
        }
        if (PHONE.matcher(key).matches()) {
            return Optional.of(new Phone(key));
        }
        if (RANDOM.matcher(key).matches()) {
            return Optional.of(new RandomKey(key.toLowerCase(Locale.ROOT)));
        }
        String compact = PUNCTUATION.matcher(key).replaceAll("").toUpperCase(Locale.ROOT);
        if (TaxIds.isCpf(compact)) {
            return Optional.of(new Cpf(compact));
        }
        if (TaxIds.isCnpj(compact)) {
            return Optional.of(new Cnpj(compact));
        }
        return Optional.empty();
    }

    static String label(PixKey key) {
        return switch (key) {
            case Cpf cpf -> "CPF (pessoa física)";
            case Cnpj cnpj -> "CNPJ (empresa)";
            case Phone phone -> "Telefone";
            case Email email -> "E-mail";
            case RandomKey randomKey -> "Chave aleatória";
        };
    }

    static String type(PixKey key) {
        return switch (key) {
            case Cpf cpf -> "CPF";
            case Cnpj cnpj -> "CNPJ";
            case Phone phone -> "PHONE";
            case Email email -> "EMAIL";
            case RandomKey randomKey -> "RANDOM";
        };
    }

    /** Keys that point to a person: a company charging through one of these is suspicious. */
    static boolean isPersonal(PixKey key) {
        return switch (key) {
            case Cpf cpf -> true;
            case Phone phone -> true;
            case Email email ->
                FREE_EMAIL_DOMAINS.contains(
                        email.value().substring(email.value().indexOf('@') + 1));
            case Cnpj cnpj -> false;
            case RandomKey randomKey -> false;
        };
    }
}
