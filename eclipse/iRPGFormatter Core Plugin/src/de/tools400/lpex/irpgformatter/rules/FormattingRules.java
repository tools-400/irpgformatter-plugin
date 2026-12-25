/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.rules;

import de.tools400.lpex.irpgformatter.lexer.RpgLexer;
import de.tools400.lpex.irpgformatter.lexer.RpgToken;
import de.tools400.lpex.irpgformatter.preferences.FormatterConfig;
import de.tools400.lpex.irpgformatter.rules.casing.FormatCompileTimeArrayRule;
import de.tools400.lpex.irpgformatter.rules.casing.FormatCompilerDirectiveRule;
import de.tools400.lpex.irpgformatter.rules.casing.FormatDataTypeRule;
import de.tools400.lpex.irpgformatter.rules.casing.FormatKeywordRule;
import de.tools400.lpex.irpgformatter.rules.casing.FormatSpecialWordsRule;

/**
 * Hybrid utility class containing RPGLE formatting rules.
 * <p>
 * Config-dependent methods are instance methods; pure utilities remain static.
 * </p>
 */
public class FormattingRules implements RpgleSourceConstants {

    public static final String SPACE = " ";

    private final FormatterConfig config;

    public FormattingRules(FormatterConfig config) {
        this.config = config;
    }

    // ---------------------------------------------------------------
    // Instance methods (config-dependent)
    // ---------------------------------------------------------------

    /**
     * Creates an indent string for the given level.
     */
    public String createIndent(int level) {

        int indentSize = config.getIndent();

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < level * indentSize; i++) {
            sb.append(" ");
        }

        return sb.toString();
    }

    /**
     * Formats known keywords and parameters to the configured casing style
     * while preserving identifier case.
     */
    public String formatKeyword(String text) {

        FormatKeywordRule formatKeywordRule = new FormatKeywordRule(config.getKeywords(), config.getKeywordCasingStyle());

        String formatted = applyRules(text, formatKeywordRule);

        return formatted;
    }

    /**
     * Formats special words to the configured casing style while preserving
     * identifier case.
     */
    public String formatSpecialWord(String text) {

        FormatSpecialWordsRule formatSpecialWordRule = new FormatSpecialWordsRule(config.getSpecialWords(), config.getKeywordCasingStyle());

        String formatted = applyRules(text, formatSpecialWordRule);

        return formatted;
    }

    /**
     * Formats data-types to the configured casing style while preserving
     * identifier case.
     */
    public String formatDataType(String text) {

        FormatDataTypeRule formatDataTypeRule = new FormatDataTypeRule(config.getDataTypes(), config.getKeywordCasingStyle());

        String formatted = applyRules(text, formatDataTypeRule);

        return formatted;
    }

    /**
     * Formats compiler directive according to casing style. The parameters of
     * its keywords are joined like the parameters of a declaration.
     */
    public String formatCompilerDirective(String value) {

        String formatted = applyRules(value, new FormatCompilerDirectiveRule(config));

        return formatted;
    }

    /**
     * Formats compiler directive according to casing style (keeps parameters
     * as-is).
     */
    public String formatCompileTimeArray(String value) {

        String formatted = applyRules(value, new FormatCompileTimeArrayRule(config.getKeywordCasingStyle()));

        return formatted;
    }

    // ---------------------------------------------------------------
    // Static methods (config-independent)
    // ---------------------------------------------------------------

    /**
     * Applies formatting rules to a given value. Literals inside the value are
     * ignored when applying the rules.
     *
     * @param value - value to format
     * @param rules - formatting rules to apply
     * @return the formatted value
     */
    public static String applyFormattingRule(String value, IFormattingRule... rules) {

        String trimmed = value.trim();
        if (!trimmed.contains(SINGLE_QUOTE)) {
            return applyRules(trimmed, rules);
        }

        StringBuilder formatted = new StringBuilder();
        int start = 0;
        for (RpgToken token : RpgLexer.tokenize(trimmed)) {
            if (token.is(RpgToken.Type.LITERAL)) {
                formatted.append(applyRules(trimmed.substring(start, token.getStart()), rules));
                formatted.append(token.getText());
                start = token.getEnd();
            }
        }
        formatted.append(applyRules(trimmed.substring(start), rules));

        return formatted.toString();
    }

    /**
     * Applies a list of formatting rules to a given value.
     *
     * @param value - value to format
     * @param rules - formatting rules to apply
     * @return the formatted value
     */
    private static String applyRules(String value, IFormattingRule... rules) {

        String formatted = value;

        for (IFormattingRule iFormattingRule : rules) {
            formatted = iFormattingRule.format(formatted);
        }

        return formatted.toString();
    }
}
