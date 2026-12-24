/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.rules.casing;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import de.tools400.lpex.irpgformatter.preferences.FormatterConfig;
import de.tools400.lpex.irpgformatter.rules.RpgleSourceConstants;

/**
 * Formats the operation code, the built-in functions and the special words of a
 * calculation statement in the keyword casing style, see preferences "Apply
 * keyword casing to operation codes and built-in functions" and "Apply keyword
 * casing to special words of the calculations".
 * <p>
 * Example: {@code IF %EOF(file) AND *IN03 = *ON;} becomes
 * {@code if %eof(file) AND *IN03 = *on;} with "All Lowercase". The operation
 * code is the first word of the statement. Literals, comments, operation
 * extenders and words, that are not in the tables of operation codes, built-in
 * functions and special words, stay unchanged.
 * </p>
 * <p>
 * An asterisk after an operand, such as {@code price*days}, is a
 * multiplication. The name after it stays unchanged, even if it is a special
 * word, such as {@code *DAYS}. A special word is an operand, too, except for
 * the options of an operation code, such as in {@code CLEAR *NOKEY *ALL rec;}.
 * </p>
 * <p>
 * RPG ignores the casing outside of literals. To make sure, that no literal is
 * changed, the changed statement must equal the original statement except for
 * the casing outside of literals and comments. Otherwise its lines are returned
 * unchanged.
 * </p>
 */
public class CalculationCasingRule implements RpgleSourceConstants {

    /**
     * First word of the statement, followed by an extender, a blank, the
     * semicolon or directly by its operand, such as in {@code return*ON;},
     * {@code if%eof(f);} or {@code dsply'x';}, but not by the assignment
     * operators {@code +=}, {@code *=} and {@code **=}
     */
    private static final Pattern OPERATION_CODE_PATTERN = Pattern
        .compile("^\\s*([A-Za-z][A-Za-z0-9]*(?:-[A-Za-z]+)?)(?=[\\s(;%']|\\+(?!=)|\\*(?!\\*?=)|$)");

    /**
     * Operation extender, such as (e) or (he), directly after the operation
     * code
     */
    private static final Pattern OPERATION_EXTENDER_PATTERN = Pattern.compile("\\(\\s*[A-Za-z]+\\s*\\)");

    private static final Pattern BUILT_IN_FUNCTION_PATTERN = Pattern.compile("%[A-Za-z][A-Za-z0-9]*");

    /** Special word, such as *INLR or *XML_START_ELEMENT */
    private static final Pattern SPECIAL_WORD_PATTERN = Pattern.compile("\\*[A-Za-z][A-Za-z0-9_]*");

    /** Name, qualified name or number */
    private static final Pattern OPERAND_PATTERN = Pattern.compile("[\\p{L}\\p{Nd}_." + NAME_SYMBOLS + "]+");

    /**
     * A literal or a comment in the lines of a statement, that are joined with
     * line feeds. The comment lines between the parts of a continued literal do
     * not belong to it, therefore their quotes do not count. The quantifiers
     * are possessive, because a long literal would overflow the stack
     * otherwise.
     */
    private static final Pattern LITERAL_OR_COMMENT_PATTERN = Pattern.compile("'(?:[^'\\n]++|''|\\n\\s*+//[^\\n]*+|\\n)*+'|//[^\\n]*+");

    /**
     * Operators, that are words and follow an operand, such as in
     * {@code IF a AND *IN03;} or {@code FOR-EACH a IN *IN;}. Where an operand
     * is expected, they are names.
     */
    private static final Set<String> WORD_OPERATORS = new HashSet<>(Arrays.asList("AND", "OR", "TO", "DOWNTO", "BY", "IN"));

    /** Operator, that is a word and precedes its operand */
    private static final String NOT = "NOT";

    /**
     * Operation codes, whose special words may follow each other, such as in
     * {@code CLEAR *NOKEY *ALL rec;}, {@code IN *LOCK *DTAARA;} or
     * {@code TEST(DE) *MDY *DATE;}
     */
    private static final Set<String> OPERATION_CODES_WITH_OPTIONS = new HashSet<>(Arrays.asList("CLEAR", "RESET", "IN", "OUT", "UNLOCK", "TEST"));

    private static final char QUOTE = '\'';
    private static final String EXPONENTIATION = "**";

    private final FormatterConfig config;

    public CalculationCasingRule(FormatterConfig config) {
        this.config = config;
    }

