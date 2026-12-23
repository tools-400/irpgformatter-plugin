/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.utils;

/**
 * Calculates the length of the source lines in the LPEX editor.
 */
public final class TextLimitUtils {

    private TextLimitUtils() {
        // Utility class
    }

    /**
     * Returns the length of the text of a source line. RDi sets the text limit
     * of a source member to the record length of its file, e.g. 112. The
     * sequence number and the date of a line belong to the record, but not to
     * its text: LPEX truncates a longer text, when the member is saved.
     *
     * @param textLimit - the LPEX parameter <code>save.textLimit</code>
     * @param sequenceNumbers - the LPEX parameter
     *        <code>current.sequenceNumbers</code>: the column and the width of
     *        the sequence number and the column and the width of the date, e.g.
     *        <code>1 6 7 6</code>. The widths are 0 without sequence numbers.
     * @return the length of the text
     */
    public static int getTextLength(int textLimit, String sequenceNumbers) {

        if (sequenceNumbers == null) {
            return textLimit;
        }

        String[] columnsAndWidths = sequenceNumbers.trim().split("\\s+");
        if (columnsAndWidths.length != 4) {
            return textLimit;
        }

        return textLimit - Integer.parseInt(columnsAndWidths[1]) - Integer.parseInt(columnsAndWidths[3]);
    }
}
