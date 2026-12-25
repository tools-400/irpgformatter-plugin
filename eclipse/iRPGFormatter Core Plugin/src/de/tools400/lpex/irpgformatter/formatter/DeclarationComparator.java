/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.formatter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import de.tools400.lpex.irpgformatter.parser.StatementType;
import de.tools400.lpex.irpgformatter.rules.RpgleSourceConstants;

/**
 * Compares a declaration before and after formatting.
 * <p>
 * A declaration is rebuilt from its tokens. If the tokenizer does not
 * understand a part of it, the formatted declaration could have another
 * meaning. The comparison therefore does not use the tokenizer.
 * </p>
 */
public final class DeclarationComparator implements RpgleSourceConstants {

    /**
     * A literal, a comment up to the end of the text, blanks or other code. The
     * quantifiers are possessive, because a long literal would overflow the
     * stack otherwise.
     */
    private static final Pattern PART_PATTERN = Pattern.compile("'(?:[^']++|'')*+'?|//.*|\\s++|[^\\s'/]++|/", Pattern.DOTALL);

    private static final Pattern CONST_PATTERN = Pattern.compile("(DCL-C \\S+) CONST\\((.*)\\);", Pattern.DOTALL);

    /**
     * Name of a constant, that is directly followed by its value, such as in
     * <code>DCL-C A'abc'</code> or <code>A-5</code> of a <code>DCL-ENUM</code>
     */
    private static final Pattern NAME_WITH_VALUE_PATTERN = Pattern.compile("^((?:DCL-[A-Z]+ )?+[^\\s'*+\\-,%():;]+)(?=['*+\\-,%])");

    private static final String DELIMITERS = OPEN_BRACKET + CLOSE_BRACKET + COLON + SEMICOLON;

    private static final String STAR_N = "*N";

    private DeclarationComparator() {
        // Utility class
    }

    /**
     * Returns <code>true</code>, if the formatted declaration differs from the
     * original one only in
     * <ul>
     * <li>the casing outside of literals and comments,</li>
     * <li>the blanks between its words and around brackets, colons and the
     * semicolon,</li>
     * <li>the changes, that the rules make: the keyword <code>CONST</code> of a
     * constant, the position of <code>CONST</code> and <code>VALUE</code> of a
     * sub-field or parameter, the name of a procedure interface, that is
     * replaced with <code>*N</code> and vice versa, and the name of an
     * <code>END-PROC</code>,</li>
     * <li>the blank between the name of a constant and its value,</li>
     * <li>a colon in front of a closing bracket, such as in
     * <code>time(*hms:)</code>: it is the default separator of the format (ILE
     * RPG Reference 7.3, page 272).</li>
     * </ul>
     *
     * @param type - the type of the declaration
     * @param original - the text of the original declaration
     * @param formatted - the text of the formatted declaration
     */
    public static boolean isSameDeclaration(StatementType type, String original, String formatted) {

        Declaration originalDeclaration = new Declaration(original);
        Declaration formattedDeclaration = new Declaration(formatted);

        if (!originalDeclaration.comment.equals(formattedDeclaration.comment)) {
            return false;
        }

        String originalCode = originalDeclaration.code;
        String formattedCode = formattedDeclaration.code;
        if (originalCode.equals(formattedCode)) {
            return true;
        }

        if (type == StatementType.DCL_C || type == StatementType.DCL_SUBF) {
            originalCode = separateName(originalCode);
            formattedCode = separateName(formattedCode);
        }

        switch (type) {
        case DCL_C:
            return removeConst(originalCode).equals(removeConst(formattedCode));
        case DCL_SUBF:
            return isSameSubField(getWords(originalCode), getWords(formattedCode));
        case DCL_PI:
            return isSameProcedureInterface(getWords(originalCode), getWords(formattedCode));
        case END_PROC:
            return removeName(getWords(originalCode)).equals(removeName(getWords(formattedCode)));
        default:
            return false;
        }
    }

    /**
     * Returns <code>dcl-c x 'abc';</code> for <code>dcl-c x'abc';</code>.
     */
    private static String separateName(String code) {
        return NAME_WITH_VALUE_PATTERN.matcher(code).replaceFirst("$1 ");
    }

    /**
     * Returns <code>dcl-c x 5;</code> for <code>dcl-c x const(5);</code>.
     */
    private static String removeConst(String code) {

        Matcher matcher = CONST_PATTERN.matcher(code);
        if (!matcher.matches()) {
            return code;
        }

        return new Declaration(matcher.group(1) + SPACE + matcher.group(2) + SEMICOLON).code;
    }

