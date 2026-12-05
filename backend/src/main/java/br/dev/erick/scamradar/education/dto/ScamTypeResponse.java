package br.dev.erick.scamradar.education.dto;

import br.dev.erick.scamradar.analysis.ScamTypeInfo;
import java.util.List;

/** A scam of the library (RF37): the same texts the result uses for its advice. */
public record ScamTypeResponse(
        String code, String title, String howItWorks, List<String> signs, List<String> whatToDo) {

    public static ScamTypeResponse of(ScamTypeInfo info) {
        return new ScamTypeResponse(info.type().name(), info.title(), info.howItWorks(), info.signs(), info.whatToDo());
    }
}
