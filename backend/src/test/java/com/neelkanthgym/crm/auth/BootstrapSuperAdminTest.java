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
    "app.bootstrap.superadmin-username=Owner"
})
class BootstrapSuperAdminTest extends IntegrationTest {

    @Autowired
    BootstrapSuperAdminRunner runner;

    @Test
    @Transactional
    void createsTheFirstSuperAdminOnlyOnce() {
        runner.run(null);
        Staff owner = staffRepository.findByEmailIgnoreCase("owner@example.com").orElseThrow();
        assertThat(owner.getUsername()).isEqualTo("owner");
        assertThat(owner.getPhone()).isEqualTo("+919810011111");
        assertThat(owner.getRoles()).containsExactly(Role.SUPER_ADMIN);
        assertThat(owner.canSignIn()).isTrue();

        runner.run(null); // second run is a no-op
        assertThat(staffRepository.count()).isEqualTo(1);
    }
}
