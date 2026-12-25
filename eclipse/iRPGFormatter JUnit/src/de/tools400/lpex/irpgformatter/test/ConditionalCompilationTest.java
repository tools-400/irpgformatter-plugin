/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.junit.Before;
import org.junit.Test;

import de.tools400.lpex.irpgformatter.formatter.RpgleFormatter;
import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.input.TextLinesInput;
import de.tools400.lpex.irpgformatter.preferences.FormatterConfig;

/**
 * Unit tests for sources with conditional compilation (<code>/IF</code>,
 * <code>/ELSE</code>, <code>/ENDIF</code>, <code>/DEFINE</code>) and
 * <code>/COPY</code> directives.
 * <p>
 * The formatter neither evaluates conditions nor resolves copy members. The
 * formatted source must compile to the same program as the original source,
 * whatever branch the compiler selects. Therefore every compiler directive must
 * keep a line of its own, and the lines of all branches must be formatted
 * alike.
 * </p>
 */
public class ConditionalCompilationTest extends AbstractTestCase {

    private static int MAX_LINE_LENGTH = 90;

    /** A compiler directive that follows other text on the same line. */
    private static final Pattern MERGED_DIRECTIVE = Pattern.compile("(?i).*\\S\\s+/(if|elseif|else|endif|define|undefine|copy|include|eof)\\b.*");

    private RpgleFormatter formatter;

    @Override
    @Before
    public void setUp() {
        super.setUp();

        formatter = new RpgleFormatter(createFormatterConfig());
        formatter.setSourceLength(MAX_LINE_LENGTH);
    }

    // ----------------------------------------------------------------------
    // Alternative statements in the branches of /IF ... /ELSE ... /ENDIF
    // ----------------------------------------------------------------------

    @Test
    public void format_alternativeExtprocOfPrototype_alreadyFormatted_unchanged() throws RpgleFormatterException {

        // Taken from LOG4RPG
        // @formatter:off
        String[] source = new String[] {
            "//  Custom appender ...",
            "//  ... prototye: new, returns TRUE on success else FALSE",
            "/if defined(DEFINE_PROCPTR)",
            "dcl-pr SrvPgmAppender_new ind extproc(g_pAppender_new);",
            "/else",
            "dcl-pr SrvPgmAppender_new ind extproc('SrvPgmAppender_new');",
            "/endif",
            "  i_pSuper   like(LOG4RPG_pAppender_t) const;",
            "  io_pHandle pointer;",
            "  i_propList like(LOG4RPG_pPropertyList_t) const;",
            "  i_prefix   like(LOG4RPG_prefix_t) const;",
            "end-pr;"
        };
        // @formatter:on

        String[] result = format(source);

        assertArrayEquals(source, result);
    }

    @Test
    public void format_alternativePrototypeHeaders_formatsBothBranches() throws RpgleFormatterException {

        // @formatter:off
        String[] result = format(
            "//  Custom appender ...",
            "/if defined(DEFINE_PROCPTR)",
            "DCL-PR SrvPgmAppender_new IND ExtProc( g_pAppender_new );",
            "/else",
            "DCL-PR SrvPgmAppender_new IND ExtProc( 'SrvPgmAppender_new' );",
            "/endif",
            "  i_pSuper   LIKE( LOG4RPG_pAppender_t ) CONST;",
            "  io_pHandle POINTER;",
            "END-PR;",
            "DCL-S after INT( 10 );"
        );
        // @formatter:on

        assertEquals(10, result.length);
        assertEquals("//  Custom appender ...", result[0]);
        assertEquals("/if defined(DEFINE_PROCPTR)", result[1]);
        assertEquals("dcl-pr SrvPgmAppender_new ind extproc(g_pAppender_new);", result[2]);
        assertEquals("/else", result[3]);
        assertEquals("dcl-pr SrvPgmAppender_new ind extproc('SrvPgmAppender_new');", result[4]);
        assertEquals("/endif", result[5]);
        assertEquals("  i_pSuper   like(LOG4RPG_pAppender_t) const;", result[6]);
        assertEquals("  io_pHandle pointer;", result[7]);
        assertEquals("end-pr;", result[8]);
        assertEquals("dcl-s after int(10);", result[9]);
        assertEquals(0, formatter.getWarningCount());
    }

    @Test
    public void format_alternativeProcedureHeaders_formatsBothBranches() throws RpgleFormatterException {

        // @formatter:off
        String[] result = format(
            "/if defined(X)",
            "DCL-PROC p EXPORT;",
            "/else",
            "DCL-PROC p;",
            "/endif",
            "  DCL-PI *n IND;",
            "  END-PI;",
            "  DCL-S v INT( 10 );",
            "  RETURN *ON;",
            "END-PROC;",
            "DCL-S after INT( 10 );"
        );
        // @formatter:on

        assertEquals(11, result.length);
        assertEquals("/if defined(X)", result[0]);
        assertEquals("dcl-proc p export;", result[1]);
        assertEquals("/else", result[2]);
        assertEquals("dcl-proc p;", result[3]);
        assertEquals("/endif", result[4]);
        assertEquals("  dcl-pi *n ind;", result[5]);
        assertEquals("  end-pi;", result[6]);
        assertEquals("  dcl-s v int(10);", result[7]);
        assertEquals("  RETURN *ON;", result[8]); // calculations are indented
                                                  // only
        assertEquals("end-proc;", result[9]);
        assertEquals("dcl-s after int(10);", result[10]);
    }

