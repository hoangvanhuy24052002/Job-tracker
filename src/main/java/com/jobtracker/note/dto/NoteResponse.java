package com.jobtracker.note.dto;

import com.jobtracker.note.Note;

import java.time.Instant;

public record NoteResponse(Long id, String content, Instant createdAt) {

    public static NoteResponse from(Note note) {
        return new NoteResponse(note.getId(), note.getContent(), note.getCreatedAt());
    }
}
