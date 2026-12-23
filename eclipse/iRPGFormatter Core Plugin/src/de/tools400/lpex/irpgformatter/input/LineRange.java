/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.input;

/**
 * A range of lines of a source, whose number of lines may change: the IBM
 * formatter wraps embedded SQL statements, before the iRPG formatter reads the
 * range. It only changes lines of the range, so that the range is told by its
 * first line and by the number of lines behind it, not by its last line.
 */
public final class LineRange {

    private final int startLine;
    private final int minEndLine;
    private final int numLinesBehind;

    /**
     * Creates a range of lines.
     *
     * @param startLine - the first line (1-based)
     * @param endLine - the last line (1-based, inclusive)
     * @param numLines - the number of lines of the source
     */
    public LineRange(int startLine, int endLine, int numLines) {
        this.startLine = startLine;
        this.minEndLine = Math.min(startLine, endLine);
        this.numLinesBehind = numLines - endLine;
    }

    /**
     * Returns the first line of the range.
     */
    public int getStartLine() {
        return startLine;
    }

    /**
     * Returns the last line of the range. The range keeps its first line: in a
     * source with errors the IBM formatter may also wrap lines around it.
     *
     * @param numLines - the current number of lines of the source
     * @return the last line (1-based, inclusive)
     */
    public int getEndLine(int numLines) {
        return Math.max(minEndLine, numLines - numLinesBehind);
    }
}
