package com.kochetkov.familytree.entity;

import com.kochetkov.familytree.entity.base.AuditEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

import java.time.LocalDate;

@Entity
@Table(name = "relationship")
@SequenceGenerator(name = "entity_id_seq_generator", sequenceName = "relationship_id_seq", allocationSize = 1)
@AttributeOverrides({
        @AttributeOverride(name = "id", column = @Column(name = "relationship_id")),
        @AttributeOverride(name = "createdAt", column = @Column(name = "relationship_created_at", nullable = false, updatable = false)),
        @AttributeOverride(name = "createdBy", column = @Column(name = "relationship_created_by", nullable = false, updatable = false)),
        @AttributeOverride(name = "updatedAt", column = @Column(name = "relationship_updated_at", nullable = false)),
        @AttributeOverride(name = "updatedBy", column = @Column(name = "relationship_updated_by", nullable = false)),
        @AttributeOverride(name = "deletedAt", column = @Column(name = "relationship_deleted_at")),
        @AttributeOverride(name = "deletedBy", column = @Column(name = "relationship_deleted_by"))
})
@Getter
@Setter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Relationship extends AuditEntity {

    public enum Type {
        PARENT_CHILD, SPOUSE, SIBLING
    }

    public enum Status {
        MARRIED, DIVORCED, WIDOWED, PARTNERSHIP
    }

    @Column(name = "tree_id", nullable = false, updatable = false)
    Long treeId;

    @Column(name = "person_a_id", nullable = false, updatable = false)
    Long personAId;

    @Column(name = "person_b_id", nullable = false, updatable = false)
    Long personBId;

    @Enumerated(EnumType.STRING)
    @Column(name = "relationship_type", nullable = false, updatable = false, length = 20)
    Type type;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    Status status;

    @Column(name = "marriage_date")
    LocalDate marriageDate;

    @Column(name = "divorce_date")
    LocalDate divorceDate;
}
