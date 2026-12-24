/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.statement;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Stack;

import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.parser.DirectiveType;
import de.tools400.lpex.irpgformatter.parser.StatementType;

/**
 * The ways of the compiler through the conditional groups of a source.
 * <p>
 * There is only one way, as long as the branches of each group end with the
 * same blocks. Otherwise each way has its own open blocks behind the group,
 * until another group closes the difference, such as <code>END-PR</code> and
 * <code>END-PI</code> in the branches of a second group with the same
 * condition. The first way decides the indentation of the statements.
 * </p>
 */
class CompilePaths {

    private final Stack<ConditionalGroup> groups;
    private List<CompilePath> paths;

    CompilePaths() {
        this.groups = new Stack<>();
        this.paths = new ArrayList<>();
        this.paths.add(new CompilePath());
    }

    /**
     * Returns the open blocks of the first way, <code>null</code> at the
     * bottom.
     */
    Stack<CollectedStatement> getParents() {
        return paths.get(0).getParents();
    }

    /**
     * Returns the open blocks of the other ways, that differ from those of the
     * first way.
     */
    List<Stack<CollectedStatement>> getOtherParents() {

        List<Stack<CollectedStatement>> otherParents = new ArrayList<>();
        for (CompilePath path : paths.subList(1, paths.size())) {
            otherParents.add(path.getParents());
        }

        return otherParents;
    }

    boolean isInsideGroup() {
        return !groups.isEmpty();
    }

    /**
     * Drops the ways, on which a statement ends a block, that is not open, if
     * there is a way, on which it is: the source cannot be compiled on them.
     * The first way is kept, because the statements in front of this one have
     * its indentation.
     *
     * @param type the type of the next statement
     */
    void dropUnfittingPaths(StatementType type) throws RpgleFormatterException {

        if (paths.size() == 1 || !type.isEndOfBlock()) {
            return;
        }

        List<CompilePath> unfittingPaths = new ArrayList<>();
        for (CompilePath path : paths) {
            if (!path.isFitting(type)) {
                unfittingPaths.add(path);
            }
        }

        if (unfittingPaths.size() == paths.size()) {
            return;
        }

        for (CompilePath path : unfittingPaths) {
            setUnbalanced(path);
            if (path != paths.get(0)) {
                paths.remove(path);
            }
        }
    }

    /**
     * Follows a compiler directive: a branch of a conditional group starts with
     * the blocks, that are open at its <code>/IF</code> directive. All
     * directives of a group get the indent level of the <code>/IF</code>
     * directive. Directives without a matching <code>/IF</code> directive are
     * ignored.
     */
    void nestDirective(CollectedStatement directive, DirectiveType directiveType) throws RpgleFormatterException {

        switch (directiveType) {
        case IF:
            groups.push(new ConditionalGroup(directive, paths));
            paths = groups.peek().startBranch(directive, false);
            break;
        case ELSEIF:
        case ELSE:
            if (isInsideGroup()) {
                ConditionalGroup group = groups.peek();
                group.endBranch(paths);
                paths = group.startBranch(directive, directiveType == DirectiveType.ELSE);
                indentLikeIf(directive, group);
            }
            break;
        case ENDIF:
            if (isInsideGroup()) {
                ConditionalGroup group = groups.pop();
                group.endBranch(paths);
                paths = group.end(directive);
                indentLikeIf(directive, group);
            }
            break;
        case EOF:
            for (CompilePath path : paths) {
                path.setEnded();
            }
            break;
        default:
            for (CompilePath path : paths) {
                path.getDefinedNames().readDirective(directive.getStatement());
            }
            break;
        }
    }

    /**
     * Ends the ways at the end of the source. The first way remains, its open
     * blocks are errors.
     */
    void end() throws RpgleFormatterException {

        for (Iterator<CompilePath> iterator = paths.subList(1, paths.size()).iterator(); iterator.hasNext();) {
            CompilePath path = iterator.next();
            if (path.hasOpenDeclaration()) {
                setUnbalanced(path);
            }
            iterator.remove();
        }
    }

    private static void indentLikeIf(CollectedStatement directive, ConditionalGroup group) {
        directive.setIndentLevel(group.getIfDirective().getIndentLevel());
        directive.setSelectDepth(group.getIfDirective().getSelectDepth());
    }

    private static void setUnbalanced(CompilePath path) {
        if (path.getUnbalancedGroup() != null) {
            path.getUnbalancedGroup().setUnbalanced();
        }
    }
}
