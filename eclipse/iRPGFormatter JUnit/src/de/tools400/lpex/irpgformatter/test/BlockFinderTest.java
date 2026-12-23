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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.parser.BlockFinder;
import de.tools400.lpex.irpgformatter.parser.BlockFinder.BlockRange;
import de.tools400.lpex.irpgformatter.parser.BlockFinder.BlockType;

/**
 * Unit tests for {@link BlockFinder}.
 */
public class BlockFinderTest extends AbstractTestCase {

    // --- findBlockStart tests ---

    @Test
    public void findBlockStart_fromBlockStart() throws RpgleFormatterException {
        String[] lines = { "dcl-ds myDs;", "  field1 char(10);", "end-ds;" };
        assertEquals(0, BlockFinder.findBlockStart(lines, 0));
    }

    @Test
    public void findBlockStart_fromSubfield() throws RpgleFormatterException {
        String[] lines = { "dcl-ds myDs;", "  field1 char(10);", "end-ds;" };
        assertEquals(0, BlockFinder.findBlockStart(lines, 1));
    }

    @Test
    public void findBlockStart_fromBlockEnd() throws RpgleFormatterException {
        String[] lines = { "dcl-ds myDs;", "  field1 char(10);", "end-ds;" };
        assertEquals(0, BlockFinder.findBlockStart(lines, 2));
    }

    @Test
    public void findBlockStart_notInBlock() throws RpgleFormatterException {
        String[] lines = { "dcl-s myVar char(10);", "dcl-s otherVar int;" };
        assertEquals(-1, BlockFinder.findBlockStart(lines, 0));
    }

    @Test
    public void findBlockStart_nestedBlocks() throws RpgleFormatterException {
        String[] lines = { "dcl-ds outer;", "  dcl-ds inner;", "    field1 char(10);", "  end-ds;", "end-ds;" };
        // From inner subfield, should find inner block start
        assertEquals(1, BlockFinder.findBlockStart(lines, 2));
    }

    // --- findBlockEnd tests ---

    @Test
    public void findBlockEnd_fromBlockStart() throws RpgleFormatterException {
        String[] lines = { "dcl-ds myDs;", "  field1 char(10);", "end-ds;" };
        assertEquals(2, BlockFinder.findBlockEnd(lines, 0));
    }

    @Test
    public void findBlockEnd_fromSubfield() throws RpgleFormatterException {
        String[] lines = { "dcl-ds myDs;", "  field1 char(10);", "end-ds;" };
        assertEquals(2, BlockFinder.findBlockEnd(lines, 1));
    }

    @Test
    public void findBlockEnd_fromBlockEnd() throws RpgleFormatterException {
        String[] lines = { "dcl-ds myDs;", "  field1 char(10);", "end-ds;" };
        assertEquals(2, BlockFinder.findBlockEnd(lines, 2));
    }

    @Test
    public void findBlockEnd_notInBlock() throws RpgleFormatterException {
        String[] lines = { "dcl-s myVar char(10);", "dcl-s otherVar int;" };
        assertEquals(-1, BlockFinder.findBlockEnd(lines, 0));
    }

    // --- findEnclosingBlock tests ---

    @Test
    public void findEnclosingBlock_dclDs() throws RpgleFormatterException {
        String[] lines = { "dcl-ds myDs;", "  field1 char(10);", "end-ds;" };
        BlockRange block = BlockFinder.findEnclosingBlock(lines, 1);
        assertNotNull(block);
        assertEquals(0, block.getStartLine());
        assertEquals(2, block.getEndLine());
        assertEquals(BlockType.DCL_DS, block.getBlockType());
    }

    @Test
    public void findEnclosingBlock_dclPr() throws RpgleFormatterException {
        String[] lines = { "dcl-pr myProc;", "  parm1 char(10);", "end-pr;" };
        BlockRange block = BlockFinder.findEnclosingBlock(lines, 1);
        assertNotNull(block);
        assertEquals(0, block.getStartLine());
        assertEquals(2, block.getEndLine());
        assertEquals(BlockType.DCL_PR, block.getBlockType());
    }

    @Test
    public void findEnclosingBlock_dclPi() throws RpgleFormatterException {
        String[] lines = { "dcl-pi myProc;", "  parm1 int;", "end-pi;" };
        BlockRange block = BlockFinder.findEnclosingBlock(lines, 1);
        assertNotNull(block);
        assertEquals(0, block.getStartLine());
        assertEquals(2, block.getEndLine());
        assertEquals(BlockType.DCL_PI, block.getBlockType());
    }

