package com.iacademy.cstimer.controller;

import java.util.List;
import com.iacademy.cstimer.request.SessionRequest;
import com.iacademy.cstimer.response.SessionResponse;
import com.iacademy.cstimer.service.SessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/sessions")
@Tag(name = "4. Sessions")
public class SessionController {
    private final SessionService sessions;

    public SessionController(SessionService sessions) {
        this.sessions = sessions;
    }

    @GetMapping
    @Operation(summary = "List my sessions with their solve counts")
    @ApiResponse(responseCode = "200", description = "My sessions, oldest first")
    @ApiResponse(responseCode = "401", description = "Missing, invalid or expired token")
    public List<SessionResponse> list() {
        return sessions.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a session",
            description = "The name is required, 1 to 50 characters, and unique among my sessions.")
    @ApiResponse(responseCode = "201", description = "The new session")
    @ApiResponse(responseCode = "400", description = "Name missing, blank or longer than 50 characters")
    @ApiResponse(responseCode = "409", description = "I already have a session with this name")
    public SessionResponse create(@Valid @RequestBody SessionRequest request) {
        return sessions.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Rename a session")
    @ApiResponse(responseCode = "200", description = "The renamed session")
    @ApiResponse(responseCode = "400", description = "Name missing, blank or longer than 50 characters")
    @ApiResponse(responseCode = "404", description = "No such session, or it belongs to another user")
    @ApiResponse(responseCode = "409", description = "I already have another session with this name")
    public SessionResponse rename(@PathVariable long id, @Valid @RequestBody SessionRequest request) {
        return sessions.rename(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a session and its solves",
            description = "If it was the active session, another session becomes active. The last session cannot be deleted.")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "400", description = "This is my only session")
    @ApiResponse(responseCode = "404", description = "No such session, or it belongs to another user")
    public void delete(@PathVariable long id) {
        sessions.delete(id);
    }
}
