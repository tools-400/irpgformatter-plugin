/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.parser;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Stack;

/**
 * Shows a source with conditional groups (<code>/IF</code> ...
 * <code>/ENDIF</code>) like the compiler reads it: only one branch of each
 * group. The lines of the other branches and the directives of the groups are
 * blank, so that the line numbers stay the same.
 * <p>
 * Lines are counted from 0. The lines of a source without conditional groups
 * stay as they are.
 * </p>
 */
public final class ConditionalBranches {

    private static final int START_OF_SOURCE = -1;

    private final String[] lines;
    private final List<Branch> branches;
    private final Branch[] branchOfLine;
    private final Map<Branch, Selection> selectionsOfBranches;

    /**
     * @param lines - the lines of the source
     */
    public ConditionalBranches(String[] lines) {
        this.lines = lines;
        this.branches = new ArrayList<>();
        this.branchOfLine = new Branch[lines.length];
        this.selectionsOfBranches = new HashMap<>();
        findBranches();
    }

    /**
     * Selects the branch, that contains the line. For the other groups, that is
     * the branch, whose condition matches, or the first one.
     */
    public Selection select(int line) {
        return selectionsOfBranches.computeIfAbsent(branchOfLine[line], branch -> select(branch, new HashMap<>()));
    }

    /**
     * Selects each of the other branches of the groups, in which a block either
     * starts or ends, such as the alternative headers of a prototype. For the
     * other groups, that is the same branch as before, unless its condition
     * does not match.
     */
    public List<Selection> selectAlternatives(Selection selection, int startLine, int endLine) {

        List<Selection> alternatives = new ArrayList<>();
        for (Branch branch : branches) {
            Group group = branch.group;
            if (group.contains(startLine) != group.contains(endLine) && !branch.contains(startLine) && !branch.contains(endLine)) {
                alternatives.add(select(branch, selection.branches));
            }
        }

        return alternatives;
    }

    /**
     * Returns the first line of a block behind its alternative headers: its
     * start or the end of the group, in which it starts.
     */
    public int getFirstCommonLine(int startLine, int endLine) {

        int line = startLine;
        for (Branch branch : branches) {
            Group group = branch.group;
            if (group.contains(startLine) && !group.contains(endLine)) {
                line = Math.max(line, group.endLine);
            }
        }

        return line;
    }

    /**
     * Returns the last line of a block in front of its alternative ends: its
     * end or the start of the group, in which it ends.
     */
    public int getLastCommonLine(int startLine, int endLine) {

        int line = endLine;
        for (Branch branch : branches) {
            Group group = branch.group;
            if (group.contains(endLine) && !group.contains(startLine)) {
                line = Math.min(line, group.startLine);
            }
        }

        return line;
    }

    private void findBranches() {

        Stack<Branch> openBranches = new Stack<>();
        for (int i = 0; i < lines.length; i++) {

            branchOfLine[i] = openBranches.isEmpty() ? null : openBranches.peek();

            DirectiveType directiveType = getDirectiveType(lines[i]);
            switch (directiveType) {
            case IF:
                openBranches.push(new Branch(new Group(i, branchOfLine[i]), i));
                branches.add(openBranches.peek());
                break;
            case ELSEIF:
            case ELSE:
            case ENDIF:
                if (!openBranches.isEmpty()) {
                    Branch branch = openBranches.pop();
                    branch.endLine = i;
                    branch.group.endLine = i;
                    branchOfLine[i] = branch.group.parent;
                    if (directiveType != DirectiveType.ENDIF) {
                        openBranches.push(new Branch(branch.group, i));
                        branches.add(openBranches.peek());
                        branch.group.hasElse = directiveType == DirectiveType.ELSE;
                    } else if (!branch.group.hasElse) {
                        // All branches can be skipped: an empty one for this
                        Branch emptyBranch = new Branch(branch.group, i);
                        emptyBranch.endLine = i;
                        branches.add(emptyBranch);
                    }
                }
                break;
            case EOF:
                if (!openBranches.isEmpty()) {
                    openBranches.peek().hasEof = true;
                }
                break;
            default:
                break;
            }
        }
    }

