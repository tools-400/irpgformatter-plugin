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

import java.util.Locale;

import org.junit.Before;
import org.junit.Test;

import de.tools400.lpex.irpgformatter.formatter.RpgleFormatter;
import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.input.TextLinesInput;
import de.tools400.lpex.irpgformatter.preferences.ConditionParentheses;
import de.tools400.lpex.irpgformatter.preferences.KeywordCasingStyle;

/**
 * Unit tests for the outer parentheses of the conditions of IF, ELSEIF, WHEN,
 * DOW and DOU, see preference "Outer parentheses of conditions".
 */
public class ConditionParenthesesTest extends AbstractTestCase {

    private static int MAX_LINE_LENGTH = 90;

    private static final String[] OPERATION_CODES = { "if", "elseif", "when", "dow", "dou" };

    private RpgleFormatter formatter;

    @Override
    @Before
    public void setUp() {
        super.setUp();

        formatter = new RpgleFormatter(createFormatterConfig());
        formatter.setSourceLength(MAX_LINE_LENGTH);
    }

    // ----------------------------------------------------------------------
    // Off
    // ----------------------------------------------------------------------

    @Test
    public void off_leavesConditionsUnchanged() throws RpgleFormatterException {

        assertArrayEquals(new String[] { "if a = 1;", "elseif (b = 2);", "endif;" }, format("if a = 1;", "elseif (b = 2);", "endif;"));
    }

    // ----------------------------------------------------------------------
    // With parentheses
    // ----------------------------------------------------------------------

    @Test
    public void with_addsParentheses() throws RpgleFormatterException {

        setStyle(ConditionParentheses.WITH_PARENTHESES);

        assertArrayEquals(new String[] { "if (a = 1);", "endif;" }, format("if a = 1;", "endif;"));
    }

    @Test
    public void with_allOperationCodes() throws RpgleFormatterException {

        setStyle(ConditionParentheses.WITH_PARENTHESES);

        // @formatter:off
        String[] result = format(
            "if a = 1;",
            "elseif a = 2;",
            "endif;",
            "dow a < 9;",
            "enddo;",
            "dou a > 9;",
            "enddo;",
            "select;",
            "when a = 3;",
            "endsl;"
        );
        // @formatter:on

        assertEquals("if (a = 1);", result[0]);
        assertEquals("elseif (a = 2);", result[1]);
        assertEquals("dow (a < 9);", result[3]);
        assertEquals("dou (a > 9);", result[5]);
        assertEquals("when (a = 3);", result[8]);
    }

    @Test
    public void with_keepsExistingParentheses() throws RpgleFormatterException {

        setStyle(ConditionParentheses.WITH_PARENTHESES);

        assertArrayEquals(new String[] { "if (a = 1);", "endif;" }, format("if (a = 1);", "endif;"));
    }

    @Test
    public void with_parenthesesOfPartsAreNoOuterParentheses() throws RpgleFormatterException {

        setStyle(ConditionParentheses.WITH_PARENTHESES);

        assertArrayEquals(new String[] { "if ((a = 1) and (b = 2));", "endif;" }, format("if (a = 1) and (b = 2);", "endif;"));
    }

    @Test
    public void with_operationExtender() throws RpgleFormatterException {

        setStyle(ConditionParentheses.WITH_PARENTHESES);

        assertArrayEquals(new String[] { "IF(M) (a > b);", "endif;" }, format("IF(M) a > b;", "endif;"));
    }

    @Test
    public void with_parenthesesOfFunctionsLiteralsAndComments() throws RpgleFormatterException {

        setStyle(ConditionParentheses.WITH_PARENTHESES);

        // @formatter:off
        String[] result = format(
            "if %parms() >= 2;",
            "elseif x = ')'; // (comment)",
            "elseif *in(10);",
            "endif;"
        );
        // @formatter:on

        assertEquals("if (%parms() >= 2);", result[0]);
        assertEquals("elseif (x = ')'); // (comment)", result[1]);
        assertEquals("elseif (*in(10));", result[2]);
    }

    @Test
    public void with_continuedLinesStayAligned() throws RpgleFormatterException {

        setStyle(ConditionParentheses.WITH_PARENTHESES);

        // @formatter:off
        String[] result = format(
            "DCL-PROC p;",
            "if a = 1",
            "   and b = 2;",
            "endif;",
            "END-PROC;"
        );
        // @formatter:on

        assertEquals("  if (a = 1", result[1]);
        assertEquals("      and b = 2);", result[2]);
    }

