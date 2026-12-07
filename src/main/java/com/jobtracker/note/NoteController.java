package com.jobtracker.note;

import com.jobtracker.note.dto.NoteRequest;
import com.jobtracker.note.dto.NoteResponse;
import com.jobtracker.security.AuthUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/applications/{applicationId}/notes")
public class NoteController {

    private final NoteService noteService;

    public NoteController(NoteService noteService) {
        this.noteService = noteService;
    }

    @GetMapping
    public List<NoteResponse> list(@AuthenticationPrincipal AuthUser user, @PathVariable Long applicationId) {
        return noteService.findAll(user.id(), applicationId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public NoteResponse add(@AuthenticationPrincipal AuthUser user,
                            @PathVariable Long applicationId,
                            @Valid @RequestBody NoteRequest request) {
        return noteService.add(user.id(), applicationId, request);
    }

    @DeleteMapping("/{noteId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser user,
                       @PathVariable Long applicationId,
                       @PathVariable Long noteId) {
        noteService.delete(user.id(), applicationId, noteId);
    }
}
