package com.jobtracker.application;

import com.jobtracker.note.Note;
import com.jobtracker.user.User;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "job_applications")
public class JobApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 150)
    private String company;

    @Column(nullable = false, length = 150)
    private String position;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ApplicationStatus status;

    @Column(name = "job_url", length = 500)
    private String jobUrl;

    @Column(length = 150)
    private String location;

    @Column(name = "salary_range", length = 100)
    private String salaryRange;

    @Column(name = "applied_date")
    private LocalDate appliedDate;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "application", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt DESC")
    private List<Note> notes = new ArrayList<>();

    protected JobApplication() {
        // for JPA
    }

    public JobApplication(User user, String company, String position, ApplicationStatus status) {
        this.user = user;
        this.company = company;
        this.position = position;
        this.status = status;
    }

    public void addNote(Note note) {
        notes.add(note);
        note.setApplication(this);
    }

    /** Removing a note from the list deletes it (orphanRemoval = true). */
    public void removeNote(Note note) {
        notes.remove(note);
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getCompany() { return company; }
    public String getPosition() { return position; }
    public ApplicationStatus getStatus() { return status; }
    public String getJobUrl() { return jobUrl; }
    public String getLocation() { return location; }
    public String getSalaryRange() { return salaryRange; }
    public LocalDate getAppliedDate() { return appliedDate; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public List<Note> getNotes() { return notes; }

    public void setCompany(String company) { this.company = company; }
    public void setPosition(String position) { this.position = position; }
    public void setStatus(ApplicationStatus status) { this.status = status; }
    public void setJobUrl(String jobUrl) { this.jobUrl = jobUrl; }
    public void setLocation(String location) { this.location = location; }
    public void setSalaryRange(String salaryRange) { this.salaryRange = salaryRange; }
    public void setAppliedDate(LocalDate appliedDate) { this.appliedDate = appliedDate; }
}
