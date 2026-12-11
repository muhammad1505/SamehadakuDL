package app.samehadaku.dl.domain.usecase

import app.samehadaku.dl.data.subscriptions.ImportSummary
import app.samehadaku.dl.data.subscriptions.SubscriptionRepository
import javax.inject.Inject

/**
 * Imports the Python downloader's `SaKura_subs.json`; the older
 * `samehadaku_subs.json` file still works.
 */
class ImportSubscriptionsUseCase @Inject constructor(
    private val repository: SubscriptionRepository,
) {
    suspend operator fun invoke(json: String): ImportSummary = repository.importFromScript(json)
}
