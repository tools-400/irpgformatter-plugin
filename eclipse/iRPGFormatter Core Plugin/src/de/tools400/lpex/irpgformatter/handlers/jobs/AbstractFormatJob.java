/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.handlers.jobs;

import java.util.List;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.SubMonitor;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.rse.services.clientserver.messages.SystemMessageException;
import org.eclipse.swt.widgets.Display;

import com.ibm.etools.iseries.subsystems.qsys.api.IBMiConnection;

import de.tools400.lpex.irpgformatter.Messages;
import de.tools400.lpex.irpgformatter.formatter.BatchAbortedException;
import de.tools400.lpex.irpgformatter.formatter.BlockStructureException;
import de.tools400.lpex.irpgformatter.formatter.FormattedResult;
import de.tools400.lpex.irpgformatter.formatter.RpgleFormatter;
import de.tools400.lpex.irpgformatter.input.IRpgleInput;
import de.tools400.lpex.irpgformatter.input.IRpgleOutput;
import de.tools400.lpex.irpgformatter.preferences.FormatterConfig;
import de.tools400.lpex.irpgformatter.preferences.Preferences;
import de.tools400.lpex.irpgformatter.problems.AbstractProblemSource;
import de.tools400.lpex.irpgformatter.problems.FormatterProblem;
import de.tools400.lpex.irpgformatter.problems.FormatterProblems;
import de.tools400.lpex.irpgformatter.problems.IProblemSource;
import de.tools400.lpex.irpgformatter.problems.ProblemFactory;
import de.tools400.lpex.irpgformatter.utils.ExceptionUtils;

/**
 * Base class of the jobs that format a batch of sources: source members, stream
 * files of the IFS, files of the workspace and files of the local file system.
 * A subclass names, checks and reads a single source. The loop, the progress,
 * the error handling and the result are the same for all sources. The problems
 * of each source replace its problems in the view
 * {@link de.tools400.lpex.irpgformatter.views.FormatterProblemsView}.
 *
 * @param <T> type of the sources
 */
public abstract class AbstractFormatJob<T> extends Job {

    private T[] sources;
    private IFormatPostRun postRun;

    private int formattedCount;
    private int notFormattedCount;
    private int statementErrorsCount;

    protected AbstractFormatJob(String name, T[] sources, IFormatPostRun postRun) {
        super(name);

        this.sources = sources;
        this.postRun = postRun;

        this.formattedCount = 0;
        this.notFormattedCount = 0;
        this.statementErrorsCount = 0;
    }

    /**
     * Returns the path of a source, as it is shown in the progress and in the
     * errors.
     */
    protected abstract String getPath(T source);

    /**
     * Returns the source for the view of the problems, which can open it.
     */
    protected abstract IProblemSource createProblemSource(T source);

    /**
     * Checks that the source can be formatted, e.g. that it is not locked.
     */
    protected abstract void checkAvailability(T source) throws Exception;

    /**
     * Reads the source.
     */
    protected abstract IRpgleInput createInput(T source, IProgressMonitor monitor) throws Exception;

    /**
     * Returns the length of the source lines. Stream files have no fixed
     * length, so that only the end column of the preferences limits the lines,
     * like in the editor.
     */
    protected int getSourceLength(T source) throws Exception {
        return Integer.MAX_VALUE;
    }

    /**
     * Returns the preferences, with which the source is formatted. Only a file
     * of the workspace can have the preferences of its project.
     */
    protected Preferences getPreferences(T source) {
        return Preferences.getInstance();
    }

    @Override
    protected IStatus run(IProgressMonitor monitor) {

        SubMonitor progress = SubMonitor.convert(monitor, Messages.Job_Formatting, sources.length);

        boolean canceled = false;
        try {

            for (T source : sources) {

                if (progress.isCanceled()) {
                    canceled = true;
                    break;
                }

                progress.setTaskName(getPath(source));

                // Each source gets a monitor of its own, because RDi ends the
                // monitor, with which it downloads a member. With the monitor
                // of the job, the progress would vanish after the first
                // member.
                executeFormatter(source, progress.newChild(1, SubMonitor.SUPPRESS_BEGINTASK | SubMonitor.SUPPRESS_SETTASKNAME));
            }

        } catch (BatchAbortedException e) {
            // user declined connection dialog — stop processing remaining
            // sources
            canceled = true;
        } catch (Exception e) {
            ExceptionUtils.handleBatchException(e);
        }

        monitor.done();

        if (postRun != null) {
            postRun.postRun(formattedCount, notFormattedCount, statementErrorsCount, canceled);
        }

        if (canceled) {
            return Status.CANCEL_STATUS;
        }

        return Status.OK_STATUS;
    }

