package com.kochetkov.familytree.dto;

import java.util.List;

public record PersonRelativesDTO(
        List<PersonDTO> parents,
        List<PersonDTO> children,
        List<PersonDTO> spouses,
        List<PersonDTO> siblings
) {}
