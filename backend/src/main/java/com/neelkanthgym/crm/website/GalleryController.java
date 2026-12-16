package com.neelkanthgym.crm.website;

import com.neelkanthgym.crm.website.GalleryDtos.AddGalleryImageRequest;
import com.neelkanthgym.crm.website.GalleryDtos.GalleryImageResponse;
import com.neelkanthgym.crm.website.GalleryDtos.ReorderRequest;
import com.neelkanthgym.crm.website.GalleryDtos.UpdateGalleryImageRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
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

@RestController
@RequestMapping("/api/v1/gallery")
@PreAuthorize("hasAuthority('WEBSITE_MANAGE')")
@RequiredArgsConstructor
public class GalleryController {

    private final GalleryService service;

    @GetMapping
    public List<GalleryImageResponse> list(@RequestParam(required = false) UUID locationId) {
        return service.list(locationId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GalleryImageResponse add(@Valid @RequestBody AddGalleryImageRequest request) {
        return service.add(request);
    }

    @PutMapping("/{id}")
    public GalleryImageResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateGalleryImageRequest request) {
        return service.update(id, request);
    }

    @PostMapping("/reorder")
    public List<GalleryImageResponse> reorder(@Valid @RequestBody ReorderRequest request) {
        return service.reorder(request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        service.delete(id);
    }
}
