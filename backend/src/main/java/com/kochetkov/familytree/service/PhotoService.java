package com.kochetkov.familytree.service;

import com.kochetkov.familytree.dto.PhotoDTO;
import com.kochetkov.familytree.dto.TreePhotoDTO;
import com.kochetkov.familytree.entity.Photo;
import com.kochetkov.familytree.exception.ApiException;
import com.kochetkov.familytree.repository.PersonRepository;
import com.kochetkov.familytree.repository.PhotoContentRepository;
import com.kochetkov.familytree.repository.PhotoPersonRepository;
import com.kochetkov.familytree.repository.PhotoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PhotoService {
    private final PhotoRepository photos;
    private final PhotoPersonRepository tags;
    private final PersonRepository people;
    private final PhotoContentRepository content;
    private final TreeAccessService access;

    @Transactional(readOnly = true)
    public List<TreePhotoDTO> listTreePhotos(Long treeId) {
        access.requireAccess(treeId);
        return tags.listTreePhotos(treeId);
    }

    @Transactional
    public TreePhotoDTO uploadToTree(Long treeId, MultipartFile file, MultipartFile preview) {
        access.requireAccess(treeId);
        var image = PhotoImageProcessor.prepare(file, preview);
        access.lockForWrite(treeId);
        Photo photo = savePhoto(treeId, image);
        return new TreePhotoDTO(photo.getId().toString(), photo.getContentType(), List.of());
    }

    @Transactional
    public void delete(Long treeId, Long photoId) {
        access.lockForWrite(treeId);
        Photo photo = findPhoto(treeId, photoId);
        List<Long> affectedPeople = tags.peopleWithPrimaryPhoto(treeId, photoId);
        photos.delete(photo);
        // The foreign keys remove this photo's content and tags before assigning replacements.
        photos.flush();
        for (Long personId : affectedPeople) {
            tags.promoteOldest(treeId, personId);
        }
    }

    @Transactional(readOnly = true)
    public List<PhotoDTO> list(Long treeId, Long personId) {
        access.requireAccess(treeId);
        requirePerson(treeId, personId);
        return tags.gallery(treeId, personId);
    }

    @Transactional
    public PhotoDTO upload(
            Long treeId, Long personId, MultipartFile file, MultipartFile preview
    ) {
        access.requireAccess(treeId);
        requirePerson(treeId, personId);
        var image = PhotoImageProcessor.prepare(file, preview);
        access.lockForWrite(treeId);
        requirePerson(treeId, personId);

        Photo photo = savePhoto(treeId, image);
        return toDTO(photo, tags.add(treeId, personId, photo.getId()));
    }

    @Transactional
    public PhotoDTO tag(Long treeId, Long personId, Long photoId) {
        access.lockForWrite(treeId);
        requirePerson(treeId, personId);
        Photo photo = findPhoto(treeId, photoId);
        boolean primary = tags.primaryFlag(treeId, personId, photoId)
                .orElseGet(() -> tags.add(treeId, personId, photoId));
        return toDTO(photo, primary);
    }

    @Transactional
    public void setPrimary(Long treeId, Long personId, Long photoId) {
        access.lockForWrite(treeId);
        requirePerson(treeId, personId);
        tags.clearPrimary(treeId, personId);
        if (!tags.markPrimary(treeId, personId, photoId)) throw photoNotFound();
    }

    @Transactional
    public void untag(Long treeId, Long personId, Long photoId) {
        access.lockForWrite(treeId);
        requirePerson(treeId, personId);
        boolean wasPrimary = tags.remove(treeId, personId, photoId).orElseThrow(PhotoService::photoNotFound);
        if (wasPrimary) tags.promoteOldest(treeId, personId);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Content read(Long treeId, Long photoId, boolean thumbnail) {
        access.requireAccess(treeId);
        Photo photo = findPhoto(treeId, photoId);
        byte[] bytes = content.read(photo.getId(), thumbnail).orElseThrow(PhotoService::photoNotFound);
        return new Content(bytes, thumbnail ? "image/png" : photo.getContentType());
    }

    private Photo savePhoto(Long treeId, PhotoImageProcessor.Upload image) {
        Photo photo = new Photo();
        photo.setTreeId(treeId);
        photo.setContentType(image.contentType());
        photo.setSizeBytes(image.original().length);
        photos.saveAndFlush(photo);
        content.insert(photo.getId(), image.original(), image.thumbnail());
        return photo;
    }

    private Photo findPhoto(Long treeId, Long photoId) {
        return photos.findByTreeIdAndId(treeId, photoId).orElseThrow(PhotoService::photoNotFound);
    }

    private void requirePerson(Long treeId, Long personId) {
        if (people.findByTreeIdAndId(treeId, personId).isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "PERSON_NOT_FOUND", "Человек не найден");
        }
    }

    private static PhotoDTO toDTO(Photo photo, boolean primary) {
        return new PhotoDTO(photo.getId().toString(), primary, photo.getContentType());
    }

    private static ApiException photoNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "PHOTO_NOT_FOUND", "Фотография не найдена");
    }

    public record Content(byte[] bytes, String contentType) {}
}
