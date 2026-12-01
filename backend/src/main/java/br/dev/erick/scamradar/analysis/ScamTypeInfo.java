package br.dev.erick.scamradar.analysis;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import java.util.List;

/** A scam explained in plain language: how it works, how to spot it and what to do (RF12, RF37). */
public record ScamTypeInfo(ScamType type, String title, String howItWorks, List<String> signs, List<String> whatToDo) {

    public ScamTypeInfo {
        signs = List.copyOf(signs);
        whatToDo = List.copyOf(whatToDo);
    }
}
