package com.neelkanthgym.crm.staff;

import com.neelkanthgym.crm.audit.AuditService;
import com.neelkanthgym.crm.common.error.ApiException;
import com.neelkanthgym.crm.common.util.PhoneNumbers;
import com.neelkanthgym.crm.common.web.PageResponse;
import com.neelkanthgym.crm.common.web.Paging;
import com.neelkanthgym.crm.location.LocationService;
import com.neelkanthgym.crm.media.MediaStorage;
import com.neelkanthgym.crm.security.CurrentUser;
import com.neelkanthgym.crm.security.Permission;
import com.neelkanthgym.crm.security.Role;
import com.neelkanthgym.crm.security.StaffAccessChangedEvent;
import com.neelkanthgym.crm.security.StaffPrincipal;
import com.neelkanthgym.crm.staff.StaffDtos.CreateStaffRequest;
import com.neelkanthgym.crm.staff.StaffDtos.StaffResponse;
import com.neelkanthgym.crm.staff.StaffDtos.UpdateSelfProfileRequest;
import com.neelkanthgym.crm.staff.StaffDtos.UpdateStaffAccessRequest;
import com.neelkanthgym.crm.staff.StaffDtos.UpdateStaffProfileRequest;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Staff lifecycle and access. All writes are SuperAdmin only (enforced on the controller); this
 * class enforces the data rules (uniqueness, locations, last-SuperAdmin protection) and audits.
 */
@Service
@RequiredArgsConstructor
public class StaffService {

    private static final String ENTITY = "STAFF";

    private final StaffRepository repository;
    private final LocationService locations;
    private final CurrentUser currentUser;
    private final AuditService audit;
    private final ApplicationEventPublisher events;
    private final MediaStorage media;

    // ---------------------------------------------------------------- create

    @Transactional
    public StaffResponse create(CreateStaffRequest req) {
        Staff staff = new Staff();
        String phone = normalizePhone(req.phone());
        String email = normalizeEmail(req.email());
        String username = req.username() == null || req.username().isBlank()
                ? generateUsername(req.fullName(), phone) : normalizeUsername(req.username());
        assertUnique(null, username, phone, email);

        Set<UUID> locationIds = req.locationIds() == null ? Set.of() : req.locationIds();
        validateAccess(req.roles(), locationIds, req.loginEnabled(), email);
        locations.requireActiveLocations(locationIds);

        staff.setUsername(username);
        staff.setPhone(phone);
        staff.setEmail(email);
        staff.setFullName(blankToNull(req.fullName()));
        staff.setLoginEnabled(req.loginEnabled());
        staff.setActive(true);
        staff.getRoles().addAll(req.roles());
        staff.getLocationIds().addAll(locationIds);
        repository.saveAndFlush(staff);

        audit.record("STAFF_CREATED", ENTITY, staff.getId(), null, null, snapshot(staff));
        return StaffResponse.from(staff);
    }

    /** Creates the first SuperAdmin from configuration. No caller exists yet, so no permission check. */
    @Transactional
    public Staff createBootstrapSuperAdmin(String username, String phone, String email) {
        Staff staff = new Staff();
        staff.setUsername(normalizeUsername(username));
        staff.setPhone(PhoneNumbers.normalize(phone));
        staff.setEmail(normalizeEmail(email));
        staff.setLoginEnabled(true);
        staff.setActive(true);
        staff.getRoles().add(Role.SUPER_ADMIN);
        assertUnique(null, staff.getUsername(), staff.getPhone(), staff.getEmail());
        repository.saveAndFlush(staff);
        audit.record("STAFF_BOOTSTRAPPED", ENTITY, staff.getId(), null, null, snapshot(staff));
        return staff;
    }

