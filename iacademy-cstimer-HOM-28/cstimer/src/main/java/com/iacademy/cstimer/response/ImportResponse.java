package com.iacademy.cstimer.response;

import java.util.List;

/** Result of an import: how many rows were saved, how many were skipped, and the first few reasons. */
public record ImportResponse(int imported, int skipped, List<String> errors) {
}
