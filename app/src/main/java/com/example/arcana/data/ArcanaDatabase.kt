package com.example.arcana.data

import android.content.Context
import androidx.room.*
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "saved_sessions")
data class SavedSessionEntity(
    @PrimaryKey val sessionKey: String, // "en_casa" or "solo_tool"
    val jsonState: String,
    val undoStackJson: String,
    val summaryLabel: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "skill_preferences")
data class SkillPreferenceEntity(
    @PrimaryKey val slotNumber: Int,
    val enabled: Boolean
)

@Entity(tableName = "random_cycles")
data class RandomCycleEntity(
    @PrimaryKey val signature: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Dao
interface ArcanaDao {
    @Query("SELECT * FROM saved_sessions WHERE sessionKey = :key LIMIT 1")
    fun observeSession(key: String): Flow<SavedSessionEntity?>

    @Query("SELECT * FROM saved_sessions WHERE sessionKey = :key LIMIT 1")
    suspend fun getSession(key: String): SavedSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSession(entity: SavedSessionEntity)

    @Query("DELETE FROM saved_sessions WHERE sessionKey = :key")
    suspend fun deleteSession(key: String)

    @Query("SELECT * FROM skill_preferences")
    fun observeSkillPreferences(): Flow<List<SkillPreferenceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSkillPreference(pref: SkillPreferenceEntity)

    @Query("SELECT signature FROM random_cycles")
    suspend fun getCycleSignatures(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCycleSignature(entity: RandomCycleEntity)

    @Query("DELETE FROM random_cycles")
    suspend fun clearCycleSignatures()
}

@Database(
    entities = [
        SavedSessionEntity::class,
        SkillPreferenceEntity::class,
        RandomCycleEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ArcanaDatabase : RoomDatabase() {
    abstract fun arcanaDao(): ArcanaDao

    companion object {
        @Volatile
        private var INSTANCE: ArcanaDatabase? = null

        fun getInstance(context: Context): ArcanaDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ArcanaDatabase::class.java,
                    "arcana_grimoire.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
    }
}

class ArcanaRepository(private val dao: ArcanaDao) {
    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val enCasaAdapter = moshi.adapter(EnCasaGameState::class.java)
    private val toolAdapter = moshi.adapter(ToolMatchState::class.java)
    private val enCasaListAdapter = moshi.adapter<List<EnCasaGameState>>(
        com.squareup.moshi.Types.newParameterizedType(List::class.java, EnCasaGameState::class.java)
    )
    private val toolListAdapter = moshi.adapter<List<ToolMatchState>>(
        com.squareup.moshi.Types.newParameterizedType(List::class.java, ToolMatchState::class.java)
    )

    val enCasaSession: Flow<SavedSessionEntity?> = dao.observeSession(KEY_EN_CASA)
    val toolSession: Flow<SavedSessionEntity?> = dao.observeSession(KEY_SOLO_TOOL)
    val skillPreferences: Flow<List<SkillPreferenceEntity>> = dao.observeSkillPreferences()

    suspend fun saveEnCasa(state: EnCasaGameState, undoStack: List<EnCasaGameState>) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val json = enCasaAdapter.toJson(state)
            val undoJson = enCasaListAdapter.toJson(undoStack.takeLast(6))
            val label = "${state.players.size} jugadores · Turno ${state.turnNumber}"
            dao.saveSession(
                SavedSessionEntity(
                    sessionKey = KEY_EN_CASA,
                    jsonState = json,
                    undoStackJson = undoJson,
                    summaryLabel = label
                )
            )
        }
    }

    suspend fun loadEnCasa(): Pair<EnCasaGameState, List<EnCasaGameState>>? =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val entity = dao.getSession(KEY_EN_CASA) ?: return@withContext null
            val state = runCatching { enCasaAdapter.fromJson(entity.jsonState) }.getOrNull() ?: return@withContext null
            val stack = runCatching { enCasaListAdapter.fromJson(entity.undoStackJson) }.getOrNull().orEmpty()
            state to stack
        }

    suspend fun clearEnCasa() = dao.deleteSession(KEY_EN_CASA)

    suspend fun saveTool(state: ToolMatchState, undoStack: List<ToolMatchState>) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val json = toolAdapter.toJson(state)
            val undoJson = toolListAdapter.toJson(undoStack.takeLast(12))
            val label = "${state.matchName} · ${state.players.size} jug. · T${state.turnNumber}"
            dao.saveSession(
                SavedSessionEntity(
                    sessionKey = KEY_SOLO_TOOL,
                    jsonState = json,
                    undoStackJson = undoJson,
                    summaryLabel = label
                )
            )
        }
    }

    suspend fun loadTool(): Pair<ToolMatchState, List<ToolMatchState>>? =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val entity = dao.getSession(KEY_SOLO_TOOL) ?: return@withContext null
            val state = runCatching { toolAdapter.fromJson(entity.jsonState) }.getOrNull() ?: return@withContext null
            val stack = runCatching { toolListAdapter.fromJson(entity.undoStackJson) }.getOrNull().orEmpty()
            state to stack
        }

    suspend fun clearTool() = dao.deleteSession(KEY_SOLO_TOOL)

    suspend fun setSkillEnabled(slotNumber: Int, enabled: Boolean) {
        dao.saveSkillPreference(SkillPreferenceEntity(slotNumber, enabled))
    }

    suspend fun getCycleSignatures(): Set<String> = dao.getCycleSignatures().toSet()

    suspend fun recordCycleSignature(signature: String, resetCycle: Boolean) {
        if (resetCycle) dao.clearCycleSignatures()
        dao.insertCycleSignature(RandomCycleEntity(signature))
    }

    companion object {
        const val KEY_EN_CASA = "en_casa"
        const val KEY_SOLO_TOOL = "solo_tool"
    }
}
