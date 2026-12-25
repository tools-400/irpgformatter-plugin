/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

import de.tools400.lpex.irpgformatter.formatter.RpgleFormatter;
import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.input.TextLinesInput;
import de.tools400.lpex.irpgformatter.preferences.CalculationFormatter;
import de.tools400.lpex.irpgformatter.preferences.KeywordCasingStyle;

/**
 * Unit tests for the casing of the operation codes, built-in functions and
 * special words of the calculations, see preferences "Apply keyword casing to
 * operation codes and built-in functions" and "Apply keyword casing to special
 * words of the calculations".
 */
public class CalculationCasingTest extends AbstractTestCase {

    private static int MAX_LINE_LENGTH = 90;

    private RpgleFormatter formatter;

    @Override
    @Before
    public void setUp() {
        super.setUp();

        formatter = new RpgleFormatter(createFormatterConfig());
        formatter.setSourceLength(MAX_LINE_LENGTH);
        formatter.getConfig().setFormatOperationCodesAndBuiltInFunctions(true);
    }

    @Test
    public void off_leavesCasingUnchanged() throws RpgleFormatterException {

        formatter.getConfig().setFormatOperationCodesAndBuiltInFunctions(false);

        assertArrayEquals(new String[] { "IF %EOF(f);", "EndIf;" }, format("IF %EOF(f);", "EndIf;"));
    }

    @Test
    public void lowercase() throws RpgleFormatterException {

        setStyle(KeywordCasingStyle.LOWERCASE);

        assertArrayEquals(new String[] { "if %eof(F);", "endif;" }, format("IF %EOF(F);", "EndIf;"));
    }

    @Test
    public void uppercase() throws RpgleFormatterException {

        setStyle(KeywordCasingStyle.UPPERCASE);

        assertArrayEquals(new String[] { "IF %EOF(f);", "ENDIF;" }, format("if %eof(f);", "endif;"));
    }

    @Test
    public void allCasingStyles() throws RpgleFormatterException {

        String source = "setll %subdt(d: *years) file;";

        setStyle(KeywordCasingStyle.UPPER_CAMEL);
        assertEquals("SetLL %SubDt(d: *years) file;", format(source)[0]);

        setStyle(KeywordCasingStyle.FIRST_UPPER);
        assertEquals("Setll %Subdt(d: *years) file;", format(source)[0]);

        setStyle(KeywordCasingStyle.LOWER_CAMEL);
        assertEquals("setll %subDt(d: *years) file;", format(source)[0]);
    }

    @Test
    public void hyphenatedOperationCode() throws RpgleFormatterException {

        setStyle(KeywordCasingStyle.UPPER_CAMEL);

        assertEquals("Eval-Corr a = b;", format("EVAL-CORR a = b;")[0]);
    }

    @Test
    public void operationExtenderStaysUnchanged() throws RpgleFormatterException {

        setStyle(KeywordCasingStyle.UPPERCASE);

        assertEquals("CHAIN(e) key file;", format("chain(e) key file;")[0]);
    }

    /**
     * A name may start like an operation code and go on with $, # or @, which
     * appear as different symbols on some code pages, e.g. @ as § in CCSID 273.
     */
    @Test
    public void nameStartsLikeOperationCode_staysUnchanged() throws RpgleFormatterException {

        setStyle(KeywordCasingStyle.UPPERCASE);

        for (char ch : "$#@§£¥ÄÅÆÐÑÖØàİŞ_1".toCharArray()) {
            assertEquals("read" + ch + " = 1;", format("read" + ch + " = 1;")[0]);
            assertEquals("if" + ch + " = 1;", format("if" + ch + " = 1;")[0]);
            assertEquals("if" + ch + "(1) = 1;", format("if" + ch + "(1) = 1;")[0]);
        }
    }

    @Test
    public void onlyTheFirstWordIsAnOperationCode() throws RpgleFormatterException {

        setStyle(KeywordCasingStyle.UPPERCASE);

        assertEquals("readCount = %LEN(read);", format("readCount = %len(read);")[0]);
    }

    @Test
    public void literalsAndCommentsStayUnchanged() throws RpgleFormatterException {

        setStyle(KeywordCasingStyle.UPPERCASE);

        assertEquals("DSPLY '%trim if' + %TRIM(x); // %trim if", format("dsply '%trim if' + %trim(x); // %trim if")[0]);
    }

