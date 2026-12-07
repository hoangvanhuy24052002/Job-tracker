package com.jobtracker.note;

import com.jobtracker.application.JobApplication;
import com.jobtracker.application.JobApplicationService;
import com.jobtracker.common.NotFoundException;
import com.jobtracker.note.dto.NoteRequest;
import com.jobtracker.note.dto.NoteResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class NoteService {

    private final NoteRepository noteRepository;
    private final JobApplicationService applicationService;

    public NoteService(NoteRepository noteRepository, JobApplicationService applicationService) {
        this.noteRepository = noteRepository;
        this.applicationService = applicationService;
    }

    @Transactional(readOnly = true)
    public List<NoteResponse> findAll(Long userId, Long applicationId) {
        applicationService.getOwned(userId, applicationId); // ownership check
        return noteRepository.findByApplicationIdOrderByCreatedAtDesc(applicationId).stream()
                .map(NoteResponse::from)
                .toList();
    }

    public NoteResponse add(Long userId, Long applicationId, NoteRequest request) {
        JobApplication application = applicationService.getOwned(userId, applicationId);
        Note note = new Note(request.content());
        application.addNote(note);
        return NoteResponse.from(noteRepository.saveAndFlush(note));
    }

    public void delete(Long userId, Long applicationId, Long noteId) {
        JobApplication application = applicationService.getOwned(userId, applicationId);
        Note note = application.getNotes().stream()
                .filter(n -> n.getId().equals(noteId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Note " + noteId + " not found"));
        application.removeNote(note); // orphanRemoval deletes the row
    }
}
