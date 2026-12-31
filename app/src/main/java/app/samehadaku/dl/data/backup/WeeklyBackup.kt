package app.samehadaku.dl.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@Singleton
class WeeklyBackup @Inject constructor(@ApplicationContext private val context: Context) {
    private val work = WorkManager.getInstance(context)
    private val prefs = context.getSharedPreferences("weekly_backup", Context.MODE_PRIVATE)
    private val last = MutableStateFlow(prefs.getString("message", "").orEmpty())
    val message = last.asStateFlow()
    val enabled = work.getWorkInfosForUniqueWorkFlow(NAME).map { jobs -> jobs.any { !it.state.isFinished } }

    fun start(folder: Uri) {
        context.contentResolver.takePersistableUriPermission(folder,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        val request = PeriodicWorkRequestBuilder<WeeklyBackupWorker>(7, TimeUnit.DAYS)
            .setInputData(workDataOf("folder" to folder.toString())).build()
        work.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
    }

    fun stop() {
        work.cancelUniqueWork(NAME)
    }

    fun report(message: String) {
        prefs.edit().putString("message", message).apply()
        last.value = message
    }

    private companion object { const val NAME = "sakura-weekly-backup" }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WeeklyBackupDependencies {
    fun backups(): BackupRepository
    fun schedule(): WeeklyBackup
}

class WeeklyBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val deps = EntryPointAccessors.fromApplication(applicationContext, WeeklyBackupDependencies::class.java)
        val folder = inputData.getString("folder") ?: return@withContext Result.failure()
        try {
            val json = deps.backups().exportJson()
            val tree = DocumentFile.fromTreeUri(applicationContext, Uri.parse(folder))
            // Always create a fresh document so a failed write preserves previous backups.
            val name = "SaKura_backup_${LocalDate.now()}.json"
            val file = tree?.createFile("application/json", name) ?: throw IOException()
            try {
                val output = applicationContext.contentResolver.openOutputStream(file.uri) ?: throw IOException()
                output.bufferedWriter(Charsets.UTF_8).use { it.write(json) }
            } catch (error: Exception) {
                runCatching { file.delete() }
                throw error
            }
            deps.schedule().report("Backup terakhir tersimpan pada ${LocalDate.now()}.")
            Result.success()
        } catch (_: SecurityException) {
            deps.schedule().report("Izin folder backup hilang. Pilih lagi folder backup.")
            Result.failure()
        } catch (_: IOException) {
            deps.schedule().report("Backup gagal ditulis. Periksa ruang kosong dan akses folder.")
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}
