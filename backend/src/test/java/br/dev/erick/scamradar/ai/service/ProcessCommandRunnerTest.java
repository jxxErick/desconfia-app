package br.dev.erick.scamradar.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.dev.erick.scamradar.ai.model.Command;
import br.dev.erick.scamradar.ai.model.CommandResult;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Runs a real program: this JVM's own java with {@link EchoProgram} standing in for the Claude Code CLI. */
class ProcessCommandRunnerTest {

    private final ProcessCommandRunner runner = new ProcessCommandRunner();

    @Test
    void writesTheInputAndReadsBothOutputsAndTheExitCode() {
        CommandResult result = runner.run(echo("echo", Map.of(), Set.of(), "Oi mãe, troquei de número 🙏"));

        assertThat(result.exitCode()).isEqualTo(3);
        assertThat(result.stdout()).isEqualTo("recebi: Oi mãe, troquei de número 🙏");
        assertThat(result.stderr()).contains("aviso");
    }

    @Test
    void addsAndRemovesVariables() {
        CommandResult result = runner.run(echo("env", Map.of("DESCONFIA_ADDED", "sim"), Set.of("PATH"), ""));

        assertThat(result.stdout()).isEqualTo("sim|no PATH");
    }

    @Test
    void killsAProgramThatTakesTooLong() {
        long started = System.nanoTime();
        Command slow = new Command(java("sleep"), Map.of(), Set.of(), "", Duration.ofSeconds(1));

        assertThatThrownBy(() -> runner.run(slow))
                .isInstanceOf(AiCallException.class)
                .hasMessageContaining("demorou mais de 1 s");
        assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(20));
    }

    @Test
    void explainsAProgramThatIsNotInstalled() {
        Command missing =
                new Command(List.of("programa-que-nao-existe-123"), Map.of(), Set.of(), "", Duration.ofSeconds(5));

        assertThatThrownBy(() -> runner.run(missing))
                .isInstanceOf(AiCallException.class)
                .hasMessageContaining("programa-que-nao-existe-123");
    }

    private static Command echo(String mode, Map<String, String> added, Set<String> removed, String input) {
        return new Command(java(mode), added, removed, input, Duration.ofSeconds(30));
    }

    private static List<String> java(String mode) {
        String java = ProcessHandle.current().info().command().orElseThrow();
        return List.of(java, "-cp", testClasses(), EchoProgram.class.getName(), mode);
    }

    private static String testClasses() {
        try {
            return Path.of(EchoProgram.class
                            .getProtectionDomain()
                            .getCodeSource()
                            .getLocation()
                            .toURI())
                    .toString();
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }
}
