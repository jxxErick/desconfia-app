package br.dev.erick.scamradar.ai.service;

import br.dev.erick.scamradar.ai.model.Command;
import br.dev.erick.scamradar.ai.model.CommandResult;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.stereotype.Component;

/**
 * Runs the program with the input on its standard input and reads both outputs in memory, so nothing of the message
 * is ever written to disk. Past the timeout the program (and anything it started) is killed.
 */
@Component
public class ProcessCommandRunner implements CommandRunner {

    private static final long DRAIN_SECONDS = 5;

    @Override
    public CommandResult run(Command command) {
        Process process = start(command);
        try (ExecutorService drains = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<String> stdout = drains.submit(() -> read(process.getInputStream()));
            Future<String> stderr = drains.submit(() -> read(process.getErrorStream()));
            feed(process, command.input());
            if (!process.waitFor(command.timeout().toMillis(), TimeUnit.MILLISECONDS)) {
                kill(process);
                throw new AiCallException(
                        "A IA demorou mais de " + command.timeout().toSeconds() + " s para responder.");
            }
            return new CommandResult(process.exitValue(), collect(stdout), collect(stderr));
        } catch (InterruptedException e) {
            kill(process);
            Thread.currentThread().interrupt();
            throw new AiCallException("A consulta à IA foi interrompida.");
        }
    }

    private static Process start(Command command) {
        var builder = new ProcessBuilder(command.arguments());
        Map<String, String> environment = builder.environment();
        command.removedVariables().forEach(environment::remove);
        environment.putAll(command.environment());
        try {
            return builder.start();
        } catch (IOException e) {
            throw new AiCallException("Não deu para rodar o programa da IA ("
                    + command.arguments().getFirst() + ").");
        }
    }

    private static void feed(Process process, String input) {
        try (OutputStream in = process.getOutputStream()) {
            in.write(input.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            // the program ended before reading everything: its exit code and output tell why
        }
    }

    private static String read(InputStream stream) throws IOException {
        return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
    }

    private static String collect(Future<String> output) throws InterruptedException {
        try {
            return output.get(DRAIN_SECONDS, TimeUnit.SECONDS);
        } catch (ExecutionException | TimeoutException e) {
            return "";
        }
    }

    private static void kill(Process process) {
        process.descendants().forEach(ProcessHandle::destroyForcibly);
        process.destroyForcibly();
    }
}
