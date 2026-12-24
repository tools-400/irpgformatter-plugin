/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials 
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.utils;

import java.util.Arrays;

import de.tools400.lpex.irpgformatter.rules.RpgleSourceConstants;

public class StringUtils implements RpgleSourceConstants {

    private static final String SPACE = " ";

    private StringUtils() {
        // Utility class
    }

    public static int skipLeadingSpaces(String value, int offset) {
        while (offset < value.length() && SPACE.equals(value.substring(offset, offset + 1))) {
            offset++;
        }
        return offset;
    }

    public static String getIndent(String line) {

        int i = 0;
        while (i < line.length() && SPACE.equals(line.substring(i, i + 1))) {
            i++;
        }

        return line.substring(0, i);
    }

    /**
     * Tells, whether there is a tab in front of the text of the line, so that
     * {@link #getIndent(String)}, which counts only blanks, is not its indent.
     */
    public static boolean isIndentedWithTabs(String line) {
        return line.startsWith("\t", getIndent(line).length());
    }

    public static boolean isLiteral(String value) {

        String trimmed = value.trim();
        if (trimmed.startsWith(SINGLE_QUOTE) && trimmed.endsWith(SINGLE_QUOTE)) {
            return true;
        }

        return false;
    }

    public static boolean isNullOrEmpty(String aValue) {
        if (aValue == null || aValue.length() == 0) {
            return true;
        }
        return false;
    }

    /**
     * Returns a string of blanks. It has no shared buffer, because sources are
     * formatted in several threads.
     */
    public static String spaces(int count) {

        char[] spaces = new char[count];
        Arrays.fill(spaces, ' ');

        return new String(spaces);
    }

    public static String trimL(String aString) {
        return aString.replaceAll("^\\s+", "");
    }

    public static String trimR(String aString) {
        return aString.replaceAll("\\s+$", "");
    }

    public static String padR(String value, int length) {

        if (value.length() > length) {
            return value;
        }

        StringBuilder padded = new StringBuilder();

        padded.append(value);

        while (padded.length() < length) {
            padded.append(" ");
        }

        return padded.toString();
    }
}
