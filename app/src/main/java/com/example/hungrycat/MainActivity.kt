package com.example.hungrycat

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.hungrycat.databinding.ActivityMainBinding
import com.example.hungrycat.databinding.ItemCatBinding
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import nl.dionsegijn.konfetti.core.Party
import nl.dionsegijn.konfetti.core.Position
import nl.dionsegijn.konfetti.core.emitter.Emitter
import java.util.concurrent.TimeUnit

/** Лише показує [GameState] і передає натискання. Потоками керує [GameViewModel]. */
class MainActivity : AppCompatActivity() {

    private val game: GameViewModel by viewModels()
    private lateinit var ui: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        ui = ActivityMainBinding.inflate(layoutInflater)
        setContentView(ui.root)
        ViewCompat.setOnApplyWindowInsetsListener(ui.content) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.updatePadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        ui.modes.check(if (game.state.value.cats.size > 1) R.id.two else R.id.one)
        ui.modes.addOnButtonCheckedListener { _, id, checked -> if (checked) game.selectCats(two = id == R.id.two) }
        ui.feed.setOnClickListener { game.cook() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { game.state.collect(::show) }
                launch {
                    game.state.map { it.phase }.distinctUntilChanged().collect { if (it == Phase.DEAD) crashSoon() }
                }
            }
        }
    }

    private fun show(s: GameState) {
        showCat(ui.cat1, s.cats.first())
        ui.cat2.root.isVisible = s.cats.size > 1
        s.cats.getOrNull(1)?.let { showCat(ui.cat2, it) }

        ui.timer.text = when (s.phase) {
            Phase.HUNGRY -> getString(R.string.timer_hungry, s.secondsLeft)
            Phase.EATING -> getString(R.string.timer_eating)
            Phase.FED -> getString(R.string.timer_fed, s.secondsLeft)
            Phase.DEAD -> ""
        }
        ui.timer.setTextColor(getColor(if (s.phase == Phase.HUNGRY && s.secondsLeft <= 10) R.color.danger else R.color.text))
        val about = s.cats.find { it.cat == s.messageCat }
        ui.message.text = if (about == null) s.message else getString(R.string.message_lives, s.message, about.lives)

        val cooking = s.cookingSecond
        ui.progress.isVisible = cooking != null
        ui.progress.setProgressCompat(cooking ?: 0, true)
        ui.feed.isEnabled = s.phase == Phase.HUNGRY && cooking == null
        ui.feed.text = when {
            cooking != null -> getString(R.string.cooking, Game.COOKING_SECONDS - cooking)
            s.phase == Phase.HUNGRY -> getString(if (s.cats.size > 1) R.string.feed_two else R.string.feed)
            else -> getString(R.string.full)
        }
        ui.log.text = s.log.joinToString("\n")

        val dead = s.phase == Phase.DEAD
        ui.death.isVisible = dead
        ui.deathReason.text = s.message
        ui.deathCrash.text = getString(R.string.crash_in, s.secondsLeft)
        WindowCompat.getInsetsController(window, ui.root).apply {
            isAppearanceLightStatusBars = !dead
            isAppearanceLightNavigationBars = !dead
        }

        if (s.phase == Phase.FED && !game.confettiShown) {
            game.confettiShown = true
            confetti()
        }
    }

    private fun showCat(card: ItemCatBinding, s: CatState) {
        card.name.text = s.cat.title
        card.lives.text = getString(R.string.lives, s.lives, Game.LIVES)
        card.hearts.text = "❤️".repeat(s.lives) + "🖤".repeat(Game.LIVES - s.lives)
        if (card.phrase.text.toString() != s.phrase) {
            card.phrase.text = s.phrase
            card.cat.meow()
        }
        card.cat.cat = s.cat
        card.cat.mood = s.mood
    }

    /** Відлік іде лише на видимому екрані, тож додаток не впаде десь у фоні. */
    private suspend fun crashSoon() {
        while (true) {
            delay(1000)
            game.crashTick()
        }
    }

    private fun confetti() = ui.konfetti.start(
        Party(
            speed = 0f, maxSpeed = 35f, damping = 0.9f, spread = 360,
            colors = listOf(0xFF8A3D, 0xFFD23F, 0x3BCEAC, 0xEE4266, 0x6C5CE7),
            position = Position.Relative(0.5, 0.3),
            emitter = Emitter(duration = 2, TimeUnit.SECONDS).perSecond(150),
        ),
    )
}
