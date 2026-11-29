package io.github.carrombot

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import io.github.carrombot.core.model.BoardState
import io.github.carrombot.core.model.Circle
import io.github.carrombot.core.model.DiscKind
import io.github.carrombot.core.model.Vec2
import io.github.carrombot.core.planner.ContactGeometry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Standalone bot practice. It displays and plays the existing simulator's own frame sequence. */
public class BotPracticeActivity : Activity() {
    private val scope = CoroutineScope(SupervisorJob() + MainDispatcher(Handler(Looper.getMainLooper())))
    private lateinit var boardView: PracticeBoardView
    private lateinit var status: TextView
    private lateinit var previewButton: Button
    private lateinit var playButton: Button
    private lateinit var resetButton: Button
    private var board = BotPractice.initialBoard()
    private var preview: PracticePlan? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        boardView = PracticeBoardView(this)
        status = TextView(this).apply { setText(R.string.bot_practice_ready) }
        previewButton = button(R.string.bot_practice_preview) { runBot(play = false) }
        playButton = button(R.string.bot_practice_play) { runBot(play = true) }
        resetButton =
            button(R.string.bot_practice_reset) {
                board = BotPractice.initialBoard()
                preview = null
                status.setText(R.string.bot_practice_ready)
                boardView.show(board)
                controls(busy = false)
            }
        val content =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                addView(TextView(this@BotPracticeActivity).apply { setText(R.string.bot_practice_label) })
                addView(status)
                addView(boardView, LinearLayout.LayoutParams(-1, resources.displayMetrics.widthPixels))
                addView(previewButton)
                addView(playButton)
                addView(resetButton)
            }
        setContentView(
            ScrollView(this).apply {
                fitsSystemWindows = true
                addView(content)
            },
        )
    }

    private fun button(
        label: Int,
        action: () -> Unit,
    ): Button =
        Button(this).apply {
            setText(label)
            setOnClickListener { action() }
        }

    private fun controls(busy: Boolean) {
        previewButton.isEnabled = !busy && board.discs.isNotEmpty()
        playButton.isEnabled = !busy && board.discs.isNotEmpty()
        resetButton.isEnabled = !busy
    }

    private fun runBot(play: Boolean) {
        controls(busy = true)
        scope.launch {
            try {
                do {
                    val plan = preview ?: withContext(Dispatchers.Default) { BotPractice.choose(board) }
                    if (plan == null) {
                        status.setText(R.string.bot_practice_no_shot)
                        break
                    }
                    preview = plan
                    boardView.show(plan.simulation.prediction.shot.boardState, plan.geometry)
                    status.setText(R.string.bot_practice_aim_ready)
                    if (play) {
                        delay(PREVIEW_MILLIS)
                        playFrames(plan)
                    }
                } while (play && board.discs.isNotEmpty())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: IllegalArgumentException) {
                preview = null
                boardView.show(board)
                status.setText(R.string.bot_practice_error)
            } catch (_: IllegalStateException) {
                preview = null
                boardView.show(board)
                status.setText(R.string.bot_practice_error)
            } finally {
                controls(busy = false)
            }
        }
    }

    private suspend fun playFrames(plan: PracticePlan) {
        val frames = plan.simulation.prediction.frames
        for (index in frames.indices step FRAME_STRIDE) {
            boardView.show(frames[index].boardState)
            delay(FRAME_MILLIS)
        }
        board = frames.last().boardState
        preview = null
        boardView.show(board)
        if (board.discs.isEmpty()) status.setText(R.string.bot_practice_complete)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val PREVIEW_MILLIS = 750L
        const val FRAME_STRIDE = 4
        const val FRAME_MILLIS = 40L
    }
}

@Suppress("MagicNumber")
private class PracticeBoardView(
    context: Context,
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var board = BotPractice.initialBoard()
    private var aim: ContactGeometry? = null

    init {
        contentDescription = context.getString(R.string.bot_practice_board)
    }

    fun show(
        state: BoardState,
        geometry: ContactGeometry? = null,
    ) {
        board = state
        aim = geometry
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = minOf(width, height)
        canvas.save()
        canvas.translate((width - size) / 2f, (height - size) / 2f)
        canvas.scale(size / 120f, size / 120f)
        canvas.translate(10f, 10f)
        paint.color = Color.rgb(232, 199, 143)
        canvas.drawRoundRect(0f, 0f, 100f, 100f, 3f, 3f, paint)
        board.pockets.forEach { circle(canvas, it.circle, Color.DKGRAY) }
        board.discs.forEach {
            circle(canvas, it.circle, if (it.kind == DiscKind.BLACK) Color.BLACK else Color.WHITE)
        }
        circle(canvas, board.striker.circle, Color.rgb(16, 96, 128))
        aim?.let {
            paint.color = Color.rgb(123, 32, 38)
            paint.strokeWidth = 0.8f
            line(canvas, board.striker.circle.center, it.ghostCenter)
            line(canvas, it.contactPoint, it.pocketEntry)
            canvas.drawCircle(it.contactPoint.x.toFloat(), it.contactPoint.y.toFloat(), 1.4f, paint)
        }
        canvas.restore()
    }

    private fun line(
        canvas: Canvas,
        from: Vec2,
        to: Vec2,
    ) {
        canvas.drawLine(from.x.toFloat(), from.y.toFloat(), to.x.toFloat(), to.y.toFloat(), paint)
    }

    private fun circle(
        canvas: Canvas,
        circle: Circle,
        color: Int,
    ) {
        paint.color = color
        canvas.drawCircle(circle.center.x.toFloat(), circle.center.y.toFloat(), circle.radius.toFloat(), paint)
    }
}
