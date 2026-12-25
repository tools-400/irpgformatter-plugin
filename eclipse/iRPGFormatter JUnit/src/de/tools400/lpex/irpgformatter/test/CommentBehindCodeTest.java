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
import de.tools400.lpex.irpgformatter.preferences.CalculationFormatter;
import de.tools400.lpex.irpgformatter.preferences.ConditionParentheses;

/**
 * Unit tests for the comments behind the code of declarations and calculations:
 * a comment, that does not fit into the line, is continued below, like the Java
 * formatter of Eclipse does it.
 */
public class CommentBehindCodeTest extends AbstractTestCase {

    private static int MAX_LINE_LENGTH = 50;

    /** In milliseconds */
    private static final long TIMEOUT = 10000;

    private RpgleFormatter formatter;

    @Override
    @Before
    public void setUp() {
        super.setUp();

        formatter = new RpgleFormatter(createFormatterConfig());
        formatter.setSourceLength(MAX_LINE_LENGTH);
    }

    // ----------------------------------------------------------------------
    // Declarations
    // ----------------------------------------------------------------------

    @Test
    public void declaration_isWrappedAtWordBoundaries() throws RpgleFormatterException {

        // @formatter:off
        assertFormatted(new String[] {
            "dcl-s total packed(15: 0); // it's the sum of all",
            "                           // the lines",
            "dcl-s x ind;"
        },
            "dcl-s total packed(15:0); // it's the sum of all the lines",
            "dcl-s x ind;"
        );
        // @formatter:on
    }

    @Test
    public void declaration_everyTypeOfDeclaration() throws RpgleFormatterException {

        // @formatter:off
        assertFormatted(new String[] {
            "ctl-opt nomain; // the first and the second part",
            "                // of the comment",
            "dcl-ds a qualified; // the first and the second",
            "                    // part of the comment",
            "  b char(1); // the first and the second part of",
            "             // the comment",
            "end-ds; // the first and the second part of the",
            "        // comment"
        },
            "ctl-opt nomain; // the first and the second part of the comment",
            "dcl-ds a qualified; // the first and the second part of the comment",
            "b char(1); // the first and the second part of the comment",
            "end-ds; // the first and the second part of the comment"
        );
        // @formatter:on
    }

    /**
     * Comment lines, that continue the comment, follow it. Another comment line
     * belongs to the next statement.
     */
    @Test
    public void declaration_continuedCommentFollowsTheComment() throws RpgleFormatterException {

        // @formatter:off
        assertFormatted(new String[] {
            "dcl-ds d qualified;",
            "  event char(1); // Trigger event",
            "                 // 1 = *INSERT",
            "                 //   2 = *DELETE",
            "  // the time",
            "  time  char(1);",
            "end-ds;"
        },
            "dcl-ds d qualified;",
            "event   char(1);         // Trigger event",
            "                         // 1 = *INSERT",
            "                         //   2 = *DELETE",
            "                    // the time",
            "time char(1);",
            "end-ds;"
        );
        // @formatter:on
    }

    /**
     * The lines of a comment are not joined, but a line, that does not fit any
     * longer, is wrapped again.
     */
    @Test
    public void declaration_continuedCommentIsWrappedAgain() throws RpgleFormatterException {

        // @formatter:off
        assertFormatted(new String[] {
            "dcl-s total packed(15: 0); // the sum",
            "                           // of all the lines of",
            "                           // the order",
            "                           // of today"
        },
            "dcl-s total packed(15:0); // the sum",
            "                          // of all the lines of the order",
            "                          // of today"
        );
        // @formatter:on
    }

    @Test
    public void declaration_tooLittleRoom_isPutInFront() throws RpgleFormatterException {

        // 19 characters
        assertFormatted(new String[] { "// 34567890123 56789", "dcl-s x23456789 varchar(12345);" },
            "dcl-s x23456789 varchar(12345); // 34567890123 56789");

        // 20 characters
        formatter.setSourceLength(MAX_LINE_LENGTH + 2);
        assertFormatted(new String[] { "dcl-s x23456789 varchar(12345); // 34567890123", "                                // 5678901234" },
            "dcl-s x23456789 varchar(12345); // 34567890123 5678901234");
    }

    @Test
    public void declaration_continuedCommentWithTooLittleRoom_isPutInFront() throws RpgleFormatterException {

        // @formatter:off
        assertFormatted(new String[] {
            "dcl-ds d qualified;",
            "  // the first line",
            "  // the second line is longer",
            "  a234567890123456789 packed(15: 0);",
            "end-ds;"
        },
            "dcl-ds d qualified;",
            "a234567890123456789 packed(15:0); // the first line",
            "                                  // the second line is longer",
            "end-ds;"
        );
        // @formatter:on
    }