    @Test
    public void with_whenIsHasNoCondition() throws RpgleFormatterException {

        setStyle(ConditionParentheses.WITH_PARENTHESES);

        assertArrayEquals(new String[] { "select a;", "when-is 1;", "endsl;" }, format("select a;", "when-is 1;", "endsl;"));
    }

    @Test
    public void with_lineTooLong_leavesStatementUnchanged() throws RpgleFormatterException {

        setStyle(ConditionParentheses.WITH_PARENTHESES);
        formatter.setSourceLength(10);

        assertArrayEquals(new String[] { "if a = 1;", "endif;" }, format("if a = 1;", "endif;"));
        assertEquals(1, formatter.getErrorCount());
    }

    /**
     * A name may start like an operation code and go on with $, # or @, which
     * appear as different symbols on some code pages, e.g. @ as § in CCSID 273.
     */
    @Test
    public void with_nameStartsLikeOperationCode_isNoCondition() throws RpgleFormatterException {

        setStyle(ConditionParentheses.WITH_PARENTHESES);

        assertArrayEquals(new String[] { "if# = 1;" }, format("if# = 1;"));
        assertArrayEquals(new String[] { "when$ = 1;" }, format("when$ = 1;"));
        assertArrayEquals(new String[] { "dow@(1) = 1;" }, format("dow@(1) = 1;"));
        assertArrayEquals(new String[] { "elseif§ = 1;" }, format("elseif§ = 1;"));
    }

    @Test
    public void with_noBlankBehindOperationCode() throws RpgleFormatterException {

        setStyle(ConditionParentheses.WITH_PARENTHESES);

        for (String opCode : OPERATION_CODES) {
            assertStatement(opCode + " (%len(c)=1);", opCode + "%len(c)=1;");
            assertStatement(opCode + " ('a'=c); // comment", opCode + "'a'=c; // comment");
            assertStatement(opCode + " (*in01);", opCode + "*in01;");
            assertStatement(opCode + " (+1=n);", opCode + "+1=n;");
            assertStatement(opCode + " (.5=n);", opCode + ".5=n;");
            assertStatement(opCode + " (,5=n);", opCode + ",5=n;");
            assertStatement(opCode + " (%len(c)=1 and (a));", opCode + "%len(c)=1 and (a);");
        }
    }

    @Test
    public void with_noBlankBehindOperationExtender() throws RpgleFormatterException {

        setStyle(ConditionParentheses.WITH_PARENTHESES);

        for (String opCode : OPERATION_CODES) {
            assertStatement(opCode + "(m) (a);", opCode + "(m)a;");
            assertStatement(opCode + "(R) (%len(c)=1);", opCode + "(R)%len(c)=1;");
            assertStatement(opCode + "(m) (-1=n);", opCode + "(m)-1=n;");
            assertStatement(opCode + "(m) ((a) and (b));", opCode + "(m)(a) and (b);");
            assertStatement(opCode + "(m)(x=y);", opCode + "(m)(x=y);");
        }
    }

    @Test
    public void with_noBlank_continuedLinesStayAligned() throws RpgleFormatterException {

        setStyle(ConditionParentheses.WITH_PARENTHESES);

        // @formatter:off
        String[] result = format(
            "if%len(c)=1 // first;",
            "  // comment",
            "  and b=2;",
            "endif;"
        );
        // @formatter:on

        assertArrayEquals(new String[] { "if (%len(c)=1 // first;", "    // comment", "    and b=2);", "endif;" }, result);
        assertArrayEquals(result, format(result));
    }

    /**
     * The compiler takes a parenthesis directly behind the operation code for
     * an operation extender, only (M) and (R) are valid.
     */
    @Test
    public void parenthesisIsNoValidOperationExtender_leavesStatementUnchanged() throws RpgleFormatterException {

        for (ConditionParentheses style : ConditionParentheses.values()) {
            setStyle(style);
            for (String opCode : OPERATION_CODES) {
                assertStatement(opCode + "(found);", opCode + "(found);");
                assertStatement(opCode + "(m);", opCode + "(m);");
                assertStatement(opCode + "(e) and b;", opCode + "(e) and b;");
                assertStatement(opCode + "(%len(c)=1);", opCode + "(%len(c)=1);");
                assertStatement(opCode + "(a=b) or (c=d);", opCode + "(a=b) or (c=d);");
            }
        }
    }

