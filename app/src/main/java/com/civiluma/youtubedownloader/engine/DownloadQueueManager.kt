package com.civiluma.youtubedownloader.engine

import com.civiluma.youtubedownloader.model.AppSettings
import com.civiluma.youtubedownloader.model.DownloadStatus
import com.civiluma.youtubedownloader.model.DownloadTaskItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class DownloadQueueManager(
    private val ytDlpManager: YtDlpManager,
    private val scope: CoroutineScope
) {
    private val _tasks = MutableStateFlow<List<DownloadTaskItem>>(emptyList())
    val tasks: StateFlow<List<DownloadTaskItem>> = _tasks.asStateFlow()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val pausedIds = ConcurrentHashMap.newKeySet<String>()
    private val canceledIds = ConcurrentHashMap.newKeySet<String>()
    private var queuePaused = false
    private var activeProcessId: String? = null
    private var runnerJob: Job? = null

    fun setQueue(newTasks: List<DownloadTaskItem>) {
        pausedIds.clear()
        canceledIds.clear()
        queuePaused = false
        _tasks.value = newTasks
    }

    fun startQueue(settings: AppSettings) {
        if (runnerJob?.isActive == true) return
        queuePaused = false
        _isRunning.value = true

        runnerJob = scope.launch {
            try {
                while (true) {
                    if (queuePaused) break
                    val nextTask = _tasks.value.firstOrNull {
                        it.status == DownloadStatus.QUEUED &&
                            !pausedIds.contains(it.id) &&
                            !canceledIds.contains(it.id)
                    } ?: break

                    runSingleTask(nextTask, settings)
                }
            } finally {
                _isRunning.value = false
                activeProcessId = null
            }
        }
    }

    fun pauseQueue() {
        queuePaused = true
        activeProcessId?.let { ytDlpManager.cancelProcess(it) }
        _tasks.value = _tasks.value.map {
            if (it.status == DownloadStatus.DOWNLOADING) {
                it.copy(status = DownloadStatus.PAUSED)
            } else it
        }
    }

    fun resumeQueue(settings: AppSettings) {
        queuePaused = false
        pausedIds.clear()
        _tasks.value = _tasks.value.map {
            if (it.status == DownloadStatus.PAUSED) it.copy(status = DownloadStatus.QUEUED) else it
        }
        startQueue(settings)
    }

    fun pauseItem(taskId: String) {
        pausedIds.add(taskId)
        if (activeProcessId == taskId) {
            ytDlpManager.cancelProcess(taskId)
        }
        updateTask(taskId) {
            if (it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED) {
                it.copy(status = DownloadStatus.PAUSED)
            } else it
        }
    }

    fun resumeItem(taskId: String, settings: AppSettings) {
        pausedIds.remove(taskId)
        updateTask(taskId) {
            if (it.status == DownloadStatus.PAUSED || it.status == DownloadStatus.FAILED) {
                it.copy(status = DownloadStatus.QUEUED, errorMessage = "")
            } else it
        }
        startQueue(settings)
    }

    fun cancelItem(taskId: String) {
        canceledIds.add(taskId)
        if (activeProcessId == taskId) {
            ytDlpManager.cancelProcess(taskId)
        }
        updateTask(taskId) { it.copy(status = DownloadStatus.CANCELED) }
    }

    fun cancelAll() {
        queuePaused = true
        _tasks.value.forEach { canceledIds.add(it.id) }
        activeProcessId?.let { ytDlpManager.cancelProcess(it) }
        _tasks.value = _tasks.value.map {
            if (it.status != DownloadStatus.COMPLETED) it.copy(status = DownloadStatus.CANCELED) else it
        }
    }

    fun retryFailedOnly(settings: AppSettings) {
        _tasks.value = _tasks.value.map {
            if (it.status == DownloadStatus.FAILED) {
                pausedIds.remove(it.id)
                canceledIds.remove(it.id)
                it.copy(status = DownloadStatus.QUEUED, errorMessage = "")
            } else it
        }
        startQueue(settings)
    }

    private suspend fun runSingleTask(task: DownloadTaskItem, settings: AppSettings) {
        activeProcessId = task.id
        updateTask(task.id) { it.copy(status = DownloadStatus.DOWNLOADING, errorMessage = "") }

        val result = ytDlpManager.executeDownload(
            task = task,
            settings = settings,
            processId = task.id,
            onProgress = { pct, eta, line ->
                updateTask(task.id) { cur ->
                    cur.copy(
                        progressPercent = if (pct >= 0f) pct else cur.progressPercent,
                        etaSeconds = eta,
                        statusLine = line
                    )
                }
            }
        )

        activeProcessId = null
        result.fold(
            onSuccess = { outPath ->
                updateTask(task.id) {
                    it.copy(
                        status = DownloadStatus.COMPLETED,
                        progressPercent = 100f,
                        etaSeconds = 0L,
                        outputFilePath = outPath
                    )
                }
            },
            onFailure = { err ->
                val isPausedOrCanceled = err is CancellationException ||
                    pausedIds.contains(task.id) ||
                    canceledIds.contains(task.id) ||
                    queuePaused

                if (isPausedOrCanceled) {
                    val nextStatus = if (canceledIds.contains(task.id)) DownloadStatus.CANCELED else DownloadStatus.PAUSED
                    updateTask(task.id) { it.copy(status = nextStatus) }
                } else {
                    updateTask(task.id) {
                        it.copy(
                            status = DownloadStatus.FAILED,
                            errorMessage = err.message ?: "yt-dlp download failed"
                        )
                    }
                }
            }
        )
    }

    private fun updateTask(taskId: String, transform: (DownloadTaskItem) -> DownloadTaskItem) {
        _tasks.value = _tasks.value.map { if (it.id == taskId) transform(it) else it }
    }
}
