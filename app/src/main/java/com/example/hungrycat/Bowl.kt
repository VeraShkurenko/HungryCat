package com.example.hungrycat

/**
 * Одна миска на всіх: спільний ресурс, до якого лізуть кілька потоків.
 *
 * Кожна дія з кількістю корму виконується в `synchronized`, тому два коти не можуть з'їсти одну порцію:
 * поки один рахує й забирає корм, другий чекає за дверима.
 */
class Bowl {
    private val lock = Object()
    private var food = 0
    private var served = false

    /** Насипати корм і розбудити всіх, хто чекає біля миски. */
    fun fill(portions: Int) = synchronized(lock) {
        food = portions
        served = true
        lock.notifyAll()
    }

    /** Потік кота спить тут, доки корм не насиплють. */
    fun waitForFood() = synchronized(lock) {
        while (!served) lock.wait()
    }

    /** Хто перший дістався, той і зжер усе. Повертає, скільки дісталося цьому коту. */
    fun eatAll(): Int = synchronized(lock) {
        val eaten = food
        food = 0
        eaten
    }
}
