package com.iacademy.cstimer.controller;

import com.iacademy.cstimer.request.SettingsRequest;
import com.iacademy.cstimer.response.SettingsResponse;
import com.iacademy.cstimer.service.SettingsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/settings")
@Tag(name = "7. Settings")
public class SettingsController {
    private final SettingsService settings;

    public SettingsController(SettingsService settings) {
        this.settings = settings;
    }

    @GetMapping
    @Operation(summary = "My timer settings")
    @ApiResponse(responseCode = "200", description = "inspectionEnabled, hideTimeWhileRunning, timePrecision, activeSessionId")
    public SettingsResponse get() {
        return settings.get();
    }

    @PutMapping
    @Operation(summary = "Replace my timer settings",
            description = "All of inspectionEnabled, hideTimeWhileRunning and timePrecision (2 or 3) are required. "
                    + "activeSessionId must be one of my sessions, or null.")
    @ApiResponse(responseCode = "200", description = "The saved settings")
    @ApiResponse(responseCode = "400", description = "A field is missing, or timePrecision is not 2 or 3")
    @ApiResponse(responseCode = "404", description = "activeSessionId is not one of my sessions")
    public SettingsResponse update(@Valid @RequestBody SettingsRequest request) {
        return settings.update(request);
    }
}
