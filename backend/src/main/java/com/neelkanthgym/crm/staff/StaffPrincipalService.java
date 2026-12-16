package com.neelkanthgym.crm.staff;

import com.neelkanthgym.crm.config.CacheConfig;
import com.neelkanthgym.crm.security.PrincipalProvider;
import com.neelkanthgym.crm.security.RolePermissions;
import com.neelkanthgym.crm.security.StaffAccessChangedEvent;
import com.neelkanthgym.crm.security.StaffPrincipal;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Loads the caller's current access for every authenticated request. Cached briefly (30 s) and
 * evicted the moment a staff member's access is changed, so revocation is effectively immediate.
 */
@Service
@RequiredArgsConstructor
public class StaffPrincipalService implements PrincipalProvider {

    private final StaffRepository repository;
    private final CacheManager cacheManager;

    @Override
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheConfig.STAFF_PRINCIPALS, key = "#staffId", unless = "#result == null")
    public Optional<StaffPrincipal> findActivePrincipal(UUID staffId) {
        return repository.findById(staffId)
                .filter(Staff::canSignIn)
                .map(s -> new StaffPrincipal(
                        s.getId(),
                        s.getUsername(),
                        Set.copyOf(s.getRoles()),
                        Set.copyOf(s.getLocationIds()),
                        Set.copyOf(RolePermissions.effective(s.getRoles(), s.getPermissionOverrides()))));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onAccessChanged(StaffAccessChangedEvent event) {
        Cache cache = cacheManager.getCache(CacheConfig.STAFF_PRINCIPALS);
        if (cache != null) {
            cache.evict(event.staffId());
        }
    }
}
