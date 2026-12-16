package com.neelkanthgym.crm.website;

import com.neelkanthgym.crm.media.MediaDtos.ImageUrls;
import com.neelkanthgym.crm.media.MediaDtos.UploadReceipt;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class GalleryDtos {

    private GalleryDtos() {
    }

    /** Registers a photo the browser has already uploaded to Cloudinary. */
    public record AddGalleryImageRequest(
            @NotNull @Valid UploadReceipt upload,
            @Min(1) @Max(20000) Integer width,
            @Min(1) @Max(20000) Integer height,
            @Min(1) Long bytes,
            @Size(max = 10) String format,
            @Size(max = 200) String caption,
            @Size(max = 200) String altText,
            UUID locationId,
            Boolean published) {
    }

    /** Replaces the editable details. A null location means every branch. */
    public record UpdateGalleryImageRequest(
            @Size(max = 200) String caption,
            @Size(max = 200) String altText,
            UUID locationId,
            @NotNull Boolean published) {
    }

    public record ReorderRequest(@NotEmpty @Size(max = 500) List<UUID> ids) {
    }

    public record GalleryImageResponse(
            UUID id,
            ImageUrls urls,
            String caption,
            String altText,
            UUID locationId,
            int position,
            boolean published,
            Integer width,
            Integer height,
            Long bytes,
            String format,
            boolean editable,
            Instant createdAt,
            long version) {
    }

    /** What the public website receives: no ids of any kind beyond the image itself. */
    public record PublicGalleryImage(ImageUrls urls, String caption, String altText, Integer width, Integer height,
            String location) {
    }
}
