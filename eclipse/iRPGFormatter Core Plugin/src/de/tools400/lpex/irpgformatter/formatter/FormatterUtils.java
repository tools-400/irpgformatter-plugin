/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.formatter;

import java.util.LinkedList;
import java.util.List;

import de.tools400.lpex.irpgformatter.parser.DirectiveType;
import de.tools400.lpex.irpgformatter.parser.StatementType;
import de.tools400.lpex.irpgformatter.preferences.FormatterConfig;
import de.tools400.lpex.irpgformatter.rules.FormattingRules;
import de.tools400.lpex.irpgformatter.rules.IFormattingRule;
import de.tools400.lpex.irpgformatter.rules.NullFormattingRule;
import de.tools400.lpex.irpgformatter.rules.RpgleSourceConstants;
import de.tools400.lpex.irpgformatter.rules.casing.FormatBuiltInFunctionRule;
import de.tools400.lpex.irpgformatter.rules.casing.FormatDataTypeRule;
import de.tools400.lpex.irpgformatter.rules.casing.FormatDeclarationTypeRule;
import de.tools400.lpex.irpgformatter.rules.casing.FormatKeywordRule;
import de.tools400.lpex.irpgformatter.rules.casing.FormatSpecialWordsRule;
import de.tools400.lpex.irpgformatter.rules.statements.FormatParameterRule;
import de.tools400.lpex.irpgformatter.rules.statements.MaximumNameLengthRule;
import de.tools400.lpex.irpgformatter.rules.statements.MinimumNameLengthRule;
import de.tools400.lpex.irpgformatter.statement.CollectedStatement;
import de.tools400.lpex.irpgformatter.tokenizer.IToken;
import de.tools400.lpex.irpgformatter.tokenizer.LiteralToken;
import de.tools400.lpex.irpgformatter.tokenizer.TokenType;
import de.tools400.lpex.irpgformatter.tokenizer.Tokenizer;
import de.tools400.lpex.irpgformatter.utils.StringUtils;

public class FormatterUtils implements RpgleSourceConstants {

    private final FormatterConfig config;
    private final FormattingRules formattingRules;
    private final MaximumNameLengthRule maxNameLengthRule;
    private final MinimumNameLengthRule minNameLengthRule;
    private final FormatParameterRule formatParameterRule;

    private ILineNumberProvider lineNumberProvider;

    /**
     * How a name or a literal is split: the continuation character at the end
     * of a part and the search for the end of a part.
     */
    private abstract static class Splitter {

        private final String continuation;

        Splitter(String continuation) {
            this.continuation = continuation;
        }

        String getContinuation() {
            return continuation;
        }

        /**
         * Returns the length of the next part of the text, that is not longer
         * than the given length.
         */
        abstract int findBreakpoint(String text, int maxLength);
    }

    private final Splitter NAME_SPLITTER = new Splitter(ELLIPSIS) {
        @Override
        int findBreakpoint(String text, int maxLength) {
            return findBreakpointInName(text, maxLength);
        }
    };

    private final Splitter LITERAL_SPLITTER = new Splitter(PLUS) {
        @Override
        int findBreakpoint(String text, int maxLength) {
            return findBreakpointInLiteral(text, maxLength);
        }
    };

    /**
     * Splits a hexadecimal or UCS-2 literal behind a whole byte or character,
     * so that no part ends in the middle of one.
     */
    private static final class HexLiteralSplitter extends Splitter {

        private final int digitsPerCharacter;

        HexLiteralSplitter(int digitsPerCharacter) {
            super(PLUS);
            this.digitsPerCharacter = digitsPerCharacter;
        }

        @Override
        int findBreakpoint(String text, int maxLength) {
            return findBreakpointInHexLiteral(text, maxLength, digitsPerCharacter);
        }
    }

    public FormatterUtils(FormatterConfig config) {
        this.config = config;
        this.formattingRules = new FormattingRules(config);
        this.maxNameLengthRule = new MaximumNameLengthRule(config);
        this.minNameLengthRule = new MinimumNameLengthRule(config);
        this.formatParameterRule = new FormatParameterRule(config);
        this.lineNumberProvider = null;
    }

    public FormatterUtils(FormatterConfig config, ILineNumberProvider lineNumberProvider) {
        this(config);
        this.lineNumberProvider = lineNumberProvider;
    }

    public FormatterConfig getConfig() {
        return config;
    }

