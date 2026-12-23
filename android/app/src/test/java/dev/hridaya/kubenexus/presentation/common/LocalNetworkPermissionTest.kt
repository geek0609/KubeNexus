package dev.hridaya.kubenexus.presentation.common

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalNetworkPermissionTest {

    @Test
    fun `private, link-local and dot-local servers are local`() {
        listOf(
            "https://192.168.1.10:6443",
            "https://10.0.2.2:16443",
            "https://172.16.0.5",
            "https://169.254.1.1:6443",
            "https://[fd00::1]:6443",
            "https://[fe80::1]:6443",
            "https://homelab.local:6443",
        ).forEach { assertTrue(it, hasLocalUrl(it)) }
    }

    @Test
    fun `public, loopback and Tailscale servers are not local`() {
        listOf(
            "https://8.8.8.8",
            "https://172.32.0.1:6443",
            "https://[2001:4860:4860::8888]:6443",
            "https://127.0.0.1:6443",
            "https://[::1]:6443",
            "https://100.100.1.1:6443",
            "192.168.1.10",
            "",
        ).forEach { assertFalse(it, hasLocalUrl(it)) }
    }

    @Test
    fun `any local URL in a list of servers, an error or a kubeconfig counts`() {
        listOf(
            "https://8.8.8.8, https://192.168.1.10:6443",
            "Target Server: https://192.168.1.10:6443\nContext: home",
            "Get \"https://192.168.1.10:6443\": context deadline exceeded",
            "http://me:secret@192.168.1.2:3128",
            "clusters:\n- cluster:\n    server: https://192.168.1.10:6443\n  name: home",
            "server: 'https://192.168.1.10:6443'",
            "{name: home, cluster: {server: https://192.168.1.10:6443}}",
        ).forEach { assertTrue(it, hasLocalUrl(it)) }
    }
}
