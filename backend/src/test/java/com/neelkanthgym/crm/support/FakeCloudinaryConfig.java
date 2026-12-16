package com.neelkanthgym.crm.support;

import com.neelkanthgym.crm.media.CloudinaryTransport;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Replaces the outbound Cloudinary call in tests and remembers what would have been deleted. */
@TestConfiguration
public class FakeCloudinaryConfig {

    public static final String SECRET = "testsecret";
    public static final List<String> DESTROYED = new CopyOnWriteArrayList<>();

    @Bean
    @Primary
    CloudinaryTransport fakeCloudinaryTransport() {
        return (cloud, form) -> DESTROYED.add(form.get("public_id"));
    }

    /** A receipt exactly as Cloudinary would sign it for an upload of {@code publicId}. */
    public static Map<String, Object> receipt(String publicId) {
        long version = 1700000000L;
        return Map.of("publicId", publicId, "version", version, "signature", sha1("public_id=" + publicId + "&version=" + version + SECRET));
    }

    public static String sha1(String s) {
        try {
            StringBuilder hex = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-1").digest(s.getBytes(StandardCharsets.UTF_8))) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
