package app.lazydex.data.local

import androidx.sqlite.db.SupportSQLiteDatabase
import app.lazydex.data.local.dao.ActivityDao
import app.lazydex.data.local.dao.AppSettingDao
import app.lazydex.data.local.dao.MediaItemDao
import app.lazydex.data.local.dao.MediaLinkDao
import app.lazydex.data.local.dao.TypeConfigDao
import app.lazydex.data.local.entity.TypeConfigEntity
import app.lazydex.data.repository.MediaRepositoryImpl
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.sql.DriverManager

class TypeConfigManagementTest {

    private class InMemoryTypeConfigDao(
        private val onReassign: (String, String) -> Unit = { _, _ -> },
    ) : TypeConfigDao {
        private val rows = MutableStateFlow(
            listOf("NOVEL", "MANGA", "ANIME", "MOVIE", "TV", "GAME").mapIndexed { idx, id ->
                TypeConfigEntity(
                    id = id,
                    name = id.lowercase().replaceFirstChar { it.uppercase() },
                    icon = "book",
                    unitName = "Item",
                    actionVerb = "Track",
                    isBuiltIn = true,
                    isHidden = false,
                    sortOrder = idx,
                    createdAt = 0L,
                    updatedAt = 0L,
                )
            }
        )

        override fun observeTopLevelTypes(): Flow<List<TypeConfigEntity>> = rows
        override suspend fun getAll(): List<TypeConfigEntity> = rows.value.sortedBy { it.sortOrder }
        override suspend fun getById(id: String): TypeConfigEntity? =
            rows.value.firstOrNull { it.id.equals(id, ignoreCase = true) }

        override suspend fun countVisible(): Int = rows.value.count { !it.isHidden }

        override suspend fun upsert(entity: TypeConfigEntity) {
            rows.value = (rows.value.filterNot { it.id == entity.id } + entity).sortedBy { it.sortOrder }
        }

        override suspend fun updateMetadata(
            id: String,
            name: String,
            unitName: String,
            actionVerb: String,
            icon: String,
            now: Long,
        ) {
            rows.value = rows.value.map {
                if (it.id == id) it.copy(name = name, unitName = unitName, actionVerb = actionVerb, icon = icon, updatedAt = now)
                else it
            }
        }

        override suspend fun setHidden(id: String, hidden: Boolean, now: Long) {
            rows.value = rows.value.map {
                if (it.id == id) it.copy(isHidden = hidden, updatedAt = now) else it
            }
        }

        override suspend fun updateSortOrder(id: String, sortOrder: Int, now: Long) {
            rows.value = rows.value.map {
                if (it.id == id) it.copy(sortOrder = sortOrder, updatedAt = now) else it
            }.sortedBy { it.sortOrder }
        }

        override suspend fun reorderAll(orderedIds: List<String>, now: Long) {
            val rank = orderedIds.withIndex().associate { (i, id) -> id to i }
            rows.value = rows.value.map {
                val nextOrder = rank[it.id] ?: it.sortOrder
                it.copy(sortOrder = nextOrder, updatedAt = now)
            }.sortedBy { it.sortOrder }
        }

        override suspend fun reassignMediaType(oldType: String, newType: String, now: Long) {
            onReassign(oldType, newType)
        }

        override suspend fun deleteCustomById(id: String): Int {
            val before = rows.value.size
            rows.value = rows.value.filterNot { it.id == id && !it.isBuiltIn }
            return before - rows.value.size
        }
    }

    private inline fun <reified T> noOpDao(): T = Proxy.newProxyInstance(
        T::class.java.classLoader,
        arrayOf(T::class.java),
    ) { _, _, _ -> null } as T

