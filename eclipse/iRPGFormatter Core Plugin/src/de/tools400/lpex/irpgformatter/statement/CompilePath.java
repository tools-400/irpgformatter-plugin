/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.statement;

import java.util.Stack;

import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.parser.DefinedNames;
import de.tools400.lpex.irpgformatter.parser.StatementType;

/**
 * A way of the compiler through the conditional groups of a source with the
 * blocks, that are open on it.
 */
class CompilePath {

    private final Stack<CollectedStatement> parents;
    private final DefinedNames definedNames;
    private ConditionalGroup unbalancedGroup;
    private final Stack<Integer> positions;
    private final Stack<Boolean> endedStates;

    /**
     * Creates the way at the start of the source.
     */
    CompilePath() {
        this.parents = new Stack<>();
        this.parents.push(null);
        this.definedNames = new DefinedNames();
        this.positions = new Stack<>();
        this.endedStates = new Stack<>();
        this.endedStates.push(false);
    }

    CompilePath(CompilePath path) {
        this.parents = new Stack<>();
        this.parents.addAll(path.parents);
        this.definedNames = new DefinedNames(path.definedNames);
        this.unbalancedGroup = path.unbalancedGroup;
        this.positions = new Stack<>();
        this.positions.addAll(path.positions);
        this.endedStates = new Stack<>();
        this.endedStates.addAll(path.endedStates);
    }

    /**
     * Returns the open blocks, <code>null</code> at the bottom.
     */
    Stack<CollectedStatement> getParents() {
        return parents;
    }

    DefinedNames getDefinedNames() {
        return definedNames;
    }

    /**
     * Returns the group, since which the ways have different open blocks, or
     * <code>null</code>.
     */
    ConditionalGroup getUnbalancedGroup() {
        return unbalancedGroup;
    }

    void setUnbalancedGroup(ConditionalGroup group) {
        this.unbalancedGroup = group;
    }

    /**
     * Enters a conditional group. Within it, the way is not ended, also if the
     * compiler never reads the group.
     *
     * @param position the position of this way among those, that lead to the
     *        group; the ways through its branches have the same position
     */
    void enterGroup(int position) {
        positions.push(position);
        endedStates.push(false);
    }

    void leaveGroup() {

        positions.pop();
        if (endedStates.pop()) {
            setEnded();
        }
    }

    int getPosition() {
        return positions.peek();
    }

    /**
     * Returns <code>true</code>, if the compiler does not get behind the
     * current conditional group on this way, because of an <code>/EOF</code>
     * directive or because it never reads the branch.
     */
    boolean isEnded() {
        return endedStates.peek();
    }

    void setEnded() {
        endedStates.pop();
        endedStates.push(true);
    }

    /**
     * Returns <code>false</code> for the end of a block, that is not the
     * innermost open block of this way.
     */
    boolean isFitting(StatementType type) throws RpgleFormatterException {

        if (!type.isEndOfBlock()) {
            return true;
        }

        CollectedStatement parent = parents.peek();
        return parent != null && parent.getType().getEndOfBlockType() == type;
    }

    /**
     * Returns <code>true</code>, if a declaration block is open.
     */
    boolean hasOpenDeclaration() throws RpgleFormatterException {

        for (CollectedStatement parent : parents) {
            if (parent != null && !parent.getType().isCalculation()) {
                return true;
            }
        }

        return false;
    }

    /**
     * Returns <code>true</code>, if the open blocks of both ways are of the
     * same types, such as the alternative headers of a prototype in the
     * branches of a group.
     */
    boolean hasSameBlocks(CompilePath path) throws RpgleFormatterException {

        if (parents.size() != path.parents.size()) {
            return false;
        }

        for (int i = 0; i < parents.size(); i++) {
            CollectedStatement block = parents.get(i);
            CollectedStatement otherBlock = path.parents.get(i);
            if (block != otherBlock && (block == null || otherBlock == null || block.getType() != otherBlock.getType())) {
                return false;
            }
        }

        return true;
    }

    /**
     * Merges a way with the same open blocks into this one. Its headers of
     * these blocks are alternatives of those of this way.
     */
    void merge(CompilePath path) {

        for (int i = 0; i < parents.size(); i++) {
            if (parents.get(i) != path.parents.get(i)) {
                parents.get(i).addAlternativeHeader(path.parents.get(i));
            }
        }

        definedNames.retainCommon(path.definedNames);
    }
}
