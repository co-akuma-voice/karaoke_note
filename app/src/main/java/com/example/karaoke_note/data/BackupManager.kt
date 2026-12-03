package com.example.karaoke_note.data

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonDeserializer
import com.google.gson.JsonPrimitive
import com.google.gson.JsonSerializer
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class BackupData(
    val version: Int,
    val songScores: List<SongScore>,
    val songs: List<Song>,
    val artists: List<Artist>
)

private data class RawBackupVersion(
    val version: Int?
)

private data class RawBackupDataV4(
    val version: Int?,
    val songScores: List<SongScore>?,
    val songs: List<Song>?,
    val artists: List<Artist>?
)

private fun createBackupGson(): Gson {
    val localDateSerializer = JsonSerializer<LocalDate> { src, _, _ ->
        JsonPrimitive(src.format(DateTimeFormatter.ISO_LOCAL_DATE))
    }
    val localDateDeserializer = JsonDeserializer { json, _, _ ->
        LocalDate.parse(json.asJsonPrimitive.asString, DateTimeFormatter.ISO_LOCAL_DATE)
    }
    return GsonBuilder()
        .registerTypeAdapter(LocalDate::class.java, localDateSerializer)
        .registerTypeAdapter(LocalDate::class.java, localDateDeserializer)
        .create()
}

fun exportBackupJson(
    songDao: SongDao,
    songScoreDao: SongScoreDao,
    artistDao: ArtistDao
): String {
    val songScores = songScoreDao.getAll()
    val songs = songDao.getAllSongs()
    val artists = artistDao.getAllArtistsList()

    val exportData = BackupData(
        version = DATABASE_VERSION,
        songScores = songScores,
        songs = songs,
        artists = artists
    )
    return createBackupGson().toJson(exportData)
}

fun importBackupJson(
    json: String,
    songDao: SongDao,
    songScoreDao: SongScoreDao,
    artistDao: ArtistDao
) {
    val gson = createBackupGson()
    val versionInfo = gson.fromJson(json, RawBackupVersion::class.java)
        ?: throw IllegalArgumentException("Invalid backup JSON")
    val version = versionInfo.version
        ?: throw IllegalArgumentException("Missing 'version' field in backup JSON")

    when (version) {
        4 -> {
            val rawData = gson.fromJson(json, RawBackupDataV4::class.java)
                ?: throw IllegalArgumentException("Invalid backup JSON")
            val artists = rawData.artists
                ?: throw IllegalArgumentException("Missing 'artists' field in backup JSON")
            val songs = rawData.songs
                ?: throw IllegalArgumentException("Missing 'songs' field in backup JSON")
            val songScores = rawData.songScores
                ?: throw IllegalArgumentException("Missing 'songScores' field in backup JSON")

            // IDが混在するとおかしくなるのでデータベースをクリア
            songScoreDao.clearAllSongScores()
            songDao.clearAllSongs()
            artistDao.clearAllArtists()

            // データベースにインポート
            artistDao.insertAll(artists)
            songDao.insertAll(songs)
            songScoreDao.insertAll(songScores)
        }
        else -> {
            throw IllegalArgumentException("Unsupported version: $version")
        }
    }
}
