/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials 
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.parser;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

import com.ibm.lpex.core.LpexView;

import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.statement.CollectedStatement;
import de.tools400.lpex.irpgformatter.statement.ContinuationHandler;
import de.tools400.lpex.irpgformatter.utils.LpexViewUtils;

/**
 * Utility class for finding declaration block boundaries (DCL-DS/END-DS,
 * DCL-PROC/END-PROC, DCL-PR/END-PR, DCL-PI/END-PI, DCL-ENUM/END-ENUM).
 */
public final class BlockFinder {

    private BlockFinder() {
        // Utility class
    }

    /**
     * Represents a block type with its start and end patterns.
     */
    public enum BlockType {
        DCL_DS (StatementType.DCL_DS, StatementType.END_DS),
        DCL_PROC (StatementType.DCL_PROC, StatementType.END_PROC),
        DCL_PR (StatementType.DCL_PR, StatementType.END_PR),
        DCL_PI (StatementType.DCL_PI, StatementType.END_PI),
        DCL_ENUM (StatementType.DCL_ENUM, StatementType.END_ENUM);

        private final StatementType startPattern;
        private final StatementType endPattern;

        BlockType(StatementType startPattern, StatementType endPattern) {
            this.startPattern = startPattern;
            this.endPattern = endPattern;
        }

        public Pattern getStartPattern() {
            return startPattern.pattern();
        }

        public Pattern getEndPattern() {
            return endPattern.pattern();
        }
    }

    /**
     * Represents a block range with start and end line indices.
     */
    public static class BlockRange {
        private final int startLine;
        private final int endLine;
        private final BlockType blockType;

        public BlockRange(int startLine, int endLine, BlockType blockType) {
            this.startLine = startLine;
            this.endLine = endLine;
            this.blockType = blockType;
        }

        public int getStartLine() {
            return startLine;
        }

        public int getEndLine() {
            return endLine;
        }

        public BlockType getBlockType() {
            return blockType;
        }

        @Override
        public int hashCode() {
            return Objects.hash(blockType, endLine, startLine);
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (obj == null) return false;
            if (getClass() != obj.getClass()) return false;
            BlockRange other = (BlockRange)obj;
            return blockType == other.blockType && endLine == other.endLine && startLine == other.startLine;
        }

        @Override
        public String toString() {
            return blockType.name() + ": " + startLine + " -> " + endLine;
        }
    }

    /**
     * Finds the start of a declaration block by searching backwards from the
     * given line. 'fromLine' must be inside a block.
     *
     * @param lines the source lines (0-based array)
     * @param fromLine the line index to start searching from (0-based)
     * @return the line index of the block start, or -1 if not found
     * @throws RpgleFormatterException
     */
    public static int findBlockStart(String[] lines, int fromLine) throws RpgleFormatterException {

        int nestingLevel;
        if (isBlockStart(lines[fromLine])) {
            return fromLine;
        } else if (isBlockEnd(lines[fromLine])) {
            nestingLevel = 0;
        } else {
            // Assume we are in a block
            nestingLevel = 1;
        }

        for (int i = fromLine; i >= 0; i--) {
            String line = lines[i];

            // Check for end statements (increase nesting when going backwards)
            if (isBlockEnd(line)) {
                nestingLevel++;
            }
            // Check for start statements
            else if (isBlockStart(line)) {
                // A closed declaration does not enclose the lines, that follow
                // it. But if END-* has a line of its own, it was counted.
                int lastLine = findEndOfClosedDeclaration(lines, i);
                if (lastLine < 0 || containsBlockEnd(lines, i + 1, Math.min(lastLine, fromLine))) {
                    nestingLevel--;
                    if (nestingLevel == 0) {
                        return i;
                    }
                }
            }
        }
        return -1;
    }