    /**
     * Reads the source like the compiler.
     *
     * @param selectedBranch - the branch, that has to be read, or
     *        <code>null</code>
     * @param preferredBranches - the branches, that are read, if their
     *        condition is not known
     */
    private Selection select(Branch selectedBranch, Map<Group, Branch> preferredBranches) {

        if (branches.isEmpty()) {
            return new Selection(lines, new HashMap<>());
        }

        DefinedNames names = new DefinedNames();
        Map<Group, Branch> selectedBranches = new HashMap<>();
        for (Branch branch = selectedBranch; branch != null; branch = branch.group.parent) {
            selectedBranches.put(branch.group, branch);
        }

        List<Assumption> assumptions = createAssumptions(selectedBranch, selectedBranches);
        assumeConditions(assumptions, names, START_OF_SOURCE);

        String[] result = new String[lines.length];
        for (int i = 0; i < lines.length; i++) {

            result[i] = ""; //$NON-NLS-1$
            if (isRead(branchOfLine[i], selectedBranches)) {
                result[i] = readLine(i, selectedBranches, preferredBranches, names);
            }
            assumeConditions(assumptions, names, i);
        }

        return new Selection(result, selectedBranches);
    }

    /**
     * Reads a line: selects the branch of a group, that starts in it, or
     * follows another directive.
     *
     * @return the line or a blank line for a directive of a group
     */
    private String readLine(int line, Map<Group, Branch> selectedBranches, Map<Group, Branch> preferredBranches, DefinedNames names) {

        switch (getDirectiveType(lines[line])) {
        case IF:
            Group group = getGroup(line);
            if (!selectedBranches.containsKey(group)) {
                selectedBranches.put(group, selectBranch(group, preferredBranches.get(group), names));
            }
            return ""; //$NON-NLS-1$
        case ELSEIF:
        case ELSE:
        case ENDIF:
            return ""; //$NON-NLS-1$
        case OTHER:
            names.readDirective(lines[line]);
            return lines[line];
        default:
            return lines[line];
        }
    }

    /**
     * Returns the conditions, with which the selected branch and those around
     * it are read. The groups in front of them must match. A condition holds
     * behind the last definition of its name in front of the branch. If the
     * conditions contradict each other, the outer one holds.
     */
    private List<Assumption> createAssumptions(Branch selectedBranch, Map<Group, Branch> selectedBranches) {

        List<Assumption> assumptions = new ArrayList<>();
        for (Branch outerBranch = selectedBranch; outerBranch != null; outerBranch = outerBranch.group.parent) {
            for (Branch branch : outerBranch.group.branches) {
                String directive = lines[branch.startLine];
                int line = findLastDefinition(directive, outerBranch.group.startLine, selectedBranches);
                assumptions.add(new Assumption(line, directive, branch == outerBranch));
                if (branch == outerBranch) {
                    break;
                }
            }
        }

        return assumptions;
    }

    /**
     * Returns the last line in front of a group, that defines the name of the
     * condition. Lines, that are not read together with the selected branches,
     * are ignored.
     */
    private int findLastDefinition(String conditionDirective, int endLine, Map<Group, Branch> selectedBranches) {

        for (int i = endLine - 1; i >= 0; i--) {
            if (getDirectiveType(lines[i]) == DirectiveType.OTHER && DefinedNames.isDefinitionOf(lines[i], conditionDirective)
                && !isSkipped(branchOfLine[i], selectedBranches)) {
                return i;
            }
        }

        return START_OF_SOURCE;
    }

    /**
     * Returns <code>true</code>, if another branch of a group around the line
     * is selected.
     */
    private static boolean isSkipped(Branch branchOfLine, Map<Group, Branch> selectedBranches) {

        for (Branch branch = branchOfLine; branch != null; branch = branch.group.parent) {
            Branch selectedBranch = selectedBranches.get(branch.group);
            if (selectedBranch != null && selectedBranch != branch) {
                return true;
            }
        }

        return false;
    }

