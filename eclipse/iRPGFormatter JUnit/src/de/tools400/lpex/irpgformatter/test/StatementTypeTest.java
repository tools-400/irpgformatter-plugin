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

import org.junit.Test;

import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.parser.StatementIdentifier;
import de.tools400.lpex.irpgformatter.parser.StatementType;

/**
 * Unit tests for {@link StatementIdentifier} and {@link StatementType}.
 */
public class StatementTypeTest extends AbstractTestCase {

    @Test
    public void ctl_opt() throws RpgleFormatterException {
        String line = "ctl-opt debug option(*srcstmt: *nodebugio);";
        assertEquals(StatementType.CTL_OPT, StatementIdentifier.identifyStatementType(line));
    }

    @Test
    public void dcl_f() throws RpgleFormatterException {
        String line = "dcl-f QSYSPRT printer(80) oflind(*in70) usropn;";
        assertEquals(StatementType.DCL_F, StatementIdentifier.identifyStatementType(line));
    }

    @Test
    public void dcl_c() throws RpgleFormatterException {
        String line = "dcl-c MY_CONSTANT 1;";
        assertEquals(StatementType.DCL_C, StatementIdentifier.identifyStatementType(line));
    }

    @Test
    public void dcl_ds() throws RpgleFormatterException {
        String line = "dcl-ds myStructure_t qualified template;";
        assertEquals(StatementType.DCL_DS, StatementIdentifier.identifyStatementType(line));
        assertFalse(StatementIdentifier.isSingleLineStatement(line));
    }

    @Test
    public void dcl_ds_implicitly_closed() throws RpgleFormatterException {
        String line = "dcl-ds myStructure likeds(myStructure_t);";
        assertEquals(StatementType.DCL_DS, StatementIdentifier.identifyStatementType(line));
        assertTrue(StatementIdentifier.isSingleLineStatement(line));
    }

    @Test
    public void dcl_ds_closed_in_same_statement() throws RpgleFormatterException {
        String line = "dcl-ds myFile extname('MYFILE') qualified inz end-ds; // single line statement";
        assertEquals(StatementType.DCL_DS, StatementIdentifier.identifyStatementType(line));
        assertTrue(StatementIdentifier.isSingleLineStatement(line));
    }

    @Test
    public void dcl_pr() throws RpgleFormatterException {
        String line = "dcl-pr myPrototype ind extproc('MODULE_myPrototype');";
        assertEquals(StatementType.DCL_PR, StatementIdentifier.identifyStatementType(line));
        assertFalse(StatementIdentifier.isSingleLineStatement(line));
    }

    @Test
    public void dcl_pr_implicitly_closed() throws RpgleFormatterException {
        String line = "dcl-pr myPrototype ind extproc('MODULE_myPrototype') end-pr; // single line statement";
        assertEquals(StatementType.DCL_PR, StatementIdentifier.identifyStatementType(line));
        assertTrue(StatementIdentifier.isSingleLineStatement(line));
    }

    /**
     * A prototype with the keyword OVERLOAD has no parameters and does not end
     * with END-PR (ILE RPG Reference 7.3, page 459).
     */
    @Test
    public void dcl_pr_overload() throws RpgleFormatterException {
        assertTrue(StatementIdentifier.isSingleLineStatement("DCL-PR format VARCHAR(100) OVERLOAD(format_date : retrieve_message);"));
        assertTrue(StatementIdentifier.isSingleLineStatement("dcl-pr assertEqual overload(assertEqual_string : assertEqual_float);"));
        assertFalse(StatementIdentifier.isSingleLineStatement("dcl-pr format extproc('OVERLOAD');"));
    }

    /**
     * Only a keyword with parameters closes a declaration. A name, that is
     * spelled like the keyword, has none.
     */
    @Test
    public void keywordWithoutParameters_doesNotCloseDeclaration() throws RpgleFormatterException {
        assertFalse(StatementIdentifier.isSingleLineStatement("dcl-pr overload ind;"));
        assertFalse(StatementIdentifier.isSingleLineStatement("dcl-ds likeds qualified;"));
        assertFalse(StatementIdentifier.isSingleLineStatement("dcl-ds likerec qualified;"));
        assertTrue(StatementIdentifier.isSingleLineStatement("dcl-ds *n likeds(other);"));
        assertTrue(StatementIdentifier.isSingleLineStatement("dcl-ds myStructure likeds (other);"));
        assertTrue(StatementIdentifier.isSingleLineStatement("dcl-ds\tmyStructure likeds(other);"));
        assertTrue(StatementIdentifier.isSingleLineStatement("dcl-ds\tmyStructure likerec(other : *all);"));
    }

