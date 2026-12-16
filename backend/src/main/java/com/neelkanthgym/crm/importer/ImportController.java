package com.neelkanthgym.crm.importer;

import com.neelkanthgym.crm.importer.ImportDtos.BatchView;
import com.neelkanthgym.crm.importer.ImportDtos.CommitResult;
import com.neelkanthgym.crm.importer.ImportDtos.DryRunResult;
import com.neelkanthgym.crm.importer.ImportDtos.ImportRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/imports")
@PreAuthorize("hasAuthority('IMPORT_RUN')")
@RequiredArgsConstructor
public class ImportController {

    private final ImportService service;

    @PostMapping("/dry-run")
    public DryRunResult dryRun(@Valid @RequestBody ImportRequest request) {
        return service.dryRun(request);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CommitResult commit(@Valid @RequestBody ImportRequest request) {
        return service.commit(request);
    }

    @PostMapping("/{id}/rollback")
    public BatchView rollback(@PathVariable UUID id) {
        return service.rollback(id);
    }

    @GetMapping
    public List<BatchView> history(@RequestParam(required = false) UUID locationId) {
        return service.history(locationId);
    }
}
