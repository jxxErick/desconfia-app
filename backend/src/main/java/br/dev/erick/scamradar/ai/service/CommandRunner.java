package br.dev.erick.scamradar.ai.service;

import br.dev.erick.scamradar.ai.model.Command;
import br.dev.erick.scamradar.ai.model.CommandResult;

/** Runs a program and waits for it. The edge between the AI client and the operating system. */
public interface CommandRunner {

    /**
     * @throws AiCallException when the program can't start or takes longer than the command's timeout
     */
    CommandResult run(Command command);
}
