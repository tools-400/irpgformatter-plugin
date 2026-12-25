/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.statement;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import de.tools400.lpex.irpgformatter.rules.RpgleSourceConstants;
import de.tools400.lpex.irpgformatter.utils.StringUtils;

/**
 * Finds the comments behind the code of the lines of a statement and, except
 * for embedded SQL, the comment lines, that continue them. These are found in
 * the original lines, because a rule can move a comment behind the code, but
 * not the comment line below.
 */
public final class LineComments implements RpgleSourceConstants {

    private static final String NEW_LINE = "\n";

    private static final Pattern RPG_PATTERN = Pattern.compile(LITERAL_OR_COMMENT_REGEX);
    private static final Pattern SQL_PATTERN = Pattern.compile(SQL_LITERAL_OR_COMMENT_REGEX, Pattern.DOTALL);

    private final int[] columns;
    private final LineComment[] comments;
    private final boolean[] isContinuedComment;

    /**
     * @param lines - the original lines of the statement
     * @param isEmbeddedSql - <code>true</code> for an <code>EXEC SQL</code>
     *        statement
     */
    public LineComments(List<String> lines, boolean isEmbeddedSql) {

        columns = new int[lines.size()];
        comments = new LineComment[lines.size()];
        isContinuedComment = new boolean[lines.size()];

        String text = String.join(NEW_LINE, lines);
        Matcher matcher = (isEmbeddedSql ? SQL_PATTERN : RPG_PATTERN).matcher(text);
        boolean isFound = matcher.find();

        int start = 0;
        for (int i = 0; i < columns.length; i++) {
            columns[i] = -1;
            int end = start + lines.get(i).length();
            while (isFound && matcher.start() < end) {
                if (matcher.start() >= start && isComment(matcher.group()) && matcher.end() <= end
                    && text.substring(matcher.end(), end).trim().isEmpty()) {
                    columns[i] = matcher.start() - start;
                }
                if (matcher.end() > end) {
                    break;
                }
                isFound = matcher.find();
            }
            start = end + NEW_LINE.length();
        }

        if (!isEmbeddedSql) {
            findContinuedComments(lines);
        }
    }

    private void findContinuedComments(List<String> lines) {

        LineComment comment = null;
        for (int i = 0; i < columns.length; i++) {
            String line = lines.get(i);
            if (columns[i] >= 0 && !line.substring(0, columns[i]).trim().isEmpty()) {
                comment = new LineComment(columns[i], StringUtils.trimR(line.substring(columns[i])));
                comments[i] = comment;
            } else if (comment != null && comment.addLine(line)) {
                isContinuedComment[i] = true;
            } else {
                comment = null;
            }
        }
    }

    private static boolean isComment(String text) {
        return text.startsWith(COMMENT) || text.startsWith(SQL_COMMENT) || text.startsWith(SQL_BLOCK_COMMENT_START);
    }

    /**
     * Returns the column of the comment, that ends the line, or -1, if there is
     * none.
     */
    public int getColumn(int line) {
        return columns[line];
    }

    /**
     * Returns the comment behind the code of the line together with the comment
     * lines, that continue it, or <code>null</code>, if there is none or for
     * embedded SQL.
     */
    public LineComment getComment(int line) {
        return comments[line];
    }

    /**
     * Returns the comment behind the last line of code or <code>null</code>, if
     * there is none.
     */
    public LineComment getLastComment() {

        int line = comments.length - 1;
        while (isContinuedComment[line]) {
            line--;
        }

        return comments[line];
    }

    /**
     * Returns <code>true</code>, if the line is a comment line, that continues
     * the comment behind the code of a line above.
     */
    public boolean isContinuedComment(int line) {
        return isContinuedComment[line];
    }
}
