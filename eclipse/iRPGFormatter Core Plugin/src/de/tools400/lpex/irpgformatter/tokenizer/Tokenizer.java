/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.tokenizer;

import java.util.LinkedList;
import java.util.List;
import java.util.Locale;

import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.lexer.RpgLexer;
import de.tools400.lpex.irpgformatter.lexer.RpgToken;
import de.tools400.lpex.irpgformatter.lexer.RpgToken.Type;
import de.tools400.lpex.irpgformatter.parser.StatementType;
import de.tools400.lpex.irpgformatter.preferences.FormatterConfig;
import de.tools400.lpex.irpgformatter.rules.RpgleSourceConstants;
import de.tools400.lpex.irpgformatter.rules.casing.FormatSpecialWordsRule;
import de.tools400.lpex.irpgformatter.utils.StringUtils;

/**
 * Parses a given string into tokens like:
 * <ul>
 * <li>DCL - DCL-*</li>
 * <li>NAME - myProcName</li>
 * <li>LITERAL - 'my literal', x'C1C2', u'00410042'</li>
 * <li>DATE_TIME_LITERAL - d'2026-11-20', t'12:00:00'</li>
 * <li>GRAPHIC_LITERAL - g'oK1K2i'</li>
 * <li>OTHER - 5</li>
 * <li>FUNCTION - function(...)</li>
 * <li>SPECIAL_WORD - *omit, *hms&amp;, *all'a b'</li>
 * </ul>
 * Function parameters are stored as children of a function. Example parameters:
 * <ul>
 * <li>Keywords: DATE(*ISO), ALWNULL(*USRCTL), OPTIONS(*STRING)</li>
 * <li>Literals: COPYRIGHT('Copyright 2026, My Company')</li>
 * <li>Names: EXTPROC(pProcPointer)</li>
 * </ul>
 * A parameter is never a keyword or a data type. A name, that is spelled like
 * one, is a NAME, such as <code>text</code> in <code>like(text)</code>, or a
 * FUNCTION, if it has an index, such as <code>value(3)</code>.
 */
public class Tokenizer implements RpgleSourceConstants {

    /**
     * Characters, with which the value of a constant can start directly behind
     * its name, such as in <code>dcl-c A'abc'</code>, <code>A*on</code>,
     * <code>A-5</code>, <code>A,5</code> or <code>A%size(b)</code> (tested on
     * IBM i 7.5, see DEVELOPMENT.md)
     */
    private static final String START_OF_VALUE = "'*+-,%";

    private final FormatterConfig config;

    public Tokenizer(FormatterConfig config) {
        this.config = config;
    }

    public IToken[] tokenize(String value) throws RpgleFormatterException {
        return tokenize(value, null);
    }

    /**
     * Tokenizes <code>value</code> with awareness of the surrounding statement
     * type. Some token positions in RPGLE are unambiguously names (e.g. the
     * first token of a sub-field — or the second token, if the optional
     * <code>DCL-SUBF</code> prefix is present — or the second token of a
     * <code>dcl-*</code> statement). Without context, an identifier that
     * happens to match a reserved keyword (such as <code>CCSID</code>) would be
     * misclassified as <code>KEYWORD</code>. Passing the statement type lets
     * the tokenizer force a <code>NAME</code> classification at those
     * positions.
     * <p>
     * A tab outside of literals and comments separates tokens like a blank.
     * </p>
     *
     * @param value the source text of the statement
     * @param context the statement type the line was identified as; pass
     *        <code>null</code> (or {@link StatementType#OTHER}) to disable
     *        forced-name handling
     */
    public IToken[] tokenize(String value, StatementType context) throws RpgleFormatterException {

        String text = value.trim();
        List<RpgToken> tokens = RpgLexer.tokenize(text);

        return new Parser(replaceTabs(text, tokens), tokens).parse(0, tokens.size(), context, false);
    }

    /**
     * Replaces each tab outside of literals and comments with one blank,
     * because the compiler accepts it as a separator, too. The text keeps its
     * length, so that the offsets of the tokens are right.
     */
    private static String replaceTabs(String text, List<RpgToken> tokens) {

        StringBuilder buffer = new StringBuilder(text);
        for (RpgToken token : tokens) {
            if (token.is(Type.BLANKS)) {
                buffer.replace(token.getStart(), token.getEnd(), StringUtils.spaces(token.getEnd() - token.getStart()));
            }
        }

        return buffer.toString();
    }