    @Test
    public void dcl_pi() throws RpgleFormatterException {
        String line = "dcl-pi myProcedure ind extproc(*dclcase);";
        assertEquals(StatementType.DCL_PI, StatementIdentifier.identifyStatementType(line));
        assertFalse(StatementIdentifier.isSingleLineStatement(line));
    }

    @Test
    public void dcl_pi_implicitly_closed() throws RpgleFormatterException {
        String line = "dcl-pi myProcedure ind extproc(*dclcase) end-pi; // single line statement";
        assertEquals(StatementType.DCL_PI, StatementIdentifier.identifyStatementType(line));
        assertTrue(StatementIdentifier.isSingleLineStatement(line));
    }

    @Test
    public void dcl_s() throws RpgleFormatterException {
        String line = "dcl-s myPointer pointer;";
        assertEquals(StatementType.DCL_S, StatementIdentifier.identifyStatementType(line));
    }

    /*
     * Sub-fields are identified as StatementType.OTHER, because statement type
     * is identified without context
     */
    @Test
    public void dcl_subf_all() {
        //@formatter:off
        String[] lines = new String[] {
            "dcl-s myPointer pointer;",
            "dcl-pr myPrototype extproc('MODULE_myPrototype');",
            "  mySubField1 varchar(10);",
            "  mySubField2 varchar(10);",
            "end-pr;",
            "dcl-c MY_CONSTANT 1;"
        };
        StatementType[] expected = new StatementType[] {
            StatementType.DCL_S,
            StatementType.DCL_PR,
            StatementType.OTHER,
            StatementType.OTHER,
            StatementType.END_PR,
            StatementType.DCL_C
        };
        //@formatter:off
        for (int i = 0; i < lines.length; i++) {
            assertEquals(expected[i], StatementIdentifier.identifyStatementType(lines[i]));
        }
    }

    /*
     * Sub-fields are identified as StatementType.OTHER, because statement type is identified without context
     */
    @Test
    public void dcl_subf_range() {
        //@formatter:off
        String[] lines = new String[] {
            "dcl-s myPointer pointer;",
            "dcl-pr myPrototype extproc('MODULE_myPrototype');",
            "  mySubField1 varchar(10);",
            "  mySubField2 varchar(10);",
            "end-pr;",
            "dcl-c MY_CONSTANT 1;"
        };
        StatementType[] expected = new StatementType[] {
            null,
            null,
            StatementType.OTHER,
            StatementType.OTHER,
            null,
            null
        };
        //@formatter:off
        for (int i = 2; i <= 3; i++) {
            assertTrue(expected[i] != null);
            assertEquals(expected[i], StatementIdentifier.identifyStatementType(lines[i]));
        }
    }

    @Test
    public void end_ds() throws RpgleFormatterException {
        String line = "end-ds;";
        assertEquals(StatementType.END_DS, StatementIdentifier.identifyStatementType(line));
    }

    @Test
    public void end_pr() throws RpgleFormatterException {
        String line = "end-pr;";
        assertEquals(StatementType.END_PR, StatementIdentifier.identifyStatementType(line));
    }

    @Test
    public void end_pi() throws RpgleFormatterException {
        String line = "end-pi;";
        assertEquals(StatementType.END_PI, StatementIdentifier.identifyStatementType(line));
    }

    @Test
    public void compiler_directive() throws RpgleFormatterException {
        //@formatter:off
        String[] lines = new String[] {
            "/copy library/file member",
            "/include library/file member",
            "/eject",
            "/define MY_LABEL",
            "/if defined(MY_LABEL)",
            "/if not defined(MY_LABEL)",
            "/endif"
        };
        //@formatter:off
        for (String line : lines) {
            assertEquals(StatementType.COMPILER_DIRECTIVE, StatementIdentifier.identifyStatementType(line));
        }
    }

    @Test
    public void comment() throws RpgleFormatterException {
        String line = "// my line comment";
        assertEquals(StatementType.COMMENT, StatementIdentifier.identifyStatementType(line));
    }

