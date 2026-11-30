package com.iacademy.cstimer.transfer;

/**
 * One solve read from an import file, still as text so every row can be validated with the same rules as
 * {@code POST /api/sessions/{id}/solves} and reported with a readable error.
 */
public record ImportRow(int rowNumber, String timeMs, String penalty, String scramble, String comment, String solvedAt) {
}
