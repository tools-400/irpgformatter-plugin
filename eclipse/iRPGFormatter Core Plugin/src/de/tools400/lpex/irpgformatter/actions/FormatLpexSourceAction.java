/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials 
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.actions;

import java.util.List;

import org.eclipse.jface.dialogs.MessageDialog;

import com.ibm.lpex.core.LpexAction;
import com.ibm.lpex.core.LpexView;

import de.tools400.lpex.irpgformatter.IRpgleFormatterPlugin;
import de.tools400.lpex.irpgformatter.Messages;
import de.tools400.lpex.irpgformatter.formatter.BlockStructureException;
import de.tools400.lpex.irpgformatter.formatter.FormattedResult;
import de.tools400.lpex.irpgformatter.formatter.RpgleFormatter;
import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.input.IRpgleOutput;
import de.tools400.lpex.irpgformatter.input.RpgleInputFactory;
import de.tools400.lpex.irpgformatter.input.RpgleLpexInput;
import de.tools400.lpex.irpgformatter.preferences.CalculationFormatter;
import de.tools400.lpex.irpgformatter.preferences.FormatterConfig;
import de.tools400.lpex.irpgformatter.preferences.Preferences;
import de.tools400.lpex.irpgformatter.preferences.SourcePreferences;
import de.tools400.lpex.irpgformatter.problems.EditorSources;
import de.tools400.lpex.irpgformatter.problems.FormatterProblem;
import de.tools400.lpex.irpgformatter.problems.FormatterProblem.Severity;
import de.tools400.lpex.irpgformatter.problems.FormatterProblems;
import de.tools400.lpex.irpgformatter.problems.IProblemSource;
import de.tools400.lpex.irpgformatter.problems.ProblemFactory;
import de.tools400.lpex.irpgformatter.utils.ExceptionUtils;
import de.tools400.lpex.irpgformatter.utils.IBMRpgleFormatterUtils;
import de.tools400.lpex.irpgformatter.utils.LpexViewUtils;
import de.tools400.lpex.irpgformatter.utils.UIUtils;
import de.tools400.lpex.irpgformatter.views.FormatterProblemsView;

public class FormatLpexSourceAction implements LpexAction {

    public static final String ID = "iRPGFormatter.Format";

    private int line;
    private int position;

    public FormatLpexSourceAction() {
    }

    @Override
    public boolean available(LpexView view) {
        return !LpexViewUtils.isReadOnly(view);
    }

    @Override
    public void doAction(LpexView view) {

        try {

            boolean haveSelection = LpexViewUtils.hasBlockSelection(view);

            // Use selection-aware input factory - formats only selected lines
            // if there is a selection, otherwise formats the entire source
            RpgleLpexInput input;
            if (haveSelection) {
                input = (RpgleLpexInput)RpgleInputFactory.createFromSelection(view);
            } else {
                input = (RpgleLpexInput)RpgleInputFactory.createFromAll(view);
            }

            Preferences preferences = SourcePreferences.get(view);

            String validationError = RpgleFormatter.validateInput(input);
            if (validationError == null) {
                validationError = preferences.validate();
            }

            if (validationError != null) {
                MessageDialog.openError(UIUtils.getShell(), Messages.E_R_R_O_R, validationError);
                return;
            } else {
                executeFormatter(view, input, preferences, haveSelection);
            }

        } catch (BlockStructureException e) {
            // An error of the source, not of the formatter: not logged.
            IProblemSource source = EditorSources.get(view);
            FormatterProblems.getInstance().replace(source, ProblemFactory.fromBlockStructureException(source, e));
            LpexViewUtils.displayMessage(view,
                Messages.bind(Messages.Error_Source_not_formatted_N_errors_first_on_line_A, e.getErrorCount(), e.getFirstLineNumber()));
            FormatterProblemsView.show(source);
        } catch (RpgleFormatterException e) {
            UIUtils.displaySimpleErrorDialog(Messages.bind(Messages.Error_Format_failed_A, ExceptionUtils.getLocalizedMessage(e)));
            IRpgleFormatterPlugin.logError("Format failed.", e);
        } catch (Throwable e) {
            UIUtils.displaySimpleErrorDialog(Messages.bind(Messages.Error_Unexpected_error_A, ExceptionUtils.getLocalizedMessage(e)));
            IRpgleFormatterPlugin.logError("Unexpected error while formatting.", e);
        }
    }

