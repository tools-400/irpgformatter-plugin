/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.expressions;

import org.eclipse.core.expressions.PropertyTester;
import org.eclipse.core.runtime.Platform;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.activities.IActivityManager;

/**
 * Tells, whether the popup menus have the menu "Source" of the Web Tools of
 * Eclipse (WTP), to which iFormat is added. The menu is missing, if the Web
 * Tools are not installed, e.g. in RDi 9.8, or if their capability is disabled,
 * e.g. "XML Development" of RDi 9.6.
 */
public class WebToolsMenuPropertyTester extends PropertyTester {

    public static final String PROPERTY_NAMESPACE = "de.tools400.lpex.irpgformatter.expressions.webtools";

    public static final String PROPERTY_HAS_SOURCE_MENU = "hasSourceMenu";

    private static final String WEB_TOOLS_PLUGIN_ID = "org.eclipse.wst.sse.ui";

    private static final String SOURCE_MENU_ID = "sourceMenuId";

    @Override
    public boolean test(Object aReceiver, String aProperty, Object[] anArgs, Object anExpectedValue) {

        if (PROPERTY_HAS_SOURCE_MENU.equals(aProperty)) {
            return hasSourceMenu();
        }

        return false;
    }

    private boolean hasSourceMenu() {

        if (Platform.getBundle(WEB_TOOLS_PLUGIN_ID) == null) {
            return false;
        }

        IActivityManager activityManager = PlatformUI.getWorkbench().getActivitySupport().getActivityManager();

        return activityManager.getIdentifier(WEB_TOOLS_PLUGIN_ID + "/" + SOURCE_MENU_ID).isEnabled();
    }
}
