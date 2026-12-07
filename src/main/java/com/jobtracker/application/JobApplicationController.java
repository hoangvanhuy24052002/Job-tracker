package com.jobtracker.application;

import com.jobtracker.application.dto.JobApplicationRequest;
import com.jobtracker.application.dto.JobApplicationResponse;
import com.jobtracker.user.TemporaryUserProvider;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/applications")
public class JobApplicationController {

    private final JobApplicationService service;
    private final TemporaryUserProvider currentUser;

    public JobApplicationController(JobApplicationService service, TemporaryUserProvider currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<JobApplicationResponse> list() {
        return service.findAll(currentUser.currentUserId());
    }

    @GetMapping("/{id}")
    public JobApplicationResponse get(@PathVariable Long id) {
        return service.findById(currentUser.currentUserId(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public JobApplicationResponse create(@RequestBody JobApplicationRequest request) {
        return service.create(currentUser.currentUserId(), request);
    }

    @PutMapping("/{id}")
    public JobApplicationResponse update(@PathVariable Long id, @RequestBody JobApplicationRequest request) {
        return service.update(currentUser.currentUserId(), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(currentUser.currentUserId(), id);
    }
}