    private void executeFormatter(T source, IProgressMonitor monitor) throws BatchAbortedException {

        IProblemSource problemSource = createProblemSource(source);

        try {

            monitor.subTask(Messages.SubTask_Checking_availability);
            checkAvailability(source);

            monitor.subTask(Messages.SubTask_Reading);
            IRpgleInput input = createInput(source, monitor);

            String validationError = RpgleFormatter.validateInput(input);

            // after validateInput, which downloads a member into its local copy
            if (problemSource instanceof AbstractProblemSource && problemSource.getMarkerFile() == null) {
                ((AbstractProblemSource)problemSource).setMarkerFile(input.getLocalResource());
            }

            // The sources of a batch may belong to projects with different
            // settings.
            Preferences preferences = getPreferences(source);
            String settingsError = preferences.validate();

            if (validationError != null) {
                reportNotFormatted(problemSource, ProblemFactory.fromValidation(problemSource, validationError));
            } else if (settingsError != null) {
                reportNotFormatted(problemSource, ProblemFactory.fromMessage(problemSource, settingsError));
            } else {
                executeFormatter(source, problemSource, input, preferences, monitor);
            }

        } catch (BatchAbortedException e) {
            throw e;
        } catch (BlockStructureException e) {
            reportNotFormatted(problemSource, ProblemFactory.fromBlockStructureException(problemSource, e));
        } catch (Exception e) {
            reportNotFormatted(problemSource, ProblemFactory.fromMessage(problemSource, ExceptionUtils.getLocalizedMessage(e)));
        }
    }

    private void executeFormatter(T source, IProblemSource problemSource, IRpgleInput input, Preferences preferences, IProgressMonitor monitor)
        throws Exception {

        RpgleFormatter formatter = new RpgleFormatter(FormatterConfig.fromPreferences(preferences));
        formatter.setSourceLength(getSourceLength(source));
        int defaultIndent = preferences.getStartColumn() - 1;

        monitor.subTask(Messages.SubTask_Formatting);
        FormattedResult result = formatter.format(input, defaultIndent);
        formatter.logUnexpectedErrors(getPath(source));

        // A source, whose lines stay the same, is not written, so that its
        // change date and the dates of its lines stay the same, too.
        if (result.isChanged()) {
            monitor.subTask(Messages.SubTask_Writing);
            IRpgleOutput output = input.getOutput();
            output.writeSourceLines(result);
        }

        formattedCount++;

        List<FormatterProblem> problems = ProblemFactory.fromFormatter(problemSource, formatter, result);
        if (formatter.getErrorCount() > 0 || formatter.getWarningCount() > 0) {
            statementErrorsCount++;
        }
        FormatterProblems.getInstance().replace(problemSource, problems);
    }

    private void reportNotFormatted(IProblemSource problemSource, List<FormatterProblem> problems) {
        notFormattedCount++;
        FormatterProblems.getInstance().replace(problemSource, problems);
    }

    /**
     * Connects the system, if the user agrees.
     *
     * @throws BatchAbortedException - the user does not want to connect
     * @throws SystemMessageException - the connection failed
     */
    protected static void ensureConnected(IBMiConnection connection) throws BatchAbortedException, SystemMessageException {

        if (connection.isConnected()) {
            return;
        }

        final boolean[] userWantsConnect = { false };

        Display.getDefault().syncExec(new Runnable() {
            @Override
            public void run() {
                userWantsConnect[0] = MessageDialog.openQuestion(Display.getDefault().getActiveShell(), Messages.Title_Connection_offline,
                    Messages.bind(Messages.Question_Connection_A_is_offline_connect, connection.getConnectionName()));
            }
        });

        if (!userWantsConnect[0]) {
            throw new BatchAbortedException();
        }

        // throws SystemMessageException on failure
        connection.connect();
    }
}
