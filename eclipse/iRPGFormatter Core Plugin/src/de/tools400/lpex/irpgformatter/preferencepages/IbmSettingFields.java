/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.preferencepages;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Link;
import org.eclipse.swt.widgets.Spinner;
import org.eclipse.swt.widgets.Text;
import org.eclipse.ui.dialogs.PreferencesUtil;

import de.tools400.lpex.irpgformatter.Messages;
import de.tools400.lpex.irpgformatter.preferences.KeywordCasingStyle;
import de.tools400.lpex.irpgformatter.preferences.Preferences;
import de.tools400.lpex.irpgformatter.preferences.SqlBreakStyle;
import de.tools400.lpex.irpgformatter.preferences.SqlCasingStyle;
import de.tools400.lpex.irpgformatter.utils.WidgetFactory;

/**
 * The fields of the group <i>IBM Settings</i>. The preference page shows the
 * settings of RDi read-only, because they are changed on the pages of RDi. On
 * the property page of a project the fields can be changed and have the limits
 * of the pages of RDi.
 */
class IbmSettingFields {

    private static final int WIDTH_OF_COLUMN = 60;
    private static final int WIDTH_OF_SPINNER = 30;
    private static final int WIDTH_OF_STYLE = 120;

    private final boolean editable;
    private final Consumer<Map<String, String>> changeHandler;
    private final Consumer<String> errorHandler;

    /**
     * Show the settings of the given preferences, one for each field.
     */
    private final List<Consumer<Preferences>> updaters = new ArrayList<>();

    /** Only, if the fields can be changed */
    private Combo sqlKeywordCasingCombo;
    private Combo sqlIdentifierCasingCombo;

    /**
     * <code>true</code>, while the fields are set by the page: then their
     * events are no changes of the user.
     */
    private boolean isShowing;

    /**
     * Creates the fields.
     *
     * @param editable - <code>true</code> for the property page of a project
     * @param changeHandler - receives the changed settings, their values by
     *        their names, when the user changes a field
     * @param errorHandler - receives the error message of an invalid value or
     *        <code>null</code>, when all values are valid again
     */
    public IbmSettingFields(boolean editable, Consumer<Map<String, String>> changeHandler, Consumer<String> errorHandler) {
        this.editable = editable;
        this.changeHandler = changeHandler;
        this.errorHandler = errorHandler;
    }

    /**
     * Creates the controls of the fields.
     *
     * @param parent - a composite with a grid layout of two columns
     */
    public void create(Composite parent) {

        createFormatterFields(parent);

        WidgetFactory.createLineSeparator(parent);

        createSqlFormattingFields(parent);

        WidgetFactory.createLineSeparator(parent);

        createKeyBehaviorFields(parent);
    }

    private void createFormatterFields(Composite parent) {

        createPageLink(parent, Messages.Label_IBM_Formatter_Settings_Help, Messages.Label_IBM_Formatter_Settings_of_project,
            "com.ibm.etools.iseries.edit.preferences.formatter.ISeriesFormatterPreferencePageRPGILE");

        createNumber(parent, Messages.Label_IBM_Settings_Start_column, Messages.Tooltip_IBM_Settings_Start_column, Preferences.IBM_START_COLUMN,
            Preferences::getStartColumn);

        createEndColumn(parent);

        createNumber(parent, Messages.Label_IBM_Settings_Indent, Messages.Tooltip_IBM_Settings_Indent, Preferences.IBM_INDENT,
            Preferences::getIndent);

        createNumber(parent, Messages.Label_IBM_Settings_Select_indent, Messages.Tooltip_IBM_Settings_Select_indent, Preferences.IBM_SELECT_INDENT,
            Preferences::getSelectIndent);

        createCheckbox(parent, Messages.Label_IBM_Settings_Preserve_relative_indent, Messages.Tooltip_IBM_Settings_Preserve_relative_indent,
            Preferences.IBM_PRESERVE_RELATIVE_INDENT, Preferences::isPreserveRelativeIndentOfContinuedLines);
    }

