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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

import de.tools400.lpex.irpgformatter.formatter.RpgleFormatter;
import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.input.TextLinesInput;

/**
 * Unit tests for a comment behind the code of a calculation, that does not fit
 * into the line, when the statement is indented.
 */
public class CommentBehindCalculationTest extends AbstractTestCase {

    private static int MAX_LINE_LENGTH = 40;

    private RpgleFormatter formatter;

    @Override
    @Before
    public void setUp() {
        super.setUp();

        formatter = new RpgleFormatter(createFormatterConfig());
        formatter.setSourceLength(MAX_LINE_LENGTH);
    }

    @Test
    public void enoughRoom_isMovedToTheLeft() throws RpgleFormatterException {
        assertFormatted(new String[] { "if a = 1;", "  x = 12345;        // it's a comment ab", "endif;" }, "if a = 1;",
            "x = 12345;           // it's a comment ab", "endif;");
    }

    @Test
    public void tooLittleRoom_isPutInFrontOfTheLine() throws RpgleFormatterException {
        assertFormatted(new String[] { "if a = 1;", "  // comment", "  x = 12345 + yyyyyyyyyyyyyyy;", "endif;" }, "if a = 1;",
            "x = 12345 + yyyyyyyyyyyyyyy; // comment", "endif;");
    }

    /**
     * A line, that is longer than the end column already, may keep its length,
     * if the comment cannot be wrapped.
     */
    @Test
    public void lineTooLongBefore_keepsLengthOfTheLine() throws RpgleFormatterException {

        String comment = "//-------------------------------------------";

        assertFormatted(new String[] { "if a = 1;", "  x = 1; " + comment, "endif;" }, "if a = 1;", "x = 1;   " + comment, "endif;");
        assertFormatted(new String[] { "if a = 1;", "  " + comment, "  x = 1;", "endif;" }, "if a = 1;", "x = 1; " + comment, "endif;");
    }

    @Test
    public void betweenTheLinesOfAStatement() throws RpgleFormatterException {

        // @formatter:off
        assertFormatted(new String[] {
            "if a = 1;",
            "  if b = '//' and     // the first one a",
            "     // the last",
            "     ddddddddddddd = eeeeeeeeeeeee;",
            "  endif;",
            "endif;"
        },
            "if a = 1;",
            "if b = '//' and        // the first one a",
            "   ddddddddddddd = eeeeeeeeeeeee; // the last",
            "endif;",
            "endif;"
        );
        // @formatter:on
    }

    @Test
    public void behindABranch() throws RpgleFormatterException {

        // @formatter:off
        assertFormatted(new String[] {
            "if a = 1;",
            "  select;",
            "  // the first one",
            "  when bbbbbbbbbbbbbb = ccccc;",
            "    x = 1;",
            "  endsl;",
            "endif;"
        },
            "if a = 1;",
            "select;",
            "when bbbbbbbbbbbbbb = ccccc; // the first one",
            "x = 1;",
            "endsl;",
            "endif;"
        );
        // @formatter:on
    }

    /**
     * The compiler skips comment lines between the parts of the literal.
     */
    @Test
    public void behindAContinuedLiteral_isPutInFrontOfTheLine() throws RpgleFormatterException {

        // @formatter:off
        assertFormatted(new String[] {
            "if a = 1;",
            "  x = 'abc+",
            "  // it's",
            "  // comment",
            "  defghijklmnopqrstuvwxyz1234567';",
            "endif;"
        },
            "if a = 1;",
            "x = 'abc+",
            "// it's",
            "defghijklmnopqrstuvwxyz1234567'; // comment",
            "endif;"
        );
        // @formatter:on
    }

    @Test
    public void behindEmbeddedSql_isPutInFrontOfTheStatement() throws RpgleFormatterException {

        // @formatter:off
        assertFormatted(new String[] {
            "if a = 1;",
            "  // it's x",
            "  exec sql select aa -- it's a",
            "  into :xxxxxxxxxxxxxxx from tttttt;",
            "endif;"
        },
            "if a = 1;",
            "exec sql select aa -- it's a",
            "into :xxxxxxxxxxxxxxx from tttttt; // it's x",
            "endif;"
        );
        // @formatter:on
    }

