package com.example.hungrycat

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * Уся багатопотоковість живе тут. ViewModel переживає поворот екрана, тому котик не починає голодувати спочатку.
 *
 * - [ioScope] (фонові потоки): готування корму, нявчання, коти біля миски;
 * - [uiScope] (головний потік): таймер і зміна фаз гри.
 */
class GameViewModel : ViewModel() {

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _state = MutableStateFlow(GameState(listOf(CatState(Cat.MURZYK))))
    val state = _state.asStateFlow()

    /** Конфетті вже показали в цьому раунді (щоб не сипалося ще раз після повороту екрана). */
    var confettiShown = false

    private var bowl = Bowl()
    private var hungerStart = 0L
    private var hungerJobs = emptyList<Job>()
    private var roundJobs = emptyList<Job>()

    init {
        startRound(listOf(Cat.MURZYK))
    }

    fun selectCats(two: Boolean) {
        val cats = if (two) Cat.entries else listOf(Cat.MURZYK)
        if (_state.value.phase != Phase.DEAD && cats.size != _state.value.cats.size) startRound(cats)
    }

    /** Коти зголодніли: скидаємо все й запускаємо відлік до голодної смерті. */
    private fun startRound(cats: List<Cat>) {
        (hungerJobs + roundJobs).forEach { it.cancel() }
        bowl = Bowl()
        confettiShown = false
        hungerStart = now()
        val names = cats.joinToString(" і ") { it.title }
        _state.value = GameState(
            cats = cats.map { CatState(it) },
            message = if (cats.size == 1) "$names хоче жерти!" else "$names хочуть жерти!",
            log = _state.value.log,
        )
        log("$names: життів по ${Game.LIVES}, їжі 0")

        hungerJobs = listOf(
            uiScope.launch { showTimer() },
            ioScope.launch {
                // Кожен кіт нявчить в окремій корутині
                cats.map { launch { meow(it) } }.joinAll()
                withContext(Dispatchers.Main) { die() }
            },
        )
        roundJobs = cats.map { ioScope.launch { eatFromBowl(it, bowl) } }
    }

    // ---------------- Голод ----------------

    private suspend fun showTimer() {
        for (second in 1..Game.DEATH_SECONDS) {
            delayUntil(hungerStart + second * 1000L)
            _state.update { it.copy(secondsLeft = Game.DEATH_SECONDS - second) }
        }
    }

    /** Кожні 5 секунд: нявчання в лог і мінус одне життя. */
    private suspend fun meow(cat: Cat) {
        val times = Game.DEATH_SECONDS / Game.MEOW_EVERY_SECONDS
        repeat(times) { i ->
            delayUntil(hungerStart + (i + 1) * Game.MEOW_EVERY_SECONDS * 1000L)
            val phrase = Phrases.meows[(i + cat.ordinal * 3) % Phrases.meows.size]
            updateCat(cat) { it.copy(lives = it.lives - 1, phrase = "МЯЯЯЯУ!!!\n$phrase") }
            log("${cat.title}: МЯЯЯЯУ!!! $phrase Життів: ${lives(cat)}")
        }
    }

    private fun die() {
        if (_state.value.phase != Phase.HUNGRY) return
        (hungerJobs + roundJobs).forEach { it.cancel() }
        _state.update { s ->
            s.copy(
                phase = Phase.DEAD, secondsLeft = Game.CRASH_SECONDS, cookingSecond = null, message = deathMessage(s), messageCat = null,
                cats = s.cats.map { it.copy(lives = 0, mood = Mood.DEAD, phrase = "…") },
            )
        }
        log(_state.value.message)
    }

    private fun deathMessage(s: GameState) =
        "Мурзик пішов у котячу Вальгаллу" + if (s.cats.size > 1) ". Барсик за компанію" else ""

    /** Викликається з екрана щосекунди, поки він чорний. Наприкінці додаток справді падає, як і просили. */
    fun crashTick() {
        _state.update { it.copy(secondsLeft = it.secondsLeft - 1) }
        if (_state.value.secondsLeft <= 0) throw CatDiedException(_state.value.message)
    }