    private void createSqlFormattingFields(Composite parent) {

        createPageLink(parent, Messages.Label_IBM_SQL_Formatting_Settings_Help, Messages.Label_IBM_SQL_Formatting_Settings_of_project,
            "com.ibm.etools.iseries.edit.preferences.sql.ParserPreferencePageSQLRPGLEFormatting");

        createCheckbox(parent, Messages.Label_IBM_Settings_SQL_Formatting, Messages.Tooltip_IBM_Settings_SQL_Formatting,
            Preferences.IBM_SQL_FORMATTING, Preferences::isFormatEmbeddedSql);

        createNumber(parent, Messages.Label_IBM_Settings_SQL_Indent, Messages.Tooltip_IBM_Settings_SQL_Indent, Preferences.IBM_SQL_INDENT,
            Preferences::getSqlIndent);

        createSqlBreakStyle(parent, Messages.Label_IBM_Settings_SQL_Break_on_comma, Messages.Tooltip_IBM_Settings_SQL_Break_on_comma,
            Preferences.IBM_SQL_BREAK_ON_COMMA, preferences -> preferences.getSqlBreakOnComma().ordinal());

        createSqlBreakStyle(parent, Messages.Label_IBM_Settings_SQL_Break_on_and_or, Messages.Tooltip_IBM_Settings_SQL_Break_on_and_or,
            Preferences.IBM_SQL_BREAK_ON_AND_OR, preferences -> preferences.getSqlBreakOnAndOr().ordinal());

        // Only used by RDi: a project does not have them.
        if (!editable) {
            createCheckbox(parent, Messages.Label_IBM_Settings_SQL_Beyond_column_80, Messages.Tooltip_IBM_Settings_SQL_Beyond_column_80,
                Preferences.IBM_SQL_COLUMN_80, Preferences::isSqlBeyondColumn80);

            createCheckbox(parent, Messages.Label_IBM_Settings_SQL_Enhanced_formatter, Messages.Tooltip_IBM_Settings_SQL_Enhanced_formatter,
                Preferences.IBM_SQL_ENHANCED_FORMATTER, Preferences::isUseEnhancedSqlFormatter);
        }

        createCheckbox(parent, Messages.Label_IBM_Settings_SQL_Uppercasing, Messages.Tooltip_IBM_Settings_SQL_Uppercasing,
            Preferences.IBM_SQL_UPPERCASING, Preferences::isSqlUppercasing);

        sqlKeywordCasingCombo = createSqlCasingStyle(parent, Messages.Label_IBM_Settings_SQL_Keyword_casing,
            Messages.Tooltip_IBM_Settings_SQL_Keyword_casing, preferences -> preferences.getSqlKeywordCasingStyle().ordinal());

        sqlIdentifierCasingCombo = createSqlCasingStyle(parent, Messages.Label_IBM_Settings_SQL_Identifier_casing,
            Messages.Tooltip_IBM_Settings_SQL_Identifier_casing, preferences -> preferences.getSqlIdentifierCasingStyle().ordinal());
    }

    private void createKeyBehaviorFields(Composite parent) {

        createPageLink(parent, Messages.Label_IBM_Key_Behavior_Settings_Help, Messages.Label_IBM_Key_Behavior_Settings_of_project,
            "com.ibm.etools.iseries.edit.ui.preferences.ParserPreferencePageRPGILEKeyBehavior.RPGILE");

        KeywordCasingStyle[] styles = KeywordCasingStyle.values();
        String[] items = new String[styles.length];
        for (int i = 0; i < styles.length; i++) {
            items[i] = styles[i].getDisplayName();
        }

        createChoice(parent, Messages.Label_Keyword_casing_style, Messages.Tooltip_Keyword_casing_style, items,
            preferences -> preferences.getKeywordCasingStyle().ordinal(),
            index -> change(Preferences.IBM_KEYWORD_CASING_STYLE, Preferences.getIbmValue(styles[index])));
    }

