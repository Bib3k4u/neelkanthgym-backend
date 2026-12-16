package com.neelkanthgym.crm.media;

import com.neelkanthgym.crm.common.error.ApiException;
import com.neelkanthgym.crm.common.error.ErrorCode;
import com.neelkanthgym.crm.config.AppProperties;
import com.neelkanthgym.crm.media.MediaDtos.UploadReceipt;
import com.neelkanthgym.crm.media.MediaDtos.UploadTicket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Cloudinary without its SDK: signed browser uploads (the file never passes through this server), signature
 * checks on the way back, CDN URLs built from the public id, and a best-effort delete.
 */
@Slf4j
@Component
public class CloudinaryMediaStorage implements MediaStorage {

    static final String ALLOWED_FORMATS = "jpg,jpeg,png,webp";
    static final long MAX_BYTES = 10L * 1024 * 1024;
    private static final Pattern URL_FORMAT = Pattern.compile("^cloudinary://([^:@/\\s]+):([^@/\\s]+)@([^/\\s]+)/?$");
    private static final Pattern SAFE_PUBLIC_ID = Pattern.compile("^[A-Za-z0-9_\\-/]{1,200}$");

    private final CloudinaryTransport transport;
    private final String apiKey;
    private final String apiSecret;
    private final String cloudName;

    public CloudinaryMediaStorage(AppProperties props, CloudinaryTransport transport) {
        this.transport = transport;
        String raw = props.media() == null ? null : props.media().cloudinaryUrl();
        String key = null;
        String secret = null;
        String cloud = null;
        if (raw != null && !raw.isBlank()) {
            Matcher m = URL_FORMAT.matcher(tidy(raw));
            if (m.matches()) {
                key = m.group(1);
                secret = m.group(2);
                cloud = m.group(3);
            } else {
                // never print the value: it contains the secret
                log.warn("CLOUDINARY_URL is set but is not in the form cloudinary://API_KEY:API_SECRET@CLOUD_NAME; image uploads are off");
            }
        } else {
            log.info("CLOUDINARY_URL is not set; image uploads are off until it is added");
        }
        this.apiKey = key;
        this.apiSecret = secret;
        this.cloudName = cloud;
    }

    /** Forgives how the value is usually pasted: with the variable name in front (the dashboard's copy button adds it) or in quotes. */
    static String tidy(String raw) {
        String v = raw.trim();
        while (v.regionMatches(true, 0, "CLOUDINARY_URL=", 0, "CLOUDINARY_URL=".length())) {
            v = v.substring("CLOUDINARY_URL=".length()).trim();
        }
        if (v.length() >= 2 && (v.charAt(0) == '"' || v.charAt(0) == '\'') && v.charAt(v.length() - 1) == v.charAt(0)) {
            v = v.substring(1, v.length() - 1).trim();
        }
        return v;
    }

    @Override
    public boolean configured() {
        return cloudName != null;
    }

    @Override
    public UploadTicket signUpload(MediaFolder folder) {
        requireConfigured();
        long timestamp = Instant.now().getEpochSecond();
        Map<String, String> toSign = new TreeMap<>();
        toSign.put("allowed_formats", ALLOWED_FORMATS);
        toSign.put("folder", folder.path());
        toSign.put("timestamp", Long.toString(timestamp));
        return new UploadTicket(cloudName, apiKey, timestamp, sign(toSign), folder.path(), ALLOWED_FORMATS,
                "https://api.cloudinary.com/v1_1/" + cloudName + "/image/upload", MAX_BYTES);
    }

    @Override
    public String verifyUpload(UploadReceipt receipt, MediaFolder folder) {
        requireConfigured();
        String publicId = receipt.publicId() == null ? "" : receipt.publicId().trim();
        if (!SAFE_PUBLIC_ID.matcher(publicId).matches() || publicId.contains("..")
                || !publicId.startsWith(folder.path() + "/")) {
            throw ApiException.rule("That image was not uploaded for this purpose. Please upload it again");
        }
        Map<String, String> signed = new TreeMap<>();
        signed.put("public_id", publicId);
        signed.put("version", String.valueOf(receipt.version()));
        String expected = sign(signed);
        boolean ok = receipt.signature() != null && MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), receipt.signature().trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
        if (!ok) {
            throw ApiException.rule("The upload could not be verified. Please upload the image again");
        }
        return publicId;
    }

    @Override
    public String url(String publicId, ImageVariant variant) {
        if (!configured() || publicId == null || publicId.isBlank()) {
            return null;
        }
        return "https://res.cloudinary.com/" + cloudName + "/image/upload/f_auto,q_auto," + variant.transformation()
                + "/" + publicId;
    }

    @Override
    public void delete(String publicId) {
        if (!configured() || publicId == null || !isManaged(publicId)) {
            return; // only ever remove files this app created
        }
        try {
            long timestamp = Instant.now().getEpochSecond();
            Map<String, String> params = new TreeMap<>();
            params.put("invalidate", "true");
            params.put("public_id", publicId);
            params.put("timestamp", Long.toString(timestamp));
            Map<String, String> form = new TreeMap<>(params);
            form.put("api_key", apiKey);
            form.put("signature", sign(params));
            transport.destroy(cloudName, form);
        } catch (Exception e) {
            log.warn("Could not delete image {} from Cloudinary: {}", publicId, e.toString());
        }
    }

    private static boolean isManaged(String publicId) {
        if (!SAFE_PUBLIC_ID.matcher(publicId).matches() || publicId.contains("..")) {
            return false;
        }
        for (MediaFolder f : MediaFolder.values()) {
            if (publicId.startsWith(f.path() + "/")) {
                return true;
            }
        }
        return false;
    }

    private void requireConfigured() {
        if (!configured()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.MEDIA_NOT_CONFIGURED,
                    "Image storage is not set up yet. Ask the owner to add the Cloudinary settings");
        }
    }

    /** Cloudinary's rule: sorted "k=v" pairs joined with &amp;, secret appended, SHA-1, lower-case hex. */
    private String sign(Map<String, String> sortedParams) {
        StringBuilder sb = new StringBuilder();
        sortedParams.forEach((k, v) -> {
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(k).append('=').append(v);
        });
        sb.append(apiSecret);
        try {
            byte[] digest = MessageDigest.getInstance("SHA-1").digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
