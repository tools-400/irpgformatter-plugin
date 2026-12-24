/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials 
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.input;

import java.io.File;
import java.nio.charset.Charset;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.runtime.IProgressMonitor;

import com.ibm.as400.access.AS400;
import com.ibm.etools.iseries.rse.ui.resources.QSYSEditableRemoteSourceFileMember;
import com.ibm.etools.iseries.services.qsys.api.IQSYSMember;
import com.ibm.etools.iseries.subsystems.qsys.api.IBMiConnection;
import com.ibm.lpex.core.LpexView;

import de.tools400.lpex.irpgformatter.Messages;
import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.parser.BlockFinder;
import de.tools400.lpex.irpgformatter.utils.ExceptionUtils;
import de.tools400.lpex.irpgformatter.utils.LpexViewUtils;

/**
 * Factory for creating {@link IRpgleInput} instances from various input types.
 */
public class RpgleInputFactory {

    /**
     * Creates an {@link IRpgleInput} from an LPEXView for all lines of the
     * view.
     *
     * @param view the LPEX view
     * @return an appropriate IRpgleInput implementation
     * @throws RpgleFormatterException if the input type is not supported
     */
    public static IRpgleInput createFromAll(LpexView view) throws RpgleFormatterException {
        return new RpgleLpexInput(view);
    }

    /**
     * Creates an {@link IRpgleInput} from an LPEX view for the selected range.
     * If no selection exists, returns an input for the entire view.
     * <p>
     * If the selection starts or ends inside a block (DCL-DS, DCL-PROC, DCL-PR,
     * DCL-PI, DCL-ENUM), the selection is automatically expanded to include the
     * complete block(s).
     * </p>
     *
     * @param view the LPEX view
     * @return an appropriate IRpgleInput implementation
     * @throws RpgleFormatterException
     */
    public static IRpgleInput createFromSelection(LpexView view) throws RpgleFormatterException {
        if (LpexViewUtils.hasBlockSelection(view)) {
            int[] range = LpexViewUtils.getBlockSelectionRange(view);
            // Expand selection to include complete blocks if selection is
            // inside a block
            int[] expandedRange = BlockFinder.expandSelectionToCompleteBlocks(view, range[0], range[1]);
            return new RpgleLpexInput(view, expandedRange[0], expandedRange[1], range[0]);
        }
        return new RpgleLpexInput(view);
    }

    /**
     * Creates an {@link IRpgleInput} from a local workspace stream file.
     *
     * @param file the Eclipse workspace file
     * @return an IRpgleInput for the stream file
     */
    public static IRpgleInput createFromStreamFile(IFile file) {
        return new RpgleStreamFileInput(file);
    }

    /**
     * Creates an {@link IRpgleInput} from a local filesystem file (outside any
     * Eclipse workspace project), e.g. a file selected via an RSE Local Files
     * filter. The default character set of the JVM is the fallback, see
     * {@link #createFromJavaIoFile(File, Charset)}.
     *
     * @param file the local filesystem file
     * @return an IRpgleInput for the local file
     */
    public static IRpgleInput createFromJavaIoFile(File file) {
        return createFromJavaIoFile(file, Charset.defaultCharset());
    }

    /**
     * Creates an {@link IRpgleInput} from a local filesystem file (outside any
     * Eclipse workspace project), e.g. a file selected via an RSE Local Files
     * filter. The file is read and written as UTF-8, if it is UTF-8, otherwise
     * with the fallback, if it can read the file, otherwise as ISO-8859-1, so
     * that no byte is lost.
     *
     * @param file the local filesystem file
     * @param fallbackCharset the character set of a file, that is not UTF-8,
     *        e.g. the encoding of the workspace
     * @return an IRpgleInput for the local file
     */
    public static IRpgleInput createFromJavaIoFile(File file, Charset fallbackCharset) {
        return new RpgleJavaIoFileInput(file, fallbackCharset);
    }

    /**
     * Creates an {@link IRpgleInput} from a remote IFS stream file.
     *
     * @param system the AS400 connection
     * @param path the absolute IFS path
     * @return an IRpgleInput for the remote stream file
     */
    public static IRpgleInput createFromRemoteStreamFile(AS400 system, String path) {
        return new RpgleRemoteStreamFileInput(system, path);
    }

    /**
     * Creates an {@link IRpgleInput} from a remote IBM i source member using
     * {@link QSYSEditableRemoteSourceFileMember} for bulk download/upload.
     *
     * @param connection - the IBM i connection
     * @param library - the remote library
     * @param file - the remote source file
     * @param member - the remote source member
     * @param monitor - the progress monitor
     * @return an IRpgleInput for the remote member
     * @throws RpgleFormatterException if the member cannot be resolved
     */
    public static IRpgleInput createFromEditableRemoteMember(IBMiConnection connection, String library, String file, String member,
        IProgressMonitor monitor) throws RpgleFormatterException {
        try {
            IQSYSMember qsysMember = connection.getMember(library, file, member, null);
            QSYSEditableRemoteSourceFileMember editableMember = new QSYSEditableRemoteSourceFileMember(qsysMember);
            return new RpgleEditableMemberInput(editableMember, monitor);
        } catch (Exception e) {
            throw new RpgleFormatterException(Messages.bind(Messages.Error_Failed_reading_file_A_B, library + "/" + file + "(" + member + ")",
                ExceptionUtils.getLocalizedMessage(e)), e);
        }
    }
}
