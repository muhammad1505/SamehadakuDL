package app.samehadaku.dl.data.download

import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.async
import java.time.LocalTime
import app.samehadaku.dl.core.HistoryRetention
import app.samehadaku.dl.core.SiteMirrors
import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.data.network.NeedsVerificationException
import app.samehadaku.dl.data.network.NetworkMonitor
import app.samehadaku.dl.data.parser.HostSelector
import app.samehadaku.dl.data.settings.SettingsRepository
import app.samehadaku.dl.data.subscriptions.SubscriptionRepository
import app.samehadaku.dl.domain.model.DownloadLinks
import app.samehadaku.dl.domain.model.DownloadState
import app.samehadaku.dl.domain.model.DownloadTask
import app.samehadaku.dl.domain.model.Host
import app.samehadaku.dl.domain.model.VideoFormat
import app.samehadaku.dl.domain.repository.SiteRepository
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import app.samehadaku.dl.core.EpisodeNumbers

private const val WAITING_NOTE = "Menunggu jaringan…"
private const val RULE_NOTE = "Menunggu Wi-Fi atau jadwal unduh…"
private const val RULE_TICK_MS = 30_000L
private const val NETWORK_WAIT_MS = 30 * 60 * 1000L
private const val NETWORK_SETTLE_MS = 3_000L

/** Identity of one run of a task, plus its network retry bookkeeping. */
private class RunToken {
    var changesAtStart = 0
    var retries = 0
    var retryRequested = false
}