    /**
     * Builds the tokens of a declaration from the tokens of {@link RpgLexer}.
     * All indexes are indexes of these tokens.
     */
    private final class Parser {

        private final String text;
        private final List<RpgToken> lexerTokens;

        private Parser(String text, List<RpgToken> lexerTokens) {
            this.text = text;
            this.lexerTokens = lexerTokens;
        }

        /**
         * Parses a statement or the parameters of a keyword, function or data
         * type.
         */
        private IToken[] parse(int from, int to, StatementType context, boolean isParameters) throws RpgleFormatterException {

            List<IToken> result = new LinkedList<>();

            int end = to;
            while (end > from && is(end - 1, Type.BLANKS)) {
                end--;
            }

            int i = from < end && is(from, Type.BLANKS) ? from + 1 : from;
            int offset = 0;
            while (i < end) {
                TokenType type = classify(i, end, context, result, isParameters);
                int endOfToken = findEnd(type, i, end);
                int next = endOfToken;
                while (next < end && (is(next, Type.BLANKS) || is(next, Type.COLON))) {
                    next++;
                }
                if (next == i) {
                    throw new RpgleFormatterException("Endless loop in tokenizer detected.");
                }

                IToken token = createToken(type, i, endOfToken, getText(i, next), offset);
                result.add(token);
                offset += token.getRawLength();
                i = next;
            }

            return result.toArray(new IToken[0]);
        }

        private IToken createToken(TokenType type, int start, int end, String rawValue, int offset) throws RpgleFormatterException {

            String value = getText(start, end);
            switch (type) {
            case CTL:
                return new CtlToken(value, rawValue, offset);
            case DCL:
                return new DeclToken(value, rawValue, offset);
            case NAME:
                return new NameToken(value, rawValue, offset);
            case SPECIAL_WORD:
                return new SpecialWordToken(value, rawValue, offset);
            case LITERAL:
                return new LiteralToken(value, rawValue, offset);
            case DATE_TIME_LITERAL:
                return new DateTimeLiteralToken(value, rawValue, offset);
            case GRAPHIC_LITERAL:
                return new GraphicLiteralToken(value, rawValue, offset);
            case EOL:
                return new EolToken(value, rawValue, offset);
            case COMMENT:
                return new CommentToken(value, rawValue, offset);
            case KEYWORD:
            case DATA_TYPE:
            case FUNCTION:
                return createTokenWithParameters(type, start, end, rawValue, offset);
            default:
                return new OtherToken(value, rawValue, offset);
            }
        }

        private IToken createTokenWithParameters(TokenType type, int start, int end, String rawValue, int offset) throws RpgleFormatterException {

            int endOfName = findEndOfName(start, end);
            String name = getText(start, endOfName);

            IToken token;
            if (type == TokenType.KEYWORD) {
                token = new KeywordToken(name, rawValue, offset);
            } else if (type == TokenType.DATA_TYPE) {
                token = new DataTypeToken(name, rawValue, offset);
            } else {
                token = new FunctionToken(name, rawValue, offset);
            }

            if (endOfName < end) {
                int endOfParameters = is(end - 1, Type.CLOSE_BRACKET) && findEndOfBrackets(endOfName, end) == end ? end - 1 : end;
                for (IToken parameter : parse(endOfName + 1, endOfParameters, null, true)) {
                    token.addChild(parameter);
                }
            }

            return token;
        }

