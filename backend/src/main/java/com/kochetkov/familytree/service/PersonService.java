package com.kochetkov.familytree.service;

import com.kochetkov.familytree.converter.PersonConverter;
import com.kochetkov.familytree.dto.PersonDTO;
import com.kochetkov.familytree.entity.Person;
import com.kochetkov.familytree.exception.ApiException;
import com.kochetkov.familytree.repository.PersonRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class PersonService {
    private final PersonRepository repository;
    private final PersonConverter converter;
    private final TreeAccessService treeAccess;

    @Transactional(readOnly = true)
    public List<PersonDTO> list(Long treeId, String search) {
        treeAccess.requireAccess(treeId);
        String query = search.strip().toLowerCase(Locale.ROOT);
        return repository.findAllByTreeIdOrderById(treeId).stream()
                .filter(person -> query.isEmpty() || fullName(person).contains(query))
                .map(converter::toDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public PersonDTO get(Long treeId, Long personId) {
        treeAccess.requireAccess(treeId);
        return converter.toDTO(findPerson(treeId, personId));
    }

    @Transactional
    public PersonDTO create(Long treeId, PersonDTO input) {
        treeAccess.lockForWrite(treeId);
        return save(treeId, input, new Person());
    }

    @Transactional
    public PersonDTO update(Long treeId, Long personId, PersonDTO input) {
        treeAccess.lockForWrite(treeId);
        return save(treeId, input, findPerson(treeId, personId));
    }

    @Transactional
    public void delete(Long treeId, Long personId) {
        treeAccess.lockForWrite(treeId);
        Person person = findPerson(treeId, personId);
        repository.delete(person);
    }

    private PersonDTO save(Long treeId, PersonDTO input, Person person) {
        if (input.getBirthDate() != null && input.getDeathDate() != null
                && input.getDeathDate().isBefore(input.getBirthDate())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Дата смерти раньше даты рождения");
        }
        input.setTreeId(treeId);
        input.setFirstName(input.getFirstName().strip());
        input.setLastName(input.getLastName().strip());
        converter.toEntity(input, person);
        return converter.toDTO(repository.saveAndFlush(person));
    }

    private Person findPerson(Long treeId, Long personId) {
        return repository.findByTreeIdAndId(treeId, personId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PERSON_NOT_FOUND", "Человек не найден"));
    }

    private static String fullName(Person person) {
        return Stream.of(person.getLastName(), person.getFirstName(), person.getSecondName())
                .filter(Objects::nonNull)
                .collect(Collectors.joining(" "))
                .toLowerCase(Locale.ROOT);
    }
}
