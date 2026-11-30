package com.iacademy.cstimer.transfer;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

// HOM-37: CSV quoting, formula protection and parsing. Plain Java.
class CsvTests {
    @Test void plainTextIsNotQuoted() {
        assertThat(Csv.textCell("R U R' U'")).isEqualTo("R U R' U'");
        assertThat(Csv.textCell(null)).isEmpty();
    }

    @Test void commasQuotesAndLineBreaksAreQuoted() {
        assertThat(Csv.textCell("a, b")).isEqualTo("\"a, b\"");
        assertThat(Csv.textCell("say \"hi\"")).isEqualTo("\"say \"\"hi\"\"\"");
        assertThat(Csv.textCell("line1\nline2")).isEqualTo("\"line1\nline2\"");
    }

    @Test void cellsThatLookLikeFormulasGetAnApostrophe() {
        assertThat(Csv.textCell("=1+1")).isEqualTo("'=1+1");
        assertThat(Csv.textCell("+2 again")).isEqualTo("'+2 again");
        assertThat(Csv.textCell("-")).isEqualTo("'-");
        assertThat(Csv.textCell("@SUM(A1)")).isEqualTo("'@SUM(A1)");
        assertThat(Csv.textCell("=HYPERLINK(\"x\",\"y\")")).isEqualTo("\"'=HYPERLINK(\"\"x\"\",\"\"y\"\")\"");
    }

    @Test void unprotectRemovesOnlyTheAddedApostrophe() {
        assertThat(Csv.unprotect("'=1+1")).isEqualTo("=1+1");
        assertThat(Csv.unprotect("'quoted'")).isEqualTo("'quoted'");
        assertThat(Csv.unprotect("R'")).isEqualTo("R'");
    }

    @Test void parseRoundTripsTrickyCells() {
        String tricky = "comma, \"quote\" and\nnewline";
        String line = "1," + Csv.textCell(tricky) + "," + Csv.textCell("=cmd") + "\r\n2,b,c\n";
        List<List<String>> rows = Csv.parse("﻿h1,h2,h3\r\n" + line);
        assertThat(rows).hasSize(3);
        assertThat(rows.get(0)).containsExactly("h1", "h2", "h3");
        assertThat(rows.get(1).get(1)).isEqualTo(tricky);
        assertThat(Csv.unprotect(rows.get(1).get(2))).isEqualTo("=cmd");
        assertThat(rows.get(2)).containsExactly("2", "b", "c");
    }

    @Test void blankLinesAreSkippedAndEmptyCellsKept() {
        assertThat(Csv.parse("a,,c\n\n\n")).containsExactly(List.of("a", "", "c"));
    }

    @Test void unclosedQuoteIsAnError() {
        assertThatThrownBy(() -> Csv.parse("a,\"b\nc")).isInstanceOf(IllegalArgumentException.class);
    }
}
