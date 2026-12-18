package com.yywspace.anethack.gamedata

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.yywspace.anethack.BuildConfig
import com.yywspace.anethack.log.AppLog

/**
 * 只负责读取游戏资料，不做业务判断。
 *
 * 基底数据来自 assets/gamedata：
 * - enums.json：所有枚举型展示字段的规范取值；
 * - monsters.json / items 目录：怪物与物品的结构、数值资料。
 *
 * 各语言的显示映射与解析规则来自 assets/gamedata-i18n/<locale>：
 * - terms.json：枚举值到当前语言显示文字的映射；
 * - parsing_rules.json：当前核心语言的交易、类别解析规则；
 * - en / zh 的 monsters.json：PM ID → 主名称与别名
 * - en / zh 的 items.json：物品枚举 ID → 名称与外观
 *
 * 第一次使用时加载一次并缓存。
 */
object GameData {

    private const val ASSET_DIR = "gamedata"
    private const val I18N_DIR = "gamedata-i18n"
    private const val EN_LOCALE = "en"
    private const val ZH_LOCALE = "zh"
    private const val RULES_FILE = "parsing_rules.json"
    private const val TERMS_FILE = "terms.json"
    private const val ENUMS_FILE = "enums.json"
    private const val MONSTERS_FILE = "monsters.json"
    private const val ITEMS_DIR = "items"

    private data class ItemTranslation(
        val name: String,
        val appearance: String? = null
    )

    private data class MonsterNameTranslation(
        val name: String = "",
        val aliases: List<String> = emptyList()
    )

    private data class PropertyTranslations(
        val materials: Map<String, String> = emptyMap(),
        val directions: Map<String, String> = emptyMap(),
        val handedness: Map<String, String> = emptyMap(),
        val skillTypes: Map<String, String> = emptyMap(),
        val strikeNames: Map<String, String> = emptyMap(),
        val spellSchools: Map<String, String> = emptyMap(),
        val monsterSizes: Map<String, String> = emptyMap(),
        val alignments: Map<String, String> = emptyMap(),
        val resistances: Map<String, String> = emptyMap(),
        val attackTypes: Map<String, String> = emptyMap(),
        val damageTypes: Map<String, String> = emptyMap(),
        val monsterAttributes: Map<String, String> = emptyMap(),
        val itemFlags: Map<String, String> = emptyMap(),
        val itemEffects: Map<String, String> = emptyMap(),
        val itemDelays: Map<String, String> = emptyMap(),
        val itemClasses: Map<String, String> = emptyMap(),
        val armorCategories: Map<String, String> = emptyMap()
    )

    private data class EnumDefinitions(
        val monsterAttributes: List<String> = emptyList(),
        val itemFlags: List<String> = emptyList(),
        val itemEffects: List<String> = emptyList(),
        val itemDelays: List<String> = emptyList(),
        val itemClasses: List<String> = emptyList(),
        val armorCategories: List<String> = emptyList(),
        val materials: List<String> = emptyList(),
        val directions: List<String> = emptyList(),
        val handedness: List<String> = emptyList(),
        val skillTypes: List<String> = emptyList(),
        val strikeNames: List<String> = emptyList(),
        val spellSchools: List<String> = emptyList(),
        val monsterSizes: List<String> = emptyList(),
        val alignments: List<String> = emptyList(),
        val resistances: List<String> = emptyList(),
        val attackTypes: List<String> = emptyList(),
        val damageTypes: List<String> = emptyList()
    )

    /** 全部怪物条目 */
    val monsters: List<Monster>
        field = mutableListOf<Monster>()

    /** 全部物品条目，按类别文件依次加载 */
    val items: List<Item>
        field = mutableListOf<Item>()

    /** 当前核心语言的解析规则；加载前是空规则 */
    var parsingRules: ParsingRules = ParsingRules()
        private set

