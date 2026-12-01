package br.dev.erick.scamradar.link;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A local stand-in for registro.br, the IANA bootstrap and other RDAP servers. Answers what each test registers and
 * remembers every request, so tests can also prove nothing else was called.
 */
final class FakeRegistry implements AutoCloseable {

    private final HttpServer server;
    private final Map<String, String> answers = new ConcurrentHashMap<>();
    private final List<String> requests = new CopyOnWriteArrayList<>();

    FakeRegistry() {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            requests.add(exchange.getRequestMethod() + " " + path);
            String body = answers.get(path);
            byte[] bytes = body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/rdap+json");
            exchange.sendResponseHeaders(body == null ? 404 : 200, body == null ? -1 : bytes.length);
            if (body != null) {
                exchange.getResponseBody().write(bytes);
            }
            exchange.close();
        });
        server.start();
    }

    URI base(String path) {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + path);
    }

    void registered(String path, String isoDate) {
        answers.put(path, """
                {"objectClassName": "domain", "events": [
                  {"eventAction": "last changed", "eventDate": "2026-11-01T10:00:00Z"},
                  {"eventAction": "registration", "eventDate": "%s"}]}
                """.formatted(isoDate));
    }

    void bootstrap(String tld, String rdapBasePath) {
        answers.put("/bootstrap/dns.json", """
                {"version": "1.0", "services": [[["%s"], ["%s"]]]}
                """.formatted(tld, base(rdapBasePath)));
    }

    List<String> requests() {
        return List.copyOf(requests);
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
