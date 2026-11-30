package com.esfilemanager.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.*
import java.security.MessageDigest
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.*
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

object FileUtils {

    val RECYCLE_BIN_DIR: File
        get() = File(Environment.getExternalStorageDirectory(), ".ESRecycleBin")

    val VAULT_DIR: File
        get() = File(Environment.getExternalStorageDirectory(), ".ESVault")

    fun formatSize(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt()
        return DecimalFormat("#,##0.#").format(bytes / Math.pow(1024.0, digitGroups.toDouble())) + " " + units[digitGroups]
    }

    fun formatDate(millis: Long): String {
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(millis))
    }

    fun getStorageStats(): Pair<Long, Long> {
        val stat = StatFs(Environment.getExternalStorageDirectory().path)
        val total = stat.blockCountLong * stat.blockSizeLong
        val free = stat.availableBlocksLong * stat.blockSizeLong
        return Pair(total - free, total)
    }

    fun copyFileOrDir(src: File, destDir: File) {
        val target = File(destDir, src.name)
        if (src.isDirectory) {
            if (!target.exists()) target.mkdirs()
            src.listFiles()?.forEach { copyFileOrDir(it, target) }
        } else {
            src.inputStream().use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
        }
    }

    fun moveToRecycleBin(file: File): Boolean {
        val bin = RECYCLE_BIN_DIR
        if (!bin.exists()) bin.mkdirs()
        File(bin, "${file.name}.meta").writeText(file.absolutePath)
        return file.renameTo(File(bin, file.name))
    }

    fun toggleHide(file: File): Boolean {
        val parent = file.parentFile ?: return false
        val newName = if (file.name.startsWith(".")) file.name.drop(1) else ".${file.name}"
        return file.renameTo(File(parent, newName))
    }

    private fun getAesKey(pin: String): SecretKeySpec {
        val digest = MessageDigest.getInstance("SHA-256").digest(pin.toByteArray())
        return SecretKeySpec(digest.copyOf(16), "AES")
    }

    fun lockToVault(file: File, pin: String): Boolean {
        val vault = VAULT_DIR
        if (!vault.exists()) vault.mkdirs()
        val tempZip = if (file.isDirectory) {
            val z = File(vault, "${file.name}.tmpzip")
            zipFiles(listOf(file), z)
            z
        } else file

        val lockedFile = File(vault, "${file.name}.eslock")
        val cipher = Cipher.getInstance("AES")
        cipher.init(Cipher.ENCRYPT_MODE, getAesKey(pin))
        tempZip.inputStream().use { fis ->
            lockedFile.outputStream().use { fos ->
                val out = javax.crypto.CipherOutputStream(fos, cipher)
                fis.copyTo(out)
                out.close()
            }
        }
        File(vault, "${file.name}.meta").writeText("${file.absolutePath}|${file.isDirectory}")
        if (file.isDirectory) tempZip.delete()
        return deleteRecursively(file)
    }

    fun unlockFromVault(lockedFile: File, pin: String): Boolean {
        val vault = VAULT_DIR
        val baseName = lockedFile.name.removeSuffix(".eslock")
        val metaFile = File(vault, "$baseName.meta")
        val metaParts = if (metaFile.exists()) metaFile.readText().split("|") else listOf(File(Environment.getExternalStorageDirectory(), baseName).absolutePath, "false")
        val origFile = File(metaParts[0])
        val wasDir = metaParts.getOrNull(1)?.toBoolean() ?: false
        origFile.parentFile?.mkdirs()

        return try {
            val cipher = Cipher.getInstance("AES")
            cipher.init(Cipher.DECRYPT_MODE, getAesKey(pin))
            val outTarget = if (wasDir) File(vault, "$baseName.tmpunzip") else origFile
            lockedFile.inputStream().use { fis ->
                javax.crypto.CipherInputStream(fis, cipher).use { cis ->
                    outTarget.outputStream().use { fos -> cis.copyTo(fos) }
                }
            }
            if (wasDir) {
                unzipFile(outTarget, origFile.parentFile!!)
                outTarget.delete()
            }
            lockedFile.delete()
            metaFile.delete()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun deleteRecursively(file: File): Boolean {
        if (file.isDirectory) file.listFiles()?.forEach { deleteRecursively(it) }
        return file.delete()
    }

    fun zipFiles(files: List<File>, outputZip: File) {
        ZipOutputStream(BufferedOutputStream(FileOutputStream(outputZip))).use { zos ->
            files.forEach { file -> addFileToZip(zos, file, "") }
        }
    }

    private fun addFileToZip(zos: ZipOutputStream, file: File, parentPath: String) {
        val entryName = if (parentPath.isEmpty()) file.name else "$parentPath/${file.name}"
        if (file.isDirectory) {
            file.listFiles()?.forEach { addFileToZip(zos, it, entryName) }
        } else {
            FileInputStream(file).use { fis ->
                zos.putNextEntry(ZipEntry(entryName))
                fis.copyTo(zos)
                zos.closeEntry()
            }
        }
    }

    fun unzipFile(zipFile: File, destDir: File) {
        if (!destDir.exists()) destDir.mkdirs()
        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
            var entry: ZipEntry? = zis.nextEntry
            while (entry != null) {
                val outFile = File(destDir, entry.name)
                if (!outFile.canonicalPath.startsWith(destDir.canonicalPath)) throw SecurityException("Invalid zip entry")
                if (entry.isDirectory) outFile.mkdirs()
                else {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }

    fun md5(file: File): String {
        if (file.isDirectory) return "N/A"
        val md = MessageDigest.getInstance("MD5")
        file.inputStream().use { fis ->
            val buf = ByteArray(8192)
            var read: Int
            while (fis.read(buf).also { read = it } != -1) md.update(buf, 0, read)
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun openFileExternal(context: Context, file: File) {
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val ext = file.extension.lowercase()
        val mime = if (ext == "apk") "application/vnd.android.package-archive"
        else MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Open with"))
    }
}
