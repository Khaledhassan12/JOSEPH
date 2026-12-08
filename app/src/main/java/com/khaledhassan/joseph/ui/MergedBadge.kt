package com.khaledhassan.joseph.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.ui.theme.JemRecColors

/**
 * The green "Merged" mark a joined recording wears, wherever its name is
 * shown: the list's row, the merge sheet's head, and the dialog that asks for
 * a name before anything is joined.
 *
 * Green because the user asked for green (2026-12-08), and the same green in
 * every theme: it says what the file IS, not what the user may do with it, so
 * it is not a container tone and does not follow the wallpaper. Filled and
 * dark-inked on light, lit and dark-inked on dark, so the word stays legible
 * at 200% text.
 *
 * The word is part of the row's text for TalkBack - no content description of
 * its own, which would read it twice.
 */
@Composable
internal fun MergedBadge(modifier: Modifier = Modifier) {
    Surface(
        color = JemRecColors.merged,
        contentColor = JemRecColors.onMerged,
        shape = RoundedCornerShape(percent = 50),
        modifier = modifier,
    ) {
        Text(
            Strings.get(R.string.mergesheets_merged_badge),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}
