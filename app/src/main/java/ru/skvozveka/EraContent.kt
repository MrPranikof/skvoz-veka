package ru.skvozveka

/** Content from GAME_DESIGN.md §§4, 6–8. IDs are stable presentation hooks, not asset guarantees. */
enum class WeaponClass(val id: String) {
    SLASHING("slashing"), BLUNT("blunt"), PIERCING("piercing"), PROJECTILE("projectile"),
    FIREARM("firearm"), ENERGY("energy")
}

data class WeaponContent(
    val id: String, val name: String, val nameEn: String, val weaponClass: WeaponClass,
    val artId: String = "weapon_$id", val iconArtId: String = artId,
    // Initial bound at the last existing damage milestone; campaign-tested before release.
    val maxLevel: Int = 100,
)

val weaponContent = listOf(
    WeaponContent("stick", "Палка", "Stick", WeaponClass.BLUNT, "item_stick", "icon_stick"),
    WeaponContent("club", "Дубина", "Club", WeaponClass.BLUNT, "item_club", "icon_club"),
    WeaponContent("hand_axe", "Каменное рубило", "Stone hand axe", WeaponClass.SLASHING, "item_hand_axe", "icon_hand_axe"),
    WeaponContent("flint_spear", "Копьё с кремнёвым наконечником", "Flint-tipped spear", WeaponClass.PIERCING, "item_flint_spear", "icon_flint_spear"),
    WeaponContent("sling", "Праща", "Sling", WeaponClass.PROJECTILE, "item_sling", "icon_sling"),
    WeaponContent("microlith_bow", "Лук с микролитами", "Microlith bow", WeaponClass.PROJECTILE, "item_microlith_bow", "icon_microlith_bow"),
    WeaponContent("polished_axe", "Шлифованный каменный топор", "Polished stone axe", WeaponClass.SLASHING, "item_polished_axe", "icon_polished_axe"),
    WeaponContent("copper_knife", "Медный нож (холодная ковка)", "Cold-forged copper knife", WeaponClass.SLASHING, "item_copper_knife", "icon_copper_knife"),
    WeaponContent("copper_dagger", "Медный кинжал (литьё)", "Cast copper dagger", WeaponClass.PIERCING, "item_copper_dagger", "icon_copper_dagger"),
    WeaponContent("copper_axe", "Медный топор", "Copper axe", WeaponClass.SLASHING, "item_copper_axe", "icon_copper_axe"),
    WeaponContent("copper_mace", "Медная булава", "Copper mace", WeaponClass.BLUNT, "copper_weapon_11"),
    WeaponContent("copper_spear", "Медное копьё", "Copper spear", WeaponClass.PIERCING, "copper_weapon_12"),
    WeaponContent("copper_pick", "Медный клевец", "Copper war pick", WeaponClass.PIERCING, "copper_weapon_13"),
    WeaponContent("copper_bow", "Лук с медными наконечниками", "Copper-tipped bow", WeaponClass.PROJECTILE, "copper_weapon_14"),
    WeaponContent("copper_hammer", "Медный боевой молот", "Copper war hammer", WeaponClass.BLUNT, "copper_weapon_15"),
    WeaponContent("copper_atlatl", "Копьеметалка с медным дротиком", "Spear-thrower with copper dart", WeaponClass.PROJECTILE, "copper_weapon_16"),
    WeaponContent("copper_battleaxe", "Медная секира", "Copper battle axe", WeaponClass.SLASHING, "copper_weapon_17"),
    WeaponContent("bronze_dagger", "Бронзовый кинжал", "Bronze dagger", WeaponClass.PIERCING, "copper_weapon_18"),
    WeaponContent("khopesh", "Хопеш", "Khopesh", WeaponClass.SLASHING, "copper_weapon_19"),
    WeaponContent("bronze_sword", "Бронзовый меч", "Bronze sword", WeaponClass.SLASHING, "copper_weapon_20"),
    WeaponContent("bronze_spear", "Бронзовое копьё", "Bronze spear", WeaponClass.PIERCING),
    WeaponContent("bronze_mace", "Бронзовая булава", "Bronze mace", WeaponClass.BLUNT),
    WeaponContent("composite_bow", "Составной лук", "Composite bow", WeaponClass.PROJECTILE),
    WeaponContent("chariot_dart", "Колесничный дротик", "Chariot dart", WeaponClass.PROJECTILE),
    WeaponContent("bronze_pick", "Бронзовый клевец", "Bronze war pick", WeaponClass.PIERCING),
    WeaponContent("leaf_sword", "Листовидный меч", "Leaf-shaped sword", WeaponClass.SLASHING),
    WeaponContent("bronze_ge", "Бронзовая гэ", "Bronze ge dagger-axe", WeaponClass.SLASHING),
    WeaponContent("meteoric_knife", "Нож из метеоритного железа", "Meteoric iron knife", WeaponClass.SLASHING),
    WeaponContent("iron_dagger", "Железный кинжал", "Iron dagger", WeaponClass.PIERCING),
    WeaponContent("iron_sword", "Железный меч", "Iron sword", WeaponClass.SLASHING),
    WeaponContent("iron_spear", "Железное копьё", "Iron spear", WeaponClass.PIERCING),
    WeaponContent("iron_battleaxe", "Железная секира", "Iron battle axe", WeaponClass.SLASHING),
    WeaponContent("falx", "Фалькс", "Falx", WeaponClass.SLASHING),
    WeaponContent("celtic_sword", "Длинный кельтский меч", "Long Celtic sword", WeaponClass.SLASHING),
    WeaponContent("iron_mace", "Железная булава", "Iron mace", WeaponClass.BLUNT),
    WeaponContent("gastraphetes", "Ручной арбалет-гастрафет", "Handheld gastraphetes crossbow", WeaponClass.PROJECTILE),
    WeaponContent("javelin", "Метательное копьё", "Javelin", WeaponClass.PROJECTILE),
    WeaponContent("hoplite_spear", "Копьё гоплита", "Hoplite spear", WeaponClass.PIERCING),
    WeaponContent("gladius", "Гладиус", "Gladius", WeaponClass.SLASHING),
    WeaponContent("pilum", "Пилум", "Pilum", WeaponClass.PROJECTILE),
    WeaponContent("xiphos", "Ксифос", "Xiphos", WeaponClass.SLASHING),
    WeaponContent("kopis", "Копис", "Kopis", WeaponClass.SLASHING),
    WeaponContent("sarissa", "Сарисса", "Sarissa", WeaponClass.PIERCING),
    WeaponContent("scythian_bow", "Скифский лук", "Scythian bow", WeaponClass.PROJECTILE),
    WeaponContent("spatha", "Спата", "Spatha", WeaponClass.SLASHING),
    WeaponContent("ballista", "Малая баллиста", "Small ballista", WeaponClass.PROJECTILE),
    WeaponContent("war_sickle", "Боевой серп", "War sickle", WeaponClass.SLASHING),
    WeaponContent("francisca", "Франциска", "Francisca", WeaponClass.PROJECTILE),
    WeaponContent("carolingian_sword", "Каролингский меч", "Carolingian sword", WeaponClass.SLASHING),
    WeaponContent("danish_axe", "Датская секира", "Danish axe", WeaponClass.SLASHING),
    WeaponContent("knightly_sword", "Рыцарский меч", "Knightly sword", WeaponClass.SLASHING),
    WeaponContent("morningstar", "Моргенштерн", "Morning star", WeaponClass.BLUNT),
    WeaponContent("bardiche", "Бердыш", "Bardiche", WeaponClass.SLASHING),
    WeaponContent("crossbow", "Арбалет", "Crossbow", WeaponClass.PROJECTILE),
    WeaponContent("longbow", "Длинный лук", "Longbow", WeaponClass.PROJECTILE),
    WeaponContent("halberd", "Алебарда", "Halberd", WeaponClass.SLASHING),
    WeaponContent("zweihander", "Цвайхендер", "Zweihander", WeaponClass.SLASHING),
    WeaponContent("fire_lance", "Огненное копьё", "Fire lance", WeaponClass.FIREARM),
    WeaponContent("hand_cannon", "Ручница", "Hand cannon", WeaponClass.FIREARM),
    WeaponContent("arquebus", "Аркебуза", "Arquebus", WeaponClass.FIREARM),
    WeaponContent("matchlock_musket", "Фитильный мушкет", "Matchlock musket", WeaponClass.FIREARM),
    WeaponContent("rapier", "Шпага", "Rapier", WeaponClass.PIERCING),
    WeaponContent("wheellock_pistol", "Колесцовый пистоль", "Wheellock pistol", WeaponClass.FIREARM),
    WeaponContent("flintlock_musket", "Кремнёвый мушкет", "Flintlock musket", WeaponClass.FIREARM),
    WeaponContent("blunderbuss", "Мушкетон", "Blunderbuss", WeaponClass.FIREARM),
    WeaponContent("boarding_sabre", "Абордажная сабля с пистолем", "Boarding sabre with pistol", WeaponClass.FIREARM),
    WeaponContent("rifled_musket", "Штуцер", "Rifled musket", WeaponClass.FIREARM),
    WeaponContent("percussion_revolver", "Капсюльный револьвер", "Percussion revolver", WeaponClass.FIREARM),
    WeaponContent("breech_rifle", "Казнозарядная винтовка", "Breech-loading rifle", WeaponClass.FIREARM),
    WeaponContent("lever_rifle", "Рычажная винтовка", "Lever-action rifle", WeaponClass.FIREARM),
    WeaponContent("hand_cranked_gun", "Пулемёт с ручным приводом", "Hand-cranked machine gun", WeaponClass.FIREARM),
    WeaponContent("bolt_rifle", "Затворная винтовка", "Bolt-action rifle", WeaponClass.FIREARM),
    WeaponContent("self_loading_pistol", "Самозарядный пистолет", "Self-loading pistol", WeaponClass.FIREARM),
    WeaponContent("trench_shotgun", "Траншейный дробовик", "Trench shotgun", WeaponClass.FIREARM),
    WeaponContent("flamethrower", "Огнемёт", "Flamethrower", WeaponClass.FIREARM),
    WeaponContent("light_machine_gun", "Ручной пулемёт", "Light machine gun", WeaponClass.FIREARM),
    WeaponContent("submachine_gun", "Пистолет-пулемёт", "Submachine gun", WeaponClass.FIREARM),
    WeaponContent("assault_rifle", "Штурмовая винтовка", "Assault rifle", WeaponClass.FIREARM),
    WeaponContent("grenade_launcher", "Ручной гранатомёт", "Handheld grenade launcher", WeaponClass.FIREARM),
    WeaponContent("sniper_rifle", "Снайперская винтовка", "Sniper rifle", WeaponClass.FIREARM),
    WeaponContent("compact_assault_rifle", "Компактный автомат", "Compact assault rifle", WeaponClass.FIREARM),
    WeaponContent("heavy_rifle", "Крупнокалиберная винтовка", "Large-calibre rifle", WeaponClass.FIREARM),
    WeaponContent("underbarrel_launcher", "Подствольный гранатомёт", "Underbarrel grenade launcher", WeaponClass.FIREARM),
    WeaponContent("handheld_minigun", "Ручной миниган", "Handheld minigun", WeaponClass.FIREARM),
    WeaponContent("missile_launcher", "Переносной ракетный комплекс", "Portable missile launcher", WeaponClass.FIREARM),
    WeaponContent("automatic_shotgun", "Автоматический дробовик", "Automatic shotgun", WeaponClass.FIREARM),
    WeaponContent("drone_controller", "Пульт боевого дрона", "Combat drone controller", WeaponClass.FIREARM),
    WeaponContent("electromagnetic_stunner", "Электромагнитный шокер", "Electromagnetic stunner", WeaponClass.ENERGY),
    WeaponContent("laser_prototype", "Лазерный прототип", "Laser prototype", WeaponClass.ENERGY),
    WeaponContent("railgun", "Рельсотрон", "Railgun", WeaponClass.ENERGY),
    WeaponContent("plasma_pistol", "Плазменный пистолет", "Plasma pistol", WeaponClass.ENERGY),
    WeaponContent("laser_rifle", "Лазерная винтовка", "Laser rifle", WeaponClass.ENERGY),
    WeaponContent("pulse_blaster", "Импульсный бластер", "Pulse blaster", WeaponClass.ENERGY),
    WeaponContent("gravity_cannon", "Гравитационная пушка", "Gravity cannon", WeaponClass.ENERGY),
    WeaponContent("plasma_sword", "Плазменный меч", "Plasma sword", WeaponClass.SLASHING),
    WeaponContent("ion_emitter", "Ионный излучатель", "Ion emitter", WeaponClass.ENERGY),
    WeaponContent("photon_scythe", "Фотонная коса", "Photon scythe", WeaponClass.SLASHING),
    WeaponContent("nanoswarm_glove", "Перчатка нанороя", "Nanoswarm glove", WeaponClass.ENERGY),
    WeaponContent("micro_singularity", "Генератор микросингулярности", "Micro-singularity generator", WeaponClass.ENERGY),
    WeaponContent("supernova_spear", "Копьё Сверхновой", "Supernova Spear", WeaponClass.PIERCING),
)