    /**
     * Formats the operation code, the built-in functions and the special words
     * of the statement.
     *
     * @param lines - the lines of the statement, unchanged or changed by
     *        another rule
     * @return the changed lines or the given lines
     */
    public List<String> apply(List<String> lines) {

        if (!config.isFormatOperationCodesAndBuiltInFunctions() && !config.isFormatSpecialWordsOfCalculations()) {
            return lines;
        }

        Scanner scanner = new Scanner();
        List<String> result = new ArrayList<>(lines.size());
        for (int i = 0; i < lines.size(); i++) {
            result.add(scanner.formatLine(lines.get(i), i == 0));
        }

        return isSameExceptCasing(lines, result) ? result : lines;
    }

    /**
     * What precedes the current position of a statement. It tells the meaning
     * of an asterisk and of a word, that is spelled like an operator.
     */
    private enum Position {
        /** An operand is expected: a special word may follow */
        BEFORE_OPERAND,
        /** An operator is expected: an asterisk is a multiplication */
        AFTER_OPERAND,
        /** As AFTER_OPERAND, but the next word continues the name */
        WITHIN_NAME,
        /** Any number of special words may follow */
        WITHIN_OPTIONS
    }

    /**
     * Scans the lines of a statement. Remembers its position and whether a
     * literal is continued across the lines.
     */
    private class Scanner {

        private Position position = Position.BEFORE_OPERAND;
        private boolean isInsideLiteral;

        private String formatLine(String line, boolean isFirstLine) {

            StringBuilder buffer = new StringBuilder(line);

            int i = 0;
            if (isFirstLine) {
                i = skipOperationCode(line, buffer);
            } else if (isInsideLiteral) {
                if (line.trim().isEmpty() || line.trim().startsWith(COMMENT)) {
                    // The compiler skips it, whatever the comment contains
                    return line;
                }
                i = skipLiteral(line, 0);
            }

            while (i < line.length()) {
                char ch = line.charAt(i);
                if (Character.isWhitespace(ch)) {
                    i++;
                } else if (line.startsWith(COMMENT, i)) {
                    break;
                } else if (ch == QUOTE) {
                    i = skipLiteral(line, i + 1);
                    position = Position.AFTER_OPERAND;
                } else if (matches(BUILT_IN_FUNCTION_PATTERN, line, i)) {
                    i = formatBuiltInFunction(line, i, buffer);
                    position = Position.AFTER_OPERAND;
                } else if (isSpecialWordAllowed() && matches(SPECIAL_WORD_PATTERN, line, i)) {
                    i = formatSpecialWord(line, i, buffer);
                    if (position != Position.WITHIN_OPTIONS) {
                        position = Position.AFTER_OPERAND;
                    }
                } else if (line.startsWith(ASTERISK, i)) {
                    i += line.startsWith(EXPONENTIATION, i) ? EXPONENTIATION.length() : 1;
                    position = Position.BEFORE_OPERAND;
                } else if (matches(OPERAND_PATTERN, line, i)) {
                    Matcher operand = matchAt(OPERAND_PATTERN, line, i);
                    position = getPositionBehindWord(operand.group().toUpperCase(Locale.ROOT));
                    i = operand.end();
                } else {
                    position = line.startsWith(CLOSE_BRACKET, i) ? Position.AFTER_OPERAND : Position.BEFORE_OPERAND;
                    i++;
                }
            }

            return buffer.toString();
        }

        private boolean isSpecialWordAllowed() {
            return position == Position.BEFORE_OPERAND || position == Position.WITHIN_OPTIONS;
        }

        /**
         * Returns the position behind a name, a number or an operator. A word,
         * that is spelled like an operator, is a name, where an operand is
         * expected, and as the last part of a continued name.
         */
        private Position getPositionBehindWord(String word) {

            if (word.endsWith(ELLIPSIS)) {
                return Position.WITHIN_NAME;
            }

            boolean isOperator;
            if (position == Position.AFTER_OPERAND) {
                isOperator = WORD_OPERATORS.contains(word);
            } else {
                isOperator = position != Position.WITHIN_NAME && NOT.equals(word);
            }

            return isOperator ? Position.BEFORE_OPERAND : Position.AFTER_OPERAND;
        }

