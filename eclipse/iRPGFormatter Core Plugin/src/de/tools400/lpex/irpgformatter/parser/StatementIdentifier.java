/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials 
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.parser;

import java.util.Locale;

import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.preferences.FormatterConfig;
import de.tools400.lpex.irpgformatter.rules.RpgleSourceConstants;
import de.tools400.lpex.irpgformatter.statement.CollectedStatement;
import de.tools400.lpex.irpgformatter.tokenizer.IToken;
import de.tools400.lpex.irpgformatter.tokenizer.TokenType;
import de.tools400.lpex.irpgformatter.tokenizer.Tokenizer;

public class StatementIdentifier implements RpgleSourceConstants {

    /**
     * Uses the default word lists: LIKEDS and the other keywords, that tell the
     * structure of a source, are syntax. If the user removed one of them from a
     * word list, the source could not be formatted.
     */
    private static final Tokenizer TOKENIZER = new Tokenizer(FormatterConfig.fromDefaultWordLists());

    /**
     * Identifies statement type with block context awareness. If inside a block
     * (dcl-ds, dcl-pr, dcl-pi, dcl-enum) and statement is OTHER, it is treated
     * as a sub-statement (DCL_SUBF).
     */
    public static StatementType identifyStatementTypeInContext(CollectedStatement statement) throws RpgleFormatterException {

        String line = statement.getStatement();

        CollectedStatement parent = statement.getParent();

        StatementType parentType;
        StatementType parentEndOfBLockType;
        if (parent == null) {
            parentType = null;
            parentEndOfBLockType = null;
        } else {
            parentType = parent.getType();
            parentEndOfBLockType = parentType.getEndOfBlockType();
        }

        StatementType type = identifyStatementType(line);
        if (parent != null) {

            if (type == parentEndOfBLockType) {
                // Replace parent with super parent on END-* statements
                parent = parent.getParent();
            }

            if (StatementType.OTHER == type) {
                if (parent.getType().hasSubFields()) {
                    type = StatementType.DCL_SUBF;
                }
            }
        }

        return type;
    }

    /**
     * Checks if a DCL-* statement is implicitly closed (no <code>END-*</code>)
     * or <code>END-*</code> in the same statement.
     * <p>
     * <ul>
     * <li>A <code>DCL-DS</code> with a <code>LIKEDS</code> keyword needs no
     * <code>END-DS</code>.</li>
     * <li>A <code>DCL-DS</code> with a <code>END-DS</code> in the same
     * statement has no sub-fields, e.g. with <code>EXTNAME</code>.</li>
     * <li>A <code>DCL-PI</code> with a <code>END-PI</code> in the same
     * statement has no parameters.</li>
     * <li>A <code>DCL-PR</code> with a <code>END-PR</code> in the same
     * statement has no parameters.</li>
     * <li>A <code>DCL-PR</code> with the keyword <code>OVERLOAD</code> has
     * neither parameters nor an <code>END-PR</code>.</li>
     * </ul>
     * 
     * @throws RpgleFormatterException
     */
    public static boolean isSingleLineStatement(String line) throws RpgleFormatterException {

        StatementType type = identifyStatementType(line);
        if (type != StatementType.DCL_DS && type != StatementType.DCL_PI && type != StatementType.DCL_PR) {
            return false;
        }

        IToken[] tokens = TOKENIZER.tokenize(line);

        switch (type) {
        case DCL_DS:
            return containsKeyword(tokens, "LIKEDS") || containsKeyword(tokens, "LIKEREC") || containsEndStatement(tokens, "END-DS");
        case DCL_PI:
            return containsEndStatement(tokens, "END-PI");
        default:
            return containsEndStatement(tokens, "END-PR") || containsKeyword(tokens, "OVERLOAD");
        }
    }

    /**
     * Returns <code>true</code>, if a declaration has the keyword with its
     * parameters. The name of a declaration can be spelled like a keyword, but
     * has no parameters.
     */
    private static boolean containsKeyword(IToken[] tokens, String keyword) {

        for (IToken token : tokens) {
            if (isToken(token, TokenType.KEYWORD, keyword) && token.haveChildren()) {
                return true;
            }
        }

        return false;
    }

    private static boolean containsEndStatement(IToken[] tokens, String endStatement) {

        for (IToken token : tokens) {
            if (isToken(token, TokenType.DCL, endStatement)) {
                return true;
            }
        }

        return false;
    }

    private static boolean isToken(IToken token, TokenType tokenType, String value) {
        return token.getType() == tokenType && value.equals(token.getValue().toUpperCase(Locale.ROOT));
    }

    /**
     * Identifies the type of RPGLE statement by the first statement type, whose
     * pattern matches, in the order of declaration. Note: Sub-statements
     * (DCL_SUBF) are identified based on block context, not by leading
     * whitespace. Use identifyStatementTypeInContext() for context-aware
     * identification.
     */
    public static StatementType identifyStatementType(String line) {

        if (line == null || line.trim().isEmpty()) {
            return StatementType.BLANK;
        }

        for (StatementType type : StatementType.values()) {
            if (type.pattern() != null && type.pattern().matcher(line).find()) {
                return type;
            }
        }

        return StatementType.OTHER;
    }

}