    /**
     * Creates the gym owner as a SuperAdmin and takes the owner title from whoever held it. Does nothing,
     * and returns false, when an account with that email already exists.
     */
    @Transactional
    public boolean createBootstrapOwner(String email, String fullName, String phone) {
        String normalizedEmail = normalizeEmail(email);
        if (repository.existsByEmailIgnoreCase(normalizedEmail)) {
            return false;
        }
        String normalizedPhone = normalizePhone(phone);
        String name = blankToNull(fullName);
        Staff staff = new Staff();
        staff.setUsername(generateUsername(name != null ? name : normalizedEmail.substring(0, normalizedEmail.indexOf('@')),
                normalizedPhone));
        staff.setPhone(normalizedPhone);
        staff.setEmail(normalizedEmail);
        staff.setFullName(name);
        staff.setLoginEnabled(true);
        staff.setActive(true);
        staff.getRoles().add(Role.SUPER_ADMIN);
        assertUnique(null, staff.getUsername(), staff.getPhone(), staff.getEmail());
        repository.saveAndFlush(staff); // gives the new account its id
        for (Staff previous : repository.findAllByOwnerTrueAndIdNot(staff.getId())) {
            handOverPublicProfile(previous, staff);
            previous.setOwner(false);
            repository.saveAndFlush(previous);
        }
        staff.setOwner(true);
        staff.setWebsiteOrder(0);
        repository.saveAndFlush(staff);
        audit.record("STAFF_BOOTSTRAPPED", ENTITY, staff.getId(), null, null, snapshot(staff));
        return true;
    }

    /**
     * The owner's public profile (photo, bio, title, whether shown) belongs to the owner title, not to the
     * login that happened to hold it. When the title moves to a new account the profile moves with it, so
     * the website keeps showing the owner. The old account is no longer listed there.
     */
    private void handOverPublicProfile(Staff from, Staff to) {
        String name = to.getFullName() != null ? to.getFullName() : from.getFullName();
        String bio = from.getBio();
        String title = from.getWebsiteTitle();
        boolean shown = from.isShowOnWebsite();
        String photoId = from.getPhotoPublicId();
        String photoUrl = from.getPhotoUrl();

        if (from.getFullName() != null && from.getFullName().equals(name)) {
            from.setFullName(null); // the name was the owner's, not this account holder's
        }
        from.setBio(null);
        from.setWebsiteTitle(null);
        from.setShowOnWebsite(false);
        from.setPhotoPublicId(null); // one uploaded file belongs to one person: let go before the other takes it
        from.setPhotoUrl(null);
        repository.saveAndFlush(from);

        to.setFullName(name);
        to.setBio(bio);
        to.setWebsiteTitle(title);
        to.setShowOnWebsite(shown);
        to.setPhotoPublicId(photoId);
        to.setPhotoUrl(photoUrl);
    }

    // ------------------------------------------------------------------ read

    @Transactional(readOnly = true)
    public StaffResponse get(UUID id) {
        Staff staff = find(id);
        assertCanView(staff);
        return StaffResponse.from(staff);
    }

