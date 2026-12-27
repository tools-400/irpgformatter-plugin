/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.preferencepages.keywordeditor;

import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.viewers.ColumnLabelProvider;
import org.eclipse.jface.viewers.ColumnViewerToolTipSupport;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.viewers.TableViewer;
import org.eclipse.jface.viewers.TableViewerColumn;
import org.eclipse.jface.viewers.Viewer;
import org.eclipse.jface.viewers.ViewerComparator;
import org.eclipse.jface.window.Window;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.TabFolder;
import org.eclipse.swt.widgets.TabItem;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;

import de.tools400.lpex.irpgformatter.Messages;
import de.tools400.lpex.irpgformatter.utils.KeywordUtils;

/**
 * Editor of a word list on its own tab of the preference page: a table of the
 * entries with their origin, the buttons to add, change and remove entries and
 * to restore the default spelling or the default list, and the level of the
 * default list. Used for the data types, declaration types, keywords, special
 * words, operation codes and built-in functions.
 * <p>
 * A word of the default list, an original, cannot be removed and its key cannot
 * be changed, only its spelling. The tab shows a <code>*</code>, if the list
 * differs from the default list.
 * </p>
 */
public class KeywordEditor {

    private Composite control;
    private TabItem tabItem;
    private TableViewer tableViewer;
    private List<KeywordEntry> entries;
    private Button addButton;
    private Button changeButton;
    private Button removeButton;
    private Button defaultSpellingButton;
    private Label levelLabel;

    private final String title;
    private final String addDialogTitle;
    private final String changeDialogTitle;
    private final String duplicateDialogTitle;
    private final String duplicateErrorMessage;
    private final KeywordKind kind;
    private final Map<String, String> defaults;

