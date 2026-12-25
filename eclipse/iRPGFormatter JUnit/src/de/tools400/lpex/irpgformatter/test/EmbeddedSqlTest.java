/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.Before;
import org.junit.Test;

import de.tools400.lpex.irpgformatter.formatter.EmbeddedSqlFormatter;
import de.tools400.lpex.irpgformatter.formatter.FormatError;
import de.tools400.lpex.irpgformatter.formatter.RpgleFormatter;
import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.input.TextLinesInput;
import de.tools400.lpex.irpgformatter.preferences.FormatterConfig;
import de.tools400.lpex.irpgformatter.preferences.SqlBreakStyle;
import de.tools400.lpex.irpgformatter.preferences.SqlCasingStyle;

/**
 * Unit tests for the formatting of embedded SQL statements with the SQL
 * formatter of IBM i Access Client Solutions.
 * <p>
 * The formatter follows the IBM preferences of the ILE RPG SQL formatting:
 * "Formatting" with "Indent" and "New line", and "Automatic uppercasing".
 * </p>
 */
public class EmbeddedSqlTest extends AbstractTestCase {

    private static int MAX_LINE_LENGTH = 80;

    /** In milliseconds */
    private static final long TIMEOUT = 10000;

    private RpgleFormatter formatter;
    private FormatterConfig config;

    @Override
    @Before
    public void setUp() {
        super.setUp();

        formatter = new RpgleFormatter(createFormatterConfig());
        formatter.setSourceLength(MAX_LINE_LENGTH);
        config = formatter.getConfig();
    }

    // ----------------------------------------------------------------------
    // Formatting
    // ----------------------------------------------------------------------

    @Test
    public void format_disabled_onlyIndents() throws RpgleFormatterException {

        // @formatter:off
        String[] result = format(
            "DCL-PROC p;",
            "exec sql select a into :x from t;",
            "END-PROC;"
        );
        // @formatter:on

        assertArrayEquals(new String[] { "dcl-proc p;", "  exec sql select a into :x from t;", "end-proc;" }, result);
    }

    @Test
    public void format_putsExecSqlOnLineOfItsOwn() throws RpgleFormatterException {

        config.setFormatEmbeddedSql(true);

        // @formatter:off
        String[] result = format(
            "DCL-PROC p;",
            "exec sql select a, b into :x, :y from t where c = :z and d = 1;",
            "END-PROC;"
        );
        // @formatter:on

        // @formatter:off
        assertArrayEquals(new String[] {
            "dcl-proc p;",
            "  exec sql",
            "    select a,",
            "           b",
            "      into :x,",
            "           :y",
            "      from t",
            "      where c = :z and",
            "            d = 1;",
            "end-proc;"
        }, result);
        // @formatter:on
    }

    @Test
    public void format_multipleLines_insideBlock() throws RpgleFormatterException {

        config.setFormatEmbeddedSql(true);

        // @formatter:off
        String[] result = format(
            "if a = 1;",
            "Exec Sql",
            "      Update mytable set col1 = :val1, col2 = current timestamp",
            "  where id = :id;",
            "endif;"
        );
        // @formatter:on

        // @formatter:off
        assertArrayEquals(new String[] {
            "if a = 1;",
            "  Exec Sql",
            "    Update mytable",
            "      set col1 = :val1,",
            "          col2 = current timestamp",
            "      where id = :id;",
            "endif;"
        }, result);
        // @formatter:on
    }

    @Test
    public void format_newLineBeforeAndOr() throws RpgleFormatterException {

        config.setFormatEmbeddedSql(true);
        config.setSqlBreakOnComma(SqlBreakStyle.NONE);
        config.setSqlBreakOnAndOr(SqlBreakStyle.BEFORE);

        String[] result = format("exec sql select a, b into :x, :y from t where c = :z and d = 1;");

        // @formatter:off
        assertArrayEquals(new String[] {
            "exec sql",
            "  select a, b",
            "    into :x, :y",
            "    from t",
            "    where c = :z",
            "          and d = 1;"
        }, result);
        // @formatter:on
    }

    @Test
    public void format_sqlIndent() throws RpgleFormatterException {

        config.setFormatEmbeddedSql(true);
        config.setSqlIndent(4);

        String[] result = format("exec sql update t set a = 1 where b = 2;");

        assertArrayEquals(new String[] { "exec sql", "    update t", "        set a = 1", "        where b = 2;" }, result);
    }

