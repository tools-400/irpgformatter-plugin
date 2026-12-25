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
import static org.junit.Assert.assertNull;

import org.junit.Test;

import de.tools400.lpex.irpgformatter.formatter.RpgleFormatter;
import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.input.TextLinesInput;
import de.tools400.lpex.irpgformatter.preferences.FormatterConfig;
import de.tools400.lpex.irpgformatter.preferences.KeywordCasingStyle;
import de.tools400.lpex.irpgformatter.preferences.ParameterSpacingStyle;
import de.tools400.lpex.irpgformatter.preferences.Preferences;
import de.tools400.lpex.irpgformatter.rules.casing.FormatCompilerDirectiveRule;

public class FormatCompilerDirectiveRuleTest extends AbstractTestCase {

    @Test
    public void uppercase_copy() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.UPPERCASE);
        assertEquals("/COPY library/file.member", rule.format("/copy library/file.member"));
    }

    @Test
    public void uppercase_include() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.UPPERCASE);
        assertEquals("/INCLUDE library/file.member", rule.format("/include library/file.member"));
    }

    @Test
    public void lowercase_copy() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.LOWERCASE);
        assertEquals("/copy library/file.member", rule.format("/COPY library/file.member"));
    }

    @Test
    public void lowercase_include() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.LOWERCASE);
        assertEquals("/include library/file.member", rule.format("/INCLUDE library/file.member"));
    }

    @Test
    public void upperCamel_copy() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.UPPER_CAMEL);
        assertEquals("/Copy library/file.member", rule.format("/COPY library/file.member"));
    }

    @Test
    public void firstUpper_include() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.FIRST_UPPER);
        assertEquals("/Include library/file.member", rule.format("/INCLUDE library/file.member"));
    }

    @Test
    public void lowerCamel_copy() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.LOWER_CAMEL);
        assertEquals("/copy library/file.member", rule.format("/COPY library/file.member"));
    }

    @Test
    public void with_comment() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.LOWER_CAMEL);
        assertEquals("/copy library/file.member // a comment", rule.format("/COPY library/file.member   // a comment"));
    }

    @Test
    public void function_comment() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.UPPERCASE);
        assertEquals("/IF DEFINED(MYDEF) // a comment", rule.format("/if defined(MYDEF)   // a comment"));
    }

    @Test
    public void withoutParameters_with_comment() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.UPPERCASE);
        assertEquals("/EOF // a comment", rule.format("/eof   // a comment"));
    }

    @Test
    public void directiveWithoutParameters() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.UPPERCASE);
        assertEquals("/EOF", rule.format("/eof"));
    }

    @Test
    public void directiveWithoutParameters_lowercase() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.LOWERCASE);
        assertEquals("/eof", rule.format("/EOF"));
    }

    @Test
    public void nonDirective_passThrough() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.UPPERCASE);
        assertEquals("dcl-s myVar char(10);", rule.format("dcl-s myVar char(10);"));
    }

    @Test
    public void nullInput() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.UPPERCASE);
        assertNull(rule.format(null));
    }

    @Test
    public void emptyInput() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.UPPERCASE);
        assertEquals("", rule.format(""));
    }

    @Test
    public void parametersPreservedAsIs() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.LOWERCASE);
        assertEquals("/copy QSYSINC/QRPGLESRC.QUSEC", rule.format("/COPY QSYSINC/QRPGLESRC.QUSEC"));
    }

    @Test
    public void uppercase_if() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.UPPERCASE);
        assertEquals("/IF DEFINED(MYDEF)", rule.format("/if defined(MYDEF)"));
    }

    @Test
    public void ifNotDefined_allStyles() {
        assertEquals("/IF NOT DEFINED(MyDef)", createRule(KeywordCasingStyle.UPPERCASE).format("/if not defined(MyDef)"));
        assertEquals("/if not defined(MyDef)", createRule(KeywordCasingStyle.LOWERCASE).format("/IF NOT DEFINED(MyDef)"));
        assertEquals("/if not defined(MyDef)", createRule(KeywordCasingStyle.LOWER_CAMEL).format("/IF NOT DEFINED(MyDef)"));
        assertEquals("/If Not Defined(MyDef)", createRule(KeywordCasingStyle.UPPER_CAMEL).format("/IF NOT DEFINED(MyDef)"));
        assertEquals("/If Not Defined(MyDef)", createRule(KeywordCasingStyle.FIRST_UPPER).format("/if not defined(MyDef)"));
    }

    @Test
    public void elseIfNotDefined_withComment() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.LOWERCASE);
        assertEquals("/elseif not defined(MyDef) // NOT here", rule.format("/ELSEIF NOT DEFINED(MyDef) // NOT here"));
    }

    @Test
    public void conditionNameNot_isKept() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.LOWERCASE);
        assertEquals("/if defined(NOT)", rule.format("/IF DEFINED(NOT)"));
        assertEquals("/if not defined(NOT)", rule.format("/IF NOT DEFINED(NOT)"));
        assertEquals("/define NOT", rule.format("/DEFINE NOT"));
    }

    @Test
    public void uppercase_define() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.UPPERCASE);
        assertEquals("/DEFINE MYDEF", rule.format("/define MYDEF"));
    }

    @Test
    public void uppercase_endif() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.UPPERCASE);
        assertEquals("/ENDIF", rule.format("/endif"));
    }

    // --- text behind the operand of /copy, /include, /define, /title ---

    @Test
    public void copy_textBehindMember_unchanged() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.LOWERCASE);
        assertEquals("/copy QCOPYLE,QUSRJOBI Retrieve Job Information (QUSRJOBI) API",
            rule.format("/COPY QCOPYLE,QUSRJOBI                       Retrieve Job Information (QUSRJOBI) API"));
    }

    @Test
    public void copy_textWithColon_unchanged() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.LOWERCASE);
        assertEquals("/copy QBASICS1,PBASICS1 SrvPgm: Basics 1", rule.format("/COPY QBASICS1,PBASICS1                      SrvPgm: Basics 1"));
    }

    @Test
    public void copy_textWithKeywords_unchanged() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.UPPERCASE);
        assertEquals("/COPY QCPYSRC,TYPES Defined(X), not used: Like and Const",
            rule.format("/copy QCPYSRC,TYPES  Defined(X), not used: Like and Const"));
    }

    @Test
    public void include_ifsPathWithBlanksAndText_unchanged() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.UPPERCASE);
        assertEquals("/INCLUDE '/home/my dir/inc.rpgleinc' Types (V2)", rule.format("/include '/home/my dir/inc.rpgleinc'   Types (V2)"));
    }

    @Test
    public void define_textBehindName_unchanged() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.UPPERCASE);
        assertEquals("/DEFINE internal_prototype Prototype (internal)", rule.format("/define internal_prototype   Prototype (internal)"));
    }

    @Test
    public void title_textUnchanged() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.UPPERCASE);
        assertEquals("/TITLE Peek/400: Display (Main)", rule.format("/title Peek/400: Display (Main)"));
    }

    // --- parameters of /set and /restore, joined like those of ctl-opt ---

    @Test
    public void set_ccsid_keepsTheColon() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.LOWERCASE);
        assertEquals("/set ccsid(*CHAR: 37) ccsid(*UCS2: 1200)", rule.format("/SET CCSID(*CHAR : 37) CCSID(*UCS2:1200)"));
    }

    @Test
    public void set_ccsidDatfmtTimfmt() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.UPPERCASE);
        assertEquals("/SET CCSID(*UCS2: 13488) DATFMT(*ISO) TIMFMT(*HMS)", rule.format("/set ccsid(*UCS2 : 13488) datfmt(*ISO) timfmt(*HMS)"));
    }

    @Test
    public void set_ccsid_parameterSpacingNone() {
        Preferences.getInstance().setParameterSpacingStyle(ParameterSpacingStyle.NONE);
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.LOWERCASE);
        assertEquals("/set ccsid(*CHAR:37)", rule.format("/SET CCSID(*CHAR : 37)"));
    }

    @Test
    public void restore_ccsid() {
        FormatCompilerDirectiveRule rule = createRule(KeywordCasingStyle.LOWERCASE);
        assertEquals("/restore ccsid(*CHAR) datfmt", rule.format("/RESTORE CCSID(*CHAR) DATFMT"));
    }

    /**
     * The formatter joins the parameters with the parameter spacing of its
     * configuration.
     */
    @Test
    public void set_ccsid_inSource_parameterSpacingBoth() throws RpgleFormatterException {

        FormatterConfig config = createFormatterConfig();
        config.setParameterSpacingStyle(ParameterSpacingStyle.BOTH);
        RpgleFormatter formatter = new RpgleFormatter(config);
        formatter.setSourceLength(100);

        String[] result = formatter.format(new TextLinesInput("/SET CCSID(*CHAR : 37)", "dcl-s text char(10);"), 0).toLines();

        assertEquals(0, formatter.getErrorCount());
        assertArrayEquals(new String[] { "/set ccsid( *CHAR : 37 )", "dcl-s text char( 10 );" }, result);
    }

    private static FormatCompilerDirectiveRule createRule(KeywordCasingStyle keywordCasingStyle) {

        FormatterConfig config = createFormatterConfig();
        config.setKeywordCasingStyle(keywordCasingStyle);

        return new FormatCompilerDirectiveRule(config);
    }
}
