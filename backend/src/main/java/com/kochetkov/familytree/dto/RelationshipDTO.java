package com.kochetkov.familytree.dto;

import com.kochetkov.familytree.entity.Relationship;

import java.time.LocalDate;

public record RelationshipDTO(
        String id,
        Relationship.Type type,
        String personAId,
        String personBId,
        LocalDate marriageDate,
        LocalDate divorceDate,
        Relationship.Status status
) {
    public static RelationshipDTO fromEntity(Relationship relationship) {
        return new RelationshipDTO(
                relationship.getId().toString(),
                relationship.getType(),
                relationship.getPersonAId().toString(),
                relationship.getPersonBId().toString(),
                relationship.getMarriageDate(),
                relationship.getDivorceDate(),
                relationship.getStatus()
        );
    }
}
