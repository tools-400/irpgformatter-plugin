/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials 
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.parser.StatementType;
import de.tools400.lpex.irpgformatter.tokenizer.IToken;
import de.tools400.lpex.irpgformatter.tokenizer.TokenType;
import de.tools400.lpex.irpgformatter.tokenizer.Tokenizer;

public class TokenizerTest extends AbstractTestCase {

    private Tokenizer tokenizer;

    @Override
    @Before
    public void setUp() {
        super.setUp();
        tokenizer = new Tokenizer(createFormatterConfig());
    }

    /* Basic Tests */

    @Test
    public void test_name() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize(" name1   name2 ");
        assertEquals(TokenType.NAME, tokens[0].getType());
        assertEquals("name1", tokens[0].getValue());
        assertEquals(TokenType.NAME, tokens[1].getType());
        assertEquals("name2", tokens[1].getValue());
    }

    /**
     * The characters $, # and @ appear as different symbols on some code pages
     * (ILE RPG Reference 7.3, page 73), e.g. # as Æ in CCSID 277: the symbols
     * of the bytes x'5B', x'7B' and x'7C' of the EBCDIC code pages.
     */
    @Test
    public void test_name_nationalCharacters() throws RpgleFormatterException {

        for (char ch : "$#@§£¥ÄÅÆÐÑÖØàİŞ".toCharArray()) {
            String name = ch + "re" + ch;
            IToken[] tokens = tokenizer.tokenize(" " + name + " ");
            assertEquals(name, TokenType.NAME, tokens[0].getType());
            assertEquals(name, name, tokens[0].getValue());
        }
    }

    @Test
    public void test_literal() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize(" 'literal1'   'literal2' ");
        assertEquals(TokenType.LITERAL, tokens[0].getType());
        assertEquals("'literal1'", tokens[0].getValue());
        assertEquals(TokenType.LITERAL, tokens[1].getType());
        assertEquals("'literal2'", tokens[1].getValue());
    }

    @Test
    public void test_hexAndUcs2Literal() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize(" x'C1C2'   U'00410042' inz(X'40') ");
        assertEquals(TokenType.LITERAL, tokens[0].getType());
        assertEquals("x'C1C2'", tokens[0].getValue());
        assertEquals(TokenType.LITERAL, tokens[1].getType());
        assertEquals("U'00410042'", tokens[1].getValue());
        assertEquals(TokenType.LITERAL, tokens[2].getChild(0).getType());
        assertEquals("X'40'", tokens[2].getChild(0).getValue());
    }

    @Test
    public void test_function_keyword() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize(" options( *string ) ");
        assertEquals(TokenType.KEYWORD, tokens[0].getType());
        assertEquals("options", tokens[0].getValue());
        assertEquals(TokenType.SPECIAL_WORD, tokens[0].getChild(0).getType());
        assertEquals("*string", tokens[0].getChild(0).getValue());
    }

    @Test
    public void test_function_literal() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize(" copyright( '2026, My Company' ) ");
        assertEquals(TokenType.KEYWORD, tokens[0].getType());
        assertEquals("copyright", tokens[0].getValue());
        assertEquals(TokenType.LITERAL, tokens[0].getChild(0).getType());
        assertEquals("'2026, My Company'", tokens[0].getChild(0).getValue());
    }

    @Test
    public void test_function_eol() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize(" ; ");
        assertEquals(TokenType.EOL, tokens[0].getType());
        assertEquals(";", tokens[0].getValue());
    }

    @Test
    public void test_specialWord_followedBySemicolon() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize("dcl-pi *n;");
        assertEquals(TokenType.DCL, tokens[0].getType());
        assertEquals(TokenType.SPECIAL_WORD, tokens[1].getType());
        assertEquals("*n", tokens[1].getValue());
        assertEquals(TokenType.EOL, tokens[2].getType());
    }

    @Test
    public void test_function_comment() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize(" // Just a comment ");
        assertEquals(TokenType.COMMENT, tokens[0].getType());
        assertEquals("// Just a comment", tokens[0].getValue());
    }

    @Test
    public void test_function_mixed() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize(" foo( '2026, My Company' : *STRING ) ");
        assertTrue("Expected exactly 1 token", tokens.length == 1);
        assertEquals(TokenType.FUNCTION, tokens[0].getType());
        assertEquals("foo", tokens[0].getValue());
        assertTrue("Expected exactly 2 child tokens", tokens[0].getNumChildren() == 2);
        assertEquals(TokenType.LITERAL, tokens[0].getChild(0).getType());
        assertEquals("'2026, My Company'", tokens[0].getChild(0).getValue());
        assertEquals(TokenType.SPECIAL_WORD, tokens[0].getChild(1).getType());
        assertEquals("*STRING", tokens[0].getChild(1).getValue());
    }

    /* Complex Tests */

    @Test
    public void test_dcl_s() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize("dcl-s myParameter varchar(10); // field info");
        assertTrue("Expected exactly 5 tokens", tokens.length == 5);
        assertEquals(TokenType.DCL, tokens[0].getType());
        assertEquals(TokenType.NAME, tokens[1].getType());

        assertEquals(TokenType.DATA_TYPE, tokens[2].getType());
        assertTrue("Expected exactly 1 child token", tokens[2].getNumChildren() == 1);
        assertEquals(TokenType.OTHER, tokens[2].getChild(0).getType());
        assertEquals("10", tokens[2].getChild(0).getValue());

        assertEquals(TokenType.EOL, tokens[3].getType());
        assertEquals(TokenType.COMMENT, tokens[4].getType());
    }

    @Test
    public void test_dcl_subF() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize("myParameter varchar(10); // parameter info");
        assertTrue("Expected exactly 4 tokens", tokens.length == 4);
        assertEquals(TokenType.NAME, tokens[0].getType());

        assertEquals(TokenType.DATA_TYPE, tokens[1].getType());
        assertTrue("Expected exactly 1 child token", tokens[1].getNumChildren() == 1);
        assertEquals(TokenType.OTHER, tokens[1].getChild(0).getType());
        assertEquals("10", tokens[1].getChild(0).getValue());

        assertEquals(TokenType.EOL, tokens[2].getType());
        assertEquals(TokenType.COMMENT, tokens[3].getType());
    }

    /**
     * Sub-field whose name happens to match a reserved keyword (CCSID). Without
     * context the tokenizer would classify "CCSID" as KEYWORD.
     */
    @Test
    public void test_dcl_subF_nameMatchesKeyword() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize("CCSID int(10);", StatementType.DCL_SUBF);
        assertTrue("Expected exactly 3 tokens", tokens.length == 3);
        assertEquals(TokenType.NAME, tokens[0].getType());
        assertEquals("CCSID", tokens[0].getValue());

        assertEquals(TokenType.DATA_TYPE, tokens[1].getType());
        assertEquals(TokenType.EOL, tokens[2].getType());
    }

    /**
     * Sub-field whose name happens to match a reserved keyword (CCSID). Without
     * context the tokenizer would classify "CCSID" as KEYWORD.
     */
    @Test
    public void test_dcl_subF__with_dcl_subF_keyword() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize("DCL-SUBF select CHAR(10);", StatementType.DCL_SUBF);
        assertTrue("Expected exactly 4 tokens", tokens.length == 4);
        assertEquals(TokenType.DCL, tokens[0].getType());
        assertEquals(TokenType.NAME, tokens[1].getType());
        assertEquals("select", tokens[1].getValue());

        assertEquals(TokenType.DATA_TYPE, tokens[2].getType());
        assertEquals(TokenType.EOL, tokens[3].getType());
    }

    /**
     * dcl-s with a name that happens to match a reserved keyword.
     */
    @Test
    public void test_dcl_s_nameMatchesKeyword() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize("dcl-s ccsid int(10);", StatementType.DCL_S);
        assertTrue("Expected exactly 4 tokens", tokens.length == 4);
        assertEquals(TokenType.DCL, tokens[0].getType());
        assertEquals(TokenType.NAME, tokens[1].getType());
        assertEquals("ccsid", tokens[1].getValue());

        assertEquals(TokenType.DATA_TYPE, tokens[2].getType());
        assertEquals(TokenType.EOL, tokens[3].getType());
    }

    /**
     * dcl-ds with a name that happens to match a reserved keyword.
     */
    @Test
    public void test_dcl_ds_nameMatchesKeyword() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize("dcl-ds ccsid qualified;", StatementType.DCL_DS);
        assertTrue("Expected exactly 4 tokens", tokens.length == 4);
        assertEquals(TokenType.DCL, tokens[0].getType());
        assertEquals(TokenType.NAME, tokens[1].getType());
        assertEquals("ccsid", tokens[1].getValue());

        assertEquals(TokenType.KEYWORD, tokens[2].getType());
        assertEquals("qualified", tokens[2].getValue());
        assertEquals(TokenType.EOL, tokens[3].getType());
    }

    /**
     * Default no-arg overload still classifies first token by content (no
     * forced-name) — keeps backward compatibility with callers that don't
     * supply a context.
     */
    @Test
    public void test_dcl_subF_noContext_keepsKeywordClassification() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize("CCSID int(10);");
        assertEquals(TokenType.KEYWORD, tokens[0].getType());
    }

    @Test
    public void test_dcl_pr() throws RpgleFormatterException {

        String line = "dcl-pr myProcedure pointer(*proc) extproc('MODULE_myProcedure'); // test comment";
        IToken[] tokens = tokenizer.tokenize(line);
        assertTrue("Expected exactly 6 tokens", tokens.length == 6);
        assertEquals(TokenType.DCL, tokens[0].getType());
        assertEquals(TokenType.NAME, tokens[1].getType());

        assertEquals(TokenType.DATA_TYPE, tokens[2].getType());
        assertEquals(TokenType.SPECIAL_WORD, tokens[2].getChild(0).getType());
        assertEquals("*proc", tokens[2].getChild(0).getValue());

        assertEquals(TokenType.KEYWORD, tokens[3].getType());
        assertEquals("'MODULE_myProcedure'", tokens[3].getChild(0).getValue());
        assertEquals(TokenType.LITERAL, tokens[3].getChild(0).getType());

        assertEquals(TokenType.EOL, tokens[4].getType());
        assertEquals(TokenType.COMMENT, tokens[5].getType());
        assertEquals("// test comment", tokens[5].getValue());

        int rawLength = 0;
        for (IToken iToken : tokens) {
            rawLength += iToken.getRawLength();
        }
        assertEquals(line.length(), rawLength);
    }

    /**
     * Regression test: a keyword argument that is a string literal containing
     * an open parenthesis. Before the fix, the '(' inside the literal was
     * counted as a bracket, corrupting the parameter extraction.
     */
    @Test
    public void test_keyword_literal_with_open_parenthesis() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize("const('(');");
        assertEquals(TokenType.KEYWORD, tokens[0].getType());
        assertEquals("const", tokens[0].getValue());
        assertTrue("Expected exactly 1 child token", tokens[0].getNumChildren() == 1);
        assertEquals(TokenType.LITERAL, tokens[0].getChild(0).getType());
        assertEquals("'('", tokens[0].getChild(0).getValue());
        assertEquals(TokenType.EOL, tokens[1].getType());
    }

    /**
     * Regression test: a keyword argument that is a string literal containing a
     * close parenthesis. Before the fix, the ')' inside the literal was counted
     * as a bracket, corrupting the parameter extraction.
     */
    @Test
    public void test_keyword_literal_with_close_parenthesis() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize("const(')');");
        assertEquals(TokenType.KEYWORD, tokens[0].getType());
        assertEquals("const", tokens[0].getValue());
        assertTrue("Expected exactly 1 child token", tokens[0].getNumChildren() == 1);
        assertEquals(TokenType.LITERAL, tokens[0].getChild(0).getType());
        assertEquals("')'", tokens[0].getChild(0).getValue());
        assertEquals(TokenType.EOL, tokens[1].getType());
    }

    /**
     * Regression test: a keyword argument that is a string literal for a
     * single-quote character (''''). Before the fix, parseLiteral broke at the
     * first two quotes and the parameter was split into two tokens.
     */
    @Test
    public void test_keyword_literal_single_quote_constant() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize("const('''');");
        assertEquals(TokenType.KEYWORD, tokens[0].getType());
        assertEquals("const", tokens[0].getValue());
        assertTrue("Expected exactly 1 child token", tokens[0].getNumChildren() == 1);
        assertEquals(TokenType.LITERAL, tokens[0].getChild(0).getType());
        assertEquals("''''", tokens[0].getChild(0).getValue());
        assertEquals(TokenType.EOL, tokens[1].getType());
    }

    /**
     * Regression test: a keyword whose argument is itself a BIF call. Before
     * the fix, dim(%elem(g_handleList.hFile)) was mis-tokenized, duplicating
     * the inner BIF name in the output.
     */
    @Test
    public void test_keyword_with_nested_bif_argument() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize("dim(%elem(g_handleList.hFile));");
        assertTrue("Expected exactly 2 tokens", tokens.length == 2);

        assertEquals(TokenType.KEYWORD, tokens[0].getType());
        assertEquals("dim", tokens[0].getValue());
        assertTrue("Expected exactly 1 child token", tokens[0].getNumChildren() == 1);

        IToken elemToken = tokens[0].getChild(0);
        assertEquals(TokenType.FUNCTION, elemToken.getType());
        assertEquals("%elem", elemToken.getValue());
        assertTrue("Expected exactly 1 child token", elemToken.getNumChildren() == 1);

        assertEquals(TokenType.OTHER, elemToken.getChild(0).getType());
        assertEquals("g_handleList.hFile", elemToken.getChild(0).getValue());

        assertEquals(TokenType.EOL, tokens[1].getType());
    }

    @Test
    public void test_function_with_embedded_spaces() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize("myProcedure   (10);");
        assertEquals(TokenType.FUNCTION, tokens[0].getType());
        assertEquals("myProcedure", tokens[0].getValue());
        assertEquals("10", tokens[0].getChild(0).getValue());
    }

    @Test
    public void test_keyword_with_embedded_spaces() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize("options   (*varsize);");
        assertEquals(TokenType.KEYWORD, tokens[0].getType());
        assertEquals("options", tokens[0].getValue());
        assertEquals("*varsize", tokens[0].getChild(0).getValue());
    }
}