    /** 原始属性标志 → 当前语言展示文字 */
    private var attributeLabels: Map<String, String> = emptyMap()
    /** 物品特性 / 效果 / 耗时 → 当前语言展示文字 */
    private var itemFlagLabels: Map<String, String> = emptyMap()
    private var itemEffectLabels: Map<String, String> = emptyMap()
    private var delayLabels: Map<String, String> = emptyMap()

    @Volatile
    private var loaded = false

    /** 只加载一次；可重复调用，失败时下次还会重试 */
    fun ensureLoaded(context: Context) {
        if (loaded)
            return
        synchronized(this) {
            if (loaded)
                return
            try {
                loadFromAssets(context)
                loaded = true
            } catch (e: Exception) {
                AppLog.e("GameData", "load assets failed", e)
            }
        }
    }

    /** 原始属性标志转成展示文字；没有映射时原样返回 */
    fun attributeLabel(raw: String): String = attributeLabels[raw] ?: raw

    fun flagLabel(raw: String): String = itemFlagLabels[raw] ?: raw

    fun effectLabel(raw: String): String = itemEffectLabels[raw] ?: raw

    fun delayLabel(itemClass: String): String =
        delayLabels[itemClass] ?: itemClass

    /**
     * 从文本判断物品类别。
     *
     * 顺序：
     * 1. 例外正则（未鉴定外观、通用类别词）
     * 2. 模糊名称/外观
     * 3. 多个类型时取命中名称最长的
     */
    fun itemTypeOf(text: String): String? {
        parsingRules.itemTypeOf(text)?.let { return it }

        val fuzzy = fuzzyItemsForTitle(text)
        val maxLength = fuzzy.maxOfOrNull { longestAliasLength(it, text) } ?: return null
        val fuzzyTypes = fuzzy.filter { longestAliasLength(it, text) == maxLength }
            .map { itemType(it) }
            .distinct()
        return fuzzyTypes.singleOrNull()
    }

    private fun longestAliasLength(item: Item, text: String): Int =
        listOfNotNull(item.name, item.appearance)
            .filter { it.isNotBlank() && text.contains(it, ignoreCase = true) }
            .maxOfOrNull { it.length } ?: 0

    /** 物品的类别展示名；护甲用 categoryName，其余用 itemClass。 */
    fun itemType(item: Item): String =
        (item.armor?.categoryName?.takeIf { it.isNotBlank() } ?: item.itemClass)
            .replaceFirstChar { it.uppercaseChar() }

    /**
     * 解析菜单标题对应的具体物品和所属类别。
     * [specific] 是匹配到名称/外观的物品；为空时回退到 [category] 全部物品。
     */
    data class ItemLookup(
        val type: String,
        val specific: List<Item>,
        val category: List<Item>
    )

    fun lookupItemsForTitle(title: String): ItemLookup? {
        val type = itemTypeOf(title) ?: return null
        val candidates = itemsOfType(type)
        if (candidates.isEmpty())
            return null

        val matches = candidates.flatMap { item ->
            listOfNotNull(item.name, item.appearance).map { alias -> alias to item }
        }.filter { (alias, _) ->
            alias.isNotBlank() && title.contains(alias, ignoreCase = true)
        }
        val maxLength = matches.maxOfOrNull { (alias, _) -> alias.length } ?: 0
        val specific = matches.filter { (alias, _) -> alias.length == maxLength }
            .map { (_, item) -> item }
            .distinct()
        return ItemLookup(type, specific, candidates)
    }

    /** 标题中模糊包含的物品名称/固定外观。 */
    fun fuzzyItemsForTitle(title: String): List<Item> =
        items.filter { item ->
            title.contains(item.name, ignoreCase = true) ||
                (item.appearance?.takeIf { it.isNotBlank() }?.let {
                    title.contains(it, ignoreCase = true)
                } == true)
        }

    /** 某类别下的物品；护甲类别使用 categoryName。 */
    fun itemsOfType(type: String): List<Item> {
        val normalized = type.lowercase()
        return items.filter { item ->
            item.armor?.categoryName?.equals(type, ignoreCase = true) == true ||
                (item.armor == null && item.itemClass == normalized)
        }
    }