    public FormattingRules getFormattingRules() {
        return formattingRules;
    }

    public String[] formatTokens(String line, IToken[] tokens, int defaultIndent, int maxLineLength) throws RpgleFormatterException {
        return formatTokens(line, tokens, defaultIndent, maxLineLength, null);
    }

    public String[] formatTokens(String line, IToken[] tokens, int indent, int maxLineLength, Integer subFieldAlignCol)
        throws RpgleFormatterException {

        boolean isSubField = subFieldAlignCol != null;

        int maxLength = maxLineLength - indent;

        List<String> results = new LinkedList<>();

        String formattedLine = line;
        boolean isAligned = false;

        for (int i = 0; i < tokens.length; i++) {
            IToken token = tokens[i];
            String[] tokenResults = formatToken(formattedLine, token, maxLength);

            // All lines but the last are complete; the last one takes the next
            // token.
            for (int j = 0; j < tokenResults.length - 1; j++) {
                results.add(tokenResults[j]);
            }
            formattedLine = tokenResults[tokenResults.length - 1];

            // Only the name of the sub-field is aligned, not a later name,
            // such as a keyword, that is missing in the word list.
            if (isSubField && !isAligned && (token.getType() == TokenType.NAME || isSpecialWordStarN(token))) {
                formattedLine = alignSubField(formattedLine, subFieldAlignCol);
                isAligned = true;
            }

            // Add space if not end-of-line marker.
            if (i < tokens.length - 1) {
                if (tokens[i + 1].getType() != TokenType.EOL) {
                    formattedLine = formattedLine + SPACE;
                }
            }
        }

        // Add current line to result.
        if (formattedLine.length() > 0) {
            results.add(formattedLine);
        }

        // Indent lines, if requested.
        if (indent > 0) {
            results = indentLines(results, indent);
        }

        return results.toArray(new String[0]);
    }

    /**
     * Formats a token, that follows the line.
     *
     * @return the lines; all but the last one are complete
     */
    private String[] formatToken(String line, IToken token, int maxLength) throws RpgleFormatterException {

        switch (token.getType()) {
        case CTL:
        case DCL:
            return formatDeclaration(line, token, maxLength);
        case NAME:
            return breakName(line, token, maxLength, "", "");
        case SPECIAL_WORD:
            return formatSpecialWord(line, token, maxLength);
        case LITERAL:
            return breakLiteral(line, token, maxLength, "", "");
        case FUNCTION:
            return formatFunctionWithParameters(line, token, maxLength);
        case KEYWORD:
            return formatKeywordWithParameters(line, token, maxLength);
        case DATA_TYPE:
            return formatDataTypeWithParameters(line, token, maxLength);
        case DATE_TIME_LITERAL:
        case GRAPHIC_LITERAL:
        case EOL:
        case OTHER:
            return formatNone(line, token, maxLength);
        case COMMENT:
            return formatComment(line, token, maxLength);
        default:
            throw new UnexpectedTokenException(token, getLineNumber());
        }
    }

    /**
     * Aligns the line after the name of a sub-field: pads it to the alignment
     * column, so that the data types of all sub-fields start in the same
     * column, or trims it, if the alignment column is 0. A line, that is longer
     * than the alignment column, is not padded: a name, that is too long for
     * the alignment, see {@link #computeKeywordAlignColumn}, is not aligned.
     */
    private String alignSubField(String line, int subFieldAlignCol) {

        if (config.isAlignSubFields()) {
            return StringUtils.padR(line.trim(), subFieldAlignCol);
        }

        if (subFieldAlignCol == 0) {
            return line.trim();
        }

        return line;
    }

    private static List<String> indentLines(List<String> lines, int indent) {

        String indentSpaces = StringUtils.spaces(indent);
        for (int i = 0; i < lines.size(); i++) {
            lines.set(i, indentSpaces + lines.get(i));
        }

        return lines;
    }

    private String[] formatNone(String line, IToken token, int maxLineLength) throws RpgleFormatterException {
        return formatOther(line, token, maxLineLength, new NullFormattingRule());
    }

    /**
     * Formats the comment behind the semicolon. If it does not fit into the
     * line, it gets a line of its own without an additional indent, because it
     * does not continue the statement. {@link RpgleFormatter} puts this line in
     * front of the declaration.
     */
    private String[] formatComment(String line, IToken token, int maxLineLength) throws RpgleFormatterException {

        String comment = token.getValue();
        if (line.length() + comment.length() <= maxLineLength) {
            return new String[] { line + comment };
        }

        if (comment.length() > maxLineLength) {
            throw new LineOverflowException(comment, getLineNumber());
        }

        return new String[] { StringUtils.trimR(line), comment };
    }

