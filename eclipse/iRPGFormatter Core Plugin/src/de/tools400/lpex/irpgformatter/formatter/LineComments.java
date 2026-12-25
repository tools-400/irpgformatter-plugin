/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.formatter;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import de.tools400.lpex.irpgformatter.rules.RpgleSourceConstants;

/**
 * Finds the comments behind the code of the lines of a calculation statement.
 */
final class LineComments implements RpgleSourceConstants {

    private static final String NEW_LINE = "\n";

    private static final Pattern RPG_PATTERN = Pattern.compile(LITERAL_OR_COMMENT_REGEX);
    private static final Pattern SQL_PATTERN = Pattern.compile(SQL_LITERAL_OR_COMMENT_REGEX, Pattern.DOTALL);

    private final int[] columns;
    private final boolean[] isContinued;

    /**
     * @param lines - the lines of the statement
     * @param isEmbeddedSql - <code>true</code> for an <code>EXEC SQL</code>
     *        statement
     */
    LineComments(List<String> lines, boolean isEmbeddedSql) {

        columns = new int[lines.size()];
        isContinued = new boolean[lines.size()];

        String text = String.join(NEW_LINE, lines);
        Matcher matcher = (isEmbeddedSql ? SQL_PATTERN : RPG_PATTERN).matcher(text);
        boolean isFound = matcher.find();

        int start = 0;
        for (int i = 0; i < columns.length; i++) {
            columns[i] = -1;
            int end = start + lines.get(i).length();
            while (isFound && matcher.start() < end) {
                if (matcher.start() < start) {
                    isContinued[i] = true;
                } else if (isComment(matcher.group()) && matcher.end() <= end && text.substring(matcher.end(), end).trim().isEmpty()) {
                    columns[i] = matcher.start() - start;
                }
                if (matcher.end() > end) {
                    break;
                }
                isFound = matcher.find();
            }
            start = end + NEW_LINE.length();
        }
    }

    private static boolean isComment(String text) {
        return text.startsWith(COMMENT) || text.startsWith(SQL_COMMENT) || text.startsWith(SQL_BLOCK_COMMENT_START);
    }

    /**
     * Returns the column of the comment, that ends the line, or -1, if there is
     * none.
     */
    int getColumn(int line) {
        return columns[line];
    }

    /**
     * Returns <code>true</code>, if the line starts within a literal, a
     * delimited identifier or a block comment, so that no line can be inserted
     * in front of it.
     */
    boolean isContinued(int line) {
        return isContinued[line];
    }
}
