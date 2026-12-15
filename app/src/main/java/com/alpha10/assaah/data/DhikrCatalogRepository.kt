package com.alpha10.assaah.data

import android.content.Context
import com.alpha10.assaah.R
import org.json.JSONObject

enum class PresetType {
    SINGLE_LOOP,
    TASBIH_MIX,
    NAMES_SEQUENCE
}

data class TasbihStepConfig(
    val key: String,
    val labelBn: String,
    val audioPath: String,
    val defaultCount: Int,
    val minCount: Int,
    val maxCount: Int
)

data class DhikrPreset(
    val index: Int,
    val id: String,
    val type: PresetType,
    val titleBn: String,
    val subtitle: String,
    val audioPath: String?,
    val supportsTahlil100: Boolean,
    val steps: List<TasbihStepConfig>,
    val categoryId: String?
)

data class NameItem(
    val id: String,
    val number: Int,
    val arabic: String,
    val transliteration: String,
    val meaningEn: String,
    val audioPath: String
)

data class Tahlil100Pattern(
    val baseAudio: String,
    val baseCount: Int,
    val finalAudio: String,
    val finalCount: Int
)

data class PlaybackTrackStep(
    val audioAssetPath: String,
    val label: String
)

object DhikrCatalogRepository {

    @Volatile
    private var cachedPresets: List<DhikrPreset>? = null

    @Volatile
    private var cachedNames: List<NameItem>? = null

    @Volatile
    private var cachedTahlilPattern: Tahlil100Pattern? = null

    @Synchronized
    fun ensureLoaded(context: Context) {
        if (cachedPresets != null && cachedNames != null && cachedTahlilPattern != null) return

        val presetsJsonText = context.resources.openRawResource(R.raw.assaah_presets)
            .bufferedReader().use { it.readText() }
        val namesJsonText = context.resources.openRawResource(R.raw.dhikr_and_names)
            .bufferedReader().use { it.readText() }

        parsePresetsJson(presetsJsonText)
        parseNamesJson(namesJsonText)
    }

    fun getPresets(context: Context): List<DhikrPreset> {
        ensureLoaded(context)
        return cachedPresets ?: emptyList()
    }

    fun getPresetById(context: Context, id: String): DhikrPreset {
        val all = getPresets(context)
        return all.firstOrNull { it.id == id } ?: all.first()
    }

    fun getNamesSequence(context: Context): List<NameItem> {
        ensureLoaded(context)
        return cachedNames ?: emptyList()
    }

    fun getTahlil100Pattern(context: Context): Tahlil100Pattern {
        ensureLoaded(context)
        return cachedTahlilPattern ?: Tahlil100Pattern(
            baseAudio = "audio/dhikr/01_la_ilaha_illallah.mp3",
            baseCount = 99,
            finalAudio = "audio/dhikr/02_kalima_tayyiba.mp3",
            finalCount = 1
        )
    }

    fun buildPlaybackQueue(context: Context, preset: DhikrPreset): List<PlaybackTrackStep> {
        return when (preset.type) {
            PresetType.SINGLE_LOOP -> {
                if (preset.supportsTahlil100 && AsSaahPrefs.isTahlil100PatternEnabled(context)) {
                    val pattern = getTahlil100Pattern(context)
                    val list = ArrayList<PlaybackTrackStep>(pattern.baseCount + pattern.finalCount)
                    repeat(pattern.baseCount) { idx ->
                        list.add(PlaybackTrackStep(pattern.baseAudio, "${preset.titleBn} (${idx + 1}/100)"))
                    }
                    repeat(pattern.finalCount) {
                        list.add(PlaybackTrackStep(pattern.finalAudio, "কালিমা তাইয়্যিবা (100/100)"))
                    }
                    list
                } else {
                    val path = preset.audioPath ?: "audio/dhikr/01_la_ilaha_illallah.mp3"
                    listOf(PlaybackTrackStep(path, preset.titleBn))
                }
            }

            PresetType.TASBIH_MIX -> {
                val counts = AsSaahPrefs.getTasbihMixCounts(context, preset.id)
                val queue = mutableListOf<PlaybackTrackStep>()
                val stepCounts = listOf(counts.subhanallah, counts.alhamdulillah, counts.allahuAkbar)
                preset.steps.forEachIndexed { i, step ->
                    val repeatCount = stepCounts.getOrElse(i) { step.defaultCount }
                    repeat(repeatCount) { num ->
                        queue.add(
                            PlaybackTrackStep(
                                step.audioPath,
                                "${step.labelBn} (${num + 1}/$repeatCount)"
                            )
                        )
                    }
                }
                if (queue.isEmpty()) {
                    listOf(PlaybackTrackStep("audio/dhikr/03_subhanallah.mp3", preset.titleBn))
                } else {
                    queue
                }
            }

            PresetType.NAMES_SEQUENCE -> {
                val names = getNamesSequence(context)
                names.map { item ->
                    PlaybackTrackStep(
                        item.audioPath,
                        "${item.number}. ${item.transliteration} (${item.arabic})"
                    )
                }
            }
        }
    }

