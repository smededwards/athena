package io.cerebrum.lucian

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider
import java.io.File
import java.io.FileInputStream
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class VaultGitSync(private val context: Context) {
    companion object {
        const val REPOSITORY_URL = "https://github.com/smededwards/cerebrum.git"
        private const val BRANCH = "main"
        private const val REPO_DIRECTORY = "cerebrum-repository"
    }

    suspend fun pull(folderUri: Uri, token: String): String = withContext(Dispatchers.IO) {
        require(token.isNotBlank()) { "A GitHub token is required to pull this private repository." }
        val vault = requireWritableVault(folderUri)
        val git = openOrClone(token)
        git.pull().setRemote("origin").setRemoteBranchName(BRANCH)
            .setCredentialsProvider(credentials(token)).call()
        copyDirectoryToVault(git.repository.workTree, vault)
        val removedConflicts = deleteGeneratedConflictFiles(vault)
        if (removedConflicts == 0) "Pulled the Cerebrum vault from GitHub."
        else "Pulled the Cerebrum vault from GitHub and removed $removedConflicts generated conflict file(s)."
    }

    private fun requireWritableVault(folderUri: Uri): DocumentFile {
        val vault = DocumentFile.fromTreeUri(context, folderUri)
        require(vault != null && vault.isDirectory && vault.canRead() && vault.canWrite()) {
            "The selected vault folder is no longer available. Choose it again in Lucian."
        }
        return vault
    }

    private fun openOrClone(token: String): Git {
        val directory = File(context.filesDir, REPO_DIRECTORY)
        return if (File(directory, ".git").isDirectory) Git.open(directory)
        else Git.cloneRepository().setURI(REPOSITORY_URL).setDirectory(directory).setBranch(BRANCH)
            .setCredentialsProvider(credentials(token)).call()
    }

    private fun credentials(token: String) = UsernamePasswordCredentialsProvider("x-access-token", token)

    private fun copyDirectoryToVault(source: File, target: DocumentFile?) {
        requireNotNull(target) { "The selected vault folder is no longer available." }
        source.listFiles()?.filterNot { it.name == ".git" }?.forEach { file ->
            val name = file.name ?: return@forEach
            if (file.isDirectory) {
                val existing = target.findFile(name)
                val destination = when {
                    existing == null -> target.createDirectory(name)
                    existing.isDirectory -> existing
                    else -> {
                        check(existing.delete()) { "Could not replace the vault file '$name' with a folder." }
                        target.createDirectory(name)
                    }
                } ?: error("Could not create the vault folder '$name'. Check the selected folder permission and available storage.")
                copyDirectoryToVault(file, destination)
            } else {
                val existing = target.findFile(name)
                if (existing?.isDirectory == true) {
                    check(deleteTree(existing)) { "Could not replace the vault folder '$name' with a file." }
                }
                val current = target.findFile(name)
                if (current == null || !sameFile(current, file)) {
                    writeFile(target, name, file, current)
                }
            }
        }
    }

    private fun writeFile(target: DocumentFile, name: String, source: File, existing: DocumentFile? = null) {
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(source.extension)
            ?: "application/octet-stream"
        val child = existing ?: target.createFile(mime, name) ?: error("Could not create $name")
        FileInputStream(source).use { input ->
            (context.contentResolver.openOutputStream(child.uri, "wt")
                ?: error("Could not open $name for writing")).use { output -> input.copyTo(output) }
        }
    }

    private fun deleteGeneratedConflictFiles(folder: DocumentFile): Int {
        var deleted = 0
        folder.listFiles()?.forEach { child ->
            val name = child.name.orEmpty()
            if (child.isDirectory) deleted += deleteGeneratedConflictFiles(child)
            else if (name.matches(Regex(".+\\.github-conflict(?:-\\d+)?(?:\\.[^./]+)?"))) {
                check(child.delete()) { "Could not remove generated conflict file '$name'." }
                deleted++
            }
        }
        return deleted
    }

    private fun deleteTree(item: DocumentFile): Boolean {
        if (item.isDirectory) item.listFiles()?.forEach { child ->
            if (!deleteTree(child)) return false
        }
        return item.delete()
    }

    private fun sameFile(target: DocumentFile, source: File): Boolean {
        if (target.length() != source.length()) return false
        context.contentResolver.openInputStream(target.uri)?.use { input ->
            FileInputStream(source).use { sourceInput ->
                val targetBytes = input.readBytes()
                val sourceBytes = sourceInput.readBytes()
                return targetBytes.contentEquals(sourceBytes)
            }
        }
        return false
    }

}

class VaultTokenStore(context: Context) {
    private val preferences = context.getSharedPreferences("vault-git-sync", Context.MODE_PRIVATE)
    private val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    fun hasToken(): Boolean = preferences.contains("token") && preferences.contains("iv")

    fun save(token: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        preferences.edit().putString("token", android.util.Base64.encodeToString(cipher.doFinal(token.toByteArray()), android.util.Base64.NO_WRAP))
            .putString("iv", android.util.Base64.encodeToString(cipher.iv, android.util.Base64.NO_WRAP)).apply()
    }

    fun read(): String {
        val encrypted = preferences.getString("token", null) ?: return ""
        val iv = preferences.getString("iv", null) ?: return ""
        return runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, android.util.Base64.decode(iv, android.util.Base64.NO_WRAP)))
            String(cipher.doFinal(android.util.Base64.decode(encrypted, android.util.Base64.NO_WRAP)))
        }.getOrDefault("")
    }

    private fun key(): SecretKey {
        val alias = "lucian-vault-git-token"
        if (!keyStore.containsAlias(alias)) {
            KeyGenerator.getInstance("AES", "AndroidKeyStore").apply {
                init(
                    KeyGenParameterSpec.Builder(
                        alias,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build(),
                )
                generateKey()
            }
        }
        return (keyStore.getEntry(alias, null) as KeyStore.SecretKeyEntry).secretKey
    }
}
