package com.github.komi2233.markdowneditor

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.github.komi2233.markdowneditor.data.AppDatabase
import com.github.komi2233.markdowneditor.data.Note
import com.github.komi2233.markdowneditor.data.NoteRepository
import com.github.komi2233.markdowneditor.ui.MarkdownEditorScreen
import com.github.komi2233.markdowneditor.ui.NoteViewModel
import com.github.komi2233.markdowneditor.ui.NoteViewModelFactory

class MainActivity : ComponentActivity() {
    private val database by lazy { AppDatabase.getDatabase(this) }
    private val repository by lazy { NoteRepository(database.noteDao()) }
    private val viewModel: NoteViewModel by viewModels {
        NoteViewModelFactory(repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        setContent {
            val exportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) { result ->
                if (result.resultCode == RESULT_OK) {
                    val uri = result.data?.data
                    if (uri != null) {
                        contentResolver.openOutputStream(uri)?.use { outputStream ->
                            outputStream.write(viewModel.currentNoteToExport?.content?.toByteArray() ?: "".toByteArray())
                            Toast.makeText(this, "Note exported successfully", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }

            MaterialTheme {
                Surface {
                    MarkdownEditorScreen(
                        viewModel = viewModel,
                        onExportRequest = { note ->
                            viewModel.currentNoteToExport = note
                            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                                addCategory(Intent.CATEGORY_OPENABLE)
                                type = "text/markdown"
                                putExtra(Intent.EXTRA_TITLE, "${note.title}.md")
                            }
                            exportLauncher.launch(intent)
                        }
                    )
                }
            }
        }
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val uri = intent.data
            if (uri != null) {
                importNoteFromUri(uri)
            }
        }
    }

    private fun importNoteFromUri(uri: Uri) {
        try {
            contentResolver.openInputStream(uri)?.use { inputStream ->
                val content = inputStream.bufferedReader().use { it.readText() }
                var fileName = "Imported Note"
                
                contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex != -1 && cursor.moveToFirst()) {
                        fileName = cursor.getString(nameIndex).removeSuffix(".md")
                    }
                }
                
                val newNote = Note(title = fileName, content = content)
                viewModel.insert(newNote)
                Toast.makeText(this, "Imported: $fileName", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Failed to import note", Toast.LENGTH_SHORT).show()
        }
    }
}
