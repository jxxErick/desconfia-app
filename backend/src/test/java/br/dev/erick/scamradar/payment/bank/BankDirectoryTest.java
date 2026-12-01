package br.dev.erick.scamradar.payment.bank;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.payment.config.BankProperties;
import br.dev.erick.scamradar.shared.FileStore;
import br.dev.erick.scamradar.shared.config.FileProperties;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BankDirectoryTest {

    private static final String CSV = """
            ﻿ISPB,Nome_Reduzido,Número_Código,Participa_da_Compe,Acesso_Principal,Nome_Extenso,Início_da_Operação
            00000000,BCO DO BRASIL S.A.,001,Sim,RSFN,Banco do Brasil S.A.,22/04/2002
            00038121,Selic,n/a,Não,RSFN,Banco Central do Brasil - Selic,22/04/2002
            00122327,SANTINVEST S.A. - CFI,539,Não,RSFN,"SANTINVEST S.A. - CREDITO, FINANCIAMENTO E INVESTIMENTOS",17/04/2023
            60701190,ITAÚ UNIBANCO S.A.,341,Sim,RSFN,ITAÚ UNIBANCO S.A.,22/04/2002
            """;

    @TempDir
    Path folder;

    @Test
    void readsTheCentralBankFormat() {
        var banks = ParticipantsCsv.parse(CSV);

        assertThat(banks).extracting(Bank::code).containsExactly("001", "539", "341"); // "Selic" has no code
        assertThat(banks.get(1).fullName()).isEqualTo("SANTINVEST S.A. - CREDITO, FINANCIAMENTO E INVESTIMENTOS");
        assertThat(banks.get(0).ispb()).isEqualTo("00000000");
    }

    @Test
    void startsFromTheCopyShippedInTheJar() {
        var directory = new BankDirectory(store());

        assertThat(directory.size()).isGreaterThan(300);
        assertThat(directory.nameOf("341")).contains("ITAÚ UNIBANCO S.A.");
        assertThat(directory.nameOf("001")).contains("Banco do Brasil S.A.");
        assertThat(directory.byCode("260")).get().extracting(Bank::shortName).isEqualTo("NU PAGAMENTOS - IP");
        assertThat(directory.nameOf("000")).isEmpty();
    }

    @Test
    void prefersTheStoredCopyAfterARefresh() {
        var store = store();
        new BankDirectory(store).replace(CSV);

        var restarted = new BankDirectory(store);

        assertThat(restarted.size()).isEqualTo(3);
    }

    @Test
    void refreshesFromTheCentralBank() throws IOException {
        var server = serve(CSV);
        try {
            var directory = new BankDirectory(store());
            var refresher = new BankDirectoryRefresher(directory, properties(server, 3));

            refresher.refresh();

            assertThat(directory.size()).isEqualTo(3);
        } finally {
            server.stop(0);
        }
    }

    @Test
    void keepsTheCurrentListWhenTheDownloadLooksWrong() throws IOException {
        var server = serve("<html>manutenção</html>");
        try {
            var directory = new BankDirectory(store());
            int before = directory.size();

            new BankDirectoryRefresher(directory, properties(server, 100)).refresh();

            assertThat(directory.size()).isEqualTo(before);
        } finally {
            server.stop(0);
        }
    }

    @Test
    void survivesTheCentralBankBeingDown() {
        var directory = new BankDirectory(store());
        int before = directory.size();
        var offline = new BankProperties(URI.create("http://127.0.0.1:9/ParticipantesSTR.csv"), 100);

        new BankDirectoryRefresher(directory, offline).refresh();

        assertThat(directory.size()).isEqualTo(before);
    }

    private FileStore store() {
        return new FileStore(new FileProperties(folder.toString()));
    }

    private static BankProperties properties(HttpServer server, int minimumBanks) {
        return new BankProperties(
                URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/ParticipantesSTR.csv"),
                minimumBanks);
    }

    private static HttpServer serve(String body) throws IOException {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        return server;
    }
}
