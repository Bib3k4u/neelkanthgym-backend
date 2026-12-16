package com.neelkanthgym.crm.media;

/** Where an upload is filed on Cloudinary. A signed upload can only land in the folder it was signed for. */
public enum MediaFolder {
    STAFF("neelkanthgym/staff"),
    GALLERY("neelkanthgym/gallery");

    private final String path;

    MediaFolder(String path) {
        this.path = path;
    }

    public String path() {
        return path;
    }
}
