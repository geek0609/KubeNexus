package dev.hridaya.kubenexus.presentation.portforward

import dev.hridaya.kubenexus.domain.model.ContainerDetail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PortForwardPortsTest {

    private fun container(name: String, vararg ports: String) =
        ContainerDetail(
            name = name,
            image = "img",
            ready = true,
            restartCount = 0,
            ports = ports.toList()
        )

    @Test
    fun `parses plain, host-mapped and docker-style entries`() {
        val targets = podPortTargets(
            listOf(container("app", "80/tcp", "30080:8080/UDP", "0.0.0.0:30090->9090/TCP")),
        )

        assertEquals(
            listOf(
                PodPortTarget("app", 80, "TCP", null),
                PodPortTarget("app", 8080, "UDP", 30080),
                PodPortTarget("app", 9090, "TCP", 30090),
            ),
            targets,
        )
    }

    @Test
    fun `skips blank, non numeric and out of range entries`() {
        val targets = podPortTargets(listOf(container("app", "", "http", "0/TCP", "70000/TCP")))

        assertEquals(emptyList<PodPortTarget>(), targets)
    }

    @Test
    fun `same port exposed by several containers is listed once`() {
        val targets = podPortTargets(listOf(container("a", "80/TCP"), container("b", "80/TCP")))

        assertEquals(listOf("a"), targets.map { it.containerName })
    }

    @Test
    fun `default local port is remote plus 2000 and skips taken ports`() {
        assertEquals(10080, defaultLocalPort(8080))
        assertEquals(10082, defaultLocalPort(8080, setOf(10080, 10081)))
    }

    @Test
    fun `default local port is raised to the first unprivileged port`() {
        assertEquals(2080, defaultLocalPort(80))
    }

    @Test
    fun `default local port is null when every port above the start is taken`() {
        assertEquals(65535, defaultLocalPort(63535 + 1999, setOf(65534)))
        assertNull(defaultLocalPort(65000, (63000..65535).toSet()))
    }

    @Test
    fun `local port validation covers empty, text, range and taken`() {
        assertEquals("Enter a local port", validateLocalPort(" ", emptySet()))
        assertEquals("Port must be a whole number", validateLocalPort("80a", emptySet()))
        assertEquals("Port must be between 1024 and 65535", validateLocalPort("1023", emptySet()))
        assertEquals("Port must be between 1024 and 65535", validateLocalPort("65536", emptySet()))
        assertEquals("Port 8080 is already forwarded", validateLocalPort("8080", setOf(8080)))
        assertNull(validateLocalPort("8080", setOf(9090)))
    }
}
