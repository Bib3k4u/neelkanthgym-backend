package com.neelkanthgym.crm.media;

import java.util.Map;

/** The single outbound call this app makes to Cloudinary. A seam so tests never touch the network. */
public interface CloudinaryTransport {

    /** POSTs the form to {@code https://api.cloudinary.com/v1_1/{cloud}/image/destroy}; throws on any failure. */
    void destroy(String cloudName, Map<String, String> form) throws Exception;
}
