package io.github.carrombot

import io.github.carrombot.core.model.BoardBounds
import io.github.carrombot.core.model.BoardState
import io.github.carrombot.core.model.Circle
import io.github.carrombot.core.model.Disc
import io.github.carrombot.core.model.DiscKind
import io.github.carrombot.core.model.Pocket
import io.github.carrombot.core.model.Striker
import io.github.carrombot.core.model.Vec2
import io.github.carrombot.core.physics.PhysicsConfig
import io.github.carrombot.core.physics.PowerModel
import io.github.carrombot.core.physics.SimulationResult
import io.github.carrombot.core.planner.ContactGeometry
import io.github.carrombot.core.planner.ContactShotConfig
import io.github.carrombot.core.planner.ContactShotRequest
import io.github.carrombot.core.planner.CutShotGenerator
import io.github.carrombot.core.planner.DirectShotGenerator
import io.github.carrombot.core.planner.PlannerConfig
import io.github.carrombot.core.planner.PocketTarget
import io.github.carrombot.core.planner.PowerBounds
import io.github.carrombot.core.planner.ScoringWeights
import io.github.carrombot.core.planner.ShotPlanner

internal data class PracticePlan(
    val geometry: ContactGeometry,
    val simulation: SimulationResult,
)

/** Own-app practice fixture and turn policy. All dimensions and dynamics belong to this fixture. */
@Suppress("MagicNumber")
internal object BotPractice {
    private val placements = listOf(Vec2(30.0, 30.0), Vec2(30.0, 70.0))
    private val contact = ContactShotConfig(PowerModel(200.0), 0.01, 1e-8)
    private val policy = PlannerConfig(PowerBounds(0.1, 1.0), ScoringWeights(1.0, 0.0, 0.0))
    private val physics = PhysicsConfig(0.01, 1000, deceleration = 25.0)
    private val direct = DirectShotGenerator()
    private val cut = CutShotGenerator()
    private val planner = ShotPlanner()

    fun initialBoard(): BoardState =
        BoardState(
            BoardBounds(Vec2(0.0, 0.0), Vec2(100.0, 100.0)),
            listOf(
                Pocket("upper", Circle(Vec2(100.0, 30.0), 14.0)),
                Pocket("lower", Circle(Vec2(100.0, 70.0), 14.0)),
            ),
            listOf(
                Disc("black", DiscKind.BLACK, Circle(Vec2(60.0, 30.0), 5.0)),
                Disc("white", DiscKind.WHITE, Circle(Vec2(60.0, 70.0), 5.0)),
            ),
            Striker("striker", Circle(placements.first(), 5.0)),
        )

    fun choose(board: BoardState): PracticePlan? {
        val proposals =
            board.discs.flatMap { disc ->
                board.pockets.flatMap { pocket ->
                    placements.mapIndexedNotNull { index, position ->
                        val request =
                            ContactShotRequest(
                                "${disc.id}-${pocket.id}-$index",
                                board,
                                PocketTarget(disc.id, pocket.id),
                                position,
                                pocket.circle.center,
                                0.5,
                            )
                        direct.generate(request, placements, contact) ?: cut.generate(request, placements, contact)
                    }
                }
            }
        val best =
            planner
                .evaluate(
                    proposals.map { it.candidate },
                    policy,
                    physics,
                    proposals.size.coerceAtLeast(1),
                ).best ?: return null
        return PracticePlan(
            proposals.single { it.candidate.id == best.candidate.id }.geometry,
            checkNotNull(best.simulation),
        )
    }
}