    @Test
    public void findEnclosingBlock_notInBlock() throws RpgleFormatterException {
        String[] lines = { "dcl-s myVar char(10);" };
        BlockRange block = BlockFinder.findEnclosingBlock(lines, 0);
        assertNull(block);
    }

    // --- isInsideBlock tests ---

    @Test
    public void isInsideBlock_subfield() throws RpgleFormatterException {
        String[] lines = { "dcl-ds myDs;", "  field1 char(10);", "end-ds;" };
        assertTrue(BlockFinder.isInsideBlock(lines, 1));
    }

    @Test
    public void isInsideBlock_blockStart() throws RpgleFormatterException {
        String[] lines = { "dcl-ds myDs;", "  field1 char(10);", "end-ds;" };
        // Block start line itself is NOT inside the block
        assertFalse(BlockFinder.isInsideBlock(lines, 0));
    }

    @Test
    public void isInsideBlock_blockEnd() throws RpgleFormatterException {
        String[] lines = { "dcl-ds myDs;", "  field1 char(10);", "end-ds;" };
        // Block end line itself is NOT inside the block
        assertFalse(BlockFinder.isInsideBlock(lines, 2));
    }

    @Test
    public void isInsideBlock_outsideBlock() throws RpgleFormatterException {
        String[] lines = { "dcl-s myVar char(10);", "dcl-ds myDs;", "  field1 char(10);", "end-ds;" };
        assertFalse(BlockFinder.isInsideBlock(lines, 0));
    }

    // --- Selection expansion tests (simulated without LpexView) ---

    @Test
    public void expandSelection_selectionStartsInsideBlock() throws RpgleFormatterException {
        // Simulating: user selects from subfield to end-ds
        // Selection should expand to include dcl-ds
        String[] lines = { "dcl-ds myDs;", "  field1 char(10);", "  field2 int;", "end-ds;" };

        // Selection starts at field1 (line 1), ends at end-ds (line 3)
        // Should expand to include dcl-ds (line 0)
        int startIdx = 1;
        int endIdx = 3;

        int expandedStart = startIdx;
        int expandedEnd = endIdx;

        if (BlockFinder.isInsideBlock(lines, startIdx)) {
            BlockRange block = BlockFinder.findEnclosingBlock(lines, startIdx);
            if (block != null) {
                expandedStart = block.getStartLine();
                expandedEnd = Math.max(expandedEnd, block.getEndLine());
            }
        }

        assertEquals(0, expandedStart);
        assertEquals(3, expandedEnd);
    }

    @Test
    public void expandSelection_selectionEndsInsideBlock() throws RpgleFormatterException {
        // Simulating: user selects from dcl-ds to subfield
        // Selection should expand to include end-ds
        String[] lines = { "dcl-ds myDs;", "  field1 char(10);", "  field2 int;", "end-ds;" };

        // Selection starts at dcl-ds (line 0), ends at field1 (line 1)
        // Should expand to include end-ds (line 3)
        int startIdx = 0;
        int endIdx = 1;

        int expandedStart = startIdx;
        int expandedEnd = endIdx;

        if (BlockFinder.isInsideBlock(lines, endIdx)) {
            BlockRange block = BlockFinder.findEnclosingBlock(lines, endIdx);
            if (block != null) {
                expandedStart = Math.min(expandedStart, block.getStartLine());
                expandedEnd = block.getEndLine();
            }
        }

        assertEquals(0, expandedStart);
        assertEquals(3, expandedEnd);
    }

