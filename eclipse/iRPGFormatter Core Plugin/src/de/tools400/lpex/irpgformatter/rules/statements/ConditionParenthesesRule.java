/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.rules.statements;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import de.tools400.lpex.irpgformatter.lexer.OperationCode;
import de.tools400.lpex.irpgformatter.lexer.RpgLexer;
import de.tools400.lpex.irpgformatter.lexer.RpgToken;
import de.tools400.lpex.irpgformatter.parser.StatementType;
import de.tools400.lpex.irpgformatter.preferences.ConditionParentheses;
import de.tools400.lpex.irpgformatter.preferences.FormatterConfig;
import de.tools400.lpex.irpgformatter.rules.RpgleSourceConstants;
import de.tools400.lpex.irpgformatter.statement.CollectedStatement;
import de.tools400.lpex.irpgformatter.utils.StringUtils;

/**
 * Adds or removes the outer parentheses of the condition of an <code>IF</code>,
 * <code>ELSEIF</code>, <code>WHEN</code>, <code>DOW</code> or <code>DOU</code>
 * statement, see preference "Outer parentheses of conditions".
 * <p>
 * Example: {@code if a = 1;} becomes {@code if (a = 1);} and vice versa. All
 * outer parentheses are removed, {@code if ((a = 1));} becomes
 * {@code if a = 1;}. The parentheses of {@code if (a = 1) and (b = 2);} are no
 * outer parentheses.
 * </p>
 * <p>
 * Continued lines, that are indented at least as far as the condition, are
 * shifted with the condition, so that they stay aligned with it.
 * </p>
 * <p>
 * The lines are returned unchanged, if
 * <ul>
 * <li>the preference is "Off",</li>
 * <li>the condition does not start on the line of the operation code,</li>
 * <li>an opening parenthesis ends its line or a closing parenthesis starts its
 * line, so that removing it would leave a line without code,</li>
 * <li>a literal is continued on the next line,</li>
 * <li>a parenthesis, that is not the operation extender <code>(M)</code> or
 * <code>(R)</code>, follows the operation code without a blank: the compiler
 * takes it for an invalid operation extender, see
 * {@link #isBlankMissing(CollectedStatement)}.</li>
 * </ul>
 * </p>
 */
public class ConditionParenthesesRule implements RpgleSourceConstants {

    private static final Set<StatementType> CONDITION_TYPES = EnumSet.of(StatementType.IF, StatementType.ELSEIF, StatementType.WHEN,
        StatementType.DOW, StatementType.DOU);

    /** The only valid extenders of a condition */
    private static final Set<String> EXTENDERS = new HashSet<>(Arrays.asList("(M)", "(R)"));

    private final FormatterConfig config;

    public ConditionParenthesesRule(FormatterConfig config) {
        this.config = config;
    }

    /**
     * Returns <code>true</code>, if the rule applies to statements of the given
     * type.
     */
    public static boolean isCondition(StatementType type) {
        return CONDITION_TYPES.contains(type);
    }

    /**
     * Returns <code>true</code>, if the parentheses of the statement are not
     * changed, because a blank is missing between the operation code and the
     * opening parenthesis, such as in {@code if(a = 1);}.
     *
     * @param statement - an <code>IF</code>, <code>ELSEIF</code>,
     *        <code>WHEN</code>, <code>DOW</code> or <code>DOU</code> statement
     * @return always <code>false</code>, if the preference is "Off"
     */
    public boolean isBlankMissing(CollectedStatement statement) {

        if (config.getConditionParentheses() == ConditionParentheses.OFF) {
            return false;
        }

        List<List<RpgToken>> tokens = RpgLexer.tokenize(statement.getOriginalStatements());
        OperationCode operationCode = OperationCode.find(tokens.get(0));

        return operationCode != null && isBlankMissing(tokens, operationCode);
    }

