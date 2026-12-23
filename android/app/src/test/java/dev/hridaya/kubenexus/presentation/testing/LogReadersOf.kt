package dev.hridaya.kubenexus.presentation.testing

import dev.hridaya.kubenexus.core.common.network.NetworkMonitor
import dev.hridaya.kubenexus.core.testing.FakeNetworkMonitor
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.repository.LogPasteRepository
import dev.hridaya.kubenexus.domain.repository.PodRepository
import dev.hridaya.kubenexus.domain.testing.FakeLogPasteRepository
import dev.hridaya.kubenexus.domain.usecase.UploadLogsUseCase
import dev.hridaya.kubenexus.presentation.logs.LogReader
import kotlinx.coroutines.CoroutineDispatcher

/** Makes [LogReader]s over fakes that run on the test's [dispatcher]. */
internal fun logReadersOf(
    dispatcher: CoroutineDispatcher,
    activeCluster: ActiveCluster,
    pods: PodRepository,
    pastes: LogPasteRepository = FakeLogPasteRepository(),
    network: NetworkMonitor = FakeNetworkMonitor(),
): LogReader.Factory {
    val dispatchers = TestDispatcherProvider(dispatcher)
    return LogReader.Factory { scope, sources ->
        LogReader(
            scope = scope,
            sources = sources,
            activeCluster = activeCluster,
            podRepository = pods,
            logPasteRepository = pastes,
            networkMonitor = network,
            uploadLogs = UploadLogsUseCase(pastes, dispatchers),
            dispatcherProvider = dispatchers,
        )
    }
}
