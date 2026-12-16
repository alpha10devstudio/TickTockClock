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

data class DhikrTextItem(
    val id: String,
    val arabic: String,
    val meaningBn: String,
    val audioPath: String
)

data class NameItem(
    val id: String,
    val number: Int,
    val arabic: String,
    val transliteration: String,
    val meaningEn: String,
    val meaningBn: String,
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
    val label: String,
    val arabic: String,
    val meaningBn: String
)

object DhikrCatalogRepository {

    @Volatile
    private var cachedPresets: List<DhikrPreset>? = null

    @Volatile
    private var cachedNames: List<NameItem>? = null

    @Volatile
    private var cachedTahlilPattern: Tahlil100Pattern? = null

    @Volatile
    private var cachedItemsByAudio: Map<String, DhikrTextItem>? = null

    @Synchronized
    fun ensureLoaded(context: Context) {
        if (cachedPresets != null && cachedNames != null && cachedTahlilPattern != null && cachedItemsByAudio != null) return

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

    fun getTextByAudio(context: Context, audioPath: String): DhikrTextItem? {
        ensureLoaded(context)
        return cachedItemsByAudio?.get(audioPath)
    }

    fun getDefaultDisplayForPreset(context: Context, presetId: String): Pair<String, String> {
        ensureLoaded(context)
        val preset = getPresetById(context, presetId)
        return when (preset.type) {
            PresetType.SINGLE_LOOP -> {
                val item = preset.audioPath?.let { getTextByAudio(context, it) }
                val arabic = item?.arabic ?: "لَا إِلٰهَ إِلَّا اللّٰهُ"
                val meaningBn = item?.meaningBn ?: preset.subtitle
                arabic to meaningBn
            }

            PresetType.TASBIH_MIX -> {
                "سُبْحَانَ اللّٰهِ • الْحَمْدُ لِلّٰهِ • اللّٰهُ أَكْبَرُ" to
                    "সুবহানাল্লাহ • আলহামদুলিল্লাহ • আল্লাহু আকবার"
            }

            PresetType.NAMES_SEQUENCE -> {
                val first = getNamesSequence(context).firstOrNull()
                if (first != null) {
                    first.arabic to first.meaningBn
                } else {
                    "اللّٰهُ • الرَّحْمَنُ • الرَّحِيمُ" to "আল্লাহর ৯৯টি পবিত্র নাম (আসমাউল হুসনা)"
                }
            }
        }
    }

    fun buildPlaybackQueue(context: Context, preset: DhikrPreset): List<PlaybackTrackStep> {
        ensureLoaded(context)
        return when (preset.type) {
            PresetType.SINGLE_LOOP -> {
                if (preset.supportsTahlil100 && AsSaahPrefs.isTahlil100PatternEnabled(context)) {
                    val pattern = getTahlil100Pattern(context)
                    val baseText = getTextByAudio(context, pattern.baseAudio)
                    val finalText = getTextByAudio(context, pattern.finalAudio)
                    val list = ArrayList<PlaybackTrackStep>(pattern.baseCount + pattern.finalCount)
                    repeat(pattern.baseCount) { idx ->
                        list.add(
                            PlaybackTrackStep(
                                audioAssetPath = pattern.baseAudio,
                                label = "${preset.titleBn} (${idx + 1}/100)",
                                arabic = baseText?.arabic ?: "لَا إِلٰهَ إِلَّا اللّٰهُ",
                                meaningBn = baseText?.meaningBn ?: "আল্লাহ ছাড়া কোনো সত্য উপাস্য নেই"
                            )
                        )
                    }
                    repeat(pattern.finalCount) {
                        list.add(
                            PlaybackTrackStep(
                                audioAssetPath = pattern.finalAudio,
                                label = "কালিমা তাইয়্যিবা (100/100)",
                                arabic = finalText?.arabic
                                    ?: "لَا إِلٰهَ إِلَّا اللّٰهُ مُحَمَّدٌ رَسُولُ اللّٰهِ صَلَّى اللّٰهُ عَلَيْهِ وَسَلَّمَ",
                                meaningBn = finalText?.meaningBn
                                    ?: "আল্লাহ ছাড়া কোনো উপাস্য নেই, মুহাম্মাদ (সা.) আল্লাহর রাসূল"
                            )
                        )
                    }
                    list
                } else {
                    val path = preset.audioPath ?: "audio/dhikr/01_la_ilaha_illallah.mp3"
                    val item = getTextByAudio(context, path)
                    listOf(
                        PlaybackTrackStep(
                            audioAssetPath = path,
                            label = preset.titleBn,
                            arabic = item?.arabic ?: preset.titleBn,
                            meaningBn = item?.meaningBn ?: preset.subtitle
                        )
                    )
                }
            }

            PresetType.TASBIH_MIX -> {
                val counts = AsSaahPrefs.getTasbihMixCounts(context, preset.id)
                val queue = mutableListOf<PlaybackTrackStep>()
                val stepCounts = listOf(counts.subhanallah, counts.alhamdulillah, counts.allahuAkbar)
                preset.steps.forEachIndexed { i, step ->
                    val repeatCount = stepCounts.getOrElse(i) { step.defaultCount }
                    val item = getTextByAudio(context, step.audioPath)
                    repeat(repeatCount) { num ->
                        queue.add(
                            PlaybackTrackStep(
                                audioAssetPath = step.audioPath,
                                label = "${step.labelBn} (${num + 1}/$repeatCount)",
                                arabic = item?.arabic ?: step.labelBn,
                                meaningBn = item?.meaningBn ?: preset.subtitle
                            )
                        )
                    }
                }
                if (queue.isEmpty()) {
                    val fallback = getTextByAudio(context, "audio/dhikr/03_subhanallah.mp3")
                    listOf(
                        PlaybackTrackStep(
                            audioAssetPath = "audio/dhikr/03_subhanallah.mp3",
                            label = preset.titleBn,
                            arabic = fallback?.arabic ?: "سُبْحَانَ اللّٰهِ",
                            meaningBn = fallback?.meaningBn ?: "আল্লাহ পবিত্র ও মহান"
                        )
                    )
                } else {
                    queue
                }
            }

            PresetType.NAMES_SEQUENCE -> {
                val names = getNamesSequence(context)
                names.map { item ->
                    PlaybackTrackStep(
                        audioAssetPath = item.audioPath,
                        label = "${item.number}. ${item.transliteration}",
                        arabic = item.arabic,
                        meaningBn = "${item.number}. ${item.meaningBn}"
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
        val itemsByAudio = mutableMapOf<String, DhikrTextItem>()

        for (i in 0 until categories.length()) {
            val cat = categories.getJSONObject(i)
            val catId = cat.getString("id")
            val items = cat.getJSONArray("items")
            for (j in 0 until items.length()) {
                val item = items.getJSONObject(j)
                val id = item.getString("id")
                val arabic = item.getString("arabic")
                val meaningEn = item.optString("meaning_en", "")
                val meaningBn = item.optString("meaning_bn", "").ifBlank { meaningEn }
                val audioPath = item.getString("audio")

                itemsByAudio[audioPath] = DhikrTextItem(
                    id = id,
                    arabic = arabic,
                    meaningBn = meaningBn,
                    audioPath = audioPath
                )

                if (catId == "names_of_allah") {
                    names.add(
                        NameItem(
                            id = id,
                            number = item.getInt("number"),
                            arabic = arabic,
                            transliteration = item.optString("transliteration", ""),
                            meaningEn = meaningEn,
                            meaningBn = meaningBn,
                            audioPath = audioPath
                        )
                    )
                }
            }
        }
        cachedItemsByAudio = itemsByAudio
        cachedNames = names.sortedBy { it.number }
    }
}
