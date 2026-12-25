/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/
package de.tools400.lpex.irpgformatter.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import de.tools400.lpex.irpgformatter.lexer.RpgLexer;
import de.tools400.lpex.irpgformatter.lexer.RpgToken;
import de.tools400.lpex.irpgformatter.lexer.RpgToken.Type;

/**
 * Unit tests for {@link RpgLexer}, which decides for all classes, where a
 * literal, a comment or a delimited identifier starts and ends.
 */
public class RpgLexerTest {

    // ----------------------------------------------------------------------
    // One line
    // ----------------------------------------------------------------------

    @Test
    public void words() {
        assertTokens("x = a.b + 1.5;", "WORD x", "OPERATOR =", "WORD a.b", "OPERATOR +", "WORD 1.5", "SEMICOLON ;");
        assertTokens("if# = @x_1;", "WORD if#", "OPERATOR =", "WORD @x_1", "SEMICOLON ;");
        assertTokens("x = a**2 * *on;", "WORD x", "OPERATOR =", "WORD a", "OPERATOR **", "WORD 2", "OPERATOR *", "OPERATOR *", "WORD on",
            "SEMICOLON ;");
    }

    @Test
    public void numberBehindName_isAWordOfItsOwn() {
        assertTokens("if.5=n;", "WORD if", "WORD .5", "OPERATOR =", "WORD n", "SEMICOLON ;");
    }

    @Test
    public void builtInFunctionAndBrackets() {
        assertTokens("%subst(a: 2)", "BUILT_IN_FUNCTION %subst", "OPEN_BRACKET (", "WORD a", "COLON :", "WORD 2", "CLOSE_BRACKET )");
    }

    @Test
    public void literal_containsEverythingUpToItsQuote() {
        assertTokens("x = 'a; // (b';", "WORD x", "OPERATOR =", "LITERAL 'a; // (b'", "SEMICOLON ;");
        assertTokens("''", "LITERAL ''");
        assertTokens("'it''s' + ''''", "LITERAL 'it''s'", "OPERATOR +", "LITERAL ''''");
        assertTokens("x'C1C2'", "WORD x", "LITERAL 'C1C2'");
    }

    @Test
    public void comment_containsTheRestOfTheLine() {
        assertTokens("x = 1; // it's; 'x'", "WORD x", "OPERATOR =", "WORD 1", "SEMICOLON ;", "COMMENT // it's; 'x'");
    }

    @Test
    public void commentsOfSql_areOperatorsInRpg() {
        assertTokens("x = a--b;", "WORD x", "OPERATOR =", "WORD a", "OPERATOR -", "OPERATOR -", "WORD b", "SEMICOLON ;");
    }

    @Test
    public void positions() {

        RpgToken token = RpgLexer.tokenize("ab  'c'").get(2);

        assertEquals(4, token.getStart());
        assertEquals(7, token.getEnd());
        assertEquals("'c'", token.getText());
        assertTrue(token.isComplete());
    }

    // ----------------------------------------------------------------------
    // Several lines
    // ----------------------------------------------------------------------

    @Test
    public void literalContinuedWithPlus() {

        List<List<RpgToken>> lines = tokenize("x = 'a; +", "   // it's a comment", "", "   b';");

        assertEquals("[WORD x, OPERATOR =, LITERAL 'a; ]", toString(lines.get(0)));
        assertEquals("[COMMENT // it's a comment]", toString(lines.get(1)));
        assertEquals("[]", toString(lines.get(2)));
        assertEquals("[LITERAL b', SEMICOLON ;]", toString(lines.get(3)));

        RpgToken firstPart = getLast(lines.get(0));
        assertTrue(firstPart.isContinued());
        assertEquals("+", firstPart.getContinuation());
        assertFalse(lines.get(3).get(1).isComplete());
        assertFalse(lines.get(3).get(1).isContinued());
    }

    @Test
    public void literalContinuedWithHyphen_containsTheLeadingBlanks() {

        List<List<RpgToken>> lines = tokenize("x = 'a-", "  b';");

        assertEquals("-", getLast(lines.get(0)).getContinuation());
        assertEquals("[LITERAL   b', SEMICOLON ;]", toString(lines.get(1)));
    }

    @Test
    public void plusBehindLiteral_isAnOperator() {

        List<List<RpgToken>> lines = tokenize("x = 'a' +", "  'b' +", "  'c';");

        assertEquals("[WORD x, OPERATOR =, LITERAL 'a', OPERATOR +]", toString(lines.get(0)));
        assertEquals("[LITERAL 'b', OPERATOR +]", toString(lines.get(1)));
        assertEquals("[LITERAL 'c', SEMICOLON ;]", toString(lines.get(2)));
        assertEquals("", lines.get(0).get(4).getContinuation());
    }

