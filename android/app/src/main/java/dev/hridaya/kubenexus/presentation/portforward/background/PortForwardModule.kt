package dev.hridaya.kubenexus.presentation.portforward.background

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.hridaya.kubenexus.domain.portforward.PortForwardKeepAlive

@Module
@InstallIn(SingletonComponent::class)
interface PortForwardModule {

    @Binds
    fun bindPortForwardKeepAlive(impl: AndroidPortForwardKeepAlive): PortForwardKeepAlive
}
