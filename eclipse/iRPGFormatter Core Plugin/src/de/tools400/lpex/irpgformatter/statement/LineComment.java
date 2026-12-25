/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.statement;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

import de.tools400.lpex.irpgformatter.rules.RpgleSourceConstants;
import de.tools400.lpex.irpgformatter.utils.StringUtils;

/**
 * A comment behind the code of a line together with the comment lines directly
 * below, that start in the same column and continue it:
 *
 * <pre>
 * total = 0; // the sum of all
 *            // the lines
 * </pre>
 */
public final class LineComment implements RpgleSourceConstants {

    /**
     * Comment lines, that have a meaning of their own: an empty comment, the
     * delimiter of ILEDoc and the directives of the formatter. They do not
     * continue a comment and a part of a comment must not become one of them.
     */
    private static final Pattern OWN_MEANING_PATTERN = Pattern.compile("///?|//\\s*@formatter:(?:on|off)", Pattern.CASE_INSENSITIVE);

    private final int column;
    private final List<String> lines;

    /**
     * @param column - the column of the comment, starting with 0
     * @param text - the comment with its two slashes
     */
    LineComment(int column, String text) {
        this.column = column;
        this.lines = new ArrayList<>();
        this.lines.add(text);
    }

    /**
     * Returns the comment behind the code and the comments, that continue it,
     * each with its two slashes.
     */
    public List<String> getLines() {
        return Collections.unmodifiableList(lines);
    }

    /**
     * Returns the comment behind the code.
     */
    public String getFirstLine() {
        return lines.get(0);
    }

    /**
     * Adds the line, if it continues the comment.
     *
     * @param line - the line directly below the comment
     * @return <code>true</code>, if the line continues the comment
     */
    boolean addLine(String line) {

        String text = line.trim();
        boolean isInSameColumn = StringUtils.getIndent(line).length() == column && line.startsWith(COMMENT, column);
        if (!isInSameColumn || hasOwnMeaning(text)) {
            return false;
        }

        lines.add(text);

        return true;
    }

    /**
     * Returns the length of the longest line.
     */
    public int getMaximumLength() {

        int maximumLength = 0;
        for (String line : lines) {
            maximumLength = Math.max(maximumLength, line.length());
        }

        return maximumLength;
    }

    /**
     * Returns <code>true</code>, if the comment can be put in front of the
     * code. Only a directive of the formatter and the delimiter of ILEDoc would
     * get another meaning there.
     */
    public boolean isPossibleInFront() {
        return !hasOwnMeaning(getFirstLine()) || COMMENT.equals(getFirstLine());
    }

    private static boolean hasOwnMeaning(String text) {
        return OWN_MEANING_PATTERN.matcher(text).matches();
    }

    /**
     * Breaks the lines, that are too long, between two words. Each part gets
     * the two slashes and the blanks behind them. The lines are not joined.
     *
     * @param width - the maximum length of the lines
     * @return the lines or <code>null</code>, if a word is too long
     */
    public List<String> wrap(int width) {

        List<String> result = new ArrayList<>();
        for (String line : lines) {

            int startOfText = COMMENT.length();
            while (startOfText < line.length() && Character.isWhitespace(line.charAt(startOfText))) {
                startOfText++;
            }

            String prefix = line.substring(0, startOfText);
            String nextPrefix = COMMENT + StringUtils.spaces(Math.max(1, startOfText - COMMENT.length()));
            String text = line.substring(startOfText);
            for (String word : text.split("\\s+")) {
                if (nextPrefix.length() + word.length() > width && line.length() > width) {
                    return null;
                }
            }

            if (!wrap(text, prefix, nextPrefix, width, result)) {
                return null;
            }
        }

        return result;
    }

    /**
     * Breaks the text as late as possible, but one word earlier, if the rest
     * would get a meaning of its own otherwise.
     */
    private static boolean wrap(String text, String prefix, String nextPrefix, int width, List<String> result) {

        String rest = text;
        String part = prefix;
        while (part.length() + rest.length() > width) {
            int end = findBreak(rest, width - part.length());
            if (hasOwnMeaning(nextPrefix + rest.substring(end).trim())) {
                end = findBreak(rest, end - 1);
            }
            if (end <= 0 || !addPart(part + StringUtils.trimR(rest.substring(0, end)), result)) {
                return false;
            }
            rest = rest.substring(end).trim();
            part = nextPrefix;
        }

        return addPart(part + rest, result);
    }

    private static boolean addPart(String line, List<String> result) {
        // The first line stays behind the code, where it has no meaning
        return (result.isEmpty() || !hasOwnMeaning(line)) && result.add(line);
    }

    /**
     * Returns the index of the last blank behind a word, that is not greater
     * than the given index, or 0, if there is none.
     */
    private static int findBreak(String text, int maximumIndex) {

        for (int i = Math.min(maximumIndex, text.length() - 1); i > 0; i--) {
            if (Character.isWhitespace(text.charAt(i)) && !Character.isWhitespace(text.charAt(i - 1))) {
                return i;
            }
        }

        return 0;
    }
}