    internal fun parsePresetsJson(jsonText: String) {
        val root = JSONObject(jsonText)
        val tahlilObj = root.optJSONObject("tahlil100Pattern")
        if (tahlilObj != null) {
            cachedTahlilPattern = Tahlil100Pattern(
                baseAudio = tahlilObj.getString("baseAudio"),
                baseCount = tahlilObj.optInt("baseCount", 99),
                finalAudio = tahlilObj.getString("finalAudio"),
                finalCount = tahlilObj.optInt("finalCount", 1)
            )
        }

        val presetsArray = root.getJSONArray("presets")
        val list = ArrayList<DhikrPreset>(presetsArray.length())
        for (i in 0 until presetsArray.length()) {
            val obj = presetsArray.getJSONObject(i)
            val typeStr = obj.getString("type")
            val type = when (typeStr) {
                "tasbih_mix" -> PresetType.TASBIH_MIX
                "names_sequence" -> PresetType.NAMES_SEQUENCE
                else -> PresetType.SINGLE_LOOP
            }

            val stepsList = mutableListOf<TasbihStepConfig>()
            val stepsArr = obj.optJSONArray("steps")
            if (stepsArr != null) {
                for (j in 0 until stepsArr.length()) {
                    val sObj = stepsArr.getJSONObject(j)
                    stepsList.add(
                        TasbihStepConfig(
                            key = sObj.getString("key"),
                            labelBn = sObj.getString("labelBn"),
                            audioPath = sObj.getString("audio"),
                            defaultCount = sObj.getInt("defaultCount"),
                            minCount = sObj.optInt("minCount", 1),
                            maxCount = sObj.optInt("maxCount", 999)
                        )
                    )
                }
            }

            list.add(
                DhikrPreset(
                    index = obj.getInt("index"),
                    id = obj.getString("id"),
                    type = type,
                    titleBn = obj.getString("titleBn"),
                    subtitle = obj.getString("subtitle"),
                    audioPath = if (obj.has("audio")) obj.getString("audio") else null,
                    supportsTahlil100 = obj.optBoolean("supportsTahlil100", false),
                    steps = stepsList,
                    categoryId = if (obj.has("categoryId")) obj.getString("categoryId") else null
                )
            )
        }
        cachedPresets = list
    }

    internal fun parseNamesJson(jsonText: String) {
        val root = JSONObject(jsonText)
        val categories = root.getJSONArray("categories")
        val names = mutableListOf<NameItem>()
        for (i in 0 until categories.length()) {
            val cat = categories.getJSONObject(i)
            if (cat.getString("id") == "names_of_allah") {
                val items = cat.getJSONArray("items")
                for (j in 0 until items.length()) {
                    val item = items.getJSONObject(j)
                    names.add(
                        NameItem(
                            id = item.getString("id"),
                            number = item.getInt("number"),
                            arabic = item.getString("arabic"),
                            transliteration = item.optString("transliteration", ""),
                            meaningEn = item.optString("meaning_en", ""),
                            audioPath = item.getString("audio")
                        )
                    )
                }
            }
        }
        cachedNames = names.sortedBy { it.number }
    }
}
