package com.jobtracker.application.dto;

import com.jobtracker.application.ApplicationStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.URL;

import java.time.LocalDate;

public record JobApplicationRequest(
        @NotBlank @Size(max = 150) String company,
        @NotBlank @Size(max = 150) String position,
        @NotNull ApplicationStatus status,
        @URL @Size(max = 500) String jobUrl,
        @Size(max = 150) String location,
        @Size(max = 100) String salaryRange,
        @PastOrPresent LocalDate appliedDate
) {
}
