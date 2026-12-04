package com.kochetkov.familytree.dto;

import com.kochetkov.familytree.entity.Person;

import java.time.LocalDate;
import java.util.List;

public record TreeGraphDTO(List<Node> nodes, List<RelationshipDTO> edges) {
    public record Node(
            String id, String firstName, String lastName, String middleName, String gender,
            LocalDate birthDate, LocalDate deathDate, String primaryPhotoId
    ) {
        public static Node fromEntity(Person person, Long primaryPhotoId) {
            return new Node(person.getId().toString(), person.getFirstName(), person.getLastName(),
                    person.getSecondName(), person.getGender(), person.getBirthDate(), person.getDeathDate(),
                    primaryPhotoId == null ? null : primaryPhotoId.toString());
        }
    }
}
