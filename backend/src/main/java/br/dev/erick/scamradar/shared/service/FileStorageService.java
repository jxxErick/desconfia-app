package br.dev.erick.scamradar.shared.service;

import br.dev.erick.scamradar.shared.config.FileProperties;
import br.dev.erick.scamradar.shared.exception.NotFoundException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;

/** Files on the local volume (uploads), addressed by a relative path like "analyses/42/1.png". */
@Service
public class FileStorageService {

    private final Path root;

    public FileStorageService(FileProperties properties) {
        this.root = Path.of(properties.dir()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create the files folder " + root, e);
        }
    }

    public void write(String relative, byte[] bytes) {
        Path target = resolve(relative);
        try {
            Path folder = target.getParent();
            Files.createDirectories(folder);
            Path temporary = Files.createTempFile(folder, ".tmp-", null);
            Files.write(temporary, bytes);
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write " + relative, e);
        }
    }

    public byte[] read(String relative) {
        try {
            return Files.readAllBytes(resolve(relative));
        } catch (IOException e) {
            throw NotFoundException.of("o arquivo");
        }
    }

    public boolean exists(String relative) {
        return Files.isRegularFile(resolve(relative));
    }

    public void delete(String relative) {
        try {
            Files.deleteIfExists(resolve(relative));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot delete " + relative, e);
        }
    }

    /** Deletes a folder and everything under it. */
    public void deleteTree(String relative) {
        Path folder = resolve(relative);
        if (!Files.isDirectory(folder)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(folder)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot delete " + relative, e);
        }
    }

    /** Resolves inside the root only: "../" tricks are refused. */
    Path resolve(String relative) {
        if (relative.isBlank()) {
            throw new IllegalArgumentException("empty path");
        }
        Path path = root.resolve(relative).normalize();
        if (!path.startsWith(root) || path.equals(root)) {
            throw new IllegalArgumentException("path outside the files folder: " + relative);
        }
        return path;
    }
}
