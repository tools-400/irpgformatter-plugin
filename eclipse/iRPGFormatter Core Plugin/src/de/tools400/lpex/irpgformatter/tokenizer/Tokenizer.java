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
import java.util.Set;
import java.util.regex.Pattern;

import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.parser.StatementType;
import de.tools400.lpex.irpgformatter.preferences.FormatterConfig;
import de.tools400.lpex.irpgformatter.rules.RpgleSourceConstants;
import de.tools400.lpex.irpgformatter.utils.StringUtils;

/**
 * Parses a given string into tokens like:
 * <ul>
 * <li>DCL - DCL-*</li>
 * <li>NAME - myProcName</li>
 * <li>LITERAL - 'my literal', x'C1C2', u'00410042'</li>
 * <li>DATE_TIME_LITERAL - d'2026-11-20', t'12:00:00'</li>
 * <li>GRAPHIC_LITERAL - g'oK1K2i'</li>
 * <li>OTHER - *all'a b', 5, *hms&amp;</li>
 * <li>FUNCTION - function(...)</li>
 * <li>SPECIAL_WORD - function(parameter1: parameter2: literal: ...)</li>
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

    private static final char TAB = '\t';
    private static final char BLANK = ' ';

    /**
     * Start of a figurative constant with a literal: <code>*ALL'x..'</code>,
     * <code>*ALLG'oK1K2i'</code>, <code>*ALLU'XxxxYyyy'</code> or
     * <code>*ALLX'x1..'</code>, see ILE RPG Reference 7.3, page 204
     */
    private static final Pattern FIGURATIVE_CONSTANT_PATTERN = Pattern.compile("\\*ALL[GUX]?'", Pattern.CASE_INSENSITIVE);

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
        return tokenize(value, context, false);
    }

    /**
     * Tokenizes a statement or the parameters of a keyword, function or data
     * type.
     */
    private IToken[] tokenize(String value, StatementType context, boolean isParameters) throws RpgleFormatterException {

        List<IToken> tokens = new LinkedList<>();

        String remaining = replaceTabs(value).trim();

        TokenType tokenType = classifyToken(remaining, context, tokens, isParameters);
        IToken token = null;
        int offset = 0;

        int lengthBefore = remaining.length();
        while (remaining.length() > 0) {
            if (tokenType == TokenType.CTL) {
                token = parseControl(remaining, offset);
            } else if (tokenType == TokenType.DCL) {
                token = parseDeclaration(remaining, offset);
            } else if (tokenType == TokenType.NAME) {
                token = parseName(remaining, offset);
            } else if (tokenType == TokenType.SPECIAL_WORD) {
                token = parseSpecialWord(remaining, offset);
            } else if (tokenType == TokenType.LITERAL) {
                token = parseLiteral(remaining, offset);
            } else if (tokenType == TokenType.DATE_TIME_LITERAL || tokenType == TokenType.GRAPHIC_LITERAL) {
                token = parseLiteralAsAWhole(remaining, offset, tokenType);
            } else if (tokenType == TokenType.DATA_TYPE) {
                token = parseVariable(remaining, offset);
            } else if (tokenType == TokenType.FUNCTION) {
                token = parseFunction(remaining, offset);
            } else if (tokenType == TokenType.KEYWORD) {
                token = parseKeyword(remaining, offset);
            } else if (tokenType == TokenType.EOL) {
                token = parseEndOfLine(remaining, offset);
            } else if (tokenType == TokenType.COMMENT) {
                token = parseComment(remaining, offset);
            } else if (tokenType == TokenType.OTHER) {
                token = parseOther(remaining, offset);
            } else {
                throw new RpgleFormatterException("Unknown token type: " + tokenType.name());
            }
            if (token != null) {

                offset = offset + token.getRawLength();
                remaining = remaining.substring(token.getRawLength()).trim();

                tokens.add(token);

                if (lengthBefore == remaining.length()) {
                    throw new RpgleFormatterException("Endless loop in tokenizer detected.");
                }

                token = null;
                tokenType = classifyToken(remaining, context, tokens, isParameters);
            } else {
                throw new RpgleFormatterException("No token found!");
            }
        }

        return tokens.toArray(new IToken[0]);
    }

    /**
     * Replaces each tab outside of literals and comments with one blank,
     * because the compiler accepts it as a separator, too. The text keeps its
     * length, so that the offsets of the tokens are right.
     */
    private static String replaceTabs(String value) {

        if (value.indexOf(TAB) < 0) {
            return value;
        }

        StringBuilder buffer = new StringBuilder(value);
        for (int i = 0; i < value.length(); i++) {
            if (value.startsWith(SINGLE_QUOTE, i)) {
                i = findEndOfLiteral(value, i) - 1;
            } else if (value.startsWith(COMMENT, i)) {
                break;
            } else if (value.charAt(i) == TAB) {
                buffer.setCharAt(i, BLANK);
            }
        }

        return buffer.toString();
    }

    private IToken parseControl(String line, int offset) {

        int i = findEndOfToken(line);

        String value = line.substring(0, i);

        int rawLength = value.length();
        rawLength = skipSpaceAndColon(line.substring(i)) + i;
        IToken token = new CtlToken(value, line.substring(0, rawLength), offset);

        return token;
    }

    private IToken parseDeclaration(String line, int offset) {

        int i = findEndOfToken(line);

        String value = line.substring(0, i);

        int rawLength = value.length();
        rawLength = skipSpaceAndColon(line.substring(i)) + i;
        IToken token = new DeclToken(value, line.substring(0, rawLength), offset);

        return token;
    }

    private IToken parseName(String line, int offset) {

        int i = findEndOfToken(line);

        String value = line.substring(0, i);

        int rawLength = value.length();
        rawLength = skipSpaceAndColon(line.substring(i)) + i;
        IToken token = new NameToken(value, line.substring(0, rawLength), offset);

        return token;
    }

    private IToken parseOther(String line, int offset) {

        int i = findEndOfToken(line);

        String value = line.substring(0, i);

        int rawLength = value.length();
        rawLength = skipSpaceAndColon(line.substring(i)) + i;
        IToken token = new OtherToken(value, line.substring(0, rawLength), offset);

        return token;
    }

    private IToken parseSpecialWord(String line, int offset) {

        int i = findEndOfToken(line);

        String value = line.substring(0, i);

        int rawLength = value.length();
        rawLength = skipSpaceAndColon(line.substring(i)) + i;
        IToken token = new SpecialWordToken(value, line.substring(0, rawLength), offset);

        return token;
    }

    /**
     * Returns the index behind the token, that starts the line. The literal of
     * a figurative constant, such as <code>*all'a: b'</code>, belongs to the
     * token with its blanks, colons, brackets and semicolons.
     */
    private int findEndOfToken(String line) {

        String currentChar;
        int i;
        for (i = 0; i < line.length(); i++) {
            currentChar = line.substring(i, i + 1);
            if (SPACE.equals(currentChar)) {
                i++;
                break;
            } else if (COLON.equals(currentChar) || OPEN_BRACKET.equals(currentChar) || SEMICOLON.equals(currentChar)) {
                break;
            } else if (SINGLE_QUOTE.equals(currentChar)) {
                i = findEndOfLiteral(line, i) - 1;
            }
        }
        return i;
    }

    private IToken parseLiteral(String line, int offset) {

        int i = findEndOfLiteral(line, 0);
        String value = line.substring(0, i);

        int rawLength = skipSpaceAndColon(line.substring(i)) + i;
        IToken token = new LiteralToken(value, line.substring(0, rawLength), offset);

        return token;
    }

    /**
     * Parses a date, time, timestamp or graphic literal as a whole, so that its
     * blanks and colons, e.g. of <code>t'12:00:00'</code>, are no separators.
     */
    private IToken parseLiteralAsAWhole(String line, int offset, TokenType type) {

        int i = findEndOfLiteral(line, 0);
        String value = line.substring(0, i);

        int rawLength = skipSpaceAndColon(line.substring(i)) + i;
        String rawValue = line.substring(0, rawLength);

        if (type == TokenType.GRAPHIC_LITERAL) {
            return new GraphicLiteralToken(value, rawValue, offset);
        }

        return new DateTimeLiteralToken(value, rawValue, offset);
    }

    /**
     * Returns the index behind the literal, that starts with the first single
     * quote at or after the given index. Two single quotes inside the literal
     * are an escaped quote.
     *
     * @return index behind the closing quote or the length of the line, if the
     *         literal is not closed
     */
    private static int findEndOfLiteral(String line, int start) {

        boolean insideLiteral = false;

        for (int i = start; i < line.length(); i++) {
            if (line.startsWith(SINGLE_QUOTE, i)) {
                if (!insideLiteral) {
                    // Opening quote
                    insideLiteral = true;
                } else if (line.startsWith(SINGLE_QUOTE, i + 1)) {
                    // Escaped single quote inside literal — skip next quote
                    i++;
                } else {
                    // Closing quote
                    return i + 1;
                }
            }
        }

        return line.length();
    }

    private IToken parseVariable(String line, int offset) throws RpgleFormatterException {
        return parseTokenWithArgs(line, offset, TokenType.DATA_TYPE);
    }

    private IToken parseFunction(String line, int offset) throws RpgleFormatterException {
        return parseTokenWithArgs(line, offset, TokenType.FUNCTION);
    }

    private IToken parseKeyword(String line, int offset) throws RpgleFormatterException {
        return parseTokenWithArgs(line, offset, TokenType.KEYWORD);
    }

    private IToken parseTokenWithArgs(String line, int offset, TokenType type) throws RpgleFormatterException {

        int endOfName = findEndOfName(line);
        String name = line.substring(0, endOfName);

        String parameters = "";
        int end = endOfName;
        if (line.startsWith(OPEN_BRACKET, endOfName)) {
            int closeBracket = findCloseBracket(line, endOfName);
            parameters = line.substring(endOfName + 1, closeBracket);
            end = Math.min(closeBracket + 1, line.length());
        }

        int rawLength = skipSpaceAndColon(line.substring(end)) + end;
        String rawValue = line.substring(0, rawLength);

        IToken token = createToken(type, name, rawValue, offset);

        if (parameters.length() > 0) {
            IToken[] argTokens = tokenize(parameters, null, true);
            for (IToken argToken : argTokens) {
                token.addChild(argToken);
            }
        }

        return token;
    }

    /**
     * Returns the end of the name of a keyword, function or data type: the
     * index of the opening bracket of its arguments, of the semicolon or blank
     * behind a name without arguments or the length of the line, e.g. for
     * <code>char</code> inside <code>overlay(char)</code>. Blanks before the
     * opening bracket belong to the name.
     */
    private static int findEndOfName(String line) {

        for (int i = 0; i < line.length(); i++) {
            if (line.startsWith(OPEN_BRACKET, i) || line.startsWith(SEMICOLON, i)) {
                return i;
            }
            if (line.startsWith(SPACE, i) && !line.substring(i).trim().startsWith(OPEN_BRACKET)) {
                return i;
            }
        }

        return line.length();
    }

    /**
     * Returns the index of the bracket, that closes the given opening bracket,
     * or the length of the line, if it is not closed. A literal is skipped as a
     * whole, so that its brackets do not count, e.g. in <code>inz(')')</code>.
     */
    private static int findCloseBracket(String line, int openBracket) {

        int bracketDepth = 0;
        for (int i = openBracket; i < line.length(); i++) {
            if (line.startsWith(SINGLE_QUOTE, i)) {
                i = findEndOfLiteral(line, i) - 1;
            } else if (line.startsWith(OPEN_BRACKET, i)) {
                bracketDepth++;
            } else if (line.startsWith(CLOSE_BRACKET, i)) {
                bracketDepth--;
                if (bracketDepth == 0) {
                    return i;
                }
            }
        }

        return line.length();
    }

    private IToken createToken(TokenType type, String value, String rawValue, int offset) {
        if (type == TokenType.KEYWORD) {
            return new KeywordToken(value, rawValue, offset);
        } else if (type == TokenType.DATA_TYPE) {
            return new DataTypeToken(value, rawValue, offset);
        } else {
            return new FunctionToken(value, rawValue, offset);
        }
    }

    private IToken parseComment(String line, int offset) {

        IToken token = new CommentToken(line.trim(), line, offset);

        return token;
    }

    private IToken parseEndOfLine(String line, int offset) {

        String currentChar = null;

        int i;
        for (i = 0; i < line.length(); i++) {
            currentChar = line.substring(i, i + 1);
            if (SEMICOLON.equals(currentChar)) {
                i++;
                break;
            }
        }

        String value = line.substring(0, i);
        int rawLength = skipSpaceAndColon(line.substring(i)) + i;
        IToken token = new EolToken(value, line.substring(0, rawLength), offset);

        return token;
    }

    private int skipSpaceAndColon(String line) {

        String currentChar;
        for (int i = 0; i < line.length(); i++) {
            currentChar = line.substring(i, i + 1);
            if (!SPACE.equals(currentChar) && !COLON.equals(currentChar)) {
                return i;
            }
        }

        return line.length();
    }

    private TokenType classifyToken(String line, StatementType context, List<IToken> previousTokens, boolean isParameter) {

        if (StringUtils.isNullOrEmpty(line)) {
            return null;
        }

        if (!isParameter) {
            if (line.toUpperCase(Locale.ROOT).startsWith("CTL-OPT")) {
                return TokenType.CTL;
            } else if (line.toUpperCase(Locale.ROOT).startsWith("DCL-") || line.toUpperCase(Locale.ROOT).startsWith("END-")) {
                return TokenType.DCL;
            }
        }

        if (line.startsWith(COMMENT)) {
            return TokenType.COMMENT;
        } else if (checkEndOfLine(line)) {
            return TokenType.EOL;
        } else if (checkLiteral(line)) {
            return TokenType.LITERAL;
        } else if (checkDateTime(line)) {
            return TokenType.DATE_TIME_LITERAL;
        } else if (checkGraphic(line)) {
            return TokenType.GRAPHIC_LITERAL;
        } else if (FIGURATIVE_CONSTANT_PATTERN.matcher(line).lookingAt()) {
            return TokenType.OTHER;
        } else if (checkSpecialWord(line)) {
            return TokenType.SPECIAL_WORD;
        }

        // At positions where RPGLE syntax requires a name (e.g. the first
        // token of a sub-field, or the second token of a dcl-* statement),
        // force NAME classification when the text matches a name pattern.
        // This prevents identifiers that happen to match a reserved keyword
        // (such as CCSID) from being misclassified as KEYWORD.
        if (mustBeNameToken(context, previousTokens) && checkNameToken(line)) {
            return TokenType.NAME;
        }

        // A parameter is never a keyword or a data type, but a name can be
        // spelled like one.
        if (!isParameter) {
            if (checkKeyword(line)) {
                return TokenType.KEYWORD;
            } else if (checkDataType(line)) {
                return TokenType.DATA_TYPE;
            }
        }

        if (checkFunction(line)) {
            return TokenType.FUNCTION;
        } else if (checkNameToken(line)) {
            return TokenType.NAME;
        }

        // Tokens of type:
        // -> numeric values of data types

        return TokenType.OTHER;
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

    /**
     * Returns <code>true</code>, if the line starts with a date, time or
     * timestamp literal: <code>d'</code>, <code>t'</code> or <code>z'</code>,
     * in upper or lower case.
     */
    private boolean checkDateTime(String line) {

        if (line.length() < 2 || line.charAt(1) != '\'') {
            return false;
        }

        switch (Character.toUpperCase(line.charAt(0))) {
        case 'D':
        case 'T':
        case 'Z':
            return true;
        default:
            return false;
        }
    }

    /**
     * Returns <code>true</code>, if the line starts with a graphic literal:
     * <code>g'</code> in upper or lower case.
     */
    private boolean checkGraphic(String line) {
        return line.length() >= 2 && line.charAt(1) == '\'' && Character.toUpperCase(line.charAt(0)) == 'G';
    }

    private boolean checkEndOfLine(String line) {

        if (line.length() == 0) {
            return false;
        }

        if (line.startsWith(SEMICOLON)) {
            return true;
        }

        return false;
    }

    private boolean checkLiteral(String line) {

        if (line.length() == 0) {
            return false;
        }

        if (line.startsWith(SINGLE_QUOTE) || LiteralToken.getDigitsPerCharacter(line) > 0) {
            return true;
        }

        return false;
    }

    private boolean checkNameToken(String line) {

        // The first character of the name must be alphabetic. This includes the
        // characters $, #, and @, which appear as different symbols on some
        // code pages, see NAME_SYMBOLS, or as letters, e.g. # is Æ in CCSID
        // 277.
        final String firstChars = NAME_SYMBOLS + "ÄÅÆÐÑÖØàİŞa-z";

        // The remaining characters must be alphabetic or numeric. This includes
        // the underscore (_).
        final String otherChars = firstChars + "_0-9";

        if (line.length() == 0) {
            return false;
        }

        int i = findEndOfToken(line);

        // Check first character
        String pattern = String.format("(?i)^(?:(?:[%s]{1})(?:[%s]*))$", firstChars, otherChars);
        String name = StringUtils.trimR(line.substring(0, i));
        if (name.matches(pattern)) {
            return true;
        }

        return false;
    }

    private boolean checkSpecialWord(String line) {

        if (!line.startsWith(ASTERISK)) {
            return false;
        }

        String specialWord = line;

        String currentChar;
        for (int i = 0; i < line.length(); i++) {
            currentChar = line.substring(i, i + 1);
            if (SPACE.equals(currentChar) || COLON.equals(currentChar) || CLOSE_BRACKET.equals(currentChar) || SEMICOLON.equals(currentChar)) {
                specialWord = line.substring(0, i);
                break;
            }
        }

        Set<String> specialWordKeys = config.getSpecialWords().keySet();
        if (specialWordKeys.contains(specialWord.toUpperCase(Locale.ROOT))) {
            return true;
        }

        return false;
    }

    private boolean checkFunction(String line) {

        String currentChar;
        for (int i = 0; i < line.length(); i++) {
            currentChar = line.substring(i, i + 1);
            if (SPACE.equals(currentChar)) {
                // function must have parameters
                if (line.substring(i).trim().startsWith(OPEN_BRACKET)) {
                    i = StringUtils.skipLeadingSpaces(line, i) - 1;
                } else {
                    return false;
                }
            } else if (SEMICOLON.equals(currentChar)) {
                // function must have parameters
                return false;
            } else if (OPEN_BRACKET.equals(currentChar)) {
                return true;
            }
        }

        return false;
    }

    private boolean checkKeyword(String line) {

        String keyword = line;

        String currentChar;
        for (int i = 0; i < line.length(); i++) {
            currentChar = line.substring(i, i + 1);
            if (SPACE.equals(currentChar)) {
                // function must have parameters
                if (line.substring(i).trim().startsWith(OPEN_BRACKET)) {
                    i = StringUtils.skipLeadingSpaces(line, i) - 1;
                } else {
                    keyword = line.substring(0, i).trim();
                    break;
                }
            } else if (SEMICOLON.equals(currentChar)) {
                // keywords without parameters, e.g. 'nomain' or 'qualified'
                keyword = line.substring(0, i).trim();
                break;
            } else if (OPEN_BRACKET.equals(currentChar)) {
                keyword = line.substring(0, i).trim();
                break;
            }
        }

        Set<String> keywordKeys = config.getKeywords().keySet();
        if (keywordKeys.contains(keyword.toUpperCase(Locale.ROOT))) {
            return true;
        }

        return false;
    }

    private boolean checkDataType(String line) {

        String dataType = line;

        String currentChar;
        for (int i = 0; i < line.length(); i++) {
            currentChar = line.substring(i, i + 1);
            if (SPACE.equals(currentChar) || SEMICOLON.equals(currentChar)) {
                // data types without parameters, e.g. 'ind' or 'float'
                dataType = line.substring(0, i);
                break;
            } else if (OPEN_BRACKET.equals(currentChar)) {
                dataType = line.substring(0, i);
                break;
            }
        }

        Set<String> dataTypeKeys = config.getDataTypes().keySet();
        if (dataTypeKeys.contains(dataType.toUpperCase(Locale.ROOT))) {
            return true;
        }

        return false;
    }
}