    @Test
    public void unknownBuiltInFunctionStaysUnchanged() throws RpgleFormatterException {

        setStyle(KeywordCasingStyle.UPPERCASE);

        assertEquals("x = %foo(1) + %ABS(y);", format("x = %foo(1) + %abs(y);")[0]);
    }

    @Test
    public void continuedLines() throws RpgleFormatterException {

        setStyle(KeywordCasingStyle.UPPERCASE);

        // @formatter:off
        String[] result = format(
            "DCL-PROC p;",
            "x = %trim(a) +",
            "    %trim(b);",
            "END-PROC;"
        );
        // @formatter:on

        assertEquals("  x = %TRIM(a) +", result[1]);
        assertEquals("      %TRIM(b);", result[2]);
    }

    @Test
    public void continuedLiteral_staysUnchanged() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.UPPERCASE);

        // @formatter:off
        String[] result = format(
            "dsply (%trim(a) + 'abc *on -",
            "%trim ''*on'' -",
            " %len +",
            "   *off') *on;"
        );

        assertArrayEquals(new String[] {
            "DSPLY (%TRIM(a) + 'abc *on -",
            "%trim ''*on'' -",
            " %len +",
            "   *off') *on;"
        }, result);
        // @formatter:on
    }

    @Test
    public void wordsBehindContinuedLiteral_areFormatted() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.UPPERCASE);

        // @formatter:off
        String[] result = format(
            "if msg = 'size: *on +",
            "   %len' + %char(price*size) and b = 'x-",
            "*on' or *inlr = *on;",
            "endif;"
        );

        assertArrayEquals(new String[] {
            "IF msg = 'size: *on +",
            "   %len' + %CHAR(price*size) and b = 'x-",
            "*on' or *INLR = *ON;",
            "ENDIF;"
        }, result);
        // @formatter:on
    }

    /**
     * The compiler skips comment lines and blank lines between the parts of a
     * literal, whatever the comment contains.
     */
    @Test
    public void commentsBetweenPartsOfLiteral_areSkipped() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.UPPERCASE);

        // @formatter:off
        String[] result = format(
            "x = %trim('abc *on +",
            "    // it's %trim; *on +",
            "",
            "    // 'a' and 'b' -",
            "    *off -",
            "    // that's *on",
            "*off') + *on; // it's *on"
        );

        assertArrayEquals(new String[] {
            "x = %TRIM('abc *on +",
            "    // it's %trim; *on +",
            "",
            "    // 'a' and 'b' -",
            "    *off -",
            "    // that's *on",
            "*off') + *ON; // it's *on"
        }, result);
        // @formatter:on
    }

    /** A quote in a comment does not start a literal on the next line. */
    @Test
    public void quoteInCommentOfContinuedLine() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.UPPERCASE);

        // @formatter:off
        String[] result = format(
            "x = *on and // it's *on",
            "    y = '*on' and",
            "    // don't",
            "    z = *off;"
        );

        assertArrayEquals(new String[] {
            "x = *ON and // it's *on",
            "    y = '*on' and",
            "    // don't",
            "    z = *OFF;"
        }, result);
        // @formatter:on
    }

    @Test
    public void longContinuedLiteral() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.UPPERCASE);

        String[] source = new String[5000];
        source[0] = "x = 'it''s *on +";
        for (int i = 1; i < source.length - 1; i++) {
            source[i] = "    it''s *on +";
        }
        source[source.length - 1] = "    end' + %trim(*blanks);";

        String[] expected = source.clone();
        expected[source.length - 1] = "    end' + %TRIM(*BLANKS);";

        assertArrayEquals(expected, format(source));
    }

    @Test
    public void operationCodeInFrontOfAsterisk() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.UPPERCASE);

        // Accepted by the compiler of IBM i 7.5
        String[] statements = { "return*on;", "if*in01;", "elseif*inlr;", "when*in01;", "when-is*on;", "dow*in01;", "dou*in01;", "eval*inlr=*on;",
            "clear*in;", "clear*nokey*all rec;", "reset*nokey*all rec;", "in*lock*dtaara;", "out*lock*dtaara;", "unlock*dtaara;",
            "test(de)*mdy *date;", "test(de)*cymd0 x;", "setll*start file;", "setgt*hival file;", "chain*loval file;", "reade*key file;",
            "reade(n)*key file;", "readpe*key file;", "delete*loval file;", "on-error*program:*file;", "on-exit*in01;", "dsply*date;",
            "snd-msg*info 'x';", "data-gen*start %data(doc) %gen(p);", "assert-t*on;" };
        for (String statement : statements) {
            String expected = statement.toUpperCase(Locale.ROOT).replace(" REC", " rec").replace(" FILE;", " file;").replace(" X;", " x;")
                .replace("(DE)", "(de)").replace("*IN01", "*in01").replace("(N)", "(n)").replace("'X'", "'x'").replace("(DOC)", "(doc)")
                .replace("(P)", "(p)");
            assertEquals(expected, format(statement)[0].trim());
        }

        assertEquals("RETURN*YEAR*size;", format("return*year*size;")[0]);

        // Assignment operators
        assertEquals("in*=2;", format("in*=2;")[0]);
        assertEquals("in**=2;", format("in**=2;")[0]);
    }

    @Test
    public void embeddedSqlStaysUnchanged() throws RpgleFormatterException {

        setStyle(KeywordCasingStyle.UPPERCASE);

        assertEquals("exec sql set :x = trim(:y);", format("exec sql set :x = trim(:y);")[0]);
    }

    @Test
    public void calculationsByIbmFormatter_leaveCasingUnchanged() throws RpgleFormatterException {

        setStyle(KeywordCasingStyle.UPPERCASE);
        formatter.getConfig().setCalculationFormatter(CalculationFormatter.IBM_FORMATTER);

        assertEquals("if %eof(f);", format("if %eof(f);", "endif;")[0]);
    }

    @Test
    public void changedTables() throws RpgleFormatterException {

        setStyle(KeywordCasingStyle.UPPER_CAMEL);

        Map<String, String> operationCodes = new HashMap<>(formatter.getConfig().getOperationCodes());
        operationCodes.put("SETLL", "SetLl");
        formatter.getConfig().setOperationCodes(operationCodes);

        Map<String, String> builtInFunctions = new HashMap<>(formatter.getConfig().getBuiltInFunctions());
        builtInFunctions.put("%MYBIF", "%MyBif");
        formatter.getConfig().setBuiltInFunctions(builtInFunctions);

        assertEquals("SetLl %MyBif(k) file;", format("setll %mybif(k) file;")[0]);
    }

    @Test
    public void specialWordsOff_leaveCasingUnchanged() throws RpgleFormatterException {

        setStyle(KeywordCasingStyle.LOWERCASE);
        formatter.getConfig().setFormatSpecialWordsOfCalculations(false);

        assertEquals("x = *HIVAL;", format("x = *HIVAL;")[0]);
    }

    @Test
    public void specialWords() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.UPPER_CAMEL);

        assertEquals("*InLr = *On;", format("*inlr = *on;")[0]);
        assertEquals("x = %SubDt(d: *Years) + *Zeros;", format("x = %subdt(d: *years) + *zeros;")[0]);
    }

    @Test
    public void specialWordsWithoutOperationCodesAndBuiltInFunctions() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.LOWERCASE);
        formatter.getConfig().setFormatOperationCodesAndBuiltInFunctions(false);

        assertEquals("RETURN %SIZE(x) > *zeros;", format("RETURN %SIZE(x) > *ZEROS;")[0]);
    }

    @Test
    public void specialWordAfterOperationCode() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.LOWERCASE);
        formatter.getConfig().setFormatOperationCodesAndBuiltInFunctions(false);

        assertEquals("RETURN *on;", format("RETURN *ON;")[0]);
        assertEquals("TEST(de) *iso date;", format("TEST(de) *ISO date;")[0]);
    }

    @Test
    public void specialWordAfterOperatorsAndSpecialWords() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.LOWERCASE);
        formatter.getConfig().setFormatOperationCodesAndBuiltInFunctions(false);

        assertEquals("IF a = *on AND NOT *inlr;", format("IF a = *ON AND NOT *INLR;")[0]);
        assertEquals("CLEAR *nokey *all ds;", format("CLEAR *NOKEY *ALL ds;")[0]);
        assertEquals("CLEAR *UNKNOWN *all ds;", format("CLEAR *UNKNOWN *ALL ds;")[0]);
        assertEquals("myProc(*omit: *null);", format("myProc(*OMIT: *NULL);")[0]);
    }

    @Test
    public void specialWordsOfOperationCodesAndBuiltInFunctions() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.LOWERCASE);

        assertEquals("snd-msg *escape 'Error' %target(*caller: 1);", format("SND-MSG *ESCAPE 'Error' %TARGET(*CALLER: 1);")[0]);
        assertEquals("days = %diff(d1: d2: *days);", format("days = %DIFF(d1: d2: *DAYS);")[0]);
        assertEquals("setll *start file;", format("SETLL *START file;")[0]);
    }

    /** The events of XML-SAX are the only special words with an underscore. */
    @Test
    public void specialWordsWithUnderscore() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.LOWERCASE);
        assertEquals("if event = *xml_start_element or event = *xml_attr_ucs2_ref;",
            format("IF event = *XML_START_ELEMENT or event = *XML_ATTR_UCS2_REF;", "ENDIF;")[0]);
        assertEquals("x = price*XML_CHARS + *XML_UNKNOWN;", format("x = price*XML_CHARS + *XML_UNKNOWN;")[0]);

        setSpecialWordsStyle(KeywordCasingStyle.UPPER_CAMEL);
        assertEquals("x = *Xml_Start_Element;", format("x = *XML_START_ELEMENT;")[0]);
    }

    @Test
    public void newBuiltInFunctionsOf2026() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.UPPER_CAMEL);

        assertEquals("i = %LookupNE('A': types);", format("i = %lookupne('A': types);")[0]);
        assertEquals("found = %TLookupNE('A': tabA: tabB);", format("found = %tlookupne('A': tabA: tabB);")[0]);
        assertEquals("x = %Info(*JobDatFmt: *Current);", format("x = %info(*jobdatfmt: *current);")[0]);
    }

    @Test
    public void multiplication_staysUnchanged() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.LOWERCASE);

        assertEquals("total = price*DATA + (a)*STATUS;", format("total = price*DATA + (a)*STATUS;")[0]);
        assertEquals("x = a**DATA * *zeros;", format("x = a**DATA * *ZEROS;")[0]);
    }

    /**
     * A special word is an operand, therefore the asterisk behind it is a
     * multiplication, with and without a blank in front of it.
     */
    @Test
    public void multiplicationBehindSpecialWord_staysUnchanged() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.LOWERCASE);

        assertEquals("total = *year*SIZE*KEY;", format("total = *YEAR*SIZE*KEY;")[0]);
        assertEquals("total = *year *SIZE *KEY;", format("total = *YEAR *SIZE *KEY;")[0]);
        assertEquals("total = *year**SIZE;", format("total = *YEAR**SIZE;")[0]);
        assertEquals("return *year *SIZE;", format("RETURN *YEAR *SIZE;")[0]);
        assertArrayEquals(new String[] { "total = *year", "        *SIZE;" }, format("total = *YEAR", "        *SIZE;"));
        assertEquals("x = *on and*inlr;", format("x = *ON and*INLR;")[0]);
    }

    @Test
    public void optionsOfOperationCodes() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.LOWERCASE);

        for (String blank : new String[] { "", " " }) {
            assertEquals("clear *nokey" + blank + "*all rec;", format("CLEAR *NOKEY" + blank + "*ALL rec;")[0]);
            assertEquals("reset(e) *nokey" + blank + "*all rec;", format("RESET(e) *NOKEY" + blank + "*ALL rec;")[0]);
            assertEquals("in *lock" + blank + "*dtaara;", format("IN *LOCK" + blank + "*DTAARA;")[0]);
            assertEquals("out *lock" + blank + "*dtaara;", format("OUT *LOCK" + blank + "*DTAARA;")[0]);
        }
        assertEquals("unlock *dtaara;", format("UNLOCK *DTAARA;")[0]);
        assertEquals("test(de) *mdy *date;", format("TEST(de) *MDY *DATE;")[0]);
        assertArrayEquals(new String[] { "test(de) *mdy", "         *date;" }, format("TEST(de) *MDY", "         *DATE;"));
        assertArrayEquals(new String[] { "clear *nokey", "      *all rec;" }, format("CLEAR *NOKEY", "      *ALL rec;"));

        // A field, that is named like an operation code
        assertEquals("in = *year *SIZE;", format("in = *YEAR *SIZE;")[0]);
    }

    /**
     * AND, OR, BY, TO and DOWNTO are operators only behind an operand. Else
     * they are names, such as the field BY in {@code by*KEY}.
     */
    @Test
    public void fieldsNamedLikeOperators_areOperands() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.LOWERCASE);

        for (String name : new String[] { "and", "or", "by", "to", "downto", "in", "BY" }) {
            assertEquals("x = " + name + "*KEY;", format("x = " + name + "*KEY;")[0]);
            assertEquals("x = a + (" + name + " *KEY);", format("x = a + (" + name + " *KEY);")[0]);
            assertEquals("x = *on and " + name + "*KEY = 1;", format("x = *ON and " + name + "*KEY = 1;")[0]);
        }
        assertEquals("for by = by*KEY to to*KEY by by*KEY;", format("FOR by = by*KEY to to*KEY by by*KEY;", "ENDFOR;")[0]);
    }

    @Test
    public void operators_areFollowedBySpecialWords() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.LOWERCASE);

        assertEquals("for i = 1 to *year by *month;", format("FOR i = 1 to *YEAR by *MONTH;", "ENDFOR;")[0]);
        assertEquals("for i = *year downto *month;", format("FOR i = *YEAR downto *MONTH;", "ENDFOR;")[0]);
        assertEquals("if *IN01 and *IN03 = *on;", format("IF *IN01 and *IN03 = *ON;", "ENDIF;")[0]);
        assertEquals("if not *inlr or not *on;", format("IF not *INLR or not *ON;", "ENDIF;")[0]);
        assertEquals("for-each b in *in;", format("FOR-EACH b in *IN;", "ENDFOR;")[0]);
        assertEquals("for-each b in*in;", format("FOR-EACH b in*IN;", "ENDFOR;")[0]);
        assertEquals("for-each in in arr;", format("FOR-EACH in in arr;", "ENDFOR;")[0]);
    }

    @Test
    public void operators_stayUnchanged() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.LOWERCASE);

        assertEquals("if a AND b OR NOT c;", format("IF a AND b OR NOT c;", "ENDIF;")[0]);
        assertEquals("for i = 1 TO n BY 2;", format("FOR i = 1 TO n BY 2;", "ENDFOR;")[0]);
        assertEquals("for i = n DOWNTO 1;", format("FOR i = n DOWNTO 1;", "ENDFOR;")[0]);
        assertEquals("for-each b IN arr;", format("FOR-EACH b IN arr;", "ENDFOR;")[0]);
        assertEquals("if a IN arr;", format("IF a IN arr;", "ENDIF;")[0]);

        setSpecialWordsStyle(KeywordCasingStyle.UPPERCASE);

        assertEquals("IF a and b or not c;", format("if a and b or not c;", "endif;")[0]);
        assertEquals("FOR i = 1 to n by 2;", format("for i = 1 to n by 2;", "endfor;")[0]);
        assertEquals("FOR i = n downto 1;", format("for i = n downto 1;", "endfor;")[0]);
        assertEquals("FOR-EACH b in arr;", format("for-each b in arr;", "endfor;")[0]);
        assertEquals("IF a in arr;", format("if a in arr;", "endif;")[0]);
    }

    /** The parts of a name, that is continued with ..., are one name. */
    @Test
    public void continuedName_isOneOperand() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.LOWERCASE);

        assertArrayEquals(new String[] { "x = VERYLONG...", "    BY*KEY;" }, format("x = VERYLONG...", "    BY*KEY;"));
        assertArrayEquals(new String[] { "x = VERYLONG... // *ON", "", "    NOT*KEY + *on;" },
            format("x = VERYLONG... // *ON", "", "    NOT*KEY + *ON;"));
        assertArrayEquals(new String[] { "x = VERY...", "    LONG...", "    AND and *on;" },
            format("x = VERY...", "    LONG...", "    AND and *ON;"));
    }

    /**
     * The name in front of the asterisk may end with $, # or @, which appear as
     * different symbols on some code pages, e.g. @ as § in CCSID 273.
     */
    @Test
    public void multiplicationBehindNationalCharacter_staysUnchanged() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.LOWERCASE);

        for (char ch : "$#@§£¥ÄÅÆÐÑÖØàİŞ".toCharArray()) {
            String statement = "total = price" + ch + "*DATA;";
            assertEquals(statement, format(statement)[0]);
        }
    }

    @Test
    public void multiplicationOnContinuedLine_staysUnchanged() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.LOWERCASE);

        // @formatter:off
        String[] result = format(
            "DCL-PROC p;",
            "total = price",
            "        *DATA;",
            "if a = *ON and",
            "   *INLR;",
            "endif;",
            "END-PROC;"
        );
        // @formatter:on

        assertEquals("          *DATA;", result[2]);
        assertEquals("  if a = *on and", result[3]);
        assertEquals("     *inlr;", result[4]);
    }

    @Test
    public void specialWordsInLiteralsAndComments_stayUnchanged() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.LOWERCASE);

        assertEquals("msg = '*ON' + *on; // *ON", format("msg = '*ON' + *ON; // *ON")[0]);
    }

    /** The separator of a format is not part of the special word. */
    @Test
    public void dateAndTimeFormatsWithSeparator() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.UPPER_CAMEL);

        for (String separator : new String[] { "0", "/", "-", ".", ",", "&", "" }) {
            assertEquals("d = %Date(x: *Cymd" + separator + ");", format("d = %date(x: *cymd" + separator + ");")[0]);
            assertEquals("Test(de) *JobRun" + separator + " x;", format("test(de) *jobrun" + separator + " x;")[0]);
        }
        assertEquals("x = %Char(t: *Iso0) + %Char(d: *LongJul0);", format("x = %char(t: *iso0) + %char(d: *longjul0);")[0]);

        // Not a format or more than one separator
        assertEquals("x = f(*all0: *iso00: *omit0: *iso1);", format("x = f(*all0: *iso00: *omit0: *iso1);")[0]);

        // A multiplication
        assertEquals("x = price*iso0;", format("x = price*iso0;")[0]);
    }

    /** All formats with all of their separators. */
    @Test
    public void allDateAndTimeFormats() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.LOWERCASE);

        String[] formats = { "*MDY", "*DMY", "*YMD", "*JUL", "*MDYY", "*DMYY", "*YYMD", "*LONGJUL", "*CMDY", "*CDMY", "*CYMD", "*ISO", "*USA", "*EUR",
            "*JIS", "*HMS", "*JOBRUN", "*LONGJOBRUN" };
        for (String format : formats) {
            for (String separator : new String[] { "", "0", "/", "-", ".", ",", "&", ":" }) {
                String word = format + separator;
                String expected = "x = %char(d: " + word.toLowerCase(Locale.ROOT) + ") + %char(*year *SIZE);";
                assertEquals(expected, format("x = %char(d: " + word + ") + %char(*YEAR *SIZE);")[0]);
                assertEquals("test(de) " + word.toLowerCase(Locale.ROOT) + " x;", format("TEST(de) " + word + " x;")[0]);
            }
        }
    }

    @Test
    public void figurativeConstantsWithLiteral() throws RpgleFormatterException {

        setSpecialWordsStyle(KeywordCasingStyle.UPPERCASE);

        assertEquals("x = *ALL'*on' + *ALLX'c1c2' + *ALLU'00c1' + *ALLG'oaai';",
            format("x = *all'*on' + *allx'c1c2' + *allu'00c1' + *allg'oaai';")[0]);
    }

    /** Accepted by the compiler of IBM i 7.5. */
    @Test
    public void operationCodeInFrontOfOperandWithoutBlank() throws RpgleFormatterException {

        setStyle(KeywordCasingStyle.UPPERCASE);

        assertEquals("IF%LEN(c)=1;", format("if%len(c)=1;")[0]);
        assertEquals("WHEN%LEN(c)=1;", format("when%len(c)=1;")[0].trim());
        assertEquals("EVAL%SUBST(c:1:1)='a';", format("eval%subst(c:1:1)='a';")[0]);
        assertEquals("SND-MSG%MSG('a':'b');", format("snd-msg%msg('a':'b');")[0]);
        assertEquals("SND-MSG'if';", format("snd-msg'if';")[0]);
        assertEquals("IF'a'='b';", format("if'a'='b';")[0]);
        assertEquals("IF+1=n;", format("if+1=n;")[0]);
        assertEquals("IF.5=n;", format("if.5=n;")[0]);
        assertEquals("IF,5=n;", format("if,5=n;")[0]);

        // Assignment operator
        assertEquals("in+=2;", format("in+=2;")[0]);
    }

    private void setSpecialWordsStyle(KeywordCasingStyle style) {
        formatter.getConfig().setFormatSpecialWordsOfCalculations(true);
        setStyle(style);
    }

    private void setStyle(KeywordCasingStyle style) {
        formatter.getConfig().setKeywordCasingStyle(style);
    }

    private String[] format(String... source) throws RpgleFormatterException {
        return formatter.format(new TextLinesInput(source), 0).toLines();
    }
}
