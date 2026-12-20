package com.example.audio

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.MediaTrackItem
import java.util.Locale

data class PickedMediaEntry(
  val uriString: String,
  val isVideo: Boolean,
  val title: String,
  val addedAtMs: Long = 0L,
)

data class DeviceMediaScanResult(
  val audioTracks: List<MediaTrackItem>,
  val videoTracks: List<MediaTrackItem>,
)

object DeviceMediaScanner {
  /** Context for translated track labels; set at the start of every scan. */
  @Volatile
  private lateinit var labelContext: Context


  private val AUDIO_EXTENSIONS = setOf(
    "mp3", "m4a", "aac", "wav", "flac", "ogg", "opus", "wma", "amr", "3ga",
  )

  private val VIDEO_EXTENSIONS = setOf(
    "mp4", "mkv", "webm", "mov", "3gp", "m4v", "avi", "ts",
  )

  fun hasAudioPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_MEDIA_AUDIO,
      ) == PackageManager.PERMISSION_GRANTED
    } else {
      // On Android 6-12 we use zero-permission SAF folder sync & MediaStore accessible entries
      false
    }
  }

  fun requiresRuntimeAudioPermission(): Boolean {
    return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
  }

  fun registerMediaObserver(
    context: Context,
    onMediaChanged: () -> Unit,
  ): (() -> Unit) {
    val resolver = context.contentResolver
    val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
      override fun onChange(selfChange: Boolean) {
        onMediaChanged()
      }

      override fun onChange(selfChange: Boolean, uri: Uri?) {
        onMediaChanged()
      }
    }
    try {
      resolver.registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, observer)
      resolver.registerContentObserver(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, observer)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        resolver.registerContentObserver(MediaStore.Downloads.EXTERNAL_CONTENT_URI, true, observer)
      }
    } catch (_: Throwable) {
    }
    return {
      try {
        resolver.unregisterContentObserver(observer)
      } catch (_: Throwable) {
      }
    }
  }

  fun scanDeviceMedia(
    context: Context,
    linkedFolderUris: Set<String>,
    pickedEntries: List<PickedMediaEntry>,
  ): DeviceMediaScanResult {
    labelContext = com.example.ui.localization.AppLocale.localized(context)
    val resolver = context.contentResolver
    val audioResult = mutableListOf<MediaTrackItem>()
    val videoResult = mutableListOf<MediaTrackItem>()
    val seenUris = HashSet<String>()
    val seenNames = HashSet<String>()

    fun addTrack(track: MediaTrackItem, isVideo: Boolean) {
      val normName = "${if (isVideo) "v" else "a"}:${track.title.trim().lowercase(Locale.US)}"
      if (!seenUris.add(track.uriString)) return
      if (!seenNames.add(normName)) return
      if (isVideo) videoResult.add(track) else audioResult.add(track)
    }

    // 1. Query MediaStore Audio (captures all phone music + newly downloaded MP3/M4A/AAC when READ_MEDIA_AUDIO granted)
    queryMediaStoreAudio(resolver).forEach { addTrack(it, isVideo = false) }

    // 2. Query accessible MediaStore Videos
    queryMediaStoreVideo(resolver).forEach { addTrack(it, isVideo = true) }

    // 3. Query MediaStore Downloads (API 29+) for newly downloaded audio/video visible to app
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val (dlAudio, dlVideo) = queryMediaStoreDownloads(resolver)
      dlAudio.forEach { addTrack(it, isVideo = false) }
      dlVideo.forEach { addTrack(it, isVideo = true) }
    }

    // 4. Scan user-linked SAF folders (e.g. Downloads, Music, Movies) — picks up ALL existing & brand-new downloads
    val safItems = mutableListOf<Pair<Long, MediaTrackItem>>()
    linkedFolderUris.forEach { treeUriStr ->
      runCatching {
        val treeUri = Uri.parse(treeUriStr)
        scanDocumentTree(resolver, treeUri, safItems)
      }
    }
    safItems.sortedByDescending { it.first }.forEach { (_, track) ->
      addTrack(track, isVideo = track.isVideo)
    }

    // 5. Include explicitly picked videos / audio (Android Photo Picker / Document Picker)
    pickedEntries.sortedByDescending { it.addedAtMs }.forEach { entry ->
      val uri = Uri.parse(entry.uriString)
      val displayTitle = queryDisplayName(resolver, uri)?.let(::stripExtension)
        ?: entry.title.ifBlank { if (entry.isVideo) labelContext.getString(R.string.mobile_video_2) else labelContext.getString(R.string.mobile_audio_2) }
      val ext = extensionOf(displayTitle).ifBlank { if (entry.isVideo) "MP4" else "AUDIO" }
      val item = MediaTrackItem(
        id = "picked_${entry.uriString.hashCode()}",
        title = displayTitle,
        subtitle = labelContext.getString(R.string.mobile_gallery_downloads),
        uriString = entry.uriString,
        isVideo = entry.isVideo,
        isDeviceFile = true,
        sourceLabel = "Mobile",
        artist = labelContext.getString(R.string.on_device),
        album = labelContext.getString(R.string.downloads_gallery),
        genre = ext.uppercase(Locale.US),
        durationLabel = labelContext.getString(R.string.device),
        artworkResId = if (entry.isVideo) R.drawable.img_album_neon else R.drawable.img_deck_hero,
      )
      addTrack(item, isVideo = entry.isVideo)
    }

    return DeviceMediaScanResult(
      audioTracks = audioResult,
      videoTracks = videoResult,
    )
  }

  private fun queryMediaStoreAudio(resolver: ContentResolver): List<MediaTrackItem> {
    val items = mutableListOf<MediaTrackItem>()
    val projection = mutableListOf(
      MediaStore.Audio.Media._ID,
      MediaStore.Audio.Media.TITLE,
      MediaStore.Audio.Media.DISPLAY_NAME,
      MediaStore.Audio.Media.ARTIST,
      MediaStore.Audio.Media.ALBUM,
      MediaStore.Audio.Media.DURATION,
      MediaStore.Audio.Media.MIME_TYPE,
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      projection.add(MediaStore.Audio.Media.RELATIVE_PATH)
    }

    try {
      resolver.query(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        projection.toTypedArray(),
        null,
        null,
        "${MediaStore.Audio.Media.DATE_ADDED} DESC",
      )?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
        val nameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
        val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
        val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
        val durCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
        val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
        val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
        } else {
          -1
        }

        while (cursor.moveToNext() && items.size < 300) {
          val id = cursor.getLong(idCol)
          val durMs = if (durCol >= 0) cursor.getLong(durCol) else 0L
          // Keep newly downloaded tracks even if duration isn't indexed yet (0L) or >= 1s
          if (durMs in 1L..999L) continue

          val displayName = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else ""
          val rawTitle = if (titleCol >= 0) cursor.getString(titleCol).orEmpty() else ""
          val title = rawTitle.ifBlank { stripExtension(displayName) }.ifBlank { labelContext.getString(R.string.mobile_audio_2) }
          val artist = if (artistCol >= 0) {
            cursor.getString(artistCol)?.takeIf { it != "<unknown>" && it.isNotBlank() } ?: "Mobile Music"
          } else {
            labelContext.getString(R.string.mobile_music)
          }
          val relPath = if (relCol >= 0) cursor.getString(relCol).orEmpty().trimEnd('/') else ""
          val album = if (albumCol >= 0) {
            cursor.getString(albumCol)?.takeIf { it.isNotBlank() } ?: relPath.ifBlank { "Device Storage" }
          } else {
            relPath.ifBlank { labelContext.getString(R.string.device_storage) }
          }
          val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else ""
          val ext = extensionOf(displayName).ifBlank {
            mime.substringAfter("/", "AUDIO")
          }.uppercase(Locale.US)
          val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)

          items.add(
            MediaTrackItem(
              id = "ms_audio_$id",
              title = title,
              subtitle = "$artist · ${relPath.ifBlank { album }}",
              uriString = uri.toString(),
              isVideo = false,
              isDeviceFile = true,
              sourceLabel = if (relPath.contains("Download", ignoreCase = true)) "Download" else "Mobile",
              artist = artist,
              album = album,
              genre = ext,
              durationLabel = if (durMs > 0L) formatMs(durMs) else labelContext.getString(R.string.device),
              artworkResId = R.drawable.img_deck_hero,
            ),
          )
        }
      }
    } catch (_: Throwable) {
    }
    return items
  }

  private fun queryMediaStoreVideo(resolver: ContentResolver): List<MediaTrackItem> {
    val items = mutableListOf<MediaTrackItem>()
    val projection = mutableListOf(
      MediaStore.Video.Media._ID,
      MediaStore.Video.Media.TITLE,
      MediaStore.Video.Media.DISPLAY_NAME,
      MediaStore.Video.Media.DURATION,
      MediaStore.Video.Media.MIME_TYPE,
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      projection.add(MediaStore.Video.Media.RELATIVE_PATH)
    }

    try {
      resolver.query(
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
        projection.toTypedArray(),
        null,
        null,
        "${MediaStore.Video.Media.DATE_ADDED} DESC",
      )?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
        val titleCol = cursor.getColumnIndex(MediaStore.Video.Media.TITLE)
        val nameCol = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
        val durCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
        val mimeCol = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
        val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
        } else {
          -1
        }

        while (cursor.moveToNext() && items.size < 200) {
          val id = cursor.getLong(idCol)
          val durMs = if (durCol >= 0) cursor.getLong(durCol) else 0L
          val displayName = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else ""
          val rawTitle = if (titleCol >= 0) cursor.getString(titleCol).orEmpty() else ""
          val title = rawTitle.ifBlank { stripExtension(displayName) }.ifBlank { labelContext.getString(R.string.mobile_video_2) }
          val relPath = if (relCol >= 0) cursor.getString(relCol).orEmpty().trimEnd('/') else ""
          val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else ""
          val ext = extensionOf(displayName).ifBlank {
            mime.substringAfter("/", "VIDEO")
          }.uppercase(Locale.US)
          val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)

          items.add(
            MediaTrackItem(
              id = "ms_video_$id",
              title = title,
              subtitle = relPath.ifBlank { labelContext.getString(R.string.device_video) },
              uriString = uri.toString(),
              isVideo = true,
              isDeviceFile = true,
              sourceLabel = if (relPath.contains("Download", ignoreCase = true)) "Download" else "Mobile",
              artist = labelContext.getString(R.string.on_device),
              album = relPath.ifBlank { labelContext.getString(R.string.device_videos) },
              genre = ext,
              durationLabel = if (durMs > 0L) formatMs(durMs) else labelContext.getString(R.string.video_2),
              artworkResId = R.drawable.img_album_neon,
            ),
          )
        }
      }
    } catch (_: Throwable) {
    }
    return items
  }

  private fun queryMediaStoreDownloads(resolver: ContentResolver): Pair<List<MediaTrackItem>, List<MediaTrackItem>> {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return emptyList<MediaTrackItem>() to emptyList()
    val audio = mutableListOf<MediaTrackItem>()
    val video = mutableListOf<MediaTrackItem>()
    val projection = arrayOf(
      MediaStore.Downloads._ID,
      MediaStore.Downloads.TITLE,
      MediaStore.Downloads.DISPLAY_NAME,
      MediaStore.Downloads.MIME_TYPE,
    )
    try {
      resolver.query(
        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
        projection,
        null,
        null,
        "${MediaStore.Downloads.DATE_ADDED} DESC",
      )?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
        val titleCol = cursor.getColumnIndex(MediaStore.Downloads.TITLE)
        val nameCol = cursor.getColumnIndex(MediaStore.Downloads.DISPLAY_NAME)
        val mimeCol = cursor.getColumnIndex(MediaStore.Downloads.MIME_TYPE)

        while (cursor.moveToNext() && (audio.size + video.size) < 200) {
          val id = cursor.getLong(idCol)
          val name = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else ""
          val rawTitle = if (titleCol >= 0) cursor.getString(titleCol).orEmpty() else ""
          val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else ""
          val kind = classifyMediaFile(name, mime) ?: continue
          val isVid = kind == MediaKind.VIDEO
          val title = rawTitle.ifBlank { stripExtension(name) }.ifBlank { labelContext.getString(R.string.downloaded_media) }
          val ext = extensionOf(name).ifBlank { if (isVid) "MP4" else "MP3" }.uppercase(Locale.US)
          val uri = ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id)

          val item = MediaTrackItem(
            id = "ms_dl_$id",
            title = title,
            subtitle = labelContext.getString(R.string.downloads_folder),
            uriString = uri.toString(),
            isVideo = isVid,
            isDeviceFile = true,
            sourceLabel = "Download",
            artist = labelContext.getString(R.string.downloaded),
            album = labelContext.getString(R.string.downloads),
            genre = ext,
            durationLabel = if (isVid) labelContext.getString(R.string.video_2) else labelContext.getString(R.string.device),
            artworkResId = if (isVid) R.drawable.img_album_neon else R.drawable.img_deck_hero,
          )
          if (isVid) video.add(item) else audio.add(item)
        }
      }
    } catch (_: Throwable) {
    }
    return audio to video
  }

  private fun scanDocumentTree(
    resolver: ContentResolver,
    treeUri: Uri,
    output: MutableList<Pair<Long, MediaTrackItem>>,
  ) {
    val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
    scanFolderRecursive(
      resolver = resolver,
      treeUri = treeUri,
      parentDocId = rootDocId,
      folderLabel = labelContext.getString(R.string.synced_folder),
      depth = 0,
      output = output,
    )
  }

  private fun scanFolderRecursive(
    resolver: ContentResolver,
    treeUri: Uri,
    parentDocId: String,
    folderLabel: String,
    depth: Int,
    output: MutableList<Pair<Long, MediaTrackItem>>,
  ) {
    if (depth > 4 || output.size >= 400) return
    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
    val projection = arrayOf(
      DocumentsContract.Document.COLUMN_DOCUMENT_ID,
      DocumentsContract.Document.COLUMN_DISPLAY_NAME,
      DocumentsContract.Document.COLUMN_MIME_TYPE,
      DocumentsContract.Document.COLUMN_LAST_MODIFIED,
    )

    try {
      resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
        val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
        val modCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

        while (cursor.moveToNext() && output.size < 400) {
          val docId = cursor.getString(idCol) ?: continue
          val name = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else ""
          if (name.startsWith(".")) continue
          val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else ""
          val lastModified = if (modCol >= 0) cursor.getLong(modCol) else 0L

          if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
            if (!name.equals("Android", ignoreCase = true)) {
              scanFolderRecursive(
                resolver = resolver,
                treeUri = treeUri,
                parentDocId = docId,
                folderLabel = name.ifBlank { folderLabel },
                depth = depth + 1,
                output = output,
              )
            }
          } else {
            val kind = classifyMediaFile(name, mime) ?: continue
            val isVid = kind == MediaKind.VIDEO
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val ext = extensionOf(name).ifBlank { if (isVid) "MP4" else "MP3" }.uppercase(Locale.US)
            val item = MediaTrackItem(
              id = "saf_${docUri.toString().hashCode()}",
              title = stripExtension(name).ifBlank { name },
              subtitle = labelContext.getString(R.string.folder, folderLabel),
              uriString = docUri.toString(),
              isVideo = isVid,
              isDeviceFile = true,
              sourceLabel = if (folderLabel.contains("Download", ignoreCase = true)) "Download" else "Mobile",
              artist = labelContext.getString(R.string.on_device),
              album = folderLabel,
              genre = ext,
              durationLabel = if (isVid) labelContext.getString(R.string.video_2) else labelContext.getString(R.string.device),
              artworkResId = if (isVid) R.drawable.img_album_neon else R.drawable.img_deck_hero,
            )
            output.add(lastModified to item)
          }
        }
      }
    } catch (_: Throwable) {
    }
  }

  enum class MediaKind {
    AUDIO,
    VIDEO,
  }

  internal fun classifyMediaFile(displayName: String, mimeType: String): MediaKind? {
    val mime = mimeType.lowercase(Locale.US)
    if (mime.startsWith("audio/")) return MediaKind.AUDIO
    if (mime.startsWith("video/")) return MediaKind.VIDEO
    val ext = extensionOf(displayName).lowercase(Locale.US)
    return when {
      AUDIO_EXTENSIONS.contains(ext) -> MediaKind.AUDIO
      VIDEO_EXTENSIONS.contains(ext) -> MediaKind.VIDEO
      else -> null
    }
  }

  private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? {
    return try {
      resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
      }
    } catch (_: Throwable) {
      null
    }
  }

  internal fun stripExtension(name: String): String {
    val idx = name.lastIndexOf('.')
    return if (idx > 0) name.substring(0, idx) else name
  }

  internal fun extensionOf(name: String): String {
    val idx = name.lastIndexOf('.')
    return if (idx in 1 until name.lastIndex) name.substring(idx + 1) else ""
  }

  private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", min, sec)
  }
}
