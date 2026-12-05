package br.dev.erick.scamradar.ai.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** A tiny program for {@link ProcessCommandRunnerTest}: it plays the part of the Claude Code CLI. */
public final class EchoProgram {

    private EchoProgram() {}

    public static void main(String[] args) throws IOException, InterruptedException {
        switch (args[0]) {
            case "echo" -> {
                String input = new String(System.in.readAllBytes(), StandardCharsets.UTF_8);
                // UTF-8 bytes, like the CLI (System.out would use the Windows console code page)
                System.out.write(("recebi: " + input).getBytes(StandardCharsets.UTF_8));
                System.out.flush();
                System.err.print("aviso");
                System.exit(3);
            }
            case "env" ->
                System.out.print(
                        System.getenv("DESCONFIA_ADDED") + "|" + (System.getenv("PATH") == null ? "no PATH" : "PATH"));
            case "sleep" -> Thread.sleep(60_000);
            default -> System.exit(1);
        }
    }
}
