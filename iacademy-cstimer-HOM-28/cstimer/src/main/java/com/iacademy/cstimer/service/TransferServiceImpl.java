package com.iacademy.cstimer.service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import com.iacademy.cstimer.entity.Penalty;
import com.iacademy.cstimer.entity.Solve;
import com.iacademy.cstimer.entity.SolveSession;
import com.iacademy.cstimer.repository.SolveRepository;
import com.iacademy.cstimer.repository.SolveSessionRepository;
import com.iacademy.cstimer.request.SolveRequest;
import com.iacademy.cstimer.response.ExportFile;
import com.iacademy.cstimer.response.ImportResponse;
import com.iacademy.cstimer.transfer.Csv;
import com.iacademy.cstimer.transfer.ImportRow;
import com.iacademy.cstimer.util.FindAuthenticatedUser;
import jakarta.persistence.EntityManager;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

@Service
public class TransferServiceImpl implements TransferService {
    static final String CSV_HEADER = "solve_no,time_ms,penalty,effective_time_ms,scramble,comment,solved_at";
    /** How many row errors the response lists. The rest are only counted in {@code skipped}. */
    static final int MAX_REPORTED_ERRORS = 10;
    private static final int FLUSH_EVERY = 500;

    private final SolveSessionRepository sessions;
    private final SolveRepository solves;
    private final FindAuthenticatedUser currentUser;
    private final Validator validator;
    private final ObjectMapper json;
    private final EntityManager entityManager;

    public TransferServiceImpl(SolveSessionRepository sessions, SolveRepository solves, FindAuthenticatedUser currentUser,
                               Validator validator, ObjectMapper json, EntityManager entityManager) {
        this.sessions = sessions;
        this.solves = solves;
        this.currentUser = currentUser;
        this.validator = validator;
        this.json = json;
        this.entityManager = entityManager;
    }

    // ---- export ----