    @Test
    public void format_procedureWithOtherNameInEachBranch_keepsNames() throws RpgleFormatterException {

        // The names of DCL-PI and END-PROC must be the name of the procedure
        // (RNF3767, RNF1511), which depends on the branch.
        // @formatter:off
        String[] source = {
            "/if defined(A)",
            "dcl-proc p1;",
            "/else",
            "dcl-proc p2;",
            "/endif",
            "  dcl-pi *n;",
            "  end-pi;",
            "/if defined(A)",
            "end-proc p1;",
            "/else",
            "end-proc p2;",
            "/endif"
        };
        // @formatter:on

        formatter = createFormatterWithProcedureNames();
        assertFormattedWithoutWarning(source);
    }

    @Test
    public void format_procedureWithOtherNameInEachBranch_replacesNamesByDefault() throws RpgleFormatterException {

        // *N and END-PROC without a name fit to each branch.
        // @formatter:off
        String[] result = format(
            "/if defined(A)",
            "dcl-proc p1;",
            "/else",
            "dcl-proc p2;",
            "/endif",
            "/if defined(A)",
            "dcl-pi p1;",
            "/else",
            "dcl-pi p2;",
            "/endif",
            "end-pi;",
            "/if defined(A)",
            "end-proc p1;",
            "/else",
            "end-proc p2;",
            "/endif"
        );
        // @formatter:on

        assertEquals("  dcl-pi *n;", result[6]);
        assertEquals("  dcl-pi *n;", result[8]);
        assertEquals("end-proc;", result[12]);
        assertEquals("end-proc;", result[14]);
    }