        private TokenType classify(int i, int end, StatementType context, List<IToken> previousTokens, boolean isParameter) {

            int start = lexerTokens.get(i).getStart();
            if (!isParameter) {
                if (text.regionMatches(true, start, "CTL-OPT", 0, 7)) {
                    return TokenType.CTL;
                } else if (text.regionMatches(true, start, "DCL-", 0, 4) || text.regionMatches(true, start, "END-", 0, 4)) {
                    return TokenType.DCL;
                }
            }

            if (is(i, Type.COMMENT)) {
                return TokenType.COMMENT;
            } else if (is(i, Type.SEMICOLON)) {
                return TokenType.EOL;
            }

            TokenType literalType = getLiteralType(i, end);
            if (literalType != null) {
                return literalType;
            }

            String word = getText(i, findEndOfWord(i, end));
            if (word.startsWith(ASTERISK)) {
                // An indicator with an index, such as *IN(3), is a function.
                int endOfWord = findEndOfWord(i, end);
                boolean isFunction = endOfWord < end && is(endOfWord, Type.OPEN_BRACKET);
                if (!isFunction && FormatSpecialWordsRule.findSpecialWord(word, config.getSpecialWords()) != null) {
                    return TokenType.SPECIAL_WORD;
                } else if (endOfWord < end && is(endOfWord, Type.LITERAL) && word.matches("(?i)\\*ALL[GUX]?")) {
                    // *ALL is not in the word list
                    return TokenType.OTHER;
                }
            }

            // At positions where RPGLE syntax requires a name (e.g. the first
            // token of a sub-field, or the second token of a dcl-* statement),
            // force NAME classification when the text matches a name pattern.
            // This prevents identifiers that happen to match a reserved keyword
            // (such as CCSID) from being misclassified as KEYWORD.
            if (mustBeNameToken(context, previousTokens) && isName(getText(i, findEndOfNameToken(i, end)))) {
                return TokenType.NAME;
            }

            // A parameter is never a keyword or a data type, but a name can be
            // spelled like one.
            if (!isParameter) {
                if (config.getKeywords().containsKey(word.toUpperCase(Locale.ROOT))) {
                    return TokenType.KEYWORD;
                } else if (config.getDataTypes().containsKey(word.toUpperCase(Locale.ROOT))) {
                    return TokenType.DATA_TYPE;
                }
            }

            int behindWord = findEndOfWord(i, end);
            if (behindWord < end && is(behindWord, Type.BLANKS)) {
                behindWord++;
            }
            if (behindWord < end && is(behindWord, Type.OPEN_BRACKET)) {
                return TokenType.FUNCTION;
            } else if (isName(getText(i, findEndOfToken(i, end)))) {
                return TokenType.NAME;
            }

            // Tokens of type:
            // -> numeric values of data types

            return TokenType.OTHER;
        }

        /**
         * Returns the type of the literal, that starts at the index, or
         * <code>null</code>.
         */
        private TokenType getLiteralType(int i, int end) {

            if (is(i, Type.LITERAL)) {
                return TokenType.LITERAL;
            }

            if (i + 1 >= end || !is(i + 1, Type.LITERAL)) {
                return null;
            }

            switch (getText(i, i + 1).toUpperCase(Locale.ROOT)) {
            case "X":
            case "U":
                return TokenType.LITERAL;
            case "D":
            case "T":
            case "Z":
                return TokenType.DATE_TIME_LITERAL;
            case "G":
                return TokenType.GRAPHIC_LITERAL;
            default:
                return null;
            }
        }

        private int findEnd(TokenType type, int i, int end) {

            switch (type) {
            case LITERAL:
            case DATE_TIME_LITERAL:
            case GRAPHIC_LITERAL:
                return is(i, Type.LITERAL) ? i + 1 : i + 2;
            case EOL:
            case COMMENT:
                return i + 1;
            case NAME:
                return findEndOfNameToken(i, end);
            case KEYWORD:
            case DATA_TYPE:
            case FUNCTION:
                int endOfName = findEndOfName(i, end);
                return endOfName < end && is(endOfName, Type.OPEN_BRACKET) ? findEndOfBrackets(endOfName, end) : endOfName;
            default:
                return findEndOfToken(i, end);
            }
        }

        /** The end of the word: a blank, bracket, colon, semicolon or quote. */
        private int findEndOfWord(int start, int end) {
            return find(start, end, Type.BLANKS, Type.OPEN_BRACKET, Type.CLOSE_BRACKET, Type.COLON, Type.SEMICOLON, Type.LITERAL);
        }

