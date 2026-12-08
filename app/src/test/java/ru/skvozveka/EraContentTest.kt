package ru.skvozveka

import kotlin.math.abs
import org.junit.Test

class EraContentTest {
    @Test
    fun all100WeaponNamesMatchDesignInStageOrder() {
        val rows = listOf(
            "Палка · Дубина · Каменное рубило · Копьё с кремнёвым наконечником · Праща · Лук с микролитами · Шлифованный каменный топор · Медный нож (холодная ковка) · Медный кинжал (литьё) · Медный топор",
            "Медная булава · Медное копьё · Медный клевец · Лук с медными наконечниками · Медный боевой молот · Копьеметалка с медным дротиком · Медная секира · Бронзовый кинжал · Хопеш · Бронзовый меч",
            "Бронзовое копьё · Бронзовая булава · Составной лук · Колесничный дротик · Бронзовый клевец · Листовидный меч · Бронзовая гэ · Нож из метеоритного железа · Железный кинжал · Железный меч",
            "Железное копьё · Железная секира · Фалькс · Длинный кельтский меч · Железная булава · Ручной арбалет-гастрафет · Метательное копьё · Копьё гоплита · Гладиус · Пилум",
            "Ксифос · Копис · Сарисса · Скифский лук · Спата · Малая баллиста · Боевой серп · Франциска · Каролингский меч · Датская секира",
            "Рыцарский меч · Моргенштерн · Бердыш · Арбалет · Длинный лук · Алебарда · Цвайхендер · Огненное копьё · Ручница · Аркебуза",
            "Фитильный мушкет · Шпага · Колесцовый пистоль · Кремнёвый мушкет · Мушкетон · Абордажная сабля с пистолем · Штуцер · Капсюльный револьвер · Казнозарядная винтовка · Рычажная винтовка",
            "Пулемёт с ручным приводом · Затворная винтовка · Самозарядный пистолет · Траншейный дробовик · Огнемёт · Ручной пулемёт · Пистолет-пулемёт · Штурмовая винтовка · Ручной гранатомёт · Снайперская винтовка",
            "Компактный автомат · Крупнокалиберная винтовка · Подствольный гранатомёт · Ручной миниган · Переносной ракетный комплекс · Автоматический дробовик · Пульт боевого дрона · Электромагнитный шокер · Лазерный прототип · Рельсотрон",
            "Плазменный пистолет · Лазерная винтовка · Импульсный бластер · Гравитационная пушка · Плазменный меч · Ионный излучатель · Фотонная коса · Перчатка нанороя · Генератор микросингулярности · Копьё Сверхновой",
        )
        check(LAST_STAGE == 100 && weaponContent.size == 100 && eras.size == 10)
        check(weapons.chunked(10).map { it.joinToString(" · ") } == rows)
        check(weaponContent.map { it.id }.distinct().size == 100)
        check(weaponContent.all { it.nameEn.isNotBlank() && it.artId.isNotBlank() && it.iconArtId.isNotBlank() })
        check(weaponContent.take(10).all { it.artId.startsWith("item_") && it.iconArtId.startsWith("icon_") })
        check(weaponContent.slice(10..19).map { it.artId } == (11..20).map { "copper_weapon_$it" })
        check(WeaponClass.entries.all { weaponClass -> weaponContent.any { it.weaponClass == weaponClass } })
    }

