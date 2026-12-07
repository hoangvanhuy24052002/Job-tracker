package com.jobtracker.application;

import com.jobtracker.application.dto.JobApplicationRequest;
import com.jobtracker.application.dto.JobApplicationResponse;
import com.jobtracker.common.NotFoundException;
import com.jobtracker.common.PageResponse;
import com.jobtracker.user.User;
import com.jobtracker.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobApplicationServiceTest {

    private static final Long USER_ID = 1L;
    private static final Long OTHER_USER_ID = 2L;

    @Mock
    private JobApplicationRepository applicationRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private JobApplicationService service;

    private final User user = new User("alice@example.com", "hash", "Alice");

    private static JobApplicationRequest request(String company, ApplicationStatus status) {
        return new JobApplicationRequest(company, "Java Developer", status,
                "https://jobs.example.com/1", "Vancouver", "90k-110k", LocalDate.of(2026, 11, 1));
    }

    @Test
    void create_savesApplicationForCurrentUser() {
        when(userRepository.getReferenceById(USER_ID)).thenReturn(user);
        when(applicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));

        JobApplicationResponse response = service.create(USER_ID, request("Acme", ApplicationStatus.APPLIED));

        ArgumentCaptor<JobApplication> saved = ArgumentCaptor.forClass(JobApplication.class);
        verify(applicationRepository).save(saved.capture());
        assertThat(saved.getValue().getUser()).isSameAs(user);
        assertThat(saved.getValue().getLocation()).isEqualTo("Vancouver");
        assertThat(response.company()).isEqualTo("Acme");
        assertThat(response.status()).isEqualTo(ApplicationStatus.APPLIED);
    }

    @Test
    void findById_applicationOfAnotherUser_throwsNotFound() {
        when(applicationRepository.findByIdAndUserId(10L, OTHER_USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(OTHER_USER_ID, 10L))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void findAll_withStatus_usesStatusQuery() {
        Pageable pageable = PageRequest.of(0, 20);
        JobApplication app = new JobApplication(user, "Acme", "Java Developer", ApplicationStatus.INTERVIEW);
        when(applicationRepository.findByUserIdAndStatus(USER_ID, ApplicationStatus.INTERVIEW, pageable))
                .thenReturn(new PageImpl<>(List.of(app), pageable, 1));

        PageResponse<JobApplicationResponse> page = service.findAll(USER_ID, ApplicationStatus.INTERVIEW, pageable);

        assertThat(page.totalElements()).isEqualTo(1);
        assertThat(page.content()).extracting(JobApplicationResponse::company).containsExactly("Acme");
        verify(applicationRepository, never()).findByUserId(any(), any());
    }

    @Test
    void findAll_withoutStatus_returnsAllOfUsersApplications() {
        Pageable pageable = PageRequest.of(0, 20);
        when(applicationRepository.findByUserId(USER_ID, pageable)).thenReturn(new PageImpl<>(List.of(), pageable, 0));

        PageResponse<JobApplicationResponse> page = service.findAll(USER_ID, null, pageable);

        assertThat(page.content()).isEmpty();
        verify(applicationRepository, never()).findByUserIdAndStatus(any(), any(), any());
    }

    @Test
    void update_changesFieldsOfOwnedApplication() {
        JobApplication existing = new JobApplication(user, "Old Corp", "Intern", ApplicationStatus.WISHLIST);
        when(applicationRepository.findByIdAndUserId(10L, USER_ID)).thenReturn(Optional.of(existing));
        when(applicationRepository.saveAndFlush(existing)).thenReturn(existing);

        JobApplicationResponse response = service.update(USER_ID, 10L, request("New Corp", ApplicationStatus.OFFER));

        assertThat(response.company()).isEqualTo("New Corp");
        assertThat(response.status()).isEqualTo(ApplicationStatus.OFFER);
        assertThat(existing.getPosition()).isEqualTo("Java Developer");
    }

    @Test
    void delete_applicationOfAnotherUser_deletesNothing() {
        when(applicationRepository.findByIdAndUserId(10L, OTHER_USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(OTHER_USER_ID, 10L)).isInstanceOf(NotFoundException.class);
        verify(applicationRepository, never()).delete(any());
    }
}
