package com.kochetkov.familytree.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.kochetkov.familytree.dto.auth.base.AuditEntityDTO;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

import java.time.LocalDate;

@Getter
@Setter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PersonDTO extends AuditEntityDTO {
    Long treeId;
    @NotBlank
    String lastName;
    @NotBlank
    String firstName;
    @JsonProperty("middleName")
    String secondName;
    LocalDate birthDate;
    String birthPlace;
    String maidenName;
    @NotBlank
    @Pattern(regexp = "MALE|FEMALE")
    String gender;
    boolean birthDateApprox;
    LocalDate deathDate;
    boolean deathDateApprox;
    String deathPlace;
    String notes;

    @Override
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    public Long getId() {
        return super.getId();
    }
}
