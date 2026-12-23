/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.utils;

import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.layout.PixelConverter;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Layout;
import org.eclipse.swt.widgets.Spinner;
import org.eclipse.swt.widgets.Text;

/**
 * Factory for creating SWT widgets, named like the WidgetFactory of iSphere.
 */
public final class WidgetFactory {

    private WidgetFactory() {
        // Utility class
    }

    /**
     * Creates a label and a text field, both with the tooltip.
     */
    public static Text createText(Composite parent, String label, String tooltipText) {
        return createText(parent, SWT.BORDER, label, tooltipText);
    }

    /**
     * Creates a label and a read-only text field, both with the tooltip.
     */
    public static Text createReadOnlyText(Composite parent, String label, String tooltipText) {

        Text text = createText(parent, SWT.NONE, label, tooltipText);
        text.setEditable(false);

        return text;
    }

    private static Text createText(Composite parent, int style, String label, String tooltipText) {

        createLabel(parent, label, tooltipText);

        Text text = new Text(parent, style);
        text.setToolTipText(tooltipText);

        return text;
    }

    private static void createLabel(Composite parent, String text, String tooltipText) {

        Label label = new Label(parent, SWT.NONE);
        label.setText(text);
        label.setToolTipText(tooltipText);
    }

    /**
     * Creates a label and a checkbox without text, both with the tooltip.
     */
    public static Button createLabeledCheckbox(Composite parent, String label, String tooltipText) {

        createLabel(parent, label, tooltipText);

        Button checkbox = new Button(parent, SWT.CHECK);
        checkbox.setToolTipText(tooltipText);

        return checkbox;
    }

    /**
     * Creates a label and a disabled checkbox, both with the tooltip. Windows
     * does not show the tooltip of a disabled control, but the label shows it.
     */
    public static Button createReadOnlyCheckbox(Composite parent, String label, String tooltipText) {

        Button checkbox = createLabeledCheckbox(parent, label, tooltipText);
        checkbox.setEnabled(false);

        return checkbox;
    }

    /**
     * Creates a label and a combo box, whose items can only be selected, both
     * with the tooltip.
     */
    public static Combo createCombo(Composite parent, String label, String tooltipText, String[] items) {

        createLabel(parent, label, tooltipText);

        Combo combo = new Combo(parent, SWT.READ_ONLY | SWT.DROP_DOWN);
        combo.setItems(items);
        combo.setToolTipText(tooltipText);

        return combo;
    }

    public static Button createToggleButton(Composite parent, String label, String tooltipText) {

        Button button = new Button(parent, SWT.TOGGLE);
        button.setText(label);
        button.setToolTipText(tooltipText);

        return button;
    }

    /**
     * Creates a push button, that is at least as wide as the buttons of a
     * dialog.
     */
    public static Button createStandardButton(Composite parent, String label, String tooltipText) {

        Button button = new Button(parent, SWT.PUSH);
        button.setText(label);
        button.setToolTipText(tooltipText);

        PixelConverter pixelConverter = new PixelConverter(parent);
        int buttonWidth = pixelConverter.convertHorizontalDLUsToPixels(IDialogConstants.BUTTON_WIDTH);

        GridData exportGridData = new GridData();
        exportGridData.widthHint = Math.max(buttonWidth, button.computeSize(SWT.DEFAULT, SWT.DEFAULT).x);
        button.setLayoutData(exportGridData);

        return button;
    }

    /**
     * Creates a checkbox with label and tooltip.
     */
    public static Button createCheckbox(Composite parent, String label, String tooltip) {

        Button checkbox = new Button(parent, SWT.CHECK);
        checkbox.setText(label);
        checkbox.setToolTipText(tooltip);

        return checkbox;
    }

    /**
     * Creates a label and a spinner, both with the tooltip.
     */
    public static Spinner createSpinner(Composite parent, String label, String tooltip, int min, int max) {

        createLabel(parent, label, tooltip);

        Spinner spinner = new Spinner(parent, SWT.BORDER);
        spinner.setToolTipText(tooltip);
        spinner.setMinimum(min);
        spinner.setMaximum(max);

        return spinner;
    }

    /**
     * Creates an empty row, that spans all columns of the grid layout of the
     * composite.
     */
    public static void createLineSeparator(Composite composite) {

        Layout layout = composite.getLayout();
        if (!(layout instanceof GridLayout)) {
            throw new IllegalArgumentException("Composite has not a GridLayout: " + layout.getClass().getSimpleName());
        }

        GridLayout gridLayout = (GridLayout)layout;

        Label separator = new Label(composite, SWT.NONE);
        GridData gridData = new GridData();
        gridData.horizontalAlignment = GridData.FILL_HORIZONTAL;
        gridData.grabExcessHorizontalSpace = true;
        gridData.horizontalSpan = gridLayout.numColumns;
        separator.setLayoutData(gridData);
    }

    /**
     * Creates a group with the given label and two columns of equal width, that
     * fills the width of its parent.
     */
    public static Group createGroup(Composite parent, String label) {

        Group group = new Group(parent, SWT.NONE);
        group.setText(label);
        group.setLayout(new GridLayout(2, true));
        group.setLayoutData(new GridData(GridData.FILL_HORIZONTAL));

        return group;
    }
}
