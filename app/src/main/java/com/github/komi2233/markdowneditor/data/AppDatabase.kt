package com.github.komi2233.markdowneditor.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(entities = [Note::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "note_database"
                )
                .addCallback(AppDatabaseCallback(context))
                .build()
                INSTANCE = instance
                instance
            }
        }

        private class AppDatabaseCallback(
            private val context: Context
        ) : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                INSTANCE?.let { database ->
                    CoroutineScope(Dispatchers.IO).launch {
                        populateDatabase(database.noteDao())
                    }
                }
            }

            suspend fun populateDatabase(noteDao: NoteDao) {
                val sampleNote = Note(
                    title = "Welcome to Markdown Editor!",
                    content = """
                        # Getting Started
                        
                        This is a sample note to help you explore the features of this editor.
                        
                        ## Features
                        - **Live Preview**: Toggle between edit and preview mode using the eye icon.
                        - **Markdown Support**: Use standard Markdown syntax.
                        - **Auto-save**: Your notes are saved when you click the Save button.
                        
                        ## Examples
                        
                        ### Lists
                        1. First item
                        2. Second item
                        3. Third item
                        
                        ### Code
                        ```kotlin
                        fun helloWorld() {
                            println("Hello, Markdown!")
                        }
                        ```
                        
                        ### Quote
                        > "Markdown is a text-to-HTML conversion tool for web writers." - John Gruber
                        
                        Enjoy writing!
                    """.trimIndent(),
                    timestamp = System.currentTimeMillis()
                )
                noteDao.insertNote(sampleNote)
            }
        }
    }
}
