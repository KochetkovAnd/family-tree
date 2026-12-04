package com.kochetkov.familytree.controller;

import com.kochetkov.familytree.dto.PhotoDTO;
import com.kochetkov.familytree.dto.TreePhotoDTO;
import com.kochetkov.familytree.service.PhotoService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/family-tree/{treeId}")
@RequiredArgsConstructor
public class PhotoController {
    private final PhotoService photos;

    @GetMapping("/photos")
    public List<TreePhotoDTO> listTreePhotos(@PathVariable Long treeId) {
        return photos.listTreePhotos(treeId);
    }

    @PostMapping(path = "/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public TreePhotoDTO uploadToTree(
            @PathVariable Long treeId, @RequestParam MultipartFile file,
            @RequestParam(required = false) MultipartFile preview
    ) {
        return photos.uploadToTree(treeId, file, preview);
    }

    @DeleteMapping("/photos/{photoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long treeId, @PathVariable Long photoId) {
        photos.delete(treeId, photoId);
    }

    @GetMapping("/persons/{personId}/photos")
    public List<PhotoDTO> list(@PathVariable Long treeId, @PathVariable Long personId) {
        return photos.list(treeId, personId);
    }

    @PostMapping(path = "/persons/{personId}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public PhotoDTO upload(
            @PathVariable Long treeId, @PathVariable Long personId, @RequestParam MultipartFile file,
            @RequestParam(required = false) MultipartFile preview
    ) {
        return photos.upload(treeId, personId, file, preview);
    }

    @PutMapping("/persons/{personId}/photos/{photoId}")
    public PhotoDTO tag(@PathVariable Long treeId, @PathVariable Long personId, @PathVariable Long photoId) {
        return photos.tag(treeId, personId, photoId);
    }

    @DeleteMapping("/persons/{personId}/photos/{photoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void untag(@PathVariable Long treeId, @PathVariable Long personId, @PathVariable Long photoId) {
        photos.untag(treeId, personId, photoId);
    }

    @PutMapping("/persons/{personId}/primary-photo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void primary(
            @PathVariable Long treeId, @PathVariable Long personId, @Valid @RequestBody PrimaryPhoto input
    ) {
        photos.setPrimary(treeId, personId, input.photoId());
    }

    @GetMapping("/photos/{photoId}/content")
    public ResponseEntity<byte[]> content(@PathVariable Long treeId, @PathVariable Long photoId) {
        return image(photos.read(treeId, photoId, false));
    }

    @GetMapping("/photos/{photoId}/thumbnail")
    public ResponseEntity<byte[]> thumbnail(@PathVariable Long treeId, @PathVariable Long photoId) {
        return image(photos.read(treeId, photoId, true));
    }

    private ResponseEntity<byte[]> image(PhotoService.Content content) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(content.contentType()))
                .contentLength(content.bytes().length)
                .cacheControl(CacheControl.noStore())
                .body(content.bytes());
    }

    public record PrimaryPhoto(@NotNull @Positive Long photoId) {}

}