    @Test
    public void format_procedureWithOtherNameInNestedBranch_keepsNames() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "/if defined(A)",
            "dcl-proc p1;",
            "/else",
            "/if defined(B)",
            "dcl-proc p1 export;",
            "/else",
            "dcl-proc p2;",
            "/endif",
            "/endif",
            "  dcl-pi *n;",
            "  end-pi;",
            "end-proc;"
        };
        // @formatter:on

        formatter = createFormatterWithProcedureNames();
        assertFormattedWithoutWarning(source);
    }

    @Test
    public void format_interfaceInEachBranchOfProcedure_getsNameOfItsBranch() throws RpgleFormatterException {

        formatter = createFormatterWithProcedureNames();

        // @formatter:off
        String[] result = format(
            "/if defined(A)",
            "dcl-proc p1;",
            "dcl-pi *n;",
            "end-pi;",
            "/else",
            "dcl-proc p2;",
            "dcl-pi *n;",
            "end-pi;",
            "/endif",
            "end-proc;"
        );
        // @formatter:on

        assertEquals("  dcl-pi p1;", result[2]);
        assertEquals("  dcl-pi p2;", result[6]);
        assertEquals("end-proc;", result[9]);
    }

    @Test
    public void format_procedureWithSameNameInBranches_restoresName() throws RpgleFormatterException {

        formatter = createFormatterWithProcedureNames();

        // @formatter:off
        String[] result = format(
            "/if defined(A)",
            "dcl-proc myProc export;",
            "/else",
            "dcl-proc MYPROC;",
            "/endif",
            "dcl-pi *n;",
            "end-pi;",
            "end-proc;"
        );
        // @formatter:on

        assertEquals("  dcl-pi myProc;", result[5]);
        assertEquals("end-proc myProc;", result[7]);
    }

    @Test
    public void format_alternativeIfHeaders_keepsDirectives() throws RpgleFormatterException {

        // @formatter:off
        String[] source = new String[] {
            "/if defined(X)",
            "if a = 1;",
            "/else",
            "if a = 2;",
            "/endif",
            "  b = 1;",
            "endif;"
        };
        // @formatter:on

        String[] result = format(source);

        assertDirectivesPreserved(source, result);
    }

    // ----------------------------------------------------------------------
    // Block structure of the branches
    //
    // Each branch starts with the blocks that are open at /IF. After /ENDIF
    // the formatter continues with the blocks that are open at the end of the
    // first branch.
    // ----------------------------------------------------------------------

    @Test
    public void format_alternativeInterfaceHeadersInsideProcedure_indentsLikeOneHeader() throws RpgleFormatterException {

        // @formatter:off
        String[] result = format(
            "DCL-PROC p;",
            "/if defined(X)",
            "  DCL-PI *n IND;",
            "/else",
            "  DCL-PI *n IND OPDESC;",
            "/endif",
            "    a INT( 10 );",
            "  END-PI;",
            "END-PROC;"
        );
        // @formatter:on

        assertEquals(9, result.length);
        assertEquals("dcl-proc p;", result[0]);
        assertEquals("/if defined(X)", result[1]);
        assertEquals("  dcl-pi *n ind;", result[2]);
        assertEquals("/else", result[3]);
        assertEquals("  dcl-pi *n ind opdesc;", result[4]);
        assertEquals("/endif", result[5]);
        assertEquals("    a int(10);", result[6]);
        assertEquals("  end-pi;", result[7]);
        assertEquals("end-proc;", result[8]);
    }

    @Test
    public void format_nestedConditionalGroups_indentsLikeOneHeader() throws RpgleFormatterException {

        // @formatter:off
        String[] result = format(
            "/if defined(A)",
            "/if defined(B)",
            "DCL-PR p IND EXTPROC( 'AB' );",
            "/else",
            "DCL-PR p IND EXTPROC( 'A' );",
            "/endif",
            "/else",
            "DCL-PR p IND;",
            "/endif",
            "  x INT( 10 );",
            "END-PR;",
            "DCL-S after INT( 10 );"
        );
        // @formatter:on

        assertEquals(12, result.length);
        assertEquals("dcl-pr p ind extproc('AB');", result[2]);
        assertEquals("dcl-pr p ind extproc('A');", result[4]);
        assertEquals("dcl-pr p ind;", result[7]);
        assertEquals("  x int(10);", result[9]);
        assertEquals("end-pr;", result[10]);
        assertEquals("dcl-s after int(10);", result[11]);
        assertEquals(0, formatter.getWarningCount());
    }

    @Test
    public void format_branchesEndWithDifferentBlocks_warns() throws RpgleFormatterException {

        // @formatter:off
        String[] result = format(
            "/if defined(X)",
            "DCL-DS a;",
            "/else",
            "DCL-DS a LIKEDS( t );",
            "/endif",
            "  f INT( 10 );",
            "END-DS;"
        );
        // @formatter:on

        assertEquals(0, formatter.getErrorCount());
        assertEquals(1, formatter.getWarningCount());
        assertEquals("Warning on line #5: The branches of the /IF group of line #1 end in different blocks. "
            + "The indentation of the following lines may be wrong.", formatter.getWarningMessages()[0]);
        assertEquals(5, formatter.getWarnings().get(0).getStartLineNumber());

        // continues with the blocks at the end of the first branch
        assertEquals(7, result.length);
        assertEquals("  f int(10);", result[5]);
        assertEquals("end-ds;", result[6]);
    }

    @Test
    public void format_blockIsNotOpenAfterFirstBranch_warns() throws RpgleFormatterException {

        // @formatter:off
        format(
            "/if defined(X)",
            "dcl-ds a likeds(t);",
            "/else",
            "dcl-ds a;",
            "/endif",
            "f int(10);",
            "end-ds;"
        );
        // @formatter:on

        assertEquals(0, formatter.getErrorCount());
        assertEquals(1, formatter.getWarningCount());
        assertEquals(5, formatter.getWarnings().get(0).getStartLineNumber());
    }

    @Test
    public void format_groupWithoutElseOpensBlock_warns() throws RpgleFormatterException {

        // Without /ELSE the compiler may skip the block header.
        // @formatter:off
        format(
            "/if defined(X)",
            "DCL-PR p IND;",
            "/endif",
            "  a INT( 10 );",
            "END-PR;"
        );
        // @formatter:on

        assertEquals(0, formatter.getErrorCount());
        assertEquals(1, formatter.getWarningCount());
    }

    @Test
    public void format_directivesOfGroupInsideBlock_getIndentOfIf() throws RpgleFormatterException {

        formatter.getConfig().setUnindentCompilerDirectives(false);

        // @formatter:off
        String[] result = format(
            "DCL-PROC p;",
            "/if defined(X)",
            "DCL-PR q IND EXTPROC( 'X' );",
            "/else",
            "DCL-PR q IND;",
            "/endif",
            "a INT( 10 );",
            "END-PR;",
            "END-PROC;"
        );
        // @formatter:on

        assertEquals(9, result.length);
        assertEquals("dcl-proc p;", result[0]);
        assertEquals("  /if defined(X)", result[1]);
        assertEquals("  dcl-pr q ind extproc('X');", result[2]);
        assertEquals("  /else", result[3]);
        assertEquals("  dcl-pr q ind;", result[4]);
        assertEquals("  /endif", result[5]);
        assertEquals("    a int(10);", result[6]);
        assertEquals("  end-pr;", result[7]);
        assertEquals("end-proc;", result[8]);
    }

    // ----------------------------------------------------------------------
    // Conditional lines and /COPY inside a block
    // ----------------------------------------------------------------------

    @Test
    public void format_conditionalParameter_formatsAllParameters() throws RpgleFormatterException {

        // @formatter:off
        String[] result = format(
            "DCL-PR p2 IND;",
            "  a INT( 10 );",
            "/if defined(X)",
            "  b INT( 10 );",
            "/endif",
            "  c INT( 10 );",
            "END-PR;"
        );
        // @formatter:on

        assertEquals(7, result.length);
        assertEquals("dcl-pr p2 ind;", result[0]);
        assertEquals("  a int(10);", result[1]);
        assertEquals("/if defined(X)", result[2]);
        assertEquals("  b int(10);", result[3]);
        assertEquals("/endif", result[4]);
        assertEquals("  c int(10);", result[5]);
        assertEquals("end-pr;", result[6]);
    }

    @Test
    public void format_copyAndConditionalSubfieldInDs_formatsAllSubfields() throws RpgleFormatterException {

        // @formatter:off
        String[] result = format(
            "DCL-DS myDs QUALIFIED;",
            "  f1 CHAR( 10 );",
            "  /copy qcpysrc,dsfields",
            "/if defined(X)",
            "  f2 INT( 10 );",
            "/endif",
            "END-DS;"
        );
        // @formatter:on

        assertEquals(7, result.length);
        assertEquals("dcl-ds myDs qualified;", result[0]);
        assertEquals("  f1 char(10);", result[1]);
        assertEquals("/copy qcpysrc,dsfields", result[2]); // unindent compiler
                                                           // directives
        assertEquals("/if defined(X)", result[3]);
        assertEquals("  f2 int(10);", result[4]);
        assertEquals("/endif", result[5]);
        assertEquals("end-ds;", result[6]);
    }

    // ----------------------------------------------------------------------
    // Compiler directives inside a statement
    //
    // The ILE RPG Reference ("Conditional Directives Within a Free-Form
    // Statement") allows /IF, /ELSEIF, /ELSE and /ENDIF within any free-form
    // statement other than a calculation statement (RNF0714), provided that
    // the whole conditional group lies within the statement.
    //
    // The directives split the statement into sections, which are formatted
    // on lines of their own. The directives get the indent of continuation
    // lines, the sections within a conditional group one level more.
    // ----------------------------------------------------------------------

    @Test
    public void format_directivesInsidePrototypeHeader_formatsSections() throws RpgleFormatterException {

        // @formatter:off
        String[] source = new String[] {
            "DCL-PR p3 IND",
            "/if defined(X)",
            "  ExtProc( 'P3X' )",
            "/else",
            "  ExtProc( 'P3' )",
            "/endif",
            "  ;",
            "  p INT( 10 );",
            "END-PR;"
        };
        // @formatter:on

        String[] result = format(source);

        assertDirectivesPreserved(source, result);
        assertEquals(9, result.length);
        assertEquals("dcl-pr p3 ind", result[0]);
        assertEquals("  /if defined(X)", result[1]);
        assertEquals("    extproc('P3X')", result[2]);
        assertEquals("  /else", result[3]);
        assertEquals("    extproc('P3')", result[4]);
        assertEquals("  /endif", result[5]);
        assertEquals("  ;", result[6]);
        assertEquals("  p int(10);", result[7]);
        assertEquals("end-pr;", result[8]);
    }

    @Test
    public void format_directivesInsideStandaloneField_formatsSections() throws RpgleFormatterException {

        // Valid example of the ILE RPG Reference
        // @formatter:off
        String[] source = new String[] {
            "DCL-S name",
            "  /IF DEFINED(TRUE)",
            "    CHAR(10)",
            "  /ELSE",
            "    VARCHAR(10)",
            "  /ENDIF",
            " ;"
        };
        // @formatter:on

        String[] result = format(source);

        assertDirectivesPreserved(source, result);
        assertEquals(7, result.length);
        assertEquals("dcl-s name", result[0]);
        assertEquals("  /if defined(TRUE)", result[1]);
        assertEquals("    char(10)", result[2]);
        assertEquals("  /else", result[3]);
        assertEquals("    varchar(10)", result[4]);
        assertEquals("  /endif", result[5]);
        assertEquals("  ;", result[6]);
    }

    @Test
    public void format_directivesInsideParameter_formatsSections() throws RpgleFormatterException {

        // @formatter:off
        String[] source = new String[] {
            "DCL-PI *n;",
            "  name",
            "    /IF DEFINED(TRUE)",
            "      CHAR(10)",
            "    /ELSE",
            "      VARCHAR(10)",
            "    /ENDIF",
            "    CONST;",
            "  number INT( 10 ) CONST;",
            "END-PI;"
        };
        // @formatter:on

        String[] result = format(source);

        assertDirectivesPreserved(source, result);
        assertEquals(10, result.length);
        assertEquals("dcl-pi *n;", result[0]);
        assertEquals("  name", result[1]);
        assertEquals("    /if defined(TRUE)", result[2]);
        assertEquals("      char(10)", result[3]);
        assertEquals("    /else", result[4]);
        assertEquals("      varchar(10)", result[5]);
        assertEquals("    /endif", result[6]);
        assertEquals("    const;", result[7]);
        assertEquals("  number int(10) const;", result[8]);
        assertEquals("end-pi;", result[9]);
    }

    @Test
    public void format_directivesInsideStatementOfProcedure_formatsSections() throws RpgleFormatterException {

        // Directives between statements are unindented, directives within a
        // statement get the indent of continuation lines.
        // @formatter:off
        String[] result = format(
            "DCL-PROC getName EXPORT;",
            "/IF DEFINED(TRACE)",
            "  DCL-S trace IND INZ( *ON );",
            "/ENDIF",
            "  DCL-S name",
            "  /IF DEFINED(UNICODE)",
            "    UCS2( 50 )",
            "  /ELSE",
            "    VARCHAR( 50 )",
            "  /ENDIF",
            "  ;",
            "END-PROC;"
        );
        // @formatter:on

        assertEquals(12, result.length);
        assertEquals("dcl-proc getName export;", result[0]);
        assertEquals("/if defined(TRACE)", result[1]);
        assertEquals("  dcl-s trace ind inz(*on);", result[2]);
        assertEquals("/endif", result[3]);
        assertEquals("  dcl-s name", result[4]);
        assertEquals("    /if defined(UNICODE)", result[5]);
        assertEquals("      ucs2(50)", result[6]);
        assertEquals("    /else", result[7]);
        assertEquals("      varchar(50)", result[8]);
        assertEquals("    /endif", result[9]);
        assertEquals("    ;", result[10]);
        assertEquals("end-proc;", result[11]);
    }

    @Test
    public void format_constInsideBranch_staysInBranch() throws RpgleFormatterException {

        // "Sort const/value to end" must not move CONST out of the branch.
        // @formatter:off
        String[] result = format(
            "DCL-PR p IND;",
            "  a INT( 10 )",
            "  /IF DEFINED(X)",
            "    CONST",
            "  /ENDIF",
            "  ;",
            "END-PR;"
        );
        // @formatter:on

        assertEquals(7, result.length);
        assertEquals("  a int(10)", result[1]);
        assertEquals("    /if defined(X)", result[2]);
        assertEquals("      const", result[3]);
        assertEquals("    /endif", result[4]);
        assertEquals("    ;", result[5]);
    }

    @Test
    public void format_directivesInsideParametersOfKeyword_unchanged() throws RpgleFormatterException {

        // The directives cannot be put on lines of their own, because the
        // keyword encloses them.
        // @formatter:off
        String[] source = new String[] {
            "DCL-PR p IND EXTPROC(",
            "/IF DEFINED(X)",
            "  'P3X'",
            "/ELSE",
            "  'P3'",
            "/ENDIF",
            ");",
            "END-PR;"
        };
        // @formatter:on

        String[] result = format(source);

        assertEquals(8, result.length);
        for (int i = 0; i < 7; i++) {
            assertEquals(source[i], result[i]);
        }
        assertEquals("end-pr;", result[7]);
    }

    @Test
    public void format_commentInsideBranch_unchanged() throws RpgleFormatterException {

        // The formatter would move the comment in front of the statement.
        // @formatter:off
        String[] source = new String[] {
            "DCL-S name",
            "/IF DEFINED(X)",
            "  // Unicode",
            "  UCS2( 50 )",
            "/ELSE",
            "  VARCHAR( 50 )",
            "/ENDIF",
            ";"
        };
        // @formatter:on

        String[] result = format(source);

        assertArrayEquals(source, result);
    }

    // ----------------------------------------------------------------------
    // Statements split between a copy member and the source
    // ----------------------------------------------------------------------

    @Test
    public void format_prototypeHeaderInCopyMember_onlyIndentsParameters() throws RpgleFormatterException {

        // @formatter:off
        String[] result = format(
            "/copy qcpysrc,prhead",
            "  a INT( 10 );",
            "  b INT( 10 );",
            "END-PR;",
            "DCL-S x INT( 10 );",
            "DCL-PR p4 IND;",
            "  y INT( 10 );",
            "END-PR;"
        );
        // @formatter:on

        assertEquals(8, result.length);
        assertEquals("/copy qcpysrc,prhead", result[0]);
        // Without the header the parameters look like calculations.
        assertEquals("a INT( 10 );", result[1]);
        assertEquals("b INT( 10 );", result[2]);
        assertEquals("end-pr;", result[3]);
        assertEquals("dcl-s x int(10);", result[4]);
        assertEquals("dcl-pr p4 ind;", result[5]);
        assertEquals("  y int(10);", result[6]);
        assertEquals("end-pr;", result[7]);
    }

    @Test
    public void format_copyMemberWithSubfieldsOnly_onlyIndentsSubfields() throws RpgleFormatterException {

        // Without the header the subfields look like calculations.
        // @formatter:off
        String[] result = format(
            "  f1 CHAR( 10 );",
            "  f2 INT( 10 );"
        );
        // @formatter:on

        assertEquals(2, result.length);
        assertEquals("f1 CHAR( 10 );", result[0]);
        assertEquals("f2 INT( 10 );", result[1]);
    }

    @Test
    public void format_copyMemberWithIncludeGuard_formatsPrototype() throws RpgleFormatterException {

        // @formatter:off
        String[] result = format(
            "/if not defined(LOG4RPG_PROTOS)",
            "/define LOG4RPG_PROTOS",
            "DCL-PR p1 IND;",
            "  a INT( 10 );",
            "END-PR;",
            "/endif"
        );
        // @formatter:on

        assertEquals(6, result.length);
        assertEquals("/if not defined(LOG4RPG_PROTOS)", result[0]);
        assertEquals("/define LOG4RPG_PROTOS", result[1]);
        assertEquals("dcl-pr p1 ind;", result[2]);
        assertEquals("  a int(10);", result[3]);
        assertEquals("end-pr;", result[4]);
        assertEquals("/endif", result[5]);
        assertEquals(0, formatter.getWarningCount());
    }

    // ----------------------------------------------------------------------
    // /EOF
    //
    // The compiler ignores the lines after /EOF, unless /EOF is part of a
    // conditional group, such as an include guard of a copy member.
    // ----------------------------------------------------------------------

    @Test
    public void format_linesAfterEof_unchanged() throws RpgleFormatterException {

        // @formatter:off
        String[] result = format(
            "DCL-S x INT( 10 );",
            "/eof",
            "This member contains the prototypes of the",
            "logging service program.",
            "DCL-S y INT( 10 );",
            "DCL-DS notClosed;"
        );
        // @formatter:on

        assertEquals(6, result.length);
        assertEquals("dcl-s x int(10);", result[0]);
        assertEquals("/eof", result[1]);
        assertEquals("This member contains the prototypes of the", result[2]);
        assertEquals("logging service program.", result[3]);
        assertEquals("DCL-S y INT( 10 );", result[4]);
        assertEquals("DCL-DS notClosed;", result[5]);
    }

    @Test
    public void format_eofInsideConditionalGroup_formatsRestOfMember() throws RpgleFormatterException {

        // Include guard of a copy member, see /EOF in the ILE RPG Reference
        // @formatter:off
        String[] result = format(
            "/IF DEFINED(XYZ_COPIED)",
            "/EOF",
            "/ELSE",
            "/DEFINE XYZ_COPIED",
            "DCL-PR p1 IND;",
            "  a INT( 10 );",
            "END-PR;",
            "/ENDIF"
        );
        // @formatter:on

        assertEquals(8, result.length);
        assertEquals("dcl-pr p1 ind;", result[4]);
        assertEquals("  a int(10);", result[5]);
        assertEquals("end-pr;", result[6]);
        assertEquals(0, formatter.getWarningCount());
    }

    @Test
    public void format_eofAfterConditionalGroup_ignoresRestOfMember() throws RpgleFormatterException {

        // @formatter:off
        String[] result = format(
            "/if defined(X)",
            "DCL-S a INT( 10 );",
            "/endif",
            "/eof",
            "DCL-S b INT( 10 );"
        );
        // @formatter:on

        assertEquals(5, result.length);
        assertEquals("dcl-s a int(10);", result[1]);
        assertEquals("/eof", result[3]);
        assertEquals("DCL-S b INT( 10 );", result[4]);
    }

    // ----------------------------------------------------------------------
    // Directives and the end column
    //
    // A directive cannot be split. Like a comment, a directive, that the
    // indent pushes behind the end column, stays unchanged and is reported,
    // unless it was not shorter before.
    // ----------------------------------------------------------------------

    @Test
    public void format_directiveBehindEndColumn_isKeptAndReported() throws RpgleFormatterException {

        formatter.getConfig().setUnindentCompilerDirectives(false);
        formatter.setSourceLength(40);

        // @formatter:off
        String[] result = format(
            "DCL-PROC p;",
            "if a = 1;",
            "/include qrpglesrc,mymember01_long_name",
            "endif;",
            "END-PROC;"
        );
        // @formatter:on

        assertArrayEquals(new String[] { "dcl-proc p;", "  if a = 1;", "/include qrpglesrc,mymember01_long_name", "  endif;", "end-proc;" }, result);
        assertEquals(1, formatter.getErrorCount());
        assertEquals(3, formatter.getErrors().get(0).getStartLineNumber());
    }

    @Test
    public void format_directiveUpToEndColumn_isIndented() throws RpgleFormatterException {

        formatter.getConfig().setUnindentCompilerDirectives(false);
        formatter.setSourceLength(40);

        // @formatter:off
        String[] result = format(
            "DCL-PROC p;",
            "if a = 1;",
            "/include qrpglesrc,mymember01_long_n",
            "endif;",
            "END-PROC;"
        );
        // @formatter:on

        assertEquals("    /include qrpglesrc,mymember01_long_n", result[2]);
        assertEquals(40, result[2].length());
        assertEquals(0, formatter.getErrorCount());
    }

    @Test
    public void format_directiveBehindEndColumnBefore_isIndentedIfNotLonger() throws RpgleFormatterException {

        formatter.getConfig().setUnindentCompilerDirectives(false);
        formatter.setSourceLength(40);

        // @formatter:off
        String[] result = format(
            "DCL-PROC p;",
            "if a = 1;",
            "      /include qrpglesrc,mymember01_long_name",
            "endif;",
            "END-PROC;"
        );
        // @formatter:on

        assertEquals("    /include qrpglesrc,mymember01_long_name", result[2]);
        assertEquals(0, formatter.getErrorCount());
    }

    @Test
    public void format_embeddedDirectiveBehindEndColumn_isKeptAndReported() throws RpgleFormatterException {

        formatter.setSourceLength(40);

        // @formatter:off
        String[] source = new String[] {
            "DCL-S fld",
            "/IF DEFINED(SOME_LONG_CONDITION_NAME_XY)",
            "  CHAR(10)",
            "/ELSE",
            "  CHAR(20)",
            "/ENDIF",
            "  ;"
        };
        // @formatter:on

        String[] result = format(source);

        assertArrayEquals(source, result);
        assertEquals(1, formatter.getErrorCount());
        assertEquals(1, formatter.getErrors().get(0).getStartLineNumber());
        assertEquals(7, formatter.getErrors().get(0).getEndLineNumber());
    }

    // ----------------------------------------------------------------------
    // Helpers
    // ----------------------------------------------------------------------

    private String[] format(String... source) throws RpgleFormatterException {
        return formatter.format(new TextLinesInput(source), 0).toLines();
    }

    /**
     * Asserts that the formatted source contains the compiler directives of the
     * original source in the same order, each on a line of its own.
     */
    private void assertDirectivesPreserved(String[] source, String[] result) {

        assertEquals("Compiler directives", getDirectives(source), getDirectives(result));

        for (String line : result) {
            assertFalse("Compiler directive merged into a statement: " + line, MERGED_DIRECTIVE.matcher(line).matches());
        }
    }

    private List<String> getDirectives(String[] lines) {

        List<String> directives = new ArrayList<>();
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.matches("/[a-zA-Z].*")) {
                directives.add(trimmed.toLowerCase());
            }
        }

        return directives;
    }

    // ----------------------------------------------------------------------
    // Groups, that belong together
    //
    // Behind branches with different blocks, the formatter follows each way of
    // the compiler. Groups with the same condition name select the matching
    // branches.
    // ----------------------------------------------------------------------

    @Test
    public void format_headersInComplementaryGroups_indentsLikeOneHeader() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "/if defined(A)",
            "dcl-pr p extproc('X');",
            "/endif",
            "/if not defined(A)",
            "dcl-pr p;",
            "/endif",
            "  a char(10);",
            "end-pr;",
            "dcl-s after int(10);"
        };
        // @formatter:on

        assertFormattedWithoutWarning(source);
    }

    @Test
    public void format_prototypeOrInterfaceOfSameParameters_indentsBoth() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "/if defined(PROTOTYPE)",
            "dcl-pr main extpgm('X');",
            "/else",
            "dcl-pi main;",
            "/endif",
            "  a char(10);",
            "/if defined(PROTOTYPE)",
            "end-pr;",
            "/else",
            "end-pi;",
            "/endif",
            "dcl-s after int(10);"
        };
        // @formatter:on

        assertFormattedWithoutWarning(source);
    }

    @Test
    public void format_blockStartsAndEndsInGroupsOfSameCondition_doesNotWarn() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "/if defined(AS_PROC)",
            "dcl-proc p export;",
            "/endif",
            "  dcl-s x int(10);",
            "  x = 1;",
            "  return;",
            "/if defined(AS_PROC)",
            "end-proc;",
            "/endif",
            "dcl-s after int(10);"
        };
        // @formatter:on

        assertFormattedWithoutWarning(source);
    }

    @Test
    public void format_blankBetweenDefinedAndName_groupsBelongTogether() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "/if defined (A)",
            "dcl-proc p;",
            "/endif",
            "  dcl-s x int(10);",
            "/if defined(A)",
            "end-proc;",
            "/endif"
        };
        // @formatter:on

        format(source);

        assertEquals(0, formatter.getErrorCount());
        assertEquals(0, formatter.getWarningCount());
    }

    @Test
    public void format_headersInAllBranchesOfElseIfWithoutElse_doesNotWarn() throws RpgleFormatterException {

        // Taken from FDINFDS of iRPGUnit: without one of the names, the source
        // cannot be compiled.
        // @formatter:off
        String[] source = {
            "/if defined(fileInfDS_DB)",
            "dcl-ds infDS_DB_t qualified template;",
            "/elseif defined(fileInfDS_PRTF)",
            "dcl-ds infDS_prtF_t qualified template;",
            "/endif",
            "  isOpen char(1) pos(9);",
            "end-ds;"
        };
        // @formatter:on

        assertFormattedWithoutWarning(source);
    }

    @Test
    public void format_firstBranchEndsWithEof_continuesWithOtherBranch() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "/if defined(SHORT)",
            "dcl-pr p;",
            "  a char(10);",
            "end-pr;",
            "/eof",
            "/else",
            "dcl-pr p;",
            "/endif",
            "  b char(10);",
            "end-pr;"
        };
        // @formatter:on

        assertFormattedWithoutWarning(source);
    }

    @Test
    public void format_blockEndsInOneBranchOnly_warns() throws RpgleFormatterException {

        // Without SDS_EXTENDED, the data structure is not closed.
        // @formatter:off
        String[] source = {
            "dcl-ds sds psds;",
            "  a char(10);",
            "/if defined(SDS_EXTENDED)",
            "  b char(10);",
            "end-ds;",
            "/endif",
            "dcl-s after int(10);"
        };
        // @formatter:on

        assertArrayEquals(source, format(source));
        assertEquals(1, formatter.getWarningCount());
        assertEquals(6, formatter.getWarnings().get(0).getStartLineNumber());
    }

    @Test
    public void format_headersAndEndsInNestedGroups_indentsLikeOneBlock() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "/if defined(A)",
            "/if defined(B)",
            "dcl-pr p extproc('AB');",
            "/else",
            "dcl-pr p extproc('A');",
            "/endif",
            "/else",
            "dcl-pr p;",
            "/endif",
            "  a char(10);",
            "/if defined(C)",
            "end-pr;",
            "/else",
            "/if defined(D)",
            "  d char(10);",
            "end-pr;",
            "/else",
            "/if defined(E)",
            "end-pr;",
            "/else",
            "  e char(10);",
            "end-pr;",
            "/endif",
            "/endif",
            "/endif",
            "dcl-s after int(10);"
        };
        // @formatter:on

        assertFormattedWithoutWarning(source);
    }

    @Test
    public void format_branchThatIsNeverRead_isFormatted() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "/if defined(A)",
            "/if not defined(A)",
            "dcl-pr p;",
            "  a char(10);",
            "end-pr;",
            "/endif",
            "/endif",
            "dcl-s after int(10);"
        };
        // @formatter:on

        assertFormattedWithoutWarning(source);
    }

    @Test
    public void format_groupWithOppositeConditionInBlock_keepsIndentOfBlock() throws RpgleFormatterException {

        // The first way skips the second group. It must stay the first one.
        // @formatter:off
        String[] source = {
            "/if defined(A)",
            "dcl-proc p;",
            "/endif",
            "  dcl-s x int(10);",
            "/if not defined(A)",
            "dcl-s y int(10);",
            "/endif",
            "  x = 1;",
            "/if defined(A)",
            "end-proc;",
            "/endif",
            "dcl-s after int(10);"
        };
        // @formatter:on

        assertFormattedWithoutWarning(source);
    }

    @Test
    public void format_elseIfWithoutElseInBranchThatIsNeverRead_indentsLikeOneHeader() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "/define NEW_API",
            "/if defined(NEW_API)",
            "dcl-s a int(10);",
            "/else",
            "/if defined(B)",
            "dcl-pr p extproc('B');",
            "/elseif defined(C)",
            "dcl-pr p extproc('C');",
            "/endif",
            "  a char(10);",
            "end-pr;",
            "/endif"
        };
        // @formatter:on

        assertFormattedWithoutWarning(source);
    }

    @Test
    public void format_elseIfWithoutElseBehindEofInAllBranches_indentsLikeOneHeader() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "/if defined(A)",
            "/eof",
            "/else",
            "/eof",
            "/endif",
            "/if defined(B)",
            "dcl-pr p extproc('B');",
            "/elseif defined(C)",
            "dcl-pr p extproc('C');",
            "/endif",
            "  a char(10);",
            "end-pr;"
        };
        // @formatter:on

        assertFormattedWithoutWarning(source);
    }

    @Test
    public void format_nameThatCopyMemberCanDefine_isNotKnown() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "/undefine AS_PROC",
            "/copy qcopy,settings",
            "/if defined(AS_PROC)",
            "dcl-proc p;",
            "/endif",
            "  dcl-s x int(10);",
            "/if defined(AS_PROC)",
            "end-proc;",
            "/endif"
        };
        // @formatter:on

        assertFormattedWithoutWarning(source);
    }

    @Test
    public void format_copyMemberBetweenGroupsOfSameCondition_groupsBelongTogether() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "/if defined(PROTOTYPE)",
            "dcl-pr main extpgm('X');",
            "/else",
            "dcl-pi main;",
            "/endif",
            "  a char(10);",
            "/copy qcopy,parameters",
            "/if defined(PROTOTYPE)",
            "end-pr;",
            "/else",
            "end-pi;",
            "/endif"
        };
        // @formatter:on

        assertFormattedWithoutWarning(source);
    }

    @Test
    public void format_headersInComplementaryGroupsInBranchThatIsNeverRead_indentsLikeOneHeader() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "/if defined(A)",
            "/if not defined(A)",
            "/if defined(B)",
            "dcl-pr p extproc('X');",
            "/endif",
            "/if not defined(B)",
            "dcl-pr p;",
            "/endif",
            "  a char(10);",
            "end-pr;",
            "/endif",
            "/endif"
        };
        // @formatter:on

        assertFormattedWithoutWarning(source);
    }

    @Test
    public void format_copyMemberBetweenGroupsOfDefinedName_groupsBelongTogether() throws RpgleFormatterException {

        // Without the first group, the member could define the name.
        // @formatter:off
        String[] source = {
            "/undefine PROTOTYPE",
            "/if defined(PROTOTYPE)",
            "dcl-pr main extpgm('X');",
            "/else",
            "dcl-pi main;",
            "/endif",
            "  a char(10);",
            "/copy qcopy,parameters",
            "/if defined(PROTOTYPE)",
            "end-pr;",
            "/else",
            "end-pi;",
            "/endif"
        };
        // @formatter:on

        // The compiler never reads the branches with DCL-PR and END-PR.
        String[] result = format(source);

        assertEquals("dcl-pi main;", result[4]);
        assertEquals("  a char(10);", result[6]);
        assertEquals("end-pi;", result[11]);
        assertEquals(0, formatter.getErrorCount());
        assertEquals(0, formatter.getWarningCount());
    }

    @Test
    public void format_nameDefinedInBranchThatTestsIt_isKnownBehindCopyMember() throws RpgleFormatterException {

        // @formatter:off
        String[] source = {
            "dcl-pr p;",
            "  a char(10);",
            "/if not defined(X)",
            "/define X",
            "/endif",
            "/copy qcopy,member",
            "/if defined(X)",
            "end-pr;",
            "/endif"
        };
        // @formatter:on

        assertFormattedWithoutWarning(source);
    }

    /**
     * Creates a formatter, that restores the name of the procedure in
     * <code>DCL-PI</code> and <code>END-PROC</code>.
     */
    private static RpgleFormatter createFormatterWithProcedureNames() {

        FormatterConfig config = createFormatterConfig();
        config.setReplacePiName(false);
        config.setRemoveEndProcName(false);

        RpgleFormatter formatter = new RpgleFormatter(config);
        formatter.setSourceLength(MAX_LINE_LENGTH);

        return formatter;
    }

    private void assertFormattedWithoutWarning(String[] formattedSource) throws RpgleFormatterException {

        String[] source = new String[formattedSource.length];
        for (int i = 0; i < source.length; i++) {
            source[i] = formattedSource[i].trim();
        }

        assertArrayEquals(formattedSource, format(source));
        assertEquals(0, formatter.getErrorCount());
        assertEquals(0, formatter.getWarningCount());
    }
}
