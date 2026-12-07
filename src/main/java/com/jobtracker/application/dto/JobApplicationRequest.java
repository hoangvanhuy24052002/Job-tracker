package com.jobtracker.application.dto;

import com.jobtracker.application.ApplicationStatus;

import java.time.LocalDate;

public record JobApplicationRequest(
        String company,
        String position,
        ApplicationStatus status,
        String jobUrl,
        String location,
        String salaryRange,
        LocalDate appliedDate
) {
}
