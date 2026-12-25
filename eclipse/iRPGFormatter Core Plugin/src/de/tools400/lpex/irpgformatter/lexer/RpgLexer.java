/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.lexer;

import java.util.ArrayList;
import java.util.List;

import de.tools400.lpex.irpgformatter.lexer.RpgToken.Type;
import de.tools400.lpex.irpgformatter.parser.DirectiveType;
import de.tools400.lpex.irpgformatter.rules.RpgleSourceConstants;

/**
 * Splits the lines of one statement into tokens. It is the only place, that
 * decides, where a literal, a comment or a delimited identifier starts and
 * ends, also across lines and in embedded SQL. A class, that needs to know it,
 * uses the tokens instead of searching for quotes and slashes.
 * <p>
 * A plus or hyphen at the end of the line continues a literal. The compiler
 * skips comment lines and blank lines between the parts of a literal, but not
 * in embedded SQL (tested on IBM i 7.5, see DEVELOPMENT.md).
 * </p>
 */
public final class RpgLexer implements RpgleSourceConstants {

    private static final String EXEC = "exec";
    private static final String SQL = "sql";

    /** The part, that the next line continues */
    private enum State {
        CODE,
        LITERAL,
        DELIMITED_IDENTIFIER,
        BLOCK_COMMENT
    }

    private State state = State.CODE;
    /** The leading blanks of the next line belong to the literal */
    private boolean isBlankSignificant;
    private boolean isSql;
    private boolean isStartOfStatement = true;
    /** Only blanks and comments follow <code>EXEC</code> so far */
    private boolean isBehindExec;

    private String line;
    private int lineIndex = -1;
    private int pos;
    private List<RpgToken> tokens;

    /**
     * Returns the tokens of each line of a statement.
     */
    public static List<List<RpgToken>> tokenize(List<String> lines) {
        return new RpgLexer().addLines(lines);
    }

    /**
     * Returns the tokens of each line of an SQL statement without
     * <code>EXEC SQL</code>.
     */
    public static List<List<RpgToken>> tokenizeSql(List<String> lines) {
        RpgLexer lexer = new RpgLexer();
        lexer.isSql = true;
        return lexer.addLines(lines);
    }

    /**
     * Returns the tokens of a text, that is a statement or a part of it on one
     * line.
     */
    public static List<RpgToken> tokenize(String text) {
        return new RpgLexer().scan(text);
    }

    private List<List<RpgToken>> addLines(List<String> lines) {

        List<List<RpgToken>> result = new ArrayList<>(lines.size());
        for (String aLine : lines) {
            result.add(addLine(aLine));
        }

        return result;
    }

    /**
     * Returns the tokens of the next line of the statement.
     */
    public List<RpgToken> addLine(String aLine) {

        String text = aLine.trim();

        if (state == State.LITERAL && !isSql && (text.isEmpty() || text.startsWith(COMMENT))) {
            start(aLine);
            skipBlanks();
            if (pos < line.length()) {
                add(Type.COMMENT, line.length());
            }
            return tokens;
        }

        // Any other line, that starts with a slash, continues the statement,
        // such as a division like /count;
        boolean isWithinStatement = lineIndex >= 0 && state == State.CODE;
        if (isWithinStatement && DirectiveType.of(aLine).isConditional()) {
            start(aLine);
            add(Type.DIRECTIVE, line.length());
            return tokens;
        }

        return scan(aLine);
    }

    private void start(String aLine) {
        line = aLine;
        lineIndex++;
        pos = 0;
        tokens = new ArrayList<>();
    }

    private List<RpgToken> scan(String aLine) {

        start(aLine);

        if (!isBlankSignificant) {
            skipBlanks();
        }
        isBlankSignificant = false;

        if (state != State.CODE && pos < line.length()) {
            scanRest(pos);
        }

        while (pos < line.length()) {
            scanToken();
        }

        return tokens;
    }

