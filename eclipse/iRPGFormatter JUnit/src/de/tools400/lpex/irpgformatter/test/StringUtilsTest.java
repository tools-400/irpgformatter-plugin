/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.Test;

import de.tools400.lpex.irpgformatter.utils.StringUtils;

public class StringUtilsTest {

    // --- getIndent ---

    @Test
    public void getIndent_noIndent() {
        assertEquals("", StringUtils.getIndent("dcl-s myVar char(10);"));
    }

    @Test
    public void getIndent_twoSpaces() {
        assertEquals("  ", StringUtils.getIndent("  custId char(10);"));
    }

    @Test
    public void getIndent_fourSpaces() {
        assertEquals("    ", StringUtils.getIndent("    custId char(10);"));
    }

    @Test
    public void getIndent_emptyLine() {
        assertEquals("", StringUtils.getIndent(""));
    }

    @Test
    public void getIndent_onlySpaces() {
        assertEquals("     ", StringUtils.getIndent("     "));
    }

    // --- isLiteral ---

    @Test
    public void isLiteral_simpleString() {
        assertTrue(StringUtils.isLiteral("'hello'"));
    }

    @Test
    public void isLiteral_withSpaces() {
        assertTrue(StringUtils.isLiteral("  'hello'  "));
    }

    @Test
    public void isLiteral_notALiteral() {
        assertFalse(StringUtils.isLiteral("hello"));
    }

    @Test
    public void isLiteral_onlyOpenQuote() {
        assertFalse(StringUtils.isLiteral("'hello"));
    }

    @Test
    public void isLiteral_emptyLiteral() {
        assertTrue(StringUtils.isLiteral("''"));
    }

    // --- isNullOrEmpty ---

    @Test
    public void isNullOrEmpty_null() {
        assertTrue(StringUtils.isNullOrEmpty(null));
    }

    @Test
    public void isNullOrEmpty_empty() {
        assertTrue(StringUtils.isNullOrEmpty(""));
    }

    @Test
    public void isNullOrEmpty_notEmpty() {
        assertFalse(StringUtils.isNullOrEmpty("text"));
    }

    @Test
    public void isNullOrEmpty_whitespace() {
        assertFalse(StringUtils.isNullOrEmpty(" "));
    }

    // --- spaces ---

    @Test
    public void spaces_zero() {
        assertEquals("", StringUtils.spaces(0));
    }

    @Test
    public void spaces_five() {
        assertEquals("     ", StringUtils.spaces(5));
    }

    @Test
    public void spaces_correctLength() {
        assertEquals(100, StringUtils.spaces(100).length());
    }

    @Test
    public void spaces_longerThan200() {

        String spaces = StringUtils.spaces(1000);

        assertEquals(1000, spaces.length());
        assertEquals("", spaces.replace(" ", ""));
    }

    /**
     * A format job and the editor can indent lines at the same time. Each round
     * loads the class again, because a shared buffer would be filled by the
     * first calls only.
     */
    @Test
    public void spaces_firstCallsInSeveralThreads_areBlanks() throws Exception {

        int numThreads = 8;
        URL classes = StringUtils.class.getProtectionDomain().getCodeSource().getLocation();
        String expected = StringUtils.spaces(150);

        ExecutorService threads = Executors.newFixedThreadPool(numThreads);
        try {
            for (int round = 0; round < 200; round++) {
                try (URLClassLoader classLoader = new URLClassLoader(new URL[] { classes }, null)) {

                    Method spaces = classLoader.loadClass(StringUtils.class.getName()).getMethod("spaces", int.class);
                    CyclicBarrier start = new CyclicBarrier(numThreads);

                    List<Future<Object>> results = new ArrayList<>();
                    for (int i = 0; i < numThreads; i++) {
                        results.add(threads.submit(() -> {
                            start.await();
                            return spaces.invoke(null, 150);
                        }));
                    }

                    for (Future<Object> result : results) {
                        assertEquals("Round " + round, expected, result.get());
                    }
                }
            }
        } finally {
            threads.shutdownNow();
        }
    }

    // --- trimL ---

    @Test
    public void trimL_leadingSpaces() {
        assertEquals("hello  ", StringUtils.trimL("   hello  "));
    }

    @Test
    public void trimL_noLeadingSpaces() {
        assertEquals("hello", StringUtils.trimL("hello"));
    }

    @Test
    public void trimL_onlySpaces() {
        assertEquals("", StringUtils.trimL("   "));
    }

    // --- isIndentedWithTabs ---

    @Test
    public void isIndentedWithTabs_onlyInFrontOfText() {
        assertTrue(StringUtils.isIndentedWithTabs("\tx = 1;"));
        assertTrue(StringUtils.isIndentedWithTabs("  \tx = 1;"));
        assertFalse(StringUtils.isIndentedWithTabs("  x =\t1;"));
        assertFalse(StringUtils.isIndentedWithTabs("  "));
        assertFalse(StringUtils.isIndentedWithTabs(""));
    }

    // --- trimR ---

    @Test
    public void trimR_trailingSpaces() {
        assertEquals("   hello", StringUtils.trimR("   hello  "));
    }

    @Test
    public void trimR_noTrailingSpaces() {
        assertEquals("hello", StringUtils.trimR("hello"));
    }

    // --- padR ---

    @Test
    public void padR_shorterThanLength() {
        assertEquals("abc   ", StringUtils.padR("abc", 6));
    }

    @Test
    public void padR_equalToLength() {
        assertEquals("abc", StringUtils.padR("abc", 3));
    }

    @Test
    public void padR_longerThanLength() {
        assertEquals("abcdef", StringUtils.padR("abcdef", 3));
    }
}
