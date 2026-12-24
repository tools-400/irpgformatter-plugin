/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.rules.casing;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import de.tools400.lpex.irpgformatter.preferences.KeywordCasingStyle;

/**
 * Formats a special word in the keyword casing style. The separator of a date
 * or time format, such as in <code>*DMY/</code>, and the literal of a
 * figurative constant, such as <code>*ALL'x'</code>, are attached to the
 * special word and stay unchanged.
 */
public class FormatSpecialWordsRule extends AbstractLookupCasingRule {

    /**
     * Figurative constant with a literal or date or time format with a
     * separator. The separator 0 stands for "no separators" (ILE RPG Reference
     * 7.3, pages 204 and 270 to 274, the formats with a 4-digit year such as
     * *DMYY: ILE RPG Reference 7.6). Not every format allows each of the
     * separators; the compiler rejects the others.
     */
    private static final Pattern ATTACHMENT_PATTERN = Pattern.compile(
        "(\\*ALL[GUX]?)'.*" + "|(\\*(?:MDY|DMY|YMD|JUL|MDYY|DMYY|YYMD|LONGJUL|CMDY|CDMY|CYMD|ISO|USA|EUR|JIS|HMS|JOBRUN|LONGJOBRUN))[/\\-.,&0]",
        Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    private final Map<String, String> specialWords;

    public FormatSpecialWordsRule(Map<String, String> specialWords, KeywordCasingStyle keywordCasingStyle) {
        super(specialWords, keywordCasingStyle);
        this.specialWords = specialWords;
    }

    @Override
    public String format(String value) {

        String specialWord = findSpecialWord(value, specialWords);
        if (specialWord == null) {
            return value;
        }

        return super.format(specialWord) + value.substring(specialWord.length());
    }

    /**
     * Returns the special word, that the text consists of, without the
     * separator or the literal, that is attached to it.
     *
     * @param text - the text, such as <code>*OMIT</code>, <code>*DMY/</code>,
     *        <code>*ISO0</code> or <code>*ALL'x'</code>
     * @param specialWords - the word list, the key is in upper case
     * @return the special word as it is spelled in the text or
     *         <code>null</code>, if it is not in the word list
     */
    public static String findSpecialWord(String text, Map<String, String> specialWords) {

        if (specialWords.containsKey(text.toUpperCase(Locale.ROOT))) {
            return text;
        }

        Matcher matcher = ATTACHMENT_PATTERN.matcher(text);
        if (!matcher.matches()) {
            return null;
        }

        String specialWord = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);

        return specialWords.containsKey(specialWord.toUpperCase(Locale.ROOT)) ? specialWord : null;
    }
}
