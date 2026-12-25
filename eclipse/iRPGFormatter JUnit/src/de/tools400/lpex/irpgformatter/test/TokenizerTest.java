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

import java.util.HashMap;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.parser.StatementType;
import de.tools400.lpex.irpgformatter.preferences.FormatterConfig;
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

    /* Tabs */

    /**
     * The compiler accepts a tab, where it accepts a blank. The tokens have the
     * same values, offsets and lengths, as if there were blanks.
     */
    @Test
    public void test_tab_separatesTokensLikeBlank() throws RpgleFormatterException {

        assertSameTokensWithTabs("ctl-opt nomain option( *srcstmt : *nodebugio );", StatementType.CTL_OPT);
        assertSameTokensWithTabs("dcl-c MAX const( 10 );", StatementType.DCL_C);
        assertSameTokensWithTabs("dcl-f myFile usage( *input ) keyed;", StatementType.DCL_F);
        assertSameTokensWithTabs("dcl-s x like( y ) dim( %elem ( z ) ) inz;", StatementType.DCL_S);
        assertSameTokensWithTabs("dcl-s x packed (5 : 2) inz (*hival) ;", StatementType.DCL_S);
        assertSameTokensWithTabs("dcl-ds d likeds(a) qualified;", StatementType.DCL_DS);
        assertSameTokensWithTabs("dcl-pr o char(1) overload( q : r );", StatementType.DCL_PR);
        assertSameTokensWithTabs("dcl-pi *n ind end-pi;", StatementType.DCL_PI);
        assertSameTokensWithTabs("dcl-proc p export;", StatementType.DCL_PROC);
        assertSameTokensWithTabs("end-proc p ;", StatementType.END_PROC);
        assertSameTokensWithTabs("dcl-parm ccsid char(1) const;", StatementType.DCL_SUBF);
        assertSameTokensWithTabs("ccsid int(10) options( *nopass : *omit ) const;", StatementType.DCL_SUBF);
        assertSameTokensWithTabs("if defined( *V7R3M0 ) and not defined( X )", null);
    }

    @Test
    public void test_tab_withinLiteral_isKept() throws RpgleFormatterException {

        String[] literals = { "'\t'", "'a\tb'", "'it''s\t''\t'''", "'http://\tx'", "'(\t'", "x'40\t'", "g'\t'", "t'\t'" };
        for (String literal : literals) {
            IToken[] tokens = tokenizer.tokenize("f\tchar(9)\tinz(\t" + literal + "\t)\t;", StatementType.DCL_SUBF);
            assertEquals(literal, 4, tokens.length);
            assertEquals(literal, "inz", tokens[2].getValue());
            assertEquals(literal, 1, tokens[2].getNumChildren());
            assertEquals(literal, tokens[2].getChild(0).getValue());
            assertEquals(literal, TokenType.EOL, tokens[3].getType());
        }
    }

    @Test
    public void test_tab_withinComment_isKept() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize("dcl-s\tx\tind;\t//\tit's\ta 'flag'\t:\tyes", StatementType.DCL_S);
        assertEquals(5, tokens.length);
        assertEquals("x", tokens[1].getValue());
        assertEquals("ind", tokens[2].getValue());
        assertEquals(TokenType.COMMENT, tokens[4].getType());
        assertEquals("//\tit's\ta 'flag'\t:\tyes", tokens[4].getValue());
    }

    /**
     * A figurative constant *ALL'...' is one token, whatever its literal
     * contains.
     */
    @Test
    public void test_figurativeConstant_isOneToken() throws RpgleFormatterException {

        String[] constants = { "*all'ab cd'", "*ALL'- '", "*all'a:b'", "*all'a;b'", "*all'a(b'", "*all')'", "*all'it''s me'", "*allx'C1C2'",
            "*ALLU'00410042'", "*allg'oK1K2i'" };

        for (String constant : constants) {
            IToken[] tokens = tokenizer.tokenize("dcl-c DASHES " + constant + ";", StatementType.DCL_C);
            assertEquals(constant, 4, tokens.length);
            assertEquals(constant, tokens[2].getValue());
            assertEquals(constant, TokenType.SPECIAL_WORD, tokens[2].getType());
            assertEquals(TokenType.EOL, tokens[3].getType());

            tokens = tokenizer.tokenize("inz(" + constant + ")");
            assertEquals(constant, 1, tokens.length);
            assertEquals(constant, 1, tokens[0].getNumChildren());
            assertEquals(constant, tokens[0].getChild(0).getValue());
        }
    }

    /** Without *ALL in the word list, the constant still is one token. */
    @Test
    public void test_figurativeConstant_notInWordList_isOneToken() throws RpgleFormatterException {

        FormatterConfig config = createFormatterConfig();
        Map<String, String> specialWords = new HashMap<>(config.getSpecialWords());
        specialWords.remove("*ALL");
        config.setSpecialWords(specialWords);

        IToken[] tokens = new Tokenizer(config).tokenize("inz(*all'a(b: c;')");
        assertEquals(1, tokens[0].getNumChildren());
        assertEquals("*all'a(b: c;'", tokens[0].getChild(0).getValue());
        assertEquals(TokenType.OTHER, tokens[0].getChild(0).getType());
    }

    @Test
    public void test_formatWithSeparator_isSpecialWord() throws RpgleFormatterException {

        for (String format : new String[] { "*dmy.", "*DMY/", "*iso-", "*hms&", "*mdy,", "*iso0" }) {
            IToken[] tokens = tokenizer.tokenize("datfmt(" + format + ")");
            assertEquals(format, 1, tokens[0].getNumChildren());
            assertEquals(format, tokens[0].getChild(0).getValue());
            assertEquals(format, TokenType.SPECIAL_WORD, tokens[0].getChild(0).getType());
        }

        assertEquals(TokenType.OTHER, tokenizer.tokenize("inz(*omit0)")[0].getChild(0).getType());
    }

    /**
     * A parameter is never a keyword or a data type, but a name can be spelled
     * like one.
     */
    @Test
    public void test_parameter_spelledLikeKeywordOrDataType_isName() throws RpgleFormatterException {

        for (String parameters : new String[] { "(value:date:text)", "(value : date : text)", "( value: date: text )" }) {
            IToken[] tokens = tokenizer.tokenize("overload" + parameters);
            assertEquals(parameters, TokenType.KEYWORD, tokens[0].getType());
            assertEquals(parameters, 3, tokens[0].getNumChildren());
            for (IToken child : tokens[0].getChildren()) {
                assertEquals(parameters, TokenType.NAME, child.getType());
            }
        }
    }

    @Test
    public void test_indexedParameter_spelledLikeKeywordOrDataType_isFunction() throws RpgleFormatterException {

        for (String name : new String[] { "value", "date", "arr" }) {
            IToken[] tokens = tokenizer.tokenize("inz(%addr(" + name + "(3)))");
            IToken element = tokens[0].getChild(0).getChild(0);
            assertEquals(name, TokenType.FUNCTION, element.getType());
            assertEquals(name, element.getValue());
            assertEquals("3", element.getChild(0).getValue());
        }
    }

    /**
     * The name of a file, prototype, procedure interface, procedure or
     * enumeration can be spelled like a keyword or a data type.
     */
    @Test
    public void test_nameOfDclStatement_matchesKeyword() throws RpgleFormatterException {

        StatementType[] types = { StatementType.DCL_F, StatementType.DCL_PR, StatementType.DCL_PI, StatementType.DCL_PROC, StatementType.DCL_ENUM };
        for (StatementType type : types) {
            for (String name : new String[] { "Main", "Date" }) {
                IToken[] tokens = tokenizer.tokenize(type.name().replace('_', '-') + " " + name + ";", type);
                assertEquals(TokenType.DCL, tokens[0].getType());
                assertEquals(type + " " + name, TokenType.NAME, tokens[1].getType());
                assertEquals(name, tokens[1].getValue());
                assertEquals(TokenType.EOL, tokens[2].getType());
            }
        }
    }

    @Test
    public void test_nameOfEndStatement_matchesKeyword() throws RpgleFormatterException {

        StatementType[] types = { StatementType.END_DS, StatementType.END_PR, StatementType.END_PI, StatementType.END_ENUM, StatementType.END_PROC };
        for (StatementType type : types) {
            for (String name : new String[] { "main", "date" }) {
                IToken[] tokens = tokenizer.tokenize(type.name().replace('_', '-') + " " + name + ";", type);
                assertEquals(TokenType.DCL, tokens[0].getType());
                assertEquals(type + " " + name, TokenType.NAME, tokens[1].getType());
                assertEquals(TokenType.EOL, tokens[2].getType());
            }
        }

        IToken[] tokens = tokenizer.tokenize("dcl-ds text extname('F') end-ds text;", StatementType.DCL_DS);
        assertEquals(TokenType.DCL, tokens[3].getType());
        assertEquals(TokenType.NAME, tokens[4].getType());
    }

    private void assertSameTokensWithTabs(String statement, StatementType context) throws RpgleFormatterException {

        IToken[] expected = tokenizer.tokenize(statement, context);
        assertSameTokens(statement, expected, tokenizer.tokenize(statement.replace(' ', '\t'), context));
        assertSameTokens(statement, expected, tokenizer.tokenize("\t" + statement.replace(' ', '\t') + "\t", context));

        // Blanks and tabs side by side
        expected = tokenizer.tokenize(statement.replace(" ", "   "), context);
        assertSameTokens(statement, expected, tokenizer.tokenize(statement.replace(" ", " \t "), context));
    }

    private void assertSameTokens(String statement, IToken[] expected, IToken[] actual) {

        assertEquals(statement, expected.length, actual.length);
        for (int i = 0; i < expected.length; i++) {
            assertEquals(statement, expected[i].getType(), actual[i].getType());
            assertEquals(statement, expected[i].getValue(), actual[i].getValue());
            assertEquals(statement, expected[i].getOffset(), actual[i].getOffset());
            assertEquals(statement, expected[i].getRawLength(), actual[i].getRawLength());
            assertSameTokens(statement, expected[i].getChildren(), actual[i].getChildren());
        }
    }

    /**
     * The value of a constant can follow its name without a blank (tested on
     * IBM i 7.5).
     */
    @Test
    public void test_valueDirectlyBehindName() throws RpgleFormatterException {

        for (String value : new String[] { "'abc'", "*on", "*all'a: b'", "-5", "+5", "-1,5", ",5", "%size(b)" }) {
            for (String name : new String[] { "A", "TEXT", "x5", "Bd", "A_$1" }) {
                assertNameAndValue(name, value, tokenizer.tokenize("dcl-c " + name + value + ";", StatementType.DCL_C), 1);
                assertNameAndValue(name, value, tokenizer.tokenize(name + value + ";", StatementType.DCL_SUBF), 0);
            }
        }
    }

    private void assertNameAndValue(String name, String value, IToken[] tokens, int index) {

        assertEquals(name + value, index + 3, tokens.length);
        assertEquals(TokenType.NAME, tokens[index].getType());
        assertEquals(name, tokens[index].getValue());
        assertEquals(value, tokens[index + 1].getRawValue());
        assertEquals(TokenType.EOL, tokens[index + 2].getType());
    }

    /**
     * An indicator with an index is no special word.
     */
    @Test
    public void test_specialWordWithIndex_isFunction() throws RpgleFormatterException {

        IToken[] tokens = tokenizer.tokenize("dcl-s x like(*in(3));", StatementType.DCL_S);

        assertEquals(TokenType.FUNCTION, tokens[2].getChildren()[0].getType());
    }

    /**
     * A name in front of the brackets of a later parameter is no function.
     */
    @Test
    public void test_nameInFrontOfFunction() throws RpgleFormatterException {

        IToken[] children = tokenizer.tokenize("inz(a:b(3));")[0].getChildren();

        assertEquals(2, children.length);
        assertEquals(TokenType.NAME, children[0].getType());
        assertEquals(TokenType.FUNCTION, children[1].getType());
    }
}
