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

import de.tools400.lpex.irpgformatter.lexer.OperationCode;
import de.tools400.lpex.irpgformatter.lexer.RpgLexer;
import de.tools400.lpex.irpgformatter.lexer.RpgToken;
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
 */
public class CalculationCasingRule implements RpgleSourceConstants {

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
        List<List<RpgToken>> tokens = RpgLexer.tokenize(lines);
        List<String> result = new ArrayList<>(lines.size());
        for (int i = 0; i < lines.size(); i++) {
            result.add(scanner.formatLine(lines.get(i), tokens.get(i), i == 0));
        }

        return result;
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
     * Goes over the tokens of a statement and remembers its position across the
     * lines.
     */
    private class Scanner {

        private Position position = Position.BEFORE_OPERAND;

        private String formatLine(String line, List<RpgToken> tokens, boolean isFirstLine) {

            StringBuilder buffer = new StringBuilder(line);

            for (int i = isFirstLine ? skipOperationCode(tokens, buffer) : 0; i < tokens.size(); i++) {
                RpgToken token = tokens.get(i);
                switch (token.getType()) {
                case BLANKS:
                case COMMENT:
                    break;
                case LITERAL:
                case CLOSE_BRACKET:
                    position = Position.AFTER_OPERAND;
                    break;
                case BUILT_IN_FUNCTION:
                    if (config.isFormatOperationCodesAndBuiltInFunctions()) {
                        replace(buffer, token.getStart(), token.getText(), config.getBuiltInFunctions());
                    }
                    position = Position.AFTER_OPERAND;
                    break;
                case WORD:
                    position = getPositionBehindWord(token.getText().toUpperCase(Locale.ROOT));
                    break;
                case ELLIPSIS:
                    position = Position.WITHIN_NAME;
                    break;
                default:
                    RpgToken next = i + 1 < tokens.size() ? tokens.get(i + 1) : null;
                    if (isSpecialWordAllowed() && isSpecialWord(token, next)) {
                        formatSpecialWord(buffer, token.getStart(), ASTERISK + next.getText());
                        i++;
                    } else {
                        position = Position.BEFORE_OPERAND;
                    }
                    break;
                }
            }

            return buffer.toString();
        }

        private boolean isSpecialWord(RpgToken token, RpgToken next) {
            return token.is(RpgToken.Type.OPERATOR, ASTERISK) && token.isFollowedBy(next) && next.is(RpgToken.Type.WORD)
                && Character.isLetter(next.getText().charAt(0));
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

            boolean isOperator;
            if (position == Position.AFTER_OPERAND) {
                isOperator = WORD_OPERATORS.contains(word);
            } else {
                isOperator = position != Position.WITHIN_NAME && NOT.equals(word);
            }

            return isOperator ? Position.BEFORE_OPERAND : Position.AFTER_OPERAND;
        }

        /**
         * Formats the operation code and returns the number of its tokens or 0,
         * if the line does not start with one, such as an assignment.
         */
        private int skipOperationCode(List<RpgToken> tokens, StringBuilder buffer) {

            OperationCode operationCode = OperationCode.find(tokens);
            if (operationCode == null || !config.getOperationCodes().containsKey(operationCode.getText())) {
                return 0;
            }

            if (config.isFormatOperationCodesAndBuiltInFunctions()) {
                replace(buffer, operationCode.getStart(), operationCode.getText(), config.getOperationCodes());
            }

            if (OPERATION_CODES_WITH_OPTIONS.contains(operationCode.getText())) {
                position = Position.WITHIN_OPTIONS;
            }

            return operationCode.getNumTokens();
        }

        /**
         * Formats the special word, if the option is enabled. The 0 of a date
         * or time format without separators, such as {@code *ISO0}, stays
         * unchanged.
         */
        private void formatSpecialWord(StringBuilder buffer, int start, String word) {

            if (config.isFormatSpecialWordsOfCalculations()) {
                String specialWord = FormatSpecialWordsRule.findSpecialWord(word, config.getSpecialWords());
                if (specialWord != null) {
                    replace(buffer, start, specialWord, config.getSpecialWords());
                }
            }

            if (position != Position.WITHIN_OPTIONS) {
                position = Position.AFTER_OPERAND;
            }
        }
    }

    /**
     * Replaces the word at the given position with its canonical spelling in
     * the keyword casing style, if it is in the table and differs in the casing
     * only.
     */
    private void replace(StringBuilder buffer, int start, String word, Map<String, String> canonicalSpellings) {

        String canonical = canonicalSpellings.get(word.toUpperCase(Locale.ROOT));
        if (canonical == null) {
            return;
        }

        String formatted = KeywordCasingUtils.apply(canonical, config.getKeywordCasingStyle());
        if (formatted.equalsIgnoreCase(word)) {
            buffer.replace(start, start + word.length(), formatted);
        }
    }
}
