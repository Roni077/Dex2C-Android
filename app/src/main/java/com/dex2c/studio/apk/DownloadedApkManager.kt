package com.dex2c.studio.apk

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.core.content.FileProvider
import java.io.File

data class DownloadedPatchedApkItem(
  val file: File,
  val fileName: String,
  val fileSizeBytes: Long,
  val lastModifiedMs: Long,
  val appLabel: String?,
  val packageName: String?,
  val versionName: String?,
  val iconBitmap: Bitmap?,
)

object DownloadedApkManager {
  private const val SUBDIR_NAME = "Dex2cAndroid"

  fun getDex2cDownloadDirectory(context: Context): File {
    val publicDownloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
    val targetDir = File(publicDownloads, SUBDIR_NAME)
    if (!targetDir.exists()) {
      val created = runCatching { targetDir.mkdirs() }.getOrDefault(false)
      if (!created && !targetDir.exists()) {
        val appSpecific = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), SUBDIR_NAME)
        appSpecific.mkdirs()
        return appSpecific
      }
    }
    return targetDir
  }

  fun ensureDirectoryExists(context: Context): File = getDex2cDownloadDirectory(context)

  fun savePatchedApk(
    context: Context,
    fileName: String,
    bytes: ByteArray,
  ): File {
    val dir = getDex2cDownloadDirectory(context)
    val sanitized = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    val effectiveName = if (sanitized.endsWith(".apk", ignoreCase = true)) sanitized else "$sanitized.apk"
    val dest = File(dir, effectiveName)
    dest.writeBytes(bytes)
    return dest
  }

  fun listDownloadedApks(context: Context): List<DownloadedPatchedApkItem> {
    val dir = getDex2cDownloadDirectory(context)
    if (!dir.exists() || !dir.isDirectory) return emptyList()

    val pm = context.packageManager
    val apkFiles = dir.listFiles { f -> f.isFile && f.name.endsWith(".apk", ignoreCase = true) }
      ?.sortedByDescending { it.lastModified() }
      ?: return emptyList()

    return apkFiles.map { file ->
      val archiveMeta = runCatching {
        val pkgInfo =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(file.absolutePath, PackageManager.PackageInfoFlags.of(0L))
          } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(file.absolutePath, 0)
          }
        val appInfo = pkgInfo?.applicationInfo
        if (appInfo != null) {
          appInfo.sourceDir = file.absolutePath
          appInfo.publicSourceDir = file.absolutePath
        }
        val label = appInfo?.loadLabel(pm)?.toString()
        val icon = runCatching { appInfo?.loadIcon(pm)?.let { InstalledAppRepository.drawableToBitmap(it, 192) } }.getOrNull()
        Triple(label, pkgInfo?.packageName, icon)
      }.getOrNull()

      DownloadedPatchedApkItem(
        file = file,
        fileName = file.name,
        fileSizeBytes = file.length(),
        lastModifiedMs = file.lastModified(),
        appLabel = archiveMeta?.first,
        packageName = archiveMeta?.second,
        versionName = null,
        iconBitmap = archiveMeta?.third,
      )
    }
  }

  fun installApk(context: Context, file: File) {
    val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(uri, "application/vnd.android.package-archive")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
  }

  fun shareApk(context: Context, file: File) {
    val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "application/vnd.android.package-archive"
      putExtra(Intent.EXTRA_STREAM, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(intent, "Share Dex2C Patched APK")
    chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(chooser)
  }

  fun deleteApk(file: File): Boolean {
    return runCatching { file.delete() }.getOrDefault(false)
  }
}