    /** Used when a session starts: no permission check, the caller was just authenticated. */
    @Transactional(readOnly = true)
    public StaffResponse getForSession(UUID id) {
        return StaffResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public StaffResponse me() {
        return StaffResponse.from(find(currentUser.require().id()));
    }

    @Transactional(readOnly = true)
    public PageResponse<StaffResponse> search(String q, Role role, UUID locationId, Boolean active, Integer page,
            Integer size) {
        StaffPrincipal me = currentUser.require();
        Set<UUID> scope = me.isSuperAdmin() ? null : me.locationIds();
        Page<Staff> result = repository.findAll(
                StaffSpecifications.filter(q, role, locationId, active, scope),
                Paging.of(page, size, Sort.by("username").ascending()));
        return PageResponse.of(result, StaffResponse::from);
    }

    // ---------------------------------------------------------------- update

    @Transactional
    public StaffResponse updateProfile(UUID id, UpdateStaffProfileRequest req) {
        Staff staff = find(id);
        String username = normalizeUsername(req.username());
        String phone = normalizePhone(req.phone());
        String email = normalizeEmail(req.email());
        assertUnique(id, username, phone, email);
        if (staff.isLoginEnabled() && email == null) {
            throw ApiException.rule("Email is required while login is enabled. Disable login first");
        }
        Map<String, Object> before = snapshot(staff);
        staff.setUsername(username);
        staff.setPhone(phone);
        staff.setEmail(email);
        staff.setFullName(blankToNull(req.fullName()));
        staff.setBio(blankToNull(req.bio()));
        applyManualPhotoLink(staff, req.photoUrl());
        repository.saveAndFlush(staff);
        audit.record("STAFF_UPDATED", ENTITY, id, null, before, snapshot(staff));
        return StaffResponse.from(staff);
    }

    @Transactional
    public StaffResponse updateSelf(UpdateSelfProfileRequest req) {
        Staff staff = find(currentUser.require().id());
        Map<String, Object> before = snapshot(staff);
        staff.setFullName(blankToNull(req.fullName()));
        staff.setBio(blankToNull(req.bio()));
        applyManualPhotoLink(staff, req.photoUrl());
        repository.saveAndFlush(staff);
        audit.record("STAFF_SELF_UPDATED", ENTITY, staff.getId(), null, before, snapshot(staff));
        return StaffResponse.from(staff);
    }

    @Transactional
    public StaffResponse updateAccess(UUID id, UpdateStaffAccessRequest req) {
        Staff staff = find(id);
        UUID me = currentUser.require().id();
        Set<UUID> newLocations = req.locationIds() == null ? Set.of() : req.locationIds();
        Map<Permission, Boolean> newOverrides = req.permissionOverrides() == null
                ? Map.of() : req.permissionOverrides();
        for (Map.Entry<Permission, Boolean> entry : newOverrides.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                throw ApiException.rule("Permission overrides must be true or false");
            }
        }

        validateAccess(req.roles(), newLocations, req.loginEnabled(), staff.getEmail());
        Set<UUID> added = new HashSet<>(newLocations);
        added.removeAll(staff.getLocationIds());
        locations.requireActiveLocations(added);

        boolean willBeActiveSuperAdmin = req.active() && req.loginEnabled() && req.roles().contains(Role.SUPER_ADMIN);
        if (staff.isActiveSuperAdmin() && !willBeActiveSuperAdmin) {
            if (staff.getId().equals(me)) {
                throw ApiException.rule("You cannot remove your own SuperAdmin access");
            }
            assertNotLastSuperAdmin();
        }

        boolean couldSignIn = staff.canSignIn();
        Map<String, Object> before = snapshot(staff);

        staff.getRoles().clear();
        staff.getRoles().addAll(req.roles());
        staff.getLocationIds().clear();
        staff.getLocationIds().addAll(newLocations);
        staff.setLoginEnabled(req.loginEnabled());
        staff.setActive(req.active());
        staff.getPermissionOverrides().clear();
        staff.getPermissionOverrides().putAll(newOverrides);
        repository.saveAndFlush(staff);

        boolean revoke = couldSignIn && !staff.canSignIn();
        events.publishEvent(new StaffAccessChangedEvent(id, revoke));
        audit.record("STAFF_ACCESS_UPDATED", ENTITY, id, null, before, snapshot(staff));
        return StaffResponse.from(staff);
    }

    /** Soft delete: the record is hidden and sessions end, but history keeps pointing at it. */
    @Transactional
    public void delete(UUID id) {
        Staff staff = find(id);
        if (staff.getId().equals(currentUser.require().id())) {
            throw ApiException.rule("You cannot delete your own account");
        }
        if (staff.isActiveSuperAdmin()) {
            assertNotLastSuperAdmin();
        }
        Map<String, Object> before = snapshot(staff);
        staff.setDeletedAt(Instant.now());
        staff.setActive(false);
        staff.setLoginEnabled(false);
        repository.saveAndFlush(staff);
        events.publishEvent(new StaffAccessChangedEvent(id, true));
        events.publishEvent(new com.neelkanthgym.crm.security.StaffRemovedEvent(id));
        audit.record("STAFF_DELETED", ENTITY, id, null, before, null);
    }

    // ------------------------------------------------------- used by sign-in

    /**
     * Resolves a verified Google email to a staff member who may sign in, recording the login time.
     * Empty for unknown, inactive, deleted or login-disabled accounts (deliberately not distinguished).
     */
    @Transactional
    public Optional<UUID> authenticateByEmail(String email) {
        return repository.findByEmailIgnoreCase(email.trim())
                .filter(Staff::canSignIn)
                .map(staff -> {
                    staff.setLastLoginAt(Instant.now());
                    return staff.getId();
                });
    }

    @Transactional(readOnly = true)
    public boolean superAdminExists() {
        return repository.countWithRole(Role.SUPER_ADMIN) > 0;
    }

    // --------------------------------------------------------------- helpers

