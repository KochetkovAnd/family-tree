package com.kochetkov.familytree.controller;

import com.kochetkov.familytree.dto.PersonDTO;
import com.kochetkov.familytree.dto.PersonRelativesDTO;
import com.kochetkov.familytree.service.PersonService;
import com.kochetkov.familytree.service.TreeGraphService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/family-tree/{treeId}/persons")
@RequiredArgsConstructor
public class PersonController {
    private final PersonService personService;
    private final TreeGraphService graphService;

    @GetMapping
    public List<PersonDTO> list(@PathVariable Long treeId, @RequestParam(defaultValue = "") String search) {
        return personService.list(treeId, search);
    }

    @GetMapping("/{personId}")
    public PersonDTO get(@PathVariable Long treeId, @PathVariable Long personId) {
        return personService.get(treeId, personId);
    }

    @GetMapping("/{personId}/relatives")
    public PersonRelativesDTO relatives(@PathVariable Long treeId, @PathVariable Long personId) {
        return graphService.relatives(treeId, personId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PersonDTO create(@PathVariable Long treeId, @Valid @RequestBody PersonDTO input) {
        return personService.create(treeId, input);
    }

    @PutMapping("/{personId}")
    public PersonDTO update(@PathVariable Long treeId, @PathVariable Long personId, @Valid @RequestBody PersonDTO input) {
        return personService.update(treeId, personId, input);
    }

    @DeleteMapping("/{personId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long treeId, @PathVariable Long personId) {
        personService.delete(treeId, personId);
    }
}