val weapons = weaponContent.map { it.name }

data class EnemyContent(
    val id: String, val name: String, val nameEn: String, val artId: String = "enemy_$id",
    val firstStage: Int = 1, val description: String = "",
)

data class EraContent(
    val id: String, val name: String, val nameEn: String, val enemies: List<EnemyContent>,
    val chiefs: List<EnemyContent>, val ruler: EnemyContent,
)

val eraContent = listOf(
    EraContent("stone", "Каменный век", "Stone Age", listOf(
        EnemyContent("wolf", "Волк", "Wolf"), EnemyContent("boar", "Кабан", "Boar", firstStage = 2),
        EnemyContent("cave_bear", "Пещерный медведь", "Cave bear", firstStage = 3),
        EnemyContent("sabertooth", "Саблезубый кот", "Sabre-toothed cat", firstStage = 5),
        EnemyContent("tribe_hunter", "Охотник чужого племени", "Rival tribe hunter", firstStage = 6)),
        listOf(EnemyContent("pack_leader", "Вожак стаи", "Pack leader"), EnemyContent("elder_boar", "Матёрый кабан", "Veteran boar", "enemy_boar"),
            EnemyContent("outsider_shaman", "Шаман чужаков", "Outsider shaman", "enemy_tribe_hunter")),
        EnemyContent("mammoth", "Великий мамонт", "Great mammoth")),
    EraContent("copper", "Медный век", "Copper Age", listOf(
        EnemyContent("clan_warrior", "Воин соседнего клана", "Neighbouring clan warrior", firstStage = 8),
        EnemyContent("slinger", "Пращник", "Slinger", firstStage = 8),
        EnemyContent("copper_bull", "Дикий тур", "Wild aurochs", firstStage = 9)),
        listOf(EnemyContent("copper_chief", "Медный вождь", "Copper chief", "enemy_copper_ram"),
            EnemyContent("bull_destroyer", "Бык-разрушитель", "Bull destroyer", "enemy_copper_bull")),
        EnemyContent("copper_ram", "Вождь медного клана", "Copper clan chieftain", description = "с тараном")),
    EraContent("bronze", "Бронзовый век", "Bronze Age", listOf(
        EnemyContent("charioteer", "Колесничий", "Charioteer"), EnemyContent("sea_raider", "Морской налётчик", "Sea raider"),
        EnemyContent("bronze_spearman", "Копейщик", "Spearman")),
        listOf(EnemyContent("royal_chariot", "Царская колесница", "Royal chariot")),
        EnemyContent("chariot_king", "Царь колесниц", "King of chariots")),
    EraContent("iron", "Железный век", "Iron Age", listOf(
        EnemyContent("nomad_rider", "Кочевник-всадник", "Nomad rider"), EnemyContent("berserker", "Берсерк", "Berserker"),
        EnemyContent("iron_archer", "Лучник", "Archer")),
        listOf(EnemyContent("horde_khan", "Хан орды", "Horde khan")),
        EnemyContent("siege_tortoise", "Осадная черепаха", "Siege tortoise", description = "крытый таран")),
    EraContent("antiquity", "Античность", "Antiquity", listOf(
        EnemyContent("hoplite", "Гоплит", "Hoplite"), EnemyContent("legionary", "Легионер", "Legionary"),
        EnemyContent("elephant_archer", "Лучник на слоне", "Elephant archer")),
        listOf(EnemyContent("centurion", "Центурион", "Centurion"), EnemyContent("onager", "Онагр", "Onager")),
        EnemyContent("titan_elephant", "Боевой слон-титан", "Titan war elephant")),
    EraContent("medieval", "Средневековье", "Middle Ages", listOf(
        EnemyContent("knight", "Рыцарь", "Knight"), EnemyContent("crossbowman", "Арбалетчик", "Crossbowman"),
        EnemyContent("mercenary", "Наёмник", "Mercenary")),
        listOf(EnemyContent("trebuchet", "Требушет", "Trebuchet"), EnemyContent("siege_tower", "Осадная башня", "Siege tower")),
        EnemyContent("conqueror_king", "Король-завоеватель на осадной башне", "Conqueror king on a siege tower")),
    EraContent("gunpowder", "Эпоха пороха", "Gunpowder Age", listOf(
        EnemyContent("pikeman", "Пикинёр", "Pikeman"), EnemyContent("musketeer", "Мушкетёр", "Musketeer"),
        EnemyContent("pirate", "Пират", "Pirate")),
        listOf(EnemyContent("bombard", "Бомбарда", "Bombard"), EnemyContent("boarding_party", "Абордажная команда", "Boarding party")),
        EnemyContent("flagship_galleon", "Флагманский галеон", "Flagship galleon", description = "штурмует гавань")),
    EraContent("industrial", "Индустриальная", "Industrial Age", listOf(
        EnemyContent("infantry", "Пехота", "Infantry"), EnemyContent("armoured_car", "Броневик", "Armoured car"),
        EnemyContent("airship", "Дирижабль", "Airship")),
        listOf(EnemyContent("armoured_train", "Бронепоезд", "Armoured train")),
        EnemyContent("steel_zeppelin", "Стальной цеппелин", "Steel zeppelin")),
    EraContent("modern", "Современность", "Modern Age", listOf(
        EnemyContent("special_forces", "Спецназ", "Special forces"), EnemyContent("drone", "Дрон", "Drone"),
        EnemyContent("helicopter", "Вертолёт", "Helicopter")),
        listOf(EnemyContent("attack_helicopter", "Ударный вертолёт", "Attack helicopter")),
        EnemyContent("heavy_tank", "Тяжёлый танк", "Heavy tank")),
    EraContent("space", "Космическая эра", "Space Age", listOf(
        EnemyContent("invader_drone", "Дрон-захватчик", "Invader drone"), EnemyContent("alien_soldier", "Пришелец-солдат", "Alien soldier"),
        EnemyContent("boarding_pod", "Абордажная капсула", "Boarding pod")),
        listOf(EnemyContent("swarm_cruiser", "Крейсер роя", "Swarm cruiser")),
        EnemyContent("swarm_queen", "Матка роя", "Swarm queen")),
)

