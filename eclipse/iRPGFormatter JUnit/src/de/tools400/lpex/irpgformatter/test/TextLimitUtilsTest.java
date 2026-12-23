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

import de.tools400.lpex.irpgformatter.utils.TextLimitUtils;

/**
 * Checks the length of the source lines in the LPEX editor. It must be the one,
 * that the format job of a source member gets from the field SRCDTA.
 */
public class TextLimitUtilsTest {

    /**
     * The file was created with RCDLEN(112): the text has 100 characters.
     */
    @Test
    public void getTextLength_ofSourceMember_isWithoutSequenceNumberAndDate() {
        assertEquals(100, TextLimitUtils.getTextLength(112, "1 6 7 6"));
        assertEquals(80, TextLimitUtils.getTextLength(92, "1 6 7 6"));
    }

    @Test
    public void getTextLength_withoutSequenceNumbers_isTextLimit() {
        assertEquals(112, TextLimitUtils.getTextLength(112, "1 0 1 0"));
        assertEquals(112, TextLimitUtils.getTextLength(112, ""));
        assertEquals(112, TextLimitUtils.getTextLength(112, null));
    }
}