    /**
     * A declaration, that is closed in the same statement, does not enclose the
     * lines, that follow it: the selection is expanded to the procedure.
     */
    @Test
    public void expandSelection_behindClosedDeclaration_isExpandedToProcedure() throws RpgleFormatterException {

        // @formatter:off
        String[][] declarations = {
            { "  dcl-s y char(1);" },
            { "  dcl-ds d;", "    a char(1);", "  end-ds;" },
            { "  dcl-ds d likeds(a);" },
            { "  dcl-ds d", "    likeds(a);" },
            { "  dcl-ds d likeds(a);", "  dcl-ds e likerec(b);" },
            { "  dcl-ds d extname('FILE') end-ds;" },
            { "  dcl-ds d", "    extname('FILE') end-ds;" },
            { "  dcl-ds d extname('FILE')", "    end-ds;" },
            { "  dcl-ds d extname('FILE')", "    end-ds", "    ;" },
            { "  dcl-pi *n ind end-pi;" },
            { "  dcl-pi *n ind", "  end-pi;" },
            { "  dcl-pr p extproc('P')", "    end-pr;" },
            { "  dcl-pr p overload(a : b);" },
            { "  dcl-pr p char(10) // comment;", "    overload(a", "    : b);" }
        };
        // @formatter:on

        for (String[] declaration : declarations) {

            List<String> source = new ArrayList<>();
            source.add("dcl-proc myProc;");
            source.addAll(Arrays.asList(declaration));
            source.add("  x = 'a';");
            source.add("  x = 'b';");
            source.add("end-proc;");
            String[] lines = source.toArray(new String[source.size()]);

            int selectedLine = declaration.length + 2;
            assertArrayEquals(String.join("", declaration), new int[] { 1, lines.length },
                BlockFinder.expandSelection(lines, selectedLine, selectedLine));
            assertArrayEquals(String.join("", declaration), new int[] { 1, lines.length }, BlockFinder.expandSelection(lines, 1, 1));
        }
    }

    /**
     * The end of an inner block must not shorten a selection, that is expanded
     * to the procedure.
     */
    @Test
    public void expandSelection_startsInProcedureAndEndsInInnerBlock_isExpandedToProcedure() throws RpgleFormatterException {

        // @formatter:off
        String[] lines = {
            "dcl-proc myProc;",
            "  dcl-pi *n",
            "    ind end-pi;",
            "  dcl-s x char(1);",
            "  dcl-ds d;",
            "    a char(1);",
            "  end-ds;",
            "  x = 'a';",
            "end-proc;"
        };
        // @formatter:on

        int[][] selections = { { 1, 2 }, { 1, 5 }, { 1, 6 }, { 4, 5 }, { 4, 6 }, { 4, 7 }, { 6, 8 } };

        for (int[] selection : selections) {
            assertArrayEquals(Arrays.toString(selection), new int[] { 1, 9 }, BlockFinder.expandSelection(lines, selection[0], selection[1]));
        }
        assertArrayEquals(new int[] { 5, 7 }, BlockFinder.expandSelection(lines, 6, 6));
    }

    @Test
    public void expandSelection_startsInContinuedLine_isExpandedToStatement() throws RpgleFormatterException {

        String[] declaration = { "dcl-ds d", "  likeds(a);", "dcl-s x char(1);" };
        assertArrayEquals(new int[] { 1, 2 }, BlockFinder.expandSelection(declaration, 2, 2));
        assertArrayEquals(new int[] { 1, 3 }, BlockFinder.expandSelection(declaration, 2, 3));

        String[] calculation = { "x = a", "  + b", "  + c;", "y = d;" };
        assertArrayEquals(new int[] { 1, 3 }, BlockFinder.expandSelection(calculation, 2, 2));
        assertArrayEquals(new int[] { 4, 4 }, BlockFinder.expandSelection(calculation, 4, 4));

        String[] procedure = { "dcl-proc myProc;", "  dcl-ds d", "    extname('FILE')", "    end-ds;", "end-proc;" };
        assertArrayEquals(new int[] { 1, 5 }, BlockFinder.expandSelection(procedure, 3, 3));
    }

    @Test
    public void expandSelection_containsOnlyEndOfBlock_isExpandedToBlock() throws RpgleFormatterException {

        String[] structure = { "dcl-s x char(1);", "dcl-ds d;", "  a char(1);", "end-ds;", "dcl-s y char(1);" };
        assertArrayEquals(new int[] { 2, 4 }, BlockFinder.expandSelection(structure, 4, 4));
        assertArrayEquals(new int[] { 2, 5 }, BlockFinder.expandSelection(structure, 4, 5));

        String[] procedure = { "dcl-proc one;", "  dcl-pi *n;", "    p char(1);", "  end-pi;", "  x = 1;", "end-proc;", "dcl-s y char(1);" };
        assertArrayEquals(new int[] { 1, 6 }, BlockFinder.expandSelection(procedure, 2, 6));
        assertArrayEquals(new int[] { 1, 6 }, BlockFinder.expandSelection(procedure, 6, 6));
        assertArrayEquals(new int[] { 1, 7 }, BlockFinder.expandSelection(procedure, 4, 7));
    }

