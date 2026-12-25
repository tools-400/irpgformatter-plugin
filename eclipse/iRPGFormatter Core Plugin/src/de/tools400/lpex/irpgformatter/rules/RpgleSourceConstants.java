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
     * A literal or a comment in the lines of a statement, that are joined with
     * line feeds. The comment lines between the parts of a continued literal do
     * not belong to it, therefore their quotes do not count. The quantifiers
     * are possessive, because a long literal would overflow the stack
     * otherwise.
     */
    static final String LITERAL_OR_COMMENT_REGEX = "'(?:[^'\\n]++|''|\\n\\s*+//[^\\n]*+|\\n)*+'|//[^\\n]*+";

    /**
     * As above for an embedded SQL statement: a literal, a delimited
     * identifier, a block comment or a comment. A line, that starts with two
     * slashes, continues a literal there. Needs {@code Pattern.DOTALL}.
     */
    static final String SQL_LITERAL_OR_COMMENT_REGEX = "'[^']*+'|\"[^\"]*+\"|/\\*.*?\\*/|--[^\\n]*+|//[^\\n]*+";

    /**
     * The characters $, # and @, which a name may contain (ILE RPG Reference
     * 7.3, page 73), and the symbols, as which they appear on other code pages,
     * except for letters: the compiler knows the bytes x'5B', x'7B' and x'7C'.
     * E.g. @ is § in CCSID 273 and # is £ in CCSID 280.
     */
    static final String NAME_SYMBOLS = "$#@§£¥";

}
