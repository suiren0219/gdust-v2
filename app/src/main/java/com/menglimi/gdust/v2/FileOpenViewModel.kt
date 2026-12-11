package com.menglimi.gdust.v2

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.menglimi.gdust.v2.data.IncomingFile
import com.menglimi.gdust.v2.data.readIncomingFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class FileOpenState(
    val loading: Boolean = false,
    val file: IncomingFile? = null,
    val error: String? = null,
)

internal fun incomingFileUri(intent: Intent?): Uri? {
    if (intent == null || intent.action !in setOf(Intent.ACTION_VIEW, Intent.ACTION_SEND)) return null
    val uris = buildList {
        if (intent?.action == Intent.ACTION_VIEW) intent.data?.let(::add)
        if (intent?.action == Intent.ACTION_SEND) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)?.let(::add)
        intent?.clipData?.let { clip ->
            for (index in 0 until clip.itemCount) clip.getItemAt(index).uri?.let(::add)
        }
    }.distinct()
    require(uris.size <= 1) { "请每次打开一个文件" }
    return uris.singleOrNull()?.also { require(it.scheme == "content") { "请通过文件管理器的共享文件入口重新打开" } }
}

/** 文件只在本机读取；配置重建保留预览，进程恢复时重新核对读取权限。 */
internal class FileOpenViewModel(application: Application, private val savedState: SavedStateHandle) : AndroidViewModel(application) {
    private val mutableState = MutableStateFlow(FileOpenState())
    val state = mutableState.asStateFlow()
    private var readJob: Job? = null

    init {
        savedState.get<String>("file_uri")?.let { open(Uri.parse(it)) }
    }

    fun receive(intent: Intent?) {
        try {
            incomingFileUri(intent)?.let(::open)
        } catch (error: IllegalArgumentException) {
            consume()
            mutableState.value = FileOpenState(error = error.message)
        }
    }

    fun open(uri: Uri) {
        readJob?.cancel()
        savedState["file_uri"] = uri.toString()
        mutableState.value = FileOpenState(loading = true)
        readJob = viewModelScope.launch {
            try {
                mutableState.value = FileOpenState(file = readIncomingFile(getApplication(), uri))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                mutableState.value = FileOpenState(error = error.message ?: "文件读取失败，请重新选择文件")
            }
        }
    }

    fun consume() {
        readJob?.cancel()
        readJob = null
        savedState.remove<String>("file_uri")
        mutableState.value = FileOpenState()
    }
}
