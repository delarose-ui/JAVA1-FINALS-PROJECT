package com.iacademy.cstimer.controller;

import com.iacademy.cstimer.response.ScrambleResponse;
import com.iacademy.cstimer.service.ScrambleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/scrambles")
@Tag(name = "3. Scrambles")
public class ScrambleController {
    private final ScrambleService scrambles;

    public ScrambleController(ScrambleService scrambles) {
        this.scrambles = scrambles;
    }

    @GetMapping("/3x3")
    @Operation(summary = "Get a 3x3 scramble (random-move by default, or random-state)",
            description = "Returns a scramble and the 54-character facelet state (faces U R F D L B, nine stickers each) "
                    + "after applying it to a solved cube, ready to draw as a cube net. mode=random-state picks a "
                    + "uniformly random cube and returns a solution to it (at most 25 moves, length is ignored); "
                    + "while the solver is still starting up it answers with a random-move scramble. The response's "
                    + "mode field says which one was used.")
    @ApiResponse(responseCode = "200", description = "A new scramble")
    @ApiResponse(responseCode = "400", description = "length is not a number from 15 to 30, or mode is unknown")
    @ApiResponse(responseCode = "401", description = "Missing, invalid or expired token")
    public ScrambleResponse scramble3x3(
            @Parameter(description = "Number of moves, 15 to 30",
                    schema = @Schema(type = "integer", minimum = "15", maximum = "30", defaultValue = "20"))
            @RequestParam(defaultValue = "20") int length, // keep "20" equal to ScrambleGenerator.DEFAULT_LENGTH
            @Parameter(description = "random-move (default) or random-state",
                    schema = @Schema(type = "string", allowableValues = {"random-move", "random-state"}, defaultValue = "random-move"))
            @RequestParam(defaultValue = "random-move") String mode) {
        return scrambles.generate3x3(length, mode);
    }
}
