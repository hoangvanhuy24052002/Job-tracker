package com.jobtracker.note;

import com.jobtracker.application.JobApplication;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "notes")
public class Note {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    private JobApplication application;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Note() {
        // for JPA
    }

    public Note(String content) {
        this.content = content;
    }

    public Long getId() { return id; }
    public JobApplication getApplication() { return application; }
    public String getContent() { return content; }
    public Instant getCreatedAt() { return createdAt; }

    public void setApplication(JobApplication application) { this.application = application; }
}
