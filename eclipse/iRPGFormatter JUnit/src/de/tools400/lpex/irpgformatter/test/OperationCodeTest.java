/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/
package de.tools400.lpex.irpgformatter.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import de.tools400.lpex.irpgformatter.lexer.OperationCode;
import de.tools400.lpex.irpgformatter.lexer.RpgLexer;

/**
 * Unit tests for {@link OperationCode}: which words at the start of a
 * calculation can be an operation code.
 */
public class OperationCodeTest {

    @Test
    public void operandBehindBlank() {
        assertOperationCode("IF", "", "  if a = b;");
        assertOperationCode("ENDIF", "", "endif;");
        assertOperationCode("RETURN", "", "return");
        assertOperationCode("EVAL-CORR", "", "eval-corr a = b;");
        assertOperationCode("ON-ERROR", "", "on-error;");
    }

    /** Accepted by the compiler of IBM i 7.5, see DEVELOPMENT.md. */
    @Test
    public void operandWithoutBlank() {
        assertOperationCode("IF", "", "if%len(c)=1;");
        assertOperationCode("IF", "", "if'a'=c;");
        assertOperationCode("IF", "", "if*in01;");
        assertOperationCode("IF", "", "if+1=n;");
        assertOperationCode("IF", "", "if.5=n;");
        assertOperationCode("IF", "", "if,5=n;");
    }

    @Test
    public void extender() {
        assertOperationCode("IF", "(M)", "if(m)a;");
        assertOperationCode("CHAIN", "(NE)", "chain( ne ) k f;");
        assertOperationCode("IF", "", "if(x=y);");
        assertOperationCode("IF", "", "if (m) = 1;");
    }

    @Test
    public void assignment_isNoOperationCode() {
        assertNull(find("dow-=1;"));
        assertNull(find("dow+=1;"));
        assertNull(find("dow*=2;"));
        assertNull(find("dow**=2;"));
        assertNull(find("if-1=n;"));
        assertNull(find("if=1;"));
    }

    @Test
    public void name_isNoOperationCode() {
        assertNull(find("if# = 1;"));
        assertNull(find("if.a = 1;"));
        assertNull(find("%len(a) = 1;"));
        assertNull(find(""));
    }

    private static void assertOperationCode(String text, String extender, String line) {
        assertEquals(text, find(line).getText());
        assertEquals(extender, find(line).getExtender());
    }

    private static OperationCode find(String line) {
        return OperationCode.find(RpgLexer.tokenize(line));
    }
}