    /**
     * The comments, that are put in front of the statement, keep their order.
     */
    @Test
    public void severalComments_keepTheirOrder() throws RpgleFormatterException {

        // @formatter:off
        assertFormatted(new String[] {
            "if a = 1;",
            "  // the first",
            "  // the second",
            "  exec sql select aaaaaaaaaaaa, bbbbbb",
            "  into :xxxxxxx, :y from ttttttt;",
            "endif;"
        },
            "if a = 1;",
            "exec sql select aaaaaaaaaaaa, bbbbbb // the first",
            "into :xxxxxxx, :y from ttttttt; // the second",
            "endif;"
        );
        assertFormatted(new String[] {
            "if a = 1;",
            "  x = 'abcdefg+",
            "  // the first",
            "  hijklmnopqrstuvwxyz123456789' +",
            "  'abcdefg+",
            "  // the second",
            "  hijklmnopqrstuvwxyz1234567';",
            "endif;"
        },
            "if a = 1;",
            "x = 'abcdefg+",
            "hijklmnopqrstuvwxyz123456789' + // the first",
            "'abcdefg+",
            "hijklmnopqrstuvwxyz1234567'; // the second",
            "endif;"
        );
        // @formatter:on
    }

    /**
     * The RPG compiler does not know a comment of SQL, therefore it must stay
     * in the SQL statement.
     */
    @Test
    public void commentOfSql_isPutInFrontOfTheFirstWord() throws RpgleFormatterException {

        for (String comment : new String[] { "-- it's a; b", "/* it's a; */" }) {

            // @formatter:off
            assertFormatted(new String[] {
                "if a = 1;",
                "  exec sql",
                "    " + comment,
                "    select aaaaaa into :x from t;",
                "endif;"
            },
                "if a = 1;",
                "exec sql select aaaaaa into :x from t; " + comment,
                "endif;"
            );
            assertFormatted(new String[] {
                "if a = 1;",
                "  // in RPG",
                "  exec sql",
                "    " + comment,
                "    select 'aaaaaaaaaaaaaaaa+",
                "    bbbb' into :xxxxxxxxxxxxxxxxx",
                "    from tttttttttttttttttttttttttt;",
                "endif;"
            },
                "if a = 1;",
                "exec sql select 'aaaaaaaaaaaaaaaa+",
                "  bbbb' into :xxxxxxxxxxxxxxxxx " + comment,
                "  from tttttttttttttttttttttttttt; // in RPG",
                "endif;"
            );
            // @formatter:on
        }
    }

    /**
     * The first word is on a line of its own already.
     */
    @Test
    public void commentOfSql_behindExecSql() throws RpgleFormatterException {

        // @formatter:off
        assertFormatted(new String[] {
            "if a = 1;",
            "  exec sql",
            "    -- it's the comment",
            "    select aaaaaaaaaaaaaaa",
            "    into :x from t;",
            "endif;"
        },
            "if a = 1;",
            "exec sql",
            "  select aaaaaaaaaaaaaaa -- it's the comment",
            "  into :x from t;",
            "endif;"
        );
        // @formatter:on
    }

    /**
     * The comments in front of the first word stay in front of the comment,
     * that is moved.
     */
    @Test
    public void commentOfSql_keepsItsOrder() throws RpgleFormatterException {

        String[][] starts = { { "exec sql -- first" }, { "exec sql", "  -- first" }, { "exec sql // first" }, { "exec sql /* first", "  one */" } };
        for (String[] start : starts) {

            List<String> source = new ArrayList<>(Arrays.asList("if a = 1;"));
            List<String> expected = new ArrayList<>(source);
            for (String line : start) {
                source.add(line);
                expected.add("  " + line);
            }
            source.addAll(Arrays.asList("  select aaaaaa into :x from ttt; -- second", "endif;"));
            expected.addAll(Arrays.asList("    -- second", "    select aaaaaa into :x from ttt;", "endif;"));

            assertFormatted(expected.toArray(new String[0]), source.toArray(new String[0]));
        }

        assertFormatted(new String[] { "if a = 1;", "  exec sql /* first */", "    -- second", "    select aaaaaa into :x;", "endif;" }, "if a = 1;",
            "exec sql /* first */ select aaaaaa into :x; -- second", "endif;");
    }

    /**
     * Two slashes in a literal are no comment, so the line stays too long.
     */
    @Test
    public void withoutComment_isAnError() throws RpgleFormatterException {

        for (String line : new String[] { "x = 'http://www.example.com/index.html';", "exec sql set :a = 'http://example/a.b';" }) {

            assertArrayEquals(new String[] { "if a = 1;", line, "endif;" }, format("if a = 1;", line, "endif;"));
            assertEquals(1, formatter.getErrorCount());
        }
    }

    private void assertFormatted(String[] expected, String... source) throws RpgleFormatterException {

        String[] result = format(source);

        assertArrayEquals(expected, result);
        assertEquals(0, formatter.getErrorCount());

        // Formatting again changes nothing
        assertArrayEquals(expected, format(result));
        assertEquals(0, formatter.getErrorCount());
    }

    private String[] format(String... source) throws RpgleFormatterException {
        return formatter.format(new TextLinesInput(source), 0).toLines();
    }
}
