package com.neelkanthgym.crm.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.neelkanthgym.crm.security.Role;
import com.neelkanthgym.crm.staff.Staff;
import com.neelkanthgym.crm.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = {
    "app.bootstrap.superadmin-email=Owner@Example.com",
    "app.bootstrap.superadmin-phone=98100 11111",
    "app.bootstrap.superadmin-username=Owner",
    "app.bootstrap.owner-email=Gym.Owner@Example.com",
    "app.bootstrap.owner-name=Gym Owner"
})
class BootstrapSuperAdminTest extends IntegrationTest {

    @Autowired
    BootstrapSuperAdminRunner runner;

    @Test
    @Transactional
    void theOwnersPublicProfileMovesToTheNewOwnerAccount() {
        Staff old = new Staff();
        old.setUsername("oldowner");
        old.setEmail("old.owner@example.com");
        old.setLoginEnabled(true);
        old.setActive(true);
        old.getRoles().add(Role.SUPER_ADMIN);
        old.setFullName("Gym Owner");
        old.setBio("Founded the gym");
        old.setWebsiteTitle("Owner, Neelkanth Gym");
        old.setShowOnWebsite(true);
        old.setOwner(true);
        old.setPhotoPublicId("neelkanthgym/staff/owner1");
        old.setPhotoUrl("https://res.cloudinary.com/x/owner1");
        staffRepository.saveAndFlush(old);

        runner.run(null);

        Staff moved = staffRepository.findByEmailIgnoreCase("gym.owner@example.com").orElseThrow();
        assertThat(moved.isOwner()).isTrue();
        assertThat(moved.getBio()).isEqualTo("Founded the gym");
        assertThat(moved.getWebsiteTitle()).isEqualTo("Owner, Neelkanth Gym");
        assertThat(moved.isShowOnWebsite()).isTrue();
        assertThat(moved.getPhotoPublicId()).isEqualTo("neelkanthgym/staff/owner1");
        Staff former = staffRepository.findById(old.getId()).orElseThrow();
        assertThat(former.isOwner()).isFalse();
        assertThat(former.isShowOnWebsite()).isFalse();
        assertThat(former.getPhotoPublicId()).isNull();
        assertThat(former.getBio()).isNull();
        assertThat(former.getFullName()).isNull(); // it was the owner's name
    }

    @Test
    @Transactional
    void createsTheFirstSuperAdminOnlyOnce() {
        runner.run(null);
        Staff owner = staffRepository.findByEmailIgnoreCase("owner@example.com").orElseThrow();
        assertThat(owner.getUsername()).isEqualTo("owner");
        assertThat(owner.getPhone()).isEqualTo("+919810011111");
        assertThat(owner.getRoles()).containsExactly(Role.SUPER_ADMIN);
        assertThat(owner.canSignIn()).isTrue();

        // the gym owner is a second SuperAdmin who carries the owner title
        Staff gymOwner = staffRepository.findByEmailIgnoreCase("gym.owner@example.com").orElseThrow();
        assertThat(gymOwner.getRoles()).containsExactly(Role.SUPER_ADMIN);
        assertThat(gymOwner.isOwner()).isTrue();
        assertThat(gymOwner.getFullName()).isEqualTo("Gym Owner");
        assertThat(gymOwner.getUsername()).isEqualTo("gym.owner");
        assertThat(gymOwner.canSignIn()).isTrue();
        assertThat(owner.isOwner()).isFalse();

        runner.run(null); // second run is a no-op
        assertThat(staffRepository.count()).isEqualTo(2);
    }
}