val eras = eraContent.map { it.name }

data class WeightedEnemy(val enemy: EnemyContent, val weight: Double)

/** Heralds enter at stages 8–10. Boars join the opening after the first three waves. */
fun enemyPool(stage: Int, wave: Int = 1): List<WeightedEnemy> {
    val safeStage = stage.coerceIn(1, LAST_STAGE)
    val era = (safeStage - 1) / 10
    val nextWeight = if (era < eraContent.lastIndex) (((safeStage - 1) % 10 - 6).coerceAtLeast(0)) * .1 else 0.0
    fun pool(index: Int, weight: Double): List<WeightedEnemy> {
        val eligible = eraContent[index].enemies.filter {
            safeStage >= it.firstStage || (safeStage == 1 && wave >= 4 && it.id == "boar")
        }
        return eligible.map { WeightedEnemy(it, weight / eligible.size) }
    }
    return pool(era, 1.0 - nextWeight) + if (nextWeight > 0) pool(era + 1, nextWeight) else emptyList()
}

/** Deterministic selection: render calls never consume randomness or change the opponent. */
fun Game.enemy(): EnemyContent {
    val content = eraContent[era.coerceIn(0, eraContent.lastIndex)]
    if (boss && lord) return content.ruler
    if (boss && chief) return content.chiefs[(stage - 1) % content.chiefs.size]
    val pool = enemyPool(stage, wave)
    val home = pool.filter { it.enemy in content.enemies }
    val heralds = pool.filterNot { it.enemy in content.enemies }

    // Only normal kills advance the rotation. An ordinary boss uses the last defeated type.
    val ordinal = (kills - bosses - if (boss) 1 else 0).coerceAtLeast(0)
    val phase = (stage - 1) % 10
    val offset = if (ordinal <= Long.MAX_VALUE - phase) ordinal + phase else ordinal - phase
    val slots = ((stage - 1) % 10 - 6).coerceAtLeast(0)
    val enemy = if (heralds.isEmpty()) {
        home[(offset % home.size).toInt()].enemy
    } else {
        // Spread the one to three heralds across each ten encounters while cycling each roster.
        val heraldsBefore = offset / 10 * slots + offset % 10 * slots / 10
        val heraldSlot = (offset % 10 + 1) * slots / 10 > offset % 10 * slots / 10
        if (heraldSlot) heralds[(heraldsBefore % heralds.size).toInt()].enemy
        else home[((offset - heraldsBefore) % home.size).toInt()].enemy
    }
    return if (boss) enemy.copy(name = "Босс · ${enemy.name}", nameEn = "Boss · ${enemy.nameEn}") else enemy
}

