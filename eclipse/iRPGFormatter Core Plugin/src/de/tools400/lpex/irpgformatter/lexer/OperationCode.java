/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.lexer;

import java.util.List;
import java.util.Locale;

import de.tools400.lpex.irpgformatter.lexer.RpgToken.Type;

/**
 * The operation code at the start of a calculation and its extender. A word is
 * no operation code, if an assignment operator or a minus sign follows
 * directly, such as in <code>dow-=1</code>.
 */
public final class OperationCode {

    private final String text;
    private final int start;
    private final String extender;
    private final int numTokens;

    private OperationCode(String text, int start, String extender, int numTokens) {
        this.text = text;
        this.start = start;
        this.extender = extender;
        this.numTokens = numTokens;
    }

    /**
     * Returns the first word of the statement, if it can be an operation code,
     * or <code>null</code>.
     *
     * @param tokens - the tokens of the first line of the statement
     */
    public static OperationCode find(List<RpgToken> tokens) {

        int first = get(tokens, 0) != null && tokens.get(0).is(Type.BLANKS) ? 1 : 0;
        RpgToken word = get(tokens, first);
        if (word == null || !word.is(Type.WORD) || !word.getText().matches("[A-Za-z][A-Za-z0-9]*")) {
            return null;
        }

        String text = word.getText();
        int next = first + 1;
        RpgToken suffix = get(tokens, next + 1);
        if (isOperator(tokens, next, "-") && suffix != null && suffix.is(Type.WORD) && suffix.getText().matches("[A-Za-z]+")
            && tokens.get(next).isFollowedBy(suffix) && word.isFollowedBy(tokens.get(next))) {
            text = text + "-" + suffix.getText();
            next += 2;
        }

        if (!isEndOfOperationCode(tokens, next)) {
            return null;
        }

        int end = findEndOfExtender(tokens, next);
        StringBuilder extender = new StringBuilder();
        for (RpgToken token : tokens.subList(next, end)) {
            extender.append(token.getText().trim());
        }

        return new OperationCode(text.toUpperCase(Locale.ROOT), word.getStart(), extender.toString().toUpperCase(Locale.ROOT), end);
    }

    /**
     * Returns <code>true</code>, if the token can follow an operation code
     * directly (tested on IBM i 7.5, see DEVELOPMENT.md).
     */
    private static boolean isEndOfOperationCode(List<RpgToken> tokens, int next) {

        RpgToken token = get(tokens, next);
        if (token == null) {
            return true;
        }

        switch (token.getType()) {
        case OPERATOR:
            return isStartOfOperand(token, get(tokens, next + 1));
        case WORD:
            // A number, such as in if.5=n;
            return token.getText().startsWith(".");
        case BLANKS:
        case OPEN_BRACKET:
        case SEMICOLON:
        case LITERAL:
        case BUILT_IN_FUNCTION:
            return true;
        default:
            return false;
        }
    }

    /**
     * Returns <code>true</code> for a sign, a special word or a decimal comma,
     * but not for the assignment operators <code>+=</code>, <code>*=</code> and
     * <code>**=</code> and for a minus sign, which the compiler takes for an
     * assignment, too.
     */
    private static boolean isStartOfOperand(RpgToken operator, RpgToken next) {

        switch (operator.getText()) {
        case "+":
        case "*":
        case "**":
            return next == null || !next.is(Type.OPERATOR, "=");
        case ",":
            return operator.isFollowedBy(next) && Character.isDigit(next.getText().charAt(0));
        default:
            return false;
        }
    }

    /**
     * Returns the index behind the extender, which is a bracket directly behind
     * the operation code, that contains one word of letters.
     */
    private static int findEndOfExtender(List<RpgToken> tokens, int start) {

        if (get(tokens, start) == null || !tokens.get(start).is(Type.OPEN_BRACKET)) {
            return start;
        }

        int i = skipBlanks(tokens, start + 1);
        boolean isWord = get(tokens, i) != null && tokens.get(i).getText().matches("[A-Za-z]+");
        i = skipBlanks(tokens, i + 1);

        return isWord && get(tokens, i) != null && tokens.get(i).is(Type.CLOSE_BRACKET) ? i + 1 : start;
    }

    private static int skipBlanks(List<RpgToken> tokens, int index) {
        return get(tokens, index) != null && tokens.get(index).is(Type.BLANKS) ? index + 1 : index;
    }

    private static boolean isOperator(List<RpgToken> tokens, int index, String text) {
        return get(tokens, index) != null && tokens.get(index).is(Type.OPERATOR, text);
    }

    private static RpgToken get(List<RpgToken> tokens, int index) {
        return index < tokens.size() ? tokens.get(index) : null;
    }

    /** In upper case */
    public String getText() {
        return text;
    }

    public int getStart() {
        return start;
    }

    /** In upper case with its brackets or an empty string */
    public String getExtender() {
        return extender;
    }

    /** Returns the number of tokens up to the end of the extender. */
    public int getNumTokens() {
        return numTokens;
    }
}