    private static void assumeConditions(List<Assumption> assumptions, DefinedNames names, int line) {

        for (Assumption assumption : assumptions) {
            if (assumption.line == line) {
                names.setValue(assumption.directive, assumption.value);
            }
        }
    }

    private static boolean isRead(Branch branch, Map<Group, Branch> selectedBranches) {
        // The branches around it are read, too, otherwise its group would not
        // have a selected branch.
        return branch == null || selectedBranches.get(branch.group) == branch;
    }

    private Group getGroup(int startLine) {

        for (Branch branch : branches) {
            if (branch.startLine == startLine) {
                return branch.group;
            }
        }

        throw new IllegalArgumentException("No group on line " + startLine); //$NON-NLS-1$
    }

    /**
     * Returns the first branch, whose condition is true. If the condition of
     * the preferred branch is not known, it is true and those in front of it
     * are false. Without a preferred branch, a condition, that is not known, is
     * true except for a branch with an <code>/EOF</code> directive, such as an
     * include guard, because the source ends there.
     */
    private Branch selectBranch(Group group, Branch preferredBranch, DefinedNames names) {

        boolean isPreferredBranchAhead = preferredBranch != null && !Boolean.FALSE.equals(names.getValue(lines[preferredBranch.startLine]));
        for (Branch branch : group.branches) {
            String directive = lines[branch.startLine];
            Boolean condition = names.getValue(directive);
            if (condition == null) {
                condition = isPreferredBranchAhead ? branch == preferredBranch : isWithoutCondition(branch) || !branch.hasEof;
            }
            names.setValue(directive, condition);
            if (condition) {
                return branch;
            }
        }

        return null;
    }

    /**
     * Returns <code>true</code> for an <code>/ELSE</code> branch and for the
     * empty branch, that skips the group.
     */
    private boolean isWithoutCondition(Branch branch) {

        DirectiveType directiveType = getDirectiveType(lines[branch.startLine]);

        return directiveType == DirectiveType.ELSE || directiveType == DirectiveType.ENDIF;
    }

    private static DirectiveType getDirectiveType(String line) {
        return line.trim().startsWith("/") ? DirectiveType.of(line) : DirectiveType.NONE; //$NON-NLS-1$
    }

    /**
     * The source with one selected branch of each group.
     */
    public static final class Selection {

        private final String[] lines;
        private final Map<Group, Branch> branches;

        private Selection(String[] lines, Map<Group, Branch> branches) {
            this.lines = lines;
            this.branches = branches;
        }

        /**
         * Returns the lines of the source. Those, that are not read, are blank.
         */
        public String[] getLines() {
            return lines;
        }
    }

    private static final class Group {

        private final int startLine;
        private final Branch parent;
        private final List<Branch> branches = new ArrayList<>();
        private int endLine = Integer.MAX_VALUE;
        private boolean hasElse;

        private Group(int startLine, Branch parent) {
            this.startLine = startLine;
            this.parent = parent;
        }

        /**
         * Returns <code>true</code> for the lines of the branches, but not for
         * the directives of the group.
         */
        private boolean contains(int line) {

            for (Branch branch : branches) {
                if (branch.contains(line)) {
                    return true;
                }
            }

            return false;
        }
    }

    private static final class Branch {

        private final Group group;
        private final int startLine;
        private int endLine = Integer.MAX_VALUE;
        private boolean hasEof;

        private Branch(Group group, int startLine) {
            this.group = group;
            this.startLine = startLine;
            group.branches.add(this);
        }

        private boolean contains(int line) {
            return startLine < line && line < endLine;
        }
    }

    /**
     * The value of a condition, that holds behind a line.
     */
    private static final class Assumption {

        private final int line;
        private final String directive;
        private final boolean value;

        private Assumption(int line, String directive, boolean value) {
            this.line = line;
            this.directive = directive;
            this.value = value;
        }
    }
}