    private String[] formatDeclaration(String currentLine, IToken token, int maxLineLength) throws RpgleFormatterException {
        return formatOther(currentLine, token, maxLineLength,
            new FormatDeclarationTypeRule(config.getDeclarationTypes(), config.getKeywordCasingStyle()));
    }

    private String[] formatSpecialWord(String line, IToken token, int maxLineLength) throws RpgleFormatterException {
        return formatOther(line, token, maxLineLength, new FormatSpecialWordsRule(config.getSpecialWords(), config.getKeywordCasingStyle()));
    }

    private String[] formatOther(String line, IToken token, int maxLineLength, IFormattingRule formattingRule) throws RpgleFormatterException {
        List<String> parts = new LinkedList<>();

        String subIndent = getSubIndent(line);

        String value = FormattingRules.applyFormattingRule(token.getValue(), formattingRule);

        int maxLength = maxLineLength - line.length();
        if (value.length() <= maxLength) {
            parts.add(line + value);
        } else {
            // Line overflow. Trim line.
            parts.add(StringUtils.trimR(line));
            if (subIndent.length() + value.length() <= maxLineLength) {
                parts.add(subIndent + value);
            } else {
                throw new LineOverflowException(value, getLineNumber());
            }
        }

        return parts.toArray(new String[0]);
    }

    public String[] formatFunctionWithParameters(String line, IToken token, int maxLineLength) throws RpgleFormatterException {

        if (token.getType() != TokenType.FUNCTION) {
            throw new UnexpectedTokenException(token, getLineNumber());
        }

        return formatWithParameters(line, token, maxLineLength, getFunctionRule());
    }

    public String[] formatKeywordWithParameters(String line, IToken token, int maxLineLength) throws RpgleFormatterException {

        if (token.getType() != TokenType.KEYWORD) {
            throw new UnexpectedTokenException(token, getLineNumber());
        }

        if (token.haveChildren()) {
            return formatWithParameters(line, token, maxLineLength, new FormatKeywordRule(config.getKeywords(), config.getKeywordCasingStyle()));
        } else {
            return formatOther(line, token, maxLineLength, new FormatKeywordRule(config.getKeywords(), config.getKeywordCasingStyle()));
        }
    }

    public String[] formatDataTypeWithParameters(String line, IToken token, int maxLineLength) throws RpgleFormatterException {

        if (token.getType() != TokenType.DATA_TYPE) {
            throw new UnexpectedTokenException(token, getLineNumber());
        }

        if (token.haveChildren()) {
            return formatWithParameters(line, token, maxLineLength, new FormatDataTypeRule(config.getDataTypes(), config.getKeywordCasingStyle()));
        } else {
            return formatOther(line, token, maxLineLength, new FormatDataTypeRule(config.getDataTypes(), config.getKeywordCasingStyle()));
        }
    }

    public String[] formatWithParameters(String line, IToken token, int maxLineLength, IFormattingRule... formattingRule)
        throws RpgleFormatterException {
        return formatWithParameters(line, token, maxLineLength, "", "", formattingRule);
    }

    /**
     * Formats a token with its parameters. If the token is a parameter itself,
     * the prefix and the suffix are the delimiters around it. They stay with
     * the token, when it is broken.
     */
    private String[] formatWithParameters(String line, IToken token, int maxLineLength, String prefix, String suffix,
        IFormattingRule... formattingRule) throws RpgleFormatterException {

        String startKeyword = FormattingRules.applyFormattingRule(token.getValue(), formattingRule) + OPEN_BRACKET;
        String endKeyword = CLOSE_BRACKET + suffix;
        IToken[] children = token.getChildren();
        String completeFunction = prefix + startKeyword + buildParameters(children) + endKeyword;

        // Try the complete line.
        if (line.length() + completeFunction.length() <= maxLineLength) {
            return new String[] { line + completeFunction };
        }

        List<String> result = new LinkedList<>();

        String currentLine;
        if (config.isBreakBeforeKeyword()) {
            currentLine = startOnNewLine(result, line, StringUtils.trimL(prefix) + startKeyword, maxLineLength);
        } else {
            int lengthOfParameters = completeFunction.length() - endKeyword.length();
            currentLine = startOnSameLine(result, line, prefix, startKeyword, lengthOfParameters, maxLineLength);
        }

        for (String parameterLine : formatParameters(currentLine, children, maxLineLength)) {
            result.add(StringUtils.trimR(parameterLine));
        }

        closeBracket(result, endKeyword, maxLineLength);

        return result.toArray(new String[0]);
    }

