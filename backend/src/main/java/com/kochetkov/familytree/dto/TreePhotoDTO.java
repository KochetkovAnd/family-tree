package com.kochetkov.familytree.dto;

import java.util.List;

public record TreePhotoDTO(String id, String contentType, List<String> personIds) {}
