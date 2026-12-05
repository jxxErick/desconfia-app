package br.dev.erick.scamradar.ai.model;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A program to run once.
 *
 * @param arguments the program and its arguments
 * @param environment variables added to the ones the program inherits
 * @param removedVariables inherited variables the program must not see
 * @param input written to the program's standard input
 * @param timeout the program is killed after this
 */
public record Command(
        List<String> arguments,
        Map<String, String> environment,
        Set<String> removedVariables,
        String input,
        Duration timeout) {

    public Command {
        arguments = List.copyOf(arguments);
        environment = Map.copyOf(environment);
        removedVariables = Set.copyOf(removedVariables);
    }
}
