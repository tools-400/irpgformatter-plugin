/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials 
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.input;

import java.util.ArrayList;
import java.util.List;

import com.ibm.lpex.core.LpexView;

import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.utils.FileUtils;
import de.tools400.lpex.irpgformatter.utils.LpexViewUtils;

/**
 * {@link IRpgleInput} implementation that wraps an LPEX view. It reads the
 * lines of the document, not the show elements, see
 * {@link LpexViewUtils#getLineText(LpexView, int)}.
 */
public class RpgleLpexInput extends AbstractRpgleInput implements IRpgleInput {

    private final LpexView view;
    private final int startLine;
    private final int endLine;
    private final int selectedLine;
    private final boolean isRange;

    /**
     * Creates an input for the entire LPEX view.
     *
     * @param view the LPEX view
     */
    RpgleLpexInput(LpexView view) {
        this(view, 1, LpexViewUtils.getNumLines(view), 1, false);
    }

    /**
     * Creates an input for a specific line range.
     *
     * @param view the LPEX view
     * @param startLine the first line to read (1-based)
     * @param endLine the last line to read (1-based, inclusive)
     * @param selectedLine the first line, that the user selected (1-based)
     */
    RpgleLpexInput(LpexView view, int startLine, int endLine, int selectedLine) {
        this(view, startLine, endLine, selectedLine, true);
    }

    private RpgleLpexInput(LpexView view, int startLine, int endLine, int selectedLine, boolean isRange) {
        this.view = view;
        this.startLine = startLine;
        this.endLine = endLine;
        this.selectedLine = selectedLine;
        this.isRange = isRange;
    }

    @Override
    public String getFirstSourceLine() throws RpgleFormatterException {

        if (LpexViewUtils.getNumLines(view) == 0) {
            return "";
        }

        return LpexViewUtils.getLineText(view, 1);
    }

    @Override
    public String[] getSourceLines() throws RpgleFormatterException {
        return getSourceLines(startLine, endLine);
    }

    @Override
    public String getName() {

        String name = LpexViewUtils.getName(view);
        if (name == null) {
            name = "*N";
        }

        return name;
    }

    public String getSourceType() throws Exception {
        return FileUtils.getExtension(getName());
    }

    @Override
    public int getStartLineNumber() {
        return startLine;
    }

    /**
     * Returns the source lines in front of the range. The formatter needs them
     * to know the blocks, that enclose the range.
     *
     * @return the source lines in front of the range, none for the entire view
     */
    public String[] getPrecedingSourceLines() {
        return getSourceLines(1, startLine - 1);
    }

    /**
     * Returns the source lines behind the range. The formatter needs them to
     * know, where the blocks, that enclose the range, end.
     *
     * @return the source lines behind the range, none for the entire view
     */
    public String[] getFollowingSourceLines() {
        return getSourceLines(endLine + 1, LpexViewUtils.getNumLines(view));
    }

    private String[] getSourceLines(int firstLine, int lastLine) {

        List<String> lines = new ArrayList<>();
        for (int i = firstLine; i <= lastLine; i++) {
            lines.add(LpexViewUtils.getLineText(view, i));
        }
        return lines.toArray(new String[0]);
    }

    /**
     * Returns the start line of the range.
     */
    public int getStartLine() {
        return startLine;
    }

    /**
     * Returns the end line of the range.
     */
    public int getEndLine() {
        return endLine;
    }

    /**
     * Tells, whether the user selected the start line. Otherwise the selection
     * was expanded to a whole block or statement.
     */
    public boolean isStartLineSelected() {
        return selectedLine <= startLine;
    }

    @Override
    public IRpgleOutput getOutput() {
        return new RpgleLpexOutput(new LpexLineEditor(view));
    }

    @Override
    public String toString() {

        String path = LpexViewUtils.getName(view);
        if (path == null) {
            path = "*N";
        }

        String buffer = String.format("Lpex View: %s", path);
        if (isRange) {
            return buffer + String.format(" [lines: %s-%s]", startLine, endLine);
        }

        return buffer;
    }
}
