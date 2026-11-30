package com.iacademy.cstimer.controller;

import com.iacademy.cstimer.request.SolveUpdateRequest;
import com.iacademy.cstimer.response.SolveResponse;
import com.iacademy.cstimer.service.SolveService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Routes for one solve by its id. Saving and listing live in {@link SolveController}, under the session. */
@RestController
@RequestMapping("/api/solves")
@Tag(name = "5. Solves")
public class SolveItemController {
    private final SolveService solves;

    public SolveItemController(SolveService solves) {
        this.solves = solves;
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Change the penalty and/or comment of a solve",
            description = "Send penalty (NONE, PLUS_TWO or DNF) and/or comment. At least one is required. "
                    + "A null or blank comment clears it. The raw time never changes.")
    @ApiResponse(responseCode = "200", description = "The updated solve, with its new effectiveTimeMs")
    @ApiResponse(responseCode = "400", description = "Empty body, null or unknown penalty, or comment over 255 characters")
    @ApiResponse(responseCode = "404", description = "No such solve, or it belongs to another user")
    public SolveResponse update(@PathVariable long id, @Valid @RequestBody SolveUpdateRequest request) {
        return solves.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete one solve")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "404", description = "No such solve, or it belongs to another user")
    public void delete(@PathVariable long id) {
        solves.delete(id);
    }
}
