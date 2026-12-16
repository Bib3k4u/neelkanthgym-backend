package com.neelkanthgym.crm.media;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class MediaDtos {

    private MediaDtos() {
    }

    public enum UploadPurpose {
        STAFF_PHOTO(MediaFolder.STAFF),
        GALLERY(MediaFolder.GALLERY);

        private final MediaFolder folder;

        UploadPurpose(MediaFolder folder) {
            this.folder = folder;
        }

        public MediaFolder folder() {
            return folder;
        }
    }

    public record UploadTicketRequest(@NotNull UploadPurpose purpose) {
    }

    /** Everything the browser needs to send one image straight to Cloudinary. The API secret never leaves the server. */
    public record UploadTicket(
            String cloudName,
            String apiKey,
            long timestamp,
            String signature,
            String folder,
            String allowedFormats,
            String uploadUrl,
            long maxBytes) {
    }

    /** What Cloudinary answered after a successful upload; the signature proves it. */
    public record UploadReceipt(
            @NotBlank @Size(max = 200) String publicId,
            @NotNull Long version,
            @NotBlank @Size(max = 80) String signature) {
    }

    public record ImageUrls(String thumb, String medium, String full) {
    }

    public record AllowedFormats(List<String> formats) {
    }
}
