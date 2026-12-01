package br.dev.erick.scamradar.shared.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.dev.erick.scamradar.shared.config.FileProperties;
import br.dev.erick.scamradar.shared.exception.NotFoundException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileStorageServiceTest {

    @TempDir
    Path folder;

    @Test
    void writesReadsAndDeletes() {
        var store = new FileStorageService(new FileProperties(folder.toString()));

        store.write("analyses/1/print.png", new byte[] {1, 2, 3});

        assertThat(store.exists("analyses/1/print.png")).isTrue();
        assertThat(store.read("analyses/1/print.png")).containsExactly(1, 2, 3);

        store.deleteTree("analyses/1");
        assertThat(store.exists("analyses/1/print.png")).isFalse();
    }

    @Test
    void refusesPathsOutsideTheRoot() {
        var store = new FileStorageService(new FileProperties(folder.toString()));

        assertThatThrownBy(() -> store.write("../escape.txt", new byte[0]))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void missingFileIsNotFound() {
        var store = new FileStorageService(new FileProperties(folder.toString()));

        assertThatThrownBy(() -> store.read("nope.png")).isInstanceOf(NotFoundException.class);
    }
}