    /**
     * A word is never cut.
     */
    @Test
    public void declaration_longWord_isPutInFront() throws RpgleFormatterException {

        assertFormatted(new String[] { "// see https://www.example.com/index", "dcl-s total packed(15: 0);" },
            "dcl-s total packed(15:0); // see https://www.example.com/index");
        assertFormatted(new String[] { "//----------------------------", "dcl-s total packed(15: 0);" },
            "dcl-s total packed(15:0); //----------------------------");
    }

    @Test
    public void declaration_longWordWithoutRoomInFront_isAnError() throws RpgleFormatterException {

        String source = "dcl-s  x ind; // 4567890123456789012345678901234567890123456789012";

        assertArrayEquals(new String[] { source, "              // continued" }, format(source, "              // continued"));
        assertEquals(1, formatter.getErrorCount());
    }

    @Test
    public void declaration_commentsBetweenTheLines_goInFront() throws RpgleFormatterException {

        // @formatter:off
        assertFormatted(new String[] {
            "// the type",
            "// of x",
            "dcl-s total packed(15: 0); // it's the sum of all",
            "                           // the lines"
        },
            "dcl-s total // the type",
            "            // of x",
            "  packed(15:0); // it's the sum of all the lines"
        );
        // @formatter:on
    }

    @Test
    public void declaration_withConditionalGroup() throws RpgleFormatterException {

        // @formatter:off
        assertFormatted(new String[] {
            "dcl-s total",
            "  /if defined(X)",
            "    packed(15: 0)",
            "  /else",
            "    packed(5: 0)",
            "  /endif",
            "  inz(0); // the sum of all the lines of the order",
            "          // of today",
            "dcl-s x ind;"
        },
            "dcl-s total",
            "  /if defined(X)",
            "    packed(15:0)",
            "  /else",
            "    packed(5:0)",
            "  /endif",
            "  inz(0); // the sum of all the lines of the order of today",
            "dcl-s x ind;"
        );
        // @formatter:on
    }

    // ----------------------------------------------------------------------
    // Calculations
    // ----------------------------------------------------------------------

    @Test
    public void calculation_keepsItsColumn() throws RpgleFormatterException {

        // @formatter:off
        assertFormatted(new String[] {
            "if a = 1;",
            "  x = 1;       // the first line",
            "               // the second line",
            "  // comment of y",
            "  y = 1;",
            "endif;"
        },
            "if a = 1;",
            "x = 1;       // the first line",
            "             // the second line",
            "       // comment of y",
            "y = 1;",
            "endif;"
        );
        // @formatter:on
    }

    /**
     * The comment is moved to the left first. It is wrapped only, if it does
     * not fit there either.
     */
    @Test
    public void calculation_isMovedToTheLeftFirst() throws RpgleFormatterException {

        // @formatter:off
        assertFormatted(new String[] {
            "if a = 1;",
            "  x = 1;                       // the first line",
            "                               // the longest line",
            "  y = 1; // this comment is wrapped, because it is",
            "         // too long",
            "endif;"
        },
            "if a = 1;",
            "x = 1;                          // the first line",
            "                                // the longest line",
            "y = 1;                 // this comment is wrapped, because it is too long",
            "endif;"
        );
        // @formatter:on
    }

    @Test
    public void calculation_betweenTheLinesOfAStatement() throws RpgleFormatterException {

        // @formatter:off
        assertFormatted(new String[] {
            "if a = 1 and // the first condition of the",
            "             // statement",
            "   b = 2 and    // the second",
            "                // condition",
            "   c = 'abc+",
            "   def' and // it's behind a literal, that is",
            "            // continued",
            "   d = 4; // the last condition of the statement",
            "          // is this one",
            "endif;"
        },
            "if a = 1 and    // the first condition of the statement",
            "   b = 2 and    // the second",
            "                // condition",
            "   c = 'abc+",
            "   def' and     // it's behind a literal, that is continued",
            "   d = 4;       // the last condition of the statement is this one",
            "endif;"
        );
        // @formatter:on
    }

    /**
     * The continued comment is recognized in the original lines: the
     * parentheses move the comment, but not the comment line below.
     */
    @Test
    public void calculation_parenthesesAreRemoved() throws RpgleFormatterException {

        formatter.getConfig().setConditionParentheses(ConditionParentheses.WITHOUT_PARENTHESES);

        // @formatter:off
        assertFormatted(new String[] {
            "if a = 1;  // the first line",
            "           // the second line",
            "endif;"
        },
            "if (a = 1);  // the first line",
            "             // the second line",
            "endif;"
        );
        // @formatter:on
    }

