/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials 
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter;

import org.eclipse.osgi.util.NLS;

public class Messages extends NLS {
    private static final String BUNDLE_NAME = "de.tools400.lpex.irpgformatter.messages"; //$NON-NLS-1$

    public static String E_R_R_O_R;

    public static String Label_Enter_the_keyword_key_and_its_canonical_value;
    public static String Label_The_key_will_be_converted_to_uppercase_automatically;
    public static String Label_IBM_Settings;
    public static String Label_IBM_Formatter_Settings_Help;
    public static String Label_IBM_SQL_Formatting_Settings_Help;
    public static String Label_iRPGFormatter_settings_are_located_beside_IBM_settings;
    public static String Label_IBM_Key_Behavior_Settings_Help;
    public static String Label_IBM_Settings_Indent;
    public static String Label_IBM_Settings_Start_column;
    public static String Label_IBM_Settings_End_column;
    public static String Label_IBM_Settings_Select_indent;
    public static String Label_IBM_Settings_Preserve_relative_indent;
    public static String Label_IBM_Settings_SQL_Formatting;
    public static String Label_IBM_Settings_SQL_Uppercasing;
    public static String Label_General_Settings;
    public static String Label_Keyword_casing_style;
    public static String Label_Use_const_keyword;
    public static String Label_Put_delimiter_before_parameter;
    public static String Label_Parameter_spacing_style;
    public static String Label_Align_Sub_Fields;
    public static String Label_Break_on_case_change;
    public static String Label_Break_before_keyword;
    public static String Label_Sort_const_value_to_end;
    public static String Label_Replace_pi_name;
    public static String Label_Remove_end_proc_name;
    public static String Label_Unindent_compiler_directives;
    public static String Label_Max_name_length;
    public static String Label_Min_name_length;
    public static String Label_Format_declarations;
    public static String Label_Format_calculations;
    public static String Label_Calculation_formatter_Off;
    public static String Label_Calculation_formatter_IBM_formatter;
    public static String Label_Calculation_formatter_iRPGFormatter;
    public static String Label_Condition_parentheses;
    public static String Label_Condition_parentheses_Off;
    public static String Label_Condition_parentheses_With_parentheses;
    public static String Label_Condition_parentheses_Without_parentheses;
    public static String Label_Format_operation_codes_and_built_in_functions;
    public static String Label_Format_special_words_of_calculations;
    public static String Label_Save_Actions;
    public static String Label_Format_on_save;
    public static String Label_Experimental_Settings;
    public static String Label_Remove_empty_comment_lines;
    public static String Label_Remove_empty_lines_before_dcl_pi;
    public static String Label_Settings;
    public static String Label_Data_Types;
    public static String Label_Declaration_Types;
    public static String Label_Keywords;
    public static String Label_Special_Words;
    public static String Label_Operation_Codes;
    public static String Label_Built_in_Functions;
    public static String Title_Add_Operation_Code;
    public static String Title_Change_Operation_Code;
    public static String Title_Duplicate_Operation_Code;
    public static String Title_Add_Built_in_Function;
    public static String Title_Change_Built_in_Function;
    public static String Title_Duplicate_Built_in_Function;
    public static String Label_Add;
    public static String Label_Change;
    public static String Label_Remove;
    public static String Label_Key;
    public static String Label_Value;
    public static String Label_For_example_A;

    public static String Label_All_Uppercase;
    public static String Label_UpperCamelCase;
    public static String Label_First_Char_Uppercase;
    public static String Label_lowerCamelCase;
    public static String Label_All_lowercase;

    public static String Label_No_space_parameter;
    public static String Label_Before_parameter;
    public static String Label_After_parameter;
    public static String Label_Before_after_parameter;

    public static String Title_Add_Data_Type;
    public static String Title_Change_Data_Type;
    public static String Title_Duplicate_Data_Type;
    public static String Title_Add_Declaration_Type;
    public static String Title_Change_Declaration_Type;
    public static String Title_Duplicate_Declaration_Type;
    public static String Title_Add_Keyword;
    public static String Title_Change_Keyword;
    public static String Title_Duplicate_Keyword;
    public static String Title_Add_Special_Word;
    public static String Title_Change_Special_Word;
    public static String Title_Duplicate_Special_Word;

    public static String ColumnLabel_Key_read_only;
    public static String ColumnLabel_Value_editable;

    public static String Label_Preview;
    public static String Label_Preview_Edit;
    public static String Label_View_Edit_raw_code;
    public static String Label_Custom_preview_contents;
    public static String Label_Show_whitespaces;
    public static String Label_Preview_line_width;

    public static String Tooltip_IBM_Settings_Start_column;
    public static String Tooltip_IBM_Settings_End_column;
    public static String Tooltip_IBM_Settings_Indent;
    public static String Tooltip_IBM_Settings_Select_indent;
    public static String Tooltip_IBM_Settings_Preserve_relative_indent;
    public static String Tooltip_IBM_Settings_SQL_Formatting;
    public static String Tooltip_IBM_Settings_SQL_Uppercasing;
    public static String Tooltip_Keyword_casing_style;