    @Test
    public void continuedName() {

        List<List<RpgToken>> lines = tokenize("aLong... // comment", "  Name = 1;");

        assertEquals("[WORD aLong, ELLIPSIS ..., COMMENT // comment]", toString(lines.get(0)));
        assertEquals("[WORD Name, OPERATOR =, WORD 1, SEMICOLON ;]", toString(lines.get(1)));
    }

    @Test
    public void conditionalDirective_onlyBehindTheFirstLine() {

        List<List<RpgToken>> lines = tokenize("dcl-s x", " /if defined(A)", "  /count", ";");

        assertEquals("[DIRECTIVE  /if defined(A)]", toString(lines.get(1)));
        assertEquals("[OPERATOR /, WORD count]", toString(lines.get(2)));
    }

    // ----------------------------------------------------------------------
    // Embedded SQL
    // ----------------------------------------------------------------------

    @Test
    public void sql_commentsAndDelimitedIdentifiers() {

        List<List<RpgToken>> lines = tokenize("exec sql -- it's; a", "  select \"it's;\" /* a; 'b */ from t // c;", "  ; -- d");

        assertEquals("[WORD exec, WORD sql, COMMENT -- it's; a]", toString(lines.get(0)));
        assertEquals("[WORD select, DELIMITED_IDENTIFIER \"it's;\", COMMENT /* a; 'b */, WORD from, WORD t, COMMENT // c;]", toString(lines.get(1)));
        assertEquals("[SEMICOLON ;, COMMENT -- d]", toString(lines.get(2)));
    }

    @Test
    public void sql_blockCommentAcrossLines() {

        List<List<RpgToken>> lines = tokenize("exec sql /* a;", " /if b;", "*/ commit;");

        assertEquals("[WORD exec, WORD sql, COMMENT /* a;]", toString(lines.get(0)));
        assertEquals("[COMMENT /if b;]", toString(lines.get(1)));
        assertEquals("[COMMENT */, WORD commit, SEMICOLON ;]", toString(lines.get(2)));
        assertFalse(getLast(lines.get(0)).isComplete());
    }

    @Test
    public void sql_execAndSqlOnDifferentLines() {
        assertEquals("[WORD sql, COMMENT -- a]", toString(tokenize("exec", "  sql -- a").get(1)));
    }

    /** A procedure exec with a field sql is no embedded SQL. */
    @Test
    public void sql_onlyIfSqlFollowsExecDirectly() {

        List<List<RpgToken>> lines = tokenize("exec(sql: 'select a +", "  // it's a comment", "  from t');");

        assertEquals("[COMMENT // it's a comment]", toString(lines.get(1)));
        assertEquals("[LITERAL from t', CLOSE_BRACKET ), SEMICOLON ;]", toString(lines.get(2)));

        assertEquals("[WORD sql, COMMENT -- it's]", toString(tokenize("exec // it's", "  sql -- it's").get(1)));
    }

    @Test
    public void sql_slashesContinueALiteral() {

        List<List<RpgToken>> lines = tokenize("exec sql set :a = 'http:+", "  //host/path';");

        assertEquals("[LITERAL //host/path', SEMICOLON ;]", toString(lines.get(1)));
    }

    @Test
    public void sql_withoutExecSql() {

        List<List<RpgToken>> lines = RpgLexer.tokenizeSql(Arrays.asList("select a -- b;"));

        assertEquals("[WORD select, WORD a, COMMENT -- b;]", toString(lines.get(0)));
    }

    // ----------------------------------------------------------------------
    // Helpers
    // ----------------------------------------------------------------------

    private static List<List<RpgToken>> tokenize(String... lines) {
        return RpgLexer.tokenize(Arrays.asList(lines));
    }

    private static RpgToken getLast(List<RpgToken> tokens) {
        return tokens.get(tokens.size() - 1);
    }

    private static void assertTokens(String line, String... expected) {
        assertEquals(Arrays.toString(expected), toString(RpgLexer.tokenize(line)));
    }

    /** The tokens without the blanks */
    private static String toString(List<RpgToken> tokens) {

        List<String> result = new ArrayList<>();
        for (RpgToken token : tokens) {
            if (!token.is(Type.BLANKS)) {
                result.add(token.toString());
            }
        }

        return result.toString();
    }
}