    /**
     * Finds the end of a declaration block by searching forwards from the given
     * line. 'fromLine' must be inside a block.
     *
     * @param lines the source lines (0-based array)
     * @param fromLine the line index to start searching from (0-based)
     * @return the line index of the block end, or -1 if not found
     * @throws RpgleFormatterException
     */
    public static int findBlockEnd(String[] lines, int fromLine) throws RpgleFormatterException {

        int nestingLevel;
        if (isBlockEnd(lines[fromLine])) {
            return fromLine;
        } else if (isBlockStart(lines[fromLine])) {
            nestingLevel = 0;
        } else {
            // Assume we are in a block
            nestingLevel = 1;
        }

        for (int i = fromLine; i < lines.length; i++) {
            String line = lines[i];

            // Check for start statements (increase nesting when going forwards)
            if (isBlockStart(line)) {
                int lastLine = findEndOfClosedDeclaration(lines, i);
                if (lastLine < 0) {
                    nestingLevel++;
                } else if (nestingLevel == 0) {
                    return lastLine;
                } else {
                    // END-* can have a line of its own
                    i = lastLine;
                }
            }
            // Check for end statements
            else if (isBlockEnd(line)) {
                nestingLevel--;
                if (nestingLevel == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    /**
     * Returns the last line of a declaration, that is closed in the same
     * statement, e.g. with <code>LIKEDS</code> or <code>END-PR</code>. The
     * keyword can be in a continued line.
     *
     * @param lines the source lines (0-based array)
     * @param startLine the line index of the block start (0-based)
     * @return the line index of the last line of the declaration, or -1 if it
     *         opens a block or is not complete
     * @throws RpgleFormatterException
     */
    private static int findEndOfClosedDeclaration(String[] lines, int startLine) throws RpgleFormatterException {

        CollectedStatement statement = new CollectedStatement();
        for (int i = startLine; i < lines.length && !statement.isComplete(); i++) {
            statement.add(lines[i]);
        }

        // An incomplete statement can reach to the end of the source, e.g.
        // because of a missing quote. It would take too long to tokenize it.
        if (statement.isComplete() && StatementIdentifier.isSingleLineStatement(statement.getStatement())) {
            return startLine + statement.numLines() - 1;
        }

        return -1;
    }

    /**
     * Checks if one of the lines is a block end statement.
     */
    private static boolean containsBlockEnd(String[] lines, int firstLine, int lastLine) {

        for (int i = firstLine; i <= lastLine; i++) {
            if (isBlockEnd(lines[i])) {
                return true;
            }
        }

        return false;
    }

    /**
     * Finds the enclosing block for a given line that appears to be inside a
     * block (e.g., a subfield definition).
     *
     * @param lines the source lines (0-based array)
     * @param lineIndex the line index to find the enclosing block for (0-based)
     * @return the BlockRange, or null if not inside a block
     * @throws RpgleFormatterException
     */
    public static BlockRange findEnclosingBlock(String[] lines, int lineIndex) throws RpgleFormatterException {

        int startLine = findBlockStart(lines, lineIndex);
        if (startLine < 0) {
            return null;
        }

        int endLine = findBlockEnd(lines, startLine);
        if (endLine < 0) {
            return null;
        }

        BlockType blockType = getBlockType(lines[startLine]);

        return new BlockRange(startLine, endLine, blockType);
    }

    /**
     * Checks if a line is a block start statement (DCL-DS, DCL-PROC, DCL-PR,
     * DCL-PI, DCL-ENUM).
     */
    private static boolean isBlockStart(String line) {

        if (line == null) {
            return false;
        }

        for (BlockType type : BlockType.values()) {
            if (type.getStartPattern().matcher(line).find()) {
                return true;
            }
        }

        return false;
    }

    /**
     * Checks if a line is a block end statement (END-DS, END-PROC, END-PR,
     * END-PI, END-ENUM).
     */
    private static boolean isBlockEnd(String line) {
        if (line == null) {
            return false;
        }
        for (BlockType type : BlockType.values()) {
            if (type.getEndPattern().matcher(line).find()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Gets the block type for a block start line.
     */
    private static BlockType getBlockType(String line) {

        if (line == null) {
            return null;
        }
        for (BlockType type : BlockType.values()) {
            if (type.getStartPattern().matcher(line).find()) {
                return type;
            }
        }

        return null;
    }

    /**
     * Checks if a line is inside a block (between start and end, exclusive).
     *
     * @param lines the source lines (0-based array)
     * @param lineIndex the line index to check (0-based)
     * @return true if the line is inside a block
     * @throws RpgleFormatterException
     */
    public static boolean isInsideBlock(String[] lines, int lineIndex) throws RpgleFormatterException {
        return findBlockAround(lines, lineIndex) != null;
    }

    /**
     * Returns the block, whose start and end are in front of and behind the
     * given line.
     *
     * @return the block, or null if the line is not inside a block
     */
    private static BlockRange findBlockAround(String[] lines, int lineIndex) throws RpgleFormatterException {

        BlockRange block = findEnclosingBlock(lines, lineIndex);
        if (block != null && lineIndex > block.getStartLine() && lineIndex < block.getEndLine()) {
            return block;
        }

        return null;
    }

    /**
     * Returns the block of the line together with its alternative headers and
     * ends in the other branches of the conditional groups. If the lines
     * between them contained a part of an outer block, only the nearest start
     * of the block belongs to it.
     *
     * @return the block, or null if the line does not belong to a block
     */
    private static BlockRange findBlockAround(ConditionalBranches branches, int lineIndex) throws RpgleFormatterException {

        ConditionalBranches.Selection selection = branches.select(lineIndex);
        BlockRange block = findEnclosingBlock(selection.getLines(), lineIndex);
        if (block == null || lineIndex < block.getStartLine() || lineIndex > block.getEndLine()) {
            return null;
        }

        BlockRange wholeBlock = block;
        BlockRange nearestBlock = block;
        boolean hasOuterBlock = false;

        // An alternative can have alternatives of its own in nested groups
        List<BlockRange> blocks = new ArrayList<>();
        List<ConditionalBranches.Selection> selections = new ArrayList<>();
        blocks.add(block);
        selections.add(selection);
        for (int i = 0; i < blocks.size(); i++) {
            BlockRange currentBlock = blocks.get(i);
            String[] currentLines = selections.get(i).getLines();
            int startLine = currentBlock.getStartLine();
            int endLine = currentBlock.getEndLine();
            int[] commonLines = { branches.getLastCommonLine(startLine, endLine), branches.getFirstCommonLine(startLine, endLine) };
            for (ConditionalBranches.Selection otherSelection : branches.selectAlternatives(selections.get(i), startLine, endLine)) {
                String[] otherLines = otherSelection.getLines();
                BlockRange alternative = findAlternative(currentLines, currentBlock, otherLines, commonLines);
                if (alternative == null || !hasNewStartOrEnd(blocks, alternative)) {
                    continue;
                }
                blocks.add(alternative);
                selections.add(otherSelection);
                if (hasOuterBlockBetween(currentLines, currentBlock, alternative) || hasOuterBlockBetween(otherLines, alternative, currentBlock)) {
                    hasOuterBlock = true;
                    if (alternative.getStartLine() > nearestBlock.getStartLine() && alternative.getStartLine() <= lineIndex) {
                        nearestBlock = alternative;
                    }
                } else {
                    wholeBlock = new BlockRange(Math.min(wholeBlock.getStartLine(), alternative.getStartLine()),
                        Math.max(wholeBlock.getEndLine(), alternative.getEndLine()), block.getBlockType());
                }
            }
        }

        return hasOuterBlock ? nearestBlock : wholeBlock;
    }

    /**
     * Returns the block in other branches, that is an alternative of the block.
     *
     * @param lines the lines, that the compiler reads together with the block
     * @param otherLines the lines, that the compiler reads with the other
     *        branches
     * @param commonLines the lines, of which one is within the alternative
     * @return the alternative, or null if there is none
     */
    private static BlockRange findAlternative(String[] lines, BlockRange block, String[] otherLines, int[] commonLines)
        throws RpgleFormatterException {

        for (int commonLine : commonLines) {
            BlockRange alternative = findEnclosingBlock(otherLines, commonLine);
            if (alternative != null && hasMatchingEnd(otherLines, alternative) && !isOuterBlock(lines, block, alternative)
                && !isInnerBlock(otherLines, block, alternative)) {
                return alternative;
            }
        }

        return null;
    }

    /**
     * Returns <code>false</code>, if the block ends with the end of another
     * type, because its own end is not read in these lines.
     */
    private static boolean hasMatchingEnd(String[] lines, BlockRange block) {
        return block.getBlockType().getEndPattern().matcher(lines[block.getEndLine()]).find();
    }

    private static boolean hasNewStartOrEnd(List<BlockRange> blocks, BlockRange block) {
        return blocks.stream().noneMatch(otherBlock -> otherBlock.getStartLine() == block.getStartLine())
            || blocks.stream().noneMatch(otherBlock -> otherBlock.getEndLine() == block.getEndLine());
    }

    /**
     * Returns <code>true</code>, if the compiler reads the start of the other
     * block together with the block. Then it is no alternative, but encloses
     * the block, such as the procedure around a prototype.
     *
     * @param lines the lines, that the compiler reads together with the block
     */
    private static boolean isOuterBlock(String[] lines, BlockRange block, BlockRange otherBlock) {
        return otherBlock.getStartLine() != block.getStartLine() && isBlockStart(lines[otherBlock.getStartLine()]);
    }

    /**
     * Returns <code>true</code>, if the compiler reads the start of the block
     * together with the other block, that starts in front of it. Then the other
     * block encloses it, too, e.g. one of the alternative headers of the
     * procedure around it.
     *
     * @param otherLines the lines, that the compiler reads together with the
     *        other block
     */
    private static boolean isInnerBlock(String[] otherLines, BlockRange block, BlockRange otherBlock) {
        return otherBlock.getStartLine() < block.getStartLine() && isBlockStart(otherLines[block.getStartLine()]);
    }

    /**
     * Returns the last line of the block, that starts in the line, with its
     * ends in all branches of the conditional groups.
     *
     * @param lines the source lines (0-based array)
     * @param startLine the line index of the block start (0-based)
     * @return the line index of the end, or -1 if there is none
     * @throws RpgleFormatterException
     */
    public static int findEndOfBlock(String[] lines, int startLine) throws RpgleFormatterException {

        BlockRange block = findBlockAround(new ConditionalBranches(lines), startLine);

        return block == null ? -1 : block.getEndLine();
    }

    /**
     * Returns <code>true</code>, if a block around the given one starts or ends
     * between it and its alternative, such as the <code>DCL-PROC</code> in
     * front of the <code>DCL-PI</code> of the same branch. Then the lines from
     * the one to the other would contain only a part of the outer block.
     *
     * @param lines the lines, that the compiler reads together with the block
     */
    private static boolean hasOuterBlockBetween(String[] lines, BlockRange block, BlockRange alternative) throws RpgleFormatterException {

        for (int i = alternative.getStartLine(); i < block.getStartLine(); i++) {
            if (isBlockStart(lines[i]) && findBlockEnd(lines, i) > block.getEndLine()) {
                return true;
            }
        }

        for (int i = block.getEndLine() + 1; i <= alternative.getEndLine(); i++) {
            if (isBlockEnd(lines[i]) && findBlockStart(lines, i) < block.getStartLine()) {
                return true;
            }
        }

        return false;
    }

    /**
     * Expands a selection to include complete blocks if the selection is inside
     * a block. Parses the source from the beginning to find all blocks.
     * <p>
     * If the selection starts or ends inside a block or contains only its start
     * or end, the selection is expanded to include the entire block. If the
     * selection starts or ends inside a statement, it is expanded to the entire
     * statement. Otherwise the original selection is returned unchanged.
     * </p>
     * <p>
     * The blocks are searched in the lines, that the compiler reads together,
     * see {@link ConditionalBranches}. If a block has alternative headers or
     * ends in the branches of a conditional group, all of them belong to it.
     * </p>
     *
     * @param view the LPEX view containing the source
     * @param selectionStart the first selected line (1-based)
     * @param selectionEnd the last selected line (1-based)
     * @return an int array [startLine, endLine] with 1-based line numbers
     * @throws RpgleFormatterException
     */
    public static int[] expandSelectionToCompleteBlocks(LpexView view, int selectionStart, int selectionEnd) throws RpgleFormatterException {
        return expandSelection(readSourceLines(view), selectionStart, selectionEnd);
    }

    /**
     * Expands a selection of the given source lines, see
     * {@link #expandSelectionToCompleteBlocks(LpexView, int, int)}. It has a
     * name of its own, so that callers without LPEX, e.g. the unit tests, need
     * not resolve the overload with {@link LpexView}.
     *
     * @param lines the lines of the source
     * @param selectionStart the first selected line (1-based)
     * @param selectionEnd the last selected line (1-based)
     * @return an int array [startLine, endLine] with 1-based line numbers
     * @throws RpgleFormatterException
     */
    public static int[] expandSelection(String[] lines, int selectionStart, int selectionEnd) throws RpgleFormatterException {

        // Convert to 0-based indices
        int startIdx = selectionStart - 1;
        int endIdx = selectionEnd - 1;

        ConditionalBranches branches = new ConditionalBranches(lines);

        // Parse from beginning to find blocks
        int expandedStart = startIdx;
        int expandedEnd = endIdx;

        // Check if start line is inside a block
        BlockRange blockOfStart = findBlockAround(branches, startIdx);
        if (blockOfStart != null) {
            expandedStart = blockOfStart.getStartLine();
            expandedEnd = Math.max(expandedEnd, blockOfStart.getEndLine());
        }

        // Check if end line is inside a block
        BlockRange blockOfEnd = findBlockAround(branches, endIdx);
        if (blockOfEnd != null) {
            expandedStart = Math.min(expandedStart, blockOfEnd.getStartLine());
            expandedEnd = Math.max(expandedEnd, blockOfEnd.getEndLine());
        }

        // Check if selection spans partial blocks (starts before block, ends
        // inside)
        for (int i = startIdx; i <= endIdx; i++) {
            if (isBlockStart(lines[i])) {
                BlockRange block = findBlockAround(branches, i);
                if (block != null) {
                    expandedEnd = Math.max(expandedEnd, block.getEndLine());
                    // The blocks within it do not reach behind it
                    i = Math.max(i, block.getEndLine());
                }
            }
        }

        // Check if selection contains the end of a block, that starts in front
        // of it
        for (int i = expandedEnd; i >= expandedStart; i--) {
            if (isBlockEnd(lines[i])) {
                BlockRange block = findBlockAround(branches, i);
                if (block != null) {
                    expandedStart = Math.min(expandedStart, block.getStartLine());
                    // It can have alternative ends behind this one
                    expandedEnd = Math.max(expandedEnd, block.getEndLine());
                    i = Math.min(i, block.getStartLine());
                }
            }
        }

        // Check if the selection starts or ends inside a statement
        for (CollectedStatement statement : collectStatements(lines)) {
            int firstLine = statement.getStartLineNumber() - 1;
            int lastLine = statement.getEndLineNumber() - 1;
            if (firstLine <= expandedStart && expandedStart <= lastLine) {
                expandedStart = firstLine;
            }
            if (firstLine <= expandedEnd && expandedEnd <= lastLine) {
                expandedEnd = lastLine;
            }
        }

        // Convert back to 1-based line numbers
        return new int[] { expandedStart + 1, expandedEnd + 1 };
    }

    /**
     * Returns the statements of the source. A statement, that is not complete
     * at the end of the source, ends with the last line.
     *
     * @return the statements with 1-based line numbers or an empty array, if
     *         they cannot be collected
     */
    private static CollectedStatement[] collectStatements(String[] lines) {

        try {
            return ContinuationHandler.collectStatements(lines, 1);
        } catch (RpgleFormatterException e) {
            // E.g. a block, that is not closed: the formatter reports it.
            return new CollectedStatement[0];
        }
    }

    /**
     * Reads all source lines from an LPEX view, without the show elements.
     *
     * @param view the LPEX view
     * @return array of source lines (0-based)
     */
    private static String[] readSourceLines(LpexView view) {
        List<String> lines = new ArrayList<>();
        int totalLines = LpexViewUtils.getNumLines(view);
        for (int i = 1; i <= totalLines; i++) {
            lines.add(LpexViewUtils.getLineText(view, i));
        }
        return lines.toArray(new String[0]);
    }
}
