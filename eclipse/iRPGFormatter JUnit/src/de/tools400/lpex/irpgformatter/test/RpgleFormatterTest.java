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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

import de.tools400.lpex.irpgformatter.formatter.BlockStructureException;
import de.tools400.lpex.irpgformatter.formatter.FormatError;
import de.tools400.lpex.irpgformatter.formatter.RpgleFormatter;
import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.input.TextLinesInput;
import de.tools400.lpex.irpgformatter.preferences.FormatterConfig;
import de.tools400.lpex.irpgformatter.preferences.KeywordCasingStyle;
import de.tools400.lpex.irpgformatter.preferences.ParameterSpacingStyle;
import de.tools400.lpex.irpgformatter.statement.CollectedStatement;

/**
 * Unit tests for {@link RpgleFormatter}.
 */
public class RpgleFormatterTest extends AbstractTestCase {

    private static int MAX_LINE_LENGTH = 90;

    private RpgleFormatter formatter;

    @Override
    @Before
    public void setUp() {
        super.setUp();

        formatter = new RpgleFormatter(createFormatterConfig());
        formatter.setSourceLength(MAX_LINE_LENGTH);
    }

    // --- format - test source ---

    @Test
    public void format_source() throws RpgleFormatterException {

        // @formatter:off
        String[] line = formatter.format(new TextLinesInput(
            "Ctl-Opt Option(*SrcStmt : *NoDebugIO);",
            "Dcl-Proc myProc Pointer( *Proc );",
            " Dcl-Pi *n;",
            "  marker VarChar( 10 ) Options( *Varsize );",
            " End-Pi;",
            " Dcl-S myPointer Pointer;",
            " Dcl-Pr myPrototype ExtProc( 'MODULE_myPrototype' );",
            "  mySubField1 VarChar(10);",
            "  mySubField2 VarChar(10);",
            " End-Pr;",
            " Dcl-C MY_CONSTANT 1;",
            " Dcl-Ds myStructure LikeDs( refStruct_t );",
            " Return *Null;",
            "End-Proc;"
        ),0).toLines();
        // @formatter:on

        assertEquals("ctl-opt option(*srcstmt: *nodebugio);", line[0]);
        assertEquals("dcl-proc myProc pointer(*proc);", line[1]);
        assertEquals("  dcl-pi *n;", line[2]);
        assertEquals("    marker varchar(10) options(*varsize);", line[3]);
        assertEquals("  end-pi;", line[4]);
        assertEquals("  dcl-s myPointer pointer;", line[5]);
        assertEquals("  dcl-pr myPrototype extproc('MODULE_myPrototype');", line[6]);
        assertEquals("    mySubField1 varchar(10);", line[7]);
        assertEquals("    mySubField2 varchar(10);", line[8]);
        assertEquals("  end-pr;", line[9]);
        assertEquals("  dcl-c MY_CONSTANT 1;", line[10]);
        assertEquals("  dcl-ds myStructure likeds(refStruct_t);", line[11]);
        assertEquals("  Return *Null;", line[12]); // calculations are indented
                                                   // only
        assertEquals("end-proc;", line[13]);
    }

    // --- format - changed or unchanged source ---

    @Test
    public void format_unformattedSource_isChanged() throws RpgleFormatterException {
        assertTrue(formatter.format(new TextLinesInput("Dcl-S myPointer Pointer;", "Return;"), 0).isChanged());
    }

    @Test
    public void format_formattedSource_isNotChanged() throws RpgleFormatterException {

        String[] formatted = formatter.format(new TextLinesInput("Dcl-S myPointer Pointer;", "Return;"), 0).toLines();

        assertFalse(formatter.format(new TextLinesInput(formatted), 0).isChanged());
    }

    // --- format - basic functionality ---

    @Test
    public void format_emptyInput() throws RpgleFormatterException {
        String[] result = formatter.format(new TextLinesInput(), 0).toLines();
        assertNotNull(result);
        assertEquals(0, result.length);
    }

    @Test
    public void format_blankLines() throws RpgleFormatterException {
        String[] result = formatter.format(new TextLinesInput("", "", ""), 0).toLines();
        assertEquals(3, result.length);
        assertEquals("", result[0]);
        assertEquals("", result[1]);
        assertEquals("", result[2]);
    }

    @Test
    public void format_freeDirective() throws RpgleFormatterException {
        String[] result = formatter.format(new TextLinesInput("**FREE"), 0).toLines();
        assertEquals(1, result.length);
        assertEquals("**free", result[0]);
    }

    @Test
    public void format_line_comment() throws RpgleFormatterException {
        String[] result = formatter.format(new TextLinesInput("dcl-s aField char(10); // This is a char field"), 0).toLines();
        assertEquals(1, result.length);
        assertEquals("dcl-s aField char(10); // This is a char field", result[0]);
    }

