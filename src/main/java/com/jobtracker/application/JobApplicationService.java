package com.jobtracker.application;

import com.jobtracker.application.dto.JobApplicationRequest;
import com.jobtracker.application.dto.JobApplicationResponse;
import com.jobtracker.common.NotFoundException;
import com.jobtracker.user.User;
import com.jobtracker.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class JobApplicationService {

    private final JobApplicationRepository applicationRepository;
    private final UserRepository userRepository;

    public JobApplicationService(JobApplicationRepository applicationRepository, UserRepository userRepository) {
        this.applicationRepository = applicationRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<JobApplicationResponse> findAll(Long userId) {
        return applicationRepository.findByUserId(userId).stream()
                .map(JobApplicationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public JobApplicationResponse findById(Long userId, Long id) {
        return JobApplicationResponse.from(getOwned(userId, id));
    }

    public JobApplicationResponse create(Long userId, JobApplicationRequest request) {
        User user = userRepository.getReferenceById(userId);
        JobApplication app = new JobApplication(user, request.company(), request.position(), request.status());
        applyOptionalFields(app, request);
        return JobApplicationResponse.from(applicationRepository.save(app));
    }

    public JobApplicationResponse update(Long userId, Long id, JobApplicationRequest request) {
        JobApplication app = getOwned(userId, id);
        app.setCompany(request.company());
        app.setPosition(request.position());
        app.setStatus(request.status());
        applyOptionalFields(app, request);
        return JobApplicationResponse.from(applicationRepository.saveAndFlush(app));
    }

    public void delete(Long userId, Long id) {
        applicationRepository.delete(getOwned(userId, id));
    }

    /**
     * Loads an application only if it belongs to the given user. Another user's
     * application is reported as "not found" so its existence is not revealed.
     */
    JobApplication getOwned(Long userId, Long id) {
        return applicationRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new NotFoundException("Application " + id + " not found"));
    }

    private static void applyOptionalFields(JobApplication app, JobApplicationRequest request) {
        app.setJobUrl(request.jobUrl());
        app.setLocation(request.location());
        app.setSalaryRange(request.salaryRange());
        app.setAppliedDate(request.appliedDate());
    }
}
