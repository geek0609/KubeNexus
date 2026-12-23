package dev.hridaya.kubenexus.domain.portforward

/** Keeps the process alive, and the user informed, while port forwards run. */
interface PortForwardKeepAlive {
    fun start()

    fun dismiss()
}
