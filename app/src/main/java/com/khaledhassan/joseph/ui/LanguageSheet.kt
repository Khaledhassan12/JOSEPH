package com.khaledhassan.joseph.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.AppLanguage
import com.khaledhassan.joseph.language.Language

/** The name of [language] as its own speakers write it, so it can be found
 *  in a language the reader cannot read. */
@Composable
internal fun languageName(language: AppLanguage): String = when (language) {
    AppLanguage.SYSTEM -> stringResource(R.string.language_system)
    AppLanguage.ENGLISH -> stringResource(R.string.language_name)
    AppLanguage.ARABIC -> stringResource(R.string.language_arabic)
}

/**
 * Settings' choice of language, as a sheet from the bottom: half the screen
 * to begin with, and a drag upward takes it to the full height. It closes on
 * a choice, and the window is made again so every word is drawn in the new
 * language at once.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LanguageSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val current = remember { Language.choice(context) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false),
    ) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 24.dp)) {
            Text(
                stringResource(R.string.language_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
            )
            Column(Modifier.selectableGroup()) {
                AppLanguage.entries.forEach { language ->
                    val name = languageName(language)
                    SettingsRow(
                        title = name,
                        summary = if (language == AppLanguage.SYSTEM) stringResource(R.string.language_system_detail) else null,
                        modifier = Modifier.selectable(
                            selected = language == current,
                            role = Role.RadioButton,
                            onClick = {
                                if (language != current) {
                                    Language.set(context, language)
                                    context.findActivity()?.recreate()
                                }
                                onDismiss()
                            },
                        ),
                        trailing = { RadioButton(selected = language == current, onClick = null) },
                    )
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
