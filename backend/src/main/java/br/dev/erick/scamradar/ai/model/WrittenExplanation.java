package br.dev.erick.scamradar.ai.model;

import java.util.List;
import org.jspecify.annotations.Nullable;

/** The explanation as the AI wrote it, not yet checked: any part may be missing or off. */
public record WrittenExplanation(
        @Nullable String summary, @Nullable List<String> whatToDo) {

    public List<String> stepsOrNone() {
        return whatToDo == null ? List.of() : whatToDo;
    }
}