    @Test
    public void calculation_tooLittleRoom_isPutInFrontOfTheLine() throws RpgleFormatterException {

        // @formatter:off
        assertFormatted(new String[] {
            "if a = 1;",
            "  if b = 2 and // first",
            "     // the second one",
            "     // is continued",
            "     ccccccccccccccc = ddddddddddddd;",
            "  endif;",
            "endif;"
        },
            "if a = 1;",
            "if b = 2 and // first",
            "   ccccccccccccccc = ddddddddddddd; // the second one",
            "                                    // is continued",
            "endif;",
            "endif;"
        );
        // @formatter:on
    }

    /**
     * The rule applies also to a line, that was too long before.
     */
    @Test
    public void calculation_lineTooLongBefore_isWrapped() throws RpgleFormatterException {

        // @formatter:off
        assertFormatted(new String[] {
            "x = 1; // this comment is wrapped, because it is",
            "       // too long",
            "y = 1;"
        },
            "x = 1; // this comment is wrapped, because it is too long",
            "y = 1;"
        );
        // @formatter:on
    }

    /**
     * A comment, that fits nowhere, keeps its length.
     */
    @Test
    public void calculation_longWordWithoutRoom_isUnchanged() throws RpgleFormatterException {

        String word = "// 4567890123456789012345678901234567890123456789012";

        assertFormatted(new String[] { "x = 1; " + word, "       // continued" }, "x = 1; " + word, "       // continued");
    }

    @Test
    public void calculation_atTheEndOfTheSource() throws RpgleFormatterException {

        // @formatter:off
        assertFormatted(new String[] {
            "if a = 1;",
            "endif; // the first line",
            "       // the second line"
        },
            "if a = 1;",
            "  endif; // the first line",
            "         // the second line"
        );
        // @formatter:on
    }

    /**
     * A comment is always put in front of its line, also if the line continues
     * a literal: the compiler skips comment lines there, too. So the comments
     * of a statement keep their order.
     */
    @Test
    public void calculation_severalCommentsKeepTheirOrder() throws RpgleFormatterException {

        // @formatter:off
        assertFormatted(new String[] {
            "if a = 1;",
            "  x = %trim(b) + // the first",
            "    // the second",
            "    ccccccccccccccc + dddddddddddddddddd +",
            "    'abc +",
            "    // the third",
            "    // the fourth",
            "    defghijklmnopqrstuvwxyz 123456789' +",
            "    e; // the last",
            "endif;"
        },
            "if a = 1;",
            "x = %trim(b) + // the first",
            "  ccccccccccccccc + dddddddddddddddddd + // the second",
            "  'abc +",
            "  // the third",
            "  defghijklmnopqrstuvwxyz 123456789' + // the fourth",
            "  e; // the last",
            "endif;"
        );
        assertFormatted(new String[] {
            "x = %trim(b) + // the first",
            "  'abc -",
            "  // the second",
            "  defghijklmnopqrstuvwxyz 123456789ab';",
        },
            "x = %trim(b) + // the first",
            "  'abc -",
            "  defghijklmnopqrstuvwxyz 123456789ab'; // the second"
        );
        // @formatter:on
    }

    /**
     * The comments of embedded SQL are left to the SQL formatter.
     */
    @Test
    public void embeddedSql_isNotWrapped() throws RpgleFormatterException {

        // @formatter:off
        assertFormatted(new String[] {
            "exec sql select a into :x from t; // the comment behind the semicolon",
            "// is not continued",
            "x = 1;"
        },
            "exec sql select a into :x from t; // the comment behind the semicolon",
            "                                  // is not continued",
            "x = 1;"
        );
        // @formatter:on
    }

    // ----------------------------------------------------------------------
    // Lines with a meaning of their own
    // ----------------------------------------------------------------------

    /**
     * A part of the comment must neither become a directive of the formatter
     * nor an empty comment nor the delimiter of ILEDoc.
     */
    @Test
    public void wrappedPart_getsNoMeaningOfItsOwn() throws RpgleFormatterException {

        // @formatter:off
        assertFormatted(new String[] {
            "x = 1; // this comment does not contain the",
            "       // directive @formatter:off",
            "// comment of y",
            "y = 1;"
        },
            "x = 1; // this comment does not contain the directive @formatter:off",
            "  // comment of y",
            "  y = 1;"
        );
        assertFormatted(new String[] {
            "x = 1; //a comment without a blank, but it has one",
            "       // / as a word"
        },
            "x = 1; //a comment without a blank, but it has one / as a word"
        );
        // @formatter:on
    }

    /**
     * The last two words fit into no line together. The search for the line
     * breaks must not try all combinations.
     */
    @Test(timeout = TIMEOUT)
    public void wrappedPart_longWordInFrontOfDirective_isFast() throws RpgleFormatterException {

        formatter.setSourceLength(40);

        StringBuilder line = new StringBuilder("x = 1; //");
        for (int i = 0; i < 40; i++) {
            line.append(" word");
        }
        line.append(" RpgleFormatterDirective @formatter:off");

        assertFormatted(new String[] { line.toString() }, line.toString());
    }

