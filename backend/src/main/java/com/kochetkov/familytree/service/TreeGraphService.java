package com.kochetkov.familytree.service;

import com.kochetkov.familytree.converter.PersonConverter;
import com.kochetkov.familytree.dto.PersonDTO;
import com.kochetkov.familytree.dto.PersonRelativesDTO;
import com.kochetkov.familytree.dto.RelationshipDTO;
import com.kochetkov.familytree.dto.TreeGraphDTO;
import com.kochetkov.familytree.entity.Person;
import com.kochetkov.familytree.entity.Relationship;
import com.kochetkov.familytree.exception.ApiException;
import com.kochetkov.familytree.repository.PersonRepository;
import com.kochetkov.familytree.repository.PhotoPersonRepository;
import com.kochetkov.familytree.repository.RelationshipRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class TreeGraphService {
    private final PersonRepository personRepository;
    private final RelationshipRepository relationshipRepository;
    private final TreeAccessService treeAccess;
    private final PersonConverter personConverter;
    private final PhotoPersonRepository photoPersonRepository;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public TreeGraphDTO get(Long treeId) {
        treeAccess.requireAccess(treeId);
        var primaryPhotos = photoPersonRepository.primaryByPerson(treeId);
        var nodes = personRepository.findAllByTreeIdOrderById(treeId).stream()
                .map(person -> TreeGraphDTO.Node.fromEntity(person, primaryPhotos.get(person.getId())))
                .toList();
        var edges = relationshipRepository.findAllByTreeId(treeId).stream()
                .map(RelationshipDTO::fromEntity)
                .toList();
        return new TreeGraphDTO(nodes, edges);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PersonRelativesDTO relatives(Long treeId, Long personId) {
        treeAccess.requireAccess(treeId);
        if (personRepository.findByTreeIdAndId(treeId, personId).isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "PERSON_NOT_FOUND", "Человек не найден");
        }

        Set<Long> parents = new HashSet<>();
        Set<Long> children = new HashSet<>();
        Set<Long> spouses = new HashSet<>();
        Set<Long> siblings = new HashSet<>();
        for (Relationship relation : relationshipRepository.findAllForPerson(treeId, personId)) {
            boolean isPersonA = personId.equals(relation.getPersonAId());
            Long otherId = isPersonA ? relation.getPersonBId() : relation.getPersonAId();
            switch (relation.getType()) {
                case PARENT_CHILD -> (isPersonA ? children : parents).add(otherId);
                case SPOUSE -> spouses.add(otherId);
                case SIBLING -> siblings.add(otherId);
            }
        }

        List<Person> people = personRepository.findAllByTreeIdOrderById(treeId);
        return new PersonRelativesDTO(
                selectPeople(people, parents), selectPeople(people, children),
                selectPeople(people, spouses), selectPeople(people, siblings)
        );
    }

    private List<PersonDTO> selectPeople(List<Person> people, Set<Long> ids) {
        return people.stream().filter(person -> ids.contains(person.getId())).map(personConverter::toDTO).toList();
    }
}
