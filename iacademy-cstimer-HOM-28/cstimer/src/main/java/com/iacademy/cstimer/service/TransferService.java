package com.iacademy.cstimer.service;

import com.iacademy.cstimer.response.ExportFile;
import com.iacademy.cstimer.response.ImportResponse;

/** Export a session's solves to CSV or JSON, and import them back into one of the user's sessions. */
public interface TransferService {
    int MAX_IMPORT_ROWS = 10_000;

    /** @param format "csv" or "json" (case-insensitive); anything else is a 400 */
    ExportFile export(long sessionId, String format);

    /**
     * Imports a CSV or JSON document into the session. Every row is checked with the rules of the create endpoint;
     * bad rows are skipped and counted. Runs in one transaction. 400 if the document cannot be read at all or has more
     * than {@link #MAX_IMPORT_ROWS} rows (nothing is saved then); 404 for another user's session.
     *
     * @param fileName used to tell CSV from JSON; may be null, then the content decides
     */
    ImportResponse importSolves(long sessionId, String fileName, String content);
}
