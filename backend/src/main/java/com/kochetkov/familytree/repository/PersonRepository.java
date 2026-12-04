package com.kochetkov.familytree.repository;

import com.kochetkov.familytree.entity.Person;
import com.kochetkov.familytree.repository.base.AuditEntityRepository;

import java.util.List;
import java.util.Optional;

public interface PersonRepository extends AuditEntityRepository<Person> {
    Optional<Person> findByTreeIdAndId(Long treeId, Long id);

    List<Person> findAllByTreeIdOrderById(Long treeId);
}
