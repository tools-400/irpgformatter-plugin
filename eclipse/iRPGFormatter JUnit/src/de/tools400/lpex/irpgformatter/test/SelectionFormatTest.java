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
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

import de.tools400.lpex.irpgformatter.formatter.BlockStructureException;
import de.tools400.lpex.irpgformatter.formatter.FormattedResult;
import de.tools400.lpex.irpgformatter.formatter.FormattedStatement;
import de.tools400.lpex.irpgformatter.formatter.RpgleFormatter;
import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.input.TextLinesInput;
import de.tools400.lpex.irpgformatter.parser.BlockFinder;
import de.tools400.lpex.irpgformatter.preferences.FormatterConfig;
import de.tools400.lpex.irpgformatter.utils.StringUtils;

/**
 * Unit tests for the formatting of selected lines: they are indented like in
 * the whole source.
 */
public class SelectionFormatTest extends AbstractTestCase {

    private static final int CURRENT_INDENT = 7;

    private RpgleFormatter formatter;

    @Override
    @Before
    public void setUp() {
        super.setUp();

        formatter = new RpgleFormatter(createFormatterConfig());
        formatter.setSourceLength(80);
    }

    /**
     * Selects each line of the source. The selection is expanded like in the
     * editor.
     */
    @Test
    public void formatSelection_ofEachLine_isFormattedLikeWholeSource() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "dcl-s global char(1);",
            "// comment of procedure",
            "dcl-proc one;",
            "dcl-pi *n;",
            "parm char(1);",
            "end-pi;",
            "// comment of structure",
            "dcl-ds e qualified;",
            "a char(1);",
            "dcl-ds inner;",
            "b char(1);",
            "end-ds;",
            "end-ds;",
            "/if defined(DEBUG)",
            "dcl-ds d likeds(e);",
            "/endif",
            "dcl-pr p overload(q: r);",
            "",
            "if a = b;",
            "x = 'a';",
            "endif;",
            "end-proc;",
            "dcl-proc two;",
            "dcl-ds f;",
            "c char(1);",
            "end-ds;",
            "end-proc;"
        };
        // @formatter:on

        String[] formattedSource = formatter.format(new TextLinesInput(source), 0).toLines();
        assertEquals(source.length, formattedSource.length);
        assertEquals("    dcl-ds inner;", formattedSource[9]);

        for (int line = 1; line <= source.length; line++) {
            int[] range = BlockFinder.expandSelection(source, line, line);
            String[] expected = Arrays.copyOfRange(formattedSource, range[0] - 1, range[1]);
            assertArrayEquals("Line " + line, expected, formatSelection(source, range[0], range[1]));
        }
    }

    /**
     * In a source, that is formatted by hand, a block stays in line with the
     * lines around it, if only lines within it are selected.
     */
    @Test
    public void formatSelection_withinBlock_keepsIndentOfBlock() throws RpgleFormatterException {

        for (String indent : new String[] { "", " ", "  ", "      " }) {

            // @formatter:off
            String[] source = {
                "dcl-proc one;",
                indent + "dcl-s i int(10);",
                indent + "dcl-ds address;",
                "name   char(30);",
                "          city   varchar(20);",
                indent + "end-ds;",
                indent + "i = 1;",
                "end-proc;"
            };
            String[] expected = {
                "dcl-proc one;",
                indent + "dcl-s i int(10);",
                indent + "dcl-ds address;",
                indent + "  name char(30);",
                indent + "  city varchar(20);",
                indent + "end-ds;",
                indent + "i = 1;",
                "end-proc;"
            };
            // @formatter:on

            assertArrayEquals(expected, formatInEditor(source, 4, 4));
            assertArrayEquals(expected, formatInEditor(source, 5, 6));
        }
    }

    @Test
    public void formatSelection_withinBlockOutsideOfProcedure_keepsIndentOfBlock() throws RpgleFormatterException {

        String[] source = { "     dcl-ds d;", "a   char(1);", "     end-ds;", "     dcl-s x char(1);" };

        assertArrayEquals(new String[] { "     dcl-ds d;", "       a char(1);", "     end-ds;", "     dcl-s x char(1);" },
            formatInEditor(source, 2, 2));
    }

    @Test
    public void formatSelection_withFirstLineOfBlock_isIndentedLikeWholeSource() throws RpgleFormatterException {

        String[] source = { "dcl-proc one;", "      dcl-ds d;", "a   char(1);", "      end-ds;", "end-proc;" };

        assertArrayEquals(new String[] { "dcl-proc one;", "  dcl-ds d;", "    a char(1);", "  end-ds;", "end-proc;" }, formatInEditor(source, 2, 2));
    }

    @Test
    public void formatSelection_withinProcedure_keepsIndentOfProcedure() throws RpgleFormatterException {

        String[] source = { "    dcl-proc one;", "dcl-s x char(1);", "if a = b;", "x = 'a';", "endif;", "    end-proc;" };

        assertArrayEquals(
            new String[] { "    dcl-proc one;", "      dcl-s x char(1);", "      if a = b;", "        x = 'a';", "      endif;", "    end-proc;" },
            formatInEditor(source, 4, 4));
    }

    /**
     * Only the first block was not selected completely.
     */
    @Test
    public void formatSelection_reachingBehindBlock_indentsStatementsBehindItLikeWholeSource() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "     dcl-ds d;",
            "a char(1);",
            "// end of structure",
            "     end-ds;",
            "     // comment",
            "     dcl-ds e;",
            "b char(1);",
            "     end-ds;"
        };
        String[] expected = {
            "     dcl-ds d;",
            "       a char(1);",
            "     // end of structure",
            "     end-ds;",
            "// comment",
            "dcl-ds e;",
            "  b char(1);",
            "end-ds;"
        };
        // @formatter:on

        assertArrayEquals(expected, formatInEditor(source, 2, 7));
    }

    @Test
    public void formatSelection_reachingToEndOfProcedure_keepsIndentOfProcedure() throws RpgleFormatterException {

        String[] source = { "dcl-proc one;", "    dcl-pi *n;", "a char(1);", "    end-pi;", "    x = 1;", "end-proc;" };

        assertArrayEquals(new String[] { "dcl-proc one;", "  dcl-pi *n;", "    a char(1);", "  end-pi;", "  x = 1;", "end-proc;" },
            formatInEditor(source, 3, 6));
    }

    @Test
    public void formatSelection_ofEndOfBlock_keepsIndentOfBlock() throws RpgleFormatterException {

        String[] source = { "     dcl-ds d;", "a char(1);", "end-ds;" };

        assertArrayEquals(new String[] { "     dcl-ds d;", "       a char(1);", "     end-ds;" }, formatInEditor(source, 3, 3));
    }

    /**
     * The statements within a group match its first line.
     */
    @Test
    public void formatSelection_ofPartlySelectedGroup_keepsIndentOfGroup() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "      if a = b",
            "        and c = d;",
            "x = 'a';",
            "else;",
            "x = 'b';",
            "endif;",
            "      y = 'c';"
        };
        String[] expected = {
            "      if a = b",
            "        and c = d;",
            "        x = 'a';",
            "      else;",
            "        x = 'b';",
            "      endif;",
            "y = 'c';"
        };
        // @formatter:on

        assertArrayEquals(expected, formatInEditor(source, 2, 7));
    }

    @Test
    public void formatSelection_ofPartlySelectedInnerGroup_doesNotKeepIndentOfOuterGroup() throws RpgleFormatterException {

        String[] source = { "if x;", "         if a = b", "           and c = d;", "y = 1;", "endif;", "         endif;" };

        assertArrayEquals(new String[] { "if x;", "         if a = b", "           and c = d;", "           y = 1;", "         endif;", "endif;" },
            formatInEditor(source, 3, 6));
    }

    /**
     * The next branch does not belong to the partly selected one.
     */
    @Test
    public void formatSelection_ofPartlySelectedBranch_keepsIndentOfBranch() throws RpgleFormatterException {

        String[] source = { "select;", "         when a = b", "           or c = d;", "x = 'a';", "         other;", "x = 'b';", "endsl;" };

        assertArrayEquals(
            new String[] { "select;", "         when a = b", "           or c = d;", "           x = 'a';", "other;", "  x = 'b';", "endsl;" },
            formatInEditor(source, 3, 7));
    }

    @Test
    public void formatSelection_joinedToOneLine_doesNotMoveStatementsBehindIt() throws RpgleFormatterException {

        String[] source = { "     dcl-s x", "       char(1);", "     dcl-s y char(1);", "     dcl-s z char(1);" };

        assertArrayEquals(new String[] { "     dcl-s x char(1);", "dcl-s y char(1);", "dcl-s z char(1);" }, formatInEditor(source, 2, 4));
    }

    @Test
    public void formatSelection_withCommentInFirstStatement_keepsIndentOfBlock() throws RpgleFormatterException {

        String[] source = { "     dcl-ds d // comment", "       qualified;", "a char(1);", "     end-ds;" };

        assertArrayEquals(new String[] { "     // comment", "     dcl-ds d qualified;", "       a char(1);", "     end-ds;" },
            formatInEditor(source, 2, 2));
    }

    /**
     * The /ENDIF is on the level of its /IF in front of the block. It cannot
     * match the block in front of the first column.
     */
    @Test
    public void formatSelection_endOfConditionalGroupInBlock_startsInFirstColumn() throws RpgleFormatterException {

        FormatterConfig config = createFormatterConfig();
        config.setUnindentCompilerDirectives(false);
        formatter = new RpgleFormatter(config);
        formatter.setSourceLength(80);

        // @formatter:off
        String[] source = {
            "/if defined(A)",
            "dcl-proc p export;",
            "dcl-pi *n ind;",
            "/else",
            "dcl-proc p;",
            "dcl-pi *n ind;",
            "/endif",
            "a   char(10);",
            "end-pi;",
            "end-proc;"
        };
        // @formatter:on
        String[] expected = source.clone();
        expected[7] = "  a char(10);";

        assertArrayEquals(expected, formatInEditor(source, 8, 8));
        assertEquals(0, formatter.getErrorCount());
    }

    /**
     * The formatter cannot keep an indent with tabs.
     */
    @Test
    public void formatSelection_withinBlockIndentedWithTabs_isIndentedLikeWholeSource() throws RpgleFormatterException {

        String[] source = { "dcl-proc one;", "\tdcl-ds d;", "\t\ta   char(1);", "\tend-ds;", "end-proc;" };

        assertArrayEquals(new String[] { "dcl-proc one;", "  dcl-ds d;", "    a char(1);", "  end-ds;", "end-proc;" }, formatInEditor(source, 3, 3));
    }

    @Test
    public void formatSelection_ofNotIndentedStatementAndProcedure_indentsProcedure() throws RpgleFormatterException {

        String[] source = { "if a = b;", "x = 'a'", "  + 'b';", "endif;", "dcl-proc one;", "dcl-s x char(1);", "end-proc;" };

        assertArrayEquals(new String[] { "if a = b;", "x = 'a'", "  + 'b';", "endif;", "dcl-proc one;", "  dcl-s x char(1);", "end-proc;" },
            formatInEditor(source, 3, 7));
    }

    @Test
    public void formatSelection_withinStatementAndErrorBehindIt_keepsIndent() throws RpgleFormatterException {

        String[] source = { "if a = b;", "      x = 'a'", "        + 'b';", "endif;", "dcl-ds notClosed;" };

        assertArrayEquals(new String[] { "      x = 'a'", "        + 'b';" }, formatSelection(source, 2, 3, 6, true).toLines());
    }

    /**
     * The lines behind the selection cannot be collected, but those in front of
     * it tell its indent.
     */
    @Test
    public void formatSelection_errorBehindSelection_usesLinesInFrontOfIt() throws RpgleFormatterException {

        String[] source = { "if a = b;", "x = 'a';", "endif;", "dcl-ds notClosed;" };

        assertArrayEquals(new String[] { "  x = 'a';" }, formatSelection(source, 2, 2));
    }

    /**
     * If the blocks are not known, the selection keeps the indent of its first
     * line.
     */
    @Test
    public void formatSelection_errorInFrontOfSelection_keepsIndentOfFirstLine() throws RpgleFormatterException {

        String[] source = { "dcl-proc one;", "dcl-ds notClosed;", "end-proc;", "dcl-ds d;", "a char(1);", "end-ds;" };

        assertArrayEquals(new String[] { "       dcl-ds d;", "         a char(1);", "       end-ds;" }, formatSelection(source, 4, 6));
    }

    @Test
    public void formatSelection_errorInSelection_isThrownWithItsLine() throws RpgleFormatterException {

        String[] source = { "dcl-s x char(1);", "dcl-proc one;", "dcl-ds notClosed;", "end-proc;" };

        try {
            formatSelection(source, 2, 4);
            fail("BlockStructureException expected");
        } catch (BlockStructureException e) {
            assertArrayEquals(new String[] { "Error on line #3: DCL-DS notClosed is not closed before END-PROC of line #4." }, e.getErrorMessages());
        }
    }

    /**
     * The caller must not lose or duplicate lines, also if the selection does
     * not consist of whole statements.
     */
    @Test
    public void formatSelection_ofPartOfStatement_keepsItsLines() throws RpgleFormatterException {

        String[] source = { "dcl-s   x", "  char(1)", "  inz('a');", "dcl-s   y   char(1);" };

        assertArrayEquals(new String[] { "dcl-s   x", "  char(1)" }, formatSelection(source, 1, 2));
        assertArrayEquals(new String[] { "  char(1)" }, formatSelection(source, 2, 2));
        assertArrayEquals(new String[] { "  inz('a');", "dcl-s y char(1);" }, formatSelection(source, 3, 4));
    }

    /**
     * The statements around the selection are not part of the result, which the
     * editor writes back line by line.
     */
    @Test
    public void formatSelection_returnsOnlyStatementsOfSelection() throws RpgleFormatterException {

        String[] source = { "dcl-s a char(1);", "dcl-s b char(1);", "dcl-s c char(1);" };

        FormattedStatement[] statements = formatSelection(source, 2, 2, CURRENT_INDENT, false).getStatements();

        assertEquals(1, statements.length);
        assertEquals(2, statements[0].getOriginalStartLine());
    }

    /**
     * Expands and formats the selected lines like the editor and formats the
     * lines, that are selected afterwards, again. The second format must not
     * change anything.
     *
     * @return the lines of the source with the formatted selection
     */
    private String[] formatInEditor(String[] source, int firstLine, int lastLine) throws RpgleFormatterException {

        int[] range = BlockFinder.expandSelection(source, firstLine, lastLine);
        FormattedResult result = formatInEditor(source, range, firstLine);
        String[] lines = replace(source, range, result);

        int newFirstLine = firstLine <= range[0] ? range[0] : result.getLineNumberBehindStart();
        int newLastLine = range[0] + result.getLineCount() - 1;
        int[] newRange = BlockFinder.expandSelection(lines, newFirstLine, newLastLine);
        assertArrayEquals("Second format", lines, replace(lines, newRange, formatInEditor(lines, newRange, newFirstLine)));

        return lines;
    }

    private FormattedResult formatInEditor(String[] source, int[] range, int firstLine) throws RpgleFormatterException {

        int currentIndent = StringUtils.getIndent(source[range[0] - 1]).length();

        return formatSelection(source, range[0], range[1], currentIndent, firstLine > range[0]);
    }

    private static String[] replace(String[] source, int[] range, FormattedResult result) {

        List<String> lines = new ArrayList<>(Arrays.asList(source).subList(0, range[0] - 1));
        lines.addAll(Arrays.asList(result.toLines()));
        lines.addAll(Arrays.asList(source).subList(range[1], source.length));

        return lines.toArray(new String[0]);
    }

    private String[] formatSelection(String[] source, int startLine, int endLine) throws RpgleFormatterException {
        return formatSelection(source, startLine, endLine, CURRENT_INDENT, false).toLines();
    }

    private FormattedResult formatSelection(String[] source, int startLine, int endLine, int currentIndent, boolean isKeepIndent)
        throws RpgleFormatterException {

        String[] precedingLines = Arrays.copyOfRange(source, 0, startLine - 1);
        String[] selectedLines = Arrays.copyOfRange(source, startLine - 1, endLine);
        String[] followingLines = Arrays.copyOfRange(source, endLine, source.length);

        TextLinesInput input = new TextLinesInput(selectedLines) {
            @Override
            public int getStartLineNumber() {
                return startLine;
            }
        };

        return formatter.formatSelection(input, 0, precedingLines, followingLines, currentIndent, isKeepIndent);
    }

    /**
     * The alternative headers of a block keep their indent together.
     */
    @Test
    public void formatSelection_withinBlockWithAlternativeHeaders_keepsIndentOfBothHeaders() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "/if defined(A)",
            "    dcl-pr p extpgm( 'P' );",
            "/else",
            "    dcl-pr p extpgm( p_name );",
            "/endif",
            "a char(10);",
            "  bcd   char(10);",
            "    end-pr;"
        };
        String[] expected = {
            "/if defined(A)",
            "    dcl-pr p extpgm('P');",
            "/else",
            "    dcl-pr p extpgm(p_name);",
            "/endif",
            "      a   char(10);",
            "      bcd char(10);",
            "    end-pr;"
        };
        // @formatter:on

        assertArrayEquals(expected, formatInEditor(source, 6, 6));
        assertArrayEquals(expected, formatInEditor(source, 7, 7));
    }

    /**
     * Each block starts in column 5. If one line within it is selected, all
     * headers and ends stay, where they are.
     */
    @Test
    public void formatSelection_withinBlockWithSeveralHeadersOrEnds_keepsIndentOfAll() throws RpgleFormatterException {

        // @formatter:off
        String[][] sources = {
            {
                "/if defined(A)",
                "    dcl-pr p extproc('X');",
                "/endif",
                "/if not defined(A)",
                "    dcl-pr p;",
                "/endif",
                "      a char(10);",
                "    end-pr;"
            }, {
                "/if defined(A)",
                "/if defined(B)",
                "    dcl-pr p extproc('AB');",
                "/else",
                "    dcl-pr p extproc('A');",
                "/endif",
                "/else",
                "/if defined(C)",
                "    dcl-pr p extproc('C');",
                "/else",
                "    dcl-pr p;",
                "/endif",
                "/endif",
                "      a char(10);",
                "    end-pr;"
            }, {
                "/if defined(PROTOTYPE)",
                "    dcl-pr main extpgm('X');",
                "/else",
                "    dcl-pi main;",
                "/endif",
                "      a char(10);",
                "/if defined(PROTOTYPE)",
                "    end-pr;",
                "/else",
                "    end-pi;",
                "/endif"
            }, {
                "    dcl-pr p;",
                "      a char(10);",
                "/if defined(A)",
                "      b char(10);",
                "    end-pr;",
                "/else",
                "    end-pr;",
                "/endif"
            }, {
                "/if not defined(A)",
                "/define A",
                "    dcl-pr p;",
                "/endif",
                "/if defined(A)",
                "      a char(10);",
                "    end-pr;",
                "/endif"
            }
        };
        // @formatter:on

        for (String[] source : sources) {
            for (int line = 1; line <= source.length; line++) {
                if (source[line - 1].contains(" char(10);")) {
                    String[] notFormatted = source.clone();
                    notFormatted[line - 1] = source[line - 1].trim();
                    assertArrayEquals(source[line - 1], source, formatInEditor(notFormatted, line, line));
                }
            }
        }
    }
}
