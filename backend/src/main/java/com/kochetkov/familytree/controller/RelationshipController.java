package com.kochetkov.familytree.controller;

import com.kochetkov.familytree.dto.RelationshipDTO;
import com.kochetkov.familytree.dto.RelationshipRequest;
import com.kochetkov.familytree.service.RelationshipService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/family-tree/{treeId}/relationships")
@RequiredArgsConstructor
public class RelationshipController {

    private final RelationshipService relationshipService;

    @GetMapping
    public List<RelationshipDTO> list(
            @PathVariable Long treeId, @RequestParam(required = false) Long personId
    ) {
        return relationshipService.list(treeId, personId);
    }

    @PostMapping
    public RelationshipDTO create(@PathVariable Long treeId, @Valid @RequestBody RelationshipRequest.Create request) {
        return relationshipService.create(treeId, request);
    }

    @PutMapping("/{relationshipId}")
    public RelationshipDTO update(
            @PathVariable Long treeId,
            @PathVariable Long relationshipId,
            @RequestBody RelationshipRequest.Update request
    ) {
        return relationshipService.update(treeId, relationshipId, request);
    }

    @DeleteMapping("/{relationshipId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long treeId, @PathVariable Long relationshipId) {
        relationshipService.delete(treeId, relationshipId);
    }
}
