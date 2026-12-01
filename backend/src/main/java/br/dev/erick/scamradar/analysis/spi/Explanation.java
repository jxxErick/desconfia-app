package br.dev.erick.scamradar.analysis.spi;

import java.util.List;

/** The plain-language explanation shown under the verdict, with what to do now (RF12, RF29). */
public record Explanation(String summary, List<String> whatToDo, boolean writtenByAi) {

    public Explanation {
        whatToDo = List.copyOf(whatToDo);
    }
}