    private fun loadFromAssets(context: Context) {
        val gson = Gson()
        val locale = if (BuildConfig.IS_CN_CORE) ZH_LOCALE else EN_LOCALE
        val localeDir = "$I18N_DIR/$locale"
        val translations = gson.fromJson(
            readAsset(context, TERMS_FILE, localeDir),
            PropertyTranslations::class.java
        ) ?: PropertyTranslations()
        gson.fromJson(
            readAsset(context, ENUMS_FILE),
            EnumDefinitions::class.java
        )?.let { validateTranslations(it, translations) }

        val monstersType = object : TypeToken<List<Monster>>() {}.type
        val loadedMonsters: List<Monster> =
            gson.fromJson(readAsset(context, MONSTERS_FILE), monstersType) ?: emptyList()

        val loadedRules = gson.fromJson(
            readAsset(context, RULES_FILE, localeDir),
            ParsingRules::class.java
        )
            ?: ParsingRules()

        val itemType = object : TypeToken<List<Item>>() {}.type
        val loadedGameItems = mutableListOf<Item>()
        context.assets.list("$ASSET_DIR/$ITEMS_DIR")
            ?.filter { it.endsWith(".json") && !it.startsWith("_") }
            ?.sorted()
            ?.forEach { name ->
                val list: List<Item> = gson.fromJson(
                    readAsset(context, "$ITEMS_DIR/$name"), itemType
                ) ?: emptyList()
                loadedGameItems.addAll(list)
            }
        localizeMonsters(context, gson, loadedMonsters, translations)
        localizeItems(context, gson, loadedGameItems, translations)

        monsters.clear()
        monsters.addAll(loadedMonsters)
        items.clear()
        items.addAll(loadedGameItems)
        parsingRules = loadedRules

        attributeLabels = translations.monsterAttributes
        itemFlagLabels = translations.itemFlags
        itemEffectLabels = translations.itemEffects
        delayLabels = translations.itemDelays.mapKeys { (canonical, _) ->
            translations.itemClasses[canonical] ?: canonical
        }
    }

    private fun localizeMonsters(
        context: Context,
        gson: Gson,
        monsters: List<Monster>,
        properties: PropertyTranslations
    ) {
        val locale = if (BuildConfig.IS_CN_CORE) ZH_LOCALE else EN_LOCALE
        val type = object : TypeToken<Map<String, MonsterNameTranslation>>() {}.type
        val names: Map<String, MonsterNameTranslation> = gson.fromJson(
            readAsset(context, MONSTERS_FILE, "$I18N_DIR/$locale"), type
        ) ?: emptyMap()
        monsters.forEach { monster ->
            names[monster.id]?.let { translation ->
                monster.name = translation.name
                monster.aliases = translation.aliases
            }
            monster.size?.let { size ->
                properties.monsterSizes[size]?.let { monster.size = it }
            }
            properties.alignments[monster.alignmentName]?.let { monster.alignmentName = it }
            monster.attacks = monster.attacks.map { localizeAttack(it, properties) }
            monster.resistances = monster.resistances.map { properties.resistances[it] ?: it }
            monster.resistancesConveyed = monster.resistancesConveyed.map {
                localizeConveyed(it, properties)
            }
        }
    }

