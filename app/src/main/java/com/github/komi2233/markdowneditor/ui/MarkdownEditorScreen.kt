package com.github.komi2233.markdowneditor.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.komi2233.markdowneditor.data.Note
import dev.jeziellago.compose.markdowntext.MarkdownText

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun MarkdownEditorScreen(
    viewModel: NoteViewModel,
    onExportRequest: (Note) -> Unit
) {
    var selectedNote by remember { mutableStateOf<Note?>(null) }
    var isEditing by remember { mutableStateOf(false) }
    val notes by viewModel.filteredNotes.observeAsState(initial = emptyList())
    val searchQuery by viewModel.searchQuery.collectAsState()
    
    // 多選択用の状態
    var selectedNoteIds by remember { mutableStateOf(setOf<Int>()) }
    var isSelectionMode by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }

    // システムの戻るボタンの制御
    BackHandler(enabled = isEditing || isSelectionMode) {
        if (isEditing) {
            isEditing = false
            selectedNote = null
        } else if (isSelectionMode) {
            isSelectionMode = false
            selectedNoteIds = emptySet()
        }
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text(if (selectedNoteIds.size > 1) "Delete Notes" else "Delete Note") },
            text = { Text("Are you sure you want to delete ${if (selectedNoteIds.size > 1) "${selectedNoteIds.size} notes" else "this note"}?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        notes.filter { it.id in selectedNoteIds }.forEach {
                            viewModel.delete(it)
                        }
                        selectedNoteIds = emptySet()
                        isSelectionMode = false
                        showDeleteConfirmation = false
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (isEditing) {
                        Text("Edit Note")
                    } else if (isSelectionMode) {
                        Text("${selectedNoteIds.size} selected")
                    } else {
                        TextField(
                            value = searchQuery,
                            onValueChange = { viewModel.setSearchQuery(it) },
                            placeholder = { Text("Search notes...") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                                unfocusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                                disabledContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                            ),
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear")
                                    }
                                }
                            },
                            singleLine = true
                        )
                    }
                },
                navigationIcon = {
                    if (isEditing) {
                        IconButton(onClick = { isEditing = false; selectedNote = null }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                        }
                    } else if (isSelectionMode) {
                        IconButton(onClick = { 
                            isSelectionMode = false
                            selectedNoteIds = emptySet()
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel selection")
                        }
                    }
                },
                actions = {
                    if (isSelectionMode) {
                        IconButton(onClick = { showDeleteConfirmation = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete selected")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (!isEditing && !isSelectionMode) {
                FloatingActionButton(onClick = {
                    selectedNote = Note(title = "", content = "")
                    isEditing = true
                }) {
                    Icon(Icons.Default.Add, contentDescription = "Add Note")
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            if (isEditing && selectedNote != null) {
                EditorView(
                    note = selectedNote!!,
                    onSave = { updatedNote ->
                        viewModel.insert(updatedNote)
                        isEditing = false
                        selectedNote = null
                    },
                    onDelete = { note ->
                        selectedNoteIds = setOf(note.id)
                        showDeleteConfirmation = true
                    },
                    onExport = { noteToExport ->
                        onExportRequest(noteToExport)
                    }
                )
            } else {
                NoteListView(
                    notes = notes,
                    selectedNoteIds = selectedNoteIds,
                    isSelectionMode = isSelectionMode,
                    onNoteClick = { note ->
                        if (isSelectionMode) {
                            selectedNoteIds = if (selectedNoteIds.contains(note.id)) {
                                selectedNoteIds - note.id
                            } else {
                                selectedNoteIds + note.id
                            }
                            if (selectedNoteIds.isEmpty()) isSelectionMode = false
                        } else {
                            selectedNote = note
                            isEditing = true
                        }
                    },
                    onNoteLongClick = { note ->
                        if (!isSelectionMode) {
                            isSelectionMode = true
                            selectedNoteIds = setOf(note.id)
                        }
                    }
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun NoteListView(
    notes: List<Note>,
    selectedNoteIds: Set<Int>,
    isSelectionMode: Boolean,
    onNoteClick: (Note) -> Unit,
    onNoteLongClick: (Note) -> Unit
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(notes) { note ->
            val isSelected = selectedNoteIds.contains(note.id)
            ListItem(
                headlineContent = { Text(note.title) },
                supportingContent = { Text(note.content.take(minOf(note.content.length, 50)), maxLines = 1) },
                leadingContent = if (isSelectionMode) {
                    {
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = { onNoteClick(note) }
                        )
                    }
                } else null,
                modifier = Modifier
                    .combinedClickable(
                        onClick = { onNoteClick(note) },
                        onLongClick = { onNoteLongClick(note) }
                    ),
                colors = if (isSelected) {
                    ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                } else {
                    ListItemDefaults.colors()
                }
            )
            Divider()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorView(
    note: Note,
    onSave: (Note) -> Unit,
    onDelete: (Note) -> Unit,
    onExport: (Note) -> Unit
) {
    var title by remember { mutableStateOf(note.title) }
    var content by remember { mutableStateOf(note.content) }
    var isPreviewMode by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(onClick = { isPreviewMode = !isPreviewMode }) {
                Icon(
                    imageVector = Icons.Default.Visibility,
                    contentDescription = if (isPreviewMode) "Edit" else "Preview",
                    tint = if (isPreviewMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            }
        }
        
        Spacer(modifier = Modifier.height(8.dp))

        if (isPreviewMode) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                ) {
                    MarkdownText(markdown = content)
                }
            }
        } else {
            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                label = { Text("Markdown Content") },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (note.id != 0) {
                TextButton(onClick = { onExport(note.copy(title = title, content = content)) }) {
                    Text("Export")
                }
                Spacer(modifier = Modifier.width(8.dp))
                TextButton(onClick = { onDelete(note) }) {
                    Text("Delete")
                }
                Spacer(modifier = Modifier.width(8.dp))
            }
            Button(
                onClick = {
                    if (title.isNotBlank() && content.isNotBlank()) {
                        onSave(note.copy(title = title, content = content, timestamp = System.currentTimeMillis()))
                    }
                }
            ) {
                Text("Save")
            }
        }
    }
}
