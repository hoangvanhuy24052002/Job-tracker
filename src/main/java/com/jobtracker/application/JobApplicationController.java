package com.jobtracker.application;

import com.jobtracker.application.dto.JobApplicationRequest;
import com.jobtracker.application.dto.JobApplicationResponse;
import com.jobtracker.security.AuthUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/applications")
public class JobApplicationController {

    private final JobApplicationService service;

    public JobApplicationController(JobApplicationService service) {
        this.service = service;
    }

    @GetMapping
    public List<JobApplicationResponse> list(@AuthenticationPrincipal AuthUser user) {
        return service.findAll(user.id());
    }

    @GetMapping("/{id}")
    public JobApplicationResponse get(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return service.findById(user.id(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public JobApplicationResponse create(@AuthenticationPrincipal AuthUser user,
                                         @RequestBody JobApplicationRequest request) {
        return service.create(user.id(), request);
    }

    @PutMapping("/{id}")
    public JobApplicationResponse update(@AuthenticationPrincipal AuthUser user,
                                         @PathVariable Long id,
                                         @RequestBody JobApplicationRequest request) {
        return service.update(user.id(), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        service.delete(user.id(), id);
    }
}
