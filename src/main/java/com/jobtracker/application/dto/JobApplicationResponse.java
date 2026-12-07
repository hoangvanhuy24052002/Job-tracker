package com.jobtracker.application.dto;

import com.jobtracker.application.ApplicationStatus;
import com.jobtracker.application.JobApplication;

import java.time.Instant;
import java.time.LocalDate;

public record JobApplicationResponse(
        Long id,
        String company,
        String position,
        ApplicationStatus status,
        String jobUrl,
        String location,
        String salaryRange,
        LocalDate appliedDate,
        Instant createdAt,
        Instant updatedAt
) {
    public static JobApplicationResponse from(JobApplication app) {
        return new JobApplicationResponse(
                app.getId(),
                app.getCompany(),
                app.getPosition(),
                app.getStatus(),
                app.getJobUrl(),
                app.getLocation(),
                app.getSalaryRange(),
                app.getAppliedDate(),
                app.getCreatedAt(),
                app.getUpdatedAt()
        );
    }
}
