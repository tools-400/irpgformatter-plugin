/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.statement;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;

/**
 * Block structure of a conditional group (<code>/IF</code> ...
 * <code>/ELSEIF</code> ... <code>/ELSE</code> ... <code>/ENDIF</code>).
 * <p>
 * The compiler reads only one branch of the group, therefore each branch starts
 * with the blocks that are open at the <code>/IF</code> directive. After the
 * <code>/ENDIF</code> directive the ways through the branches, that end with
 * the same blocks, are one way again.
 * </p>
 */
class ConditionalGroup {

    /**
     * Limits the ways, if the branches of many groups end with different
     * blocks. The formatter continues with those through the first branches.
     */
    private static final int MAX_PATHS = 8;

    private final CollectedStatement ifDirective;
    private final CompilePath pathAtIf;
    private final List<CollectedStatement> conditions;
    private final List<CompilePath> pathsThroughBranches;
    private List<CompilePath> skippingPaths;
    private CollectedStatement endIfDirective;

    /**
     * Starts a conditional group at an <code>/IF</code> directive.
     *
     * @param ifDirective the <code>/IF</code> directive
     * @param paths the ways of the compiler to the <code>/IF</code> directive
     */
    ConditionalGroup(CollectedStatement ifDirective, List<CompilePath> paths) {
        for (int i = 0; i < paths.size(); i++) {
            paths.get(i).enterGroup(i);
        }

        this.ifDirective = ifDirective;
        this.pathAtIf = new CompilePath(paths.get(0));
        this.conditions = new ArrayList<>();
        this.pathsThroughBranches = new ArrayList<>();
        this.skippingPaths = paths;
    }

    /**
     * Returns the <code>/IF</code> directive of the group.
     */
    CollectedStatement getIfDirective() {
        return ifDirective;
    }

    /**
     * Starts a branch with the ways, that skipped the branches in front of it
     * and on which its condition can be true.
     *
     * @param directive the directive, that starts the branch
     * @param isElse <code>true</code> for an <code>/ELSE</code> directive
     * @return the ways into the branch, at least one
     */
    List<CompilePath> startBranch(CollectedStatement directive, boolean isElse) {

        List<CompilePath> branchPaths = new ArrayList<>();
        List<CompilePath> nextSkippingPaths = new ArrayList<>();
        for (CompilePath path : skippingPaths) {
            Boolean condition = isElse ? Boolean.TRUE : path.getDefinedNames().getValue(directive.getStatement());
            if (condition == null) {
                CompilePath branchPath = new CompilePath(path);
                branchPath.getDefinedNames().setValue(directive.getStatement(), true);
                branchPaths.add(branchPath);
                path.getDefinedNames().setValue(directive.getStatement(), false);
                nextSkippingPaths.add(path);
            } else {
                path.getDefinedNames().setValue(directive.getStatement(), condition);
                (condition ? branchPaths : nextSkippingPaths).add(path);
            }
        }
        skippingPaths = nextSkippingPaths;

        if (branchPaths.isEmpty()) {
            branchPaths.add(createUnreachablePath(directive, isElse));
        }
        if (!isElse) {
            conditions.add(directive);
        }

        return branchPaths;
    }

    /**
     * Creates the way into a branch, that the compiler never reads, but that is
     * formatted, too. The conditions have the values, with which it would be
     * read, so that the groups within it belong together.
     */
    private CompilePath createUnreachablePath(CollectedStatement directive, boolean isElse) {

        CompilePath unreachablePath = new CompilePath(pathAtIf);
        unreachablePath.setEnded();
        for (CollectedStatement condition : conditions) {
            unreachablePath.getDefinedNames().setValue(condition.getStatement(), false);
        }
        if (!isElse) {
            unreachablePath.getDefinedNames().setValue(directive.getStatement(), true);
        }

        return unreachablePath;
    }

    /**
     * Ends the current branch at an <code>/ELSEIF</code>, <code>/ELSE</code> or
     * <code>/ENDIF</code> directive.
     *
     * @param paths the ways through the branch
     */
    void endBranch(List<CompilePath> paths) {
        pathsThroughBranches.addAll(paths);
    }

    /**
     * Ends the group at the <code>/ENDIF</code> directive, after its last
     * branch was ended.
     *
     * @param endIfDirective the <code>/ENDIF</code> directive
     * @return the ways behind the group, more than one, if the branches end
     *         with different blocks
     */
    List<CompilePath> end(CollectedStatement endIfDirective) throws RpgleFormatterException {

        this.endIfDirective = endIfDirective;

        List<CompilePath> paths = new ArrayList<>(pathsThroughBranches);
        for (CompilePath path : skippingPaths) {
            if (!isAlternativeMissing(path)) {
                paths.add(path);
            }
        }

        if (paths.stream().anyMatch(path -> !path.isEnded())) {
            paths.removeIf(CompilePath::isEnded);
        }

        // The first way in front of the group is the first one behind it, too,
        // whatever branch it takes: it has the indentation of the statements.
        paths.sort(Comparator.comparingInt(CompilePath::getPosition));

        List<CompilePath> pathsAtEnd = mergePaths(paths);
        for (CompilePath path : pathsAtEnd) {
            path.leaveGroup();
            if (pathsAtEnd.size() == 1) {
                path.setUnbalancedGroup(null);
            } else if (path.getUnbalancedGroup() == null) {
                path.setUnbalancedGroup(this);
            }
        }

        return pathsAtEnd;
    }

    /**
     * Returns <code>true</code> for a way, that skips all branches, if they are
     * alternatives, such as the headers of a block: one of them is needed,
     * although the group has no <code>/ELSE</code>.
     */
    private boolean isAlternativeMissing(CompilePath skippingPath) throws RpgleFormatterException {

        CompilePath alternative = null;
        int numAlternatives = 0;
        for (CompilePath path : pathsThroughBranches) {
            if (path.getPosition() != skippingPath.getPosition() || path.isEnded() != skippingPath.isEnded()) {
                continue;
            }
            if (alternative != null && !alternative.hasSameBlocks(path)) {
                return false;
            }
            alternative = path;
            numAlternatives++;
        }

        return numAlternatives > 1 && !alternative.hasSameBlocks(skippingPath);
    }

    private static List<CompilePath> mergePaths(List<CompilePath> paths) throws RpgleFormatterException {

        List<CompilePath> mergedPaths = new ArrayList<>();
        for (CompilePath path : paths) {
            CompilePath samePath = findPathWithSameBlocks(mergedPaths, path);
            if (samePath != null) {
                samePath.merge(path);
            } else if (mergedPaths.size() < MAX_PATHS) {
                mergedPaths.add(path);
            }
        }

        return mergedPaths;
    }

    private static CompilePath findPathWithSameBlocks(List<CompilePath> paths, CompilePath path) throws RpgleFormatterException {

        for (CompilePath otherPath : paths) {
            if (otherPath.hasSameBlocks(path)) {
                return otherPath;
            }
        }

        return null;
    }

    /**
     * Lets the <code>/ENDIF</code> directive refer to the <code>/IF</code>
     * directive, because the source cannot be compiled on each way through the
     * group, see {@link CollectedStatement#getUnbalancedIfDirective()}.
     */
    void setUnbalanced() {
        endIfDirective.setUnbalancedIfDirective(ifDirective);
    }
}
