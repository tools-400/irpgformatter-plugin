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

import org.junit.Before;
import org.junit.Test;

import de.tools400.lpex.irpgformatter.formatter.RpgleFormatter;
import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.input.TextLinesInput;
import de.tools400.lpex.irpgformatter.preferences.CalculationFormatter;
import de.tools400.lpex.irpgformatter.preferences.KeywordCasingStyle;

/**
 * Unit tests for the casing of the built-in functions in declarations, see
 * preference "Apply keyword casing to operation codes and built-in functions".
 */
public class BuiltInFunctionsInDeclarationsTest extends AbstractTestCase {

    private RpgleFormatter formatter;

    @Override
    @Before
    public void setUp() {
        super.setUp();

        formatter = new RpgleFormatter(createFormatterConfig());
        formatter.setSourceLength(80);
        formatter.getConfig().setFormatOperationCodesAndBuiltInFunctions(true);
        formatter.getConfig().setKeywordCasingStyle(KeywordCasingStyle.UPPER_CAMEL);
    }

    @Test
    public void parameterOfAKeyword() throws RpgleFormatterException {
        assertFormatted("Dcl-S x Char(%Size(bb: *All)) Dim(%Elem(arr));", "dcl-s x char(%SIZE (bb:*all)) dim(%elem(arr));");
        assertFormatted("Dcl-S x Pointer Inz(%Addr(%Trim(arr(3))));", "dcl-s x pointer inz(%ADDR(%trim(arr(3))));");
    }

    @Test
    public void valueOfAConstant() throws RpgleFormatterException {

        assertFormatted("Dcl-C x %SubDt(a);", "dcl-c x %subdt(a);");

        formatter.getConfig().setUseConstKeyword(true);
        assertFormatted("Dcl-C x Const(%SubDt(a));", "dcl-c x %subdt(a);");
    }

    @Test
    public void wrapped() throws RpgleFormatterException {

        formatter.setSourceLength(30);

        assertFormatted(new String[] { "Dcl-S abcdefgh Char(%Size(", "  bbbbbbbbbbbb: *All)) Inz(", "  %Trim(%Subst(aaaaaaaaaaaa:", "  1: 5)));" },
            "dcl-s abcdefgh char(%size(bbbbbbbbbbbb:*all)) inz(%trim(%subst(aaaaaaaaaaaa:1:5)));");
    }

    /**
     * Literals, arrays with an index and unknown functions stay unchanged.
     */
    @Test
    public void otherWords() throws RpgleFormatterException {
        assertFormatted("Dcl-S x Char(5) Inz('%size(a)') Dim(size(3)) Like(%myfunc(a));",
            "dcl-s x char(5) inz('%size(a)') dim(size(3)) like(%myfunc(a));");
    }

    @Test
    public void off_leavesCasingUnchanged() throws RpgleFormatterException {

        formatter.getConfig().setFormatOperationCodesAndBuiltInFunctions(false);

        assertFormatted("Dcl-S x Char(%SIZE(a));", "dcl-s x char(%SIZE(a));");
    }

    /**
     * The declarations do not depend on the formatter of the calculations.
     */
    @Test
    public void calculationsNotFormatted() throws RpgleFormatterException {

        formatter.getConfig().setCalculationFormatter(CalculationFormatter.OFF);

        assertFormatted(new String[] { "Dcl-S x Char(%Size(a));", "x = %trim(b);" }, "dcl-s x char(%SIZE(a));", "x = %trim(b);");
    }

    private void assertFormatted(String expected, String source) throws RpgleFormatterException {
        assertFormatted(new String[] { expected }, source);
    }

    private void assertFormatted(String[] expected, String... source) throws RpgleFormatterException {

        String[] result = formatter.format(new TextLinesInput(source), 0).toLines();
        assertArrayEquals(expected, result);
        assertArrayEquals(expected, formatter.format(new TextLinesInput(result), 0).toLines());
        assertEquals(0, formatter.getErrorCount());
    }
}
