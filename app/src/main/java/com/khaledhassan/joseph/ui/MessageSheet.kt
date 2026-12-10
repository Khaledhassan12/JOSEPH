package com.khaledhassan.joseph.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.khaledhassan.joseph.R

/** The sheet itself: for the tests that must find it - or find it absent
 *  while the app is locked. */
internal const val MESSAGE_SHEET = "message-sheet"

/**
 * A message from the developer, open in the app: its words in the language the
 * app is set to, and the picture that came with them.
 *
 * THE SAME MESSAGE THE SHADE SHOWED. The notice holds a line of it and, pulled
 * open, its picture; a tap brings the whole of it here, where the picture is
 * drawn at the size it was meant to be seen. The words and the picture are the
 * copy the last look kept (AnnouncementCheck, AnnouncementImages), so the sheet
 * opens with no network at all.
 *
 * [MessageUi] is what the app knows when the sheet is opened: the message's
 * words already picked out of its two languages, and the file the picture was
 * kept in. The sheet decodes that file itself, so a message without a picture,
 * or one whose picture was never kept, is a sheet with words and nothing
 * missing.
 */
data class MessageUi(
    val title: String,
    val body: String,
    val imagePath: String? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MessageSheet(state: UiState, vm: MainViewModel) {
    val message = state.message ?: return
    val picture = remember(message.imagePath) {
        message.imagePath
            ?.let { path -> runCatching { BitmapFactory.decodeFile(path) }.getOrNull() }
            ?.asImageBitmap()
    }
    ModalBottomSheet(
        onDismissRequest = vm::closeMessage,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        val scroll = rememberScrollState()
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .testTag(MESSAGE_SHEET)
                .scrollEdges(scroll, colour = MaterialTheme.colorScheme.surfaceContainerLow)
                .verticalScroll(scroll)
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        ) {
            Text(message.title, style = MaterialTheme.typography.titleLarge)
            if (picture != null) {
                Image(
                    bitmap = picture,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .padding(top = 16.dp)
                        .clip(RoundedCornerShape(16.dp)),
                    contentScale = ContentScale.Fit,
                )
            }
            Text(
                message.body,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 16.dp),
            )
            TextButton(
                onClick = vm::closeMessage,
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(top = 8.dp),
            ) {
                Text(stringResource(R.string.message_close))
            }
        }
    }
}