    /**
     * Ends the line and starts the keyword with the opening bracket on a
     * continuation line ("break before keyword").
     *
     * @param result the complete lines; gets the ended line
     * @return the line, to which the parameters are added
     */
    private String startOnNewLine(List<String> result, String line, String startKeyword, int maxLineLength) throws RpgleFormatterException {

        if (!StringUtils.isNullOrEmpty(line)) {
            // Line overflow. Trim line.
            result.add(StringUtils.trimR(line));
        }

        String subIndent = formattingRules.createIndent(1);
        if (subIndent.length() + startKeyword.length() >= maxLineLength) {
            throw new LineOverflowException(startKeyword, getLineNumber());
        }

        return subIndent + startKeyword;
    }

    /**
     * Adds the keyword with the opening bracket to the line, if it fits, or
     * starts it on a continuation line. If the complete function would fit
     * except for the closing bracket, the parameters start on a continuation
     * line, so that the bracket does not stand alone on the next line.
     *
     * @param result the complete lines; gets the ended lines
     * @param prefix the delimiter in front of the keyword
     * @param lengthOfParameters the length of the prefix, the keyword and the
     *        parameters without the closing bracket
     * @return the line, to which the parameters are added
     */
    private String startOnSameLine(List<String> result, String line, String prefix, String startKeyword, int lengthOfParameters, int maxLineLength) {

        String subIndent = formattingRules.createIndent(1);

        String currentLine;
        if (line.length() + prefix.length() + startKeyword.length() < maxLineLength) {
            currentLine = line + prefix + startKeyword;
        } else {
            // Line overflow. Trim line.
            result.add(StringUtils.trimR(line));
            currentLine = subIndent + StringUtils.trimL(prefix) + startKeyword;
        }

        if (line.length() + lengthOfParameters <= maxLineLength) {
            // Line overflow. Trim line.
            result.add(StringUtils.trimR(currentLine));
            currentLine = subIndent;
        }

        return currentLine;
    }

    /**
     * Adds the closing bracket and the delimiter behind it to the last line or,
     * if they do not fit, on a continuation line.
     */
    private void closeBracket(List<String> result, String endKeyword, int maxLineLength) {

        int lastIndex = result.size() - 1;
        String lastLine = result.get(lastIndex);
        if (lastLine.length() + endKeyword.length() <= maxLineLength) {
            result.set(lastIndex, lastLine + endKeyword);
        } else {
            result.add(formattingRules.createIndent(1) + endKeyword);
        }
    }

    public String buildParameters(IToken[] tokens) {

        StringBuilder buffer = new StringBuilder();

        for (int i = 0; i < tokens.length; i++) {
            String parameter = formatParameter(tokens[i]);
            parameter = formatParameterRule.format(parameter, i, tokens.length);
            buffer.append(parameter);
        }

        return buffer.toString();
    }

    private String[] formatParameters(String line, IToken[] tokens, int maxLineLength) throws RpgleFormatterException {

        if (tokens.length == 0) {
            return new String[] { line };
        }

        String currentLine = line;

        List<String> result = new LinkedList<>();

        String[] parameterParts;
        for (int i = 0; i < tokens.length; i++) {

            FormatParameterRule.Delimiter delimiter = formatParameterRule.delimiterFor(i, tokens.length);
            String parameterPrefix = delimiter.getPrefix();
            String parameterSuffix = delimiter.getSuffix();

            if (i == 0) {
                parameterParts = breakParameter(currentLine, tokens[i], maxLineLength, parameterPrefix, parameterSuffix);
            } else {

                int lastIndex = result.size() - 1;
                currentLine = result.get(lastIndex);
                result.remove(lastIndex);

                parameterParts = breakParameter(currentLine, tokens[i], maxLineLength, parameterPrefix, parameterSuffix);
            }

            for (int p = 0; p < parameterParts.length; p++) {
                result.add(parameterParts[p]);
            }
        }

        return result.toArray(new String[0]);
    }