    @Override
    @Transactional(readOnly = true)
    public ExportFile export(long sessionId, String format) {
        String kind = format == null ? "csv" : format.toLowerCase(Locale.ROOT);
        if (!kind.equals("csv") && !kind.equals("json")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "format must be csv or json");
        }
        SolveSession session = ownedSession(sessionId);
        List<Solve> list = solves.findBySessionIdOrderBySolvedAtAscIdAsc(sessionId);
        String baseName = "cstimer-" + session.getName().replaceAll("[^A-Za-z0-9._-]+", "_");
        if (kind.equals("csv")) {
            return new ExportFile(baseName + ".csv", "text/csv; charset=UTF-8", toCsv(list));
        }
        return new ExportFile(baseName + ".json", "application/json", toJson(session.getName(), list));
    }

    private static byte[] toCsv(List<Solve> list) {
        // The byte order mark makes Excel open the file as UTF-8. Import skips it.
        StringBuilder out = new StringBuilder("﻿").append(CSV_HEADER).append("\r\n");
        int number = 1;
        for (Solve solve : list) {
            out.append(number++).append(',')
                    .append(solve.getTimeMs()).append(',')
                    .append(solve.getPenalty()).append(',')
                    .append(Csv.plainCell(solve.getEffectiveTimeMs())).append(',')
                    .append(Csv.textCell(solve.getScramble())).append(',')
                    .append(Csv.textCell(solve.getComment())).append(',')
                    .append(Instant.ofEpochMilli(solve.getSolvedAt().getTime())).append("\r\n");
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    private byte[] toJson(String sessionName, List<Solve> list) {
        ObjectNode root = json.createObjectNode();
        root.put("session", sessionName);
        root.put("exportedAt", Instant.now().toString());
        ArrayNode array = root.putArray("solves");
        for (Solve solve : list) {
            ObjectNode node = array.addObject();
            node.put("timeMs", solve.getTimeMs());
            node.put("penalty", solve.getPenalty().name());
            if (solve.getEffectiveTimeMs() == null) {
                node.putNull("effectiveTimeMs");
            } else {
                node.put("effectiveTimeMs", solve.getEffectiveTimeMs());
            }
            node.put("scramble", solve.getScramble());
            node.put("comment", solve.getComment());
            node.put("solvedAt", Instant.ofEpochMilli(solve.getSolvedAt().getTime()).toString());
        }
        return json.writerWithDefaultPrettyPrinter().writeValueAsBytes(root);
    }

    // ---- import ----

    @Override
    @Transactional
    public ImportResponse importSolves(long sessionId, String fileName, String content) {
        SolveSession session = ownedSession(sessionId);
        if (content == null || content.isBlank()) {
            throw badFile("The file is empty");
        }
        List<ImportRow> rows = looksLikeJson(fileName, content) ? readJson(content) : readCsv(content);
        if (rows.size() > MAX_IMPORT_ROWS) {
            throw badFile("The file has " + rows.size() + " solves; at most " + MAX_IMPORT_ROWS + " can be imported at once");
        }
        int imported = 0;
        List<String> errors = new ArrayList<>();
        int skipped = 0;
        for (ImportRow row : rows) {
            String problem;
            Solve solve = null;
            try {
                solve = toSolve(session, row);
                problem = null;
            } catch (IllegalArgumentException e) {
                problem = e.getMessage();
            }
            if (problem != null) {
                skipped++;
                if (errors.size() < MAX_REPORTED_ERRORS) {
                    errors.add("Row " + row.rowNumber() + ": " + problem);
                }
                continue;
            }
            entityManager.persist(solve);
            if (++imported % FLUSH_EVERY == 0) {
                entityManager.flush();
                entityManager.clear();
                session = entityManager.getReference(SolveSession.class, sessionId);
            }
        }
        return new ImportResponse(imported, skipped, errors);
    }

    private static boolean looksLikeJson(String fileName, String content) {
        if (fileName != null) {
            String lower = fileName.toLowerCase(Locale.ROOT);
            if (lower.endsWith(".json")) return true;
            if (lower.endsWith(".csv")) return false;
        }
        String start = content.stripLeading().replace("﻿", "");
        return start.startsWith("{") || start.startsWith("[");
    }

    private List<ImportRow> readCsv(String content) {
        List<List<String>> table;
        try {
            table = Csv.parse(content);
        } catch (IllegalArgumentException e) {
            throw badFile("Not a valid CSV file: " + e.getMessage());
        }
        if (table.isEmpty()) {
            throw badFile("The file is empty");
        }
        Map<String, Integer> columns = new LinkedHashMap<>();
        List<String> header = table.get(0);
        for (int i = 0; i < header.size(); i++) {
            columns.put(header.get(i).trim().toLowerCase(Locale.ROOT), i);
        }
        if (!columns.containsKey("time_ms") || !columns.containsKey("scramble")) {
            throw badFile("The first line must be a header with at least the columns time_ms and scramble ("
                    + CSV_HEADER + ")");
        }
        List<ImportRow> rows = new ArrayList<>();
        for (int r = 1; r < table.size(); r++) {
            List<String> cells = table.get(r);
            rows.add(new ImportRow(r + 1, cell(cells, columns, "time_ms"), cell(cells, columns, "penalty"),
                    Csv.unprotect(cell(cells, columns, "scramble")), Csv.unprotect(cell(cells, columns, "comment")),
                    cell(cells, columns, "solved_at")));
        }
        return rows;
    }

    private static String cell(List<String> cells, Map<String, Integer> columns, String name) {
        Integer index = columns.get(name);
        return index == null || index >= cells.size() ? null : cells.get(index);
    }

    private List<ImportRow> readJson(String content) {
        JsonNode root;
        try {
            root = json.readTree(content.replace("﻿", ""));
        } catch (JacksonException e) {
            throw badFile("Not a valid JSON file");
        }
        JsonNode array = root != null && root.isArray() ? root : root == null ? null : root.get("solves");
        if (array == null || !array.isArray()) {
            throw badFile("The JSON must be an array of solves or an object with a \"solves\" array");
        }
        List<ImportRow> rows = new ArrayList<>();
        int number = 1;
        for (JsonNode node : array) {
            rows.add(new ImportRow(number++, text(node, "timeMs"), text(node, "penalty"), text(node, "scramble"),
                    text(node, "comment"), text(node, "solvedAt")));
        }
        return rows;
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node == null ? null : node.get(field);
        return value == null || value.isNull() ? null : value.isValueNode() ? value.asString() : value.toString();
    }

    /** Builds the solve, applying exactly the create endpoint's rules. Throws with a readable message if invalid. */
    private Solve toSolve(SolveSession session, ImportRow row) {
        SolveRequest request = new SolveRequest();
        try {
            request.setTimeMs(row.timeMs() == null || row.timeMs().isBlank() ? null : Long.parseLong(row.timeMs().trim()));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("time_ms must be a whole number of milliseconds");
        }
        request.setScramble(row.scramble());
        request.setComment(row.comment());
        String penalty = row.penalty() == null || row.penalty().isBlank() ? "NONE" : row.penalty().trim();
        if (!Set.of("NONE", "PLUS_TWO", "DNF").contains(penalty)) {
            throw new IllegalArgumentException("penalty must be NONE, PLUS_TWO or DNF, not '" + penalty + "'");
        }
        request.setPenalty(Penalty.valueOf(penalty));
        if (row.solvedAt() != null && !row.solvedAt().isBlank()) {
            try {
                request.setSolvedAt(Instant.parse(row.solvedAt().trim()));
            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException("solved_at must be an ISO-8601 instant such as 2026-11-24T08:00:00Z");
            }
        }
        var violations = validator.validate(request);
        if (!violations.isEmpty()) {
            ConstraintViolation<SolveRequest> first = violations.stream()
                    .sorted((a, b) -> a.getPropertyPath().toString().compareTo(b.getPropertyPath().toString()))
                    .findFirst().orElseThrow();
            throw new IllegalArgumentException(first.getPropertyPath() + " " + first.getMessage());
        }
        Date solvedAt = request.getSolvedAt() == null ? new Date() : Date.from(request.getSolvedAt());
        Solve solve = new Solve(session, request.getTimeMs(), request.getScramble().trim(), solvedAt);
        solve.setPenalty(request.getPenalty());
        String comment = request.getComment();
        solve.setComment(comment == null || comment.isBlank() ? null : comment.trim());
        return solve;
    }

    private SolveSession ownedSession(long sessionId) {
        long userId = currentUser.getAuthenticatedUser().getId();
        return sessions.findByIdAndUserId(sessionId, userId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Session not found"));
    }

    private static ResponseStatusException badFile(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