    // ---------------- Корм ----------------

    fun cook() {
        val s = _state.value
        if (s.phase != Phase.HUNGRY || s.cookingSecond != null) return
        _state.update { it.copy(cookingSecond = 0, message = "Відкриваю супер-преміум-корм з тунцем і креветками…") }
        log("Плита увімкнена. Готуємо ${Game.COOKING_SECONDS} с")

        val target = bowl
        roundJobs = roundJobs + ioScope.launch {
            val start = now()
            for (second in 1..Game.COOKING_SECONDS) {
                // Спимо до потрібної миті, а не просто 1000 мс: інакше дрібні затримки накопичилися б за 25 секунд
                Thread.sleep((start + second * 1000L - now()).coerceAtLeast(0))
                ensureActive() // кіт помер або раунд скинули
                val hungry = _state.value.cats
                val cat = hungry[second % hungry.size].cat
                _state.update {
                    it.copy(cookingSecond = second, message = Phrases.waiting(second, cat), messageCat = cat)
                }
            }
            withContext(Dispatchers.Main) {
                hungerJobs.forEach { it.cancel() }
                _state.update { it.copy(phase = Phase.EATING, cookingSecond = null, message = "Корм у мисці!", messageCat = null) }
            }
            log("Корм у мисці!")
            target.fill(portions = 1)
        }
    }

    /** Життя кота біля миски: чекає, біжить, їсть. Хто прибіг другим, знаходить порожню миску. */
    private suspend fun eatFromBowl(cat: Cat, bowl: Bowl) {
        // runInterruptible: якщо раунд скасують, потік, що спить у wait(), прокинеться й завершиться
        val eaten = runInterruptible {
            bowl.waitForFood()
            Thread.sleep(Random.nextLong(100, 600))
            bowl.eatAll()
        }
        if (eaten > 0) {
            log("${cat.title} зжер усе")
            updateCat(cat) { it.copy(lives = Game.LIVES, mood = Mood.HAPPY, phrase = "Мррр…") }
            withContext(Dispatchers.Main) { celebrate(cat) }
        } else {
            log("${cat.title} став веганом з принципу")
            updateCat(cat) { it.copy(mood = Mood.VEGAN, phrase = "Я тепер їм лише фікус") }
        }
    }

    private fun celebrate(winner: Cat) {
        val text = "${winner.title} тепер тебе любить… поки знову не зголодніє"
        _state.update { it.copy(phase = Phase.FED, secondsLeft = Game.FED_SECONDS, message = text) }
        log(text)
        hungerJobs = listOf(
            uiScope.launch {
                val start = now()
                for (second in 1..Game.FED_SECONDS) {
                    delayUntil(start + second * 1000L)
                    _state.update { it.copy(secondsLeft = Game.FED_SECONDS - second) }
                }
                startRound(_state.value.cats.map { it.cat })
            },
        )
    }

    // ---------------- Допоміжне ----------------

    private fun lives(cat: Cat) = _state.value.cats.first { it.cat == cat }.lives

    /** `update` атомарний, тому коти з різних потоків не затирають зміни один одного. */
    private fun updateCat(cat: Cat, change: (CatState) -> CatState) =
        _state.update { s -> s.copy(cats = s.cats.map { if (it.cat == cat) change(it) else it }) }

    private fun log(text: String) {
        Log.d(TAG, "[${Thread.currentThread().name}] $text")
        _state.update { it.copy(log = (listOf(text) + it.log).take(30)) }
    }

    private fun now() = SystemClock.uptimeMillis()
    private suspend fun delayUntil(time: Long) = delay((time - now()).coerceAtLeast(0))

    override fun onCleared() {
        ioScope.cancel()
        uiScope.cancel()
    }

    private companion object {
        const val TAG = "HungryCat"
    }
}

class CatDiedException(message: String) : RuntimeException(message)