    private String[] breakParameter(String currentLine, IToken token, int maxLineLength, String prefix, String suffix)
        throws RpgleFormatterException {

        String[] parameterParts;
        if (token.getType() == TokenType.LITERAL) {
            parameterParts = breakLiteral(currentLine, token, maxLineLength, prefix, suffix);
        } else if (token.getType() == TokenType.NAME) {
            parameterParts = breakName(currentLine, token, maxLineLength, prefix, suffix);
        } else if (token.getType() == TokenType.SPECIAL_WORD) {
            parameterParts = notBreakableWithRules(currentLine, token, maxLineLength, prefix, suffix,
                new FormatSpecialWordsRule(config.getSpecialWords(), config.getKeywordCasingStyle()));
        } else if (token.getType() == TokenType.DATA_TYPE && !token.haveChildren()) {
            // The value of a constant, that is a data type for the tokenizer
            // and that is wrapped in const(): formatted like on one line, see
            // formatParameter().
            parameterParts = notBreakableWithRules(currentLine, token, maxLineLength, prefix, suffix,
                new FormatDataTypeRule(config.getDataTypes(), config.getKeywordCasingStyle()));
        } else if (token.getType() == TokenType.OTHER || isLiteralAsAWhole(token)) {
            parameterParts = notBreakableWithRules(currentLine, token, maxLineLength, prefix, suffix, new NullFormattingRule());
        } else if (token.getType() == TokenType.FUNCTION) {
            parameterParts = formatWithParameters(currentLine, token, maxLineLength, prefix, suffix, getFunctionRule());
        } else if (token.getType() == TokenType.KEYWORD) {
            parameterParts = formatKeywordWithParameters(currentLine, token, maxLineLength);
        } else {
            throw new UnexpectedTokenException(token, getLineNumber());
        }

        return parameterParts;
    }

    /**
     * Returns <code>true</code> for a date, time, timestamp or graphic literal,
     * that is never split.
     */
    private static boolean isLiteralAsAWhole(IToken token) {
        return token.getType() == TokenType.DATE_TIME_LITERAL || token.getType() == TokenType.GRAPHIC_LITERAL;
    }

    private String[] notBreakableWithRules(String line, IToken token, int maxLineLength, String prefix, String suffix, IFormattingRule... rules)
        throws RpgleFormatterException {

        String subIndent = getSubIndent(line);

        List<String> parts = new LinkedList<>();

        String value = FormattingRules.applyFormattingRule(token.getValue(), rules);

        int maxLength = maxLineLength - line.length() - prefix.length() - suffix.length();
        if (value.length() <= maxLength) {
            parts.add(line + prefix + value + suffix);
        } else {
            // Line overflow. Trim line.
            parts.add(StringUtils.trimR(line));
            // Drop leading whitespace from prefix on the new line — the indent
            // already provides the separation, so a leading space (e.g. from
            // BEFORE/BOTH spacing in delimiter-after-parameter mode) would just
            // shift the parameter one column to the right.
            String wrappedPrefix = StringUtils.trimL(prefix);
            maxLength = maxLineLength - subIndent.length() - wrappedPrefix.length() - suffix.length();
            if (value.length() <= maxLength) {
                parts.add(subIndent + wrappedPrefix + value + suffix);
            } else {
                throw new LineOverflowException(value, getLineNumber());
            }
        }

        return parts.toArray(new String[0]);
    }

    public String[] breakLiteral(String line, IToken token, int maxLineLength, String prefix, String suffix) throws RpgleFormatterException {
        return breakNameOrLiteral(line, token, maxLineLength, prefix, suffix, getLiteralSplitter(token));
    }

    /**
     * Returns the splitter of a literal: a character literal is split at a
     * blank, a hexadecimal or UCS-2 literal behind a whole byte or character.
     */
    private Splitter getLiteralSplitter(IToken token) {

        int digitsPerCharacter = LiteralToken.getDigitsPerCharacter(token.getValue());
        if (digitsPerCharacter > 0) {
            return new HexLiteralSplitter(digitsPerCharacter);
        }

        return LITERAL_SPLITTER;
    }

    public String[] breakName(String line, IToken token, int maxLineLength, String prefix, String suffix) throws RpgleFormatterException {
        return breakNameOrLiteral(line, token, maxLineLength, prefix, suffix, NAME_SPLITTER);
    }