    /**
     * Creates the link to the page of RDi, that has the same settings. It spans
     * both columns.
     */
    private void createPageLink(Composite parent, String helpText, String textOfProject, String preferencePageId) {

        Link link = new Link(parent, SWT.NONE);
        link.setText(editable ? textOfProject : helpText);
        GridData linkData = new GridData();
        linkData.horizontalSpan = 2;
        link.setLayoutData(linkData);
        link.addSelectionListener(new SelectionAdapter() {
            @Override
            public void widgetSelected(SelectionEvent e) {
                PreferencesUtil.createPreferenceDialogOn(link.getShell(), preferencePageId, null, null).open();
            }
        });
    }

    private void createNumber(Composite parent, String label, String tooltip, String name, ToIntFunction<Preferences> getter) {

        if (!editable) {
            Text text = WidgetFactory.createReadOnlyText(parent, label, tooltip);
            text.setLayoutData(createGridData(WIDTH_OF_COLUMN));
            updaters.add(preferences -> text.setText(Integer.toString(getter.applyAsInt(preferences))));
            return;
        }

        int minimum = Preferences.getIbmSettingMinimum(name);
        int maximum = Preferences.getIbmSettingMaximum(name);
        // A spinner ignores a number, that is too large, without a message.
        String tooltipWithRange = tooltip + " (" + minimum + "-" + maximum + ")"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$

        Spinner spinner = WidgetFactory.createSpinner(parent, label, tooltipWithRange, minimum, maximum);
        spinner.setLayoutData(createGridData(WIDTH_OF_SPINNER));
        spinner.addModifyListener(e -> change(name, Integer.toString(spinner.getSelection())));
        updaters.add(preferences -> spinner.setSelection(getter.applyAsInt(preferences)));
    }

    private void createEndColumn(Composite parent) {

        Text text;
        if (editable) {
            text = WidgetFactory.createText(parent, Messages.Label_IBM_Settings_End_column, Messages.Tooltip_IBM_Settings_End_column_of_project);
            text.addModifyListener(e -> changeEndColumn(text.getText().trim()));
        } else {
            text = WidgetFactory.createReadOnlyText(parent, Messages.Label_IBM_Settings_End_column, Messages.Tooltip_IBM_Settings_End_column);
        }

        text.setLayoutData(createGridData(WIDTH_OF_COLUMN));
        updaters.add(preferences -> text.setText(preferences.getEndColumnAsText()));
    }

    private void createCheckbox(Composite parent, String label, String tooltip, String name, Predicate<Preferences> getter) {

        Button checkbox;
        if (editable) {
            checkbox = WidgetFactory.createLabeledCheckbox(parent, label, tooltip);
            checkbox.addSelectionListener(new SelectionAdapter() {
                @Override
                public void widgetSelected(SelectionEvent e) {
                    change(name, Boolean.toString(checkbox.getSelection()));
                }
            });
        } else {
            checkbox = WidgetFactory.createReadOnlyCheckbox(parent, label, tooltip);
        }

        updaters.add(preferences -> checkbox.setSelection(getter.test(preferences)));
    }

    private void createSqlBreakStyle(Composite parent, String label, String tooltip, String name, ToIntFunction<Preferences> getter) {

        SqlBreakStyle[] styles = SqlBreakStyle.values();
        String[] items = new String[styles.length];
        for (int i = 0; i < styles.length; i++) {
            items[i] = styles[i].getDisplayName();
        }

        // The order of the styles matches the values of the IBM settings.
        createChoice(parent, label, tooltip, items, getter, index -> change(name, Integer.toString(index)));
    }

