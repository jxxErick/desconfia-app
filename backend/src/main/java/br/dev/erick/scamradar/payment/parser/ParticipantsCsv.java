package br.dev.erick.scamradar.payment.parser;

import br.dev.erick.scamradar.payment.model.Bank;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Reads the Central Bank's ParticipantesSTR.csv (UTF-8 with BOM, comma separated, quoted names that contain commas):
 * ISPB, Nome_Reduzido, Número_Código, Participa_da_Compe, Acesso_Principal, Nome_Extenso, Início_da_Operação.
 */
public final class ParticipantsCsv {

    private static final Pattern BANK_CODE = Pattern.compile("[0-9]{3}");
    private static final char BOM = '﻿';

    private ParticipantsCsv() {}

    /** Banks that have a 3-digit code; rows like "Selic" (code n/a) are skipped. */
    public static List<Bank> parse(String csv) {
        var banks = new ArrayList<Bank>();
        String[] lines = csv.split("\\R");
        for (int i = 1; i < lines.length; i++) {
            List<String> cells = cells(lines[i]);
            if (cells.size() >= 6 && BANK_CODE.matcher(cells.get(2)).matches()) {
                banks.add(new Bank(
                        cells.get(2),
                        cells.get(0),
                        cells.get(1).trim(),
                        cells.get(5).trim()));
            }
        }
        return List.copyOf(banks);
    }

    static List<String> cells(String line) {
        var cells = new ArrayList<String>();
        var current = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == BOM) {
                continue;
            }
            if (c == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (c == ',' && !quoted) {
                cells.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        cells.add(current.toString());
        return cells;
    }
}
