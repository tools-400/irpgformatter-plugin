/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.formatter;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import de.tools400.lpex.irpgformatter.rules.RpgleSourceConstants;
import de.tools400.lpex.irpgformatter.utils.StringUtils;

/**
 * Moves the comments behind the code of a calculation statement, whose lines
 * would exceed the end column.
 * <p>
 * A comment is moved to the left, as far as necessary, or, if there is not
 * enough room, in front of its line. The compiler accepts a comment line
 * between the lines of a statement. If the line continues a literal and in an
 * embedded SQL statement, the comment is put in front of the statement. The RPG
 * compiler does not know a comment of SQL, therefore it is put in front of the
 * first word of the SQL statement instead.
 * </p>
 */
final class CommentMover implements RpgleSourceConstants {

    private static final String NEW_LINE = "\n";

    /** EXEC SQL and the comments in front of the first word */
    private static final Pattern IN_FRONT_OF_FIRST_WORD_PATTERN = Pattern.compile("\\s*exec\\s+sql(?:\\s++|--[^\\n]*+|//[^\\n]*+|/\\*.*?\\*/)*+",
        Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    private final List<String> lines;
    private final boolean isEmbeddedSql;
    private final String indent;
    private final String sqlIndent;
    private final LineComments comments;

    private final List<String> commentsInFront = new ArrayList<>();
    private final List<String> commentsOfSql = new ArrayList<>();

    /**
     * @param lines - the lines of the statement without the new indent
     * @param isEmbeddedSql - <code>true</code> for an <code>EXEC SQL</code>
     *        statement
     * @param indent - the indent of the statement
     * @param indentStep - the number of blanks of an indent level
     */
    CommentMover(List<String> lines, boolean isEmbeddedSql, int indent, int indentStep) {
        this.lines = lines;
        this.isEmbeddedSql = isEmbeddedSql;
        this.indent = StringUtils.spaces(indent);
        this.sqlIndent = StringUtils.spaces(indent + indentStep);
        this.comments = new LineComments(lines, isEmbeddedSql);
    }

    /**
     * Adds a line, that is too long. Its comment is moved.
     *
     * @param results - the lines in front of the line
     * @param formatted - the indented line
     * @param index - the index of the line in the statement
     * @param maxLength - the maximum length of the line
     * @return <code>false</code>, if the line or its comment is still too long
     */
    boolean addLine(List<String> results, String formatted, int index, int maxLength) {

        int column = comments.getColumn(index);
        if (column < 0) {
            return false;
        }

        String comment = StringUtils.trimR(lines.get(index).substring(column));
        String code = StringUtils.trimR(formatted.substring(0, formatted.length() - comment.length()));
        if (code.isEmpty() || code.length() > maxLength) {
            return false;
        }

        if (code.length() + 1 + comment.length() <= maxLength) {
            results.add(StringUtils.padR(code, maxLength - comment.length()) + comment);
            return true;
        }

        String commentLine;
        if (!comment.startsWith(COMMENT)) {
            commentLine = sqlIndent + comment;
            commentsOfSql.add(commentLine);
        } else if (index == 0 || isEmbeddedSql || comments.isContinued(index)) {
            commentLine = indent + comment;
            commentsInFront.add(commentLine);
        } else {
            commentLine = StringUtils.getIndent(formatted) + comment;
            results.add(commentLine);
        }
        results.add(code);

        return commentLine.length() <= maxLength;
    }

    /**
     * Adds the comments, that are put in front of the statement or of the first
     * word of the SQL statement, in the order of the source.
     *
     * @param results - the lines of the statement
     * @param endColumn - the end column
     * @return <code>false</code>, if the line of the first word would be too
     *         long
     */
    boolean addCommentsInFront(List<String> results, int endColumn) {

        if (!commentsOfSql.isEmpty()) {
            int maxLength = Math.max(endColumn, results.get(0).length());
            if (!insertInFrontOfFirstWord(results, commentsOfSql, sqlIndent, maxLength)) {
                return false;
            }
        }

        results.addAll(0, commentsInFront);

        return true;
    }

    /**
     * Inserts comments of SQL in front of the first word of the SQL statement
     * and behind the comments, that precede it already. A line, on which
     * something precedes the first word, is split.
     *
     * @param lines - the lines of the <code>EXEC SQL</code> statement
     * @param commentLines - the comments with their indent
     * @param sqlIndent - the indent of the first word, if its line is split
     * @param maxLength - the maximum length of the new line
     * @return <code>false</code>, if the new line would be too long
     */
    static boolean insertInFrontOfFirstWord(List<String> lines, List<String> commentLines, String sqlIndent, int maxLength) {

        Matcher matcher = IN_FRONT_OF_FIRST_WORD_PATTERN.matcher(String.join(NEW_LINE, lines));
        if (!matcher.lookingAt()) {
            return false;
        }

        int index = 0;
        int column = matcher.end();
        while (column > lines.get(index).length()) {
            column -= lines.get(index).length() + NEW_LINE.length();
            index++;
        }

        String line = lines.get(index);
        String inFrontOfWord = StringUtils.trimR(line.substring(0, column));
        if (!inFrontOfWord.isEmpty()) {
            String newLine = sqlIndent + line.substring(column);
            if (newLine.length() > maxLength) {
                return false;
            }
            lines.set(index, inFrontOfWord);
            index++;
            lines.add(index, newLine);
        }
        lines.addAll(index, commentLines);

        return true;
    }
}