    @Test
    public void format_casing() throws RpgleFormatterException {

        config.setFormatEmbeddedSql(true);
        config.setSqlKeywordCasingStyle(SqlCasingStyle.UPPER);
        config.setSqlIdentifierCasingStyle(SqlCasingStyle.LOWER);

        String[] result = format("exec sql select A, B into :X from T;");

        assertArrayEquals(new String[] { "EXEC SQL", "  SELECT a,", "         b", "    INTO :x", "    FROM t;" }, result);
    }

    @Test
    public void adjustCase_keepsLines() throws RpgleFormatterException {

        config.setSqlKeywordCasingStyle(SqlCasingStyle.UPPER);

        // @formatter:off
        String[] result = format(
            "DCL-PROC p;",
            "exec sql select a,",
            "            b into :x",
            "  from t;",
            "END-PROC;"
        );
        // @formatter:on

        // @formatter:off
        assertArrayEquals(new String[] {
            "dcl-proc p;",
            "  EXEC SQL SELECT a,",
            "              b INTO :x",
            "    FROM t;",
            "end-proc;"
        }, result);
        // @formatter:on
    }

    // ----------------------------------------------------------------------
    // Comments
    // ----------------------------------------------------------------------

    @Test
    public void format_commentInFrontOfFirstToken_isIndented() throws RpgleFormatterException {

        config.setFormatEmbeddedSql(true);

        // @formatter:off
        String[] result = format(
            "exec sql",
            "  -- the first",
            "  select a into :x from t;"
        );
        // @formatter:on

        assertArrayEquals(new String[] { "exec sql", "  -- the first", "  select a", "    into :x", "    from t;" }, result);
    }

    @Test
    public void format_sqlCommentWithSemicolonAndQuote_isPartOfStatement() throws RpgleFormatterException {

        config.setFormatEmbeddedSql(true);

        // @formatter:off
        String[] result = format(
            "exec sql",
            "  select a -- don't; really",
            "    into :x from t;",
            "x = 1;"
        );
        // @formatter:on

        assertArrayEquals(new String[] { "exec sql", "  select a -- don't; really", "    into :x", "    from t;", "x = 1;" }, result);
    }

    @Test
    public void format_lineStartingWithBlockComment_isNotADirective() throws RpgleFormatterException {

        config.setFormatEmbeddedSql(true);

        // @formatter:off
        String[] result = format(
            "DCL-PROC p;",
            "exec sql",
            "  select a",
            "  /* the source */ from t;",
            "END-PROC;"
        );
        // @formatter:on

        // @formatter:off
        assertArrayEquals(new String[] {
            "dcl-proc p;",
            "  exec sql",
            "    select a",
            "      /* the source */",
            "      from t;",
            "end-proc;"
        }, result);
        // @formatter:on
    }

    @Test
    public void format_blockCommentWithSemicolonAndQuote_isPartOfStatement() throws RpgleFormatterException {

        config.setFormatEmbeddedSql(true);

        // The second line of the comment looks like a compiler directive.
        // @formatter:off
        String[] result = format(
            "DCL-PROC p;",
            "exec sql",
            "  select a /* don't;",
            "  /if stop */ into :x from t;",
            "x = 1;",
            "END-PROC;"
        );
        // @formatter:on

        // @formatter:off
        assertArrayEquals(new String[] {
            "dcl-proc p;",
            "  exec sql",
            "    select a",
            "      /* don't;",
            "    /if stop */",
            "      into :x",
            "      from t;",
            "  x = 1;",
            "end-proc;"
        }, result);
        // @formatter:on
    }

    @Test
    public void format_delimitedIdentifierWithCommentAndSemicolon_isPartOfStatement() throws RpgleFormatterException {

        config.setFormatEmbeddedSql(true);

        // @formatter:off
        String[] result = format(
            "DCL-PROC p;",
            "exec sql select \"A--B\", \"C;\"\"D\" into :x, :y from t;",
            "x = 1;",
            "END-PROC;"
        );
        // @formatter:on

        // @formatter:off
        assertArrayEquals(new String[] {
            "dcl-proc p;",
            "  exec sql",
            "    select \"A--B\",",
            "           \"C;\"\"D\"",
            "      into :x,",
            "           :y",
            "      from t;",
            "  x = 1;",
            "end-proc;"
        }, result);
        // @formatter:on
    }

