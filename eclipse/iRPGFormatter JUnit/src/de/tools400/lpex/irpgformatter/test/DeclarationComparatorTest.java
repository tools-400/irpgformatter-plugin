/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import de.tools400.lpex.irpgformatter.formatter.DeclarationComparator;
import de.tools400.lpex.irpgformatter.parser.StatementType;

/**
 * Unit tests for {@link DeclarationComparator}.
 */
public class DeclarationComparatorTest {

    // --- all declarations ---

    @Test
    public void blanksAndCasing_areIgnored() {
        assertSame(StatementType.DCL_S, "dcl-s  x\tchar( 10:2 )inz ('a' ) ;", "DCL-S x CHAR(10: 2) INZ('a');");
        assertSame(StatementType.CTL_OPT, "ctl-opt option(*srcstmt:*nodebugio);", "CTL-OPT OPTION( *SRCSTMT : *NODEBUGIO );");
    }

    @Test
    public void blanksBetweenWords_areCompared() {
        assertDifferent(StatementType.DCL_F, "dcl-f d sfile(a: b);", "dcl-f d sfile(ab);");
        assertDifferent(StatementType.DCL_F, "dcl-f d sfile(a b);", "dcl-f d sfile(ab);");
        assertDifferent(StatementType.DCL_DS, "dcl-ds a qualified;", "dcl-ds aqualified;");
    }

    @Test
    public void literals_areComparedAsTheyAre() {
        assertSame(StatementType.DCL_S, "dcl-s x inz('it''s; a:b // c');", "DCL-S x INZ('it''s; a:b // c');");
        assertDifferent(StatementType.DCL_S, "dcl-s x inz('a');", "dcl-s x inz('A');");
        assertDifferent(StatementType.DCL_S, "dcl-s x inz(*all'ab cd');", "dcl-s x inz(*all'ab: cd');");
        assertDifferent(StatementType.DCL_C, "dcl-c X *all'-  ';", "dcl-c X *all'- ';");
    }

    @Test
    public void longLiteral_isCompared() {

        StringBuilder literal = new StringBuilder();
        for (int i = 0; i < 20000; i++) {
            literal.append("a''");
        }

        String statement = "dcl-c X '" + literal + "';";
        assertSame(StatementType.DCL_C, statement, statement);
        assertDifferent(StatementType.DCL_C, statement, "dcl-c X '" + literal + "b';");
    }

    @Test
    public void lostOrAddedParts_areDifferent() {
        assertDifferent(StatementType.DCL_S, "dcl-s p inz(%addr(value(3)));", "dcl-s p inz(%addr(value));");
        assertDifferent(StatementType.DCL_S, "dcl-s x dim(A + 1);", "dcl-s x dim(A: +: 1);");
        assertDifferent(StatementType.END_DS, "end-ds text;", "end-ds;");
        assertDifferent(StatementType.CTL_OPT, "ctl-opt dftactgrp();", "ctl-opt dftactgrp;");
    }

    /**
     * The colon is the default separator of *HMS (ILE RPG Reference 7.3, page
     * 272), the tokenizer takes it for a delimiter.
     */
    @Test
    public void colonInFrontOfClosingBracket_isIgnored() {
        assertSame(StatementType.DCL_S, "dcl-s t time(*hms:);", "DCL-S t TIME(*HMS);");
        assertSame(StatementType.DCL_S, "dcl-s t time(*hms : );", "DCL-S t TIME(*HMS);");
        assertDifferent(StatementType.DCL_S, "dcl-s t time(*hms.);", "DCL-S t TIME(*HMS);");
    }

    @Test
    public void comments_areCompared() {
        assertSame(StatementType.DCL_S, "dcl-s x ind;   // it's  x ", "DCL-S x IND; // it's  x");
        assertDifferent(StatementType.DCL_S, "dcl-s x ind; // a", "dcl-s x ind;");
        assertDifferent(StatementType.DCL_S, "dcl-s x ind; // a", "dcl-s x ind; // A");
    }

    // --- effects of the rules ---

