package com.neelkanthgym.crm.media;

/** The few sizes the CRM and the website ever need. Cloudinary builds each on first request and caches it on the CDN. */
public enum ImageVariant {
    /** Small square for lists. */
    AVATAR("c_fill,g_face,w_320,h_320"),
    /** Portrait card for the "Our team" section. */
    PORTRAIT("c_fill,g_face,w_600,h_750"),
    /** Gallery grid tile. */
    THUMB("c_fill,g_auto,w_480,h_360"),
    /** Gallery card / mobile lightbox. */
    MEDIUM("c_limit,w_960,h_960"),
    /** Gallery lightbox on large screens. */
    FULL("c_limit,w_1800,h_1800");

    private final String transformation;

    ImageVariant(String transformation) {
        this.transformation = transformation;
    }

    public String transformation() {
        return transformation;
    }
}
