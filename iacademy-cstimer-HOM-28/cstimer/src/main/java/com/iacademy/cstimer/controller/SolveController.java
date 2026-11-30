package com.iacademy.cstimer.controller;

import java.util.List;
import com.iacademy.cstimer.request.SolveRequest;
import com.iacademy.cstimer.response.SolveResponse;
import com.iacademy.cstimer.service.SolveService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/sessions/{sessionId}/solves")
@Tag(name = "5. Solves")
public class SolveController {
    private final SolveService solves;

    public SolveController(SolveService solves) {
        this.solves = solves;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Save a solve in one of my sessions",
            description = "timeMs is the raw time in milliseconds (1 to 86400000). penalty defaults to NONE and "
                    + "solvedAt (ISO-8601, for example 2026-11-24T08:00:00Z) to now.")
    @ApiResponse(responseCode = "201", description = "The saved solve, with effectiveTimeMs")
    @ApiResponse(responseCode = "400", description = "Invalid time, scramble, comment, penalty or solvedAt")
    @ApiResponse(responseCode = "404", description = "No such session, or it belongs to another user")
    public SolveResponse create(@PathVariable long sessionId, @Valid @RequestBody SolveRequest request) {
        return solves.create(sessionId, request);
    }

    @GetMapping
    @Operation(summary = "List the solves of one of my sessions, newest first",
            description = "limit is 1 to 500 (default 100). To get the next page, pass the id of the last solve of "
                    + "the previous page as before.")
    @ApiResponse(responseCode = "200", description = "Up to limit solves, newest first")
    @ApiResponse(responseCode = "400", description = "limit out of range, or before is not a solve of this session")
    @ApiResponse(responseCode = "404", description = "No such session, or it belongs to another user")
    public List<SolveResponse> list(@PathVariable long sessionId,
                                    @RequestParam(required = false) Integer limit,
                                    @RequestParam(required = false) Long before) {
        return solves.list(sessionId, limit, before);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Reset a session: delete all its solves",
            description = "The session itself is kept. This cannot be undone.")
    @ApiResponse(responseCode = "204", description = "All solves of the session were deleted (also when it had none)")
    @ApiResponse(responseCode = "404", description = "No such session, or it belongs to another user")
    public void reset(@PathVariable long sessionId) {
        solves.reset(sessionId);
    }
}
