package com.kochetkov.familytree.service;

import com.kochetkov.familytree.dto.RelationshipDTO;
import com.kochetkov.familytree.dto.RelationshipRequest;
import com.kochetkov.familytree.entity.Relationship;
import com.kochetkov.familytree.exception.ApiException;
import com.kochetkov.familytree.repository.PersonRepository;
import com.kochetkov.familytree.repository.RelationshipRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class RelationshipService {

    private final RelationshipRepository relationshipRepository;
    private final PersonRepository personRepository;
    private final TreeAccessService treeAccessService;

    @Transactional(readOnly = true)
    public List<RelationshipDTO> list(Long treeId, Long personId) {
        treeAccessService.requireAccess(treeId);
        if (personId == null) {
            return relationshipRepository.findAllByTreeId(treeId).stream()
                    .map(RelationshipDTO::fromEntity)
                    .toList();
        }
        requirePerson(treeId, personId);
        return relationshipRepository.findAllForPerson(treeId, personId).stream()
                .map(RelationshipDTO::fromEntity)
                .toList();
    }

    @Transactional
    public RelationshipDTO create(Long treeId, RelationshipRequest.Create request) {
        // Serializing edits to this tree keeps the cycle check and the insert atomic
        // with respect to other requests that add parent-child connections.
        treeAccessService.lockForWrite(treeId);
        Long personAId = parsePersonId(request.personAId());
        Long personBId = parsePersonId(request.personBId());
        if (personAId.equals(personBId)) {
            throw invalidRelationship("Нельзя связать человека с самим собой.");
        }

        Relationship.Type type = request.type();
        validateMaritalFields(type, request.marriageDate(), request.divorceDate(), request.status());
        requirePerson(treeId, personAId);
        requirePerson(treeId, personBId);

        if (type != Relationship.Type.PARENT_CHILD && personAId > personBId) {
            Long originalAId = personAId;
            personAId = personBId;
            personBId = originalAId;
        }
        Optional<Relationship> existing = relationshipRepository.findByTreeIdAndTypeAndPersonAIdAndPersonBId(
                treeId, type, personAId, personBId
        );
        if (existing.isPresent()) {
            return RelationshipDTO.fromEntity(existing.get());
        }

        if (type == Relationship.Type.PARENT_CHILD
                && relationshipRepository.wouldCreateAncestryCycle(treeId, personAId, personBId)) {
            throw new ApiException(HttpStatus.CONFLICT, "ANCESTRY_CYCLE",
                    "Эта связь создаст цикл в родословной.");
        }

        Relationship relationship = new Relationship();
        relationship.setTreeId(treeId);
        relationship.setType(type);
        relationship.setPersonAId(personAId);
        relationship.setPersonBId(personBId);
        setMaritalFields(relationship, request.marriageDate(), request.divorceDate(), request.status());
        return RelationshipDTO.fromEntity(relationshipRepository.save(relationship));
    }

    @Transactional
    public RelationshipDTO update(Long treeId, Long relationshipId, RelationshipRequest.Update request) {
        treeAccessService.lockForWrite(treeId);
        Relationship relationship = requireRelationship(treeId, relationshipId);
        validateMaritalFields(relationship.getType(), request.marriageDate(), request.divorceDate(), request.status());
        setMaritalFields(relationship, request.marriageDate(), request.divorceDate(), request.status());
        return RelationshipDTO.fromEntity(relationship);
    }

    @Transactional
    public void delete(Long treeId, Long relationshipId) {
        treeAccessService.lockForWrite(treeId);
        relationshipRepository.delete(requireRelationship(treeId, relationshipId));
    }

    private void requirePerson(Long treeId, Long personId) {
        personRepository.findByTreeIdAndId(treeId, personId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PERSON_NOT_FOUND",
                        "Человек не найден в выбранном дереве."));
    }

    private Relationship requireRelationship(Long treeId, Long relationshipId) {
        return relationshipRepository.findByTreeIdAndId(treeId, relationshipId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "RELATIONSHIP_NOT_FOUND",
                        "Связь не найдена в выбранном дереве."));
    }

    private static Long parsePersonId(String id) {
        long parsedId;
        try {
            parsedId = Long.parseLong(id);
        } catch (NumberFormatException exception) {
            throw invalidRelationship("Идентификатор человека должен быть положительным целым числом.");
        }
        if (parsedId <= 0) {
            throw invalidRelationship("Идентификатор человека должен быть положительным целым числом.");
        }
        return parsedId;
    }

    private static void validateMaritalFields(
            Relationship.Type type, LocalDate marriageDate, LocalDate divorceDate, Relationship.Status status
    ) {
        if (type != Relationship.Type.SPOUSE && (marriageDate != null || divorceDate != null || status != null)) {
            throw invalidRelationship("Статус и даты брака можно задать только для супругов.");
        }
        if (marriageDate != null && divorceDate != null && divorceDate.isBefore(marriageDate)) {
            throw invalidRelationship("Дата развода не может быть раньше даты брака.");
        }
    }

    private static void setMaritalFields(
            Relationship relationship, LocalDate marriageDate, LocalDate divorceDate, Relationship.Status status
    ) {
        relationship.setMarriageDate(marriageDate);
        relationship.setDivorceDate(divorceDate);
        relationship.setStatus(status);
    }

    private static ApiException invalidRelationship(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_RELATIONSHIP", message);
    }
}
