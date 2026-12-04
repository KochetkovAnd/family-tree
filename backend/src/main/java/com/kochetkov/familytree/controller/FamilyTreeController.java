package com.kochetkov.familytree.controller;

import com.kochetkov.familytree.dto.FamilyTreeDTO;
import com.kochetkov.familytree.dto.TreeGraphDTO;
import com.kochetkov.familytree.service.FamilyTreeService;
import com.kochetkov.familytree.service.TreeGraphService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/family-tree")
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@RequiredArgsConstructor
public class FamilyTreeController {

    FamilyTreeService familyTreeService;
    TreeGraphService treeGraphService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FamilyTreeDTO create(@RequestBody CreateTree input) {
        return familyTreeService.createForCurrentUser(input.name());
    }

    @GetMapping("/{treeId}/graph")
    public TreeGraphDTO getGraph(@PathVariable Long treeId) {
        return treeGraphService.get(treeId);
    }

    @GetMapping("/find-by-user/{userId}")
    public List<FamilyTreeDTO> findByUserId(@PathVariable Long userId) {
        return familyTreeService.findByUserId(userId);
    }

    public record CreateTree(String name) {}
}
