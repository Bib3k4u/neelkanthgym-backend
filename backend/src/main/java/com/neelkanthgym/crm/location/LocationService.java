package com.neelkanthgym.crm.location;

import com.neelkanthgym.crm.audit.AuditService;
import com.neelkanthgym.crm.common.error.ApiException;
import com.neelkanthgym.crm.common.error.ErrorCode;
import com.neelkanthgym.crm.common.util.PhoneNumbers;
import com.neelkanthgym.crm.location.LocationDtos.CreateLocationRequest;
import com.neelkanthgym.crm.location.LocationDtos.LocationResponse;
import com.neelkanthgym.crm.location.LocationDtos.UpdateLocationRequest;
import com.neelkanthgym.crm.security.AccessPolicy;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LocationService {

    private static final String ENTITY = "LOCATION";

    private final LocationRepository repository;
    private final AccessPolicy access;
    private final AuditService audit;
    private final List<LocationDependency> dependencies;

    @Transactional
    public LocationResponse create(CreateLocationRequest req) {
        String code = req.code().trim().toUpperCase();
        String name = req.name().trim();
        if (repository.existsByCodeIgnoreCase(code)) {
            throw ApiException.duplicate("Location code is already in use");
        }
        if (repository.existsByNameIgnoreCase(name)) {
            throw ApiException.duplicate("Location name is already in use");
        }
        Location location = new Location();
        location.setCode(code);
        apply(location, name, req.addressLine(), req.country(), req.city(), req.state(), req.pincode(), req.phone(),
                req.whatsappNumber(), req.email(), req.mapLink(), req.mapEmbedUrl());
        repository.saveAndFlush(location);
        audit.record("LOCATION_CREATED", ENTITY, location.getId(), location.getId(), null, snapshot(location));
        return LocationResponse.from(location);
    }

    @Transactional
    public LocationResponse update(UUID id, UpdateLocationRequest req) {
        Location location = find(id);
        String name = req.name().trim();
        if (repository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw ApiException.duplicate("Location name is already in use");
        }
        Map<String, Object> before = snapshot(location);
        apply(location, name, req.addressLine(), req.country(), req.city(), req.state(), req.pincode(), req.phone(),
                req.whatsappNumber(), req.email(), req.mapLink(), req.mapEmbedUrl());
        repository.saveAndFlush(location);
        audit.record("LOCATION_UPDATED", ENTITY, id, id, before, snapshot(location));
        return LocationResponse.from(location);
    }

    @Transactional
    public LocationResponse setActive(UUID id, boolean active) {
        Location location = find(id);
        if (location.isActive() != active) {
            Map<String, Object> before = snapshot(location);
            location.setActive(active);
            repository.saveAndFlush(location);
            audit.record(active ? "LOCATION_ACTIVATED" : "LOCATION_DEACTIVATED", ENTITY, id, id, before,
                    snapshot(location));
        }
        return LocationResponse.from(location);
    }

    /**
     * Permanently removes a location that was never really used (a mistake or a trial). Anything with
     * history must be deactivated instead; each module reports what keeps a location alive.
     */
    @Transactional
    public void delete(UUID id) {
        Location location = find(id);
        List<String> blockers = dependencies.stream().flatMap(d -> d.blocker(id).stream()).toList();
        if (!blockers.isEmpty()) {
            throw ApiException.rule("%s cannot be deleted because %s. Deactivate it instead.".formatted(
                    location.getName(), String.join(" and ", blockers)));
        }
        Map<String, Object> before = snapshot(location);
        dependencies.forEach(d -> d.cleanup(id));
        repository.delete(location);
        repository.flush();
        audit.record("LOCATION_DELETED", ENTITY, id, id, before, null);
    }

    @Transactional(readOnly = true)
    public LocationResponse get(UUID id) {
        access.requireLocation(id);
        return LocationResponse.from(find(id));
    }

    /** SuperAdmin sees every location; everyone else only their assigned ones. */
    @Transactional(readOnly = true)
    public List<LocationResponse> list() {
        List<Location> locations = access.isUnrestricted()
                ? repository.findAllByOrderByNameAsc()
                : repository.findAllByIdInOrderByNameAsc(access.visibleLocationIds());
        return locations.stream().map(LocationResponse::from).toList();
    }

    /** Used by other modules: every id must be an existing, active location. */
    @Transactional(readOnly = true)
    public void requireActiveLocations(Set<UUID> ids) {
        if (ids.isEmpty()) {
            return;
        }
        long found = repository.findAllByIdInAndActiveTrue(ids).size();
        if (found != ids.size()) {
            throw ApiException.rule("One or more locations do not exist or are inactive");
        }
    }

    private Location find(UUID id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("Location"));
    }

    private static void apply(Location l, String name, String address, String country, String city, String state,
            String pincode, String phone, String whatsapp, String email, String mapLink, String mapEmbed) {
        l.setName(name);
        l.setAddressLine(address.trim());
        String countryName = country == null || country.isBlank() ? "India" : country.trim();
        l.setCountry(countryName);
        l.setCity(blankToNull(city));
        l.setState(blankToNull(state));
        String postalCode = blankToNull(pincode);
        if (postalCode != null && "India".equalsIgnoreCase(countryName) && !postalCode.matches("^[0-9]{6}$")) {
            throw ApiException.badRequest(ErrorCode.VALIDATION_FAILED, "Pincode must be 6 digits");
        }
        l.setPincode(postalCode);
        l.setPhone(phone == null || phone.isBlank() ? null : PhoneNumbers.normalize(phone));
        l.setWhatsappNumber(whatsapp == null || whatsapp.isBlank() ? null : PhoneNumbers.normalize(whatsapp));
        l.setEmail(email == null || email.isBlank() ? null : email.trim().toLowerCase());
        l.setMapLink(blankToNull(mapLink));
        l.setMapEmbedUrl(blankToNull(mapEmbed));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static Map<String, Object> snapshot(Location l) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", l.getName());
        m.put("code", l.getCode());
        m.put("addressLine", l.getAddressLine());
        m.put("country", l.getCountry());
        m.put("phone", l.getPhone());
        m.put("whatsappNumber", l.getWhatsappNumber());
        m.put("email", l.getEmail());
        m.put("active", l.isActive());
        return m;
    }
}
