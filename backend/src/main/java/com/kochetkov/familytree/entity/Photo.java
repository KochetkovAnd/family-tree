package com.kochetkov.familytree.entity;

import com.kochetkov.familytree.entity.base.AuditEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "photo")
@SequenceGenerator(name = "entity_id_seq_generator", sequenceName = "photo_id_seq", allocationSize = 1)
@AttributeOverrides({
        @AttributeOverride(name = "id", column = @Column(name = "photo_id")),
        @AttributeOverride(name = "createdAt", column = @Column(name = "photo_created_at", nullable = false, updatable = false)),
        @AttributeOverride(name = "createdBy", column = @Column(name = "photo_created_by", nullable = false, updatable = false)),
        @AttributeOverride(name = "updatedAt", column = @Column(name = "photo_updated_at", nullable = false)),
        @AttributeOverride(name = "updatedBy", column = @Column(name = "photo_updated_by", nullable = false)),
        @AttributeOverride(name = "deletedAt", column = @Column(name = "photo_deleted_at")),
        @AttributeOverride(name = "deletedBy", column = @Column(name = "photo_deleted_by"))
})
@Getter
@Setter
public class Photo extends AuditEntity {
    @Column(name = "tree_id", nullable = false, updatable = false)
    private Long treeId;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

}
