package studio.app.playtest

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import studio.engine.director.DirectorMode
import studio.engine.session.TitleSession

/** Lives above the tools panel so closing the menu cannot interrupt capture or the system file picker. */
@Composable
internal fun rememberPlaytest(
    current: () -> TitleSession?,
    clock: () -> Long,
): () -> Unit {
    val context = LocalContext.current.applicationContext
    val file = remember { PlaytestFile() }
    val log = remember(file) { PlaytestLog(clock, file::append) }
    val session = current()
    LaunchedEffect(file, context) {
        withContext(Dispatchers.IO) { file.persist(context.noBackupFilesDir) }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(session, lifecycle) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> log.leave()
                    Lifecycle.Event.ON_START -> log.resume()
                    else -> Unit
                }
            }
        lifecycle.addObserver(observer)
        val attempts = session?.observeHurryAttempts(log::hurry)
        onDispose {
            attempts?.close()
            lifecycle.removeObserver(observer)
            log.end()
        }
    }
    LaunchedEffect(session) {
        if (session == null) return@LaunchedEffect
        launch { session.cues.collect { if (it.id == "proof.reject") log.rejectedProof() } }
        session.state.collect {
            if (it.director.mode != DirectorMode.PAUSED) log.observe(it.sample())
        }
    }
    return rememberExport(file)
}

@Composable
private fun rememberExport(file: PlaytestFile): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
            if (uri != null) {
                scope.launch {
                    val saved = file.export { context.contentResolver.openOutputStream(uri, "wt") }
                    val text = if (saved) "Playtest log saved" else "Could not save the playtest log"
                    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                }
            }
        }
    return remember<() -> Unit>(picker, file, context, scope) {
        {
            scope.launch {
                if (file.ready()) {
                    picker.launch("playtest.csv")
                } else {
                    Toast
                        .makeText(
                            context,
                            "No readable playtest log. Play a chapter and try again.",
                            Toast.LENGTH_SHORT,
                        ).show()
                }
            }
        }
    }
}