    private String[] breakNameOrLiteral(String line, IToken token, int maxLineLength, String prefix, String suffix, Splitter splitter)
        throws RpgleFormatterException {

        if (token.getType() != TokenType.NAME && token.getType() != TokenType.LITERAL) {
            throw new UnexpectedTokenException(token, getLineNumber());
        }

        NameOrLiteralBreaker breaker = new NameOrLiteralBreaker(getSubIndent(line), maxLineLength, suffix, splitter);
        breaker.breakValue(line, prefix, token.getValue());

        return breaker.getParts();
    }

    /**
     * Returns the indent of a continuation line: the indent of the line, but at
     * least one indent level.
     */
    private String getSubIndent(String line) {

        String subIndent = StringUtils.getIndent(line);
        if (subIndent.length() == 0) {
            subIndent = formattingRules.createIndent(1);
        }

        return subIndent;
    }

    /**
     * Breaks a name or a literal, that does not fit into the line, into parts.
     * The first part follows the line and the prefix, the middle parts end with
     * the continuation character and the last part ends with the suffix. Each
     * part after the first one starts on a continuation line.
     */
    private final class NameOrLiteralBreaker {

        private final String subIndent;
        private final int maxLineLength;
        private final String suffix;
        private final Splitter splitter;
        private final List<String> parts = new LinkedList<>();

        NameOrLiteralBreaker(String subIndent, int maxLineLength, String suffix, Splitter splitter) {
            this.subIndent = subIndent;
            this.maxLineLength = maxLineLength;
            this.suffix = suffix;
            this.splitter = splitter;
        }

        String[] getParts() {
            return parts.toArray(new String[0]);
        }

        void breakValue(String line, String prefix, String value) throws RpgleFormatterException {

            String continuation = splitter.getContinuation();

            // Space left for prefix and continuation character?
            if (maxLineLength - prefix.length() - line.length() - continuation.length() <= 0) {
                parts.add(StringUtils.trimR(line));
                line = subIndent;
                // Drop leading whitespace from prefix on the new line — the
                // indent already provides the separation, so a leading space
                // (e.g. from BEFORE/BOTH spacing in delimiter-after-parameter
                // mode) would just shift the value one column to the right.
                prefix = StringUtils.trimL(prefix);
            }

            int maxLength = maxLineLength - prefix.length() - line.length() - StringUtils.trimR(suffix).length();
            if (value.length() <= maxLength && value.length() <= maxNameLengthRule.apply(value.length())) {
                parts.add(line + prefix + value + StringUtils.trimR(suffix));
                return;
            }

            maxLength = maxLineLength - line.length() - prefix.length() - continuation.length();
            int breakPoint = splitter.findBreakpoint(value, maxNameLengthRule.apply(maxLength));

            // The first part would be shorter than the minimum length: start on
            // a continuation line. That ends the recursion, because the line is
            // the sub indent then.
            if (!line.equals(subIndent) && !minNameLengthRule.isSatisfiedBy(breakPoint)) {
                parts.add(StringUtils.trimR(line));
                breakValue(subIndent, prefix, value);
                return;
            }

            addParts(line + prefix, value, breakPoint);
        }

        /**
         * Adds the first part, which ends at the break point, and the parts of
         * the rest of the value.
         */
        private void addParts(String firstLine, String value, int breakPoint) throws RpgleFormatterException {

            String continuation = splitter.getContinuation();

            String remaining = addPart(firstLine, value, breakPoint);
            while (remaining.length() > 0) {
                if (subIndent.length() + remaining.length() + suffix.length() <= maxNameLengthRule.apply(maxLineLength)) {
                    parts.add(subIndent + remaining + suffix);
                    remaining = "";
                } else {
                    int maxLength = maxLineLength - subIndent.length() - continuation.length();
                    remaining = addPart(subIndent, remaining, splitter.findBreakpoint(remaining, maxNameLengthRule.apply(maxLength)));
                }
            }
        }