    private Staff find(UUID id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("Staff member"));
    }

    private void assertCanView(Staff target) {
        StaffPrincipal me = currentUser.require();
        if (me.id().equals(target.getId())) {
            return;
        }
        if (!me.has(Permission.STAFF_VIEW)) {
            throw ApiException.forbidden("You do not have permission to do this");
        }
        if (!me.isSuperAdmin() && Collections.disjoint(me.locationIds(), target.getLocationIds())) {
            throw ApiException.notFound("Staff member");
        }
    }

    private void assertNotLastSuperAdmin() {
        if (repository.countActiveSignInWithRole(Role.SUPER_ADMIN) <= 1) {
            throw ApiException.rule("At least one active SuperAdmin who can sign in must remain");
        }
    }

    private void assertUnique(UUID selfId, String username, String phone, String email) {
        boolean usernameTaken = selfId == null
                ? repository.existsByUsername(username) : repository.existsByUsernameAndIdNot(username, selfId);
        if (usernameTaken) {
            throw ApiException.duplicate("Username is already in use");
        }
        if (phone != null) {
            boolean phoneTaken = selfId == null
                    ? repository.existsByPhone(phone) : repository.existsByPhoneAndIdNot(phone, selfId);
            if (phoneTaken) {
                throw ApiException.duplicate("Phone number is already in use");
            }
        }
        if (email != null) {
            boolean emailTaken = selfId == null
                    ? repository.existsByEmailIgnoreCase(email) : repository.existsByEmailIgnoreCaseAndIdNot(email, selfId);
            if (emailTaken) {
                throw ApiException.duplicate("Email is already in use");
            }
        }
    }

    private static void validateAccess(Set<Role> roles, Set<UUID> locationIds, boolean loginEnabled, String email) {
        if (roles.isEmpty()) {
            throw ApiException.rule("At least one role is required");
        }
        if (!roles.contains(Role.SUPER_ADMIN) && locationIds.isEmpty()) {
            throw ApiException.rule("Assign at least one location");
        }
        if (loginEnabled && email == null) {
            throw ApiException.rule("An email (the Google account) is required to enable login");
        }
    }

    private static String normalizePhone(String raw) {
        return raw == null || raw.isBlank() ? null : PhoneNumbers.normalize(raw);
    }

    /** "Sam Kumar" becomes sam.kumar, with a number added if that is taken. */
    private String generateUsername(String fullName, String phone) {
        String base = fullName == null ? "" : fullName.trim().toLowerCase()
                .replaceAll("[^a-z0-9]+", ".").replaceAll("^\\.+|\\.+$", "");
        if (base.length() > 26) {
            base = base.substring(0, 26).replaceAll("\\.+$", "");
        }
        if (base.length() < 3) {
            base = phone != null ? "staff" + phone.substring(phone.length() - 4) : "staff";
        }
        String candidate = base;
        for (int n = 2; repository.existsByUsername(candidate); n++) {
            candidate = base + n;
        }
        return candidate;
    }

    private static String normalizeUsername(String raw) {
        return raw.trim().toLowerCase();
    }

    private static String normalizeEmail(String raw) {
        return raw == null || raw.isBlank() ? null : raw.trim().toLowerCase();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    /**
     * Photos are normally uploaded (see StaffPhotoService). A pasted link is still accepted: null leaves the
     * photo alone, blank removes it, a different link replaces it (and removes an uploaded file that it displaces).
     */
    private void applyManualPhotoLink(Staff staff, String photoUrl) {
        if (photoUrl == null) {
            return;
        }
        String link = blankToNull(photoUrl);
        if (Objects.equals(link, staff.getPhotoUrl())) {
            return;
        }
        String displaced = staff.getPhotoPublicId();
        staff.setPhotoUrl(link);
        staff.setPhotoPublicId(null);
        media.delete(displaced);
    }

    private static Map<String, Object> snapshot(Staff s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("username", s.getUsername());
        m.put("phone", s.getPhone());
        m.put("email", s.getEmail());
        m.put("fullName", s.getFullName());
        m.put("photoUrl", s.getPhotoUrl());
        m.put("roles", new TreeSet<>(s.getRoles()));
        m.put("locationIds", new TreeSet<>(s.getLocationIds()));
        m.put("loginEnabled", s.isLoginEnabled());
        m.put("active", s.isActive());
        m.put("permissionOverrides", new HashMap<>(s.getPermissionOverrides()));
        return m;
    }
}
