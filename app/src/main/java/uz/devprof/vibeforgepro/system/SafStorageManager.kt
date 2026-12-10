package uz.devprof.vibeforgepro.system

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uz.devprof.vibeforgepro.model.AudioTrackItem
import java.util.concurrent.ConcurrentHashMap

class SafStorageManager(private val context: Context) {

    private val outputFolderCache = ConcurrentHashMap<String, DocumentFile>()

    private val supportedAudioExtensions = setOf(
        "mp3", "wav", "aac", "m4a", "flac", "ogg", "opus", "wma", "amr", "aiff", "alac"
    )

    // 1. Alohida tanlangan fayllarni o'qish
    suspend fun scanSingleUris(uris: List<Uri>): List<AudioTrackItem> = withContext(Dispatchers.IO) {
        val result = mutableListOf<AudioTrackItem>()
        for (uri in uris) {
            val info = queryFileMeta(uri) ?: continue
            val ext = info.first.substringAfterLast('.', "").lowercase()
            result.add(
                AudioTrackItem(
                    uri = uri,
                    name = info.first.substringBeforeLast('.'),
                    extension = ext.ifEmpty { "AUDIO" }.uppercase(),
                    sizeBytes = info.second,
                    folderName = "music",
                    parentTreeUri = null
                )
            )
        }
        result
    }

    // 2. Papka va uning ichidagi barcha fayllarni rekursiv skanerlash
    suspend fun scanDirectoryTree(treeUri: Uri): List<AudioTrackItem> = withContext(Dispatchers.IO) {
        val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
        val rootName = rootDoc.name ?: "music"
        val collected = mutableListOf<AudioTrackItem>()

        fun traverse(dir: DocumentFile) {
            for (file in dir.listFiles()) {
                if (file.isDirectory) {
                    // O'zimiz yaratgan _sifat papkasini qayta skanerlamaslik
                    if (file.name?.endsWith("_sifat") == false) {
                        traverse(file)
                    }
                } else if (file.isFile) {
                    val fullName = file.name ?: continue
                    val ext = fullName.substringAfterLast('.', "").lowercase()
                    val mime = file.type.orEmpty()
                    if (ext in supportedAudioExtensions || mime.startsWith("audio/")) {
                        collected.add(
                            AudioTrackItem(
                                uri = file.uri,
                                name = fullName.substringBeforeLast('.'),
                                extension = ext.ifEmpty { "AUDIO" }.uppercase(),
                                sizeBytes = file.length(),
                                folderName = rootName,
                                parentTreeUri = treeUri
                            )
                        )
                    }
                }
            }
        }

        traverse(rootDoc)
        collected
    }

    // 3. Tanlangan papka yonida/ichida "music_sifat" papkasini yaratish va MP3 ochish
    fun createOutputMp3Fd(item: AudioTrackItem, fallbackTreeUri: Uri?): Int {
        val targetTree = item.parentTreeUri ?: fallbackTreeUri ?: return -1
        val rootDoc = DocumentFile.fromTreeUri(context, targetTree) ?: return -1

        // Masalan: music -> music_sifat
        val folderTitle = "${item.folderName}_sifat"
        val cacheKey = "${targetTree}_$folderTitle"

        val outDir = outputFolderCache.getOrPut(cacheKey) {
            rootDoc.findFile(folderTitle)?.takeIf { it.isDirectory }
                ?: rootDoc.createDirectory(folderTitle)
                ?: rootDoc
        }

        val cleanBaseName = item.name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
        var candidateName = "$cleanBaseName.mp3"
        var index = 1

        while (outDir.findFile(candidateName) != null) {
            candidateName = "$cleanBaseName ($index).mp3"
            index++
        }

        val outFile = outDir.createFile("audio/mpeg", candidateName) ?: return -1
        val pfd = context.contentResolver.openFileDescriptor(outFile.uri, "w") ?: return -1
        return pfd.detachFd()
    }

    private fun queryFileMeta(uri: Uri): Pair<String, Long>? {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                val name = if (nameIdx >= 0) cursor.getString(nameIdx) else "track.mp3"
                val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                return name to size
            }
        }
        return null
    }
}