    @Test
    public void constKeywordOfConstant_mayBeAddedOrRemoved() {
        assertSame(StatementType.DCL_C, "dcl-c X 5;", "DCL-C X CONST(5);");
        assertSame(StatementType.DCL_C, "dcl-c X const( %size(a) ); // (b);", "DCL-C X %size(a); // (b);");
        assertSame(StatementType.DCL_C, "dcl-c X const('a);');", "DCL-C X 'a);';");
        assertSame(StatementType.DCL_C, "dcl-c X (5);", "DCL-C X CONST((5));");
        assertDifferent(StatementType.DCL_C, "dcl-c X 5 + 3;", "dcl-c X const(5) + 3;");
        assertDifferent(StatementType.DCL_C, "dcl-c X const(5);", "dcl-c X 6;");
        assertDifferent(StatementType.DCL_S, "dcl-s X const(5);", "dcl-s X 5;");
    }

    @Test
    public void constAndValueOfSubField_mayBeMoved() {
        assertSame(StatementType.DCL_SUBF, "a const char(10);", "a CHAR(10) CONST;");
        assertSame(StatementType.DCL_SUBF, "dcl-parm value value char(10) options(*nopass);", "DCL-PARM value CHAR(10) OPTIONS(*NOPASS) VALUE;");
        assertDifferent(StatementType.DCL_SUBF, "value char(10) value;", "char(10) value value;");
        assertDifferent(StatementType.DCL_SUBF, "dcl-subf value char(10) value;", "dcl-subf char(10) value value;");
        assertDifferent(StatementType.DCL_SUBF, "a const char(10);", "a char(10);");
        assertDifferent(StatementType.DCL_SUBF, "a char(10) inz;", "a inz char(10);");
    }

    @Test
    public void nameOfProcedureInterface_mayBeReplaced() {
        assertSame(StatementType.DCL_PI, "dcl-pi *n int(10);", "DCL-PI doIt INT(10);");
        assertSame(StatementType.DCL_PI, "dcl-pi doIt int(10);", "DCL-PI *N INT(10);");
        assertDifferent(StatementType.DCL_PI, "dcl-pi doIt int(10);", "dcl-pi doThat int(10);");
        assertDifferent(StatementType.DCL_PI, "dcl-pi *n int(10);", "dcl-pi doIt int(5);");
    }

    @Test
    public void nameOfEndProc_mayBeAddedOrRemoved() {
        assertSame(StatementType.END_PROC, "end-proc;", "END-PROC doIt;");
        assertSame(StatementType.END_PROC, "end-proc doIt; // doIt", "END-PROC; // doIt");
        assertDifferent(StatementType.END_PROC, "end-proc main;", "END-PROC main MAIN;");
    }

    private static void assertSame(StatementType type, String original, String formatted) {
        assertTrue(original + " -> " + formatted, DeclarationComparator.isSameDeclaration(type, original, formatted));
    }

    private static void assertDifferent(StatementType type, String original, String formatted) {
        assertFalse(original + " -> " + formatted, DeclarationComparator.isSameDeclaration(type, original, formatted));
    }

    /**
     * The value of a constant can follow its name without a blank.
     */
    @Test
    public void valueDirectlyBehindName() {

        for (String value : new String[] { "'abc'", "*ON", "-5", "+5", ",5", "%SIZE(b)" }) {
            assertTrue(value, DeclarationComparator.isSameDeclaration(StatementType.DCL_C, "dcl-c A" + value + ";", "dcl-c A " + value + ";"));
            assertTrue(value, DeclarationComparator.isSameDeclaration(StatementType.DCL_C, "dcl-c A" + value + ";", "dcl-c A const(" + value + ");"));
            assertTrue(value, DeclarationComparator.isSameDeclaration(StatementType.DCL_SUBF, "A" + value + ";", "A " + value + ";"));
        }

        assertFalse(DeclarationComparator.isSameDeclaration(StatementType.DCL_C, "dcl-c A-5;", "dcl-c A 5;"));
        assertFalse(DeclarationComparator.isSameDeclaration(StatementType.DCL_C, "dcl-c A5;", "dcl-c A 5;"));
        assertFalse(DeclarationComparator.isSameDeclaration(StatementType.DCL_S, "dcl-s A'x';", "dcl-s A 'x';"));
    }
}
