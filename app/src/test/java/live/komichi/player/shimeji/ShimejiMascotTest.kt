package live.komichi.player.shimeji

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ShimejiMascotTest {
    @Test
    fun wallClimbFramesFaceIntoTheirOwnScreenEdge() {
        val pet = mascot(mode = ShimejiMascot.Mode.CLIMB_L)
        assertEquals(-1f, pet.renderFacingScaleX(), 0f)

        pet.mode = ShimejiMascot.Mode.CLIMB_R
        assertEquals(1f, pet.renderFacingScaleX(), 0f)
    }

    @Test
    fun wallClimbWindowUsesPhysicalEdgesInsteadOfMovementInset() {
        val pet = mascot(mode = ShimejiMascot.Mode.CLIMB_L)
        assertEquals(0f, pet.wallAlignedWindowX(80f, 1_440f, 450f), 0f)

        pet.mode = ShimejiMascot.Mode.CLIMB_R
        assertEquals(990f, pet.wallAlignedWindowX(910f, 1_440f, 450f), 0f)

        pet.mode = ShimejiMascot.Mode.WALK
        assertEquals(80f, pet.wallAlignedWindowX(80f, 1_440f, 450f), 0f)
    }

    @Test
    fun perFrameHandContactShiftAlignsAuthoredPixelToWall() {
        assertEquals(
            85f,
            calculateWallContactShift(
                viewWidthPx = 450f,
                bitmapWidthPx = 450f,
                contactXExclusive = 360f,
                wallInsetPx = 5f
            ),
            0f
        )
    }

    @Test
    fun visibleFloorStaysAboveNavigationBarAndPhysicalClipEdge() {
        assertEquals(3_140f, calculateVisibleGroundBottom(3_200, 60, 3.75f), 0f)
        assertEquals(3_185f, calculateVisibleGroundBottom(3_200, 0, 3.75f), 0f)
    }

    @Test
    fun bothStylesStayInsideSharedFifteenFrameContract() {
        val mascot = mascot(mode = ShimejiMascot.Mode.WALK)
        for (style in 0..1) {
            mascot.petStyle = style
            for (mode in ShimejiMascot.Mode.entries) {
                mascot.mode = mode
                for (phase in 0..200) {
                    mascot.walkPhase = phase / 3f
                    assertTrue("style=$style $mode requested ${mascot.walkFrame()}", mascot.walkFrame() in 0..14)
                }
            }
        }
    }

    @Test
    fun animationRowsMatchTheSurfaceInsteadOfReusingClimbFramesEverywhere() {
        val mascot = mascot(mode = ShimejiMascot.Mode.WALK)
        val groundModes = listOf(
            ShimejiMascot.Mode.WALK,
            ShimejiMascot.Mode.RUN,
            ShimejiMascot.Mode.CRAWL,
            ShimejiMascot.Mode.SIT,
            ShimejiMascot.Mode.LIE,
            ShimejiMascot.Mode.PETTED,
            ShimejiMascot.Mode.SING
        )
        groundModes.forEach { mode ->
            mascot.mode = mode
            repeat(30) { phase ->
                mascot.walkPhase = phase.toFloat()
                assertTrue("$mode must use ground frames", mascot.walkFrame() in 0..4)
            }
        }

        listOf(ShimejiMascot.Mode.CLIMB_L, ShimejiMascot.Mode.CLIMB_R).forEach { mode ->
            mascot.mode = mode
            repeat(30) { phase ->
                mascot.walkPhase = phase.toFloat()
                assertTrue("$mode must use wall frames", mascot.walkFrame() in 5..9)
            }
        }

        listOf(ShimejiMascot.Mode.HANG, ShimejiMascot.Mode.CEILING_CRAWL).forEach { mode ->
            mascot.mode = mode
            repeat(30) { phase ->
                mascot.walkPhase = phase.toFloat()
                assertTrue("$mode must use hanging frames", mascot.walkFrame() in 13..14)
            }
        }

        listOf(ShimejiMascot.Mode.FALL, ShimejiMascot.Mode.JUMP, ShimejiMascot.Mode.THROWN).forEach { mode ->
            mascot.mode = mode
            assertTrue("$mode must not look like wall climbing", mascot.walkFrame() in 0..4)
        }
    }

    @Test
    fun descendingWallClimbTurnsIntoGroundWalkBeforeTheBottomEdge() {
        val pet = mascot(mode = ShimejiMascot.Mode.CLIMB_L, x = 0f, y = 1_720f).apply {
            vy = 240f
            facing = 1
        }

        pet.advance(0f, 0f, 1_080f, 1_920f, 180f, 1f / 60f, 0f, Random(9), false)

        assertEquals(ShimejiMascot.Mode.WALK, pet.mode)
        assertEquals(1_740f, pet.y, 0.001f)
        assertTrue(pet.walkFrame() in 0..4)
    }

    @Test
    fun topTravelStaysHangingWhileMovingHorizontally() {
        val pet = mascot(mode = ShimejiMascot.Mode.CEILING_CRAWL, x = 300f, y = 0f).apply {
            facing = 1
            modeTimer = 5f
        }
        val beforeX = pet.x

        pet.advance(0f, 0f, 1_080f, 1_920f, 180f, 0.5f, 0f, Random(2), false)

        assertEquals(ShimejiMascot.Mode.CEILING_CRAWL, pet.mode)
        assertEquals(0f, pet.y, 0.001f)
        assertTrue(pet.x > beforeX)
        assertTrue(pet.walkFrame() in 13..14)
    }

    @Test
    fun floorAutonomyNeverChoosesAClimbingLookingGroundState() {
        repeat(100) { seed ->
            val pet = mascot(mode = ShimejiMascot.Mode.WALK).apply { modeTimer = 0f }
            pet.advance(0f, 0f, 1_080f, 1_920f, 180f, 1f / 60f, 0f, Random(seed), false)
            assertTrue(
                "seed=$seed chose ${pet.mode}",
                pet.mode == ShimejiMascot.Mode.WALK ||
                    pet.mode == ShimejiMascot.Mode.RUN ||
                    pet.mode == ShimejiMascot.Mode.JUMP
            )
        }
    }

    @Test
    fun reachingEitherFloorEdgeSnapsAndStartsClimbingWithoutTwitching() {
        val leftPet = mascot(mode = ShimejiMascot.Mode.WALK, x = 1f).apply {
            facing = -1
            vx = -110f
        }
        leftPet.advance(0f, 0f, 1_080f, 1_920f, 180f, 1f / 30f, 0f, Random(4), false)
        assertEquals(ShimejiMascot.Mode.CLIMB_L, leftPet.mode)
        assertEquals(0f, leftPet.x, 0.001f)
        assertTrue(leftPet.vy < 0f)

        repeat(30) {
            leftPet.advance(0f, 0f, 1_080f, 1_920f, 180f, 1f / 30f, 0f, Random(4), false)
            assertEquals(0f, leftPet.x, 0.001f)
            assertTrue(leftPet.mode == ShimejiMascot.Mode.CLIMB_L || leftPet.mode == ShimejiMascot.Mode.HANG)
        }
    }

    @Test
    fun climbingToTopAlwaysHangsBeforeCeilingTravel() {
        val pet = mascot(mode = ShimejiMascot.Mode.WALK, x = 1f).apply {
            facing = -1
            vx = -110f
        }
        val random = Random(12)
        pet.advance(0f, 0f, 1_080f, 1_920f, 180f, 1f / 30f, 0f, random, false)
        repeat(500) {
            if (pet.mode == ShimejiMascot.Mode.CLIMB_L) {
                pet.advance(0f, 0f, 1_080f, 1_920f, 180f, 1f / 30f, 0f, random, false)
            }
        }
        assertEquals(ShimejiMascot.Mode.HANG, pet.mode)
        assertEquals(0f, pet.y, 0.001f)

        repeat(35) {
            pet.advance(0f, 0f, 1_080f, 1_920f, 180f, 1f / 30f, 0f, random, false)
        }
        assertEquals(ShimejiMascot.Mode.CEILING_CRAWL, pet.mode)
    }

    @Test
    fun slowAirbornePetInsideSnapBandGrabsWall() {
        val pet = mascot(mode = ShimejiMascot.Mode.FALL, x = 12f, y = 700f).apply {
            vx = -20f
            vy = 30f
        }
        pet.advance(0f, 0f, 1_080f, 1_920f, 180f, 1f / 60f, 0f, Random(7), false)
        assertEquals(ShimejiMascot.Mode.CLIMB_L, pet.mode)
        assertEquals(0f, pet.x, 0.001f)
    }

    @Test
    fun fastReleaseBecomesThrownAndEventuallyLands() {
        val mascot = mascot(mode = ShimejiMascot.Mode.DRAG, y = 200f)
        mascot.releaseDrag(
            releaseVx = 1_000f,
            releaseVy = -700f,
            left = 0f,
            top = 0f,
            right = 1_080f,
            bottom = 1_920f,
            sprite = 180f,
            throwThreshold = 500f
        )
        assertEquals(ShimejiMascot.Mode.THROWN, mascot.mode)

        repeat(1_000) {
            mascot.advance(0f, 0f, 1_080f, 1_920f, 180f, 1f / 60f, 0f, Random(7), false)
            if (mascot.mode != ShimejiMascot.Mode.THROWN) return@repeat
        }
        assertTrue(mascot.mode != ShimejiMascot.Mode.THROWN)
        assertTrue(mascot.y <= 1_740.01f)
    }

    @Test
    fun slowReleaseInOpenSpaceFallsInsteadOfTeleportingToEdge() {
        val mascot = mascot(mode = ShimejiMascot.Mode.DRAG, x = 400f, y = 500f)
        mascot.releaseDrag(10f, 5f, 30f, 0f, 1_050f, 1_920f, 180f, 500f)
        assertEquals(ShimejiMascot.Mode.FALL, mascot.mode)
        assertEquals(400f, mascot.x, 0.001f)
        assertEquals(500f, mascot.y, 0.001f)
    }

    @Test
    fun slowReleaseNearWallGrabsWall() {
        val mascot = mascot(mode = ShimejiMascot.Mode.DRAG, x = 32f, y = 700f)
        mascot.releaseDrag(0f, 0f, 30f, 0f, 1_050f, 1_920f, 180f, 500f)
        assertEquals(ShimejiMascot.Mode.CLIMB_L, mascot.mode)
        assertEquals(30f, mascot.x, 0.001f)
    }

    @Test
    fun airborneSpawnIsMarkedAsFalling() {
        repeat(200) { seed ->
            val mascot = ShimejiMascot.spawn(0f, 1_080f, 1_920f, 180f, 110f, seed)
            val isOnFloor = mascot.y >= 1_740f
            if (!isOnFloor) assertEquals(ShimejiMascot.Mode.FALL, mascot.mode)
        }
    }

    private fun mascot(
        mode: ShimejiMascot.Mode,
        x: Float = 200f,
        y: Float = 1_740f
    ) = ShimejiMascot(
        x = x,
        y = y,
        vx = 110f,
        vy = 0f,
        facing = 1,
        mode = mode,
        modeTimer = 2f,
        walkPhase = 0f,
        walkSpeed = 110f
    )
}
