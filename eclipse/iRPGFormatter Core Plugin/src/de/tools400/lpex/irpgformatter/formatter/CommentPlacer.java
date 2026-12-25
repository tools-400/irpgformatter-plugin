/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.formatter;

import java.util.List;

import de.tools400.lpex.irpgformatter.statement.LineComment;
import de.tools400.lpex.irpgformatter.utils.StringUtils;

/**
 * Puts the comments behind the code of declarations and calculations.
 * <p>
 * A comment stays behind its code. If it does not fit there, it is moved to the
 * left and, if that is not enough, continued on the lines below in the same
 * column, like the Java formatter of Eclipse does it. If there is too little
 * room behind the code or if a word is too long, the comment is put in front of
 * the code. A comment, that fits nowhere, keeps its length.
 * </p>
 */
final class CommentPlacer {

    /**
     * The least number of characters from the start of the comment to the end
     * column, with which a comment is continued on the lines below.
     */
    private static final int MINIMUM_ROOM = 20;

    private CommentPlacer() {
        // Utility class
    }

    /**
     * Adds a line of code with its comment.
     *
     * @param results - the lines in front of the line
     * @param line - the line of code with the first line of the comment
     * @param comment - the comment
     * @param indexInFront - the index in the results, at which the comment is
     *        inserted, if it is put in front of the code
     * @param endColumn - the end column
     * @param maxLength - the maximum length of the lines, if the comment does
     *        not fit up to the end column. It is greater than the end column,
     *        if the original line was too long.
     * @return <code>false</code>, if the code or the comment is too long
     */
    static boolean add(List<String> results, String line, LineComment comment, int indexInFront, int endColumn, int maxLength) {

        int column = line.length() - comment.getFirstLine().length();
        String code = StringUtils.trimR(line.substring(0, column));
        if (code.length() > maxLength) {
            return false;
        }

        if (addBehind(results, line, code, column, comment, endColumn)) {
            return true;
        }

        int left = code.length() + 1;
        List<String> wrappedLines = endColumn - left < MINIMUM_ROOM ? null : comment.wrap(endColumn - left);
        if (wrappedLines != null) {
            addLines(results, StringUtils.padR(code, left), left, wrappedLines);
            return true;
        }

        return addInFront(results, code, comment, indexInFront, endColumn) || addBehind(results, line, code, column, comment, maxLength)
            || addInFront(results, code, comment, indexInFront, maxLength);
    }

    /**
     * Adds the code with the comment in its column or as far to the left as
     * necessary.
     *
     * @return <code>false</code>, if there is not enough room
     */
    private static boolean addBehind(List<String> results, String line, String code, int column, LineComment comment, int maxLength) {

        int newColumn = Math.min(column, maxLength - comment.getMaximumLength());
        if (newColumn == column) {
            // Keeps the tabs in front of the comment
            addLines(results, line.substring(0, column), column, comment.getLines());
            return true;
        }

        if (newColumn <= code.length()) {
            return false;
        }

        addLines(results, StringUtils.padR(code, newColumn), newColumn, comment.getLines());

        return true;
    }

    private static void addLines(List<String> results, String code, int column, List<String> comments) {

        results.add(code + comments.get(0));
        for (String comment : comments.subList(1, comments.size())) {
            results.add(StringUtils.spaces(column) + comment);
        }
    }

    /**
     * Adds the code and puts the comment in front of it with its indent.
     *
     * @return <code>false</code>, if there is not enough room or if the comment
     *         would become a directive of the formatter, for example
     */
    private static boolean addInFront(List<String> results, String code, LineComment comment, int index, int maxLength) {

        String indent = StringUtils.getIndent(index < results.size() ? results.get(index) : code);
        if (indent.length() + comment.getMaximumLength() > maxLength || !comment.isPossibleInFront()) {
            return false;
        }

        results.add(code);
        int insertAt = index;
        for (String text : comment.getLines()) {
            results.add(insertAt, indent + text);
            insertAt++;
        }

        return true;
    }
}
