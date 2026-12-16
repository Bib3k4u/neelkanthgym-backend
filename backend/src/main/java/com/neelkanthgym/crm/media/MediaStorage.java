package com.neelkanthgym.crm.media;

import com.neelkanthgym.crm.media.MediaDtos.UploadReceipt;
import com.neelkanthgym.crm.media.MediaDtos.UploadTicket;

/** Image storage and CDN delivery. Cloudinary today; callers never see the vendor. */
public interface MediaStorage {

    /** False when no credentials are configured; uploads are then switched off but the rest of the app works. */
    boolean configured();

    /** Signs a browser upload into {@code folder}. Throws 503 when not configured. */
    UploadTicket signUpload(MediaFolder folder);

    /**
     * Confirms the browser's upload really happened in {@code folder} (the response signature can only be made
     * with the API secret) and returns the clean public id. Throws 422 when it does not check out.
     */
    String verifyUpload(UploadReceipt receipt, MediaFolder folder);

    /** CDN address for the image, or null when storage is not configured or there is no image. */
    String url(String publicId, ImageVariant variant);

    /** Removes the image from storage and the CDN. Never throws: an orphaned file is harmless, a failed delete must not block the user. */
    void delete(String publicId);
}