    @Test
    public void format_mixed_comments() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-pr lf_get... // first",
            "",
            "  // middle", 
            "  AppMsg...      // last",
            "  FileName",
            "    Char(10); // comment",
            "end-pr;"
        ),0).toLines();
      // @formatter:on
        assertEquals(5, result.length);
        assertEquals("// first", result[0]);
        assertEquals("// middle", result[1]);
        assertEquals("// last", result[2]);
        assertEquals("dcl-pr lf_getAppMsgFileName char(10); // comment", result[3]);
        assertEquals("end-pr;", result[4]);
    }

    /**
     * A standalone comment gets the indent of the next statement, like the IBM
     * formatter indents it.
     */
    @Test
    public void format_standalone_comment_inside_proc_is_indented_like_next_statement() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-proc myProc;",
            "// section comment",
            "  dcl-s myVar char(10);",
            "end-proc;"
        ), 0).toLines();
        // @formatter:on

        assertEquals(4, result.length);
        assertEquals("dcl-proc myProc;", result[0]);
        assertEquals("  // section comment", result[1]);
        assertEquals("  dcl-s myVar char(10);", result[2]);
        assertEquals("end-proc;", result[3]);
    }

    /**
     * A standalone comment with an indent of its own gets the indent of the
     * next statement, too.
     */
    @Test
    public void format_standalone_comment_inside_proc_is_unindented_like_next_statement() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-proc myProc;",
            "    // comment with 4 spaces",
            "  dcl-s myVar char(10);",
            "end-proc;"
        ), 0).toLines();
        // @formatter:on

        assertEquals(4, result.length);
        assertEquals("dcl-proc myProc;", result[0]);
        assertEquals("  // comment with 4 spaces", result[1]);
        assertEquals("  dcl-s myVar char(10);", result[2]);
        assertEquals("end-proc;", result[3]);
    }

    /**
     * A comment between the lines of a declaration goes in front of the
     * declaration and gets its indent.
     */
    @Test
    public void format_embedded_comment_inside_proc_is_indented_like_its_statement() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-proc myProc;",
            "dcl-s myVar",
            "// the type",
            "  char(10);",
            "end-proc;"
        ), 0).toLines();
        // @formatter:on

        assertArrayEquals(new String[] { "dcl-proc myProc;", "  // the type", "  dcl-s myVar char(10);", "end-proc;" }, result);
    }

    @Test
    public void format_line_comment_of_continued_line() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-s aField",
            "  char(10); // This is a char field"
        ),0).toLines();
        // @formatter:on

        assertEquals(1, result.length);
        assertEquals("dcl-s aField char(10); // This is a char field", result[0]);
    }

    /**
     * A comment behind the semicolon, that does not fit into the line, is
     * continued below it or goes in front of the declaration, if there is too
     * little room, so that a second format changes nothing.
     */
    @Test
    public void format_commentBehindDeclaration_thatDoesNotFit() throws RpgleFormatterException {

        formatter.setSourceLength(40);

        // @formatter:off
        String[] source = {
            "dcl-proc myProc; // it's the first procedure",
            "dcl-ds info qualified; // information about it",
            "field1 // embedded",
            "char(10) inz('abc'); // number one: *on",
            "field2 char(10); // fits",
            "end-ds; // it is the end of the structure",
            "return;",
            "end-proc; // it is the end of the procedure"
        };

        String[] expected = {
            "dcl-proc myProc; // it's the first",
            "                 // procedure",
            "  // information about it",
            "  dcl-ds info qualified;",
            "    // embedded",
            "    // number one: *on",
            "    field1 char(10) inz('abc');",
            "    field2 char(10); // fits",
            "  end-ds; // it is the end of the",
            "          // structure",
            "  return;",
            "end-proc; // it is the end of the",
            "          // procedure"
        };
        // @formatter:on

        String[] result = formatter.format(new TextLinesInput(source), 0).toLines();
        assertArrayEquals(expected, result);
        assertEquals(0, formatter.getErrorCount());
        assertArrayEquals(expected, formatter.format(new TextLinesInput(result), 0).toLines());
    }

    /**
     * Whatever the end column is, a second format changes nothing, and the code
     * is the same as without the comments.
     */
    @Test
    public void format_commentBehindDeclaration_allEndColumns() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "ctl-opt nomain option(*srcstmt: *nodebugio); // the options",
            "dcl-c TEXT 'a constant // with ''slashes'' in it'; // the constant",
            "dcl-enum colors qualified; // the colors",
            "red 1; // the first one",
            "end-enum; // the end of the colors",
            "dcl-pr proto extproc('MODULE_proto'); // the prototype",
            "name varchar(50) const options(*nopass: *omit); // the name",
            "end-pr; // the end of the prototype",
            "dcl-proc doIt export; // the procedure",
            "dcl-pi *n ind; // the interface",
            "end-pi; // the end of the interface",
            "/if defined(X)",
            "dcl-s x ind; // a field in a branch",
            "/endif",
            "",
            "return *on;",
            "end-proc; // the end of the procedure"
        };
        // @formatter:on

        for (int endColumn = 36; endColumn <= 100; endColumn++) {
            formatter.setSourceLength(endColumn);
            String[] result = formatter.format(new TextLinesInput(source), 0).toLines();
            assertEquals("End column " + endColumn, 0, formatter.getErrorCount());
            for (String line : result) {
                assertTrue(line, line.length() <= endColumn);
            }
            assertArrayEquals("End column " + endColumn, result, formatter.format(new TextLinesInput(result), 0).toLines());
        }
    }

    /** The comment uses the whole line up to the end column. */
    @Test
    public void format_commentBehindDeclaration_endColumn() throws RpgleFormatterException {

        formatter.setSourceLength(30);

        assertArrayEquals(new String[] { "dcl-s x ind; // 45678901234567" },
            formatter.format(new TextLinesInput("dcl-s x ind; // 45678901234567"), 0).toLines());
        assertArrayEquals(new String[] { "// 456789012345678901234567890", "dcl-s x ind;" },
            formatter.format(new TextLinesInput("dcl-s x ind; // 456789012345678901234567890"), 0).toLines());

        // Longer than a line: the statement stays unchanged
        String source = "dcl-s  x ind; // 4567890123456789012345678901";
        assertArrayEquals(new String[] { source }, formatter.format(new TextLinesInput(source), 0).toLines());
        assertEquals(1, formatter.getErrorCount());
    }

    @Test
    public void format_commentBehindDeclaration_withEmbeddedDirectives() throws RpgleFormatterException {

        formatter.setSourceLength(38);

        // @formatter:off
        String[] source = {
            "dcl-s x",
            "/if defined(LONG)",
            "char(20)",
            "/else",
            "char(10)",
            "/endif",
            "; // the length of the field, in bytes"
        };

        String[] expected = {
            "dcl-s x",
            "  /if defined(LONG)",
            "    char(20)",
            "  /else",
            "    char(10)",
            "  /endif",
            "  ; // the length of the field, in",
            "    // bytes"
        };
        // @formatter:on

        String[] result = formatter.format(new TextLinesInput(source), 0).toLines();
        assertArrayEquals(expected, result);
        assertArrayEquals(expected, formatter.format(new TextLinesInput(result), 0).toLines());
    }

    // --- format - special words with an attachment ---

    /**
     * The separator and the literal stay, only the special word is formatted.
     */
    @Test
    public void format_specialWordsWithSeparatorOrLiteral() throws RpgleFormatterException {

        formatter.getConfig().setKeywordCasingStyle(KeywordCasingStyle.UPPER_CAMEL);
        formatter.getConfig().setUseConstKeyword(true);

        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "ctl-opt datedit(*dmy.) datfmt(*iso-) timfmt(*hms&);",
            "dcl-s a date(*mdy/) inz(*allx'c1c2');",
            "dcl-s b char(9) inz(*all'*on: ''a'' (;');",
            "dcl-s c ucs2(9) inz(*allu'00+",
            "  41') ccsid(*utf16);",
            "dcl-c C *all'*on ';",
            "dcl-s d char(9) inz(*omit0);"
        ), 0).toLines();

        assertArrayEquals(new String[] {
            "Ctl-Opt DatEdit(*Dmy.) DatFmt(*Iso-) TimFmt(*Hms&);",
            "Dcl-S a Date(*Mdy/) Inz(*Allx'c1c2');",
            "Dcl-S b Char(9) Inz(*All'*on: ''a'' (;');",
            "Dcl-S c Ucs2(9) Inz(*Allu'0041') Ccsid(*Utf16);",
            "Dcl-C C Const(*All'*on ');",
            "Dcl-S d Char(9) Inz(*omit0);"
        }, result);
        // @formatter:on
        assertEquals(0, formatter.getErrorCount());
    }

    // --- format - declaration statements ---

    @Test
    public void format_dclS() throws RpgleFormatterException {
        String[] result = formatter.format(new TextLinesInput("dcl-s   myVar   char( 10 );"), 0).toLines();
        assertEquals(1, result.length);
        // Should normalize whitespace and trim bracket spaces
        assertTrue(result[0].contains("myVar"));
        assertTrue(result[0].contains("char(10)"));
    }

    @Test
    public void format_dclC() throws RpgleFormatterException {
        String[] result = formatter.format(new TextLinesInput("dcl-c MY_CONST const(100);"), 0).toLines();
        assertEquals(1, result.length);
        // Should remove const() wrapper (default behavior)
        assertTrue(result[0].contains("MY_CONST"));
        assertTrue(result[0].contains("100"));
        // const() should be removed
        assertTrue(!result[0].toLowerCase().contains("const("));
        assertEquals("dcl-c MY_CONST 100;", result[0]);
    }

    @Test
    public void format_dclC_withConstKeywordEnabled() throws RpgleFormatterException {

        // Enable use const keyword preference
        formatter.getConfig().setUseConstKeyword(true);

        // Test with const() already present - should keep it
        String[] result = formatter.format(new TextLinesInput("dcl-c MY_CONST const(100);"), 0).toLines();
        assertEquals(1, result.length);
        assertTrue(result[0].contains("MY_CONST"));
        assertTrue(result[0].toLowerCase().contains("const(100)"));

        // Test without const() - should add it
        result = formatter.format(new TextLinesInput("dcl-c MY_CONST 100;"), 0).toLines();
        assertEquals(1, result.length);
        assertTrue(result[0].contains("MY_CONST"));
        assertTrue(result[0].toLowerCase().contains("const(100)"));
    }

    @Test
    public void format_dclC_withConstKeywordDisabled() throws RpgleFormatterException {
        // Ensure use const keyword is disabled (default)
        formatter.getConfig().setUseConstKeyword(false);

        // Test with const() present - should remove it
        String[] result = formatter.format(new TextLinesInput("dcl-c MY_CONST const(100);"), 0).toLines();
        assertEquals(1, result.length);
        assertTrue(result[0].contains("MY_CONST"));
        assertTrue(result[0].contains("100"));
        assertTrue(!result[0].toLowerCase().contains("const("));

        // Test without const() - should stay without
        result = formatter.format(new TextLinesInput("dcl-c MY_CONST 'Hello';"), 0).toLines();
        assertEquals(1, result.length);
        assertTrue(result[0].contains("MY_CONST"));
        assertTrue(result[0].contains("'Hello'"));
        assertTrue(!result[0].toLowerCase().contains("const("));
    }

    @Test
    public void format_multiLineLiteral_with_spaces() throws RpgleFormatterException {

        // Literal with spaces. Do not exceed maximum name/literal length, break
        // after space

        formatter.getConfig().setMaxNameLength(90);

        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-c MESSAGE 'This is a very long literal, exceeding the maximum line +",
            "  length of 90 characters. Lines inside the literal must end with the +",
            "  plus character.';"
        ),0).toLines();
        // @formatter:on

        assertEquals(2, result.length);
        assertEquals("dcl-c MESSAGE 'This is a very long literal, exceeding the maximum line length of 90 +", result[0]);
        assertEquals("  characters. Lines inside the literal must end with the plus character.';", result[1]);
    }

    @Test
    public void format_multiLineLiteral_without_space() throws RpgleFormatterException {

        // Literal without spaces. Break at maximum name/literal length

        formatter.getConfig().setMaxNameLength(50);

        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-c MESSAGE 'This_is_a_very_long_literal,_exceeding_the_maximu+",
            "  m_line_length_of_90_characters._Lines_inside_the_literal_must_+",
            "  end_with_the_plus_character.';"
        ),0).toLines();
        // @formatter:on

        assertEquals(3, result.length);
        assertEquals("dcl-c MESSAGE 'This_is_a_very_long_literal,_exceeding_the_maximu+", result[0]);
        assertEquals("  m_line_length_of_90_characters._Lines_inside_the_l+", result[1]);
        assertEquals("  iteral_must_end_with_the_plus_character.';", result[2]);
    }

    @Test
    public void format_multiLineLiteral_starting_on_next_line() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-c LONG_CONSTANT_NAME_ENFORCING_THE_VALUE_TO_START_ON_THE_NEXT_LINE 'Literal+",
            "  StartingOnTheNextLine.';"
        ),0).toLines();
        // @formatter:on

        // Name (64 chars) > MAX_NAME_LENGTH (60), so name is split with
        // ellipsis
        assertEquals(2, result.length);
        assertEquals("dcl-c LONG_CONSTANT_NAME_ENFORCING_THE_VALUE_TO_START_ON_THE_NEXT_...", result[0]);
        assertEquals("  LINE 'LiteralStartingOnTheNextLine.';", result[1]);
    }

    // --- format - dcl-c line breaking ---

    @Test
    public void format_dclC_longName_ellipsis() throws RpgleFormatterException {

        formatter.setSourceLength(60);

        String longName = "ABCDEFGHIJ_ABCDEFGHIJ_ABCDEFGHIJ_ABCDEFGHIJ_ABCDEFGHIJ_ABCDEFGHIJ_ABCDEFGHIJ_ABCDEFGHIJ_ABCDEFGHIJ_ABCDEFGHIJ_ABCDEFGHIJ_ABCDEFGHIJ";
        String line = "dcl-c " + longName + " 100;";
        String[] result = formatter.format(new TextLinesInput(line), 0).toLines();
        assertEquals(3, result.length);

        assertTrue("First line should start with dcl-c", result[0].startsWith("dcl-c"));
        assertTrue("First line should end with ellipsis", result[0].endsWith("..."));

        assertTrue("Second line should be indented", result[1].startsWith("  "));
        assertTrue("Second line should end with ellipsis", result[1].endsWith("..."));

        assertTrue("Third line should be indented", result[2].startsWith("  "));
        assertTrue("Third line should contain the value", result[2].contains("100"));
        assertTrue("Third line should end with semicolon", result[2].endsWith(";"));

        assertEquals(line, buildStatement(result));
    }

    @Test
    public void format_dclC_longLiteral_plus() throws RpgleFormatterException {
        String literal = "'This is a very long literal value that definitely exceeds the maximum allowed line width of ninety chars'";
        String line = "dcl-c MESSAGE " + literal + ";";
        String[] result = formatter.format(new TextLinesInput(line), 0).toLines();

        assertTrue("Should produce multiple lines", result.length >= 2);
        assertTrue("First line should contain plus continuation", result[0].endsWith("+"));
        assertTrue("Last line should end with semicolon", result[result.length - 1].trim().endsWith("';"));

        assertEquals(line, buildStatement(result));
    }

    /**
     * A hexadecimal constant, that is continued over several lines, is joined
     * and split again behind whole bytes, instead of being reported as too long
     * for the line. The parts are limited by the maximum name length of 60.
     */
    @Test
    public void format_dclC_continuedHexLiteral() throws RpgleFormatterException {

        formatter.setSourceLength(100);

        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-c cLOW_ x'000102030405060708090A0B0C0D0E0F+",
            "              101112131415161718191A1B1C1D1E1F+",
            "              202122232425262728292A2B2C2D2E2F+",
            "              303132333435363738393A3B3C3D3E3F';"), 0).toLines();

        assertEquals(0, formatter.getErrorCount());
        assertArrayEquals(new String[] {
            "dcl-c cLOW_ x'000102030405060708090A0B0C0D0E0F101112131415161718191A1B1C+",
            "  1D1E1F202122232425262728292A2B2C2D2E2F303132333435363738393A+",
            "  3B3C3D3E3F';" },
            result);
        // @formatter:on
    }

    @Test
    public void format_dclC_longName_and_literal() throws RpgleFormatterException {

        formatter.setSourceLength(70);

        String longName = "A_VERY_LONG_CONSTANT_NAME_THAT_EXCEEDS_THE_MAXIMUM_NAME_LENGTH_LIMIT_IN_FACT_IST_MUST_BE_SPLITTED_MORE_THAN_ONCE_TO_GET_A_VALID_RESULT";
        String literal = "'This is a literal value that combined with the long name exceeds the line width. Even the literal must be splitted three time for producing a valid result.'";
        String line = "dcl-c " + longName + " " + literal + ";";
        String[] result = formatter.format(new TextLinesInput(line), 0).toLines();

        assertTrue("Should produce 5 lines", result.length == 5);

        assertTrue("First line should end with ellipsis", result[0].endsWith("..."));
        assertTrue("Second line should end with ellipsis", result[1].endsWith("..."));
        assertTrue("Second line should be indented", result[1].startsWith("  "));
        assertTrue("Third line should end with +", result[2].endsWith("+"));
        assertTrue("Third line should be indented", result[2].startsWith("  "));
        assertTrue("Fourth line should end with +", result[3].endsWith("+"));
        assertTrue("Fourth line should be indented", result[3].startsWith("  "));
        assertTrue("Fifth line should end with ;", result[4].endsWith(";"));
        assertTrue("Fifth line should be indented", result[4].startsWith("  "));

        assertEquals(line, buildStatement(result));
    }

    @Test
    public void format_dclC_numeric_no_break() throws RpgleFormatterException {

        formatter.setSourceLength(70);

        String longName = "A_VERY_LONG_NUMERIC_CONSTANT_NAME_THAT_EXCEEDS_MAX_LINE_WIDTH_WITH_VALUE_APPENDED";
        String value = "12345";
        String line = "dcl-c " + longName + " " + value + ";";
        String[] result = formatter.format(new TextLinesInput(line), 0).toLines();
        assertTrue("Should produce multiple lines", result.length == 2);

        assertTrue("First line should end with ellipsis", result[0].endsWith("..."));
        assertTrue("Second line should contain the value", result[1].contains(value + ";"));

        assertEquals(line, buildStatement(result));
    }

    @Test
    public void format_dclC_numeric_value_too_long() throws RpgleFormatterException {

        formatter.setSourceLength(60);

        String longName = "LONG_CONSTANT_NAME_FORCING_THE_VALUE_TO_BE_WRITTEN_TO_THE_NEXT_LINE";
        String value = "12345678901234567890";
        String line = "dcl-c " + longName + " " + value + ";";
        String[] result = formatter.format(new TextLinesInput(line), 0).toLines();
        assertTrue("Should produce multiple lines", result.length == 2);

        assertTrue("First line should end with ellipsis", result[0].endsWith("..."));
        assertTrue("Second line should contain the value", result[1].contains(value + ";"));

        assertEquals(line, buildStatement(result));
    }

    @Test
    public void format_dclC_minLiteralLength() throws RpgleFormatterException {

        // Set MIN_LITERAL_LENGTH high to force value to next line
        // With minLiteralLength=80, name "MY_CONST" (8 chars):
        // prefix = "dcl-c MY_CONST" (14), available = 90 - 15 - 1 = 74 < 80
        // So value is moved to the next line

        formatter.getConfig().setMinLiteralLength(80);

        // Literal of 76 chars to exceed line width (6+8+1+76+1 = 92 > 90)
        String literal = "'This literal value is long enough to force a line break when on the same line'";
        String[] result = formatter.format(new TextLinesInput("dcl-c MY_CONST " + literal + ";"), 0).toLines();

        assertEquals(3, result.length);
        assertTrue("First line starts with dcl-c", result[0].startsWith("dcl-c MY_CONST"));
        assertTrue("Constant starts on second line", result[1].startsWith("  '"));
        assertTrue("Constant continues on third line", result[1].endsWith("+"));
        assertTrue("Third line is indented", result[1].startsWith("  "));
        assertTrue("Constant ends on third line", result[2].endsWith("';"));

        // Verify round-trip
        String expected = "dcl-c MY_CONST 'This literal value is long enough to force a line break when on the same line';";
        assertEquals(expected, buildStatement(new String[] { result[0], result[1], result[2] }));
    }

    // --- format - DCL-PI/PR line breaking ---

    @Test
    public void format_dclPr_breakBeforeExtproc() throws RpgleFormatterException {
        // Total 93 chars > 90, should break before extproc (preferred)
        // @formatter:off
        
        formatter.getConfig().setBreakBeforeKeyword(true);

        String[] result = formatter.format(new TextLinesInput(
            "dcl-pr myProcedureWithReturnValue char(10) ExtProc('MODULE_NAME_myProcedureWithReturnValue');",
            "end-pr;"
        ),0).toLines();
        // @formatter:on
        assertEquals(3, result.length);
        assertEquals("dcl-pr myProcedureWithReturnValue char(10)", result[0]);
        assertEquals("  extproc('MODULE_NAME_myProcedureWithReturnValue');", result[1]);
        assertEquals("end-pr;", result[2]);

        // Verify round-trip
        String expected = "dcl-pr myProcedureWithReturnValue char(10) extproc('MODULE_NAME_myProcedureWithReturnValue');";
        assertEquals(expected, buildStatement(new String[] { result[0], result[1] }));
    }

    @Test
    public void format_dclPi_breakBeforeExtpgm() throws RpgleFormatterException {

        formatter.getConfig().setBreakBeforeKeyword(true);

        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-pi myProcedureForExternalProgram char(10) ExtPgm('MODULE_myProcedureForExternalProgram');",
            "end-pi;"
        ),0).toLines();
        // @formatter:on
        assertEquals(3, result.length);
        assertEquals("dcl-pi myProcedureForExternalProgram char(10)", result[0]);
        assertEquals("  extpgm('MODULE_myProcedureForExternalProgram');", result[1]);
        assertEquals("end-pi;", result[2]);
    }

    @Test
    public void format_dclPr_nameEllipsis() throws RpgleFormatterException {

        formatter.setSourceLength(60);

        // Name 70 chars exceeds maxNameLength(60) - keyword(6) - space(1) = 53
        String longName = "aVeryLongProcedureNameThatDefinitelyExceedsTheMaximumNameLengthLimitXX";
        String inputLine = "dcl-pr " + longName + " varchar(1000);";
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            inputLine,
            "end-pr;"
        ),0).toLines();
        // @formatter:on
        assertEquals(3, result.length);
        assertTrue("First line should starts with 'dcl-pr'", result[0].startsWith("dcl-pr"));
        assertTrue("First line should end with ellipsis", result[0].endsWith("..."));
        assertTrue("Second line should be indented", result[1].startsWith("  mumName"));
        assertTrue("Second line should end with semicolon", result[1].endsWith(";"));
        assertEquals("end-pr;", result[2]);

        // Verify round-trip
        assertEquals(inputLine, buildStatement(new String[] { result[0], result[1] }));
    }

    @Test
    public void format_dclPr_nameEllipsis_and_extproc() throws RpgleFormatterException {
        // Name 77 chars: beforeExt = 7+77+9 = 93 > 90, forces name ellipsis +
        // extproc on next line
        String longName = "aVeryLongProcedureNameThatDefinitelyExceedsTheMaximumNameLengthLimitForTestXX";
        String inputLine = "dcl-pr " + longName + " char(10) extproc('MODULE_NAME');";
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            inputLine,
            "end-pr;"
        ),0).toLines();
        // @formatter:on
        assertEquals(3, result.length);
        assertTrue("First line should end with ellipsis", result[0].endsWith("..."));
        assertTrue("Second line should be indented", result[1].startsWith("  "));
        assertTrue("Second line should contain return type", result[1].contains("char(10)"));
        assertTrue("Second line should contain extproc", result[1].trim().contains("extproc("));
        assertTrue("Second line should end with semicolon", result[2].trim().endsWith(";"));
        assertEquals("end-pr;", result[2]);

        // Verify round-trip
        assertEquals(inputLine, buildStatement(new String[] { result[0], result[1] }));
    }

    @Test
    public void format_dclPr_extprocLiteralPlus() throws RpgleFormatterException {

        formatter.getConfig().setBreakBeforeKeyword(true);

        // extproc literal too long - needs plus continuation
        String inputLine = "dcl-pr myProc extproc('THIS_IS_A_VERY_LONG_MODULE_NAME_THAT_EXCEEDS_THE_MAXIMUM_ALLOWED_LINE_WIDTH_FOR_FORMATTER');";
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            inputLine,
            "end-pr;"
        ),0).toLines();
        // @formatter:on
        assertEquals(4, result.length);
        assertEquals("dcl-pr myProc", result[0]);
        assertTrue("Second line should start with extproc", result[1].trim().startsWith("extproc("));
        assertTrue("Second line should end with +", result[1].endsWith("+"));
        assertTrue("Third line should end with closing", result[2].trim().endsWith("');"));
        assertEquals("end-pr;", result[3]);

        // Verify round-trip
        assertEquals(inputLine, buildStatement(new String[] { result[0], result[1], result[2] }));
    }

    @Test
    public void format_dclPr_extprocVariable() throws RpgleFormatterException {

        formatter.getConfig().setBreakBeforeKeyword(true);
        formatter.setSourceLength(60);

        // extproc with variable name (not literal) - break before extproc
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-pr sortProcedureWithAVeryLongName char(10) ExtProc(pSortProcedureWithAVeryLongNamePtr);",
            "end-pr;"
        ),0).toLines();
        // @formatter:on
        assertEquals(3, result.length);
        assertEquals("dcl-pr sortProcedureWithAVeryLongName char(10)", result[0]);
        assertEquals("  extproc(pSortProcedureWithAVeryLongNamePtr);", result[1]);
        assertEquals("end-pr;", result[2]);
    }

    // --- format - Long keywords breaking ---

    @Test
    public void format_ctlOpt_breakAtOpenBracket() throws RpgleFormatterException {

        formatter.getConfig().setBreakBeforeKeyword(true);

        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "CTL-OPT DATFMT(*ISO) TIMFMT(*ISO) DECEDIT('0,') OPTION(*SRCSTMT : *NODEBUGIO) COPYRIGHT('Donald Duck');"
        ),0).toLines();
        // @formatter:on
        assertTrue("First line must end before the literal",
            "ctl-opt datfmt(*iso) timfmt(*iso) decedit('0,') option(*srcstmt: *nodebugio)".equals(result[0]));
        assertTrue("Second line ends with the indented literal", "  copyright('Donald Duck');".equals(result[1]));
    }

    @Test
    public void format_ctlOpt_break_with_keyword_parameter() throws RpgleFormatterException {

        String[] result = new String[0];

        formatter.setSourceLength(50);

        // @formatter:off
        result = formatter.format(new TextLinesInput(
            "ctl-opt debug option(*SRCSTMT : *NODEBUGIO) main(main);"
        ),0).toLines();
        // @formatter:on

        assertTrue("First line must end with main( keyword", "ctl-opt debug option(*srcstmt: *nodebugio) main(".equals(result[0]));
        assertTrue("Second line ends closing the main keyword", "  main);".equals(result[1]));
    }

    @Test
    public void format_ctlOpt_do_not_break_keywords() throws RpgleFormatterException {

        formatter.getConfig().setBreakBeforeKeyword(true);

        String[] result = new String[0];

        formatter.setSourceLength(50);

        // @formatter:off
        result = formatter.format(new TextLinesInput(
            "CTL-OPT DATFMT(*ISO) TIMFMT(*ISO) DECEDIT('0,') OPTION(*SRCSTMT : *NODEBUGIO) COPYRIGHT('Donald Duck');"
        ),0).toLines();
        // @formatter:on

        assertTrue("First line must end before the literal", "ctl-opt datfmt(*iso) timfmt(*iso) decedit('0,')".equals(result[0]));
        assertTrue("Second line ends before the literal", "  option(*srcstmt: *nodebugio)".equals(result[1]));
        assertTrue("Third line ends with the indented literal", "  copyright('Donald Duck');".equals(result[2]));
    }

    @Test
    public void format_ctlOpt_do_not_break_keywords_short_literals() throws RpgleFormatterException {

        String[] result = new String[0];

        // try {

        formatter.getConfig().setMinLiteralLength(6);
        formatter.setSourceLength(50);

        // @formatter:off
            String inputLine = "CTL-OPT DATFMT(*ISO) TIMFMT(*ISO) DECEDIT('0,') OPTION(*SRCSTMT:*NODEBUGIO) COPYRIGHT('*** Donald Duck greets the world! ***');";
            result = formatter.format(new TextLinesInput(
                inputLine
            ),0).toLines();
            // @formatter:on
        // } finally {
        // formatter.setSourceLength(MAX_LINE_LENGTH);
        // getPreferences().setMinLiteralLength(Preferences.DEFAULT_MIN_LITERAL_LENGTH);
        // }

        for (String line : result) {
            System.out.println(line);
        }

        assertEquals(3, result.length);
        assertTrue("First line must end before the 'option' keyword", "ctl-opt datfmt(*iso) timfmt(*iso) decedit('0,')".equals(result[0]));
        assertTrue("Second line starts with the indented 'option' keyword", result[1].startsWith("  option("));
        assertTrue("Second line starts with the copyright keyword", result[1].endsWith("copyright("));
        assertTrue("Third line holds the literal", result[2].equals("  '*** Donald Duck greets the world! ***');"));
        // Verify round-trip of header
        assertEquals(inputLine.toLowerCase().replaceAll(":", ": "), buildStatement(new String[] { result[0], result[1], result[2] }).toLowerCase());
    }

    // --- format - DCL-DS line breaking ---

    @Test
    public void format_dclDs_nameEllipsis() throws RpgleFormatterException {
        // Name 75 chars: total = 7+75+10 = 92 > 90, name(75) > maxName(53)

        formatter.getConfig().setMaxNameLength(53);
        formatter.setSourceLength(70);

        String longName = "aVeryLongDataStructureNameThatDefinitelyExceedsTheMaximumNameLengthLimitAndThatTakesInTheFinalFormattedSourceCode123456789";
        String inputLine = "dcl-ds " + longName + " template;";
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            inputLine,
            "  field1 char(10);",
            "end-ds;"
        ),0).toLines();
        // @formatter:on
        assertEquals(5, result.length);
        assertTrue("First line should end with ellipsis", result[0].endsWith("..."));
        assertTrue("Second line should be indented", result[1].startsWith("  "));
        assertTrue("Third line should contain template", result[2].contains("template"));
        assertEquals("  field1 char(10);", result[3]);
        assertEquals("end-ds;", result[4]);

        // Verify round-trip of header
        assertEquals(inputLine, buildStatement(new String[] { result[0], result[1], result[2] }));
        assertEquals("field1 char(10);", buildStatement(new String[] { result[3] }));
        assertEquals("end-ds;", buildStatement(new String[] { result[4] }));
    }

    @Test
    public void format_dclDs_nameEllipsis_multipleKeywords() throws RpgleFormatterException {

        formatter.setSourceLength(60);

        String longName = "aVeryLongDataStructureNameThatDefinitelyExceedsTheMaximumNameLengthLimitAndThatTakesInTheFinalFormattedSourceCode";
        String inputLine = "dcl-ds " + longName + " qualified based(pDummy);";
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            inputLine,
            "  field1 char(10);",
            "end-ds;"
        ),0).toLines();
        // @formatter:on
        assertEquals(5, result.length);
        assertTrue("First line should end with ellipsis", result[0].endsWith("..."));
        assertTrue("Second line should be indented", result[1].startsWith("  "));
        assertTrue("Second line should end with ellipsis", result[1].endsWith("..."));
        assertTrue("Third line should be indented", result[2].startsWith("  "));
        assertTrue("Third line should contain qualified", result[2].contains("qualified"));
        assertTrue("Third line should contain based", result[2].contains("based(pDummy)"));
        assertTrue("Third line should end with semicolon", result[2].endsWith(";"));

        // Verify round-trip of header
        assertEquals(inputLine, buildStatement(new String[] { result[0], result[1], result[2] }));
        assertEquals("field1 char(10);", buildStatement(new String[] { result[3] }));
        assertEquals("end-ds;", buildStatement(new String[] { result[4] }));
    }

    @Test
    public void format_dclPr_extprocLiteralPlus_minLiteralLength() throws RpgleFormatterException {

        // Set minLiteralLength very high (80) so that the extproc literal
        // cannot
        // start on the same line as extproc(. With default prefix " extproc("
        // (10
        // chars), available = 90 - 10 - 1 = 79 < 80, forcing extproc( onto its
        // own line with the literal starting on the next line.

        formatter.getConfig().setMinLiteralLength(80);

        String inputLine = "dcl-pr myProc extproc('THIS_IS_A_VERY_LONG_MODULE_NAME_THAT_EXCEEDS_THE_MAXIMUM_ALLOWED_LINE_WIDTH_FOR_FORMATTER');";
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            inputLine,
            "end-pr;"
        ),0).toLines();
            
        for (String line : result) {
            System.out.println(line);
        }
        // @formatter:on

        assertEquals(4, result.length);
        assertTrue("First line starts with dcl-pr", result[0].startsWith("dcl-pr myProc extproc("));
        assertTrue("Constant starts on second line", result[1].startsWith("  '"));
        assertTrue("Constant continues on third line", result[1].endsWith("+"));
        assertTrue("Third line is indented", result[1].startsWith("  "));
        assertTrue("Constant ends on third line", result[2].endsWith("');"));

        // Verify round-trip
        String expected = "dcl-pr myProc extproc('THIS_IS_A_VERY_LONG_MODULE_NAME_THAT_EXCEEDS_THE_MAXIMUM_ALLOWED_LINE_WIDTH_FOR_FORMATTER');";
        assertEquals(expected, buildStatement(new String[] { result[0], result[1], result[2] }));
    }

    @Test
    public void format_breakLongLine_minLiteralLength() throws RpgleFormatterException {

        // Test that breakLongLine respects the configurable minLiteralLength.
        // With minLiteralLength=80, a literal that starts near the end of the
        // first line should be moved entirely to the next line.

        formatter.getConfig().setMinLiteralLength(80);

        // dcl-s with a literal value long enough to exceed line width
        // prefix "dcl-s myVar char(10) inz(" = 25 chars, literal starts at
        // offset 25
        // available = 90 - 25 = 65 < 80 (minLiteralLength), so literal
        // should
        // move to next line
        String literal = "'This is a long literal value that is long enough to exceed the maximum line width of ninety'";
        String inputLine = "dcl-s myVar char(100) inz(" + literal + ");";
        String[] result = formatter.format(new TextLinesInput(inputLine), 0).toLines();

        assertTrue("Should produce multiple lines", result.length >= 2);
        // The literal should NOT be split on the first line, but moved to
        // the next line because minLiteralLength is not met
        assertTrue("First line starts with dcl-pr", result[0].startsWith("dcl-s myVar char(100) inz("));
        assertTrue("Constant starts on second line", result[1].startsWith("  '"));
        assertTrue("Constant continues on third line", result[1].endsWith("+"));
        assertTrue("Third line is indented", result[1].startsWith("  "));
        assertTrue("Constant ends on third line", result[2].endsWith("');"));
    }

    // --- format - block statements ---

    @Test
    public void format_dclDs() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-ds myDs;",
            "  field1 char(10);",
            "end-ds;"
        ),0).toLines();
        // @formatter:on
        assertEquals(3, result.length);
        assertTrue(result[0].contains("myDs"));
        assertTrue(result[1].contains("field1"));
    }

    @Test
    public void format_dclDs_endDsInSameStatement() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "Dcl-Ds myFile ExtName( 'MYFILE' ) Qualified Inz End-Ds;",
            "Dcl-S i Int( 10 );"
        ),0).toLines();
        // @formatter:on
        assertEquals(2, result.length);
        assertEquals("dcl-ds myFile extname('MYFILE') qualified inz end-ds;", result[0]);
        assertEquals("dcl-s i int(10);", result[1]);
    }

    @Test
    public void format_dclDs_endDsInSameStatement_insideDclProc() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "Dcl-Proc myProc;",
            "Dcl-Ds myFile ExtName( 'MYFILE' ) Qualified Inz End-Ds;",
            "Dcl-S i Int( 10 );",
            "End-Proc;"
        ),0).toLines();
        // @formatter:on
        assertEquals(4, result.length);
        assertEquals("dcl-proc myProc;", result[0]);
        assertEquals("  dcl-ds myFile extname('MYFILE') qualified inz end-ds;", result[1]);
        assertEquals("  dcl-s i int(10);", result[2]);
        assertEquals("end-proc;", result[3]);
    }

    @Test
    public void format_dclPr_endPrInSameStatement() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "Dcl-Pr myProc Ind ExtProc( 'MYPROC' ) End-Pr;",
            "Dcl-Pr myPgm ExtPgm( 'MYPGM' ) End-Pr myPgm;",
            "Dcl-S i Int( 10 );"
        ),0).toLines();
        // @formatter:on
        assertEquals(3, result.length);
        assertEquals("dcl-pr myProc ind extproc('MYPROC') end-pr;", result[0]);
        assertEquals("dcl-pr myPgm extpgm('MYPGM') end-pr myPgm;", result[1]);
        assertEquals("dcl-s i int(10);", result[2]);
    }

    @Test
    public void format_dclPi_endPiInSameStatement_insideDclProc() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "Dcl-Proc myProc;",
            "Dcl-Pi *N Ind End-Pi;",
            "Dcl-S i Int( 10 );",
            "End-Proc;"
        ),0).toLines();
        // @formatter:on
        assertEquals(4, result.length);
        assertEquals("dcl-proc myProc;", result[0]);
        assertEquals("  dcl-pi *n ind end-pi;", result[1]);
        assertEquals("  dcl-s i int(10);", result[2]);
        assertEquals("end-proc;", result[3]);
    }

    @Test
    public void format_dclPr() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-pr myProc;",
            "  parm1 char(10);",
            "end-pr;"
        ),0).toLines();
        // @formatter:on
        assertEquals(3, result.length);
        assertTrue(result[0].contains("myProc"));
        assertTrue(result[1].contains("parm1"));
    }

    @Test
    public void format_dclPi() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-pi myProc;",
            "  parm1 int;",
            "end-pi;"
        ),0).toLines();
        // @formatter:on
        assertEquals(3, result.length);
        assertTrue(result[0].contains("myProc"));
        assertTrue(result[1].contains("parm1"));
    }

    @Test
    public void format_dclPi_replacesNameWithStarN_whenInsideDclProc() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-proc myProc;",
            "  dcl-pi myProc;",
            "    parm1 char(10);",
            "  end-pi;",
            "end-proc;"
        ),0).toLines();
        // @formatter:on
        assertEquals("dcl-proc myProc;", result[0]);
        assertEquals("  dcl-pi *n;", result[1]);
    }

    @Test
    public void format_dclPi_preservesName_whenNoDclProcParent() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-pi myProc;",
            "  parm1 int;",
            "end-pi;"
        ),0).toLines();
        // @formatter:on
        assertTrue(result[0].contains("myProc"));
    }

    @Test
    public void format_dclPi_preservesStarN_whenAlreadyUsed() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-proc myProc;",
            "  dcl-pi *n;",
            "  end-pi;",
            "end-proc;"
        ),0).toLines();
        // @formatter:on
        assertEquals("  dcl-pi *n;", result[1]);
    }

    @Test
    public void format_dclPi_preservesName_whenPreferenceDisabled() throws RpgleFormatterException {
        formatter.getConfig().setReplacePiName(false);
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-proc myProc;",
            "  dcl-pi myProc;",
            "  end-pi;",
            "end-proc;"
        ),0).toLines();
        // @formatter:on
        assertTrue(result[1].contains("myProc"));
    }

    @Test
    public void format_dclPi_restoresStarN_toProcName_whenPreferenceDisabled() throws RpgleFormatterException {
        formatter.getConfig().setReplacePiName(false);
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-proc myProc;",
            "  dcl-pi *n;",
            "  end-pi;",
            "end-proc;"
        ),0).toLines();
        // @formatter:on
        assertEquals("  dcl-pi myProc;", result[1]);
    }

    @Test
    public void format_subfieldIndentation() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-ds myDs;",
            "field1 char(10);",
            "end-ds;"
        ),0).toLines();
        // @formatter:on
        assertEquals(3, result.length);
        // Subfield should be indented
        assertTrue("Subfield should be indented", result[1].startsWith("  "));
    }

    // --- format - compiler directives ---

    @Test
    public void format_includeDirective() throws RpgleFormatterException {
        String[] result = formatter.format(new TextLinesInput("/include myfile"), 0).toLines();
        assertEquals(1, result.length);
        assertTrue(result[0].toLowerCase().startsWith("/include"));
    }

    @Test
    public void format_ifDirective() throws RpgleFormatterException {
        String[] result = formatter.format(new TextLinesInput("/If Defined(DEBUG)"), 0).toLines();
        assertEquals(1, result.length);
        assertTrue(result[0].toLowerCase().startsWith("/if"));
    }

    /**
     * Example of the ILE RPG Reference 7.3, page 460. The prototype with the
     * keyword OVERLOAD has no END-PR.
     */
    @Test
    public void format_dclPr_withOverload() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "DCL-PR format_date VARCHAR(100);",
            "dateParm DATE(*ISO) CONST;",
            "END-PR;",
            "DCL-PR format VARCHAR(100)",
            "OVERLOAD(format_time : format_date);",
            "DCL-S result VARCHAR(50);"
        ), 0).toLines();

        assertArrayEquals(new String[] {
            "dcl-pr format_date varchar(100);",
            "  dateParm date(*iso) const;",
            "end-pr;",
            "dcl-pr format varchar(100) overload(format_time: format_date);",
            "dcl-s result varchar(50);"
        }, result);
        // @formatter:on
    }

    @Test
    public void format_dclDs_withEmbeddedCompilerDirectives() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-ds msg_t qualified           based(pDummy);",
            "/if defined(*V5R3M0)",
            "  ID likeds(msgID_t);",
            "/else",
            "  ID char(7);",
            "/endif",
            "  data char(512);",
            "  type char(10);",
            "  file char(10);",
            "  lib char(10);",
            "end-ds;"
        ),0).toLines();
        // @formatter:on
        assertEquals(11, result.length);

        // dcl-ds header: whitespace normalized
        assertEquals("dcl-ds msg_t qualified based(pDummy);", result[0]);

        // Compiler directives should NOT be indented
        // (unindentCompilerDirectives = true by default)
        assertEquals("/if defined(*V5R3M0)", result[1]);
        assertEquals("/else", result[3]);
        assertEquals("/endif", result[5]);

        // Subfields should be indented and aligned
        assertEquals("  ID   likeds(msgID_t);", result[2]);
        assertEquals("  ID   char(7);", result[4]);
        assertEquals("  data char(512);", result[6]);

        // end-ds should not be indented
        assertEquals("end-ds;", result[10]);
    }

    // --- format - multi-line statements ---

    @Test
    public void format_ellipsisContinuation() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-pr myFirst...",
            "Proc",
            "  char(10);",
            "end-pr;"
        ),0).toLines();
        // @formatter:on
        // Should join the continued lines
        assertEquals(2, result.length);
        assertEquals("dcl-pr myFirstProc char(10);", result[0]);
    }

    // --- ignore evaluation statements ---

    @Test
    public void format_ignore_evaluation_lines() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "  if   (ID = cMSG_ID_NONE) and (data = '');",
            "    p_assert(cFalse:",
            "             'Message data must not be *BLANKS in case that -",
            "               message ID is specified as cMsg_ID_NONE.'           );",
            "  endif;"
        ),0).toLines();
        // @formatter:on
        // Should not join the lines, but indent them. The leading blanks of the
        // line after the hyphen belong to the literal and must not change.
        assertEquals(result[0], "if   (ID = cMSG_ID_NONE) and (data = '');");
        assertEquals(result[1], "  p_assert(cFalse:");
        assertEquals(result[2], "           'Message data must not be *BLANKS in case that -");
        assertEquals(result[3], "               message ID is specified as cMsg_ID_NONE.'           );");
        assertEquals(result[4], "endif;");
    }

    // --- format - whitespace normalization ---

    @Test
    public void format_normalizeSpaces() throws RpgleFormatterException {
        String[] result = formatter.format(new TextLinesInput("dcl-s    isWhat    Ind;"), 0).toLines();
        assertEquals(1, result.length);
        // Should not have multiple consecutive spaces
        assertEquals("dcl-s isWhat ind;", result[0]);
    }

    @Test
    public void format_trimBracketSpaces() throws RpgleFormatterException {
        String[] result = formatter.format(new TextLinesInput("dcl-s isWhat char( 10 );"), 0).toLines();
        assertEquals(1, result.length);
        assertTrue("Should trim spaces inside brackets", result[0].contains("char(10)"));
    }

    // --- format - complete source ---

    // @Test
    public void format_completeProgram() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "**free",
            "",
            "// Control options",
            "ctl-opt dftactgrp(*no);",
            "",
            "// Constants",
            "dcl-c MAX_SIZE const(100);",
            "",
            "// Variables",
            "dcl-s counter int;",
            "",
            "// Data structure",
            "dcl-ds myData;",
            "  field1 char(10);",
            "  field2 int;",
            "end-ds;"
        ),0).toLines();
        // @formatter:on

        assertNotNull(result);
        assertTrue("Should have multiple output lines", result.length >= 10);
        assertEquals("**FREE", result[0]);
    }

    // --- format - sub-field keyword alignment ---

    @Test
    public void format_subFields_not_aligned() throws RpgleFormatterException {

        formatter.getConfig().setAlignSubFields(false);

        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-ds myDs;",
            "  x char(1);",
            "  longFieldName char(50);",
            "  y int(10);",
            "end-ds;"
        ),0).toLines();

        // @formatter:on
        assertEquals(5, result.length);
        assertEquals("  x char(1);", result[1]);
        assertEquals("  longFieldName char(50);", result[2]);
        assertEquals("  y int(10);", result[3]);
    }

    @Test
    public void format_subFieldAlignment_basic() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-ds myDs;",
            "  x char(1);",
            "  longFieldName char(50);",
            "  y int(10);",
            "  *N graph(10);",
            "end-ds;"
        ),0).toLines();
        // @formatter:on
        assertEquals(6, result.length);
        // Longest name: "longFieldName" = 13 chars, alignColumn = 14
        assertEquals("  x             char(1);", result[1]);
        assertEquals("  longFieldName char(50);", result[2]);
        assertEquals("  y             int(10);", result[3]);
        assertEquals("  *n            graph(10);", result[4]);
    }

    @Test
    public void format_subFieldAlignment_withEllipsis() throws RpgleFormatterException {

        // Name > MAX_NAME_LENGTH (60) triggers ellipsis; does not affect
        // alignment
        formatter.setSourceLength(60);

        String longName = "aLongSubFieldNameThatDefinitelyExceedsTheMaximumNameLengthLimit";
        // String longName = "aLongSubFieldWithLineBreak";
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-ds myDs;",
            "  " + longName + " char(10);",
            "  shortName char(5) inz('1   5');",
            "end-ds;"
        ),0).toLines();
        // @formatter:on

        for (String line : result) {
            System.out.println(line);
        }

        assertTrue("First line of first sub-field line should end with ellipsis", result[1].endsWith("..."));
        assertEquals("  gthLimit  char(10);", result[2]);
        // The ellipsis-split field's keywords also align
        assertEquals("  shortName char(5) inz('1   5');", result[result.length - 2]);
    }

    @Test
    public void format_subFieldAlignment_dclPi() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-pi myProc;",
            "  pName char(50);",
            "  pID int(10);",
            "end-pi;"
        ),0).toLines();
        // @formatter:on
        assertEquals(4, result.length);
        // Longest name: "pName" = 5 chars, alignColumn = 6
        assertEquals("  pName char(50);", result[1]);
        assertEquals("  pID   int(10);", result[2]);
    }

    @Test
    public void format_subFieldAlignment_dclPr() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-pr myProc;",
            "  pName char(50);",
            "  pID int(10);",
            "end-pr;"
        ),0).toLines();
        // @formatter:on
        assertEquals(4, result.length);
        // Longest name: "pName" = 5 chars, alignColumn = 6
        assertEquals("  pName char(50);", result[1]);
        assertEquals("  pID   int(10);", result[2]);
    }

    @Test
    public void format_subFieldAlignment_compilerDirectivesIgnored() throws RpgleFormatterException {
        // Compiler directives within a block must NOT affect alignment
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-ds myDs;",
            "/if defined(USE_LONG)",
            "  longFieldName varchar(200);",
            "/else",
            "  longFieldName varchar(100);",
            "/endif",
            "  x int(10);",
            "end-ds;"
        ),0).toLines();
        // @formatter:on
        // Longest name: "longFieldName" = 13 chars, alignColumn = 14
        assertEquals("  longFieldName varchar(200);", result[2]);
        assertEquals("  longFieldName varchar(100);", result[4]);
        assertEquals("  x             int(10);", result[6]);
    }

    @Test
    public void format_subFieldAlignment_singleField() throws RpgleFormatterException {
        // Block with a single sub-field: minimal padding (name + 1 space)
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-ds myDs;",
            "  field1 char(10);",
            "end-ds;"
        ),0).toLines();
        // @formatter:on
        assertEquals(3, result.length);
        // "field1" = 6 chars, alignColumn = 7, so 1 space after name
        assertEquals("  field1 char(10);", result[1]);
    }

    @Test
    public void format_subField_keywordNameWithBareOverlayParam_noNPE() throws RpgleFormatterException {
        // Regression: NPE in parseTokenWithArgs when a bare identifier (no
        // parens, space, or semicolon) is used as a keyword argument, e.g.
        // 'char' inside overlay(char). The loop exited without setting 'name',
        // leaving it null and causing AbstractToken.<init> to throw NPE.
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-ds ebcdic qualified;",
            "char            char(1);",
            "integer         uns(3) overlay(char);",
            "end-ds;"
        ), 0).toLines();
        // @formatter:on
        assertEquals(0, formatter.getErrorCount());
        assertEquals(4, result.length);
        assertEquals("dcl-ds ebcdic qualified;", result[0]);
        assertTrue("char sub-field must be indented", result[1].startsWith("  char "));
        assertTrue("integer sub-field must be indented", result[2].startsWith("  integer "));
        assertEquals("end-ds;", result[3]);
    }

    // --- format - error collection ---

    @Test
    public void format_collectsErrorsAndKeepsOriginalLines() throws RpgleFormatterException {

        // Choose a source length so small that even the leading `dcl-s`
        // token (5 chars, plus the sub-indent on a fresh line) cannot fit
        // on any line, deterministically triggering a LineOverflowException
        // in formatOther.
        formatter.setSourceLength(3);

        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-s f extproc('m');"
        ),0).toLines();
        // @formatter:on

        assertTrue("Expected at least one collected error", formatter.getErrorCount() > 0);

        List<FormatError> errors = formatter.getErrors();
        assertEquals("getErrors() and getErrorCount() must agree", formatter.getErrorCount(), errors.size());

        FormatError error = errors.get(0);
        assertNotNull("Error message must not be null", error.getMessage());
        assertEquals("Start line must point at the failing statement", 1, error.getStartLineNumber());
        assertNull("LineOverflowException must not be exposed as an unexpected cause", error.getCause());

        // The original (unformatted) source line must still be present in the
        // formatted output — failing to format must never silently drop code.
        boolean foundOriginal = false;
        for (String line : result) {
            if (line.contains("extproc('m')")) {
                foundOriginal = true;
                break;
            }
        }
        assertTrue("Original source must be preserved on error", foundOriginal);
    }

    @Test
    public void format_errorMessageContainsLineNumberOfStatement() throws RpgleFormatterException {

        // The view iRPGFormatter Problems shows the message as it is, so it
        // must contain the 1-based line number of the failing statement.
        formatter.setSourceLength(3);

        // @formatter:off
        formatter.format(new TextLinesInput(
            "**free",
            "",
            "dcl-s f extproc('m');"
        ),0);
        // @formatter:on

        assertEquals(1, formatter.getErrorCount());

        FormatError error = formatter.getErrors().get(0);
        assertEquals(3, error.getStartLineNumber());
        assertTrue("Message must contain the line number: " + error.getMessage(), error.getMessage().contains("#3:"));
    }

    @Test
    public void format_errorMessageWithoutLineNumberGetsLineNumberOfStatement() throws RpgleFormatterException {

        // Without a source length the formatter throws a plain
        // RpgleFormatterException, whose message has no line number.
        RpgleFormatter formatterWithoutSourceLength = new RpgleFormatter(createFormatterConfig());

        // @formatter:off
        formatterWithoutSourceLength.format(new TextLinesInput(
            "**free",
            "dcl-s f int(10);"
        ),0);
        // @formatter:on

        assertEquals(1, formatterWithoutSourceLength.getErrorCount());

        FormatError error = formatterWithoutSourceLength.getErrors().get(0);
        assertEquals(2, error.getStartLineNumber());
        assertTrue("Message must contain the line number: " + error.getMessage(), error.getMessage().contains("#2:"));
        assertTrue("Message must contain the cause: " + error.getMessage(), error.getMessage().contains("End column not set."));
    }

    @Test
    public void getErrorMessages_returnsMessageOfEachError() throws RpgleFormatterException {

        formatter.setSourceLength(3);

        // @formatter:off
        formatter.format(new TextLinesInput(
            "**free",
            "dcl-s f extproc('m');",
            "dcl-s g extproc('n');"
        ),0);
        // @formatter:on

        String[] messages = formatter.getErrorMessages();

        assertEquals(2, messages.length);
        assertTrue(messages[0], messages[0].contains("#2:"));
        assertTrue(messages[1], messages[1].contains("#3:"));
    }

    @Test
    public void getErrorMessages_isEmptyWithoutErrors() throws RpgleFormatterException {

        formatter.format(new TextLinesInput("**free", "dcl-s f int(10);"), 0);

        assertEquals(0, formatter.getErrorMessages().length);
    }

    /**
     * A statement, that cannot be formatted, stays unchanged; its embedded
     * comment must not be added a second time, not even by further runs.
     */
    @Test
    public void format_errorKeepsEmbeddedCommentOnce() throws RpgleFormatterException {

        // Source length 3: the statement cannot be formatted.
        formatter.setSourceLength(3);
        String[] source = { "**free", "dcl-s f", "  // embedded comment", "  extproc('m') ; // end comment" };

        String[] result = formatter.format(new TextLinesInput(source), 0).toLines();
        assertEquals(1, formatter.getErrorCount());
        assertArrayEquals("Statement must stay unchanged", source, result);

        // A second run must not change the source either.
        assertArrayEquals(source, formatter.format(new TextLinesInput(result), 0).toLines());
    }

    /**
     * Blanks behind the continuation character of a literal must not change its
     * value: the compiler ignores them.
     */
    @Test
    public void format_literalContinuationWithTrailingBlanks() throws RpgleFormatterException {

        String[] expected = formatter.format(new TextLinesInput("**free", "dcl-c TEXT 'abc+", "  def';"), 0).toLines();
        String[] result = formatter.format(new TextLinesInput("**free", "dcl-c TEXT 'abc+   ", "  def';"), 0).toLines();

        assertArrayEquals(expected, result);
    }

    /**
     * A comment at the end of a line, that does not end the statement, goes in
     * front of the statement, like a whole comment line; it must not swallow
     * the code of the next line.
     */
    @Test
    public void format_commentAtEndOfContinuedLine() throws RpgleFormatterException {

        String[] result = formatter.format(new TextLinesInput("**free", "dcl-s x   // the name", "  char(10);"), 0).toLines();

        assertArrayEquals(new String[] { "**free", "// the name", "dcl-s x char(10);" }, result);
    }

    @Test
    public void format_subFieldAlignment_mixedDclSubfPrefix() throws RpgleFormatterException {
        // Sub-fields may optionally start with `dcl-subf`. The prefix
        // contributes to the alignment column so that data types of all
        // sub-fields (with or without prefix) start in the same column.
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-Ds *n;",
            "  dcl-Subf select char(10);",
            "  name char(10);",
            "  dcl-Subf address char(25);",
            "end-Ds;"
        ),0).toLines();
        // @formatter:on
        assertEquals(5, result.length);
        // Longest prefix+name: "dcl-subf address" = 16 chars, alignColumn = 16
        assertEquals("dcl-ds *n;", result[0]);
        assertEquals("  dcl-subf select  char(10);", result[1]);
        assertEquals("  name             char(10);", result[2]);
        assertEquals("  dcl-subf address char(25);", result[3]);
        assertEquals("end-ds;", result[4]);
    }

    // --- format - formatter directives (@formatter:off / @formatter:on) ---

    @Test
    public void format_formatterDirective_basicOffOn() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-s   myVar1   char( 10 );",
            "// @formatter:off",
            "dcl-s   myVar2   char( 10 );",
            "// @formatter:on",
            "dcl-s   myVar3   char( 10 );"
        ),0).toLines();
        // @formatter:on
        assertEquals(5, result.length);
        assertEquals("dcl-s myVar1 char(10);", result[0]);
        assertEquals("// @formatter:off", result[1]);
        assertEquals("dcl-s   myVar2   char( 10 );", result[2]);
        assertEquals("// @formatter:on", result[3]);
        assertEquals("dcl-s myVar3 char(10);", result[4]);
    }

    @Test
    public void format_formatterDirective_offUntilEnd() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-s   myVar1   char( 10 );",
            "// @formatter:off",
            "dcl-s   myVar2   char( 10 );",
            "dcl-s   myVar3   char( 10 );"
        ),0).toLines();
        // @formatter:on
        assertEquals(4, result.length);
        assertEquals("dcl-s myVar1 char(10);", result[0]);
        assertEquals("// @formatter:off", result[1]);
        assertEquals("dcl-s   myVar2   char( 10 );", result[2]);
        assertEquals("dcl-s   myVar3   char( 10 );", result[3]);
    }

    @Test
    public void format_formatterDirective_multipleBlocks() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-s   myVar1   char( 10 );",
            "// @formatter:off",
            "dcl-s   myVar2   char( 10 );",
            "// @formatter:on",
            "dcl-s   myVar3   char( 10 );",
            "// @formatter:off",
            "dcl-s   myVar4   char( 10 );",
            "// @formatter:on",
            "dcl-s   myVar5   char( 10 );"
        ),0).toLines();
        // @formatter:on
        assertEquals(9, result.length);
        assertEquals("dcl-s myVar1 char(10);", result[0]);
        assertEquals("dcl-s   myVar2   char( 10 );", result[2]);
        assertEquals("dcl-s myVar3 char(10);", result[4]);
        assertEquals("dcl-s   myVar4   char( 10 );", result[6]);
        assertEquals("dcl-s myVar5 char(10);", result[8]);
    }

    @Test
    public void format_formatterDirective_caseInsensitive() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "// @FORMATTER:OFF",
            "dcl-s   myVar1   char( 10 );",
            "// @Formatter:On",
            "dcl-s   myVar2   char( 10 );"
        ),0).toLines();
        // @formatter:on
        assertEquals(4, result.length);
        assertEquals("// @FORMATTER:OFF", result[0]);
        assertEquals("dcl-s   myVar1   char( 10 );", result[1]);
        assertEquals("// @Formatter:On", result[2]);
        assertEquals("dcl-s myVar2 char(10);", result[3]);
    }

    @Test
    public void format_formatterDirective_flexibleWhitespace() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "//   @formatter:off",
            "dcl-s   myVar1   char( 10 );",
            "//     @formatter:on",
            "dcl-s   myVar2   char( 10 );"
        ),0).toLines();
        // @formatter:on
        assertEquals(4, result.length);
        assertEquals("//   @formatter:off", result[0]);
        assertEquals("dcl-s   myVar1   char( 10 );", result[1]);
        assertEquals("//     @formatter:on", result[2]);
        assertEquals("dcl-s myVar2 char(10);", result[3]);
    }

    @Test
    public void format_formatterDirective_blankLinesAndComments() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "// @formatter:off",
            "",
            "// a regular comment",
            "dcl-s   myVar1   char( 10 );",
            "// @formatter:on"
        ),0).toLines();
        // @formatter:on
        assertEquals(5, result.length);
        assertEquals("// @formatter:off", result[0]);
        assertEquals("", result[1]);
        assertEquals("// a regular comment", result[2]);
        assertEquals("dcl-s   myVar1   char( 10 );", result[3]);
        assertEquals("// @formatter:on", result[4]);
    }

    @Test
    public void format_formatterDirective_blockStatements() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "// @formatter:off",
            "dcl-ds   myDs ;",
            "  field1   char( 10 ) ;",
            "end-ds ;",
            "// @formatter:on"
        ),0).toLines();
        // @formatter:on
        assertEquals(5, result.length);
        assertEquals("// @formatter:off", result[0]);
        assertEquals("dcl-ds   myDs ;", result[1]);
        assertEquals("  field1   char( 10 ) ;", result[2]);
        assertEquals("end-ds ;", result[3]);
        assertEquals("// @formatter:on", result[4]);
    }

    @Test
    public void format_formatterDirective_redundantDirectives() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "// @formatter:off",
            "// @formatter:off",
            "dcl-s   myVar1   char( 10 );",
            "// @formatter:on",
            "// @formatter:on",
            "dcl-s   myVar2   char( 10 );"
        ),0).toLines();
        // @formatter:on
        assertEquals(6, result.length);
        assertEquals("dcl-s   myVar1   char( 10 );", result[2]);
        assertEquals("dcl-s myVar2 char(10);", result[5]);
    }

    @Test
    public void format_formatterDirective_noFalseTrigger() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "// @formatter:off but with extra text",
            "dcl-s   myVar1   char( 10 );",
            "// @formatter:on  trailing",
            "dcl-s   myVar2   char( 10 );"
        ),0).toLines();
        // @formatter:on
        assertEquals(4, result.length);
        // Both lines should be formatted because the directives have extra text
        assertEquals("dcl-s myVar1 char(10);", result[1]);
        assertEquals("dcl-s myVar2 char(10);", result[3]);
    }

    @Test
    public void format_formatterDirective_continuationLines() throws RpgleFormatterException {
        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "// @formatter:off",
            "dcl-pr myFirst...",
            "Proc",
            "  char(10);",
            "end-pr;",
            "// @formatter:on"
        ),0).toLines();
        // @formatter:on
        assertEquals(6, result.length);
        assertEquals("// @formatter:off", result[0]);
        assertEquals("dcl-pr myFirst...", result[1]);
        assertEquals("Proc", result[2]);
        assertEquals("  char(10);", result[3]);
        assertEquals("end-pr;", result[4]);
        assertEquals("// @formatter:on", result[5]);
    }

    // --- format - word lists with invalid values ---

    /**
     * A value of the word list, that is not the keyword in another casing, e.g.
     * a typing error or an empty value, must not change the keyword.
     */
    @Test
    public void format_keywordWithInvalidValueInWordList_isKept() throws RpgleFormatterException {

        for (String invalidValue : new String[] { "Imz", "" }) {
            FormatterConfig config = createFormatterConfig();
            Map<String, String> keywords = new HashMap<>(config.getKeywords());
            keywords.put("INZ", invalidValue);
            config.setKeywords(keywords);
            RpgleFormatter formatter = new RpgleFormatter(config);
            formatter.setSourceLength(MAX_LINE_LENGTH);

            String[] result = formatter.format(new TextLinesInput("dcl-s   x   char(10)   inz('a');"), 0).toLines();

            assertArrayEquals(invalidValue, new String[] { "dcl-s x char(10) inz('a');" }, result);
        }
    }

    // --- format - end-proc name removal ---

    @Test
    public void format_endProc_removesName_whenPreferenceEnabled() throws RpgleFormatterException {
        // Default: removeEndProcName = true
        String[] result = formatter.format(new TextLinesInput("dcl-proc myProc;", "  dcl-pi *n;", "  end-pi;", "end-proc myProc;"), 0).toLines();
        assertEquals("end-proc;", result[3]);
    }

    @Test
    public void format_endProc_preservesName_whenPreferenceDisabled() throws RpgleFormatterException {
        formatter.getConfig().setRemoveEndProcName(false);
        String[] result = formatter.format(new TextLinesInput("dcl-proc myProc;", "  dcl-pi *n;", "  end-pi;", "end-proc myProc;"), 0).toLines();
        assertTrue(result[3].contains("myProc"));
    }

    @Test
    public void format_endProc_addsName_whenMissing_andPreferenceDisabled() throws RpgleFormatterException {
        formatter.getConfig().setRemoveEndProcName(false);
        String[] result = formatter.format(new TextLinesInput("dcl-proc myProc;", "  dcl-pi *n;", "  end-pi;", "end-proc;"), 0).toLines();
        assertTrue("end-proc must carry the procedure name when restoration is enabled", result[3].contains("myProc"));
    }

    @Test
    public void format_endProc_overwritesDivergentName_whenPreferenceDisabled() throws RpgleFormatterException {
        formatter.getConfig().setRemoveEndProcName(false);
        String[] result = formatter.format(new TextLinesInput("dcl-proc myProc;", "  dcl-pi *n;", "  end-pi;", "end-proc otherName;"), 0).toLines();
        assertTrue("divergent name must be overwritten with the actual proc name", result[3].contains("myProc"));
        assertTrue("divergent name must be gone", !result[3].contains("otherName"));
    }

    @Test
    public void format_compilerDirective_unindented_whenPreferenceEnabled() throws RpgleFormatterException {
        // Default: unindentCompilerDirectives = true
        String[] result = formatter
            .format(new TextLinesInput("dcl-proc myProc;", "  dcl-pi *n;", "  end-pi;", "  /copy qcpysrc,types", "end-proc;"), 0).toLines();
        assertEquals("/copy qcpysrc,types", result[3].trim());
        assertEquals(0, result[3].indexOf("/"));
    }

    @Test
    public void format_copyDirective_textBehindMemberUnchanged() throws RpgleFormatterException {
        String[] result = formatter
            .format(new TextLinesInput("**free", "      /COPY QCOPYLE,QMHSNDPM                       Send Program Message (QMHSNDPM) API"), 0)
            .toLines();
        assertEquals(2, result.length);
        assertTrue(result[1], result[1].endsWith("QCOPYLE,QMHSNDPM Send Program Message (QMHSNDPM) API"));

        // a second run does not change it again
        String[] again = formatter.format(new TextLinesInput(result), 0).toLines();
        assertArrayEquals(result, again);
    }

    @Test
    public void format_compilerDirective_indented_whenPreferenceDisabled() throws RpgleFormatterException {
        formatter.getConfig().setUnindentCompilerDirectives(false);
        String[] result = formatter
            .format(new TextLinesInput("dcl-proc myProc;", "  dcl-pi *n;", "  end-pi;", "  /copy qcpysrc,types", "end-proc;"), 0).toLines();
        assertTrue(result[3].startsWith("  "));
        assertTrue(result[3].trim().startsWith("/copy"));
    }

    @Test
    public void format_nestedDataStructure() throws RpgleFormatterException {

        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "DCL-DS info QUALIFIED;",
            "  num INT( 10 );",
            "  DCL-DS name;",
            "    first VARCHAR( 10 );",
            "  END-DS name;",
            "  zip CHAR( 5 );",
            "END-DS;"
        ),0).toLines();
        // @formatter:on

        assertEquals(7, result.length);
        assertEquals("dcl-ds info qualified;", result[0]);
        assertEquals("  num int(10);", result[1]);
        assertEquals("  dcl-ds name;", result[2]);
        assertEquals("    first varchar(10);", result[3]);
        assertEquals("  end-ds name;", result[4]);
        assertEquals("  zip char(5);", result[5]);
        assertEquals("end-ds;", result[6]);
    }

    /**
     * A source with a declaration block, that is not closed, is not formatted.
     * The error names the lines of the source, counted from 1.
     */
    @Test
    public void format_unclosedDataStructureIsReportedWithLineNumbers() throws RpgleFormatterException {
        // @formatter:off
        TextLinesInput input = new TextLinesInput(
            "**free",
            "dcl-proc myProc;",
            "  dcl-ds myDs extname('MYFILE') qualified inz;",
            "  return;",
            "end-proc;"
        );
        // @formatter:on

        try {
            formatter.format(input, 0);
            fail("BlockStructureException expected");
        } catch (BlockStructureException e) {
            assertArrayEquals(new String[] { "Error on line #3: DCL-DS myDs is not closed before END-PROC of line #5." }, e.getErrorMessages());
            assertEquals(3, e.getFirstLineNumber());
        }
    }

    // --- format - tabs ---

    /**
     * The compiler accepts a tab between the words of a statement, in front of
     * a sub-field or parameter and at the end of a line (compiled on IBM i 7.5,
     * 2026-12-24). The formatted declarations contain no tabs.
     */
    @Test
    public void format_tabsInDeclarations_areFormattedLikeBlanks() throws RpgleFormatterException {

        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "**free",
            "ctl-opt\tnomain;",
            "dcl-c\tMAX\tconst(\t10\t);",
            "dcl-ds\ta\tqualified\ttemplate;\t",
            "\tf\tchar(1);",
            "\tlongName \t packed(\t5\t:\t2\t)\tinz;",
            "end-ds\ta;",
            "dcl-ds d\tlikeds(a);",
            "dcl-pr\to\tchar(1)\toverload(q);",
            "dcl-pr\tr\tind;",
            "\tv\tchar(1)\tconst;",
            "end-pr\t;",
            "dcl-proc\tp\texport;",
            "dcl-pi *n ind\tend-pi;",
            "dcl-ds\te\tlikeds(a);",
            "dcl-s\tx",
            "\t\tchar(1)\t",
            "\t\tinz;",
            "return *on;",
            "end-proc\t;"
        ), 0).toLines();

        String[] expected = {
            "**free",
            "ctl-opt nomain;",
            "dcl-c MAX 10;",
            "dcl-ds a qualified template;",
            "  f        char(1);",
            "  longName packed(5: 2) inz;",
            "end-ds a;",
            "dcl-ds d likeds(a);",
            "dcl-pr o char(1) overload(q);",
            "dcl-pr r ind;",
            "  v char(1) const;",
            "end-pr;",
            "dcl-proc p export;",
            "  dcl-pi *n ind end-pi;",
            "  dcl-ds e likeds(a);",
            "  dcl-s x char(1) inz;",
            "  return *on;",
            "end-proc;"
        };
        // @formatter:on

        assertArrayEquals(new String[0], formatter.getErrorMessages());
        assertArrayEquals(expected, result);
        assertFalse(formatter.format(new TextLinesInput(result), 0).isChanged());
    }

    /**
     * A name and a keyword, that end at a compiler directive between the lines
     * of the statement.
     */
    @Test
    public void format_tabsInDeclarationWithDirectives_areFormattedLikeBlanks() throws RpgleFormatterException {

        // @formatter:off
        String[] withTabs = {
            "dcl-pr\tr\tind\t",
            "/if\tdefined(\tX\t)",
            "\textproc(\t'r\t1'\t)\t",
            "/else",
            "\textproc(\t'r\t2'\t)\t",
            "/endif",
            "\t;",
            "end-pr;"
        };
        // @formatter:on

        String[] withBlanks = new String[withTabs.length];
        for (int i = 0; i < withTabs.length; i++) {
            withBlanks[i] = withTabs[i].replace('\t', ' ').replace("r 1", "r\t1").replace("r 2", "r\t2");
        }

        String[] expected = formatter.format(new TextLinesInput(withBlanks), 0).toLines();

        assertArrayEquals(expected, formatter.format(new TextLinesInput(withTabs), 0).toLines());
        assertEquals(0, formatter.getErrorCount());
    }

    @Test
    public void format_tabsInLiteralsOfDeclarations_areKept() throws RpgleFormatterException {

        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-c\tA\tconst('\t');",
            "dcl-c\tB\tconst('it''s\t//\t(b');",
            "dcl-c\tC\tconst('a\t+",
            "  b\tc');",
            "dcl-c\tD\tconst('a\t-",
            "\tb\tc');"
        ), 0).toLines();
        // @formatter:on

        assertArrayEquals(new String[] { "dcl-c A '\t';", "dcl-c B 'it''s\t//\t(b';", "dcl-c C 'a\tb\tc';", "dcl-c D 'a\t\tb\tc';" }, result);
    }

    @Test
    public void format_tabsInLiteral_areKept_whenLiteralIsBroken() throws RpgleFormatterException {

        StringBuilder text = new StringBuilder();
        for (int i = 0; i < 30; i++) {
            text.append("word").append(i).append('\t').append("and more ");
        }
        String literal = "'" + text + "'";

        String[] result = formatter.format(new TextLinesInput("dcl-s\ttext\tvarchar(999)\tinz(" + literal + ");"), 0).toLines();

        assertTrue(result.length > 1);
        assertEquals("dcl-s text varchar(999) inz(" + literal + ");", buildStatement(result));
        assertArrayEquals(result, formatter.format(new TextLinesInput(result), 0).toLines());
    }

    /**
     * The compiler skips a tab at the start of a line, that continues a
     * literal, so that the literal would lose it.
     */
    @Test
    public void format_literalIsNeverBrokenInFrontOfTab() throws RpgleFormatterException {

        formatter.setSourceLength(40);
        for (String literal : new String[] { "'aaaa bbbb cccc dddd eeee \tffff gggg hhhh'",
            "'aaaabbbbccccddddeeeeffffgggg\t\t\t\t\t\thhhhiiiijjjj'" }) {
            String[] result = formatter.format(new TextLinesInput("dcl-c T " + literal + ";"), 0).toLines();
            assertEquals(2, result.length);
            assertEquals("dcl-c T " + literal + ";", buildStatement(result));
        }
    }

    /**
     * The compiler takes a line for a comment or a conditional directive, that
     * starts like one, even if it continues a literal, so that the literal
     * would lose it.
     */
    @Test
    public void format_literalIsNeverBrokenInFrontOfCommentOrDirective() throws RpgleFormatterException {

        formatter.setSourceLength(40);
        for (String text : new String[] { "//www.example.com", "/if defined(x)", "/elseif x", "/else ", "/endif " }) {
            for (int length = 2; length <= 121; length++) {
                // With and without a blank, at which the literal can be broken
                String start = String.join("", Collections.nCopies(length / 2, "a")) + (length % 2 == 0 ? "" : " ");
                String literal = "'" + start + text + "bbbbbbbbbbbbbbbbbbbb'";
                String[] result = formatter.format(new TextLinesInput("dcl-c T " + literal + ";"), 0).toLines();
                for (int i = 1; i < result.length; i++) {
                    assertFalse(result[i], result[i].trim().startsWith(text));
                }
                // The semicolon can have a line of its own
                assertEquals("dcl-c T " + literal + ";", buildStatement(result).replace("' ;", "';"));
            }
        }
    }

    /**
     * The compiler skips the comment lines and the blank lines between the
     * parts of a continued literal, whatever the comment contains.
     */
    @Test
    public void format_commentAndBlankLinesInContinuedLiteral_areNotPartOfLiteral() throws RpgleFormatterException {

        for (String comment : new String[] { "// comment", "// it's", "// it's; a comment", "// comment +", "// comment -", "//" }) {
            for (String continuation : new String[] { "+", "-" }) {
                String[] result = formatter.format(new TextLinesInput("dcl-c T 'ab" + continuation, "  " + comment, "cd';", "dcl-s x int(10);"), 0)
                    .toLines();
                assertArrayEquals(comment + continuation, new String[] { comment, "dcl-c T 'abcd';", "dcl-s x int(10);" }, result);
            }
        }

        for (String blankLine : new String[] { "", "    ", "\t" }) {
            for (String continuation : new String[] { "+", "-" }) {
                String[] result = formatter.format(new TextLinesInput("dcl-c T 'ab" + continuation, blankLine, "cd';"), 0).toLines();
                assertArrayEquals(new String[] { "dcl-c T 'abcd';" }, result);
            }
        }
    }

    @Test
    public void format_commentInContinuedLiteralOfCalculation_isKept() throws RpgleFormatterException {

        String[] source = { "dcl-proc p;", "  y = 'ab+", "    // it's; a comment", "    cd';", "  z = 1;", "end-proc;" };

        assertArrayEquals(source, formatter.format(new TextLinesInput(source), 0).toLines());
        assertEquals(0, formatter.getErrorCount());
    }

    @Test
    public void format_tabsInCommentsOfDeclarations_areKept() throws RpgleFormatterException {

        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-s\tx\tchar(1);\t//\tit's\tx",
            "dcl-s\ty\t//\tit's\ty",
            "\tchar(1);"
        ), 0).toLines();
        // @formatter:on

        assertArrayEquals(new String[] { "dcl-s x char(1); //\tit's\tx", "//\tit's\ty", "dcl-s y char(1);" }, result);
    }

    /**
     * Like blanks, the tabs between the words of a calculation and of embedded
     * SQL are kept. They do not hide the blocks.
     */
    @Test
    public void format_tabsInCalculations_areKept() throws RpgleFormatterException {

        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-proc\tp;",
            "\tif\tx\t= 'a\tb';\t//\tcomment",
            "\tx\t=\t'b';",
            "\texec\tsql\tset\t:x\t=\t'\t';",
            "\telse\t;",
            "\treturn\tx\t= d.f;",
            "\tendif\t;",
            "end-proc;"
        ), 0).toLines();

        String[] expected = {
            "dcl-proc p;",
            "  if\tx\t= 'a\tb';\t//\tcomment",
            "    x\t=\t'b';",
            "    exec\tsql\tset\t:x\t=\t'\t';",
            "  else\t;",
            "    return\tx\t= d.f;",
            "  endif\t;",
            "end-proc;"
        };
        // @formatter:on

        assertArrayEquals(expected, result);
        assertEquals(0, formatter.getErrorCount());
    }

    // --- names and literals, that were changed ---

    @Test
    public void format_figurativeConstant_keepsItsLiteral() throws RpgleFormatterException {

        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "dcl-s a char(10) inz(*all'ab cd');",
            "dcl-s b char(10) inz( *all'a:b' );",
            "dcl-s c char(10) inz(*all'a;b');",
            "dcl-s d char(10) inz(*all'a(b');",
            "dcl-c E *all'-  ';"
        ), 0).toLines();

        String[] expected = {
            "dcl-s a char(10) inz(*all'ab cd');",
            "dcl-s b char(10) inz(*all'a:b');",
            "dcl-s c char(10) inz(*all'a;b');",
            "dcl-s d char(10) inz(*all'a(b');",
            "dcl-c E *all'-  ';"
        };
        // @formatter:on

        assertArrayEquals(expected, result);
        assertEquals(0, formatter.getErrorCount());
    }

    /**
     * A field can be spelled like a keyword or a data type. Without the index,
     * %ADDR returns the address of the first element.
     */
    @Test
    public void format_indexOfFieldSpelledLikeKeyword_isKept() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "dcl-s p1 pointer inz(%addr(value(3)));",
            "dcl-s p2 pointer inz(%addr(date(4)));"
        };
        // @formatter:on

        assertArrayEquals(source, formatter.format(new TextLinesInput(source), 0).toLines());
        assertEquals(0, formatter.getErrorCount());
    }

    @Test
    public void format_parameterSpelledLikeKeyword_keepsItsCasing() throws RpgleFormatterException {

        formatter.getConfig().setKeywordCasingStyle(KeywordCasingStyle.UPPERCASE);

        // @formatter:off
        String[] result = formatter.format(new TextLinesInput(
            "ctl-opt main(main);",
            "dcl-pr doIt overload(value:date : text);",
            "dcl-s line like(text);"
        ), 0).toLines();

        String[] expected = {
            "CTL-OPT MAIN(main);",
            "DCL-PR doIt OVERLOAD(value: date: text);",
            "DCL-S line LIKE(text);"
        };
        // @formatter:on

        assertArrayEquals(expected, result);
        assertEquals(0, formatter.getErrorCount());
    }

    @Test
    public void format_endProcNameSpelledLikeKeyword() throws RpgleFormatterException {

        for (String name : new String[] { "main", "date" }) {
            String[] source = { "dcl-proc " + name + ";", "end-proc " + name + ";" };

            formatter.getConfig().setRemoveEndProcName(false);
            assertArrayEquals(source, formatter.format(new TextLinesInput(source), 0).toLines());

            formatter.getConfig().setRemoveEndProcName(true);
            assertArrayEquals(new String[] { "dcl-proc " + name + ";", "end-proc;" }, formatter.format(new TextLinesInput(source), 0).toLines());
        }
    }

    /**
     * The colon between two parameters must not get lost, if the line is
     * broken.
     */
    @Test
    public void format_brokenParameters_keepTheirDelimiter() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "dcl-f display workstn sfile(controlRecord1:recno) sfile(text : recordNumber2) usropn;",
            "dcl-ds ds1;",
            "  field1 char(10) overlay(myData: %size(field1));",
            "  field2 char(10) overlay(myDataStructure: %size(field2: *all));",
            "end-ds;"
        };
        // @formatter:on

        for (boolean isDelimiterBefore : new boolean[] { false, true }) {
            for (boolean isBreakBeforeKeyword : new boolean[] { false, true }) {
                for (ParameterSpacingStyle spacing : ParameterSpacingStyle.values()) {
                    formatter.getConfig().setDelimiterBeforeParameter(isDelimiterBefore);
                    formatter.getConfig().setBreakBeforeKeyword(isBreakBeforeKeyword);
                    formatter.getConfig().setParameterSpacingStyle(spacing);
                    for (int length = 34; length <= 90; length++) {
                        formatter.setSourceLength(length);
                        String[] result = formatter.format(new TextLinesInput(source), 0).toLines();
                        assertEquals(joinLines(source), joinLines(result));
                        assertEquals(0, formatter.getErrorCount());
                    }
                }
            }
        }
    }

    @Test
    public void format_brokenFunctionParameter() throws RpgleFormatterException {

        String source = "dcl-s myField char(10) overlay(myDataStructure: %size(field2: *all));";

        formatter.setSourceLength(55);
        // @formatter:off
        assertArrayEquals(new String[] {
            "dcl-s myField char(10) overlay(myDataStructure: %size(",
            "  field2: *all));"
        }, formatter.format(new TextLinesInput(source), 0).toLines());

        formatter.getConfig().setDelimiterBeforeParameter(true);
        formatter.getConfig().setBreakBeforeKeyword(true);
        formatter.setSourceLength(40);
        assertArrayEquals(new String[] {
            "dcl-s myField char(10)",
            "  overlay(myDataStructure",
            "  : %size(field2: *all));"
        }, formatter.format(new TextLinesInput(source), 0).toLines());
        // @formatter:on
    }

    // --- comparison of the declaration before and after formatting ---

    /**
     * The compiler rejects an expression as the parameter of a keyword. The
     * formatter does not know it either and must not change it.
     */
    @Test
    public void format_declarationThatWouldBeChanged_isKeptAndReported() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "dcl-s a   char(10) dim(MAX_A + 1);",
            "dcl-s b   char(10);"
        };
        // @formatter:on

        String[] result = formatter.format(new TextLinesInput(source), 0).toLines();

        assertArrayEquals(new String[] { "dcl-s a   char(10) dim(MAX_A + 1);", "dcl-s b char(10);" }, result);
        assertEquals(1, formatter.getErrorCount());
        assertEquals(1, formatter.getErrors().get(0).getStartLineNumber());
        assertEquals("Error on line #1: The statement was not formatted, because its content would change. Check its syntax.",
            formatter.getErrorMessages()[0]);
        assertNull(formatter.getErrors().get(0).getCause());
    }

    /**
     * Keywords and special words of the ILE RPG Reference for IBM i 7.6 with
     * the enhancements by PTF up to the second half of 2026.
     */
    @Test
    public void format_keywordsAndSpecialWordsOf2026() throws RpgleFormatterException {

        // @formatter:off
        String[] source = new String[] {
            "CTL-OPT ALWUPD(*NO) ASSERT(*EXCP) DATEYY(*NOALLOW);",
            "CTL-OPT CCSIDCVT(*EXCP : *LIST) CHARCOUNT(*NATURAL) DCLOPT(*NOCHGDSLEN);",
            "DCL-F file USAGE(*INPUT : *UPDATE : *DELETE : *OUTPUT) DATA(*CVT) INFSR(sr);",
            "DCL-S sizes INT(10) DIM(*INZ) INZ(*LIST : 5 : 10);",
            "DCL-S salary LIKE(*EXT : 'SALARY' : 'EMP');",
            "DCL-DS psds PSDS QUALIFIED;",
            "PARMS *PARMS;",
            "END-DS;",
        };
        // @formatter:on

        formatter.getConfig().setKeywordCasingStyle(KeywordCasingStyle.LOWERCASE);
        String[] result = formatter.format(new TextLinesInput(source), 0).toLines();

        // @formatter:off
        assertArrayEquals(new String[] {
            "ctl-opt alwupd(*no) assert(*excp) dateyy(*noallow);",
            "ctl-opt ccsidcvt(*excp: *list) charcount(*natural) dclopt(*nochgdslen);",
            "dcl-f file usage(*input: *update: *delete: *output) data(*cvt) infsr(sr);",
            "dcl-s sizes int(10) dim(*inz) inz(*list: 5: 10);",
            "dcl-s salary like(*ext: 'SALARY': 'EMP');",
            "dcl-ds psds psds qualified;",
            "  PARMS *parms;",
            "end-ds;",
        }, result);
        // @formatter:on
        assertEquals(0, formatter.getErrorCount());
    }

    /**
     * A name, that is spelled like one of the keywords, stays a name.
     */
    @Test
    public void format_namesSpelledLikeKeywordsOf2026_keepTheirCasing() throws RpgleFormatterException {

        // @formatter:off
        String[] source = new String[] {
            "DCL-DS Data QUALIFIED;",
            "  Data CHAR(10);",
            "  Assert LIKE(Data);",
            "  CharCount INT(10) INZ(DateYY);",
            "END-DS;",
        };
        // @formatter:on

        formatter.getConfig().setKeywordCasingStyle(KeywordCasingStyle.LOWERCASE);
        String[] result = formatter.format(new TextLinesInput(source), 0).toLines();

        // @formatter:off
        assertArrayEquals(new String[] {
            "dcl-ds Data qualified;",
            "  Data      char(10);",
            "  Assert    like(Data);",
            "  CharCount int(10) inz(DateYY);",
            "end-ds;",
        }, result);
        // @formatter:on
    }

    /**
     * Joins the lines without blanks and continued names.
     */
    private static String joinLines(String[] lines) {
        return String.join("", lines).replace(" ", "").replace("...", "");
    }

    private String buildStatement(String[] result) throws RpgleFormatterException {

        CollectedStatement statement = new CollectedStatement();
        for (String line : result) {
            statement.add(line);
        }

        return statement.getStatement();
    }

    /**
     * A single constant without a blank left the whole DCL-ENUM unformatted.
     */
    @Test
    public void test_enumWithValueDirectlyBehindName() throws RpgleFormatterException {

        RpgleFormatter enumFormatter = new RpgleFormatter(createFormatterConfig());
        enumFormatter.setSourceLength(80);

        String[] result = enumFormatter
            .format(new TextLinesInput(new String[] { "dcl-enum e qualified;", "C1 1;", "text-2;", "C3%size(b);", "end-enum;" }), 0).toLines();

        assertArrayEquals(new String[] { "dcl-enum e qualified;", "  C1   1;", "  text -2;", "  C3   %size(b);", "end-enum;" }, result);
        assertEquals(0, enumFormatter.getErrorCount());
    }
}