    /** The level and the date of the default lists, as the editor shows them */
    private final String level = KeywordUtils.getDefaultListLevel();
    private final String date = KeywordUtils.getDefaultListDate().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM));

    /**
     * Called, when the user adds, changes or removes an entry, or
     * <code>null</code>.
     */
    private Runnable changeListener;

    private KeywordEditor(String title, String addDialogTitle, String changeDialogTitle, String duplicateDialogTitle, String duplicateErrorMessage,
        KeywordKind kind, Map<String, String> defaults) {
        this.title = title;
        this.addDialogTitle = addDialogTitle;
        this.changeDialogTitle = changeDialogTitle;
        this.duplicateDialogTitle = duplicateDialogTitle;
        this.duplicateErrorMessage = duplicateErrorMessage;
        this.kind = kind;
        this.defaults = defaults;
    }

    /**
     * Creates the tab of the data types.
     *
     * @param tabFolder - the tab folder of the preference page
     * @param defaults - the default list
     */
    public static KeywordEditor forDataTypes(TabFolder tabFolder, Map<String, String> defaults) {
        KeywordEditor editor = new KeywordEditor(Messages.Label_Data_Types, Messages.Title_Add_Data_Type, Messages.Title_Change_Data_Type,
            Messages.Title_Duplicate_Data_Type, Messages.Error_A_data_type_with_key_A_already_exists, KeywordKind.KEYWORD, defaults);
        editor.createControl(tabFolder);
        return editor;
    }

    /**
     * Creates the tab of the declaration types.
     *
     * @param tabFolder - the tab folder of the preference page
     * @param defaults - the default list
     */
    public static KeywordEditor forDeclarationTypes(TabFolder tabFolder, Map<String, String> defaults) {
        KeywordEditor editor = new KeywordEditor(Messages.Label_Declaration_Types, Messages.Title_Add_Declaration_Type,
            Messages.Title_Change_Declaration_Type, Messages.Title_Duplicate_Declaration_Type,
            Messages.Error_A_declaration_type_with_key_A_already_exists, KeywordKind.KEYWORD, defaults);
        editor.createControl(tabFolder);
        return editor;
    }

    /**
     * Creates the tab of the keywords.
     *
     * @param tabFolder - the tab folder of the preference page
     * @param defaults - the default list
     */
    public static KeywordEditor forKeywords(TabFolder tabFolder, Map<String, String> defaults) {
        KeywordEditor editor = new KeywordEditor(Messages.Label_Keywords, Messages.Title_Add_Keyword, Messages.Title_Change_Keyword,
            Messages.Title_Duplicate_Keyword, Messages.Error_A_keyword_with_key_A_already_exists, KeywordKind.KEYWORD, defaults);
        editor.createControl(tabFolder);
        return editor;
    }

    /**
     * Creates the tab of the special words (keyword parameters starting with
     * *).
     *
     * @param tabFolder - the tab folder of the preference page
     * @param defaults - the default list
     */
    public static KeywordEditor forSpecialWords(TabFolder tabFolder, Map<String, String> defaults) {
        KeywordEditor editor = new KeywordEditor(Messages.Label_Special_Words, Messages.Title_Add_Special_Word, Messages.Title_Change_Special_Word,
            Messages.Title_Duplicate_Special_Word, Messages.Error_A_special_word_with_key_A_already_exists, KeywordKind.SPECIAL_WORD, defaults);
        editor.createControl(tabFolder);
        return editor;
    }

    /**
     * Creates the tab of the operation codes of the calculations.
     *
     * @param tabFolder - the tab folder of the preference page
     * @param defaults - the default list
     */
    public static KeywordEditor forOperationCodes(TabFolder tabFolder, Map<String, String> defaults) {
        KeywordEditor editor = new KeywordEditor(Messages.Label_Operation_Codes, Messages.Title_Add_Operation_Code,
            Messages.Title_Change_Operation_Code, Messages.Title_Duplicate_Operation_Code, Messages.Error_An_operation_code_with_key_A_already_exists,
            KeywordKind.OPERATION_CODE, defaults);
        editor.createControl(tabFolder);
        return editor;
    }

    /**
     * Creates the tab of the built-in functions (starting with %).
     *
     * @param tabFolder - the tab folder of the preference page
     * @param defaults - the default list
     */
    public static KeywordEditor forBuiltInFunctions(TabFolder tabFolder, Map<String, String> defaults) {
        KeywordEditor editor = new KeywordEditor(Messages.Label_Built_in_Functions, Messages.Title_Add_Built_in_Function,
            Messages.Title_Change_Built_in_Function, Messages.Title_Duplicate_Built_in_Function,
            Messages.Error_A_built_in_function_with_key_A_already_exists, KeywordKind.BUILT_IN_FUNCTION, defaults);
        editor.createControl(tabFolder);
        return editor;
    }

    /**
     * Sets the listener, that is called, when the user adds, changes or removes
     * an entry, e.g. to format the preview again. {@link #load(List)} does not
     * call it.
     *
     * @param changeListener the listener or <code>null</code>
     */
    public void setChangeListener(Runnable changeListener) {
        this.changeListener = changeListener;
    }

    private void notifyChangeListener() {

        refreshState();

        if (changeListener != null) {
            changeListener.run();
        }
    }

    private void createControl(TabFolder tabFolder) {

        control = new Composite(tabFolder, SWT.NONE);
        control.setLayout(new GridLayout(2, false));

        tabItem = new TabItem(tabFolder, SWT.NONE);
        tabItem.setText(title);
        tabItem.setControl(control);

        // Create table viewer
        tableViewer = createKeywordTableViewer(control);
        GridData tableData = new GridData(GridData.FILL_BOTH);
        tableData.heightHint = 200;
        tableViewer.getTable().setLayoutData(tableData);

        createButtonPanel(control);

        levelLabel = new Label(control, SWT.NONE);
        GridData levelData = new GridData(SWT.FILL, SWT.CENTER, true, false);
        levelData.horizontalSpan = 2;
        levelLabel.setLayoutData(levelData);

        tableViewer.addSelectionChangedListener(event -> refreshState());
    }

    private void createButtonPanel(Composite parent) {

        Composite buttonPanel = new Composite(parent, SWT.NONE);
        buttonPanel.setLayout(new GridLayout(1, false));
        buttonPanel.setLayoutData(new GridData(SWT.FILL, SWT.TOP, false, false));

        addButton = createButton(buttonPanel, Messages.Label_Add, null, this::addEntry);
        changeButton = createButton(buttonPanel, Messages.Label_Change, null, this::changeSelectedEntry);
        removeButton = createButton(buttonPanel, Messages.Label_Remove, null, this::removeSelectedEntry);
        defaultSpellingButton = createButton(buttonPanel, Messages.Label_Default_spelling, Messages.Tooltip_Default_spelling,
            this::restoreDefaultSpelling);
        createButton(buttonPanel, Messages.Label_Use_default_list, Messages.Tooltip_Use_default_list, this::useDefaultList);
    }

    private static Button createButton(Composite buttonPanel, String text, String tooltip, Runnable action) {

        Button button = new Button(buttonPanel, SWT.PUSH);
        button.setText(text);
        button.setToolTipText(tooltip);
        button.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, false, false));
        button.addSelectionListener(new SelectionAdapter() {
            @Override
            public void widgetSelected(SelectionEvent e) {
                action.run();
            }
        });

        return button;
    }

    /**
     * Loads entries into this editor, replacing any previous content.
     *
     * @param entries the keyword entries to display
     */
    public void load(List<KeywordEntry> entries) {
        this.entries = entries;
        tableViewer.setInput(entries);
        refreshState();
    }

    /**
     * Returns the current list of keyword entries.
     *
     * @return the entries (may be {@code null} before {@link #load} is called)
     */
    public List<KeywordEntry> getEntries() {
        return entries;
    }

    /**
     * Updates the buttons, the tab and the level of the default list after the
     * entries or the selection changed. The buttons are always set from the
     * selection, because the preference page restores their former state, when
     * the settings of a project are enabled again.
     */
    private void refreshState() {

        WordOrigin origin = getSelectedOrigin();
        changeButton.setEnabled(origin != null);
        removeButton.setEnabled(origin == WordOrigin.ADDED);
        defaultSpellingButton.setEnabled(origin == WordOrigin.CHANGED);

        int changed = 0;
        int added = 0;
        if (entries != null) {
            for (KeywordEntry entry : entries) {
                WordOrigin entryOrigin = WordOrigin.of(defaults, entry);
                if (entryOrigin == WordOrigin.CHANGED) {
                    changed++;
                } else if (entryOrigin == WordOrigin.ADDED) {
                    added++;
                }
            }
        }

        tabItem.setText(changed + added > 0 ? title + " *" : title);
        levelLabel.setText(Messages.bind(Messages.Label_Default_list_A_as_of_B_C_changed_D_added, new Object[] { level, date, changed, added }));
        control.layout();
    }

    private KeywordEntry getSelectedEntry() {

        IStructuredSelection selection = tableViewer.getStructuredSelection();
        if (selection.isEmpty()) {
            return null;
        }

        return (KeywordEntry)selection.getFirstElement();
    }

    private WordOrigin getSelectedOrigin() {

        KeywordEntry entry = getSelectedEntry();
        if (entry == null) {
            return null;
        }

        return WordOrigin.of(defaults, entry);
    }

    private TableViewer createKeywordTableViewer(Composite parent) {
        TableViewer viewer = new TableViewer(parent, SWT.BORDER | SWT.FULL_SELECTION | SWT.H_SCROLL | SWT.V_SCROLL);

        Table table = viewer.getTable();
        table.setHeaderVisible(true);
        table.setLinesVisible(true);

        // Key column (read-only)
        TableViewerColumn keyColumn = createColumn(viewer, Messages.ColumnLabel_Key_read_only, KeywordEntry::getKey, entry -> null);

        // Value column (editable)
        TableViewerColumn valueColumn = createColumn(viewer, Messages.ColumnLabel_Value_editable, KeywordEntry::getValue, entry -> null);
        valueColumn.setEditingSupport(new KeywordEditingSupport(viewer, this::notifyChangeListener));

        // Origin column, with the default spelling of a changed original
        createColumn(viewer, Messages.ColumnLabel_Origin, entry -> WordOrigin.of(defaults, entry).getLabel(), this::getDefaultSpellingToolTip);

        viewer.setContentProvider(new KeywordContentProvider());

        // Enable tooltips
        ColumnViewerToolTipSupport.enableFor(viewer);

        // Add sorting by key column: ascending like the entries, unless the
        // user switched the direction of the key column to descending.
        viewer.setComparator(new ViewerComparator() {
            @Override
            public int compare(Viewer comparedViewer, Object e1, Object e2) {
                int result = ((KeywordEntry)e1).getKey().compareToIgnoreCase(((KeywordEntry)e2).getKey());
                return table.getSortDirection() == SWT.DOWN ? -result : result;
            }
        });
        TableColumn keyCol = keyColumn.getColumn();
        keyCol.addSelectionListener(new SelectionAdapter() {
            @Override
            public void widgetSelected(SelectionEvent e) {
                // Toggle sort direction
                int direction = table.getSortDirection() == SWT.UP ? SWT.DOWN : SWT.UP;
                table.setSortDirection(direction);
                table.setSortColumn(keyCol);
                viewer.refresh();
            }
        });

        return viewer;
    }

    /**
     * Creates a column of the table.
     *
     * @param viewer - the table viewer
     * @param title - the title of the column
     * @param text - returns the text of an entry
     * @param toolTip - returns the tooltip of an entry or <code>null</code>
     */
    private static TableViewerColumn createColumn(TableViewer viewer, String title, Function<KeywordEntry, String> text,
        Function<KeywordEntry, String> toolTip) {

        TableViewerColumn column = new TableViewerColumn(viewer, SWT.NONE);
        column.getColumn().setText(title);
        column.getColumn().setWidth(150);
        column.getColumn().setResizable(true);
        column.setLabelProvider(new ColumnLabelProvider() {
            @Override
            public String getText(Object element) {
                return text.apply((KeywordEntry)element);
            }

            @Override
            public String getToolTipText(Object element) {
                return toolTip.apply((KeywordEntry)element);
            }
        });

        return column;
    }

    /**
     * Returns the tooltip of the origin of an entry: the default spelling of a
     * changed original, otherwise <code>null</code>.
     */
    private String getDefaultSpellingToolTip(KeywordEntry entry) {

        if (WordOrigin.of(defaults, entry) != WordOrigin.CHANGED) {
            return null;
        }

        return Messages.bind(Messages.Tooltip_Spelling_of_iRPGFormatter_A, defaults.get(entry.getKey()));
    }

    private void addEntry() {
        AddKeywordDialog dialog = new AddKeywordDialog(addButton.getShell(), addDialogTitle, kind);
        if (dialog.open() == Window.OK) {
            String key = dialog.getKey();
            String value = dialog.getValue();

            // Check for duplicate
            for (KeywordEntry entry : entries) {
                if (entry.getKey().equalsIgnoreCase(key)) {
                    MessageDialog.openWarning(addButton.getShell(), duplicateDialogTitle, Messages.bind(duplicateErrorMessage, key));
                    return;
                }
            }

            // Add new entry
            KeywordEntry newEntry = new KeywordEntry(key, value);
            entries.add(newEntry);
            entries.sort((a, b) -> a.getKey().compareToIgnoreCase(b.getKey()));
            tableViewer.refresh();
            notifyChangeListener();
        }
    }

    /**
     * Changes the selected entry. The key of an original cannot be changed.
     */
    private void changeSelectedEntry() {

        KeywordEntry entry = getSelectedEntry();
        if (entry == null) {
            return;
        }

        boolean original = WordOrigin.of(defaults, entry).isOriginal();
        AddKeywordDialog dialog = new AddKeywordDialog(changeButton.getShell(), changeDialogTitle, kind, entry.getKey(), entry.getValue(), !original);
        if (dialog.open() == Window.OK) {
            String newKey = original ? entry.getKey() : dialog.getKey();
            String newValue = dialog.getValue();

            // Check for duplicate (only if key changed)
            if (!newKey.equalsIgnoreCase(entry.getKey())) {
                for (KeywordEntry existing : entries) {
                    if (existing.getKey().equalsIgnoreCase(newKey)) {
                        MessageDialog.openWarning(changeButton.getShell(), duplicateDialogTitle, Messages.bind(duplicateErrorMessage, newKey));
                        return;
                    }
                }
            }

            // Replace entry
            int index = entries.indexOf(entry);
            entries.set(index, new KeywordEntry(newKey, newValue));
            entries.sort((a, b) -> a.getKey().compareToIgnoreCase(b.getKey()));
            tableViewer.refresh();
            notifyChangeListener();
        }
    }

    /**
     * Removes the selected entry, if the user added it. An original cannot be
     * removed.
     */
    private void removeSelectedEntry() {

        KeywordEntry entry = getSelectedEntry();
        if (entry == null || WordOrigin.of(defaults, entry) != WordOrigin.ADDED) {
            return;
        }

        entries.remove(entry);
        tableViewer.refresh();
        notifyChangeListener();
    }

    /**
     * Sets the spelling of the selected original back to its default spelling.
     */
    private void restoreDefaultSpelling() {

        KeywordEntry entry = getSelectedEntry();
        if (entry == null || WordOrigin.of(defaults, entry) != WordOrigin.CHANGED) {
            return;
        }

        entry.setValue(defaults.get(entry.getKey()));
        tableViewer.update(entry, null);
        notifyChangeListener();
    }

    /**
     * Replaces the entries with the default list. Saved, the list has no
     * changes any more.
     */
    private void useDefaultList() {
        load(KeywordUtils.mapToEntries(defaults));
        notifyChangeListener();
    }
}