    @Test
    public void format_doubleQuoteInLiteralOfRpg_isNoDelimitedIdentifier() throws RpgleFormatterException {

        String[] result = format("DCL-PROC p;", "dsply ('a\"b');", "x = 1;", "END-PROC;");

        assertArrayEquals(new String[] { "dcl-proc p;", "  dsply ('a\"b');", "  x = 1;", "end-proc;" }, result);
    }

    @Test
    public void format_commentBehindSemicolon_staysBehindLastLine() throws RpgleFormatterException {

        config.setFormatEmbeddedSql(true);

        for (String comment : new String[] { "// it's a; b", "-- it's a; b", "/* it's a; b */" }) {
            String[] result = format("if a = 1;", "exec sql select a into :x from t;   " + comment, "endif;");

            assertArrayEquals(new String[] { "if a = 1;", "  exec sql", "    select a", "      into :x", "      from t; " + comment, "endif;" },
                result);
            assertArrayEquals(result, format(result));
            assertNoProblems();
        }
    }

    /**
     * The RPG compiler only knows a comment, that starts with two slashes, so a
     * comment of SQL must stay in the SQL statement.
     */
    @Test
    public void format_longCommentBehindSemicolon_isPutInFront() throws RpgleFormatterException {

        config.setFormatEmbeddedSql(true);
        formatter.setSourceLength(40);

        String[] result = format("if a = 1;", "exec sql select a into :x from t; // the first column of table t", "endif;");

        // @formatter:off
        assertArrayEquals(new String[] {
            "if a = 1;",
            "  // the first column of table t",
            "  exec sql",
            "    select a",
            "      into :x",
            "      from t;",
            "endif;"
        }, result);
        // @formatter:on
        assertArrayEquals(result, format(result));

        for (String comment : new String[] { "-- the first column of table t", "/* the first column of table t */" }) {
            result = format("if a = 1;", "exec sql select a into :x from t; " + comment, "endif;");

            assertArrayEquals(
                new String[] { "if a = 1;", "  exec sql", "    " + comment, "    select a", "      into :x", "      from t;", "endif;" }, result);
            assertArrayEquals(result, format(result));
        }

        assertNoProblems();
    }

    /**
     * The comments in front of the first word stay in front of the comment,
     * that is moved.
     */
    @Test
    public void format_longCommentBehindSemicolon_keepsItsOrder() throws RpgleFormatterException {

        config.setFormatEmbeddedSql(true);
        formatter.setSourceLength(40);

        for (String first : new String[] { "-- first", "/* first */" }) {
            String[] result = format("exec sql " + first, "select a into :x from t; -- the second comment is long");

            assertArrayEquals(
                new String[] { "exec sql", "  " + first, "  -- the second comment is long", "  select a", "    into :x", "    from t;" }, result);
            assertArrayEquals(result, format(result));
        }

        assertNoProblems();
    }

    /**
     * The semicolons in a literal, a delimited identifier and a comment do not
     * end the statement.
     */
    @Test
    public void format_semicolonsAndCommentBehindSemicolon() throws RpgleFormatterException {

        config.setFormatEmbeddedSql(true);

        // @formatter:off
        String[] result = format(
            "exec sql select ';--' into :x from \"a;b\" /* ; */ where a = 'it''s;' -- c;",
            "; // d;"
        );
        // @formatter:on

        // @formatter:off
        assertArrayEquals(new String[] {
            "exec sql",
            "  select ';--'",
            "    into :x",
            "    from \"a;b\" /* ; */",
            "    where a = 'it''s;' -- c;",
            "  ; // d;"
        }, result);
        // @formatter:on
    }

    /**
     * For a statement of one word, the SQL formatter returns ";ommit;".
     */
    @Test
    public void adjustCase_singleWord() throws RpgleFormatterException {

        config.setSqlKeywordCasingStyle(SqlCasingStyle.UPPER);

        assertArrayEquals(new String[] { "EXEC SQL COMMIT;", "EXEC SQL ROLLBACK ; // undo" },
            format("exec sql commit;", "exec sql rollback ; // undo"));
        assertNoProblems();
    }

    @Test
    public void adjustCase_commentBehindSemicolon_isKept() throws RpgleFormatterException {

        config.setSqlKeywordCasingStyle(SqlCasingStyle.UPPER);

        String[] result = format("exec sql select a", "  into :x from t;   // select it");

        assertArrayEquals(new String[] { "EXEC SQL SELECT a", "  INTO :x FROM t;   // select it" }, result);
        assertNoProblems();
    }

    // ----------------------------------------------------------------------
    // Statements, that are only indented
    // ----------------------------------------------------------------------

