/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.statement;

import java.util.List;

import de.tools400.lpex.irpgformatter.lexer.RpgToken;
import de.tools400.lpex.irpgformatter.rules.RpgleSourceConstants;
import de.tools400.lpex.irpgformatter.utils.StringUtils;

/**
 * Finds the comments behind the code of the lines of a statement and, except
 * for embedded SQL, the comment lines, that continue them. These are found in
 * the original lines, because a rule can move a comment behind the code, but
 * not the comment line below.
 */
public final class LineComments implements RpgleSourceConstants {

    private final int[] columns;
    private final LineComment[] comments;
    private final boolean[] isContinuedComment;

    /**
     * @param lines - the original lines of the statement
     * @param tokens - the tokens of the lines
     * @param isEmbeddedSql - <code>true</code> for an <code>EXEC SQL</code>
     *        statement
     */
    public LineComments(List<String> lines, List<List<RpgToken>> tokens, boolean isEmbeddedSql) {

        columns = new int[lines.size()];
        comments = new LineComment[lines.size()];
        isContinuedComment = new boolean[lines.size()];

        for (int i = 0; i < columns.length; i++) {
            columns[i] = findComment(tokens.get(i));
        }

        if (!isEmbeddedSql) {
            findContinuedComments(lines);
        }
    }

    /**
     * Returns the column of the comment, that ends the line, or -1.
     */
    private static int findComment(List<RpgToken> lineTokens) {

        int i = lineTokens.size() - 1;
        while (i >= 0 && lineTokens.get(i).is(RpgToken.Type.BLANKS)) {
            i--;
        }

        boolean isComment = i >= 0 && lineTokens.get(i).is(RpgToken.Type.COMMENT) && lineTokens.get(i).isComplete();

        return isComment ? lineTokens.get(i).getStart() : -1;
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
