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

    // --- Selection expansion tests (without LpexView) ---

    @Test
    public void expandSelection_selectionStartsInsideBlock() throws RpgleFormatterException {
        // Simulating: user selects from subfield to end-ds
        // Selection should expand to include dcl-ds
        String[] lines = { "dcl-ds myDs;", "  field1 char(10);", "  field2 int;", "end-ds;" };

        // Selection starts at field1 (line 2), ends at end-ds (line 4)
        // Should expand to include dcl-ds (line 1)
        assertArrayEquals(new int[] { 1, 4 }, BlockFinder.expandSelection(lines, 2, 4));
    }

    @Test
    public void expandSelection_selectionEndsInsideBlock() throws RpgleFormatterException {
        // Simulating: user selects from dcl-ds to subfield
        // Selection should expand to include end-ds
        String[] lines = { "dcl-ds myDs;", "  field1 char(10);", "  field2 int;", "end-ds;" };

        // Selection starts at dcl-ds (line 1), ends at field1 (line 2)
        // Should expand to include end-ds (line 4)
        assertArrayEquals(new int[] { 1, 4 }, BlockFinder.expandSelection(lines, 1, 2));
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

        // Selection from field1 (line 2) to field2 (line 5)
        // Should expand to include both complete blocks (lines 1-6)
        assertArrayEquals(new int[] { 1, 6 }, BlockFinder.expandSelection(lines, 2, 5));
    }

    @Test
    public void expandSelection_noExpansionNeeded() throws RpgleFormatterException {
        String[] lines = { "dcl-s var1 char(10);", "dcl-s var2 int;", "dcl-s var3 packed(5:2);" };

        // Selection of standalone statements - no expansion needed
        assertArrayEquals(new int[] { 1, 3 }, BlockFinder.expandSelection(lines, 1, 3));
        assertArrayEquals(new int[] { 2, 2 }, BlockFinder.expandSelection(lines, 2, 2));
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

    // --- return value of DCL-PR and DCL-PI tests ---

    /**
     * LIKEDS and LIKEREC define the return value of a prototype or a procedure
     * interface. Only a DCL-DS is closed by them (ILE RPG Reference 7.3, page
     * 391).
     */
    @Test
    public void findEnclosingBlock_returnValueLikeDs_isBlock() throws RpgleFormatterException {

        // @formatter:off
        String[][] declarations = {
            { "dcl-pi *n likeds(a);", "  p char(1);", "end-pi;" },
            { "dcl-pi *n likerec(b);", "  p char(1);", "end-pi;" },
            { "dcl-pi *n", "  likeds(a);", "  p char(1);", "end-pi;" },
            { "dcl-pr q likeds(a);", "  p char(1);", "end-pr;" },
            { "dcl-pr q likerec(b);", "  p char(1);", "end-pr q;" },
            { "dcl-pr q", "  likeds(a);", "  p char(1);", "end-pr;" }
        };
        // @formatter:on

        for (String[] declaration : declarations) {

            BlockType blockType = declaration[0].startsWith("dcl-pi") ? BlockType.DCL_PI : BlockType.DCL_PR;
            int lastLine = declaration.length - 1;

            for (int i = 0; i <= lastLine; i++) {
                assertEquals(declaration[i], new BlockRange(0, lastLine, blockType), BlockFinder.findEnclosingBlock(declaration, i));
            }
            assertTrue(declaration[0], BlockFinder.isInsideBlock(declaration, lastLine - 1));
            assertArrayEquals(declaration[0], new int[] { 1, declaration.length }, BlockFinder.expandSelection(declaration, lastLine, lastLine));
        }
    }

    @Test
    public void findEnclosingBlock_returnValueLikeDsAndEndInSameStatement_isClosed() throws RpgleFormatterException {

        // @formatter:off
        String[][] declarations = {
            { "  dcl-pi *n likeds(a) end-pi;" },
            { "  dcl-pi *n likerec(b) end-pi;" },
            { "  dcl-pi *n likeds(a)", "  end-pi;" },
            { "  dcl-pr q likeds(a) end-pr;" },
            { "  dcl-pr q likerec(b) end-pr;" },
            { "  dcl-pr q likeds(a)", "  end-pr;" }
        };
        // @formatter:on

        for (String[] declaration : declarations) {

            List<String> source = new ArrayList<>();
            source.add("dcl-proc myProc;");
            source.addAll(Arrays.asList(declaration));
            source.add("  x = 'a';");
            source.add("end-proc;");
            String[] lines = source.toArray(new String[source.size()]);

            BlockType blockType = declaration[0].contains("dcl-pi") ? BlockType.DCL_PI : BlockType.DCL_PR;
            assertEquals(declaration[0], new BlockRange(1, declaration.length, blockType), BlockFinder.findEnclosingBlock(lines, 1));

            int lineBehind = declaration.length + 1;
            assertEquals(declaration[0], new BlockRange(0, lines.length - 1, BlockType.DCL_PROC), BlockFinder.findEnclosingBlock(lines, lineBehind));
        }
    }

    // --- DCL-ENUM tests ---

    /**
     * A constant needs DCL-C, if its name is an operation code (ILE RPG
     * Reference 7.6, page 264). It does not end the enumeration.
     */
    @Test
    public void findEnclosingBlock_dclEnum() throws RpgleFormatterException {

        for (String endOfBlock : new String[] { "end-enum;", "end-enum actions;" }) {

            // @formatter:off
            String[] lines = {
                "dcl-enum actions qualified;",
                "  enter 'EN';",
                "  dcl-c leave 'LV';",
                "  cancel 'CN';",
                endOfBlock,
                "dcl-s x char(1);"
            };
            // @formatter:on

            for (int i = 0; i <= 4; i++) {
                assertEquals(lines[i], new BlockRange(0, 4, BlockType.DCL_ENUM), BlockFinder.findEnclosingBlock(lines, i));
                assertArrayEquals(lines[i], new int[] { 1, 5 }, BlockFinder.expandSelection(lines, i + 1, i + 1));
            }
            assertNull(BlockFinder.findEnclosingBlock(lines, 5));
            assertArrayEquals(new int[] { 6, 6 }, BlockFinder.expandSelection(lines, 6, 6));
        }
    }

    // --- nested data structure tests ---

    /**
     * An inner data structure does not end the outer one: the lines behind it
     * belong to the outer data structure.
     */
    @Test
    public void findEnclosingBlock_behindInnerDataStructure_isOuterDataStructure() throws RpgleFormatterException {

        // @formatter:off
        String[] lines = {
            "dcl-ds outer qualified;",
            "  dcl-ds i likeds(a);",
            "  b char(1);",
            "  dcl-ds j len(5) end-ds;",
            "  c char(1);",
            "  dcl-ds k;",
            "    d char(1);",
            "  end-ds k;",
            "  e char(1);",
            "end-ds outer;"
        };
        // @formatter:on

        BlockRange outer = new BlockRange(0, 9, BlockType.DCL_DS);
        for (int i : new int[] { 0, 2, 4, 8, 9 }) {
            assertEquals(lines[i], outer, BlockFinder.findEnclosingBlock(lines, i));
            assertArrayEquals(lines[i], new int[] { 1, 10 }, BlockFinder.expandSelection(lines, i + 1, i + 1));
        }

        assertEquals(new BlockRange(1, 1, BlockType.DCL_DS), BlockFinder.findEnclosingBlock(lines, 1));
        assertEquals(new BlockRange(3, 3, BlockType.DCL_DS), BlockFinder.findEnclosingBlock(lines, 3));
        assertEquals(new BlockRange(5, 7, BlockType.DCL_DS), BlockFinder.findEnclosingBlock(lines, 6));
    }

    // --- subfield and parameter tests ---

    /**
     * Neither LIKEDS nor a name, that is spelled like an operation code, make a
     * block of a subfield or a parameter.
     */
    @Test
    public void findEnclosingBlock_subfieldsAndParameters_areNoBlocks() throws RpgleFormatterException {

        // @formatter:off
        String[][] declarations = {
            { "dcl-ds d qualified;", "  b likeds(a);", "  dcl-subf select char(1);", "  c char(1);", "end-ds;" },
            { "dcl-pr p;", "  b likeds(a);", "  dcl-parm select char(1);", "  c char(1);", "end-pr;" },
            { "dcl-pi *n;", "  b likeds(a);", "  dcl-parm select char(1);", "  c char(1);", "end-pi;" }
        };
        // @formatter:on
        BlockType[] blockTypes = { BlockType.DCL_DS, BlockType.DCL_PR, BlockType.DCL_PI };

        for (int d = 0; d < declarations.length; d++) {
            String[] lines = declarations[d];
            for (int i = 0; i < lines.length; i++) {
                assertEquals(lines[0] + lines[i], new BlockRange(0, 4, blockTypes[d]), BlockFinder.findEnclosingBlock(lines, i));
                assertArrayEquals(lines[0] + lines[i], new int[] { 1, 5 }, BlockFinder.expandSelection(lines, i + 1, i + 1));
            }
        }
    }
}
