/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.preferences;

import java.io.File;
import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.ProjectScope;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.rse.subsystems.files.core.SystemIFileProperties;
import org.eclipse.ui.IEditorPart;
import org.eclipse.ui.preferences.ScopedPreferenceStore;

import com.ibm.lpex.core.LpexView;

import de.tools400.lpex.irpgformatter.IRpgleFormatterPlugin;
import de.tools400.lpex.irpgformatter.problems.EditorSources;

/**
 * Finds the preferences, that apply to a source: the preferences of its
 * project, if the project has settings of its own, otherwise the preferences of
 * the workspace.
 * <p>
 * A file can belong to several projects, if the folder of a project contains
 * another project, e.g. the root of a Git repository. Then the innermost
 * project, that has settings of its own, applies.
 * </p>
 * <p>
 * Only a file of a project of the workspace has a project. A member or a stream
 * file of the IFS, that Remote Systems downloaded into a local copy, a file of
 * the local file system and a source, whose editor cannot be found, are
 * formatted with the preferences of the workspace.
 * </p>
 */
public final class SourcePreferences {

    private static final String SETTINGS_FOLDER = ".settings";

    /**
     * The preferences of the projects, see
     * {@link #getProjectPreferences(IProject)}.
     */
    private static final Map<IProject, Preferences> preferencesByProject = new ConcurrentHashMap<>();

    private SourcePreferences() {
        // Utility class
    }

    /**
     * Returns the preferences of the source, that the given editor view shows.
     *
     * @param view - the view of the LPEX editor
     * @return the preferences of the project of the source or of the workspace
     */
    public static Preferences get(LpexView view) {

        IEditorPart editor = EditorSources.findEditor(view);
        if (editor == null) {
            return Preferences.getInstance();
        }

        return get(editor.getEditorInput().getAdapter(IFile.class));
    }

    /**
     * Returns the preferences of the given file.
     *
     * @param file - the file or <code>null</code>
     * @return the preferences of the project of the file or of the workspace
     */
    public static Preferences get(IFile file) {

        if (file == null || isLocalCopyOfRemoteFile(file)) {
            return Preferences.getInstance();
        }

        for (IFile projectFile : getFilesOfProjects(file)) {
            Preferences projectPreferences = getProjectPreferences(projectFile.getProject());
            if (projectPreferences.isProjectSpecificSettings()) {
                return projectPreferences;
            }
        }

        return Preferences.getInstance();
    }

    /**
     * Returns the file of the workspace, that is the given local file. If it
     * belongs to several open projects, the file of the innermost project is
     * returned. The file need not exist in the workspace yet, e.g. a new file,
     * that was created outside of the workspace.
     *
     * @param file - a file of the local file system
     * @return the file of the workspace or <code>null</code>, if the file is
     *         not in an open project
     */
    public static IFile findWorkspaceFile(File file) {

        List<IFile> files = findFiles(file.toURI());
        if (files.isEmpty()) {
            return null;
        }

        return files.get(0);
    }

    /**
     * Reads the settings of the projects of the given file again, if they were
     * changed outside of RDi, e.g. by a Git client. Otherwise Eclipse would use
     * the former settings, until the project is refreshed.
     *
     * @param file - a file of the workspace
     * @throws CoreException - the settings could not be refreshed
     */
    public static void refresh(IFile file) throws CoreException {

        for (IFile projectFile : getFilesOfProjects(file)) {
            projectFile.getProject().getFolder(SETTINGS_FOLDER).refreshLocal(IResource.DEPTH_ONE, new NullProgressMonitor());
        }
    }

    /**
     * Returns the file in every open project, that contains it or links to it,
     * starting with the innermost project.
     */
    private static List<IFile> getFilesOfProjects(IFile file) {

        List<IFile> files = new ArrayList<>();
        if (file.getLocationURI() != null) {
            files.addAll(findFiles(file.getLocationURI()));
        }

        if (files.isEmpty() && file.getProject().isOpen()) {
            files.add(file);
        }

        return files;
    }

    private static List<IFile> findFiles(URI location) {

        List<IFile> files = new ArrayList<>();
        for (IFile file : ResourcesPlugin.getWorkspace().getRoot().findFilesForLocationURI(location)) {
            if (file.getProject().isOpen()) {
                files.add(file);
            }
        }

        // The path in the innermost project is the shortest one. A project,
        // that only links to the file, comes last: the file does not belong to
        // it, but its path may be shorter.
        files.sort(Comparator.comparing((IFile file) -> file.isLinked(IResource.CHECK_ANCESTORS))
            .thenComparingInt(file -> file.getProjectRelativePath().segmentCount()));

        return files;
    }

    /**
     * Returns the preferences of a project, whether the project has settings of
     * its own or not. They are stored in the file
     * <code>.settings/de.tools400.lpex.irpgformatter.core.plugin.prefs</code>
     * of the project.
     * <p>
     * The preferences are created once per project: the constructor of
     * {@link ScopedPreferenceStore} adds a listener to the node of the project,
     * that is never removed. The store reads the node at every access, so that
     * it sees every change.
     * </p>
     *
     * @param project - an open project
     * @return the preferences of the project
     */
    public static Preferences getProjectPreferences(IProject project) {
        return preferencesByProject.computeIfAbsent(project,
            key -> Preferences.forProject(new ScopedPreferenceStore(new ProjectScope(key), IRpgleFormatterPlugin.PLUGIN_ID)));
    }

    /**
     * Returns <code>true</code>, if the file is the local copy of a remote
     * file, the same test as {@link EditorSources} uses.
     *
     * @param file - a file of the workspace
     * @return <code>true</code> for a local copy of a remote file
     */
    public static boolean isLocalCopyOfRemoteFile(IFile file) {

        SystemIFileProperties properties = new SystemIFileProperties(file);

        return properties.getRemoteFileObject() != null || properties.getRemoteFilePath() != null;
    }
}
