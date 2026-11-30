package com.iacademy.cstimer.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import com.iacademy.cstimer.response.ExportFile;
import com.iacademy.cstimer.response.ImportResponse;
import com.iacademy.cstimer.service.TransferService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/sessions/{sessionId}")
@Tag(name = "8. Export and import")
public class TransferController {
    private final TransferService transfer;

    public TransferController(TransferService transfer) {
        this.transfer = transfer;
    }

    @GetMapping("/export")
    @Operation(summary = "Download the solves of one of my sessions as CSV or JSON",
            description = "CSV columns: solve_no,time_ms,penalty,effective_time_ms,scramble,comment,solved_at. "
                    + "JSON: {\"session\": name, \"exportedAt\": ..., \"solves\": [...]}. Oldest solve first.")
    @ApiResponse(responseCode = "200", description = "The file, as an attachment")
    @ApiResponse(responseCode = "400", description = "format is not csv or json")
    @ApiResponse(responseCode = "404", description = "No such session, or it belongs to another user")
    public ResponseEntity<byte[]> export(@PathVariable long sessionId,
                                         @RequestParam(defaultValue = "csv") String format) {
        ExportFile file = transfer.export(sessionId, format);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.fileName()).build().toString())
                .contentType(MediaType.parseMediaType(file.contentType()))
                .body(file.content());
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Import solves from a CSV or JSON file (multipart field \"file\")",
            description = "Every row is checked like POST /solves. Bad rows are skipped and counted; the first 10 "
                    + "reasons are returned. At most 10,000 rows. Runs in one transaction.")
    @ApiResponse(responseCode = "200", description = "{\"imported\": 120, \"skipped\": 3, \"errors\": [...]}")
    @ApiResponse(responseCode = "400", description = "The file cannot be read, or has more than 10,000 rows")
    @ApiResponse(responseCode = "404", description = "No such session, or it belongs to another user")
    public ImportResponse importFile(@PathVariable long sessionId, @RequestParam("file") MultipartFile file) {
        String content;
        try {
            content = new String(file.getBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The file could not be read");
        }
        return transfer.importSolves(sessionId, file.getOriginalFilename(), content);
    }

    @PostMapping(value = "/import", consumes = {MediaType.APPLICATION_JSON_VALUE, "text/csv"})
    @Operation(summary = "Import solves sent as the request body (JSON like the export, or text/csv)")
    @ApiResponse(responseCode = "200", description = "{\"imported\": 120, \"skipped\": 3, \"errors\": [...]}")
    @ApiResponse(responseCode = "400", description = "The body cannot be read, or has more than 10,000 rows")
    @ApiResponse(responseCode = "404", description = "No such session, or it belongs to another user")
    public ImportResponse importBody(@PathVariable long sessionId,
                                     @RequestHeader(HttpHeaders.CONTENT_TYPE) String contentType,
                                     @RequestBody String body) {
        return transfer.importSolves(sessionId, contentType.startsWith("text/csv") ? "body.csv" : "body.json", body);
    }
}
