package com.iacademy.cstimer.controller;

import com.iacademy.cstimer.response.TrendResponse;
import com.iacademy.cstimer.service.StatsService;
import com.iacademy.cstimer.stats.SessionStats;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/sessions/{sessionId}/stats")
@Tag(name = "6. Statistics")
public class StatsController {
    private final StatsService stats;

    public StatsController(StatsService stats) {
        this.stats = stats;
    }

    @GetMapping
    @Operation(summary = "Statistics of one of my sessions: single, mo3, ao100, session mean and average",
            description = "Every statistic is null (not enough solves) or {\"timeMs\": 12100, \"dnf\": false}; "
                    + "a DNF result is {\"timeMs\": null, \"dnf\": true}. There is no ao5 or ao12.")
    @ApiResponse(responseCode = "200", description = "The statistics")
    @ApiResponse(responseCode = "404", description = "No such session, or it belongs to another user")
    public SessionStats stats(@PathVariable long sessionId) {
        return stats.stats(sessionId);
    }

    @GetMapping("/trend")
    @Operation(summary = "Time, mo3 and ao100 after every solve, oldest first (for the graph)")
    @ApiResponse(responseCode = "200", description = "One element per solve in every list")
    @ApiResponse(responseCode = "404", description = "No such session, or it belongs to another user")
    public TrendResponse trend(@PathVariable long sessionId) {
        return stats.trend(sessionId);
    }
}