    @Test
    fun all12BusinessLinesKeepExactFormsAndUnlocks() {
        val expected = listOf(
            "Собирательство → Огороды → Поля с волами → Пашни с железным плугом → Латифундия → Мельница → Плантация → Консервный завод → Агрохолдинг → Гидропонная ферма",
            "Кремнёвая мастерская → Медеплавильня → Бронзолитейня → Кузница → Оружейная мастерская → Цех гильдии → Мануфактура → Фабрика → Роботизированный завод → Орбитальная верфь",
            "Меновая стоянка → Ярмарка → Торговый путь → Рынок → Форум → Торговая гильдия → Банк → Биржа → Маркетплейс → Межзвёздная станция",
            "Гончарня → Зернохранилище → Амбары → Горреум → Торговый двор → Пакгауз → Товарная станция → Логистический хаб → Орбитальный склад",
            "Колесничный двор → Конный двор → Дорожная станция → Ямская почта → Каретный двор → Железная дорога → Авиакомпания → Челночный космодром",
            "Рудник → Каменоломня → Шахта → Серебряный рудник → Угольная шахта → Нефтяная вышка → Астероидная шахта",
            "Академия → Скрипторий → Университет → Политехникум → Дата-центр → Квантовый ИИ-центр",
            "Травница → Аптека → Госпиталь → Клиника → Биоинженерный центр",
            "Ветряная мельница → Паровая станция → АЭС → Термоядерный реактор",
            "Мюзик-холл → Телестудия → Голографический парк",
            "Интернет-провайдер → Квантовая сеть",
            "Лунная база → Марсианский купол → Колония у звезды",
        )
        check(businesses.map { it.unlock } == listOf(1, 4, 7, 8, 18, 28, 38, 48, 58, 68, 78, 88))
        check(businesses.map { it.forms.joinToString(" → ") } == expected)
        check(businesses.map { it.id }.distinct().size == 12)
        for (business in businesses) {
            check(business.forms.size == business.formsEn.size && business.lineEn.isNotBlank())
            check(business.formsEn.all { it.isNotBlank() })
            check(business.nameAt(-1) == business.forms.first())
            check(business.nameAt(100) == business.forms.last())
        }
    }

    @Test
    fun allEnemyPoolsAndRulersAreAvailableWithoutInventedFoes() {
        val rulers = listOf("Великий мамонт", "Вождь медного клана", "Царь колесниц", "Осадная черепаха",
            "Боевой слон-титан", "Король-завоеватель на осадной башне", "Флагманский галеон", "Стальной цеппелин", "Тяжёлый танк", "Матка роя")
        check(eraContent.map { it.ruler.name } == rulers)
        check(eraContent.map { it.id }.distinct().size == 10)
        check(enemyPool(1).map { it.enemy.id } == listOf("wolf"))
        check(enemyPool(2).map { it.enemy.id } == listOf("wolf", "boar"))
        check(enemyPool(5).none { it.enemy.id == "tribe_hunter" })
        check(enemyPool(6).any { it.enemy.id == "tribe_hunter" })
        check(enemyPool(8).none { it.enemy.id == "copper_bull" })
        check(enemyPool(9).any { it.enemy.id == "copper_bull" })
        for (stage in 1..LAST_STAGE) {
            val pool = enemyPool(stage)
            check(pool.isNotEmpty() && pool.all { it.weight > 0 && it.weight.isFinite() })
            check(abs(pool.sumOf { it.weight } - 1) < 1e-12)
            val current = eraContent[(stage - 1) / 10]
            if ((stage - 1) % 10 < 7 || stage > 90) check(pool.all { it.enemy in current.enemies })
            val encountered = (0L..1000L).map { Game(stage = stage, kills = it).enemy().id }.toSet()
            check(encountered == pool.map { it.enemy.id }.toSet()) { "Missing foe at stage $stage" }
            val game = Game(stage = stage, kills = 42)
            check(game.enemy() == game.enemy())
        }
        for (era in eraContent) {
            check(era.enemies.isNotEmpty() && era.chiefs.isNotEmpty() && era.nameEn.isNotBlank())
            check((era.enemies + era.chiefs + era.ruler).all { it.nameEn.isNotBlank() && it.artId.isNotBlank() })
        }
    }
    @Test
    fun wavesRotateVisibleEnemiesAndKeepTheirBosses() {
        check((0L..9L).all { Game(kills = it).enemy().id == "wolf" })
        val opening = (33L..42L).map { Game(wave = 4, kills = it, bosses = 3).enemy().id }
        check(opening.toSet() == setOf("wolf", "boar"))

        for (stage in 1..LAST_STAGE) {
            val wave = Game(stage = stage, wave = 4, kills = 33L, bosses = 3)
            val enemies = (0L..29L).map { wave.copy(kills = wave.kills + it).enemy() }
            check(enemies.zipWithNext().none { (first, next) -> first.artId == next.artId }) { "Repeated sprite at stage $stage" }
            val lastNormal = wave.copy(kills = wave.kills + 9).enemy()
            val waveBoss = wave.copy(kills = wave.kills + 10, defeated = 10).beginBoss()
            check(waveBoss.enemy().id == lastNormal.id)
            val chief = wave.copy(wave = 10, defeated = 10).beginBoss()
            check(if (chief.lord) chief.enemy() == eraContent[chief.era].ruler else chief.enemy() in eraContent[chief.era].chiefs)
        }
    }

}
