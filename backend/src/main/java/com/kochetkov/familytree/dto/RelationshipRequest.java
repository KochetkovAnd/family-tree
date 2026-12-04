package com.kochetkov.familytree.dto;

import com.kochetkov.familytree.entity.Relationship;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public final class RelationshipRequest {

    private RelationshipRequest() {}

    public record Create(
            @NotNull Relationship.Type type,
            @NotBlank String personAId,
            @NotBlank String personBId,
            LocalDate marriageDate,
            LocalDate divorceDate,
            Relationship.Status status
    ) {}

    public record Update(
            LocalDate marriageDate,
            LocalDate divorceDate,
            Relationship.Status status
    ) {}
}