    private fun localizeItems(
        context: Context,
        gson: Gson,
        items: MutableList<Item>,
        properties: PropertyTranslations
    ) {
        val locale = if (BuildConfig.IS_CN_CORE) ZH_LOCALE else EN_LOCALE
        val type = object : TypeToken<Map<String, ItemTranslation>>() {}.type
        val translations: Map<String, ItemTranslation> = gson.fromJson(
            readAsset(context, "items.json", "$I18N_DIR/$locale"), type
        ) ?: emptyMap()
        items.forEach { item ->
            translations[item.id]?.let { translation ->
                item.name = translation.name
                item.appearance = translation.appearance
            }
            item.itemClass = properties.itemClasses[item.itemClass] ?: item.itemClass
            item.armor?.let { armor ->
                armor.categoryName = properties.armorCategories[armor.categoryName]
                    ?: armor.categoryName
            }
            item.material = properties.materials[item.material] ?: item.material
            item.direction = item.direction?.let { properties.directions[it] ?: it }
            item.weapon?.let { weapon ->
                weapon.handedness = weapon.handedness?.let { properties.handedness[it] ?: it }
                weapon.skillType = weapon.skillType?.let { properties.skillTypes[it] ?: it }
                if (weapon.strikeName.isNotBlank()) {
                    weapon.strikeName = properties.strikeNames[weapon.strikeName]
                        ?: weapon.strikeName
                }
            }
            item.spellbook?.let { spellbook ->
                if (spellbook.skill.isNotBlank()) {
                    spellbook.skill = properties.spellSchools[spellbook.skill]
                        ?: spellbook.skill
                }
            }
        }
    }

    private fun validateTranslations(
        enums: EnumDefinitions,
        terms: PropertyTranslations
    ) {
        validateKeys("monsterAttributes", enums.monsterAttributes, terms.monsterAttributes)
        validateKeys("itemFlags", enums.itemFlags, terms.itemFlags)
        validateKeys("itemEffects", enums.itemEffects, terms.itemEffects)
        validateKeys("itemDelays", enums.itemDelays, terms.itemDelays)
        validateKeys("itemClasses", enums.itemClasses, terms.itemClasses)
        validateKeys("armorCategories", enums.armorCategories, terms.armorCategories)
        validateKeys("materials", enums.materials, terms.materials)
        validateKeys("directions", enums.directions, terms.directions)
        validateKeys("handedness", enums.handedness, terms.handedness)
        validateKeys("skillTypes", enums.skillTypes, terms.skillTypes)
        validateKeys("strikeNames", enums.strikeNames, terms.strikeNames)
        validateKeys("spellSchools", enums.spellSchools, terms.spellSchools)
        validateKeys("monsterSizes", enums.monsterSizes, terms.monsterSizes)
        validateKeys("alignments", enums.alignments, terms.alignments)
        validateKeys("resistances", enums.resistances, terms.resistances)
        validateKeys("attackTypes", enums.attackTypes, terms.attackTypes)
        validateKeys("damageTypes", enums.damageTypes, terms.damageTypes)
    }

    private fun validateKeys(
        name: String,
        expected: List<String>,
        actual: Map<String, String>
    ) {
        val missing = expected.filterNot(actual::containsKey)
        val extra = actual.keys - expected.toSet()
        if (missing.isNotEmpty() || extra.isNotEmpty()) {
            AppLog.w(
                "GameData",
                "translation keys mismatch for $name: missing=$missing extra=$extra"
            )
        }
    }

    private fun localizeAttack(
        attack: String,
        properties: PropertyTranslations
    ): String {
        val parts = attack.trim().split(Regex("\\s+"))
        if (parts.size < 3) return attack
        val attackType = properties.attackTypes[parts[0]] ?: parts[0]
        val damage = parts.drop(2).joinToString(" ")
        val damageType = properties.damageTypes[damage] ?: damage
        return "$attackType ${parts[1]} $damageType"
    }

    private fun localizeConveyed(
        value: String,
        properties: PropertyTranslations
    ): String {
        val suffixAt = value.lastIndexOf(" (")
        return if (suffixAt >= 0) {
            val base = properties.resistances[value.substring(0, suffixAt)]
                ?: value.substring(0, suffixAt)
            base + value.substring(suffixAt)
        } else {
            properties.resistances[value] ?: value
        }
    }

    private fun readAsset(
        context: Context,
        name: String,
        dir: String = ASSET_DIR
    ): String =
        context.assets.open("$dir/$name").bufferedReader().use { it.readText() }
}
