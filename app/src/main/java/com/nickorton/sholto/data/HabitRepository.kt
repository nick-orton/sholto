package com.nickorton.sholto.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.nickorton.sholto.habit.DEFAULT_HABIT_SLUG
import com.nickorton.sholto.habit.HabitCsvCodec
import com.nickorton.sholto.habit.HabitCsvFormatException
import com.nickorton.sholto.habit.HabitLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate

/** Current state of the user's linked habit CSV file. */
sealed interface HabitStorageState {
    /** No CSV file has been created or opened yet. */
    data object Unlinked : HabitStorageState

    /** Successfully loaded from [fileUri]. */
    data class Loaded(
        val fileUri: Uri,
        val fileName: String,
        val log: HabitLog,
        val lastSavedAtMs: Long? = null,
    ) : HabitStorageState

    /**
     * Reading or writing failed. When [isParseError] is true, the repository
     * refuses to overwrite the file so manual or agent edits aren't lost.
     */
    data class Error(
        val fileUri: Uri?,
        val fileName: String?,
        val message: String,
        val isParseError: Boolean,
    ) : HabitStorageState
}

/**
 * Reads and writes the user's habit CSV through Android's Storage Access
 * Framework (SAF), keeping a single source of truth that users and agents can
 * inspect or edit directly.
 */
class HabitRepository(
    private val context: Context,
    private val settingsRepository: SettingsRepository,
) {
    private val mutex = Mutex()
    private val _state = MutableStateFlow<HabitStorageState>(HabitStorageState.Unlinked)
    val state: StateFlow<HabitStorageState> = _state.asStateFlow()

    /** Re-reads the currently linked [uriString] (or sets [HabitStorageState.Unlinked]). */
    suspend fun loadFromUri(uriString: String?) {
        mutex.withLock {
            if (uriString.isNullOrBlank()) {
                _state.value = HabitStorageState.Unlinked
                return
            }
            val uri = Uri.parse(uriString)
            _state.value =
                readUri(uri, lastSavedAtMs = (_state.value as? HabitStorageState.Loaded)?.takeIf { it.fileUri == uri }?.lastSavedAtMs)
        }
    }

    /**
     * Persists permissions for a newly created SAF document, writes the empty
     * CSV header, saves its URI in settings, and loads it.
     */
    suspend fun createAndLink(uri: Uri) {
        takePersistablePermission(uri)
        mutex.withLock {
            val fileName = resolveDisplayName(uri)
            try {
                writeText(uri, HabitCsvCodec.encode(HabitLog()))
                settingsRepository.updateHabitSettings { it.copy(fileUri = uri.toString(), enabled = true) }
                _state.value =
                    HabitStorageState.Loaded(
                        fileUri = uri,
                        fileName = fileName,
                        log = HabitLog(),
                        lastSavedAtMs = System.currentTimeMillis(),
                    )
            } catch (e: Exception) {
                _state.value =
                    HabitStorageState.Error(
                        fileUri = uri,
                        fileName = fileName,
                        message = e.message ?: "Could not create habit file",
                        isParseError = false,
                    )
            }
        }
    }

    /** Persists permissions for an existing SAF document, links it, and reads it. */
    suspend fun openAndLink(uri: Uri) {
        takePersistablePermission(uri)
        mutex.withLock {
            val loaded = readUri(uri, lastSavedAtMs = null)
            settingsRepository.updateHabitSettings { it.copy(fileUri = uri.toString(), enabled = true) }
            _state.value = loaded
        }
    }

    /** Clears the linked file URI without deleting the user's file on disk. */
    suspend fun unlink() {
        mutex.withLock {
            settingsRepository.updateHabitSettings { it.copy(fileUri = null) }
            _state.value = HabitStorageState.Unlinked
        }
    }

    /**
     * Read-modify-write update for ([date], [habit]).
     *
     * Always re-reads from disk first so external edits aren't clobbered. If
     * the file cannot be parsed, refuses to overwrite it and emits
     * [HabitStorageState.Error].
     */
    suspend fun updateEntry(
        date: LocalDate,
        done: Boolean,
        note: String,
        habit: String = DEFAULT_HABIT_SLUG,
    ): Boolean {
        val current = _state.value
        val uri =
            when (current) {
                is HabitStorageState.Loaded -> current.fileUri
                is HabitStorageState.Error -> current.fileUri
                HabitStorageState.Unlinked -> null
            } ?: return false

        return mutex.withLock {
            val fileName = resolveDisplayName(uri)
            val reread = readUri(uri, lastSavedAtMs = null)
            if (reread !is HabitStorageState.Loaded) {
                _state.value = reread
                return@withLock false
            }
            val updated = reread.log.withEntry(date = date, done = done, note = note, habit = habit)
            try {
                writeText(uri, HabitCsvCodec.encode(updated))
                _state.value =
                    HabitStorageState.Loaded(
                        fileUri = uri,
                        fileName = fileName,
                        log = updated,
                        lastSavedAtMs = System.currentTimeMillis(),
                    )
                true
            } catch (e: Exception) {
                _state.value =
                    HabitStorageState.Error(
                        fileUri = uri,
                        fileName = fileName,
                        message = e.message ?: "Could not save habit file",
                        isParseError = false,
                    )
                false
            }
        }
    }

    private fun takePersistablePermission(uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
    }

    private suspend fun readUri(
        uri: Uri,
        lastSavedAtMs: Long?,
    ): HabitStorageState =
        withContext(Dispatchers.IO) {
            val fileName = resolveDisplayName(uri)
            try {
                val text =
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.bufferedReader(Charsets.UTF_8).readText()
                    } ?: throw IOException("File could not be opened")
                val log = HabitCsvCodec.decode(text)
                HabitStorageState.Loaded(
                    fileUri = uri,
                    fileName = fileName,
                    log = log,
                    lastSavedAtMs = lastSavedAtMs,
                )
            } catch (e: HabitCsvFormatException) {
                HabitStorageState.Error(
                    fileUri = uri,
                    fileName = fileName,
                    message = e.message ?: "Invalid CSV format",
                    isParseError = true,
                )
            } catch (e: Exception) {
                HabitStorageState.Error(
                    fileUri = uri,
                    fileName = fileName,
                    message = e.message ?: "Could not read habit file",
                    isParseError = false,
                )
            }
        }

    private suspend fun writeText(
        uri: Uri,
        text: String,
    ) = withContext(Dispatchers.IO) {
        val stream =
            context.contentResolver.openOutputStream(uri, "wt")
                ?: context.contentResolver.openOutputStream(uri, "w")
                ?: throw IOException("File is not writable")
        stream.use { out ->
            out.write(text.toByteArray(Charsets.UTF_8))
            out.flush()
        }
    }

    private fun resolveDisplayName(uri: Uri): String =
        runCatching {
            context.contentResolver
                .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else {
                        null
                    }
                }
        }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')
            ?: "sholto-habits.csv"
}
