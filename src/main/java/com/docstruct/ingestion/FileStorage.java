package com.docstruct.ingestion;

import com.docstruct.common.DocStructProperties;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Saves uploaded files on local disk as {@code <document-id>.<extension>}. Using the id, not the
 * user's file name, avoids clashes and unsafe characters. In production this would be object
 * storage such as Azure Blob Storage or S3, behind the same two methods.
 */
@Component
public class FileStorage {

    private final Path directory;

    public FileStorage(DocStructProperties properties) {
        this.directory = Path.of(properties.storage().directory()).toAbsolutePath().normalize();
    }

    public Path save(UUID documentId, String extension, InputStream content) {
        try {
            Files.createDirectories(directory);
            Path target = directory.resolve(documentId + "." + extension);
            Files.copy(content, target, StandardCopyOption.REPLACE_EXISTING);
            return target;
        } catch (IOException e) {
            throw new UncheckedIOException("Could not store uploaded file", e);
        }
    }

    public void delete(String storagePath) {
        try {
            Files.deleteIfExists(Path.of(storagePath));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not delete stored file", e);
        }
    }
}