    /**
     * Adds or removes the outer parentheses of the condition of the statement.
     *
     * @param statement - an <code>IF</code>, <code>ELSEIF</code>,
     *        <code>WHEN</code>, <code>DOW</code> or <code>DOU</code> statement
     * @return the changed lines or the original lines of the statement
     */
    public List<String> apply(CollectedStatement statement) {

        List<String> lines = statement.getOriginalStatements();

        ConditionParentheses style = config.getConditionParentheses();
        if (style == ConditionParentheses.OFF || statement.hasContinuedLiteral()) {
            return lines;
        }

        List<List<RpgToken>> tokens = RpgLexer.tokenize(lines);
        OperationCode operationCode = OperationCode.find(tokens.get(0));
        if (operationCode == null || isBlankMissing(tokens, operationCode)) {
            return lines;
        }

        // The tokens of the condition without blanks and comments
        List<RpgToken> code = getCode(tokens, operationCode.getNumTokens());
        int end = findTerminatingSemicolon(code) - 1;
        if (end < 0 || code.get(0).getLineIndex() != 0) {
            return lines;
        }

        int startColumn = code.get(0).getStart();
        boolean isBehindBlank = Character.isWhitespace(lines.get(0).charAt(startColumn - 1));

        // Skip all outer parentheses
        int innerStart = 0;
        int innerEnd = end;
        while (code.get(innerStart).is(RpgToken.Type.OPEN_BRACKET) && findClosingParenthesis(code, innerStart) == innerEnd) {
            innerStart++;
            innerEnd--;
            if (innerEnd < innerStart) {
                return lines;
            }
        }

        // Separate the condition from the operation code
        String separator = isBehindBlank ? "" : SPACE;

        List<String> result = new ArrayList<>(lines);
        int oldColumn;
        int shift;

        if (style == ConditionParentheses.WITH_PARENTHESES) {
            if (innerStart > 0) {
                return lines;
            }
            replace(result, code.get(end).getLineIndex(), code.get(end).getEnd(), code.get(end).getEnd(), CLOSE_BRACKET);
            replace(result, 0, startColumn, startColumn, separator + OPEN_BRACKET);
            oldColumn = startColumn;
            shift = separator.length() + 1;
        } else {
            if (innerStart == 0 || code.get(innerStart).getLineIndex() != 0 || code.get(innerEnd).getLineIndex() != code.get(end).getLineIndex()) {
                return lines;
            }
            replace(result, code.get(end).getLineIndex(), code.get(innerEnd).getEnd(), code.get(end).getEnd(), "");
            replace(result, 0, startColumn, code.get(innerStart).getStart(), separator);
            oldColumn = code.get(innerStart).getStart();
            shift = separator.length() + startColumn - code.get(innerStart).getStart();
        }

        // Keep the continued lines aligned with the condition
        for (int i = 1; i < result.size(); i++) {
            String line = result.get(i);
            int indent = StringUtils.getIndent(line).length();
            if (!line.trim().isEmpty() && indent >= oldColumn) {
                result.set(i, StringUtils.spaces(indent + shift) + line.substring(indent));
            }
        }

        return result;
    }

    /**
     * Returns <code>true</code>, if a parenthesis, that is no valid operation
     * extender, follows the operation code directly. In {@code if(m);} the
     * parenthesis is the condition, because no other one follows.
     *
     * @param tokens - the tokens of all lines of the statement
     */
    private static boolean isBlankMissing(List<List<RpgToken>> tokens, OperationCode operationCode) {

        int next = operationCode.getNumTokens();
        if (!operationCode.getExtender().isEmpty()) {
            return !EXTENDERS.contains(operationCode.getExtender()) || findTerminatingSemicolon(getCode(tokens, next)) == 0;
        }

        List<RpgToken> firstLine = tokens.get(0);

        return next < firstLine.size() && firstLine.get(next).is(RpgToken.Type.OPEN_BRACKET);
    }

    private void replace(List<String> lines, int lineIndex, int fromColumn, int toColumn, String replacement) {
        String line = lines.get(lineIndex);
        lines.set(lineIndex, line.substring(0, fromColumn) + replacement + line.substring(toColumn));
    }

    /**
     * Returns the tokens of all lines behind the operation code without blanks
     * and comments.
     */
    private static List<RpgToken> getCode(List<List<RpgToken>> tokens, int numTokensOfOperationCode) {

        List<RpgToken> code = new ArrayList<>();
        int start = numTokensOfOperationCode;
        for (List<RpgToken> lineTokens : tokens) {
            for (RpgToken token : lineTokens.subList(start, lineTokens.size())) {
                if (!token.is(RpgToken.Type.BLANKS) && !token.is(RpgToken.Type.COMMENT)) {
                    code.add(token);
                }
            }
            start = 0;
        }

        return code;
    }

    /**
     * Returns the index of the semicolon, that ends the statement, or -1.
     */
    private static int findTerminatingSemicolon(List<RpgToken> code) {

        int i = code.size() - 1;
        while (i >= 0 && !code.get(i).is(RpgToken.Type.SEMICOLON)) {
            i--;
        }

        return i;
    }

    /**
     * Returns the index of the closing parenthesis, that matches the opening
     * parenthesis at the given index, or -1.
     */
    private static int findClosingParenthesis(List<RpgToken> code, int opening) {

        int depth = 0;
        for (int i = opening; i < code.size(); i++) {
            if (code.get(i).is(RpgToken.Type.OPEN_BRACKET)) {
                depth++;
            } else if (code.get(i).is(RpgToken.Type.CLOSE_BRACKET)) {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }

        return -1;
    }
}