    private void scanToken() {

        char ch = line.charAt(pos);
        if (Character.isWhitespace(ch)) {
            skipBlanks();
        } else if (line.startsWith(COMMENT, pos) || isSql && line.startsWith(SQL_COMMENT, pos)) {
            add(Type.COMMENT, line.length());
        } else if (line.startsWith(SINGLE_QUOTE, pos)) {
            state = State.LITERAL;
            scanRest(pos + 1);
        } else if (isSql && line.startsWith(DOUBLE_QUOTE, pos)) {
            state = State.DELIMITED_IDENTIFIER;
            scanRest(pos + 1);
        } else if (isSql && line.startsWith(SQL_BLOCK_COMMENT_START, pos)) {
            state = State.BLOCK_COMMENT;
            scanRest(pos + SQL_BLOCK_COMMENT_START.length());
        } else if (line.startsWith(ELLIPSIS, pos)) {
            add(Type.ELLIPSIS, pos + ELLIPSIS.length());
        } else if (ch == '%' && pos + 1 < line.length() && Character.isLetter(line.charAt(pos + 1))) {
            add(Type.BUILT_IN_FUNCTION, findEndOfWord(pos + 1));
        } else if (isWordCharacter(ch) || ch == '.') {
            add(Type.WORD, findEndOfWord(pos));
        } else {
            add(getType(ch), pos + (line.startsWith("**", pos) ? 2 : 1));
        }
    }

    /**
     * Adds the rest of a literal, delimited identifier or block comment.
     */
    private void scanRest(int from) {

        Type type;
        int end;
        boolean isStart = from > pos;
        if (state == State.BLOCK_COMMENT) {
            type = Type.COMMENT;
            end = line.indexOf(SQL_BLOCK_COMMENT_END, from);
            end = end < 0 ? -1 : end + SQL_BLOCK_COMMENT_END.length();
        } else {
            type = state == State.LITERAL ? Type.LITERAL : Type.DELIMITED_IDENTIFIER;
            end = findEndOfQuotedText(from, state == State.LITERAL ? SINGLE_QUOTE : DOUBLE_QUOTE);
        }

        if (end >= 0) {
            state = State.CODE;
            add(type, end, isStart, true);
            return;
        }

        end = line.length();
        if (state == State.LITERAL) {
            int last = end - 1;
            while (last >= from && Character.isWhitespace(line.charAt(last))) {
                last--;
            }
            if (last >= from && (line.startsWith(PLUS, last) || line.startsWith(HYPHEN, last))) {
                isBlankSignificant = line.startsWith(HYPHEN, last);
                add(type, last, isStart, false);
                pos = line.length();
                return;
            }
        }
        add(type, end, isStart, false);
    }

    /**
     * Returns the index behind the closing quote or -1. Two quotes are a quote
     * within the text.
     */
    private int findEndOfQuotedText(int from, String quote) {

        int i = line.indexOf(quote, from);
        while (i >= 0 && line.startsWith(quote, i + 1)) {
            i = line.indexOf(quote, i + 2);
        }

        return i < 0 ? -1 : i + 1;
    }

    /**
     * Returns the end of a name, qualified name or number. A number, that
     * starts with its decimal point, does not belong to the name in front of
     * it, such as in <code>if.5=n;</code>.
     */
    private int findEndOfWord(int start) {

        boolean isName = !Character.isDigit(line.charAt(start)) && line.charAt(start) != '.';
        int i = start;
        while (i < line.length()) {
            if (line.charAt(i) == '.') {
                boolean isNumber = i + 1 < line.length() && Character.isDigit(line.charAt(i + 1));
                if (line.startsWith(ELLIPSIS, i) || isName && isNumber) {
                    break;
                }
            } else if (!isWordCharacter(line.charAt(i))) {
                break;
            }
            i++;
        }

        return i;
    }

    private static boolean isWordCharacter(char ch) {
        return Character.isLetterOrDigit(ch) || ch == '_' || NAME_SYMBOLS.indexOf(ch) >= 0;
    }

    private static Type getType(char ch) {

        switch (ch) {
        case '(':
            return Type.OPEN_BRACKET;
        case ')':
            return Type.CLOSE_BRACKET;
        case ':':
            return Type.COLON;
        case ';':
            return Type.SEMICOLON;
        default:
            return Type.OPERATOR;
        }
    }

    private void skipBlanks() {

        int end = pos;
        while (end < line.length() && Character.isWhitespace(line.charAt(end))) {
            end++;
        }

        if (end > pos) {
            add(Type.BLANKS, end);
        }
    }

    private void add(Type type, int end) {
        add(type, end, true, true);
    }

    private void add(Type type, int end, boolean isStart, boolean isEnd) {

        RpgToken token = new RpgToken(type, line, lineIndex, pos, end, isStart, isEnd);
        tokens.add(token);
        pos = end;

        if (type != Type.BLANKS && type != Type.COMMENT) {
            isSql = isSql || isBehindExec && token.is(Type.WORD, SQL);
            isBehindExec = isStartOfStatement && token.is(Type.WORD, EXEC);
            isStartOfStatement = false;
        }
    }
}