    @Test
    public void blankMissing_isReportedAsWarning() throws RpgleFormatterException {

        for (ConditionParentheses style : new ConditionParentheses[] { ConditionParentheses.WITH_PARENTHESES,
            ConditionParentheses.WITHOUT_PARENTHESES }) {
            setStyle(style);
            for (String opCode : OPERATION_CODES) {
                assertBlankMissing(opCode, opCode + "((%parms() >= 2) and (a = *on));");
                assertBlankMissing(opCode, opCode + "(a=b) or (c=d);");
                assertBlankMissing(opCode, opCode + "(found);");
                assertBlankMissing(opCode, opCode + "(e) and b;");
                assertBlankMissing(opCode, opCode + "(m);");
                assertBlankMissing(opCode, opCode + "(R); // comment");
            }
        }
    }

    /**
     * Only the parentheses stay unchanged, the statement is indented and gets
     * the casing of the preferences. The warning has the line of the source.
     */
    @Test
    public void blankMissing_statementIsFormatted() throws RpgleFormatterException {

        setStyle(ConditionParentheses.WITH_PARENTHESES);
        formatter.getConfig().setFormatOperationCodesAndBuiltInFunctions(true);
        formatter.getConfig().setKeywordCasingStyle(KeywordCasingStyle.LOWERCASE);

        // @formatter:off
        String[] result = format(
            "dow a = 1;",
            "IF((%PARMS() >= 2)",
            "   and (b = 'x+",
            "            y'));",
            "endif;",
            "enddo;"
        );
        // @formatter:on

        assertEquals("dow (a = 1);", result[0]);
        assertEquals("  if((%parms() >= 2)", result[1]);
        assertEquals(1, formatter.getWarningCount());
        assertEquals(2, formatter.getWarnings().get(0).getStartLineNumber());
        assertEquals(4, formatter.getWarnings().get(0).getEndLineNumber());
        assertEquals(0, formatter.getErrorCount());
    }

    @Test
    public void blankMissing_off_isNotReported() throws RpgleFormatterException {

        format("if((a = 1) and (b = 2));", "endif;");

        assertEquals(0, formatter.getWarningCount());
    }

    @Test
    public void blankMissing_lineTooLong_isReportedAsErrorOnly() throws RpgleFormatterException {

        setStyle(ConditionParentheses.WITH_PARENTHESES);
        formatter.setSourceLength(12);

        String[] result = format("dow a = 1;", "if((a = 1));", "endif;", "enddo;");

        assertEquals("if((a = 1));", result[1]);
        assertEquals(1, formatter.getErrorCount());
        assertEquals(0, formatter.getWarningCount());
    }

    /**
     * Conditions, that the compiler accepts, and assignments to a field, that
     * has the name of an operation code.
     */
    @Test
    public void noBlankMissing_isNotReported() throws RpgleFormatterException {

        for (ConditionParentheses style : ConditionParentheses.values()) {
            setStyle(style);
            for (String opCode : OPERATION_CODES) {
                assertNoWarning(opCode + " ((a = 1) and (b = 2));");
                assertNoWarning(opCode + "(m)(found) and x;");
                assertNoWarning(opCode + "(R) ((a = 1));");
                assertNoWarning(opCode + "(m)", "  found;");
                assertNoWarning(opCode + "(R) // comment", "  // comment", "  (found);");
                assertNoWarning(opCode + "%parms() >= 2;");
                assertNoWarning(opCode, "((found) and x);");
                assertNoWarning("eval " + opCode + "(1) = 2;");
                assertNoWarning(opCode + "# = (1);");
            }
        }
    }

    @Test
    public void assignmentToNameOfOperationCode_isNoCondition() throws RpgleFormatterException {

        for (ConditionParentheses style : ConditionParentheses.values()) {
            setStyle(style);
            for (String operator : new String[] { "=", "+=", "-=", "*=", "/=", "**=" }) {
                assertStatement("dow" + operator + "2;", "dow" + operator + "2;");
            }
            assertStatement("when(1) = 2;", "when(1) = 2;");
        }
    }

    // ----------------------------------------------------------------------
    // Without parentheses
    // ----------------------------------------------------------------------

    @Test
    public void without_removesParentheses() throws RpgleFormatterException {

        setStyle(ConditionParentheses.WITHOUT_PARENTHESES);

        assertArrayEquals(new String[] { "dow not %eof(file);", "enddo;" }, format("dow (not %eof(file));", "enddo;"));
    }