    @Test
    fun `MIGRATION_1_2 creates type_configs and seeds all six built-in types`() {
        val connection = DriverManager.getConnection("jdbc:sqlite::memory:")
        val statement = connection.createStatement()
        val dbProxy = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java),
        ) { _, method, args ->
            if (method.name == "execSQL" && args != null && args.isNotEmpty()) {
                statement.execute(args[0].toString())
            }
            null
        } as SupportSQLiteDatabase

        LazyDexDatabase.MIGRATION_1_2.migrate(dbProxy)

        val rs = statement.executeQuery("SELECT id, isBuiltIn, isHidden, sortOrder FROM type_configs ORDER BY sortOrder ASC")
        val ids = mutableListOf<String>()
        while (rs.next()) {
            ids += rs.getString("id")
            assertEquals(1, rs.getInt("isBuiltIn"))
            assertEquals(0, rs.getInt("isHidden"))
        }
        assertEquals(listOf("NOVEL", "MANGA", "ANIME", "MOVIE", "TV", "GAME"), ids)

        statement.close()
        connection.close()
    }

    @Test
    fun `createCustomType rejects Novel in any case and duplicate names`() = runTest {
        val typeDao = InMemoryTypeConfigDao()
        val repo = MediaRepositoryImpl(
            dao = noOpDao<MediaItemDao>(),
            linkDao = noOpDao<MediaLinkDao>(),
            activityDao = noOpDao<ActivityDao>(),
            settingDao = noOpDao<AppSettingDao>(),
            typeConfigDao = typeDao,
        )

        listOf("Novel", "NOVEL", "novel", "  nOvEl  ", "Manga", "anime").forEach { reserved ->
            var threw = false
            try {
                repo.createCustomType(name = reserved, unitName = "Book", actionVerb = "Read", icon = "book")
            } catch (_: IllegalArgumentException) {
                threw = true
            }
            assertTrue("Expected reserved name rejection for '$reserved'", threw)
        }

        val created = repo.createCustomType(name = "Audiobooks", unitName = "Hour", actionVerb = "Listen", icon = "headphones")
        assertFalse(created.isBuiltIn)
        assertEquals("Audiobooks", created.name)

        var dupThrew = false
        try {
            repo.createCustomType(name = "audiobooks", unitName = "Hour", actionVerb = "Listen", icon = "headphones")
        } catch (_: IllegalArgumentException) {
            dupThrew = true
        }
        assertTrue(dupThrew)
    }

    @Test
    fun `built-in types cannot be deleted and custom deletion reassigns items to NOVEL`() = runTest {
        var reassignedFrom: String? = null
        var reassignedTo: String? = null
        val typeDao = InMemoryTypeConfigDao(
            onReassign = { old, new ->
                reassignedFrom = old
                reassignedTo = new
            }
        )

        val repo = MediaRepositoryImpl(
            dao = noOpDao(),
            linkDao = noOpDao(),
            activityDao = noOpDao(),
            settingDao = noOpDao(),
            typeConfigDao = typeDao,
        )

        var builtInThrew = false
        try {
            repo.deleteCustomType("NOVEL")
        } catch (_: IllegalArgumentException) {
            builtInThrew = true
        }
        assertTrue(builtInThrew)

        val custom = repo.createCustomType("Podcasts", "Episode", "Listen", "headphones")
        repo.deleteCustomType(custom.id)

        assertEquals(custom.id, reassignedFrom)
        assertEquals("NOVEL", reassignedTo)
        assertEquals(null, typeDao.getById(custom.id))
    }

    @Test
    fun `reorderTypes persists custom order and setTypeHidden guards last visible type`() = runTest {
        val typeDao = InMemoryTypeConfigDao()
        val repo = MediaRepositoryImpl(
            dao = noOpDao(),
            linkDao = noOpDao(),
            activityDao = noOpDao(),
            settingDao = noOpDao(),
            typeConfigDao = typeDao,
        )

        repo.reorderTypes(listOf("GAME", "TV", "MOVIE", "ANIME", "MANGA", "NOVEL"))
        val reordered = repo.observeTopLevelTypes().first()
        assertEquals("GAME", reordered.first().id)
        assertEquals("NOVEL", reordered.last().id)

        listOf("GAME", "TV", "MOVIE", "ANIME", "MANGA").forEach { id ->
            repo.setTypeHidden(id, true)
        }
        var lastVisibleThrew = false
        try {
            repo.setTypeHidden("NOVEL", true)
        } catch (_: IllegalStateException) {
            lastVisibleThrew = true
        }
        assertTrue(lastVisibleThrew)
    }
}