    @Test
    public void format_syntaxError_onlyIndents() throws RpgleFormatterException {

        config.setFormatEmbeddedSql(true);

        String[] result = format("if a = 1;", "exec sql selec a frm t;", "endif;");

        assertArrayEquals(new String[] { "if a = 1;", "  exec sql selec a frm t;", "endif;" }, result);
        assertInformation(2, "the SQL formatter of RDi does not understand it.");
    }

    @Test
    public void format_continuedLiteral_onlyIndents() throws RpgleFormatterException {

        config.setFormatEmbeddedSql(true);

        // @formatter:off
        String[] result = format(
            "if a = 1;",
            "exec sql select a into :x from t where b = 'abc+",
            "  def';",
            "endif;"
        );
        // @formatter:on

        // @formatter:off
        assertArrayEquals(new String[] {
            "if a = 1;",
            "  exec sql select a into :x from t where b = 'abc+",
            "    def';",
            "endif;"
        }, result);
        // @formatter:on
        assertInformation(2, "a literal is continued on the next line.");
    }

    @Test
    public void format_lineTooLong_onlyIndents() throws RpgleFormatterException {

        config.setFormatEmbeddedSql(true);
        formatter.setSourceLength(30);

        String[] result = format("exec sql select 'a literal longer than the end column' into :x from t;");

        assertArrayEquals(new String[] { "exec sql select 'a literal longer than the end column' into :x from t;" }, result);
        assertInformation(1, "it does not fit into the lines up to the end column.");
    }

    /**
     * The SQL formatter tries to break the statement again and again, if a word
     * does not fit into the line. That happens for example, while an end column
     * like 100 is typed on the property page.
     */
    @Test(timeout = TIMEOUT)
    public void format_endlessLoopOfSqlFormatter_onlyIndents() throws RpgleFormatterException {

        config.setFormatEmbeddedSql(true);
        String sql = "exec sql declare c1 cursor for with x as (select a, b from t where c = :c), "
            + "y as (select a from x where b > 1) select a from y order by a for read only;";

        for (int sourceLength = 1; sourceLength <= 40; sourceLength++) {

            formatter.setSourceLength(sourceLength);

            assertEquals(normalize(sql), normalize(String.join(" ", format(sql))));
            assertNoUnexpectedErrors();
        }
    }

    /**
     * The SQL formatter throws an error, if there is no room for a comment. It
     * is no exception, but would end the formatting of the source.
     */
    @Test(timeout = TIMEOUT)
    public void format_errorOfSqlFormatter_onlyIndents() throws RpgleFormatterException {

        config.setFormatEmbeddedSql(true);
        config.setSqlIndent(4);
        String[] sql = { "exec sql select a -- the first column", "into :x from t;" };

        for (int sourceLength = 1; sourceLength <= 20; sourceLength++) {

            formatter.setSourceLength(sourceLength);

            assertArrayEquals(sql, format(sql));
            assertNoUnexpectedErrors();
        }
    }

    /**
     * The SQL formatter is not given up too early: it needs many queries of the
     * settings for a long list in short lines, about 65 for each character.
     */
    @Test(timeout = TIMEOUT)
    public void format_longListInShortLines_isFormatted() throws RpgleFormatterException {

        config.setFormatEmbeddedSql(true);
        config.setSqlIndent(8);
        config.setSqlBreakOnComma(SqlBreakStyle.BEFORE);
        formatter.setSourceLength(38);

        StringBuilder columns = new StringBuilder("col0");
        StringBuilder values = new StringBuilder(":ds.col0");
        for (int i = 1; i < 200; i++) {
            columns.append(", col").append(i);
            values.append(", :ds.col").append(i);
        }

        String[] result = format("exec sql insert into t (" + columns + ") values(" + values + ");");

        assertEquals("exec sql", result[0]);
        assertTrue(result.length > 200);
    }

    /**
     * If the casing cannot be changed, the reason is reported, too. The reasons
     * of a former run are removed.
     */
    @Test
    public void adjustCase_syntaxError_isReported() throws RpgleFormatterException {

        config.setSqlKeywordCasingStyle(SqlCasingStyle.UPPER);

        assertArrayEquals(new String[] { "exec sql selec a frm t;" }, format("exec sql selec a frm t;"));
        assertInformation(1, "the SQL formatter of RDi does not understand it.");

        format("exec sql commit;");
        assertNoProblems();
    }