        /**
         * Returns the position after the literal or the end of the line, if the
         * literal is continued on the next line. Two quotes are a quote within
         * the literal.
         *
         * @param start - the position of the first character in the literal
         */
        private int skipLiteral(String line, int start) {

            isInsideLiteral = true;

            int i = start;
            while (i < line.length()) {
                if (line.charAt(i) != QUOTE) {
                    i++;
                } else if (i + 1 < line.length() && line.charAt(i + 1) == QUOTE) {
                    i += 2;
                } else {
                    isInsideLiteral = false;
                    return i + 1;
                }
            }

            return i;
        }

        /**
         * Formats the operation code at the start of the line and returns the
         * position after it and its extender. Returns 0, if the line does not
         * start with an operation code, such as an assignment.
         */
        private int skipOperationCode(String line, StringBuilder buffer) {

            Matcher matcher = OPERATION_CODE_PATTERN.matcher(line);
            if (!matcher.lookingAt() || !config.getOperationCodes().containsKey(matcher.group(1).toUpperCase(Locale.ROOT))) {
                return 0;
            }

            if (config.isFormatOperationCodesAndBuiltInFunctions()) {
                replace(buffer, matcher.start(1), matcher.group(1), config.getOperationCodes());
            }

            if (OPERATION_CODES_WITH_OPTIONS.contains(matcher.group(1).toUpperCase(Locale.ROOT))) {
                position = Position.WITHIN_OPTIONS;
            }

            Matcher extender = matchAt(OPERATION_EXTENDER_PATTERN, line, matcher.end(1));
            if (extender != null) {
                return extender.end();
            }

            return matcher.end(1);
        }

        /**
         * Formats the built-in function at the given position, if the option is
         * enabled, and returns the position after it.
         */
        private int formatBuiltInFunction(String line, int start, StringBuilder buffer) {

            Matcher matcher = matchAt(BUILT_IN_FUNCTION_PATTERN, line, start);
            if (config.isFormatOperationCodesAndBuiltInFunctions()) {
                replace(buffer, start, matcher.group(), config.getBuiltInFunctions());
            }

            return matcher.end();
        }

        /**
         * Formats the special word at the given position, if the option is
         * enabled, and returns the position after it. The 0 of a date or time
         * format without separators, such as {@code *ISO0}, stays unchanged.
         */
        private int formatSpecialWord(String line, int start, StringBuilder buffer) {

            Matcher matcher = matchAt(SPECIAL_WORD_PATTERN, line, start);
            if (config.isFormatSpecialWordsOfCalculations()) {
                String specialWord = FormatSpecialWordsRule.findSpecialWord(matcher.group(), config.getSpecialWords());
                if (specialWord != null) {
                    replace(buffer, start, specialWord, config.getSpecialWords());
                }
            }

            return matcher.end();
        }
    }

    private static boolean matches(Pattern pattern, String line, int start) {
        return matchAt(pattern, line, start) != null;
    }

    /**
     * Returns the match of the pattern at the given position or
     * <code>null</code>, if the text at the position does not match.
     */
    private static Matcher matchAt(Pattern pattern, String line, int start) {
        Matcher matcher = pattern.matcher(line);
        matcher.region(start, line.length());
        return matcher.lookingAt() ? matcher : null;
    }

    /**
     * Replaces the word at the given position with its canonical spelling in
     * the keyword casing style, if it is in the table.
     */
    private void replace(StringBuilder buffer, int start, String word, Map<String, String> canonicalSpellings) {

        String canonical = canonicalSpellings.get(word.toUpperCase(Locale.ROOT));
        if (canonical == null) {
            return;
        }

        String formatted = KeywordCasingUtils.apply(canonical, config.getKeywordCasingStyle());
        if (formatted.length() == word.length()) {
            buffer.replace(start, start + word.length(), formatted);
        }
    }

    /**
     * Returns <code>true</code>, if the formatted statement differs from the
     * original statement only in the casing outside of literals and comments.
     */
    private static boolean isSameExceptCasing(List<String> originalLines, List<String> formattedLines) {

        String original = String.join("\n", originalLines);
        String formatted = String.join("\n", formattedLines);
        if (!original.equalsIgnoreCase(formatted)) {
            return false;
        }

        Matcher originalParts = LITERAL_OR_COMMENT_PATTERN.matcher(original);
        Matcher formattedParts = LITERAL_OR_COMMENT_PATTERN.matcher(formatted);
        while (originalParts.find()) {
            if (!formattedParts.find() || !originalParts.group().equals(formattedParts.group())) {
                return false;
            }
        }

        return !formattedParts.find();
    }
}
