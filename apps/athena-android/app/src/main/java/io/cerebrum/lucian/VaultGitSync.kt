package io.cerebrum.lucian

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.nio.file.Files
import java.security.MessageDigest
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal fun canReplaceVaultFile(local: String?, incoming: String, baseline: String?): Boolean =
    local == incoming || local == baseline

class VaultGitSync(private val context: Context) {
    companion object {
        const val REPOSITORY_URL = "https://github.com/smededwards/cerebrum.git"
        private const val BRANCH = "main"
        private const val REPO_DIRECTORY = "cerebrum-repository"
    }

    suspend fun pull(folderUri: Uri, token: String): String = withContext(Dispatchers.IO) {
        require(token.isNotBlank()) { "A GitHub token is required to pull this private repository." }
        val vault = requireWritableVault(folderUri)
        val existingRepo = File(context.filesDir, REPO_DIRECTORY).resolve(".git").isDirectory
        openOrClone(token).use { git ->
            check(git.status().call().isClean) { "The local Git checkout has changes. Review it before pulling." }
            val source = git.repository.workTree
            val folderKey = digest(folderUri.toString().byteInputStream())
            val state = AtomicFile(File(context.filesDir, "vault-sync-$folderKey.json"))
            val baseline = if (state.baseFile.exists()) {
                val saved = JSONObject(state.readFully().toString(Charsets.UTF_8))
                saved.keys().asSequence().associateWith { saved.getString(it) }
            } else {
                (if (existingRepo && vault.listFiles().isNotEmpty()) snapshot(source) else emptyMap())
                    .also { saveBaseline(state, it) }
            }
            val result = git.pull().setRemote("origin").setRemoteBranchName(BRANCH)
                .setCredentialsProvider(credentials(token)).call()
            check(result.isSuccessful) { "Git could not merge the remote changes. Review the local checkout before retrying." }
            checkVault(source, vault, baseline)
            copyDirectoryToVault(source, vault, baseline, source)
            saveBaseline(state, snapshot(source))
        }
        "Pulled the Cerebrum vault from GitHub."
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

    private fun saveBaseline(state: AtomicFile, baseline: Map<String, String>) {
        val json = JSONObject()
        baseline.forEach { (path, hash) -> json.put(path, hash) }
        val output = state.startWrite()
        try {
            output.write(json.toString().toByteArray(Charsets.UTF_8))
            state.finishWrite(output)
        } catch (error: Exception) {
            state.failWrite(output)
            throw error
        }
    }

    private fun digest(input: InputStream): String = input.use {
        val hash = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(8192)
        while (true) {
            val count = it.read(buffer)
            if (count < 0) break
            hash.update(buffer, 0, count)
        }
        hash.digest().joinToString("") { byte -> "%02x".format(byte) }
    }

    private fun snapshot(root: File): Map<String, String> = buildMap {
        fun visit(dir: File) {
            val children = dir.listFiles() ?: error("Could not read the local Git checkout.")
            for (file in children) {
                if (file.name == ".git") continue
                check(!Files.isSymbolicLink(file.toPath())) { "Symbolic links cannot be copied to the vault." }
                if (file.isDirectory) visit(file)
                else put(file.relativeTo(root).invariantSeparatorsPath, digest(file.inputStream()))
            }
        }
        visit(root)
    }

    private fun checkVault(source: File, vault: DocumentFile, baseline: Map<String, String>) {
        fun visit(dir: File, target: DocumentFile?) {
            val children = dir.listFiles() ?: error("Could not read the local Git checkout.")
            for (file in children) {
                if (file.name == ".git") continue
                check(!Files.isSymbolicLink(file.toPath())) { "Symbolic links cannot be copied to the vault." }
                val relative = file.relativeTo(source).invariantSeparatorsPath
                val current = target?.findFile(file.name)
                if (file.isDirectory) {
                    check(current == null || current.isDirectory) { "Local vault conflict: $relative" }
                    visit(file, current)
                } else {
                    check(current == null || current.isFile) { "Local vault conflict: $relative" }
                    val local = current?.let {
                        digest(context.contentResolver.openInputStream(it.uri) ?: error("Could not read $relative"))
                    }
                    val incoming = digest(file.inputStream())
                    check(canReplaceVaultFile(local, incoming, baseline[relative])) { "Local vault conflict: $relative" }
                }
            }
        }
        visit(source, vault)
    }

    private fun copyDirectoryToVault(source: File, target: DocumentFile?, baseline: Map<String, String>, root: File) {
        requireNotNull(target) { "The selected vault folder is no longer available." }
        val children = source.listFiles() ?: error("Could not read the local Git checkout.")
        children.filterNot { it.name == ".git" }.forEach { file ->
            val name = file.name ?: return@forEach
            if (file.isDirectory) {
                val existing = target.findFile(name)
                val destination = when {
                    existing == null -> target.createDirectory(name)
                    existing.isDirectory -> existing
                    else -> error("Local vault conflict: $name")
                } ?: error("Could not create the vault folder '$name'. Check the selected folder permission and available storage.")
                copyDirectoryToVault(file, destination, baseline, root)
            } else {
                val existing = target.findFile(name)
                if (existing?.isDirectory == true) {
                    error("Local vault conflict: $name")
                }
                val current = target.findFile(name)
                val relative = file.relativeTo(root).invariantSeparatorsPath
                val local = current?.let {
                    digest(context.contentResolver.openInputStream(it.uri) ?: error("Could not read $relative"))
                }
                val incoming = digest(file.inputStream())
                check(canReplaceVaultFile(local, incoming, baseline[relative])) { "Local vault conflict: $relative" }
                if (local != incoming) {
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
