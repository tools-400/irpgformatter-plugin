# iRPGFormatter – Usage

How to format sources with iRPGFormatter, its preferences, its formatting rules and its messages. For what iRPGFormatter
is for and how to install it, see [README.md](README.md).

## Formatting Sources

### Formatting in the Editor

Right-click in the LPEX editor and select **Source > iFormat**.

- Without a selection, the whole source is formatted.
- With selected lines, only these lines are formatted. A partly selected block (DCL-DS, DCL-PR, DCL-PI, DCL-PROC, DCL-ENUM)
  is expanded to the whole block and a partly selected statement to the whole statement. The selected lines are indented
  like in the whole source. But if the first line of a block or statement is not selected, this block stays, where it is,
  and its other lines are indented to match it, e.g. the sub-fields of a data structure in a source, that is formatted by
  hand. This does not apply to a block, that is indented with tabs. A block with alternative headers or ends in the branches
  of an `/IF` group is expanded to all of them, see [Conditional Compilation](#conditional-compilation).

### Formatting Several Sources

Select the sources in the **Remote Systems** view or in the **Project Explorer** and select **Source > iFormat (RPG)** in
the context menu:

- **Remote Systems**: object filters, libraries, source files and source members of type RPGLE or SQLRPGLE, IFS filters,
  folders and files with the extension RPGLE or SQLRPGLE, and the same for local files.
- **Project Explorer**: projects, folders and files with the extension RPGLE or SQLRPGLE. A project or a folder is formatted
  with all of its subfolders. The option **Format** in the same menu does not belong to iRPGFormatter: it formats other files,
  e.g. XML and JSON files.

The sources are formatted in the background. Locked members are skipped. At the end a message tells how many sources were
formatted. If sources have errors or warnings, the view **iRPGFormatter Problems** opens instead and shows the result above
them, see [Problems](#problems).

In a formatted member, unchanged lines keep their date, changed and inserted lines get the date of today. The sequence
numbers follow **Resequence lines at save** of **Remote Systems > Remote Systems LPEX Editor**: if it is on, the member is
resequenced with **Resequence start at** and **Resequence increment by**. If it is off, the lines keep their sequence
numbers and an inserted line gets the next number behind the line in front of it; only if there is no free number, the
member is resequenced.

### Keyboard Shortcut

iRPGFormatter does not assign a key. To format with a key, map a **User Key Action** to the action `iRPGFormatter.Format`:

1. Open **Window > Preferences > LPEX Editor > User Key Actions**.
2. Enter a key, e.g. `c-a-f` for Ctrl+Alt+F, and the action `iRPGFormatter.Format`.
3. Click **Set** and **Apply and Close**.

The action is not listed on the LPEX preference page **User Actions**, because iRPGFormatter adds it to each LPEX editor
itself. Your key is kept when you restart RDi.

### Format on Save

With the setting **Format on save**, a source is formatted, when you save it in the LPEX editor with **Save** or **Save All**.
It is not formatted, when RDi asks to save it while the editor is closed. Statements, that cannot be formatted, stay
unchanged. If there are errors or warnings, the view **iRPGFormatter Problems** is shown with the first problem of the source
selected; the editor keeps the focus. If a declaration block is not closed, the source is not formatted, and the message
line of the editor shows the number of errors and the line of the first one.

### Formatting by AI Agents (iAgentBridge)

The optional feature **iRPGFormatter iAgentBridge** lets AI agents like Claude Code format sources with iRPGFormatter. It
adds the tool `format_rpg` to the MCP server of the plug-in iAgentBridge, which runs in RDi. Install iAgentBridge, connect
the agent to its server as described in its usage, then install the feature and restart RDi. In Claude Code the tool is
called e.g. `mcp__rdi096__format_rpg`.

`format_rpg` formats files and saves them like **Source > iFormat (RPG)**, with the same job and the same settings: a file
of the workspace like the menu in the **Project Explorer**, a file outside of the workspace like the menu on a local file
in the **Remote Systems** view.

- A file of an open project of the workspace is formatted with the settings of its project, if the project has
  [project specific settings](#project-specific-settings), otherwise with the settings of the workspace. The file is read
  from disk first, so changes of the agent are taken into account.
- A file outside of the workspace is formatted with the settings of the workspace.
- A file, whose lines stay the same, is not written.

Argument:

| Name    | Content                                                                                                              |
| ------- | -------------------------------------------------------------------------------------------------------------------- |
| `files` | absolute paths of the files, e.g. `C:/workspaces/project/qrpglesrc/pgm.rpgle` or `/c/workspaces/project/qrpglesrc/pgm.rpgle` (Git Bash) |

The result is JSON with the location of the workspace (`workspace`) and one entry per file (`results`):

| Field      | Content                                                                                                         |
| ---------- | --------------------------------------------------------------------------------------------------------------- |
| `file`     | the path, that the agent passed                                                                                 |
| `project`  | the project of the file; missing for a file outside of the workspace                                            |
| `settings` | `project` or `workspace`: the settings, that were used                                                          |
| `status`   | `formatted`, `skipped` (e.g. not in `**FREE` format), `failed` (e.g. a declaration block is not closed) or `canceled` |
| `changed`  | `true`, if the content of the file changed                                                                      |
| `problems` | the problems of the file, each with `severity` (`ERROR`, `WARNING`, `INFORMATION`), `line` and `message`, see [Problems](#problems); a problem without line has no `line` |
| `error`    | the reason, why the file was not formatted at all; the entry has no other fields then                           |

The tool does not format a file and returns an `error` in these cases:

| Message                                                                     | Reason                                                     |
| --------------------------------------------------------------------------- | ---------------------------------------------------------- |
| `File not found.`                                                           | the path does not exist                                    |
| `The file is the local copy of a source member or of a stream file of the IFS, ...` | the file is in `RemoteSystemsTempFiles`; formatting it would not change the remote source |
| `The file has unsaved changes in an RDi editor.`                            | save or discard the changes in RDi first                   |

The result is a tool error, if a file has an `error` or the status `failed` or `canceled`. A skipped file is no error.

The problems also replace the problems of the file in the view **iRPGFormatter Problems** and its markers, like
**Source > iFormat (RPG)**. Unlike the menu, the tool shows no dialog and does not activate the view. If the formatting is
canceled in the view **Progress**, the following files of the call are not formatted and have the status `canceled`.

An editor, that shows a formatted file without unsaved changes, shows the formatted file at once, if the file belongs to
the workspace. For a file outside of the workspace, e.g. opened with **File > Open File...**, RDi asks, when the editor
is activated, whether to replace its content with the changed file; answer **Yes**.

Only stream files with the extension RPGLE or SQLRPGLE in `**FREE` format are formatted; other files are skipped with an
information message. Source members and stream files in the IFS of the IBM i cannot be formatted with the tool.

## Preferences

Open **Window > Preferences > iRPGFormatter**. This page leads to the preference page of iRPGFormatter at
**Remote Systems > Remote Systems LPEX Editor > IBM i Parsers > ILE RPG > iRPGFormatter**, next to the IBM formatter settings.

The preview on the right side of the page shows the effect of the settings immediately. Its colors follow the RDi theme.
The top of the page shows the first error of the preview source or, if there is none, its first warning.

### IBM Settings

iRPGFormatter uses some settings of RDi. They are shown read-only, together with two SQL settings, that only RDi uses: so an
[exported profile](#import--export) contains all settings of the RDi pages **Formatter** and **Free-form SQL Formatting**. The
links of the group open the RDi preference pages at
**Remote Systems > Remote Systems LPEX Editor > IBM i Parsers > ILE RPG**, where the settings are changed. The page of a
project shows the IBM settings of the project, which are changed there, see
[Project Specific Settings](#project-specific-settings).

| Setting                                              | RDi preference page      | Description                                                                                          |
| ---------------------------------------------------- | ------------------------ | ---------------------------------------------------------------------------------------------------- |
| **Start column**                                     | Formatter                | The leftmost column of the formatted source                                                          |
| **End column**                                       | Formatter                | The rightmost column of the formatted source                                                         |
| **Indentation**                                      | Formatter                | The number of blanks to indent nested levels                                                         |
| **Indent WHEN/OTHER within SELECT statement**        | Formatter                | The extra blanks of WHEN and OTHER within a SELECT group                                             |
| **Preserve relative indentation of continued lines** | Formatter                | Keep the indentation of continued lines relative to the first line instead of lining them up         |
| **Formatting**                                       | Free-form SQL Formatting | Format embedded SQL statements, see [Embedded SQL](#embedded-sql)                                    |
| **Indent**                                           | Free-form SQL Formatting | The number of blanks of each indent level of an embedded SQL statement                               |
| **New line on comma**                                | Free-form SQL Formatting | The line break at the commas of an embedded SQL statement                                            |
| **New line on AND/OR keywords**                      | Free-form SQL Formatting | The line break at AND and OR of an embedded SQL statement                                            |
| **Treat text beyond column 80 as SQL code**          | Free-form SQL Formatting | Only used by RDi: format the text beyond column 80 as SQL code instead of taking it as a comment     |
| **Use the Enhanced SQL Formatter**                   | Free-form SQL Formatting | Only used by RDi: iRPGFormatter always uses this formatter, see [Embedded SQL](#embedded-sql)        |
| **Automatic uppercasing**                            | Free-form SQL Formatting | Change the casing of embedded SQL statements                                                         |
| **Keywords and built-in functions**                  | Free-form SQL Formatting | The casing of the SQL keywords and built-in functions, if **Automatic uppercasing** is on            |
| **Identifiers**                                      | Free-form SQL Formatting | The casing of the SQL identifiers, if **Automatic uppercasing** is on                                |
| **Keyword casing style**                             | Key Behavior             | The style of **Automatic closure of control block**, used for keywords, special words and data types |

The end column `*MAX` means the length of the source lines. For a source member this is the length of its text: 100 characters,
if the source file was created with `RCDLEN(112)`, because the sequence number and the date take 12. The lines of a stream file
have no limit. If the sources of a project are copied to a source file, enter the length of its text as the end column.

### General Settings

| Setting                                    | Default          | Description                                                                                  |
| ------------------------------------------ | ---------------- | -------------------------------------------------------------------------------------------- |
| **Use const() keyword in dcl-c statements** | Off              | Wrap constant values in `const()`                                                            |
| **Put delimiter before parameter**         | Off              | Place the colon before a keyword parameter instead of after it                               |
| **Parameter spacing style**                | Before parameter | Blanks around the colon between keyword parameters                                           |
| **Align sub-fields/parameters**            | On               | Align the keywords within blocks at a common column                                          |
| **Break name on case change**              | Off              | Break long names at camelCase boundaries                                                     |
| **Break before keyword**                   | Off              | Break the line before a keyword, when its parameters don't fit                               |
| **Sort const/value to end**                | Off              | Move the `const()`/`value()` keyword to the end of the statement                             |
| **Replace dcl-pi name with \*N**           | On               | Inside a DCL-PROC, rewrite the DCL-PI name to `*N`; when off, restore the procedure name     |
| **Remove end-proc name**                   | On               | Remove the optional procedure name from END-PROC; when off, ensure it matches the DCL-PROC   |
| **Unindent compiler directives**           | On               | Force compiler directives to column 1; when off, indent them like the enclosing block        |
| **Maximum name length**                    | 60               | Maximum characters of a name or literal before it is split with `...`                        |
| **Minimum name length**                    | 10               | Minimum characters, that must remain on a line when a long name is split                     |
| **Format declarations**                    | On               | Format the control options, the declarations and the compiler directives                     |
| **Format calculations**                    | iRPGFormatter    | Select who formats the calculations, the comment lines in front of them and the embedded SQL |

**Format calculations** has these values:

| Value             | Calculations, comment lines and embedded SQL                                                                      |
| ----------------- | ----------------------------------------------------------------------------------------------------------------- |
| **Off**           | Left unchanged                                                                                                    |
| **IBM formatter** | Formatted by the IBM formatter, before iRPGFormatter formats the declarations. iRPGFormatter leaves them unchanged |
| **iRPGFormatter** | Formatted by iRPGFormatter, see [Calculations](#calculations) (default)                                           |

- If both settings are off, nothing is formatted.
- A project with [project specific settings](#project-specific-settings) cannot use the IBM formatter.
- The IBM formatter needs an editor. When you format sources in the Remote Systems view or in the Project Explorer, it does not
  run and the calculations stay unchanged.
- With **IBM formatter**, the preview shows the calculations as iRPGFormatter would format them, because the IBM formatter
  cannot run in the preview. The result is nearly always the same. It differs for inactive `/IF` branches, which the IBM
  formatter leaves unchanged, and for sources with structural errors, such as a missing `ENDIF`, which the IBM formatter does
  not format at all.
- RDi itself cannot format a source, when it is saved. With **Format on save**, **Format declarations** off and
  **Format calculations** set to **IBM formatter**, iRPGFormatter runs only the IBM formatter, when you save.

### Experimental Settings

These settings implement new formatting rules, that are still being evaluated. They are off by default and may change in
future releases.

| Setting                                                             | Default | Description                                                                                       |
| ------------------------------------------------------------------- | ------- | ------------------------------------------------------------------------------------------------- |
| **Remove empty comment lines**                                      | Off     | Replace empty `//` lines by empty lines, see [Empty Comment Lines](#empty-comment-lines)           |
| **Remove empty lines before dcl-pi**                                | Off     | Remove empty lines in front of `dcl-pi`, see [Empty Lines Before DCL-PI](#empty-lines-before-dcl-pi) |
| **Outer parentheses of conditions**                                 | Off     | Add or remove the parentheses around a condition, see [Outer Parentheses of Conditions](#outer-parentheses-of-conditions) |
| **Apply keyword casing to operation codes and built-in functions**  | Off     | See [Casing of Operation Codes and Built-in Functions](#casing-of-operation-codes-and-built-in-functions) |
| **Apply keyword casing to special words of the calculations**       | Off     | See [Casing of Special Words in Calculations](#casing-of-special-words-in-calculations)             |

### Save Actions

| Setting            | Default | Description                                         |
| ------------------ | ------- | --------------------------------------------------- |
| **Format on save** | Off     | Format a source, when it is saved in the LPEX editor |

### Word Lists

The tabs next to **Settings** contain the spelling of the words, that are formatted in the keyword casing style:

| Tab                    | Contents                                                                                      |
| ---------------------- | --------------------------------------------------------------------------------------------- |
| **Data Types**         | Data types, such as `CHAR` or `VARCHAR`                                                       |
| **Declaration Types**  | Declaration types, such as `DCL-DS`                                                           |
| **Keywords**           | Keywords of the declarations, such as `EXTPROC` or `QUALIFIED`                                |
| **Special Words**      | Special words, such as `*NOPASS`, `*OMIT` or `*ZEROS`, of the declarations and the calculations |
| **Operation Codes**    | Operation codes, such as `SETLL` or `EVAL-CORR`                                               |
| **Built-in Functions** | Built-in functions, such as `%SUBDT`                                                          |

- The default lists of iRPGFormatter correspond to the ILE RPG Reference for IBM i 7.6, including the enhancements by PTF up
  to the second half of 2026 (IBM i 7.6 TR3 and 7.5 TR9). Below each list the tab shows this level and the date, on
  which the lists were compared with the reference, e.g. *Default list: IBM i 7.6 TR3 / 7.5 TR9 (as of Dec 24, 2026)*,
  and how many words are changed and added. Words, that are not in a list, keep their spelling.
- The column **Origin** tells, where a word comes from:

  | Origin                | Word                                                                                      |
  | --------------------- | ----------------------------------------------------------------------------------------- |
  | **Original**          | A word of the default list with the spelling of iRPGFormatter                             |
  | **Original, changed** | A word of the default list with another spelling; the tooltip shows that of iRPGFormatter |
  | **Added**             | A word, that you added                                                                    |

- An original cannot be removed and its key cannot be changed, only its spelling. **Default Spelling** sets it back. A word,
  that you added, can be changed and removed. A tab, whose list differs from the default list, shows a `*`.
- The workspace and a project store only the changes of the default lists. A new version of iRPGFormatter brings its new
  words into every list. If you added a word, that a new version adds to its default list, it becomes an original and
  keeps your spelling.
- **Use Default List** replaces a list with the default list; when the page is saved, all changes of the list are removed.
  **Restore Defaults** does so for all lists and all other settings of the page.
- Up to version 2.4 a word of the default list could be removed. Such a word is formatted again, and the removal is deleted,
  when the list is saved.
- A list of the workspace, that was changed with version 2.3.0 or earlier, also contains former words and spellings of the
  default list, e.g. `*BYREF` or `Nomain`: they are shown as added or changed. **Use Default List** removes them.
- After a downgrade to version 2.4 or earlier the workspace uses the default lists of that version. A preference file
  (`.epf`) of version 2.4 or earlier changes the lists of the workspace only, until they are saved with this version. Use
  **Export...** and **Import...** of the page to share the word lists.
- The list **Special Words** is used for the declarations and, if enabled, for the calculations. A special word, that is added
  to it, is formatted in the declarations, too.
- IBM writes operation codes and built-in functions in upper case only. Their UpperCamelCase spelling, such as `SetLL` or
  `%SubDt`, is a choice of iRPGFormatter and can be changed in the lists.
- The spelling of a list is used as it is with the keyword casing style UpperCamelCase only. The other styles change the
  casing of the words themselves.

### Import / Export

The settings can be exported to and imported from XML files, e.g. to share a profile in a team.

- **Export...** saves all settings of iRPGFormatter, the IBM settings and the custom preview source to an XML file. The IBM
  settings have the names of the RDi preferences, e.g. `RPGLE.FORMATTING.length` for **Indentation**.
- Two exported files can be compared with a text compare tool, e.g. **Compare By Content** of Total Commander: each setting
  and each word has its own line, the word lists are sorted, and the same settings result in the same file, whatever the
  version of RDi is. Files of an earlier version can differ in line breaks and in the order of the word lists.
- **Import...** loads a profile and shows its settings on the page. They are saved, when you click **Apply** or
  **Apply and Close**. Settings, that are missing in the profile, e.g. in a profile of a former version, keep their current
  values; a message tells so. A profile with an invalid value, e.g. a misspelled one, is not imported; the message names
  the setting.
- The IBM settings belong to RDi. If the IBM settings of a profile differ from those of RDi, **Import...** on the
  preference page asks, whether they are written into the settings of RDi, when you click **Apply** or **Apply and Close**.
  Then they apply to the LPEX editor and the IBM formatter, too. A profile without IBM settings leaves them unchanged.

### Project Specific Settings

A project of the workspace can have settings of its own, e.g. a project of a Git repository, whose sources the team formats
the same way. Right-click the project in the **Project Explorer**, select **Properties > iRPGFormatter** and check
**Enable project specific settings**.

- All settings come from the project, never from the workspace or from RDi: the sources are formatted the same way,
  whatever settings another developer has in RDi.
- The page has the same settings and word lists as the preference page. When you enable the project specific settings, the
  project takes over the settings of the workspace and the current IBM settings of RDi once. Later changes in RDi do not
  change the project. Without project specific settings the page shows the settings of the workspace and the IBM settings
  of RDi, which then apply to the project.
- The settings of the project apply to its files, when they are formatted in the editor, on save or from the
  **Project Explorer**. **Format on save** is a setting of the project, too.
- The settings are stored in the file `.settings/de.tools400.lpex.irpgformatter.core.plugin.prefs` of the project. Commit it,
  so that the team gets the settings.
- The [IBM settings](#ibm-settings) are settings of the project, too, and are changed on its page, with the limits of
  the RDi pages. **Take Over RDi Settings** copies the current settings of RDi. The two SQL settings, that only RDi
  uses, are not part of the project. An invalid value of RDi, e.g. of an edited preference file, is replaced; the page
  names it.
- The LPEX editor itself, e.g. with **Automatic closure of control block**, uses the settings of RDi. Its text gets the
  settings of the project, when the source is formatted.
- The IBM formatter always uses the settings of RDi. **Format calculations** of a project therefore has the values **Off**
  and **iRPGFormatter** only. If the workspace or an imported profile uses the IBM formatter, iRPGFormatter formats the
  calculations of the project; a message tells so.
- The project stores only the changes of the [word lists](#word-lists), so that it gets the new entries of a later
  version of iRPGFormatter. **Use Default List** removes the changes of a list. When the project takes over the lists of
  the workspace, it gets their changes. A profile replaces the changed and the added words; an entry of the default list,
  that is missing in a profile, keeps its spelling, because the list of an earlier version does not contain the new
  entries.
- Use the same version of iRPGFormatter in the team. Each version saves the changes of the lists against its own default
  lists: a change, that equals the default spelling of the running version, is removed, and versions 2.3 and 2.4 still
  remove words, that later versions format. Colleagues with different versions may therefore format the same source
  differently.
- A project, whose settings were created with version 2.2.0, has no IBM settings. Its sources are not formatted, until you
  open the page and save it: the missing settings are shown with the values of RDi. The same applies to an invalid value,
  e.g. after a merge of the file. An invalid setting of iRPGFormatter itself is shown with its default value,
  a number out of range with the nearest limit.
- If a file belongs to several projects, because the folder of a project contains another project, the innermost project
  with project specific settings applies. A project, that only links to the file, comes last.
- The preview always is that of the workspace. **Import...** on the page of a project takes over the settings, the word
  lists and the IBM settings of a profile; **Export...** saves those of the project.
- **Restore Defaults** and unchecking **Enable project specific settings** remove the settings of the project, so that the
  settings of the workspace apply again. **Configure Workspace Settings...** opens the preference page.
- Source members and stream files of the IFS, that are opened or formatted from **Remote Systems**, and local files outside
  of the workspace are formatted with the settings of the workspace. The project **RemoteSystemsTempFiles**, that holds the
  local copies of Remote Systems, has no settings of its own.

The result still depends on:

- the version of iRPGFormatter: version 2.2.0 uses neither the IBM settings nor the word lists of a project;
- the version of RDi, if embedded SQL is formatted, see [Embedded SQL](#embedded-sql);
- the character set of the project, because the number of characters decides, where a line is split. Set it in
  **Properties > Resource** of the project, otherwise the character set of the workspace is used.

## Formatting Rules

### What Gets Formatted

| Statement type      | Examples                                             | Formatted                                    |
| ------------------- | ---------------------------------------------------- | -------------------------------------------- |
| Control options     | `ctl-opt`                                            | Yes                                          |
| Declarations        | `dcl-s`, `dcl-f`, `dcl-c`                            | Yes                                          |
| Block openers       | `dcl-ds`, `dcl-pr`, `dcl-pi`, `dcl-proc`, `dcl-enum` | Yes                                          |
| Subfields           | Fields and parameters within blocks                  | Yes                                          |
| Block closers       | `end-ds`, `end-pr`, `end-pi`, `end-proc`, `end-enum` | Yes                                          |
| Compiler directives | `/copy`, `/include`, `/if`, `/define`                | Casing and indentation                       |
| Free directive      | `**free`                                             | Casing                                       |
| Comments            | `// ...`                                             | Indentation, see [Comments](#comments)       |
| Calculations        | `if`, `for`, `return`, etc.                          | Indentation, see [Calculations](#calculations) |
| Embedded SQL        | `exec sql`                                           | Yes, see [Embedded SQL](#embedded-sql)       |
| Blank lines         | (empty lines)                                        | No                                           |

**Format declarations** controls all statements except the calculations, **Format calculations** controls the calculations,
the comment lines in front of them and the embedded SQL, see [General Settings](#general-settings).

### Keyword Casing

Keywords, data types, declaration types and special words are formatted in the keyword casing style of RDi, see
[IBM Settings](#ibm-settings):

| Style            | Example `DCL-DS` | Example `*NOPASS` | Example `Char` |
| ---------------- | ---------------- | ----------------- | -------------- |
| All Uppercase    | `DCL-DS`         | `*NOPASS`         | `CHAR`         |
| UpperCamelCase   | `Dcl-Ds`         | `*NoPass`         | `Char`         |
| First Char Upper | `Dcl-ds`         | `*Nopass`         | `Char`         |
| lowerCamelCase   | `dcl-Ds`         | `*noPass`         | `char`         |
| All Lowercase    | `dcl-ds`         | `*nopass`         | `char`         |

The separator of a date or time format, such as in `*DMY/` or `*ISO0`, and the literal of a figurative constant, such as
`*ALL'x'`, do not belong to the special word and stay as they are.

Taking the style from RDi keeps formatted code and code, that RDi completes, consistent. Optionally the operation codes and
special words of the calculations and the built-in functions are formatted in the same style, see
[Casing of Operation Codes and Built-in Functions](#casing-of-operation-codes-and-built-in-functions) and
[Casing of Special Words in Calculations](#casing-of-special-words-in-calculations).

### Indentation

- Indentation uses blanks, never tabs. The number of blanks is the IBM setting **Indentation**.
- A tab between the words of a declaration counts as a blank and is not in the formatted declaration. Tabs within literals
  and comments are kept, and so are the tabs between the words of a calculation, like the blanks there.
- Subfields and parameters within blocks (`dcl-ds`, `dcl-pr`, `dcl-pi`, `dcl-enum`) are indented one level deeper than their
  block.
- Calculations are indented by the nesting of their blocks, see [Calculations](#calculations).

```rpgle
**FREE
dcl-ds customer qualified;
  custId char(10);
  name   char(50);
end-ds;
```

### Calculations

Calculations are indented by the nesting of their blocks: `IF`, `DOW`, `DOU`, `FOR`, `FOR-EACH`, `SELECT`, `MONITOR` and
`BEGSR`. Apart from the experimental rules, their content is not changed.

- Branches, such as `ELSE`, `ELSEIF`, `WHEN`, `OTHER`, `ON-ERROR`, `ON-EXCP` and `ON-EXIT`, are placed on the level of the
  statement that starts the block.
- `WHEN` and `OTHER` get the extra blanks of the IBM setting **Indent WHEN/OTHER within SELECT statement**.
- Continued lines keep their indentation relative to the first line or are lined up one level deeper, see the IBM setting
  **Preserve relative indentation of continued lines**. Lines, whose leading blanks belong to a literal continued with `-`,
  are never moved.
- If the code of a line would exceed the end column, the statement is left unchanged and reported as an error. A comment behind
  the code is moved or wrapped instead, see [Comments](#comments).

```rpgle
**FREE
dcl-proc p;
  if a = 1;
    x = 1;
  elseif a = 2;
    x = 2;
  else;
    select;
    when b = 1;
      x = 3;
    endsl;
  endif;
end-proc;
```

### Comments

A comment line gets the indentation of the statement that follows it. Blank lines and compiler directives in between are
skipped. A comment line at the end of the source keeps the indentation of the block that encloses it.

Comments between the lines of a declaration are moved in front of the declaration and get its indentation.

#### Comments Behind the Code

A comment behind the code of a declaration or calculation stays there. If it does not fit up to the end column, it is moved
to the left, down to one blank behind the code, and, if that is not enough, continued on the lines below in the same column:

```rpgle
**FREE
// Before:
dcl-s capacityAvailable packed(15: 0); // ASP capacity available, in total and for all systems

// After, with the end column 80:
dcl-s capacityAvailable packed(15: 0); // ASP capacity available, in total and
                                       // for all systems
```

- A comment line directly below, that starts in the same column, continues the comment. It moves with the comment and is
  wrapped, if it does not fit, but the lines are never joined again. An empty comment line, `///` and `// @formatter:off` do
  not continue a comment.
- With less than 20 characters of room, the comment is put in front of the line, in a declaration in front of the whole
  declaration. So is a comment with a word, that is too long, such as a link or a separator line.
- If the comment does not fit there either, a declaration is left unchanged and reported as an error. A line of a calculation
  keeps its length.

```rpgle
**FREE
// Before:
if available > 0;
capacityInPercent = available / capacityAvailable * 100; // in percent

// After, with the end column 60:
if available > 0;
  // in percent
  capacityInPercent = available / capacityAvailable * 100;
```

This does not apply to embedded SQL. In an SQL statement, that is formatted, the SQL formatter places the comments, see
[Embedded SQL](#embedded-sql). In a statement, that is only indented, a comment, that would exceed the end column, is moved to
the left or, if there is not enough room, in front of the statement. A comment of SQL, with `--` or `/* */`, is put in front of
the first word of the SQL statement.

If an indented comment line would exceed the end column, it is left unchanged and reported as an error.

### Embedded SQL

`EXEC SQL` statements are formatted with the SQL formatter of IBM i Access Client Solutions, which RDi uses, too. They follow
the IBM settings of the page **Free-form SQL Formatting**:

| RDi setting                                      | Result                                                                                                  |
| ------------------------------------------------ | ------------------------------------------------------------------------------------------------------- |
| **Formatting** on                                | `EXEC SQL` on a line of its own, the SQL statement formatted one SQL indent deeper with the line breaks of **New line: On comma** and **On AND/OR keywords** |
| **Formatting** off, **Automatic uppercasing** on | Only the casing is changed, the lines stay as they are                                                  |
| Both off (default of RDi)                        | The statement is only indented                                                                          |

**Example (Formatting on):**

```rpgle
**FREE
exec sql
  select name,
         city
    into :name,
         :city
    from customer
    where id = :id;
```

iRPGFormatter takes the statement, as the SQL formatter returns it. If the SQL formatter cannot format a statement, for example
because of a syntax error or too little room up to the end column, or if a literal is continued on the next line, the
statement is only indented. An [information message](#problems) tells the reason.

A comment behind the semicolon stays behind the last line. If it does not fit there, a comment with `//` is put in front of
`EXEC SQL` and a comment with `--` or `/* */` in front of the first word of the SQL statement.

Differences to RDi:

- A comment in front of the first word of the SQL statement is indented like the SQL statement.
- iRPGFormatter always uses the SQL formatter of IBM i Access Client Solutions, even if **Use the Enhanced SQL Formatter** is off.

The SQL formatter belongs to RDi. RDi 9.6, 9.8 and 9.9 contain different versions of it, that format some statements
differently, e.g. RDi 9.6 breaks fewer lines. It does not format, if Java runs with the language Turkish; the statement
is only indented then.

### Subfield Alignment

When **Align sub-fields/parameters** is on (default), the keywords after the names within a block are aligned at a common
column, computed from the longest name in the block.

```rpgle
**FREE
// Align sub-fields/parameters on:
dcl-ds customer qualified;
  custId       char(10);
  customerName char(50);
end-ds;

// Align sub-fields/parameters off:
dcl-ds customer qualified;
  custId char(10);
  customerName char(50);
end-ds;
```

### Line Width and Wrapping

A statement, that exceeds the IBM setting **End column**, is wrapped: the line is broken after the last token that fits and
continues on the next line one indent level deeper.

```rpgle
**FREE
// Before:
dcl-pr myPrototype extproc('MODULE_myPrototype') opdesc;

// After:
dcl-pr myPrototype
  extproc('MODULE_myPrototype') opdesc;
```

### Name and Literal Breaking

When a single name or literal does not fit on a line:

- **Names** are broken with the ellipsis `...`. With **Break name on case change**, the break is placed at a camelCase boundary.
- **Literals** are broken with `+` (leading blanks of the next line are skipped) or `-` (leading blanks are kept).
  Character literals are broken so that nothing is lost: in front of a word, if one fits, and never in front of a blank or
  a tab or between the two quotes of an escaped quote (`''`). They are not broken in front of `//`, `/if`, `/elseif`, `/else`
  or `/endif` either, because the compiler takes a line, that starts like this, for a comment or a directive. A literal, that
  cannot be broken anywhere else, e.g. a long line of slashes, is reported as an error and stays unchanged.
  Hexadecimal literals (`x'...'`) are broken behind a whole byte, UCS-2 literals (`u'...'`) behind a whole character.
  Graphic literals (`g'...'`) are not broken.

```rpgle
**FREE
dcl-c LONG_MESSAGE 'This is a very long constant message that '+
  'continues to the next line';
```

### Parameter Spacing

The blanks around the colons between keyword parameters follow **Parameter spacing style**:

| Style            | Example              |
| ---------------- | -------------------- |
| No space         | `:*omit:`            |
| Before parameter | `: *omit:` (default) |
| After parameter  | `:*omit :`           |
| Before and after | `: *omit :`          |

### Constants

- With **Use const() keyword in dcl-c statements**, the value is wrapped in `const()`: `dcl-c MY_CONST const(42);`. When the
  setting is off (default), `const()` is removed: `dcl-c MY_CONST 42;`.
- With **Sort const/value to end**, the `const()` keyword is moved after all other keywords.

### Procedure Interface Name

Within a DCL-PROC, the name of the DCL-PI may be the procedure name or the placeholder `*N`. **Replace dcl-pi name with \*N**
selects the form:

| Setting | DCL-PI within DCL-PROC contains | Result                         |
| ------- | ------------------------------- | ------------------------------ |
| On      | a name, e.g. `myProc`           | `*N`                           |
| On      | `*N`                            | `*N`                           |
| Off     | `*N`                            | the name of the procedure      |
| Off     | a name                          | unchanged                      |

A DCL-PI outside of a DCL-PROC is never changed.

```rpgle
**FREE
dcl-proc myProc;
  dcl-pi *n;
    parm1 char(10);
  end-pi;
end-proc;
```

### End-Procedure Name

The optional name on `end-proc` follows **Remove end-proc name**:

| Setting | END-PROC contains            | Result                                  |
| ------- | ---------------------------- | --------------------------------------- |
| On      | a name                       | name removed: `end-proc;`               |
| On      | no name                      | unchanged                               |
| Off     | no name                      | the name of the procedure is inserted   |
| Off     | another name, e.g. a typo    | replaced by the name of the procedure   |
| Off     | the name of the procedure    | unchanged                               |

### Compiler Directives

Compiler directives (`/copy`, `/include`, `/if`, `/define`, `/eof` etc.) and their keywords, such as `NOT` and `DEFINED`,
get the keyword casing. Their parameters, such as names, are not changed. With **Unindent compiler directives** (default), the
directives start in column 1, otherwise they are indented like the enclosing block.

#### Conditional Compilation

Each branch of an `/IF` group starts with the blocks that are open at `/IF`, like in the compiler. If all branches end with
the same blocks, the formatter continues with them after `/ENDIF`. Therefore alternative headers of a block are formatted
correctly:

```rpgle
**FREE
/if defined(DEFINE_PROCPTR)
dcl-pr SrvPgmLayout_new ind extproc(g_pLayout_new);
/else
dcl-pr SrvPgmLayout_new ind extproc('SrvPgmLayout_new');
/endif
  i_pSuper   like(LOG4RPG_pLayout_t) const;
  io_pHandle pointer;
end-pr;
```

- If the branches end with different blocks, the formatter follows each of them. Groups, that test the same condition name
  with `DEFINED` or `NOT DEFINED`, belong together: a block can start in one group and end in another one, such as `DCL-PR`
  or `DCL-PI` in the first group and `END-PR` or `END-PI` in the second one, or have its alternative headers in the groups
  `/IF DEFINED(A)` and `/IF NOT DEFINED(A)`. A line, that all branches share, is indented like after the first branch.
- If the source cannot be compiled with each of the branches, e.g. because a block ends in one of them only, the formatter
  shows a warning, because the indentation of the following lines may be wrong. If a declaration block is not closed on the
  way through the first branches, it shows an error instead and does not format the source. It does not warn, if all branches
  of an `/IF` group with `/ELSEIF`, but without `/ELSE`, end with the same blocks.
- If the branches start a procedure with different names, the formatter does not restore the name of its `DCL-PI`, when
  **Replace dcl-pi name with \*N** is off, and of its `END-PROC`, when **Remove end-proc name** is off, but keeps the names.
- After a branch with an `/EOF` directive, the formatter continues with the other branches.
- `/IF`, `/ELSEIF`, `/ELSE` and `/ENDIF` may appear between the lines of a control option, file or data declaration or
  procedure. They split the declaration into sections, which are formatted on lines of their own. The directives are indented
  like continued lines, the sections within a branch one level deeper. If a directive is enclosed by the parameters of a
  keyword, or if the declaration contains comments as well, the declaration is left unchanged.
- The lines after an `/EOF` directive outside of an `/IF` group are ignored by the compiler and left unchanged.

### Formatter Directives

Comment lines with `@formatter:off` and `@formatter:on` exclude parts of a source from formatting:

```rpgle
**FREE
// @formatter:off
dcl-s   myVar1   char(10);     // not formatted
dcl-s   myVar2   char(20);     // not formatted
// @formatter:on
dcl-s myVar3 char(30);         // formatted
```

- The directives are not case-sensitive and may contain extra blanks, e.g. `//   @FORMATTER:OFF`.
- Without `@formatter:on`, the rest of the source stays unformatted.
- The directive lines themselves are never changed.

### Experimental Formatting Rules

These rules belong to the [Experimental Settings](#experimental-settings).

#### Empty Comment Lines

With **Remove empty comment lines**, each empty comment line `//` is replaced by an empty line, with these exceptions:

- In a comment block, that contains a separator line, such as `//---` or `//===`, or the ILEDoc delimiter `///`, the empty
  comment lines in front of it are kept, except those at the start of the block.
- Lines within an ILEDoc block (between two `///` lines) and within `@formatter:off` regions are never changed.

```rpgle
**FREE
// Before:
dcl-c MY_CONST '123';
//
// Comment block
//
//---
dcl-pr cipher extproc('_CIPHER');

// After:
dcl-c MY_CONST '123';

// Comment block
//
//---
dcl-pr cipher extproc('_CIPHER');
```

#### Empty Lines Before DCL-PI

With **Remove empty lines before dcl-pi**, empty lines and empty comment lines `//` directly in front of a `dcl-pi` are
removed, such as the gap between `dcl-proc` and `dcl-pi`:

```rpgle
**FREE
// Before:
dcl-proc f_isIfsDir;
  //
  dcl-pi *n ind;
    i_path like(ifs_path_t) const;
  end-pi;
end-proc;

// After:
dcl-proc f_isIfsDir;
  dcl-pi *n ind;
    i_path like(ifs_path_t) const;
  end-pi;
end-proc;
```

#### Outer Parentheses of Conditions

With **Outer parentheses of conditions**, the condition of `IF`, `ELSEIF`, `WHEN`, `DOW` and `DOU` is enclosed in
parentheses or freed of them:

| Setting                 | Before          | After         |
| ----------------------- | --------------- | ------------- |
| **With parentheses**    | `if a = 1;`     | `if (a = 1);` |
| **Without parentheses** | `if ((a = 1));` | `if a = 1;`   |

- Parentheses around a part of the condition, as in `if (a = 1) and (b = 2);`, are not changed.
- Continued lines, that are aligned with the condition, are shifted with it.
- A missing blank behind the operation code or its operation extender is added with the parentheses: `if%eof(file);` becomes
  `if (%eof(file));`, and `if(m)(a = 1);` becomes `if(m) a = 1;`.
- If a blank is missing in front of the parenthesis, as in `if(a = 1);`, the parentheses are not changed and a
  [warning](#problems) is reported. The compiler takes this parenthesis for an operation extender and rejects the statement.
- In rare cases the parentheses stay unchanged and nothing is reported, e.g. if a literal of the condition is continued on the
  next line.

#### Casing of Operation Codes and Built-in Functions

With **Apply keyword casing to operation codes and built-in functions**, the operation code (the first word of a calculation)
and the built-in functions of the calculations and declarations, such as `%SIZE` in `dcl-s x char(%SIZE(y));`, are formatted
in the keyword casing style, using the lists **Operation Codes** and **Built-in Functions**:

| Style            | Example `SETLL` | Example `%SUBDT` |
| ---------------- | --------------- | ---------------- |
| All Uppercase    | `SETLL`         | `%SUBDT`         |
| UpperCamelCase   | `SetLL`         | `%SubDt`         |
| First Char Upper | `Setll`         | `%Subdt`         |
| lowerCamelCase   | `setll`         | `%subDt`         |
| All Lowercase    | `setll`         | `%subdt`         |

Literals, comments, operation extenders and embedded SQL are not changed. The operators `AND`, `OR`, `NOT`, `IN`, `TO`,
`DOWNTO` and `BY` keep their spelling, too: with All Lowercase, `IF a AND b;` becomes `if a AND b;`.

#### Casing of Special Words in Calculations

With **Apply keyword casing to special words of the calculations**, the special words of the calculations are formatted in the
keyword casing style, using the list **Special Words**. Besides the figurative constants, such as `*ON` or `*ZEROS`, the list
contains the special words of the built-in functions and operation codes, such as `*DAYS` in `%DIFF(d1 : d2 : *DAYS)`,
`*START` in `SETLL *START file` or `*ESCAPE` in `SND-MSG *ESCAPE`, and the events of `XML-SAX`, such as
`*XML_START_ELEMENT`.

| Style            | Example `*INLR = *ON;` |
| ---------------- | ---------------------- |
| All Uppercase    | `*INLR = *ON;`         |
| UpperCamelCase   | `*InLr = *On;`         |
| First Char Upper | `*Inlr = *On;`         |
| lowerCamelCase   | `*inLr = *on;`         |
| All Lowercase    | `*inlr = *on;`         |

- An asterisk after an operand is a multiplication, with or without a blank between them. In `price*DAYS` and `*YEAR *SIZE`
  the names `DAYS` and `SIZE` stay as they are. Only the special words of `CLEAR`, `RESET`, `IN`, `OUT` and `TEST`
  follow each other, such as in `CLEAR *NOKEY *ALL rec;`, `IN *LOCK*DTAARA;` or `TEST(DE) *MDY *DATE;`.
- Numbered indicators, such as `*IN03`, stay as they are.
- Literals, comments and embedded SQL are not changed.

The rules for the calculations, the outer parentheses and the casing of operation codes, built-in functions and special
words, apply only, if **Format calculations** is **iRPGFormatter**. RPG ignores the casing outside of literals, therefore the
casing rules change a line only, if it differs from the original line in nothing but the casing outside of literals. The
built-in functions of the declarations are formatted, if **Format declarations** is on.

## Limitations and Messages

iRPGFormatter recognizes the statements and the blocks of a source, but it does not compile the source. Therefore:

- `/COPY` and `/INCLUDE` members are not read. If a block starts or ends in such a member, the indentation may be wrong or the
  source cannot be formatted.
- The conditions of `/IF` groups are not evaluated. If the source cannot be compiled with each of the branches of a group,
  the indentation of the following lines may be wrong. The formatter shows a warning.
- If blocks of the same type, such as two `IF`, start in `/IF` groups with different condition names and overlap, the
  formatter may confuse them. Then it shows this warning, although the source can be compiled, and in rare cases a line is
  indented one level too much or too little.
- A source with structural errors, such as a missing `ENDIF`, is indented by the blocks as they are written. A block, that
  is not closed, ends with the block that encloses it, e.g. at `END-PROC`.
- A source, whose declaration blocks, such as `DCL-DS` or `DCL-PROC`, are not closed, is not formatted, because the
  indentation of all following lines would be wrong.

### Problems

The formatter lists its errors, warnings and information messages in the view **iRPGFormatter Problems**, one line per
problem with the message, the source and the line. In the editor, the message line tells the number of problems and the
line of the first one, and the view is shown without taking the focus, with the first problem of the source selected. You
can also open it with **Window > Show View > Other... > iRPGFormatter**.

- **Errors**: A statement, that cannot be formatted, e.g. because a line would exceed the end column, stays unchanged. All
  other statements are formatted. A declaration also stays unchanged, if more than its blanks and its casing would change,
  because the formatter does not understand a part of it, such as the expression in `DIM(MAX + 1)`, which the compiler
  rejects, too.
- **Warnings**: The source is formatted, but the indentation after the reported line may be wrong, the last statement is not
  complete, or the [parentheses of a condition](#outer-parentheses-of-conditions) were not changed, because a blank is missing.
- **Source not formatted**: Each declaration block, that is not closed, is an error, e.g.
  `Error on line #196: DCL-DS SYNCIFSWRF is not closed before END-PROC of line #374.` The source stays unchanged.
- **Information messages**: A source, that is not in `**FREE` format, is skipped. An embedded SQL statement, that cannot be
  formatted, is only indented, see [Embedded SQL](#embedded-sql). This is no error of the source, so it is listed as an
  information message. If a formatted source has only information messages, the view is not shown; in the editor, the message
  line tells their number and the line of the first one.
- **Formatting several sources**: Sources, that cannot be formatted at all, e.g. because they cannot be read or are not in
  `**FREE` format, are listed without a line. The result of the formatting is shown above the problems.

The menu **Show Severity** of the view (the triangle in its title bar) shows or hides the errors, the warnings and the
information messages, e.g. the many sources in fixed format of a library. The view keeps the choice. If entries are hidden,
their number is shown above the problems.

Double-click a problem, or select it and press Enter, to open its source and go to its line. A source member or a stream
file of the IFS is opened like in the **Remote Systems** view; an offline connection is connected. An open source is
activated. The view stays open, so that you can go from problem to problem.

The line numbers of the messages refer to the source before formatting. If the statements in front of a problem got more or
less lines, the column **Line** and the double-click go to the new line. If you change the source afterwards, the lines
are no longer exact; format the source again to update them.

Formatting a source again replaces its problems, no matter whether it is formatted in the editor, on save or together with
other sources; a source without problems disappears from the view. The problems stay, when the editor is closed, and a
double-click opens the source again. Only if the source of an editor cannot be determined, its problems disappear with the
editor. **Remove** removes the selected problems, **Remove All** all of them. **Copy** copies the selected problems as
text.

#### Markers

Each problem is also a marker of the type **iRPGFormatter Problem**, if the source is a file of the workspace or a source
member or stream file, that Remote Systems downloaded into a local copy:

- The LPEX editor shows the errors, warnings and information messages with a line in its ruler; hover over the icon to see
  the message. The icon moves with the line, when you insert or delete lines above it.
- The **Problems** view lists the markers, too. A member or a stream file of the IFS has its markers at its local copy, so
  the Problems view shows the path of the copy in `RemoteSystemsTempFiles`, e.g. `SYNCIFS_23.SQLRPGLE` for the member
  `SYNCIFS#`. A double-click opens the member like in Remote Systems.
- The markers follow the view: formatting again, **Remove** and **Remove All** replace or remove them. Like the view, they
  are not kept, when RDi is closed.
- Files outside of the workspace and stream files of the IFS, that were formatted together with other sources, have no
  markers, because they have no file in the workspace. The view lists their problems all the same.

If a source cannot be formatted at all in the editor for another reason, e.g. because it cannot be read, a dialog shows the
reason.
