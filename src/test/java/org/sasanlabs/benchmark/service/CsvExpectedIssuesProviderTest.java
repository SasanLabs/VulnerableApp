/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.sasanlabs.benchmark.model.ExpectedIssue;

class CsvExpectedIssuesProviderTest {

    private static final String HEADER = "CWE,Vulnerability Type,File,Line,Number of Sources\n";
    private static final String HEADER_WITH_LINE_COUNT =
            "CWE,Vulnerability Type,File,Line,Number of Sources,LineCount\n";

    @Test
    void parsesHeaderAndAllValidRows(@TempDir Path tempDir) throws Exception {
        Path csv = tempDir.resolve("expected.csv");
        write(
                csv,
                HEADER
                        + "CWE-89,SQL Injection,src/main/java/Foo.java,56,1\n"
                        + "CWE-79,Reflected XSS,src/main/java/Bar.java,42,3\n");

        List<ExpectedIssue> issues =
                new CsvExpectedIssuesProvider(csv.toString()).getExpectedIssues();

        assertThat(issues)
                .extracting(
                        ExpectedIssue::getCwe,
                        ExpectedIssue::getVulnerabilityType,
                        ExpectedIssue::getFilePath,
                        ExpectedIssue::getLine,
                        ExpectedIssue::getNumberOfSources)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(
                                "CWE-89", "SQL Injection", "src/main/java/Foo.java", 56, 1),
                        org.assertj.core.groups.Tuple.tuple(
                                "CWE-79", "Reflected XSS", "src/main/java/Bar.java", 42, 3));
    }

    @Test
    void parsesTheLineCountColumn(@TempDir Path tempDir) throws Exception {
        Path csv = tempDir.resolve("expected.csv");
        write(
                csv,
                HEADER_WITH_LINE_COUNT
                        + "CWE-89,SQL Injection,src/main/java/Foo.java,84,1,3\n"
                        + "CWE-79,Reflected XSS,src/main/java/Bar.java,42,3,1\n");

        List<ExpectedIssue> issues =
                new CsvExpectedIssuesProvider(csv.toString()).getExpectedIssues();

        assertThat(issues)
                .extracting(
                        ExpectedIssue::getLine,
                        ExpectedIssue::getNumberOfSources,
                        ExpectedIssue::getLineCount)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(84, 1, 3),
                        org.assertj.core.groups.Tuple.tuple(42, 3, 1));
    }

    @Test
    void missingLineCountColumn_defaultsToOne(@TempDir Path tempDir) throws Exception {
        Path csv = tempDir.resolve("expected.csv");
        write(csv, HEADER + "CWE-89,SQL Injection,src/main/java/Foo.java,56,1\n");

        List<ExpectedIssue> issues =
                new CsvExpectedIssuesProvider(csv.toString()).getExpectedIssues();

        assertThat(issues).extracting(ExpectedIssue::getLineCount).containsExactly(1);
    }

    @Test
    void emptyLineCountCell_defaultsToOne(@TempDir Path tempDir) throws Exception {
        Path csv = tempDir.resolve("expected.csv");
        write(
                csv,
                HEADER_WITH_LINE_COUNT
                        + "CWE-89,SQL Injection,src/main/java/Foo.java,56,1,\n"
                        + "CWE-79,Reflected XSS,src/main/java/Bar.java,42,3\n");

        List<ExpectedIssue> issues =
                new CsvExpectedIssuesProvider(csv.toString()).getExpectedIssues();

        assertThat(issues).extracting(ExpectedIssue::getLineCount).containsExactly(1, 1);
    }

    @Test
    void skipsRowsWithANonIntegerOrNonPositiveLineCount(@TempDir Path tempDir) throws Exception {
        Path csv = tempDir.resolve("expected.csv");
        write(
                csv,
                HEADER_WITH_LINE_COUNT
                        + "CWE-89,SQL Injection,src/main/java/Foo.java,56,1,two\n"
                        + "CWE-79,Reflected XSS,src/main/java/Bar.java,42,3,0\n"
                        + "CWE-22,Path Traversal,src/main/java/Baz.java,65,1,-1\n"
                        + "CWE-77,Command Injection,src/main/java/Cmd.java,46,5,2\n");

        List<ExpectedIssue> issues =
                new CsvExpectedIssuesProvider(csv.toString()).getExpectedIssues();

        assertThat(issues)
                .extracting(ExpectedIssue::getCwe, ExpectedIssue::getLineCount)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("CWE-77", 2));
    }

    @Test
    void skipsRowsWithALineBelowOne(@TempDir Path tempDir) throws Exception {
        Path csv = tempDir.resolve("expected.csv");
        write(
                csv,
                HEADER_WITH_LINE_COUNT
                        + "CWE-89,SQL Injection,src/main/java/Foo.java,0,1,3\n"
                        + "CWE-79,Reflected XSS,src/main/java/Bar.java,-1,1,1\n"
                        + "CWE-77,Command Injection,src/main/java/Cmd.java,1,5,2\n");

        List<ExpectedIssue> issues =
                new CsvExpectedIssuesProvider(csv.toString()).getExpectedIssues();

        assertThat(issues)
                .extracting(ExpectedIssue::getCwe, ExpectedIssue::getLine)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("CWE-77", 1));
    }

    @Test
    void trimsWhitespaceInsideCells(@TempDir Path tempDir) throws Exception {
        Path csv = tempDir.resolve("expected.csv");
        write(csv, HEADER + "CWE-22,Path Traversal,src/main/java/Baz.java,65,12 \n");

        List<ExpectedIssue> issues =
                new CsvExpectedIssuesProvider(csv.toString()).getExpectedIssues();

        assertThat(issues).hasSize(1);
        assertThat(issues.get(0).getNumberOfSources()).isEqualTo(12);
    }

    @Test
    void skipsBlankLines(@TempDir Path tempDir) throws Exception {
        Path csv = tempDir.resolve("expected.csv");
        write(
                csv,
                HEADER
                        + "\n"
                        + "CWE-89,SQL Injection,src/main/java/Foo.java,56,1\n"
                        + "   \n"
                        + "CWE-79,Reflected XSS,src/main/java/Bar.java,42,3\n"
                        + "\n");

        List<ExpectedIssue> issues =
                new CsvExpectedIssuesProvider(csv.toString()).getExpectedIssues();

        assertThat(issues).hasSize(2);
    }

    @Test
    void skipsRowsWithTooFewColumns(@TempDir Path tempDir) throws Exception {
        Path csv = tempDir.resolve("expected.csv");
        write(
                csv,
                HEADER
                        + "CWE-89,SQL Injection,src/main/java/Foo.java,56,1\n"
                        + "CWE-79,Reflected XSS,only,three\n"
                        + "CWE-77,Command Injection,src/main/java/Cmd.java,46,5\n");

        List<ExpectedIssue> issues =
                new CsvExpectedIssuesProvider(csv.toString()).getExpectedIssues();

        assertThat(issues).hasSize(2);
        assertThat(issues).extracting(ExpectedIssue::getCwe).containsExactly("CWE-89", "CWE-77");
    }

    @Test
    void skipsRowsWithNonIntegerLineOrSources(@TempDir Path tempDir) throws Exception {
        Path csv = tempDir.resolve("expected.csv");
        write(
                csv,
                HEADER
                        + "CWE-89,SQL Injection,src/main/java/Foo.java,not-a-number,1\n"
                        + "CWE-79,Reflected XSS,src/main/java/Bar.java,42,three\n"
                        + "CWE-77,Command Injection,src/main/java/Cmd.java,46,5\n");

        List<ExpectedIssue> issues =
                new CsvExpectedIssuesProvider(csv.toString()).getExpectedIssues();

        assertThat(issues).hasSize(1);
        assertThat(issues.get(0).getCwe()).isEqualTo("CWE-77");
    }

    @Test
    void quotedFieldWithEmbeddedCommas_isParsedAsSingleColumn(@TempDir Path tempDir)
            throws Exception {
        Path csv = tempDir.resolve("expected.csv");
        write(
                csv,
                HEADER
                        + "CWE-89,\"Injection, SQL\",src/main/java/Foo.java,56,1\n"
                        + "CWE-79,\"XSS, Reflected\",src/main/java/Bar.java,42,3\n");

        List<ExpectedIssue> issues =
                new CsvExpectedIssuesProvider(csv.toString()).getExpectedIssues();

        assertThat(issues)
                .extracting(ExpectedIssue::getVulnerabilityType, ExpectedIssue::getLine)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("Injection, SQL", 56),
                        org.assertj.core.groups.Tuple.tuple("XSS, Reflected", 42));
    }

    @Test
    void csvMissingRequiredHeader_skipsRowsAndReturnsEmpty(@TempDir Path tempDir) throws Exception {
        Path csv = tempDir.resolve("expected.csv");
        write(
                csv,
                "CWE,Vulnerability Type,Line,Number of Sources\n" + "CWE-89,SQL Injection,56,1\n");

        List<ExpectedIssue> issues =
                new CsvExpectedIssuesProvider(csv.toString()).getExpectedIssues();

        assertThat(issues).isEmpty();
    }

    @Test
    void emptyFileWithOnlyHeader_returnsEmptyList(@TempDir Path tempDir) throws Exception {
        Path csv = tempDir.resolve("expected.csv");
        write(csv, HEADER);

        List<ExpectedIssue> issues =
                new CsvExpectedIssuesProvider(csv.toString()).getExpectedIssues();

        assertThat(issues).isEmpty();
    }

    @Test
    void missingFile_throwsIOException(@TempDir Path tempDir) {
        String missing = tempDir.resolve("does-not-exist.csv").toString();

        assertThatThrownBy(() -> new CsvExpectedIssuesProvider(missing).getExpectedIssues())
                .isInstanceOf(IOException.class);
    }

    @Test
    void classpathPrefix_readsFromTheClasspath() throws Exception {
        List<ExpectedIssue> issues =
                new CsvExpectedIssuesProvider("classpath:scanner/sast/test-expectedIssues.csv")
                        .getExpectedIssues();

        assertThat(issues)
                .extracting(ExpectedIssue::getCwe, ExpectedIssue::getLine)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("CWE-89", 56),
                        org.assertj.core.groups.Tuple.tuple("CWE-79", 42));
    }

    @Test
    void missingClasspathResource_throwsIOException() {
        assertThatThrownBy(
                        () ->
                                new CsvExpectedIssuesProvider("classpath:does/not/exist.csv")
                                        .getExpectedIssues())
                .isInstanceOf(IOException.class);
    }

    @Test
    void getExpectedIssues_returnsTheCachedInstance(@TempDir Path tempDir) throws Exception {
        Path csv = tempDir.resolve("expected.csv");
        write(csv, HEADER + "CWE-89,SQL Injection,src/main/java/Foo.java,56,1\n");
        CsvExpectedIssuesProvider provider = new CsvExpectedIssuesProvider(csv.toString());

        List<ExpectedIssue> first = provider.getExpectedIssues();
        List<ExpectedIssue> second = provider.getExpectedIssues();

        assertThat(second).isSameAs(first);
    }

    @Test
    void cacheAtStartup_warmsTheCacheSoNoRequestEverParses(@TempDir Path tempDir) throws Exception {
        Path csv = tempDir.resolve("expected.csv");
        write(csv, HEADER + "CWE-89,SQL Injection,src/main/java/Foo.java,56,1\n");
        CsvExpectedIssuesProvider provider = new CsvExpectedIssuesProvider(csv.toString());

        provider.cacheAtStartup();
        Files.delete(csv);

        assertThat(provider.getExpectedIssues()).hasSize(1);
    }

    /**
     * A misconfigured path aborts the context, matching how {@code EmbeddedLDAPConfig} treats its
     * own startup work. The message has to name the property, because the raw {@code
     * FileNotFoundException} underneath does not say which setting to fix.
     */
    @Test
    void cacheAtStartup_failsWithAMessageNamingTheProperty() {
        CsvExpectedIssuesProvider provider =
                new CsvExpectedIssuesProvider("classpath:does/not/exist.csv");

        assertThatThrownBy(provider::cacheAtStartup)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("benchmark.sast.ground-truth.path")
                .hasMessageContaining("classpath:does/not/exist.csv")
                .hasCauseInstanceOf(IOException.class);
    }

    private static void write(Path path, String content) throws IOException {
        Files.write(path, content.getBytes(StandardCharsets.UTF_8));
    }
}