@Singleton
class DownloadQueue @Inject constructor(
    private val downloader: Downloader,
    private val siteRepository: SiteRepository,
    private val settings: SettingsRepository,
    private val queueStore: QueueStore,
    private val subscriptions: SubscriptionRepository,
    private val network: NetworkMonitor,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val ready = CompletableDeferred<Unit>()
    private val schedulerMutex = Mutex()
    private val persistMutex = Mutex()
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val activeTokens = ConcurrentHashMap<String, Any>()
    private val serviceActive = AtomicBoolean(false)

    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    @Volatile
    private var concurrency: Int = 1

    init {
        scope.launch {
            val restored = runCatching { queueStore.load() }.getOrDefault(emptyList())
            if (restored.isNotEmpty()) {
                var restoredActive = false
                // A task that was still running when Android killed the process is
                // interrupted, not paused on purpose. Re-queue it so it continues
                // instead of sitting in Jeda until the user notices.
                val normalized = restored.map { task ->
                    if (task.state.isActive) {
                        restoredActive = true
                        task.copy(
                            state = DownloadState.QUEUED,
                            speedBytesPerSecond = 0L,
                            currentHost = null,
                        )
                    } else {
                        task
                    }
                }
                _tasks.value = normalized
                if (restoredActive) {
                    runCatching { queueStore.save(normalized) }
                }
            }
            runCatching {
                val keep = _tasks.value
                    .filter { task ->
                        task.state != DownloadState.DONE &&
                            task.state != DownloadState.CANCELED
                    }
                    .map { task -> task.id }
                    .toSet()
                downloader.cleanupOrphanPartials(keep)
            }
            ready.complete(Unit)
            schedule()
        }

        scope.launch {
            settings.concurrency.collect { value ->
                concurrency = value
                schedule()
            }
        }

        // The queue is restored when the app starts, so this first emission trims
        // old rows without waiting for Unduhan; later emissions follow the setting.
        // Only bookkeeping rows leave, files and unfinished tasks stay put.
        scope.launch {
            settings.historyAutoClearDays.collect { days ->
                pruneHistory(days)
            }
        }
    }

    /**
     * Removes finished history entries older than [retentionDays] from the list.
     *
     * Downloaded files are untouched: Smart Storage owns deletion, while this keeps
     * the Unduhan history readable. Active and paused downloads never match, so a
     * long-running task cannot disappear mid-transfer.
     */
    suspend fun pruneHistory(retentionDays: Int): Int {
        ready.await()
        if (HistoryRetention.normalizedDays(retentionDays) <= 0) return 0
        val now = System.currentTimeMillis()
        val expired = _tasks.value
            .filter { task ->
                task.state.isFinished &&
                    HistoryRetention.isExpired(
                        referenceMillis = task.finishedAt ?: task.createdAt,
                        nowMillis = now,
                        retentionDays = retentionDays,
                    )
            }
            .map { task -> task.id }
            .toSet()
        if (expired.isEmpty()) return 0
        _tasks.update { tasks -> tasks.filterNot { task -> task.id in expired } }
        expired.forEach { taskId -> runCatching { downloader.discardPartial(taskId) } }
        persist()
        Timber.i(
            "Riwayat: %d entri lebih lama dari %d hari dibersihkan",
            expired.size,
            retentionDays,
        )
        return expired.size
    }

    /** Applies the auto-clear setting at app start, before Unduhan is opened. */
    fun enforceHistoryRetention() {
        scope.launch {
            ready.await()
            val days = runCatching { settings.currentHistoryAutoClearDays() }.getOrDefault(0)
            pruneHistory(days)
        }
    }

    /** The restored queue after the store has been read; used to resume downloads. */
    suspend fun restoredTasks(): List<DownloadTask> {
        ready.await()
        return _tasks.value
    }

    /**
     * Downloads only run while the foreground service is alive. Without this gate a
     * process started in the background (boot receiver, periodic worker) would begin
     * writing files with no visible notification and get killed halfway.
     */
    fun setServiceActive(active: Boolean) {
        if (serviceActive.getAndSet(active) == active) return
        if (active) schedule()
    }

    /**
     * Re-reads the persisted queue when the user pulls Unduhan down, so rows written by
     * another app process (or before the process was killed) show up without a restart.
     * Downloads that are still running stay untouched; only the stored copy is merged.
     */
    suspend fun refreshFromStore(): Int {
        ready.await()
        if (_tasks.value.any { task -> task.state.isActive }) return 0
        val stored = runCatching { queueStore.load() }.getOrDefault(emptyList())
        if (stored.isEmpty()) return 0
        val normalized = stored.map { task ->
            if (task.state.isActive) {
                task.copy(
                    state = DownloadState.PAUSED,
                    speedBytesPerSecond = 0L,
                    currentHost = null,
                )
            } else {
                task
            }
        }
        if (normalized == _tasks.value) return 0
        _tasks.value = normalized
        persist()
        Timber.i("Antrean dibaca ulang dari penyimpanan: %d entri", normalized.size)
        return normalized.size
    }

    suspend fun enqueue(newTasks: List<DownloadTask>) {
        if (newTasks.isEmpty()) return
        ready.await()
        val existing = _tasks.value
        val occupied = existing
            .filter { task -> task.state.isActive || task.state == DownloadState.PAUSED }
            .map { task -> task.dedupeKey() }
            .toMutableSet()
        val accepted = mutableListOf<DownloadTask>()
        for (task in newTasks) {
            val key = task.dedupeKey()
            if (!occupied.add(key)) {
                Timber.i("Antrean: episode %s sudah ada, duplikat dilewati", task.episodeUrl)
                continue
            }
            accepted += task
        }
        if (accepted.isEmpty()) return
        _tasks.update { it + accepted }
        persist()
        schedule()
    }

    private fun DownloadTask.dedupeKey(): String =
        UrlUtils.normalizeUrl(episodeUrl)

    fun pauseAll() {
        scope.launch {
            ready.await()
            val jobsToCancel = mutableListOf<Job>()
            _tasks.update { tasks ->
                tasks.map { task ->
                    if (task.state.isActive) {
                        activeJobs[task.id]?.let { jobsToCancel.add(it) }
                        task.copy(
                            state = DownloadState.PAUSED,
                            speedBytesPerSecond = 0L,
                            currentHost = null,
                        )
                    } else {
                        task
                    }
                }
            }
            jobsToCancel.forEach { it.cancel() }
            persist()
        }
    }

    fun resumeAll() {
        scope.launch {
            ready.await()
            _tasks.update { tasks ->
                tasks.map { task ->
                    if (task.state == DownloadState.PAUSED) {
                        task.copy(
                            state = DownloadState.QUEUED,
                            failureReasons = emptyList(),
                            note = null,
                            mirrorSource = null,
                            finishedAt = null,
                        )
                    } else {
                        task
                    }
                }
            }
            persist()
            schedule()
        }
    }

    fun cancelAll() {
        scope.launch {
            ready.await()
            val jobsToCancel = mutableListOf<Job>()
            val canceledIds = mutableListOf<String>()
            _tasks.update { tasks ->
                tasks.map { task ->
                    if (task.state.isActive || task.state == DownloadState.PAUSED) {
                        activeJobs[task.id]?.let { jobsToCancel.add(it) }
                        canceledIds += task.id
                        task.copy(
                            state = DownloadState.CANCELED,
                            speedBytesPerSecond = 0L,
                            finishedAt = System.currentTimeMillis(),
                        )
                    } else {
                        task
                    }
                }
            }
            jobsToCancel.forEach { it.cancel() }
            jobsToCancel.forEach { job -> job.join() }
            canceledIds.forEach { taskId -> runCatching { downloader.discardPartial(taskId) } }
            persist()
        }
    }

    fun cancel(id: String) {
        scope.launch {
            ready.await()
            var shouldDiscard = false
            _tasks.update { tasks ->
                tasks.map { task ->
                    if (task.id == id && !task.state.isFinished) {
                        shouldDiscard = true
                        task.copy(
                            state = DownloadState.CANCELED,
                            speedBytesPerSecond = 0L,
                            finishedAt = System.currentTimeMillis(),
                        )
                    } else {
                        task
                    }
                }
            }
            val job = activeJobs[id]
            job?.cancel()
            job?.join()
            if (shouldDiscard) runCatching { downloader.discardPartial(id) }
            persist()
        }
    }

    fun pause(id: String) {
        scope.launch {
            ready.await()
            val target = _tasks.value.firstOrNull { it.id == id } ?: return@launch
            if (!target.state.isActive) return@launch
            _tasks.update { tasks ->
                tasks.map { task ->
                    if (task.id == id && task.state.isActive) {
                        task.copy(
                            state = DownloadState.PAUSED,
                            speedBytesPerSecond = 0L,
                            currentHost = null,
                        )
                    } else {
                        task
                    }
                }
            }
            activeJobs[id]?.cancel()
            persist()
        }
    }

    fun resume(id: String) {
        scope.launch {
            ready.await()
            _tasks.update { tasks ->
                tasks.map { task ->
                    if (task.id == id && task.state == DownloadState.PAUSED) {
                        task.copy(
                            state = DownloadState.QUEUED,
                            failureReasons = emptyList(),
                            note = null,
                            mirrorSource = null,
                            finishedAt = null,
                        )
                    } else {
                        task
                    }
                }
            }
            persist()
            schedule()
        }
    }

    fun remove(id: String) {
        scope.launch {
            ready.await()
            var removed = false
            _tasks.update { tasks ->
                removed = tasks.any { task -> task.id == id && task.state.isFinished }
                tasks.filterNot { task -> task.id == id && task.state.isFinished }
            }
            if (removed) runCatching { downloader.discardPartial(id) }
            persist()
        }
    }

    fun retry(id: String) {
        scope.launch {
            ready.await()
            _tasks.update { tasks ->
                tasks.map { task ->
                    if (task.id == id && (task.state.isFinished || task.state == DownloadState.PAUSED)) {
                        task.copy(
                            state = DownloadState.QUEUED,
                            bytesDone = 0L,
                            totalBytes = 0L,
                            speedBytesPerSecond = 0L,
                            currentHost = null,
                            failureReasons = emptyList(),
                            note = null,
                            mirrorSource = null,
                            finishedAt = null,
                            retryCount = 0,
                        )
                    } else {
                        task
                    }
                }
            }
            persist()
            schedule()
        }
    }

    fun retryFailed() {
        scope.launch {
            ready.await()
            _tasks.update { tasks ->
                tasks.map { task ->
                    if (task.state == DownloadState.FAILED || task.state == DownloadState.SKIPPED) {
                        task.copy(
                            state = DownloadState.QUEUED,
                            bytesDone = 0L,
                            totalBytes = 0L,
                            speedBytesPerSecond = 0L,
                            currentHost = null,
                            failureReasons = emptyList(),
                            note = null,
                            mirrorSource = null,
                            finishedAt = null,
                            retryCount = 0,
                        )
                    } else {
                        task
                    }
                }
            }
            persist()
            schedule()
        }
    }

    /**
     * Re-queues failed or skipped tasks whose last attempt is older than [minAgeMillis],
     * at most [maxAttempts] automatic retries per task. Dead host links often reappear
     * when the uploader refreshes them, so the episode page is worth another look.
     */
    suspend fun retryFailedDue(minAgeMillis: Long, maxAttempts: Int): Int {
        ready.await()
        val now = System.currentTimeMillis()
        val due = _tasks.value
            .filter { task ->
                (task.state == DownloadState.FAILED || task.state == DownloadState.SKIPPED) &&
                    task.retryCount < maxAttempts &&
                    now - (task.finishedAt ?: task.createdAt) >= minAgeMillis
            }
            .map { it.id }
            .toSet()
        if (due.isEmpty()) return 0
        _tasks.update { tasks ->
            tasks.map { task ->
                if (task.id in due) {
                    task.copy(
                        state = DownloadState.QUEUED,
                        bytesDone = 0L,
                        totalBytes = 0L,
                        speedBytesPerSecond = 0L,
                        currentHost = null,
                        failureReasons = emptyList(),
                        note = null,
                        mirrorSource = null,
                        finishedAt = null,
                        retryCount = task.retryCount + 1,
                    )
                } else {
                    task
                }
            }
        }
        persist()
        schedule()
        return due.size
    }

    fun clearFinished() {
        scope.launch {
            ready.await()
            val removedIds = mutableListOf<String>()
            _tasks.update { tasks ->
                removedIds += tasks.filter { it.state.isFinished }.map { it.id }
                tasks.filterNot { it.state.isFinished }
            }
            removedIds.forEach { taskId -> runCatching { downloader.discardPartial(taskId) } }
            persist()
        }
    }

    private fun schedule() {
        scope.launch {
            ready.await()
            schedulerMutex.withLock {
                if (!serviceActive.get()) return@withLock
                while (activeJobs.size < concurrency) {
                    val next = DownloadQueuePolicy.nextQueued(_tasks.value, activeJobs.keys)
                        ?: break
                    if (!startTask(next)) break
                }
            }
        }
    }

    private fun startTask(task: DownloadTask): Boolean {
        val current = _tasks.value.firstOrNull { it.id == task.id } ?: return false
        if (current.state != DownloadState.QUEUED) return false
        if (activeJobs.containsKey(task.id)) return false

        _tasks.update { tasks ->
            tasks.map {
                if (it.id == task.id) {
                    it.copy(
                        state = DownloadState.RESOLVING,
                        bytesDone = 0L,
                        totalBytes = 0L,
                        speedBytesPerSecond = 0L,
                        currentHost = null,
                        failureReasons = emptyList(),
                        note = null,
                        mirrorSource = null,
                    )
                } else {
                    it
                }
            }
        }

        val token = RunToken()
        activeTokens[task.id] = token
        val job = scope.launch(start = CoroutineStart.LAZY) {
            runWithNetworkRetry(task.id, token)
        }
        activeJobs[task.id] = job
        job.invokeOnCompletion {
            activeJobs.remove(task.id, job)
            activeTokens.remove(task.id, token)
            schedule()
        }
        job.start()
        return true
    }

    /** True while the user's download rule allows the current network and hour. */
    private fun ruleAllows(): Flow<Boolean> {
        val ticks = flow {
            while (true) {
                emit(Unit)
                delay(RULE_TICK_MS)
            }
        }
        return combine(settings.downloadRule, network.unmetered, ticks) { rule, unmetered, _ ->
            rule.allows(unmetered, LocalTime.now().hour)
        }.distinctUntilChanged()
    }

    /** Returns false when the rule stopped the run, e.g. Wi-Fi changed to mobile data. */
    private suspend fun runWhileAllowed(taskId: String, run: RunToken): Boolean = coroutineScope {
        val work = async { runTask(taskId, run) }
        val guard = launch {
            ruleAllows().first { allowed -> !allowed }
            work.cancel()
        }
        try {
            work.await()
            true
        } catch (stopped: CancellationException) {
            ensureActive()
            false
        } finally {
            guard.cancel()
        }
    }

    /** Waits for the download rule, and runs again when only the network failed. */
    private suspend fun runWithNetworkRetry(taskId: String, run: RunToken) {
        try {
            while (_tasks.value.any { it.id == taskId && it.state.isActive }) {
                if (!ruleAllows().first()) {
                    markWaiting(taskId, RULE_NOTE)
                    ruleAllows().first { allowed -> allowed }
                    markWaiting(taskId, null)
                }
                run.changesAtStart = network.changes
                run.retryRequested = false
                if (!runWhileAllowed(taskId, run)) continue
                if (!run.retryRequested) return
                run.retries++
                Timber.i("Menunggu jaringan untuk %s (percobaan %d)", taskId, run.retries)
                markWaiting(taskId, WAITING_NOTE)
                if (withTimeoutOrNull(NETWORK_WAIT_MS) { network.awaitOnline() } == null) {
                    run.retries = DownloadQueuePolicy.MAX_NETWORK_RETRIES
                    finish(taskId, run, DownloadState.FAILED, listOf("Jaringan terputus lebih dari 30 menit"))
                    return
                }
                delay(NETWORK_SETTLE_MS)
                markWaiting(taskId, null)
            }
        } finally {
            // Pause and cancel interrupt the wait; do not leave the note behind.
            markWaiting(taskId, null)
        }
    }

    /** Shows [note] on a waiting task; null removes a waiting note. */
    private fun markWaiting(taskId: String, note: String?) {
        var changed = false
        _tasks.update { tasks ->
            tasks.map { task ->
                when {
                    task.id != taskId -> task
                    note != null && task.state.isActive -> task.copy(
                        state = DownloadState.RESOLVING,
                        speedBytesPerSecond = 0L,
                        note = note,
                    ).also { changed = true }
                    note == null && (task.note == WAITING_NOTE || task.note == RULE_NOTE) ->
                        task.copy(note = null).also { changed = true }
                    else -> task
                }
            }
        }
        if (changed) persist()
    }

    private suspend fun runTask(taskId: String, token: Any) {
        val initial = _tasks.value.firstOrNull { it.id == taskId } ?: return
        if (!initial.state.isActive) return

        Timber.i(
            "Start episode %s (%s): requested %s %s via %s",
            EpisodeNumbers.format(initial.episodeNumber),
            initial.episodeUrl,
            initial.format.label,
            initial.resolution,
            initial.preferredHost.label,
        )

        try {
            val links = siteRepository.loadDownloadLinks(initial.episodeUrl)
            if (links == null || links.isEmpty) {
                finish(
                    taskId = taskId,
                    token = token,
                    state = DownloadState.SKIPPED,
                    reasons = listOf("Tautan unduhan tidak ditemukan atau episode belum rilis"),
                )
                return
            }

            // loadDownloadLinks already falls back to a mirror when the requested
            // page is unreachable; keep that source for the queue report. Any host
            // change is reported, not only a move from a primary to a mirror.
            val requestedHost = UrlUtils.hostOf(initial.episodeUrl)
            var mirrorSource = links.sourceUrl
                ?.let(UrlUtils::hostOf)
                ?.takeIf { served -> !served.equals(requestedHost, ignoreCase = true) }
            Timber.i(
                "Episode %s links from %s (requested host %s)",
                EpisodeNumbers.format(initial.episodeNumber),
                links.sourceUrl ?: initial.episodeUrl,
                requestedHost ?: "unknown",
            )

            // A source may not publish the configured format at all: Kuramanime has no
            // X265, so an X265 preference falls back to MKV at the same resolution even
            // when the optional quality fallback is off. Automatic quality adjustment
            // also allows alternate resolutions when every exact link is dead.
            val allowQualityFallback = runCatching { settings.currentQualityDowngrade() }
                .getOrDefault(false) || initial.format !in links.formats()
            fun candidatesFor(
                linkSet: DownloadLinks,
                fallbackFormat: Boolean,
                preferredOnly: Boolean = false,
                excludePreferred: Boolean = false,
            ): List<HostSelector.Selection> = HostSelector.findCandidates(
                links = linkSet,
                format = initial.format,
                resolution = initial.resolution,
                preferredHost = initial.preferredHost,
            ).filter { candidate -> candidate.adjusted == fallbackFormat }
                .mapNotNull { candidate ->
                    val targets = candidate.targets.filter { target ->
                        when {
                            preferredOnly -> target.host == initial.preferredHost
                            excludePreferred -> target.host != initial.preferredHost
                            else -> true
                        }
                    }
                    if (targets.isEmpty()) null else candidate.copy(targets = targets)
                }

            suspend fun attempt(
                linkSet: DownloadLinks,
                candidates: List<HostSelector.Selection>,
            ): DownloadOutcome {
                if (candidates.isEmpty()) return DownloadOutcome.Skipped("Kualitas tidak tersedia")
                return downloader.download(initial, linkSet, { progress ->
                    updateProgress(taskId, token, progress)
                }, candidates)
            }

            val reasons = mutableListOf<String>()
            fun remember(outcome: DownloadOutcome) {
                when (outcome) {
                    is DownloadOutcome.Failed -> reasons += outcome.reasons
                    is DownloadOutcome.Skipped -> reasons += outcome.reason
                    is DownloadOutcome.Done -> Unit
                }
            }

            // Exact quality, preferred host: main page first, then every mirror.
            var outcome = attempt(
                links,
                candidatesFor(links, fallbackFormat = false, preferredOnly = true),
            )
            remember(outcome)
            Timber.i(
                "Episode %s exact preferred-host attempt: %s",
                EpisodeNumbers.format(initial.episodeNumber),
                outcome.logLabel(),
            )

            val mirrorSets = if (outcome is DownloadOutcome.Done) {
                emptyList()
            } else {
                runCatching { siteRepository.loadMirrorLinks(initial.episodeUrl) }
                    .getOrDefault(emptyList())
            }
            Timber.i(
                "Episode %s mirrors to try: %d",
                EpisodeNumbers.format(initial.episodeNumber),
                mirrorSets.size,
            )

            for (mirrorLinks in mirrorSets) {
                if (outcome is DownloadOutcome.Done) break
                if (mirrorLinks.data == links.data) continue
                val mirrorOutcome = attempt(
                    mirrorLinks,
                    candidatesFor(
                        mirrorLinks,
                        fallbackFormat = false,
                        preferredOnly = true,
                    ),
                )
                remember(mirrorOutcome)
                if (mirrorOutcome is DownloadOutcome.Done) {
                    outcome = mirrorOutcome
                    val servedHost = mirrorLinks.sourceUrl?.let(UrlUtils::hostOf)
                    mirrorSource = when {
                        servedHost == null -> "Samehadaku"
                        servedHost.equals(requestedHost, ignoreCase = true) -> null
                        else -> servedHost
                    }
                }
            }

            // The preferred host is unavailable for this quality. Only now try the
            // other hosts, still for the exact requested format and resolution.
            if (outcome !is DownloadOutcome.Done) {
                val otherHosts = attempt(
                    links,
                    candidatesFor(links, fallbackFormat = false, excludePreferred = true),
                )
                remember(otherHosts)
                if (otherHosts is DownloadOutcome.Done) {
                    outcome = otherHosts
                }
                for (mirrorLinks in mirrorSets) {
                    if (outcome is DownloadOutcome.Done) break
                    if (mirrorLinks.data == links.data) continue
                    val mirrorOtherHosts = attempt(
                        mirrorLinks,
                        candidatesFor(
                            mirrorLinks,
                            fallbackFormat = false,
                            excludePreferred = true,
                        ),
                    )
                    remember(mirrorOtherHosts)
                    if (mirrorOtherHosts is DownloadOutcome.Done) {
                        outcome = mirrorOtherHosts
                        val servedHost = mirrorLinks.sourceUrl?.let(UrlUtils::hostOf)
                        mirrorSource = when {
                            servedHost == null -> "Samehadaku"
                            servedHost.equals(requestedHost, ignoreCase = true) -> null
                            else -> servedHost
                        }
                    }
                }
            }

            if (outcome !is DownloadOutcome.Done && allowQualityFallback) {
                Timber.i(
                    "Episode %s trying same-resolution format fallback",
                    EpisodeNumbers.format(initial.episodeNumber),
                )
                val fallback = attempt(links, candidatesFor(links, fallbackFormat = true))
                remember(fallback)
                if (fallback is DownloadOutcome.Done) {
                    outcome = fallback
                }
                for (mirrorLinks in mirrorSets) {
                    if (outcome is DownloadOutcome.Done) break
                    if (mirrorLinks.data == links.data) continue
                    val mirrorFallback = attempt(
                        mirrorLinks,
                        candidatesFor(mirrorLinks, fallbackFormat = true),
                    )
                    remember(mirrorFallback)
                    if (mirrorFallback is DownloadOutcome.Done) {
                        outcome = mirrorFallback
                        val servedHost = mirrorLinks.sourceUrl?.let(UrlUtils::hostOf)
                        mirrorSource = when {
                            servedHost == null -> "Samehadaku"
                            servedHost.equals(requestedHost, ignoreCase = true) -> null
                            else -> servedHost
                        }
                    }
                }
            }

            // The source never publishes the configured resolution (Kuramanime often
            // stops at 720p), or every exact link answered dead. Climb to higher
            // resolutions first, keep 360p as the last resort, and only do this when
            // automatic quality adjustment is allowed.
            if (outcome !is DownloadOutcome.Done &&
                (allowQualityFallback ||
                    !HostSelector.resolutionAvailable(links, initial.resolution))
            ) {
                Timber.i(
                    "Episode %s trying alternate-resolution fallback",
                    EpisodeNumbers.format(initial.episodeNumber),
                )

                val fallbackSources = listOf(links) +
                    mirrorSets.filter { mirrorLinks -> mirrorLinks.data != links.data }
                val fallbackBySource = fallbackSources.map { source ->
                    source to HostSelector.findFallbackCandidates(
                        links = source,
                        format = initial.format,
                        resolution = initial.resolution,
                        preferredHost = initial.preferredHost,
                    ).groupBy { it.resolution }
                }
                val fallbackResolutions = HostSelector.fallbackResolutionOrder(
                    fallbackSources.flatMap { source ->
                        source.data.values.flatMap { resolutions -> resolutions.keys }
                    },
                    initial.resolution,
                )

                for (candidateResolution in fallbackResolutions) {
                    if (outcome is DownloadOutcome.Done) break
                    for ((sourceIndex, sourceEntry) in fallbackBySource.withIndex()) {
                        if (outcome is DownloadOutcome.Done) break
                        val (source, byResolution) = sourceEntry
                        for (candidate in byResolution[candidateResolution].orEmpty()) {
                            if (outcome is DownloadOutcome.Done) break
                            val result = attempt(source, listOf(candidate))
                            remember(result)
                            if (result is DownloadOutcome.Done) {
                                outcome = result
                                if (sourceIndex > 0) {
                                    val servedHost = source.sourceUrl?.let(UrlUtils::hostOf)
                                    mirrorSource = when {
                                        servedHost == null -> "Samehadaku"
                                        servedHost.equals(
                                            requestedHost,
                                            ignoreCase = true,
                                        ) -> null
                                        else -> servedHost
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (outcome !is DownloadOutcome.Done && reasons.isNotEmpty()) {
                outcome = DownloadOutcome.Failed(reasons.distinct())
            }

            when (outcome) {
                is DownloadOutcome.Done -> finish(
                    taskId = taskId,
                    token = token,
                    state = DownloadState.DONE,
                    note = buildList {
                        if (outcome.adjusted) {
                            add(
                                "Kualitas disesuaikan otomatis ke " +
                                    "${outcome.format.label} ${outcome.resolution} karena " +
                                    "pilihan awal tidak tersedia di episode ini.",
                            )
                        }
                        if (outcome.host != initial.preferredHost) {
                            add(
                                "Diunduh lewat ${outcome.host.label} karena " +
                                    "${initial.preferredHost.label} tidak tersedia untuk " +
                                    "kualitas ini.",
                            )
                        }
                        if (outcome.alreadyExisted) {
                            add("File sudah ada di penyimpanan, unduhan tidak diulang.")
                        }
                    }.joinToString(" ").ifBlank { null },
                    fileName = outcome.fileName,
                    alreadyExisted = outcome.alreadyExisted,
                    format = outcome.format,
                    resolution = outcome.resolution,
                    host = outcome.host,
                    mirrorSource = mirrorSource,
                )
                is DownloadOutcome.Failed -> finish(
                    taskId = taskId,
                    token = token,
                    state = DownloadState.FAILED,
                    reasons = outcome.reasons,
                )
                is DownloadOutcome.Skipped -> finish(
                    taskId = taskId,
                    token = token,
                    state = DownloadState.SKIPPED,
                    reasons = listOf(outcome.reason),
                )
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (verification: NeedsVerificationException) {
            finish(
                taskId = taskId,
                token = token,
                state = DownloadState.FAILED,
                reasons = listOf(
                    "Perlu verifikasi Cloudflare. Buka halaman utama lalu tekan Verifikasi, " +
                        "kemudian coba lagi.",
                ),
            )
        } catch (error: Exception) {
            Timber.w(error, "Download task failed: %s", taskId)
            finish(
                taskId = taskId,
                token = token,
                state = DownloadState.FAILED,
                reasons = listOf("Terjadi kesalahan: ${error.message ?: "tidak diketahui"}"),
            )
        }
    }

    private fun DownloadOutcome.logLabel(): String = when (this) {
        is DownloadOutcome.Done ->
            "done ${format.label} $resolution via ${host.label}" +
                if (adjusted) " (fallback)" else ""
        is DownloadOutcome.Failed -> "failed: ${reasons.joinToString("; ")}"
        is DownloadOutcome.Skipped -> "skipped: $reason"
    }

    private fun updateProgress(taskId: String, token: Any, progress: DownloadProgress) {
        if (activeTokens[taskId] !== token) return
        _tasks.update { tasks ->
            tasks.map { task ->
                if (task.id == taskId && task.state.isActive) {
                    task.copy(
                        state = DownloadState.DOWNLOADING,
                        bytesDone = progress.bytesDone,
                        totalBytes = progress.totalBytes,
                        speedBytesPerSecond = progress.speedBytesPerSecond,
                        currentHost = progress.host,
                        fileName = progress.fileName,
                    )
                } else {
                    task
                }
            }
        }
    }

    private fun finish(
        taskId: String,
        token: Any,
        state: DownloadState,
        reasons: List<String> = emptyList(),
        note: String? = null,
        fileName: String? = null,
        alreadyExisted: Boolean = false,
        format: VideoFormat? = null,
        resolution: String? = null,
        host: Host? = null,
        mirrorSource: String? = null,
    ) {
        if (activeTokens[taskId] !== token) return
        val run = token as RunToken
        val retry = DownloadQueuePolicy.shouldRetryForNetwork(
            state = state,
            online = network.isOnline,
            networkChanged = network.changes != run.changesAtStart,
            retries = run.retries,
        )
        if (retry) {
            run.retryRequested = true
            return
        }
        var finishedTask: DownloadTask? = null
        _tasks.update { tasks ->
            tasks.map { task ->
                if (task.id == taskId && task.state.isActive) {
                    finishedTask = task
                    task.copy(
                        state = state,
                        format = format ?: task.format,
                        resolution = resolution ?: task.resolution,
                        speedBytesPerSecond = 0L,
                        // Keep the actual server in history instead of erasing it when
                        // the task finishes; failures keep the last attempted host.
                        currentHost = host ?: task.currentHost,
                        failureReasons = reasons,
                        note = note,
                        mirrorSource = mirrorSource,
                        fileName = fileName ?: task.fileName,
                        alreadyExisted = alreadyExisted,
                        finishedAt = System.currentTimeMillis(),
                        bytesDone = if (state == DownloadState.DONE) {
                            maxOf(task.bytesDone, task.totalBytes)
                        } else {
                            task.bytesDone
                        },
                    )
                } else {
                    task
                }
            }
        }
        persist()
        val completed = finishedTask
        if (state == DownloadState.DONE && completed != null) {
            // Keep the "last episode" of a followed anime in sync with real downloads.
            scope.launch {
                runCatching {
                    subscriptions.recordDownloadedEpisode(
                        slug = completed.animeSlug,
                        episodeNumber = completed.episodeNumber,
                    )
                }
                clearHistoryRowWhenDone(completed.id)
            }
        }
    }

    /**
     * Optional: remove the finished row from Unduhan right away. Only the history
     * entry leaves; the downloaded file stays on disk and in Koleksi.
     */
    private suspend fun clearHistoryRowWhenDone(taskId: String) {
        val enabled = runCatching { settings.currentHistoryClearOnDone() }.getOrDefault(false)
        if (!enabled) return
        _tasks.update { tasks -> tasks.filterNot { task -> task.id == taskId } }
        persist()
        Timber.i("Riwayat: entri selesai %s dibersihkan otomatis", taskId)
    }

    private fun persist() {
        scope.launch {
            persistMutex.withLock {
                runCatching { queueStore.save(_tasks.value) }
            }
        }
    }
}
