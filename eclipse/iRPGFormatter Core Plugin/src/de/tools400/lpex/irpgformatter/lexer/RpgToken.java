/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.lexer;

/**
 * A word, literal, comment or character of a statement with its position in the
 * line. It never spans lines: each part of a continued literal is a token.
 */
public final class RpgToken {

    public enum Type {
        BLANKS,
        /** Name, qualified name or number */
        WORD,
        BUILT_IN_FUNCTION,
        /** Literal without the prefix of, for example, <code>x'C1'</code> */
        LITERAL,
        /** SQL only */
        DELIMITED_IDENTIFIER,
        COMMENT,
        /**
         * <code>/IF</code>, <code>/ELSEIF</code>, <code>/ELSE</code>,
         * <code>/ENDIF</code>
         */
        DIRECTIVE,
        /** Three dots, that continue a name on the next line */
        ELLIPSIS,
        OPEN_BRACKET,
        CLOSE_BRACKET,
        COLON,
        SEMICOLON,
        /** Any other character and <code>**</code> */
        OPERATOR
    }

    private final Type type;
    private final String line;
    private final int lineIndex;
    private final int start;
    private final int end;
    private final boolean isStart;
    private final boolean isEnd;

    RpgToken(Type type, String line, int lineIndex, int start, int end, boolean isStart, boolean isEnd) {
        this.type = type;
        this.line = line;
        this.lineIndex = lineIndex;
        this.start = start;
        this.end = end;
        this.isStart = isStart;
        this.isEnd = isEnd;
    }

    public Type getType() {
        return type;
    }

    public boolean is(Type aType) {
        return type == aType;
    }

    public boolean is(Type aType, String text) {
        return type == aType && getText().equalsIgnoreCase(text);
    }

    public int getLineIndex() {
        return lineIndex;
    }

    public int getStart() {
        return start;
    }

    public int getEnd() {
        return end;
    }

    public String getText() {
        return line.substring(start, end);
    }

    /**
     * Returns <code>false</code> for a part of a literal, delimited identifier
     * or block comment, that starts or ends on another line.
     */
    public boolean isComplete() {
        return isStart && isEnd;
    }

    /**
     * Returns the plus or hyphen, that continues the literal on the next line,
     * or an empty string.
     */
    public String getContinuation() {

        return type == Type.LITERAL && !isEnd ? line.substring(end).trim() : "";
    }

    /**
     * Returns <code>true</code>, if the literal, delimited identifier or block
     * comment goes on in the next line.
     */
    public boolean isContinued() {
        return !isEnd;
    }

    /** Returns <code>true</code>, if the token follows directly. */
    public boolean isFollowedBy(RpgToken next) {
        return next != null && next.lineIndex == lineIndex && next.start == end;
    }

    @Override
    public String toString() {
        return type + " " + getText();
    }
}
