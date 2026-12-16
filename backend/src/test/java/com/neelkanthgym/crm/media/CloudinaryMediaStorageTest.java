package com.neelkanthgym.crm.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.neelkanthgym.crm.common.error.ApiException;
import com.neelkanthgym.crm.config.AppProperties;
import com.neelkanthgym.crm.media.MediaDtos.UploadReceipt;
import com.neelkanthgym.crm.media.MediaDtos.UploadTicket;
import com.neelkanthgym.crm.support.FakeCloudinaryConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class CloudinaryMediaStorageTest {

    private final List<Map<String, String>> destroyed = new ArrayList<>();
    private final CloudinaryTransport transport = (cloud, form) -> destroyed.add(form);

    private CloudinaryMediaStorage storage(String url) {
        return new CloudinaryMediaStorage(new AppProperties(null, null, new AppProperties.Media(url), null), transport);
    }

    private UploadReceipt receipt(String publicId, long version, String signature) {
        return new UploadReceipt(publicId, version, signature);
    }

    private String sig(String publicId, long version) {
        return FakeCloudinaryConfig.sha1("public_id=" + publicId + "&version=" + version + "s3cret");
    }

    @Test
    void blankOrMalformedSettingsSwitchUploadsOffWithoutFailingStartup() {
        assertThat(storage("").configured()).isFalse();
        assertThat(storage(null).configured()).isFalse();
        assertThat(storage("not-a-cloudinary-url").configured()).isFalse();
        assertThatThrownBy(() -> storage("").signUpload(MediaFolder.GALLERY))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        assertThat(storage("").url("neelkanthgym/gallery/a", ImageVariant.FULL)).isNull();
    }

    @Test
    void acceptsTheValueAsPastedFromTheDashboardOrWrappedInQuotes() {
        assertThat(storage("CLOUDINARY_URL=cloudinary://k123:s3cret@democloud").configured()).isTrue();
        assertThat(storage("CLOUDINARY_URL=CLOUDINARY_URL=cloudinary://k123:s3cret@democloud").configured()).isTrue();
        assertThat(storage("\"cloudinary://k123:s3cret@democloud\"").configured()).isTrue();
        assertThat(storage("  cloudinary://k123:s3cret@democloud  ").signUpload(MediaFolder.STAFF).cloudName()).isEqualTo("democloud");
        assertThat(storage("CLOUDINARY_URL=").configured()).isFalse();
    }

    @Test
    void uploadTicketIsSignedOverTheFolderAndNeverContainsTheSecret() {
        CloudinaryMediaStorage storage = storage("cloudinary://k123:s3cret@democloud");
        UploadTicket t = storage.signUpload(MediaFolder.STAFF);
        assertThat(t.cloudName()).isEqualTo("democloud");
        assertThat(t.apiKey()).isEqualTo("k123");
        assertThat(t.folder()).isEqualTo("neelkanthgym/staff");
        assertThat(t.uploadUrl()).isEqualTo("https://api.cloudinary.com/v1_1/democloud/image/upload");
        String expected = FakeCloudinaryConfig.sha1("allowed_formats=jpg,jpeg,png,webp&folder=neelkanthgym/staff&timestamp="
                + t.timestamp() + "s3cret");
        assertThat(t.signature()).isEqualTo(expected);
        assertThat(t.toString()).doesNotContain("s3cret");
    }

    @Test
    void acceptsOnlyUploadsCloudinaryReallySignedForThatFolder() {
        CloudinaryMediaStorage storage = storage("cloudinary://k123:s3cret@democloud");
        String id = "neelkanthgym/gallery/abc123";
        assertThat(storage.verifyUpload(receipt(id, 5, sig(id, 5)), MediaFolder.GALLERY)).isEqualTo(id);

        // wrong secret, tampered version, tampered id
        assertThatThrownBy(() -> storage.verifyUpload(receipt(id, 5, "0".repeat(40)), MediaFolder.GALLERY)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> storage.verifyUpload(receipt(id, 6, sig(id, 5)), MediaFolder.GALLERY)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> storage.verifyUpload(receipt(id + "x", 5, sig(id, 5)), MediaFolder.GALLERY)).isInstanceOf(ApiException.class);
        // a real upload into another folder cannot be reused for this purpose
        assertThatThrownBy(() -> storage.verifyUpload(receipt(id, 5, sig(id, 5)), MediaFolder.STAFF)).isInstanceOf(ApiException.class);
        // path tricks
        String sneaky = "neelkanthgym/gallery/../staff/x";
        assertThatThrownBy(() -> storage.verifyUpload(receipt(sneaky, 5, sig(sneaky, 5)), MediaFolder.GALLERY)).isInstanceOf(ApiException.class);
    }

    @Test
    void buildsCdnAddressesWithAutoFormatAndQuality() {
        CloudinaryMediaStorage storage = storage("cloudinary://k123:s3cret@democloud");
        assertThat(storage.url("neelkanthgym/gallery/abc", ImageVariant.FULL))
                .isEqualTo("https://res.cloudinary.com/democloud/image/upload/f_auto,q_auto,c_limit,w_1800,h_1800/neelkanthgym/gallery/abc");
    }

    @Test
    void deleteIsSignedAndOnlyTouchesFilesThisAppCreated() {
        CloudinaryMediaStorage storage = storage("cloudinary://k123:s3cret@democloud");
        storage.delete("somebody/elses/asset");
        storage.delete(null);
        assertThat(destroyed).isEmpty();
        storage.delete("neelkanthgym/staff/p1");
        assertThat(destroyed).hasSize(1);
        Map<String, String> form = destroyed.get(0);
        assertThat(form).containsEntry("public_id", "neelkanthgym/staff/p1").containsEntry("api_key", "k123");
        assertThat(form.get("signature")).isEqualTo(FakeCloudinaryConfig.sha1("invalidate=true&public_id=neelkanthgym/staff/p1&timestamp="
                + form.get("timestamp") + "s3cret"));
    }

    @Test
    void aFailingDeleteNeverThrows() {
        CloudinaryMediaStorage storage = new CloudinaryMediaStorage(
                new AppProperties(null, null, new AppProperties.Media("cloudinary://k:s@c"), null),
                (cloud, form) -> {
                    throw new java.io.IOException("down");
                });
        storage.delete("neelkanthgym/staff/p1");
    }
}