    @Test
    public void free_directive() throws RpgleFormatterException {
        String line = "**Free";
        assertEquals(StatementType.FREE_DIRECTIVE, StatementIdentifier.identifyStatementType(line));
    }

    @Test
    public void blank() throws RpgleFormatterException {
        //@formatter:off
        String[] lines = new String[] {
            "",
            "   "
        };
        //@formatter:off
        for (String line : lines) {
            assertEquals(StatementType.BLANK, StatementIdentifier.identifyStatementType(line));
        }
    }

    @Test
    public void other() throws RpgleFormatterException {
        //@formatter:off
        String[] lines = new String[] {
            "  a = b + c",
            "ifCounter = 1;",
            "dsply 'Hello';",
            "execute = *on;"
        };
        //@formatter:off
        for (String line : lines) {
            assertEquals(StatementType.OTHER, StatementIdentifier.identifyStatementType(line));
        }
    }

    @Test
    public void calculation_blocks() throws RpgleFormatterException {
        assertEquals(StatementType.IF, StatementIdentifier.identifyStatementType("if (bar = 'foo');"));
        assertEquals(StatementType.IF, StatementIdentifier.identifyStatementType("  IF(M) a > b;"));
        assertEquals(StatementType.ENDIF, StatementIdentifier.identifyStatementType("endif;"));
        assertEquals(StatementType.DOW, StatementIdentifier.identifyStatementType("dow not %eof();"));
        assertEquals(StatementType.DOU, StatementIdentifier.identifyStatementType("dou %eof();"));
        assertEquals(StatementType.ENDDO, StatementIdentifier.identifyStatementType("enddo;"));
        assertEquals(StatementType.FOR, StatementIdentifier.identifyStatementType("for i = 1 to 10;"));
        assertEquals(StatementType.ENDFOR, StatementIdentifier.identifyStatementType("endfor;"));
        assertEquals(StatementType.SELECT, StatementIdentifier.identifyStatementType("select;"));
        assertEquals(StatementType.ENDSL, StatementIdentifier.identifyStatementType("endsl;"));
        assertEquals(StatementType.MONITOR, StatementIdentifier.identifyStatementType("monitor;"));
        assertEquals(StatementType.ENDMON, StatementIdentifier.identifyStatementType("endmon;"));
        assertEquals(StatementType.BEGSR, StatementIdentifier.identifyStatementType("begsr init;"));
        assertEquals(StatementType.ENDSR, StatementIdentifier.identifyStatementType("endsr;"));
    }

    @Test
    public void calculation_execSql() throws RpgleFormatterException {
        assertEquals(StatementType.EXEC_SQL, StatementIdentifier.identifyStatementType("exec sql select 1 into :x from sysibm.sysdummy1;"));
        assertEquals(StatementType.EXEC_SQL, StatementIdentifier.identifyStatementType("  EXEC  SQL"));
    }

    @Test
    public void calculation_forEach_isNotFor() throws RpgleFormatterException {
        assertEquals(StatementType.FOR_EACH, StatementIdentifier.identifyStatementType("for-each item in items;"));
    }

    @Test
    public void calculation_branches() throws RpgleFormatterException {
        assertEquals(StatementType.ELSEIF, StatementIdentifier.identifyStatementType("elseif a = 1;"));
        assertEquals(StatementType.ELSE, StatementIdentifier.identifyStatementType("else;"));
        assertEquals(StatementType.WHEN, StatementIdentifier.identifyStatementType("when a = 1;"));
        assertEquals(StatementType.WHEN_IS, StatementIdentifier.identifyStatementType("when-is 1;"));
        assertEquals(StatementType.WHEN_IN, StatementIdentifier.identifyStatementType("when-in %list(1: 2);"));
        assertEquals(StatementType.SELECT_OTHER, StatementIdentifier.identifyStatementType("other;"));
        assertEquals(StatementType.ON_ERROR, StatementIdentifier.identifyStatementType("on-error 1211;"));
        assertEquals(StatementType.ON_EXCP, StatementIdentifier.identifyStatementType("on-excp 'CPF0001';"));
        assertEquals(StatementType.ON_EXIT, StatementIdentifier.identifyStatementType("on-exit;"));
    }
}
