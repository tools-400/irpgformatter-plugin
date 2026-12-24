/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.parser;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The condition names, of which is known, whether they are defined, while the
 * compiler reads the source on a certain way through its conditional groups.
 * <p>
 * A condition expression is either <code>DEFINED(name)</code> or
 * <code>NOT DEFINED(name)</code> (ILE RPG Reference 7.3, page 88). The names
 * tell, which branches of different groups are compiled together, such as those
 * of <code>/IF DEFINED(A)</code> and <code>/IF NOT DEFINED(A)</code>. Copy
 * members are not read. They can change the names, therefore a name of a
 * <code>/DEFINE</code> or <code>/UNDEFINE</code> directive is not known behind
 * them. But it stays known, if a condition was tested with it, so that groups
 * in front of and behind a copy member belong together.
 * </p>
 */
public final class DefinedNames {

    private static final Pattern CONDITION = Pattern.compile("^\\s*/(?:else)?if\\s+(not\\s+)?defined\\s*\\(\\s*([^\\s)]+)\\s*\\)", //$NON-NLS-1$
        Pattern.CASE_INSENSITIVE);
    private static final Pattern DEFINITION = Pattern.compile("^\\s*/(un)?define\\s+(\\S+)", Pattern.CASE_INSENSITIVE); //$NON-NLS-1$

    private static final Pattern COPY = Pattern.compile("^\\s*/(copy|include)\\b", Pattern.CASE_INSENSITIVE); //$NON-NLS-1$

    private final Map<String, Boolean> names;
    private final Set<String> namesOfDirectives;

    public DefinedNames() {
        this.names = new HashMap<>();
        this.namesOfDirectives = new HashSet<>();
    }

    public DefinedNames(DefinedNames definedNames) {
        this.names = new HashMap<>(definedNames.names);
        this.namesOfDirectives = new HashSet<>(definedNames.namesOfDirectives);
    }

    /**
     * Returns the value of the condition of an <code>/IF</code> or
     * <code>/ELSEIF</code> directive or <code>null</code>, if it is not known.
     */
    public Boolean getValue(String directive) {

        Matcher matcher = CONDITION.matcher(directive);
        if (!matcher.find()) {
            return null;
        }

        Boolean isDefined = names.get(toKey(matcher.group(2)));
        if (isDefined == null) {
            return null;
        }

        return isDefined != isNegated(matcher);
    }

    /**
     * Remembers the value of the condition of an <code>/IF</code> or
     * <code>/ELSEIF</code> directive, that was tested. Other directives are
     * ignored.
     */
    public void setValue(String directive, boolean value) {

        Matcher matcher = CONDITION.matcher(directive);
        if (matcher.find()) {
            names.put(toKey(matcher.group(2)), value != isNegated(matcher));
            namesOfDirectives.remove(toKey(matcher.group(2)));
        }
    }

    /**
     * Remembers the name of a <code>/DEFINE</code> or <code>/UNDEFINE</code>
     * directive and forgets these names at a <code>/COPY</code> or
     * <code>/INCLUDE</code> directive. Other directives are ignored.
     */
    public void readDirective(String directive) {

        Matcher matcher = DEFINITION.matcher(directive);
        if (matcher.find()) {
            names.put(toKey(matcher.group(2)), matcher.group(1) == null);
            namesOfDirectives.add(toKey(matcher.group(2)));
        } else if (COPY.matcher(directive).find()) {
            names.keySet().removeAll(namesOfDirectives);
            namesOfDirectives.clear();
        }
    }

    /**
     * Returns <code>true</code>, if the directive is a <code>/DEFINE</code> or
     * <code>/UNDEFINE</code> directive with the name of the condition.
     */
    public static boolean isDefinitionOf(String directive, String conditionDirective) {

        Matcher definition = DEFINITION.matcher(directive);
        Matcher condition = CONDITION.matcher(conditionDirective);

        return definition.find() && condition.find() && toKey(definition.group(2)).equals(toKey(condition.group(2)));
    }

    /**
     * Forgets the names, that the other way does not know or knows differently.
     */
    public void retainCommon(DefinedNames otherNames) {
        names.entrySet().retainAll(otherNames.names.entrySet());
        // Known behind a copy member, if a condition was tested on one way
        namesOfDirectives.retainAll(otherNames.namesOfDirectives);
    }

    private static boolean isNegated(Matcher matcher) {
        return matcher.group(1) != null;
    }

    private static String toKey(String name) {
        return name.toUpperCase(Locale.ROOT);
    }
}