    public static String Tooltip_Use_const_keyword;
    public static String Tooltip_Put_delimiter_before_parameter;
    public static String Tooltip_Parameter_spacing_style;
    public static String Tooltip_Align_Sub_Fields;
    public static String Tooltip_Break_on_case_change;
    public static String Tooltip_Break_before_keyword;
    public static String Tooltip_Sort_const_value_to_end;
    public static String Tooltip_Replace_pi_name;
    public static String Tooltip_Remove_end_proc_name;
    public static String Tooltip_Unindent_compiler_directives;
    public static String Tooltip_Max_name_length;
    public static String Tooltip_Min_name_length;
    public static String Tooltip_Format_declarations;
    public static String Tooltip_Format_calculations;
    public static String Tooltip_Condition_parentheses;
    public static String Tooltip_Format_operation_codes_and_built_in_functions;
    public static String Tooltip_Format_special_words_of_calculations;
    public static String Tooltip_Format_on_save;
    public static String Tooltip_Remove_empty_comment_lines;
    public static String Tooltip_Remove_empty_lines_before_dcl_pi;
    public static String Tooltip_View_Edit_raw_code;
    public static String Tooltip_Custom_preview_contents;
    public static String Tooltip_Show_whitespaces;
    public static String Tooltip_Preview_line_width;
    public static String Tooltip_Reset_preview_line_width;

    public static String MenuItem_SubMenu_iRPGFormatter;
    public static String MenuItem_Format;
    public static String MenuItem_Select_All;
    public static String MenuItem_Copy;

    public static String Message_Source_formatted_successfully;
    public static String Message_Source_Lines_A_B_formatted_successfully;
    public static String Message_No_formatting_applied;

    public static String Error_Format_failed_A;
    public static String Error_Failed_reading_file_A_B;
    public static String Error_Failed_writing_file_A_B;
    public static String Error_Unexpected_error_A;
    public static String Error_Unsupported_source_type_A;
    public static String Error_Not_free_format;
    public static String Error_Key_is_required;
    public static String Error_Value_is_required;
    public static String Error_The_value_may_differ_from_the_key_only_in_casing;
    public static String Error_Keyword_parameters_must_start_with_A;
    public static String Error_Built_in_functions_must_start_with_A;
    public static String Error_An_operation_code_with_key_A_already_exists;
    public static String Error_A_built_in_function_with_key_A_already_exists;
    public static String Error_A_data_type_with_key_A_already_exists;
    public static String Error_A_declaration_type_with_key_A_already_exists;
    public static String Error_A_keyword_with_key_A_already_exists;
    public static String Error_A_special_word_with_key_A_already_exists;
    public static String Error_No_valid_entries_found;
    public static String Error_Error_on_line_A_Unexpected_error_B;
    public static String Error_Error_on_line_A_Incomplete_statement;
    public static String Error_Error_on_line_A_Cannot_add_line_segment_Line_is_already_complete;
    public static String Error_Error_on_line_A_Line_too_small_for_value_A;
    public static String Error_Error_on_line_A_Token_of_type_B_not_found;
    public static String Error_Error_on_line_A_Unexpected_token_of_type_B;
    public static String Error_Error_on_line_A_Unexpected_statement_of_type_B;
    public static String Error_Error_on_line_A_Formatting_would_change_the_statement;
    public static String Error_Error_on_line_A_B_is_not_closed_before_C_of_line_D;
    public static String Error_Error_on_line_A_B_is_not_closed_by_C;
    public static String ColumnLabel_Message;
    public static String ColumnLabel_Source;
    public static String ColumnLabel_Line;
    public static String Action_Go_to;
    public static String Action_Remove;
    public static String Action_Remove_all;
    public static String MenuItem_Show_Severity;
    public static String Severity_Error;
    public static String Severity_Warning;
    public static String Severity_Information;
    public static String Label_N_entries_hidden;
    public static String Error_Source_formatted_N_errors_first_on_line_A;
    public static String Warning_Source_formatted_N_warnings_first_on_line_A;
    public static String Message_Source_formatted_N_informations_first_on_line_A;
    public static String Error_Could_not_open_A_B;
    public static String Error_Connection_A_not_found;
    public static String Error_Source_not_formatted_N_errors_first_on_line_A;
    public static String Warning_Warning_on_line_A_Branches_of_IF_group_of_line_B_end_in_different_blocks;
    public static String Warning_Warning_on_line_A_Statement_not_complete_not_formatted;
    public static String Warning_Warning_on_line_A_Parentheses_not_changed_Blank_missing_behind_B;
    public static String Information_Information_on_line_A_SQL_only_indented_Literal_is_continued;
    public static String Information_Information_on_line_A_SQL_only_indented_Line_too_short;
    public static String Information_Information_on_line_A_SQL_only_indented_Not_understood;
    public static String Information_Information_on_line_A_SQL_only_indented_SQL_formatter_not_installed;

