package dev.hridaya.kubenexus.core.testing

import dev.hridaya.kubenexus.core.security.KubeconfigEncryptor

/** Stores kubeconfigs as they are, for tests that are not about encryption. */
object NoOpKubeconfigEncryptor : KubeconfigEncryptor {
    override fun encrypt(plainText: String): String = plainText
    override fun decrypt(cipherText: String): String = cipherText
    override fun isEncrypted(text: String): Boolean = false
}
