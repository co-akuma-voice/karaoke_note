package com.example.karaoke_note.data

import com.google.gson.JsonParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BackupManagerTest {

    private class FakeArtistDao(
        initial: List<Artist> = emptyList(),
        private val operationLog: MutableList<String> = mutableListOf()
    ) : ArtistDao {
        val items = initial.toMutableList()

        override fun insertUnique(artist: Artist): Long {
            items.add(artist)
            return artist.id
        }

        override fun insertAll(artists: List<Artist>) {
            operationLog.add("insertArtists")
            items.addAll(artists)
        }

        override fun getByName(name: String): Artist? = items.firstOrNull { it.name == name }
        override fun getNameById(id: Long): String? = items.firstOrNull { it.id == id }?.name
        override fun get(id: Long): Artist? = items.firstOrNull { it.id == id }
        override fun delete(id: Long) { items.removeAll { it.id == id } }
        override fun updateName(id: Long, name: String) {}
        override fun updateIcon(id: Long, icon: Int) {}

        override fun clearAllArtists() {
            operationLog.add("clearArtists")
            items.clear()
        }

        override fun getAllArtists(): Flow<List<Artist>> = flowOf(items.toList())
        override fun getAllArtistsList(): List<Artist> = items.toList()
        override fun getArtistsWithSongs(): Flow<List<Artist>> = flowOf(items.toList())
    }

    private class FakeSongDao(
        initial: List<Song> = emptyList(),
        private val operationLog: MutableList<String> = mutableListOf()
    ) : SongDao {
        val items = initial.toMutableList()

        override fun getAllSongs(): List<Song> = items.toList()
        override fun getSongId(title: String, artistId: Long): Long? =
            items.firstOrNull { it.title == title && it.artistId == artistId }?.id
        override fun getSong(title: String, artistId: Long): Song? =
            items.firstOrNull { it.title == title && it.artistId == artistId }
        override fun getSong(id: Long): Song? = items.firstOrNull { it.id == id }
        override fun getSongsByArtist(artistId: Long): Flow<List<Song>> =
            flowOf(items.filter { it.artistId == artistId })
        override suspend fun countSongsForArtist(artistId: Long): Int =
            items.count { it.artistId == artistId }
        override fun delete(id: Long) { items.removeAll { it.id == id } }
        override fun updateTitle(id: Long, title: String) {}
        override fun insertUniqueSong(song: Song): Long {
            items.add(song)
            return song.id
        }

        override fun insertAll(songs: List<Song>) {
            operationLog.add("insertSongs")
            items.addAll(songs)
        }

        override fun clearAllSongs() {
            operationLog.add("clearSongs")
            items.clear()
        }

        override fun getSongsWithScores(artistId: Long): Flow<List<Song>> = flowOf(emptyList())
        override fun getAllSongsWithScores(): Flow<List<Song>> = flowOf(emptyList())
    }

    private class FakeSongScoreDao(
        initial: List<SongScore> = emptyList(),
        private val operationLog: MutableList<String> = mutableListOf()
    ) : SongScoreDao {
        val items = initial.toMutableList()

        override fun getScoresForSong(songId: Long): Flow<List<SongScore>> =
            flowOf(items.filter { it.songId == songId })
        override fun getLatestScores(limit: Int, offset: Int): List<SongScore> = items.toList()
        override fun findSongScore(
            songId: Long,
            date: LocalDate,
            score: Float,
            key: Int,
            comment: String,
            gameKind: GameKind
        ): SongScore? = null
        override fun getHighestScoreBySongId(songId: Long): SongScore? = null
        override fun getHighestScoreBySongIdAndGameKinds(
            songId: Long,
            gameKinds: List<GameKind>
        ): SongScore? = null
        override fun getMostRecentDate(songId: Long): LocalDate? = null
        override fun getLatestScoresByText(
            searchQuery: String,
            limit: Int,
            offset: Int
        ): List<SongScore> = emptyList()
        override fun update(songScore: SongScore): Int = 0
        override fun insert(songScore: SongScore) { items.add(songScore) }
        override fun deleteSongScore(id: Long) { items.removeAll { it.id == id } }
        override suspend fun countScoresForSong(songId: Long): Int =
            items.count { it.songId == songId }
        override fun getAll(): List<SongScore> = items.toList()

        override fun insertAll(songScores: List<SongScore>) {
            operationLog.add("insertSongScores")
            items.addAll(songScores)
        }

        override fun clearAllSongScores() {
            operationLog.add("clearSongScores")
            items.clear()
        }

        override fun getAll0Scores(): Flow<List<SongScore>> = flowOf(emptyList())
    }

    @Test
    fun exportBackupJson_includesArtistsAsJsonArray() {
        val artists = listOf(
            Artist(id = 1, name = "Ado", icon = 2),
            Artist(id = 2, name = "YOASOBI", icon = 5)
        )
        val songs = listOf(
            Song(id = 10, title = "うっせぇわ", artistId = 1),
            Song(id = 11, title = "アイドル", artistId = 2)
        )
        val scores = listOf(
            SongScore(
                id = 100,
                songId = 10,
                date = LocalDate.of(2026, 3, 21),
                score = 94.567f,
                key = -2,
                comment = "高音いい感じ",
                gameKind = GameKind.DAM_PRECISE_SCORING_AI_HEART
            )
        )

        val json = exportBackupJson(
            songDao = FakeSongDao(songs),
            songScoreDao = FakeSongScoreDao(scores),
            artistDao = FakeArtistDao(artists)
        )

        val root = JsonParser.parseString(json).asJsonObject
        assertEquals(DATABASE_VERSION, root.get("version").asInt)
        assertTrue(root.get("artists").isJsonArray)
        val artistsArray = root.getAsJsonArray("artists")
        assertEquals(2, artistsArray.size())
        assertEquals(1L, artistsArray[0].asJsonObject.get("id").asLong)
        assertEquals("Ado", artistsArray[0].asJsonObject.get("name").asString)
        assertEquals(2, artistsArray[0].asJsonObject.get("icon").asInt)
        assertEquals(2L, artistsArray[1].asJsonObject.get("id").asLong)
        assertEquals("YOASOBI", artistsArray[1].asJsonObject.get("name").asString)
        assertEquals(5, artistsArray[1].asJsonObject.get("icon").asInt)

        val scoresArray = root.getAsJsonArray("songScores")
        assertEquals("2026-03-21", scoresArray[0].asJsonObject.get("date").asString)
        assertEquals("DAM_PRECISE_SCORING_AI_HEART", scoresArray[0].asJsonObject.get("gameKind").asString)
    }

    @Test
    fun exportAndImport_roundTripsArtistsSongsAndScores() {
        val sourceArtists = listOf(
            Artist(id = 1, name = "米津玄師", icon = 1),
            Artist(id = 3, name = "Vaundy", icon = 4)
        )
        val sourceSongs = listOf(
            Song(id = 10, title = "Lemon", artistId = 1),
            Song(id = 20, title = "怪獣の花唄", artistId = 3)
        )
        val sourceScores = listOf(
            SongScore(
                id = 100,
                songId = 10,
                date = LocalDate.of(2025, 12, 1),
                score = 92.345f,
                key = 0,
                comment = "安定",
                gameKind = GameKind.JOY_NATIONAL_SCORING_GP
            ),
            SongScore(
                id = 101,
                songId = 20,
                date = LocalDate.of(2026, 1, 15),
                score = 96.123f,
                key = 2,
                comment = "サビ伸びた",
                gameKind = GameKind.DAM_PRECISE_SCORING_AI
            )
        )

        val json = exportBackupJson(
            songDao = FakeSongDao(sourceSongs),
            songScoreDao = FakeSongScoreDao(sourceScores),
            artistDao = FakeArtistDao(sourceArtists)
        )

        val operationLog = mutableListOf<String>()
        val targetArtistDao = FakeArtistDao(
            initial = listOf(Artist(id = 99, name = "Old Artist", icon = 0)),
            operationLog = operationLog
        )
        val targetSongDao = FakeSongDao(
            initial = listOf(Song(id = 99, title = "Old Song", artistId = 99)),
            operationLog = operationLog
        )
        val targetScoreDao = FakeSongScoreDao(
            initial = listOf(
                SongScore(
                    id = 99,
                    songId = 99,
                    date = LocalDate.of(2020, 1, 1),
                    score = 70.0f,
                    key = 0,
                    comment = "old",
                    gameKind = GameKind.JOY_NATIONAL_SCORING_GP
                )
            ),
            operationLog = operationLog
        )

        importBackupJson(json, targetSongDao, targetScoreDao, targetArtistDao)

        assertEquals(sourceArtists, targetArtistDao.items)
        assertEquals(sourceSongs, targetSongDao.items)
        assertEquals(sourceScores, targetScoreDao.items)
        assertEquals(
            listOf(
                "clearSongScores",
                "clearSongs",
                "clearArtists",
                "insertArtists",
                "insertSongs",
                "insertSongScores"
            ),
            operationLog
        )
    }

    @Test
    fun importBackupJson_invalidArtistsObjectDoesNotClearExistingData() {
        val existingArtists = listOf(Artist(id = 1, name = "Existing", icon = 0))
        val existingSongs = listOf(Song(id = 1, title = "Song", artistId = 1))
        val existingScores = listOf(
            SongScore(
                id = 1,
                songId = 1,
                date = LocalDate.of(2026, 1, 1),
                score = 88.0f,
                key = 0,
                comment = "",
                gameKind = GameKind.JOY_NATIONAL_SCORING_GP
            )
        )

        val artistDao = FakeArtistDao(existingArtists)
        val songDao = FakeSongDao(existingSongs)
        val scoreDao = FakeSongScoreDao(existingScores)

        val brokenJson = """{"version":4,"songScores":[],"songs":[],"artists":{}}"""

        var thrown: Exception? = null
        try {
            importBackupJson(brokenJson, songDao, scoreDao, artistDao)
        } catch (e: Exception) {
            thrown = e
        }

        assertTrue(thrown != null)
        assertEquals(existingArtists, artistDao.items)
        assertEquals(existingSongs, songDao.items)
        assertEquals(existingScores, scoreDao.items)
    }

    @Test
    fun importBackupJson_missingArtistsFieldDoesNotClearExistingData() {
        val existingArtists = listOf(Artist(id = 1, name = "Existing", icon = 0))
        val artistDao = FakeArtistDao(existingArtists)
        val songDao = FakeSongDao()
        val scoreDao = FakeSongScoreDao()

        val missingArtistsJson = """{"version":4,"songScores":[],"songs":[]}"""

        var thrown: Exception? = null
        try {
            importBackupJson(missingArtistsJson, songDao, scoreDao, artistDao)
        } catch (e: Exception) {
            thrown = e
        }

        assertTrue(thrown is IllegalArgumentException)
        assertEquals(existingArtists, artistDao.items)
    }
}
