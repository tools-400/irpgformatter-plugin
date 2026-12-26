/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.handlers.resolvers;

import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;

import org.eclipse.core.resources.IContainer;
import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IAdaptable;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.rse.core.SystemResourceManager;

import de.tools400.lpex.irpgformatter.formatter.RpgleFormatter;
import de.tools400.lpex.irpgformatter.handlers.FormatLocalStreamFileHandler;

/**
 * Flattens an RSE Local Files selection (single files, directories, or filter
 * references) into an array of {@link IFile} pointing at the underlying disk
 * paths. Used by {@link FormatLocalStreamFileHandler} for files that are part
 * of a Eclipse workspace project.
 */
public class LocalStreamFileResolver extends AbstractResolver {

    private List<IFile> files;

    public LocalStreamFileResolver(IProgressMonitor monitor) {
        super(monitor);
        this.files = new LinkedList<>();
    }

    public IFile[] resolveLocalStreamFiles(IStructuredSelection selection) {

        Iterator<?> iterator = selection.iterator();
        while (iterator.hasNext() && !isCanceled()) {
            Object element = iterator.next();
            resolveElement(element);
        }

        return files.toArray(new IFile[files.size()]);
    }

    private void resolveElement(Object element) {

        if (element instanceof IFile) {
            // IFile (Project Explorer)
            addFileIfSupported((IFile)element);
        } else if (element instanceof IContainer) {
            // IFolder or IProject (Project Explorer)
            addFilesFromContainer((IContainer)element);
        } else if (element instanceof IAdaptable) {
            IResource resource = ((IAdaptable)element).getAdapter(IResource.class);
            if (resource instanceof IFile) {
                // IAdaptable -> IFile
                addFileIfSupported((IFile)resource);
            } else if (resource instanceof IContainer) {
                // IAdaptable -> IFolder or IProject
                addFilesFromContainer((IContainer)resource);
            }
        }
    }

    private void addFilesFromContainer(IContainer container) {

        if (container.equals(SystemResourceManager.getRemoteSystemsTempFilesProject())) {
            // The local copies of Remote Systems are not formatted, if their
            // project is selected together with other projects.
            return;
        }

        try {
            IResource[] members = container.members();
            for (IResource member : members) {
                if (isCanceled()) {
                    return;
                }
                if (member instanceof IFile) {
                    addFileIfSupported((IFile)member);
                } else if (member instanceof IContainer) {
                    addFilesFromContainer((IContainer)member);
                }
            }
        } catch (CoreException e) {
            // Ignore inaccessible resources
            setError(e);
        }
    }

    private void addFileIfSupported(IFile file) {

        String extension = file.getFileExtension();
        if (extension != null && RpgleFormatter.isSupportedSourceType(extension.toUpperCase(Locale.ROOT))
            && isNewSource(file.getFullPath().toString())) {
            files.add(file);
        }
    }
}
