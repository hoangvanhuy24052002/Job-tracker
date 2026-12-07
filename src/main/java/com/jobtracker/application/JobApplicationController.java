package com.jobtracker.application;

import com.jobtracker.application.dto.JobApplicationRequest;
import com.jobtracker.application.dto.JobApplicationResponse;
import com.jobtracker.common.PageResponse;
import com.jobtracker.security.AuthUser;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/applications")
public class JobApplicationController {

    private final JobApplicationService service;

    public JobApplicationController(JobApplicationService service) {
        this.service = service;
    }

    /** Example: GET /api/applications?status=INTERVIEW&page=0&size=10&sort=appliedDate,desc */
    @GetMapping
    public PageResponse<JobApplicationResponse> list(
            @AuthenticationPrincipal AuthUser user,
            @RequestParam(required = false) ApplicationStatus status,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.findAll(user.id(), status, pageable);
    }

    @GetMapping("/{id}")
    public JobApplicationResponse get(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return service.findById(user.id(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public JobApplicationResponse create(@AuthenticationPrincipal AuthUser user,
                                         @Valid @RequestBody JobApplicationRequest request) {
        return service.create(user.id(), request);
    }

    @PutMapping("/{id}")
    public JobApplicationResponse update(@AuthenticationPrincipal AuthUser user,
                                         @PathVariable Long id,
                                         @Valid @RequestBody JobApplicationRequest request) {
        return service.update(user.id(), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        service.delete(user.id(), id);
    }
}