    @Test
    public void emptyCommentBehindCode_isPutInFront() throws RpgleFormatterException {
        assertFormatted(new String[] { "//", "dcl-s x23456789012345678901234567 varchar(12345);" },
            "dcl-s x23456789012345678901234567 varchar(12345); //");
    }

    @Test
    public void directiveBehindCode_isNotPutInFront() throws RpgleFormatterException {

        String line = "xxxxxxxxxxxxxxxx = yyyyyyyyyyyyyyyyyyy; // @formatter:off";

        assertFormatted(new String[] { line, "y = 1;" }, line, "  y = 1;");
    }

    @Test
    public void linesWithAMeaningOfTheirOwn_doNotContinueTheComment() throws RpgleFormatterException {

        for (String comment : new String[] { "//", "///" }) {

            // @formatter:off
            assertFormatted(new String[] {
                "x = 1;    // comment",
                comment,
                "y = 1;"
            },
                "x = 1;    // comment",
                "          " + comment,
                "y = 1;"
            );
            // @formatter:on
        }

        // The directive is found, although it starts in the same column
        String[] source = { "x = 1;    // comment", "          // @formatter:off", "   y = 1;" };
        assertFormatted(source, source);
    }

    @Test
    public void emptyCommentLinesAreRemoved_continuedCommentStays() throws RpgleFormatterException {

        formatter.getConfig().setRemoveEmptyCommentLines(true);

        // @formatter:off
        assertFormatted(new String[] {
            "x = 1; // first",
            "       // second",
            "",
            "// third",
            "y = 1;"
        },
            "x = 1; // first",
            "       // second",
            "       //",
            "       // third",
            "y = 1;"
        );
        // @formatter:on
    }

    @Test
    public void formatterOff_keepsTheComment() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "// @formatter:off",
            "  x = 1;  // this comment is not wrapped, because the formatter is off",
            "          // continued",
            "// @formatter:on",
            "y = 1;"
        };
        // @formatter:on

        assertFormatted(source, source);
    }

    /**
     * If the statement keeps its lines, the comment stays with it.
     */
    @Test
    public void calculationsNotFormatted_keepTheComment() throws RpgleFormatterException {

        formatter.getConfig().setCalculationFormatter(CalculationFormatter.OFF);

        // @formatter:off
        assertFormatted(new String[] {
            "  x = 1;  // this comment is not wrapped, because the formatter is off",
            "          // continued",
            "dcl-s x ind;"
        },
            "  x = 1;  // this comment is not wrapped, because the formatter is off",
            "          // continued",
            "  dcl-s x ind;"
        );
        // @formatter:on
    }

    // ----------------------------------------------------------------------
    // Selected lines
    // ----------------------------------------------------------------------

    /**
     * The continued comment belongs to the statement in front of the selection.
     */
    @Test
    public void selection_behindTheComment() throws RpgleFormatterException {

        String[] preceding = { "if a = 1;", "x = 1;     // first" };
        String[] selected = { "           // second", "y = 1;" };

        String[] result = formatter.formatSelection(new TextLinesInput(selected) {
            @Override
            public int getStartLineNumber() {
                return 3;
            }
        }, 0, preceding, new String[] { "endif;" }, 0, false).toLines();

        assertArrayEquals(new String[] { "           // second", "  y = 1;" }, result);
    }

    // ----------------------------------------------------------------------
    // Different end columns
    // ----------------------------------------------------------------------

    @Test
    public void differentEndColumns_keepTheWords() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "dcl-s total packed(15:0); // the sum of all the lines of the order of today",
            "if (total > 0) and // the first condition is, that there is something",
            "   customer = 'abc';   // and the second one, that the customer is right",
            "x = total; // the first line",
            "           // the second line is longer than the first one",
            "endif;",
        };
        // @formatter:on

        List<Integer> endColumns = Arrays.asList(45, 60, 80, 120);
        for (int first : endColumns) {
            formatter.setSourceLength(first);
            String[] result = format(source);
            assertEquals(getWords(source), getWords(result));

            for (int second : endColumns) {
                formatter.setSourceLength(second);
                String[] secondResult = format(result);
                assertEquals(getWords(source), getWords(secondResult));
                assertArrayEquals(first + " and " + second, secondResult, format(secondResult));
            }
        }
    }

    // ----------------------------------------------------------------------
    // Helpers
    // ----------------------------------------------------------------------

    /**
     * Returns the sorted words of the source without the comment signs.
     */
    private static List<String> getWords(String[] lines) {

        List<String> words = new ArrayList<>();
        for (String word : String.join(" ", lines).replaceAll("//|[(:);,]", " ").trim().split("\\s+")) {
            words.add(word);
        }
        words.sort(null);

        return words;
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
