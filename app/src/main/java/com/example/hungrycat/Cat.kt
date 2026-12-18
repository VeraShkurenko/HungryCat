package com.example.hungrycat

/** Котики. Мурзик є завжди, Барсик приходить у режимі «Двоє котів». */
enum class Cat(val title: String) { MURZYK("Мурзик"), BARSYK("Барсик") }

enum class Mood { HUNGRY, HAPPY, VEGAN, DEAD }

data class CatState(val cat: Cat, val lives: Int = Game.LIVES, val mood: Mood = Mood.HUNGRY, val phrase: String = "Мяу?")

enum class Phase { HUNGRY, EATING, FED, DEAD }

/** Усе, що зараз видно на екрані. */
data class GameState(
    val cats: List<CatState>,
    val phase: Phase = Phase.HUNGRY,
    /** HUNGRY: секунди до голодної смерті. FED: секунди до наступного голоду. DEAD: секунди до падіння додатка. */
    val secondsLeft: Int = Game.DEATH_SECONDS,
    /** Скільки секунд готується корм; null, якщо не готується. */
    val cookingSecond: Int? = null,
    val message: String = "",
    /** Про кого повідомлення: екран дописує до нього поточну кількість життів. */
    val messageCat: Cat? = null,
    val log: List<String> = emptyList(),
)

object Game {
    const val LIVES = 9
    const val MEOW_EVERY_SECONDS = 5
    const val DEATH_SECONDS = 30
    const val COOKING_SECONDS = 25
    const val FED_SECONDS = 15
    const val CRASH_SECONDS = 5
}