    /**
     * Without the closing quote the statement ends at the end of the source. It
     * must not be tokenized, which would block RDi for seconds.
     */
    @Test(timeout = 5000)
    public void expandSelection_missingQuoteInLongSource_isFast() throws RpgleFormatterException {

        String[] lines = new String[6000];
        Arrays.fill(lines, "  x = %trim(y) + 'a';");
        lines[0] = "dcl-pr run extpgm('RUN);";

        BlockFinder.expandSelection(lines, 3000, 3000);
    }

    @Test
    public void expandSelection_selectionSpansMultipleBlocks() throws RpgleFormatterException {
        String[] lines = { "dcl-ds ds1;", "  field1 char(10);", "end-ds;", "dcl-ds ds2;", "  field2 int;", "end-ds;" };

        // Selection from field1 (line 1) to field2 (line 4)
        // Should expand to include both complete blocks (lines 0-5)
        int startIdx = 1;
        int endIdx = 4;

        int expandedStart = startIdx;
        int expandedEnd = endIdx;

        // Check start
        if (BlockFinder.isInsideBlock(lines, startIdx)) {
            BlockRange block = BlockFinder.findEnclosingBlock(lines, startIdx);
            if (block != null) {
                expandedStart = block.getStartLine();
            }
        }

        // Check end
        if (BlockFinder.isInsideBlock(lines, endIdx)) {
            BlockRange block = BlockFinder.findEnclosingBlock(lines, endIdx);
            if (block != null) {
                expandedEnd = block.getEndLine();
            }
        }

        assertEquals(0, expandedStart);
        assertEquals(5, expandedEnd);
    }

    @Test
    public void expandSelection_noExpansionNeeded() throws RpgleFormatterException {
        String[] lines = { "dcl-s var1 char(10);", "dcl-s var2 int;", "dcl-s var3 packed(5:2);" };

        // Selection of standalone statements - no expansion needed
        int startIdx = 0;
        int endIdx = 2;

        assertFalse(BlockFinder.isInsideBlock(lines, startIdx));
        assertFalse(BlockFinder.isInsideBlock(lines, endIdx));
    }

    // --- DCL-PR subfield range tests ---

    private String[] createDclPrTestSource() {
        // @formatter:off
        return new String[] {
            "dcl-proc myProc pointer;",
            "  dcl-s myPointer pointer;",
            "  dcl-pr myPrototype extproc('MODULE_myPrototype');",
            "    mySubField1 varchar(10);",
            "    mySubField2 varchar(10);",
            "  end-pr;",
            "  dcl-c MY_CONSTANT 1;",
            "  dcl-ds myStructure likeds(refStruct_t);",
            "end-proc;"
        };
        // @formatter:on
    }

    @Test
    public void findEnclosingBlock_start_on_Dcl_Ds() throws RpgleFormatterException {
        String[] lines = createDclPrTestSource();
        BlockRange blockRange = BlockFinder.findEnclosingBlock(lines, 7);
        assertEquals(new BlockRange(7, 7, BlockType.DCL_DS), blockRange);
    }

    @Test
    public void findEnclosingBlock_start_on_Dcl_s() throws RpgleFormatterException {
        String[] lines = createDclPrTestSource();
        BlockRange blockRange = BlockFinder.findEnclosingBlock(lines, 1);
        assertEquals(new BlockRange(0, 8, BlockType.DCL_PROC), blockRange);
    }

    @Test
    public void findBlockStart_start_on_Dcl_Pr() throws RpgleFormatterException {
        String[] lines = createDclPrTestSource();
        assertEquals(2, BlockFinder.findBlockStart(lines, 2));
    }

    @Test
    public void findBlockEnd_start_on_Sub_F() throws RpgleFormatterException {
        String[] lines = createDclPrTestSource();
        assertEquals(5, BlockFinder.findBlockEnd(lines, 3));
    }

    @Test
    public void findEnclosingBlock_start_on_Sub_F() throws RpgleFormatterException {
        String[] lines = createDclPrTestSource();
        BlockRange blockRange = BlockFinder.findEnclosingBlock(lines, 3);
        assertEquals(new BlockRange(2, 5, BlockType.DCL_PR), blockRange);
    }

    @Test
    public void isInsideBlock_start_on_Sub_F() throws RpgleFormatterException {
        String[] lines = createDclPrTestSource();
        assertTrue(BlockFinder.isInsideBlock(lines, 4));
    }
}
