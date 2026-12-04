package com.kochetkov.familytree.repository;

import com.kochetkov.familytree.entity.Photo;
import com.kochetkov.familytree.repository.base.AuditEntityRepository;

import java.util.Optional;

public interface PhotoRepository extends AuditEntityRepository<Photo> {
    Optional<Photo> findByTreeIdAndId(Long treeId, Long photoId);
}
