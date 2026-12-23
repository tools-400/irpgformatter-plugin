/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.test;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import de.tools400.lpex.irpgformatter.input.LineRange;

/**
 * Tests for {@link LineRange}: the IBM formatter changes the number of lines of
 * the range, when it wraps embedded SQL statements.
 */
public class LineRangeTest extends AbstractTestCase {

    private static final String[] SOURCE = { "dcl-proc p;", "  exec sql", "    select a", "      into :a", "      from t1;", "end-proc;",
        "dcl-s x char(1);" };

    @Test
    public void getEndLine_sameNumberOfLines_isUnchanged() {

        LineRange range = new LineRange(2, 5, SOURCE.length);

        assertEquals(2, range.getStartLine());
        assertEquals(5, range.getEndLine(SOURCE.length));
    }

    @Test
    public void getEndLine_linesInserted_isLastLineOfRange() {

        ArrayLineEditor editor = new ArrayLineEditor(SOURCE);
        LineRange range = new LineRange(1, 6, editor.size());

        editor.addLineAt(3);
        editor.addLineAt(4);

        assertEquals(8, range.getEndLine(editor.size()));
        assertEquals("end-proc;", editor.getElementText(range.getEndLine(editor.size())));
    }

    @Test
    public void getEndLine_linesDeleted_isLastLineOfRange() {

        ArrayLineEditor editor = new ArrayLineEditor(SOURCE);
        LineRange range = new LineRange(1, 6, editor.size());

        editor.deleteLineAt(5);
        editor.deleteLineAt(4);

        assertEquals(4, range.getEndLine(editor.size()));
        assertEquals("end-proc;", editor.getElementText(range.getEndLine(editor.size())));
    }

    @Test
    public void getEndLine_wholeSource_isNumberOfLines() {

        LineRange range = new LineRange(1, 7, 7);

        assertEquals(12, range.getEndLine(12));
        assertEquals(3, range.getEndLine(3));
    }

    @Test
    public void getEndLine_emptySource_isInFrontOfFirstLine() {
        assertEquals(0, new LineRange(1, 0, 0).getEndLine(0));
    }

    /**
     * In a source with errors the range may be a part of an SQL statement only.
     */
    @Test
    public void getEndLine_moreLinesDeletedThanInRange_isStartLine() {
        assertEquals(3, new LineRange(3, 4, 7).getEndLine(4));
    }
}