    private void executeFormatter(LpexView view, RpgleLpexInput input, Preferences preferences, boolean haveSelection)
        throws RpgleFormatterException {

        CalculationFormatter calculationFormatter = preferences.getCalculationFormatter();
        boolean executeIbmFormatter = calculationFormatter == CalculationFormatter.IBM_FORMATTER;
        boolean executeIrpgFormatter = preferences.isFormatDeclarations() || calculationFormatter == CalculationFormatter.IRPG_FORMATTER;

        RpgleFormatter formatter = new RpgleFormatter(FormatterConfig.fromPreferences(preferences));
        formatter.setSourceLength(LpexViewUtils.getMaxLineLength(view, preferences));

        int startLine = input.getStartLine();
        int endLine = -1;
        saveCursorPosition(view);

        if (executeIbmFormatter) {
            if (executeIrpgFormatter) {
                // Fails, before the IBM formatter changes the source and the
                // selection, if the source has an error
                format(formatter, preferences, view, input);
            }
            executeIbmFormatter(view, input, haveSelection);
        }

        if (executeIrpgFormatter) {
            FormattedResult result = format(formatter, preferences, view, input);

            // Write formatted source back to view. Statements that failed to
            // format are written as their original source lines, so the
            // overall write still happens — even when getErrorCount() > 0.
            IRpgleOutput output = input.getOutput();
            output.writeSourceLines(result);

            // Re-select the (possibly resized) block regardless of errors,
            // since the lines have been written back to the view.
            if (haveSelection && result.getLineCount() > 0) {
                endLine = startLine + result.getLineCount() - 1;
                // The first line of the block stays unselected, if the user did
                // not select it: the next format must not indent the block.
                int firstLine = input.isStartLineSelected() ? startLine : result.getLineNumberBehindStart();
                LpexViewUtils.selectBlockRange(view, firstLine, endLine);
            }

            // The view lists the problems with the lines of the formatted
            // source; a source without problems is removed from it.
            IProblemSource source = EditorSources.get(view);
            List<FormatterProblem> problems = ProblemFactory.fromFormatter(source, formatter, result);
            FormatterProblems.getInstance().replace(source, problems);

            if (formatter.getErrorCount() > 0) {
                formatter.logUnexpectedErrors(input.getName());
                LpexViewUtils.displayMessage(view, Messages.bind(Messages.Error_Source_formatted_N_errors_first_on_line_A, formatter.getErrorCount(),
                    getFirstLineNumber(problems, Severity.ERROR)));
                FormatterProblemsView.show(source);
            } else if (formatter.getWarningCount() > 0) {
                LpexViewUtils.displayMessage(view, Messages.bind(Messages.Warning_Source_formatted_N_warnings_first_on_line_A,
                    formatter.getWarningCount(), getFirstLineNumber(problems, Severity.WARNING)));
                FormatterProblemsView.show(source);
            } else if (formatter.getInformationCount() > 0) {
                // The view is not shown: the source is not wrong and will have
                // the same information each time.
                LpexViewUtils.displayMessage(view, Messages.bind(Messages.Message_Source_formatted_N_informations_first_on_line_A,
                    formatter.getInformationCount(), getFirstLineNumber(problems, Severity.INFORMATION)));
            } else if (haveSelection && result.getLineCount() > 0) {
                LpexViewUtils.displayMessage(view, Messages.bind(Messages.Message_Source_Lines_A_B_formatted_successfully, startLine, endLine));
            } else {
                LpexViewUtils.displayMessage(view, Messages.Message_Source_formatted_successfully);
            }
        } else if (executeIbmFormatter) {
            LpexViewUtils.displayMessage(view, Messages.Message_Source_formatted_successfully);
        } else {
            LpexViewUtils.displayMessage(view, Messages.Message_No_formatting_applied);
        }

        restoreCursorPosition(view);
    }

    /**
     * Executes the IBM formatter. It formats the selected lines, so that the
     * whole block has to be selected. Afterwards its first line is unselected,
     * if the user did not select it: the next format must not indent the block.
     */
    private static void executeIbmFormatter(LpexView view, RpgleLpexInput input, boolean haveSelection) {

        if (!haveSelection) {
            IBMRpgleFormatterUtils.executeIBMFormatter(view);
            return;
        }

        int startLine = input.getStartLine();
        LpexViewUtils.selectBlockRange(view, startLine, input.getEndLine());

        IBMRpgleFormatterUtils.executeIBMFormatter(view);

        int endLine = input.getEndLine();
        int firstLine = input.isStartLineSelected() ? startLine : Math.min(startLine + 1, endLine);
        LpexViewUtils.selectBlockRange(view, firstLine, endLine);
    }

    private static int getFirstLineNumber(List<FormatterProblem> problems, Severity severity) {

        for (FormatterProblem problem : problems) {
            if (problem.getSeverity() == severity) {
                return problem.getLineNumber();
            }
        }

        return 0;
    }

    /**
     * Formats the input. The lines around a selection tell the formatter the
     * blocks, that enclose the selection, so that the selection is indented
     * like the whole source. A block, whose first line is not selected, keeps
     * its indent, see {@link RpgleFormatter#formatSelection}.
     *
     * @param preferences - the preferences of the source, whose start column is
     *        the indent of the first level
     */
    private FormattedResult format(RpgleFormatter formatter, Preferences preferences, LpexView view, RpgleLpexInput input)
        throws RpgleFormatterException {

        int defaultIndent = preferences.getStartColumn() - 1;

        return formatter.formatSelection(input, defaultIndent, input.getPrecedingSourceLines(), input.getFollowingSourceLines(),
            LpexViewUtils.getIndentOfFirstStatement(view, input.getStartLine()), !input.isStartLineSelected());
    }

    private void saveCursorPosition(LpexView view) {
        line = LpexViewUtils.queryLine(view);
        position = LpexViewUtils.queryPosition(view);
    }

    private void restoreCursorPosition(LpexView view) {

        if (line <= LpexViewUtils.getNumLines(view)) {
            LpexViewUtils.setLine(view, line);
            LpexViewUtils.setPosition(view, position);
        } else {
            LpexViewUtils.setLine(view, LpexViewUtils.getNumLines(view));
            LpexViewUtils.setPosition(view, 1);
        }
    }
}