    public static String Label_Export;
    public static String Label_Import;
    public static String Label_XML_Files;
    public static String Title_Export_Profile;
    public static String Title_Import_Profile;
    public static String Tooltip_Export;
    public static String Tooltip_Import;
    public static String Error_Export_failed_A;
    public static String Error_Import_failed_A;
    public static String Error_Invalid_profile_format_A;
    public static String Error_The_file_contains_no_iRPGFormatter_profile;
    public static String Info_Profile_does_not_contain_all_settings;

    public static String Job_Formatting_stream_files;
    public static String Job_Formatting_remote_stream_files;
    public static String Job_Formatting_remote_source_members;
    public static String Job_Formatting;

    public static String SubTask_Checking_availability;
    public static String SubTask_Reading;
    public static String SubTask_Formatting;
    public static String SubTask_Writing;
    public static String SubTask_Resolving_selection;

    public static String I_N_F_O_R_M_A_T_I_O_N;

    public static String Info_Finished_formatting_stream_files_A;
    public static String Info_Finished_formatting_source_members_A;
    public static String Error_A_formatted_B_errors;
    public static String Error_A_members_formatted_B_errors;
    public static String Error_File_is_locked_A;

    public static String Error_A_members_formatted_with_statement_errors_B;
    public static String Error_A_files_formatted_with_statement_errors_B;

    public static String Error_A_members_formatted_B_failed_C_with_statement_errors;
    public static String Error_A_files_formatted_B_failed_C_with_statement_errors;

    public static String Question_Connection_A_is_offline_connect;
    public static String Title_Connection_offline;
    public static String Error_Download_failed_A;

    public static String Error_Mixed_selection_not_supported;

    public static String Label_Enable_project_specific_settings;
    public static String Tooltip_Enable_project_specific_settings;
    public static String Label_Configure_workspace_settings;
    public static String Label_Workspace_settings_of_project;
    public static String Info_Project_cannot_use_IBM_formatter;
    public static String Error_Project_settings_incomplete_A;
    public static String Label_Use_default_list;
    public static String Tooltip_Use_default_list;
    public static String Label_Default_spelling;
    public static String Tooltip_Default_spelling;
    public static String ColumnLabel_Origin;
    public static String Label_Origin_original;
    public static String Label_Origin_changed;
    public static String Label_Origin_added;
    public static String Tooltip_Spelling_of_iRPGFormatter_A;
    public static String Label_Default_list_A_as_of_B_C_changed_D_added;
    public static String Label_Only_the_spelling_of_a_word_of_the_default_list_can_be_changed;
    public static String Error_Project_settings_not_saved_A;

    public static String Label_IBM_Settings_SQL_Indent;
    public static String Tooltip_IBM_Settings_SQL_Indent;
    public static String Label_IBM_Settings_SQL_Break_on_comma;
    public static String Tooltip_IBM_Settings_SQL_Break_on_comma;
    public static String Label_IBM_Settings_SQL_Break_on_and_or;
    public static String Tooltip_IBM_Settings_SQL_Break_on_and_or;
    public static String Label_IBM_Settings_SQL_Beyond_column_80;
    public static String Tooltip_IBM_Settings_SQL_Beyond_column_80;
    public static String Label_IBM_Settings_SQL_Enhanced_formatter;
    public static String Tooltip_IBM_Settings_SQL_Enhanced_formatter;
    public static String Label_IBM_Settings_SQL_Keyword_casing;
    public static String Tooltip_IBM_Settings_SQL_Keyword_casing;
    public static String Label_IBM_Settings_SQL_Identifier_casing;
    public static String Tooltip_IBM_Settings_SQL_Identifier_casing;
    public static String Label_SQL_break_style_After;
    public static String Label_SQL_break_style_Before;
    public static String Label_SQL_break_style_End_of_line;
    public static String Label_SQL_casing_style_Uppercase;
    public static String Label_SQL_casing_style_Lowercase;
    public static String Label_SQL_casing_style_Initial_character;
    public static String Label_SQL_casing_style_Ignore;
    public static String Label_Take_over_RDi_settings;
    public static String Tooltip_Take_over_RDi_settings;
    public static String Label_IBM_settings_of_project_incomplete;
    public static String Label_Invalid_IBM_settings_of_RDi_replaced_A;
    public static String Label_IBM_Formatter_Settings_of_project;
    public static String Label_IBM_SQL_Formatting_Settings_of_project;
    public static String Label_IBM_Key_Behavior_Settings_of_project;
    public static String Tooltip_IBM_Settings_End_column_of_project;
    public static String Error_Invalid_end_column_A;
    public static String Label_IBM_settings_are_applied_to_RDi;
    public static String Question_Apply_IBM_settings_of_profile_to_RDi_A;
    public static String Error_IBM_settings_not_saved_A;
    public static String Error_Invalid_value_A_of_IBM_setting_B;
    public static String Error_Invalid_value_A_of_setting_B;
    public static String Label_IBM_setting_of_SQL_A;

    static {
        // initialize resource bundle
        NLS.initializeMessages(BUNDLE_NAME, Messages.class);
    }

    private Messages() {
    }
}
