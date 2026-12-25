/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials 
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.rules;

public interface RpgleSourceConstants {

    static final String SPACE = " ";
    static final String ASTERISK = "*";
    static final String OPEN_BRACKET = "(";
    static final String CLOSE_BRACKET = ")";
    static final String COLON = ":";

    static final String SINGLE_QUOTE = "'";
    static final String DOUBLE_QUOTE = "\"";

    static final String ELLIPSIS = "...";
    static final String PLUS = "+";
    static final String HYPHEN = "-";

    static final String COMMENT = "//";
    static final String SQL_COMMENT = "--";
    static final String SQL_BLOCK_COMMENT_START = "/*";
    static final String SQL_BLOCK_COMMENT_END = "*/";
    static final String COMPILER_DIRECTIVE = "/";
    static final String COMPILE_TIME_ARRAY = "**";

    static final String SEMICOLON = ";";

    /**
     * The characters $, # and @, which a name may contain (ILE RPG Reference
     * 7.3, page 73), and the symbols, as which they appear on other code pages,
     * except for letters: the compiler knows the bytes x'5B', x'7B' and x'7C'.
     * E.g. @ is § in CCSID 273 and # is £ in CCSID 280.
     */
    static final String NAME_SYMBOLS = "$#@§£¥";

    /**
     * The end of a word in a pattern: no character of a name follows. A name
     * may start like an operation code or a directive, such as
     * <code>if#</code>. It consists of letters, digits, the underscore and
     * {@link #NAME_SYMBOLS}, which a word boundary (<code>\b</code>) does not
     * know.
     */
    static final String END_OF_WORD = "(?![\\p{L}\\p{Nd}_" + NAME_SYMBOLS + "])";

}
