package com.neelkanthgym.crm.staff;

import com.neelkanthgym.crm.security.Role;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StaffRepository extends JpaRepository<Staff, UUID>, JpaSpecificationExecutor<Staff> {

    boolean existsByUsername(String username);

    boolean existsByUsernameAndIdNot(String username, UUID id);

    java.util.List<Staff> findAllByOwnerTrueAndIdNot(UUID id);

    boolean existsByPhone(String phone);

    boolean existsByPhoneAndIdNot(String phone, UUID id);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, UUID id);

    boolean existsByPhotoPublicIdAndIdNot(String photoPublicId, UUID id);

    java.util.List<Staff> findAllByShowOnWebsiteTrueAndActiveTrueOrderByWebsiteOrderAscFullNameAsc();

    Optional<Staff> findByEmailIgnoreCase(String email);

    @Query("select count(s) from Staff s where :role member of s.roles")
    long countWithRole(@Param("role") Role role);

    @Query("select count(s) from Staff s where s.active = true and s.loginEnabled = true and :role member of s.roles")
    long countActiveSignInWithRole(@Param("role") Role role);
}
