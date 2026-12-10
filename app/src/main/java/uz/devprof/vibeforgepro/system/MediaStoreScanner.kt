package uz.devprof.vibeforgepro.system

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uz.devprof.vibeforgepro.model.AudioTrackItem

class MediaStoreScanner(private val context: Context) {

    suspend fun scanDeviceMusic(): List<AudioTrackItem> = withContext(Dispatchers.IO) {
        val list = mutableListOf<AudioTrackItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.DURATION
        )

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 5000"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        try {
            context.contentResolver.query(collection, projection, selection, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol) ?: "Noma'lum qo'shiq"
                    val artist = cursor.getString(artistCol)?.takeIf { it != "<unknown>" } ?: "Noma'lum ijrochi"
                    val album = cursor.getString(albumCol) ?: "Albom"
                    val path = cursor.getString(dataCol).orEmpty()
                    val duration = cursor.getLong(durCol)

                    val folderName = path.substringBeforeLast('/', "")
                        .substringAfterLast('/', "Music")
                        .ifEmpty { "Music" }

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id
                    )

                    list.add(
                        AudioTrackItem(
                            id = id.toString(),
                            uri = contentUri,
                            name = title,
                            artist = artist,
                            album = album,
                            durationMs = duration,
                            folderName = folderName
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        list
    }

    suspend fun loadAlbumArt(track: AudioTrackItem): Bitmap? = withContext(Dispatchers.IO) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                return@withContext context.contentResolver.loadThumbnail(
                    track.uri, Size(400, 400), null
                )
            }
        } catch (_: Exception) {
        }

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, track.uri)
            val pic = retriever.embeddedPicture
            if (pic != null) {
                return@withContext BitmapFactory.decodeByteArray(pic, 0, pic.size)
            }
        } catch (_: Exception) {
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
        null
    }
}