    @Test
    public void format_disabled_reportsNothing() throws RpgleFormatterException {

        format("exec sql selec a frm t;");

        assertNoProblems();
    }

    /**
     * A statement, that keeps its lines because of an error, has no information
     * in addition.
     */
    @Test
    public void format_errorAndNoInformation() throws RpgleFormatterException {

        config.setFormatEmbeddedSql(true);
        formatter.setSourceLength(20);

        format("if a = 1;", "exec sql select 'abc' into :x;", "endif;");

        assertEquals(1, formatter.getErrorCount());
        assertEquals(0, formatter.getInformationCount());
    }

    /**
     * The SQL formatter is not thread-safe, but several format jobs can run at
     * the same time.
     */
    @Test
    public void format_inParallel_isTheSame() throws Exception {

        config.setFormatEmbeddedSql(true);

        // Statements of different length and indent
        List<String[]> sources = new ArrayList<>();
        List<String[]> expected = new ArrayList<>();
        StringBuilder columns = new StringBuilder("a");
        StringBuilder values = new StringBuilder(":a");
        for (int i = 0; i < 20; i++) {
            columns.append(", column").append(i);
            values.append(", :ds.column").append(i);
            String sql = "exec sql insert into t (" + columns + ") values(" + values + ");";
            String[] source = i % 2 == 0 ? new String[] { sql } : new String[] { "if a = 1;", "if b = 1;", sql, "endif;", "endif;" };
            sources.add(source);
            expected.add(format(source));
        }

        ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            List<Future<String[]>> results = new ArrayList<>();
            for (int i = 0; i < 1000; i++) {
                final String[] source = sources.get(i % sources.size());
                results.add(executor.submit(new Callable<String[]>() {
                    @Override
                    public String[] call() throws Exception {
                        RpgleFormatter parallelFormatter = new RpgleFormatter(config);
                        parallelFormatter.setSourceLength(MAX_LINE_LENGTH);
                        return parallelFormatter.format(new TextLinesInput(source), 0).toLines();
                    }
                }));
            }
            for (int i = 0; i < results.size(); i++) {
                assertArrayEquals(expected.get(i % expected.size()), results.get(i).get());
            }
        } finally {
            executor.shutdownNow();
        }
    }

    // ----------------------------------------------------------------------
    // Safety check
    // ----------------------------------------------------------------------

    @Test
    public void isSameStatement_blanksAndCasing() {
        assertTrue(EmbeddedSqlFormatter.isSameStatement("select a  from t where b = 'x'", "SELECT A\n  FROM T\n  WHERE B = 'x'"));
    }

    @Test
    public void isSameStatement_changedLiteral() {
        assertFalse(EmbeddedSqlFormatter.isSameStatement("select a from t where b = 'a  b'", "select a from t where b = 'a b'"));
        assertFalse(EmbeddedSqlFormatter.isSameStatement("select a from t where b = 'x'", "select a from t where b = 'X'"));
    }

    @Test
    public void isSameStatement_changedDelimitedIdentifier() {
        assertFalse(EmbeddedSqlFormatter.isSameStatement("select \"MyCol\" from t", "select \"MYCOL\" from t"));
    }

    @Test
    public void isSameStatement_changedToken() {
        assertFalse(EmbeddedSqlFormatter.isSameStatement("select a, b from t", "select a b from t"));
    }

    // ----------------------------------------------------------------------
    // Helpers
    // ----------------------------------------------------------------------

    private String[] format(String... source) throws RpgleFormatterException {
        return formatter.format(new TextLinesInput(source), 0).toLines();
    }

    private static String normalize(String sql) {
        return sql.replaceAll("\\s+", "");
    }

    private void assertInformation(int lineNumber, String reason) {
        assertEquals(0, formatter.getErrorCount());
        assertEquals(0, formatter.getWarningCount());
        assertEquals(1, formatter.getInformationCount());
        FormatError information = formatter.getInformations().get(0);
        assertEquals(lineNumber, information.getStartLineNumber());
        assertEquals("Information on line #" + lineNumber + ": The SQL statement was only indented, because " + reason, information.getMessage());
    }

    private void assertNoProblems() {
        assertEquals(0, formatter.getErrorCount());
        assertEquals(0, formatter.getWarningCount());
        assertEquals(0, formatter.getInformationCount());
    }

    private void assertNoUnexpectedErrors() {
        for (FormatError error : formatter.getErrors()) {
            assertNull(error.getMessage(), error.getCause());
        }
    }
}