    private static boolean isSameSubField(List<String> original, List<String> formatted) {

        // The name can be spelled like the keywords CONST and VALUE.
        int numLeadingWords = original.get(0).startsWith("DCL-") ? 2 : 1;
        if (original.size() < numLeadingWords || formatted.size() < numLeadingWords
            || !original.subList(0, numLeadingWords).equals(formatted.subList(0, numLeadingWords))) {
            return false;
        }

        return getConstAndValue(original, true).equals(getConstAndValue(formatted, true))
            && getConstAndValue(original, false).equals(getConstAndValue(formatted, false));
    }

    /**
     * Returns the keywords <code>CONST</code> and <code>VALUE</code> or all
     * other words.
     */
    private static List<String> getConstAndValue(List<String> words, boolean isConstOrValue) {

        List<String> result = new ArrayList<>();
        for (String word : words) {
            if (word.matches("(?s)(?:CONST|VALUE)(?:\\(.*)?") == isConstOrValue) {
                result.add(word);
            }
        }

        return result;
    }

    private static boolean isSameProcedureInterface(List<String> original, List<String> formatted) {

        if (!removeName(original).equals(removeName(formatted))) {
            return false;
        }

        String originalName = original.get(1);
        String formattedName = formatted.get(1);

        return originalName.equals(formattedName) || STAR_N.equals(originalName) || STAR_N.equals(formattedName);
    }

    /**
     * Returns the words without the name, that is the second word.
     */
    private static List<String> removeName(List<String> words) {

        List<String> result = new ArrayList<>(words);
        if (result.size() > 1 && !SEMICOLON.equals(result.get(1))) {
            result.remove(1);
        }

        return result;
    }

    /**
     * Splits the code into its words: names, keywords with their parameters,
     * values and the semicolon.
     */
    private static List<String> getWords(String code) {

        List<String> words = new ArrayList<>();
        StringBuilder word = new StringBuilder();
        boolean insideLiteral = false;
        int depth = 0;

        for (int i = 0; i < code.length(); i++) {
            String ch = code.substring(i, i + 1);
            if (SINGLE_QUOTE.equals(ch)) {
                insideLiteral = !insideLiteral;
            }

            if (insideLiteral) {
                word.append(ch);
            } else if (depth == 0 && SPACE.equals(ch)) {
                addWord(words, word);
            } else if (depth == 0 && SEMICOLON.equals(ch)) {
                addWord(words, word);
                words.add(SEMICOLON);
            } else {
                word.append(ch);
                if (OPEN_BRACKET.equals(ch)) {
                    depth++;
                } else if (CLOSE_BRACKET.equals(ch)) {
                    depth--;
                    if (depth == 0) {
                        addWord(words, word);
                    }
                }
            }
        }

        addWord(words, word);

        return words;
    }

    private static void addWord(List<String> words, StringBuilder word) {

        if (word.length() > 0) {
            words.add(word.toString());
            word.setLength(0);
        }
    }

    /**
     * The code of a declaration in upper case and with one blank between two
     * words only, and the comment behind it.
     */
    private static final class Declaration {

        private final String code;
        private final String comment;

        private Declaration(String text) {

            StringBuilder buffer = new StringBuilder();
            String commentBehind = "";
            boolean isBehindBlank = false;

            Matcher matcher = PART_PATTERN.matcher(text);
            while (matcher.find()) {
                String part = matcher.group();
                if (part.startsWith(COMMENT)) {
                    commentBehind = part.trim();
                } else if (part.trim().isEmpty()) {
                    isBehindBlank = true;
                } else {
                    if (!part.startsWith(SINGLE_QUOTE)) {
                        part = part.toUpperCase(Locale.ROOT).replace(COLON + CLOSE_BRACKET, CLOSE_BRACKET);
                    }
                    if (part.startsWith(CLOSE_BRACKET) && endsWith(buffer, COLON)) {
                        buffer.setLength(buffer.length() - 1);
                    }
                    if (isBehindBlank && buffer.length() > 0 && !isDelimiter(buffer.charAt(buffer.length() - 1)) && !isDelimiter(part.charAt(0))) {
                        buffer.append(SPACE);
                    }
                    buffer.append(part);
                    isBehindBlank = false;
                }
            }

            this.code = buffer.toString();
            this.comment = commentBehind;
        }

        private static boolean endsWith(StringBuilder buffer, String suffix) {
            return buffer.length() > 0 && buffer.lastIndexOf(suffix) == buffer.length() - 1;
        }

        private static boolean isDelimiter(char ch) {
            return DELIMITERS.indexOf(ch) >= 0;
        }
    }
}