    /**
     * Creates the field of the casing of the keywords or of the identifiers.
     * RDi has a style for both and uses the two casings only with the style
     * "Custom", so that a change stores all three settings.
     */
    private Combo createSqlCasingStyle(Composite parent, String label, String tooltip, ToIntFunction<Preferences> getter) {

        SqlCasingStyle[] styles = SqlCasingStyle.values();
        String[] items = new String[styles.length];
        for (int i = 0; i < styles.length; i++) {
            items[i] = styles[i].getDisplayName();
        }

        return createChoice(parent, label, tooltip, items, getter, index -> {
            Map<String, String> changes = new HashMap<>();
            changes.put(Preferences.IBM_SQL_CASING_STYLE, Preferences.IBM_SQL_CASING_CUSTOM);
            changes.put(Preferences.IBM_SQL_KEYWORD_CASING, Integer.toString(sqlKeywordCasingCombo.getSelectionIndex()));
            changes.put(Preferences.IBM_SQL_IDENTIFIER_CASING, Integer.toString(sqlIdentifierCasingCombo.getSelectionIndex()));
            change(changes);
        });
    }

    /**
     * Creates a field with a list of values.
     *
     * @param getter - returns the index of the item, that is selected
     * @param selectionHandler - receives the index of the item, that the user
     *        selects
     * @return the combo box or <code>null</code>, if the field is read-only
     */
    private Combo createChoice(Composite parent, String label, String tooltip, String[] items, ToIntFunction<Preferences> getter,
        IntConsumer selectionHandler) {

        if (!editable) {
            Text text = WidgetFactory.createReadOnlyText(parent, label, tooltip);
            text.setLayoutData(createGridData(WIDTH_OF_STYLE));
            updaters.add(preferences -> text.setText(items[getter.applyAsInt(preferences)]));
            return null;
        }

        Combo combo = WidgetFactory.createCombo(parent, label, tooltip, items);
        combo.setLayoutData(createGridData(WIDTH_OF_STYLE));
        combo.addSelectionListener(new SelectionAdapter() {
            @Override
            public void widgetSelected(SelectionEvent e) {
                selectionHandler.accept(combo.getSelectionIndex());
            }
        });
        updaters.add(preferences -> combo.select(getter.applyAsInt(preferences)));

        return combo;
    }

    private GridData createGridData(int widthHint) {

        GridData gridData = new GridData();
        gridData.widthHint = widthHint;

        return gridData;
    }

    /**
     * Shows the settings of the given preferences in all fields. An invalid
     * value, that the user typed, is replaced.
     *
     * @param preferences - the preferences with the IBM settings
     * @param enabled - <code>false</code>, while the settings of the project
     *        are disabled
     */
    public void show(Preferences preferences, boolean enabled) {

        isShowing = true;
        try {
            for (Consumer<Preferences> updater : updaters) {
                updater.accept(preferences);
            }
        } finally {
            isShowing = false;
        }

        if (editable) {
            enableSqlCasing(enabled && preferences.isSqlUppercasing());
            errorHandler.accept(null);
        }
    }

    /**
     * Shows the casing of SQL again, after the user changed a field: it is
     * ignored without automatic uppercasing. The other fields are not touched,
     * because the user may be typing.
     */
    public void showSqlCasing(Preferences preferences) {

        sqlKeywordCasingCombo.select(preferences.getSqlKeywordCasingStyle().ordinal());
        sqlIdentifierCasingCombo.select(preferences.getSqlIdentifierCasingStyle().ordinal());
        enableSqlCasing(preferences.isSqlUppercasing());
    }

    private void enableSqlCasing(boolean enabled) {
        sqlKeywordCasingCombo.setEnabled(enabled);
        sqlIdentifierCasingCombo.setEnabled(enabled);
    }

    private void changeEndColumn(String value) {

        if (isShowing) {
            return;
        }

        if (!Preferences.isValidIbmSettingValue(Preferences.IBM_END_COLUMN, value)) {
            errorHandler.accept(Messages.bind(Messages.Error_Invalid_end_column_A, value));
            return;
        }

        errorHandler.accept(null);
        change(Preferences.IBM_END_COLUMN, value);
    }

    private void change(String name, String value) {
        change(Collections.singletonMap(name, value));
    }

    private void change(Map<String, String> changes) {

        if (!isShowing) {
            changeHandler.accept(changes);
        }
    }
}