        /**
         * Adds the line with the value up to the break point and the
         * continuation character. A part, that takes the whole rest of the
         * value, is the last part instead: it ends with the suffix, if that
         * fits into the line; otherwise its last character moves to the next
         * line. A continuation character, that nothing continues, breaks the
         * source.
         *
         * @return the rest of the value
         * @throws LineOverflowException - not even one character fits into the
         *         line, e.g. the last character with the suffix into a
         *         continuation line; the next line would be no longer
         */
        private String addPart(String line, String value, int breakPoint) throws RpgleFormatterException {

            if (breakPoint >= value.length()) {
                if (line.length() + value.length() + suffix.length() <= maxLineLength) {
                    parts.add(line + value + suffix);
                    return "";
                }
                breakPoint = value.length() - 1;
            }

            if (breakPoint <= 0) {
                throw new LineOverflowException(value, getLineNumber());
            }

            parts.add(line + value.substring(0, breakPoint) + splitter.getContinuation());

            return value.substring(breakPoint);
        }
    }

    /**
     * Returns the length of the next part of a character literal. A "+" at the
     * end of the part continues the literal with the first non-blank character
     * of the next line (ILE RPG Reference 7.3, page 311) and a quote in front
     * of the "+" ends the literal (page 306). The compiler skips tabs in front
     * of that character, too (tested on IBM i 7.5, see DEVELOPMENT.md).
     * Therefore the rest of the literal never starts with a blank or a tab and
     * an escaped quote is never split. The rest does not start like a comment
     * or a conditional directive either, because the compiler would take the
     * line for one. The part ends in front of a word, if one starts within the
     * maximum length.
     *
     * @return the length of the part or 0, if no part fits
     */
    private static int findBreakpointInLiteral(String literal, int maxLength) {

        if (literal.length() <= maxLength) {
            return literal.length();
        }

        for (int i = maxLength; i > 0; i--) {
            if (literal.charAt(i - 1) == ' ' && canStartLine(literal, i)) {
                return i;
            }
        }

        for (int i = maxLength; i > 0; i--) {
            boolean isEscapedQuote = literal.charAt(i - 1) == '\'' && literal.charAt(i) == '\'';
            if (canStartLine(literal, i) && !isEscapedQuote) {
                return i;
            }
        }

        return 0;
    }

    /**
     * Returns <code>true</code>, if the rest of the literal, that starts at the
     * given index, can start a continuation line, so that the compiler reads
     * the whole rest as a part of the literal.
     */
    private static boolean canStartLine(String literal, int index) {

        char character = literal.charAt(index);
        if (character == ' ' || character == '\t') {
            return false;
        }

        String rest = literal.substring(index);
        return !rest.startsWith(COMMENT) && !DirectiveType.of(rest).isConditional();
    }

    /**
     * Returns the length of the next part of a hexadecimal or UCS-2 literal,
     * that holds whole bytes or characters only. The first part starts with the
     * type and the opening quote, e.g. <code>x'</code>, the later parts start
     * with the digits.
     *
     * @return the length of the part or 0, if not even one byte or character
     *         fits into the part
     */
    private static int findBreakpointInHexLiteral(String literal, int maxLength, int digitsPerCharacter) {

        if (literal.length() < maxLength) {
            return literal.length();
        }

        int firstDigit = 0;
        if (LiteralToken.getDigitsPerCharacter(literal) > 0) {
            firstDigit = 2;
        }

        int digits = maxLength - firstDigit;
        if (digits < digitsPerCharacter) {
            return 0;
        }

        return firstDigit + digits - digits % digitsPerCharacter;
    }

    private int findBreakpointInName(String name, int maxLength) {

        boolean isBreakBetweenCaseChange = config.isBreakBetweenCaseChange();

        if (name.length() < maxLength) {
            return name.length();
        }

        if (!isBreakBetweenCaseChange) {
            return maxLength;
        }

        int offset = maxLength - 2;

        Character currentChar;
        Character nextChar;
        for (int i = offset; i >= 0; i--) {
            currentChar = name.charAt(i);
            nextChar = name.charAt(i + 1);
            if (Character.isLowerCase(currentChar) && Character.isUpperCase(nextChar)) {
                return i + 1;
            }
        }

        return maxLength;
    }

    /**
     * Returns the casing rule of a function: a built-in function or an array
     * with an index, whose name is not in the word list.
     */
    private IFormattingRule getFunctionRule() {

        if (!config.isFormatOperationCodesAndBuiltInFunctions()) {
            return new NullFormattingRule();
        }

        return new FormatBuiltInFunctionRule(config.getBuiltInFunctions(), config.getKeywordCasingStyle());
    }

