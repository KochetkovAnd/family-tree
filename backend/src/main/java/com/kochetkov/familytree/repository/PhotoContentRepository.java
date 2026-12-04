package com.kochetkov.familytree.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class PhotoContentRepository {
    private final JdbcClient jdbc;

    public void insert(Long photoId, byte[] original, byte[] thumbnail) {
        jdbc.sql("insert into photo_content (photo_id, original, thumbnail) values (?, ?, ?)")
                .params(photoId, original, thumbnail).update();
    }

    public Optional<byte[]> read(Long photoId, boolean thumbnail) {
        String query = thumbnail
                ? "select thumbnail from photo_content where photo_id = ?"
                : "select original from photo_content where photo_id = ?";
        return jdbc.sql(query).param(photoId).query((rs, row) -> rs.getBytes(1)).optional();
    }
}
