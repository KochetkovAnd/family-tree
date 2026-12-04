package com.kochetkov.familytree.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;

@Component
public class V8__move_photo_files_to_database extends BaseJavaMigration {

    private final Path root;

    public V8__move_photo_files_to_database(
            @Value("${app.photos.directory:${PHOTO_STORAGE_DIR:./uploads/photos}}") String directory
    ) {
        root = Path.of(directory).toAbsolutePath().normalize();
    }

    @Override
    public void migrate(Context context) throws SQLException {
        var connection = context.getConnection();
        try (var lock = connection.createStatement()) {
            lock.execute("LOCK TABLE photo IN SHARE MODE");
        }

        try (var select = connection.prepareStatement("SELECT photo_id, size_bytes FROM photo ORDER BY photo_id");
             var insert = connection.prepareStatement("""
                     INSERT INTO photo_content (photo_id, original, thumbnail) VALUES (?, ?, ?)
                     """)) {
            // Use the Flyway transaction and fetch IDs in pages without loading all photo bytes.
            select.setFetchSize(100);
            try (var photos = select.executeQuery()) {
                while (photos.next()) {
                    long photoId = photos.getLong("photo_id");
                    Path directory = root.resolve(Long.toString(photoId));
                    byte[] original = readFile(photoId, directory.resolve("original"));
                    if (original.length != photos.getLong("size_bytes")) {
                        throw new SQLException("Cannot migrate photo " + photoId
                                + ": original file size differs from photo.size_bytes in " + directory);
                    }
                    byte[] thumbnail = readFile(photoId, directory.resolve("thumbnail.png"));

                    insert.setLong(1, photoId);
                    insert.setBytes(2, original);
                    insert.setBytes(3, thumbnail);
                    insert.executeUpdate();
                }
            }
        }
    }

    private static byte[] readFile(long photoId, Path path) throws SQLException {
        byte[] content;
        try {
            content = Files.readAllBytes(path);
        } catch (IOException | SecurityException error) {
            throw new SQLException("Cannot migrate photo " + photoId + ": cannot read file " + path, error);
        }
        if (content.length == 0) {
            throw new SQLException("Cannot migrate photo " + photoId + ": file is empty: " + path);
        }
        return content;
    }
}