    private String formatParameter(IToken token) {

        String parameter = token.getValue();
        if (token.getType() == TokenType.FUNCTION) {
            return FormattingRules.applyFormattingRule(parameter, getFunctionRule()) + OPEN_BRACKET + buildParameters(token.getChildren())
                + CLOSE_BRACKET;
        } else if (token.getType() == TokenType.KEYWORD) {
            parameter = formattingRules.formatKeyword(parameter);
        } else if (token.getType() == TokenType.DATA_TYPE) {
            parameter = formattingRules.formatDataType(parameter);
        } else if (token.getType() == TokenType.SPECIAL_WORD) {
            parameter = formattingRules.formatSpecialWord(parameter);
        }

        return parameter;
    }

    /**
     * Gets the keyword alignment column for sub-fields in a block. Computes and
     * caches the value on the parent statement.
     *
     * @param statement - a block statement (dcl-ds, dcl-pi, dcl-pr)
     * @param maxLineLength - maximum length of a source line
     * @return the alignment column (0-based offset within the indented line)
     * @throws RpgleFormatterException
     */
    public int getSubFieldAlignColumn(CollectedStatement statement, int maxLineLength) throws RpgleFormatterException {

        CollectedStatement parent = statement.getParent();
        if (parent == null) {
            return -1;
        }

        int alignColumn = parent.getKeywordAlignColumn();
        if (alignColumn < 0) {
            alignColumn = computeKeywordAlignColumn(parent, maxLineLength);
            parent.setKeywordAlignColumn(alignColumn);
        }

        return alignColumn;
    }

    /**
     * Computes the keyword alignment column for all sub-fields in a block. The
     * alignment column is determined by the longest field name (optionally
     * preceded by a <code>DCL-SUBF</code> prefix) that does not exceed
     * MAX_NAME_LENGTH, plus 1 space. Fields with names longer than
     * MAX_NAME_LENGTH are broken with ellipsis and contribute with their last
     * part to the alignment calculation.
     *
     * @param statement - a block statement (dcl-ds, dcl-pi, dcl-pr)
     * @param maxLineLength - maximum length of a source line
     * @return the alignment column (0-based offset within the indented line)
     * @throws RpgleFormatterException
     */
    private int computeKeywordAlignColumn(CollectedStatement statement, int maxLineLength) throws RpgleFormatterException {

        int maxNameLength = maxNameLengthRule.apply(maxLineLength);
        int longestName = 0;

        Tokenizer tokenizer = new Tokenizer(config);

        for (CollectedStatement child : statement.getChildren()) {

            IToken[] tokens = tokenizer.tokenize(child.getStatement(), StatementType.DCL_SUBF);
            IToken nameToken = getNameToken(tokens);

            String lastNamePart;
            if (nameToken.getType() == TokenType.NAME) {
                String[] nameParts = breakName("", nameToken, maxLineLength, "", "");
                lastNamePart = nameParts[nameParts.length - 1];
            } else if (nameToken.getType() == TokenType.SPECIAL_WORD) {
                lastNamePart = nameToken.getValue();
            } else {
                throw new UnexpectedTokenException(nameToken, getLineNumber());
            }

            int prefixLength = 0;
            if (tokens.length > 0 && tokens[0].getType() == TokenType.DCL) {
                // Optional `DCL-SUBF` prefix shifts the name (and thus the
                // keyword alignment column) to the right by the prefix length
                // plus one separating space.
                prefixLength = tokens[0].getValue().length() + 1;
            }

            int effectiveLength = prefixLength + lastNamePart.length();

            if (effectiveLength <= maxNameLength && effectiveLength > longestName) {
                longestName = effectiveLength;
            }
        }

        return longestName;
    }

    /**
     * Returns the name token from the tokens of a tokenized statement. The name
     * token is either a <code>NAME</code> token or the special word
     * <code>*N</code>.
     *
     * @param tokens - tokens of a tokenized statement
     * @return the name token
     * @throws RpgleFormatterException
     */
    private IToken getNameToken(IToken[] tokens) throws RpgleFormatterException {

        for (IToken token : tokens) {
            if (TokenType.NAME == token.getType() || isSpecialWordStarN(token)) {
                return token;
            }
        }

        throw new TokenNotFoundException(TokenType.NAME.name(), getLineNumber());
    }

    private static boolean isSpecialWordStarN(IToken token) {
        return TokenType.SPECIAL_WORD == token.getType() && "*N".equalsIgnoreCase(token.getValue());
    }

    private int getLineNumber() {

        if (lineNumberProvider != null) {
            return lineNumberProvider.getLineNumber();
        }

        return -1;
    }
}