    @Test
    public void without_removesAllOuterParenthesesAndTheirBlanks() throws RpgleFormatterException {

        setStyle(ConditionParentheses.WITHOUT_PARENTHESES);

        assertArrayEquals(new String[] { "if a = 1;", "elseif a = 2;", "endif;" }, format("if ((a = 1));", "elseif ( a = 2 );", "endif;"));
    }

    @Test
    public void without_parenthesesOfPartsAreNoOuterParentheses() throws RpgleFormatterException {

        setStyle(ConditionParentheses.WITHOUT_PARENTHESES);

        assertArrayEquals(new String[] { "if (a = 1) and (b = 2);", "endif;" }, format("if (a = 1) and (b = 2);", "endif;"));
    }

    @Test
    public void without_noBlankBehindOperationExtender() throws RpgleFormatterException {

        setStyle(ConditionParentheses.WITHOUT_PARENTHESES);

        for (String opCode : OPERATION_CODES) {
            assertStatement(opCode + "(m) x=y;", opCode + "(m)(x=y);");
            assertStatement(opCode + "(R) a;", opCode + "(R)(( a ));");
            assertStatement(opCode + "(m) x=y;", opCode + "(m) (x=y);");
            assertStatement(opCode + "(m)(a) and (b);", opCode + "(m)(a) and (b);");
            assertStatement(opCode + "(m)a;", opCode + "(m)a;");
            assertStatement(opCode + "%len(c)=1;", opCode + "%len(c)=1;");
        }
    }

    @Test
    public void without_noBlank_continuedLinesStayAligned() throws RpgleFormatterException {

        setStyle(ConditionParentheses.WITHOUT_PARENTHESES);

        // @formatter:off
        String[] result = format(
            "if(m)((x=y",
            "       and a));",
            "endif;"
        );
        // @formatter:on

        assertArrayEquals(new String[] { "if(m) x=y", "      and a;", "endif;" }, result);
        assertArrayEquals(result, format(result));
    }

    @Test
    public void without_continuedLinesStayAligned() throws RpgleFormatterException {

        setStyle(ConditionParentheses.WITHOUT_PARENTHESES);

        // @formatter:off
        String[] result = format(
            "if (a = 1",
            "    and b = 2);",
            "endif;"
        );
        // @formatter:on

        assertArrayEquals(new String[] { "if a = 1", "   and b = 2;", "endif;" }, result);
    }

    @Test
    public void without_closingParenthesisStartsLine_leavesStatementUnchanged() throws RpgleFormatterException {

        setStyle(ConditionParentheses.WITHOUT_PARENTHESES);

        // @formatter:off
        String[] result = format(
            "if (a = 1",
            ");",
            "endif;"
        );
        // @formatter:on

        assertArrayEquals(new String[] { "if (a = 1", ");", "endif;" }, result);
    }

    @Test
    public void without_continuedLiteral_leavesStatementUnchanged() throws RpgleFormatterException {

        setStyle(ConditionParentheses.WITHOUT_PARENTHESES);

        // @formatter:off
        String[] result = format(
            "if (x = 'abc+",
            "     def');",
            "endif;"
        );
        // @formatter:on

        assertEquals("if (x = 'abc+", result[0]);
    }

    // ----------------------------------------------------------------------
    // Helpers
    // ----------------------------------------------------------------------

    private void setStyle(ConditionParentheses style) {
        formatter.getConfig().setConditionParentheses(style);
    }

    /**
     * Compares the first formatted line and checks, that a second format does
     * not change it.
     */
    private void assertStatement(String expected, String source) throws RpgleFormatterException {
        assertEquals(expected, format(source)[0].trim());
        assertEquals(expected, format(expected)[0].trim());
    }

    private void assertBlankMissing(String opCode, String source) throws RpgleFormatterException {

        assertEquals(source, format(source)[0].trim());

        assertEquals(source, 1, formatter.getWarningCount());
        assertEquals("Warning on line #1: The parentheses of the condition were not changed, because a blank is missing between "
            + opCode.toUpperCase(Locale.ROOT) + " and the parenthesis.", formatter.getWarningMessages()[0]);
    }

    private void assertNoWarning(String... source) throws RpgleFormatterException {
        format(source);
        assertEquals(String.join(" ", source), 0, formatter.getWarningCount());
    }

    private String[] format(String... source) throws RpgleFormatterException {
        return formatter.format(new TextLinesInput(source), 0).toLines();
    }
}