        /**
         * The literal of a figurative constant, such as
         * <code>*all'a: b'</code>, belongs to the token.
         */
        private int findEndOfToken(int start, int end) {
            return find(start, end, Type.BLANKS, Type.OPEN_BRACKET, Type.COLON, Type.SEMICOLON);
        }

        /**
         * The name of a constant ends, where its value follows without a blank.
         */
        private int findEndOfNameToken(int start, int end) {

            int endOfToken = findEndOfToken(start, end);
            for (int i = start + 1; i < endOfToken; i++) {
                if (START_OF_VALUE.indexOf(text.charAt(lexerTokens.get(i).getStart())) >= 0) {
                    return i;
                }
            }

            return endOfToken;
        }

        /**
         * Returns the end of the name of a keyword, function or data type: the
         * index of the opening bracket of its arguments, of the semicolon or
         * blank behind a name without arguments. Blanks before the opening
         * bracket belong to the name.
         */
        private int findEndOfName(int start, int end) {

            int i = find(start, end, Type.BLANKS, Type.OPEN_BRACKET, Type.SEMICOLON);
            boolean isBracketBehindBlank = i + 1 < end && is(i, Type.BLANKS) && is(i + 1, Type.OPEN_BRACKET);

            return isBracketBehindBlank ? i + 1 : i;
        }

        private int findEndOfBrackets(int openBracket, int end) {

            int depth = 0;
            for (int i = openBracket; i < end; i++) {
                if (is(i, Type.OPEN_BRACKET)) {
                    depth++;
                } else if (is(i, Type.CLOSE_BRACKET)) {
                    depth--;
                    if (depth == 0) {
                        return i + 1;
                    }
                }
            }

            return end;
        }

        private int find(int start, int end, Type... types) {

            for (int i = start; i < end; i++) {
                for (Type type : types) {
                    if (is(i, type)) {
                        return i;
                    }
                }
            }

            return end;
        }

        private boolean is(int index, Type type) {
            return lexerTokens.get(index).is(type);
        }

        private String getText(int from, int to) {
            return from == to ? "" : text.substring(lexerTokens.get(from).getStart(), lexerTokens.get(to - 1).getEnd());
        }
    }

    /**
     * Returns <code>true</code> if the next token to be classified within a
     * statement of type <code>context</code> must be a NAME token according to
     * RPGLE syntax — regardless of whether the text happens to match a reserved
     * keyword. The decision is based on the tokens that have already been
     * collected for the current statement.
     */
    private boolean mustBeNameToken(StatementType context, List<IToken> previousTokens) {

        if (context == null) {
            return false;
        }

        switch (context) {
        case DCL_SUBF:
            // Sub-fields start with the field name. An optional leading
            // DCL-* token (e.g. `DCL-SUBF`) shifts the name to the next
            // position.
            return previousTokens.isEmpty() || isBehindDeclarationType(previousTokens);
        case DCL_S:
        case DCL_F:
        case DCL_C:
        case DCL_DS:
        case DCL_PR:
        case DCL_PI:
        case DCL_PROC:
        case DCL_ENUM:
        case END_DS:
        case END_PR:
        case END_PI:
        case END_PROC:
        case END_ENUM:
            // dcl-<kind> <name> ... — the name is the second token. It also
            // follows an end-<kind>, that may end the block in the same
            // statement, e.g. `dcl-ds <name> extname('F') end-ds <name>`.
            return isBehindDeclarationType(previousTokens);
        default:
            return false;
        }
    }

    private static boolean isBehindDeclarationType(List<IToken> previousTokens) {
        return !previousTokens.isEmpty() && previousTokens.get(previousTokens.size() - 1).getType() == TokenType.DCL;
    }

    private static boolean isName(String name) {

        // The first character of the name must be alphabetic. This includes the
        // characters $, #, and @, which appear as different symbols on some
        // code pages, see NAME_SYMBOLS, or as letters, e.g. # is Æ in CCSID
        // 277.
        final String firstChars = NAME_SYMBOLS + "ÄÅÆÐÑÖØàİŞa-z";

        // The remaining characters must be alphabetic or numeric. This includes
        // the underscore (_).
        return name.matches("(?i)[" + firstChars + "][" + firstChars + "_0-9]*");
    }
}