data class Business(
    val line: String, val unlock: Int, val forms: List<String>, val id: String, val lineEn: String,
    val formsEn: List<String>,
) {
    // Compatibility with the two-era presentation; new callers use nameAt(modernLevel).
    val stone get() = forms.first()
    val copper get() = forms.getOrElse(1) { forms.first() }
    val unlockEra get() = (unlock - 1) / 10
    fun nameAt(modernLevel: Int) = forms[modernLevel.coerceIn(0, forms.lastIndex)]
    fun nameEnAt(modernLevel: Int) = formsEn[modernLevel.coerceIn(0, formsEn.lastIndex)]
}

val businesses = listOf(
    Business("Пища", 1, listOf("Собирательство", "Огороды", "Поля с волами", "Пашни с железным плугом", "Латифундия", "Мельница", "Плантация", "Консервный завод", "Агрохолдинг", "Гидропонная ферма"),
        "food", "Food", listOf("Foraging", "Gardens", "Ox-ploughed fields", "Iron-ploughed fields", "Latifundium", "Mill", "Plantation", "Cannery", "Agricultural holding", "Hydroponic farm")),
    Business("Ремесло", 4, listOf("Кремнёвая мастерская", "Медеплавильня", "Бронзолитейня", "Кузница", "Оружейная мастерская", "Цех гильдии", "Мануфактура", "Фабрика", "Роботизированный завод", "Орбитальная верфь"),
        "craft", "Craft", listOf("Flint workshop", "Copper smelter", "Bronze foundry", "Smithy", "Weapons workshop", "Guild workshop", "Manufactory", "Factory", "Robotic plant", "Orbital shipyard")),
    Business("Обмен", 7, listOf("Меновая стоянка", "Ярмарка", "Торговый путь", "Рынок", "Форум", "Торговая гильдия", "Банк", "Биржа", "Маркетплейс", "Межзвёздная станция"),
        "exchange", "Exchange", listOf("Barter camp", "Fair", "Trade route", "Market", "Forum", "Merchant guild", "Bank", "Exchange", "Marketplace", "Interstellar station")),
    Business("Хранение", 8, listOf("Гончарня", "Зернохранилище", "Амбары", "Горреум", "Торговый двор", "Пакгауз", "Товарная станция", "Логистический хаб", "Орбитальный склад"),
        "storage", "Storage", listOf("Pottery", "Granary", "Barns", "Horreum", "Trading yard", "Warehouse", "Freight station", "Logistics hub", "Orbital warehouse")),
    Business("Транспорт", 18, listOf("Колесничный двор", "Конный двор", "Дорожная станция", "Ямская почта", "Каретный двор", "Железная дорога", "Авиакомпания", "Челночный космодром"),
        "transport", "Transport", listOf("Chariot yard", "Stable yard", "Road station", "Postal relay", "Carriage yard", "Railway", "Airline", "Shuttle spaceport")),
    Business("Добыча", 28, listOf("Рудник", "Каменоломня", "Шахта", "Серебряный рудник", "Угольная шахта", "Нефтяная вышка", "Астероидная шахта"),
        "mining", "Mining", listOf("Ore mine", "Quarry", "Mine", "Silver mine", "Coal mine", "Oil rig", "Asteroid mine")),
    Business("Знание", 38, listOf("Академия", "Скрипторий", "Университет", "Политехникум", "Дата-центр", "Квантовый ИИ-центр"),
        "knowledge", "Knowledge", listOf("Academy", "Scriptorium", "University", "Polytechnic", "Data centre", "Quantum AI centre")),
    Business("Медицина", 48, listOf("Травница", "Аптека", "Госпиталь", "Клиника", "Биоинженерный центр"),
        "medicine", "Medicine", listOf("Herbalist", "Pharmacy", "Hospital", "Clinic", "Bioengineering centre")),
    Business("Энергия", 58, listOf("Ветряная мельница", "Паровая станция", "АЭС", "Термоядерный реактор"),
        "energy", "Energy", listOf("Windmill", "Steam station", "Nuclear power plant", "Fusion reactor")),
    Business("Развлечения", 68, listOf("Мюзик-холл", "Телестудия", "Голографический парк"),
        "entertainment", "Entertainment", listOf("Music hall", "TV studio", "Holographic park")),
    Business("Связь", 78, listOf("Интернет-провайдер", "Квантовая сеть"),
        "communications", "Communications", listOf("Internet provider", "Quantum network")),
    Business("Колонии", 88, listOf("Лунная база", "Марсианский купол", "Колония у звезды"),
        "colonies", "Colonies", listOf("Moon base", "Martian dome", "Colony by a star")),
)
