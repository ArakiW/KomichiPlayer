package live.komichi.player.shimeji

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * 一只全局桌宠的行为状态与二维物理。
 *
 * 坐标使用 WindowManager 的左上角坐标。正常移动严格贴合地板、墙壁或天花板，
 * 只有 FALL / JUMP / THROWN / DRAG 能停留在半空，避免出现“在空气里走路”。
 */
class ShimejiMascot(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var facing: Int,
    var mode: Mode,
    var modeTimer: Float,
    var walkPhase: Float,
    var walkSpeed: Float,
    var petStyle: Int = 0
) {
    enum class Mode {
        WALK, RUN, CRAWL, CLIMB_L, CLIMB_R, CEILING_CRAWL,
        FALL, JUMP, THROWN, SIT, LIE, HANG, PETTED, SING, DRAG
    }

    private enum class HangExit { DROP, CEILING }

    private var floorBounces = 0
    private var hangExit = HangExit.DROP

    fun beginDrag() {
        mode = Mode.DRAG
        vx = 0f
        vy = 0f
        floorBounces = 0
        hangExit = HangExit.DROP
    }

    /** 快速甩动进入 THROWN；靠近边缘时抓住边缘；其余位置自然下落。 */
    fun releaseDrag(
        releaseVx: Float,
        releaseVy: Float,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        sprite: Float,
        throwThreshold: Float
    ) {
        val maxX = (right - sprite).coerceAtLeast(left)
        val floorY = (bottom - sprite).coerceAtLeast(top)
        val speed = hypot(releaseVx.toDouble(), releaseVy.toDouble()).toFloat()
        facing = when {
            releaseVx > 40f -> 1
            releaseVx < -40f -> -1
            else -> facing
        }

        if (speed >= throwThreshold) {
            mode = Mode.THROWN
            vx = releaseVx.coerceIn(-1_800f, 1_800f)
            vy = releaseVy.coerceIn(-1_800f, 1_800f)
            floorBounces = 0
            return
        }

        val grabDistance = sprite * 0.22f
        when {
            y >= floorY - grabDistance -> {
                y = floorY
                startWalk()
            }
            y <= top + grabDistance -> {
                y = top
                mode = Mode.HANG
                vx = 0f
                vy = 0f
                modeTimer = 1.5f
                hangExit = HangExit.DROP
            }
            x <= left + grabDistance -> {
                x = left
                beginClimb(-1)
            }
            x >= maxX - grabDistance -> {
                x = maxX
                beginClimb(1)
            }
            else -> {
                mode = Mode.FALL
                vx = releaseVx * 0.25f
                vy = max(0f, releaseVy * 0.2f)
            }
        }
    }

    fun pet() {
        mode = Mode.PETTED
        vx = 0f
        vy = 0f
        modeTimer = 1.35f
    }

    fun play() {
        facing *= -1
        mode = Mode.JUMP
        vx = walkSpeed * 1.25f * facing
        vy = -max(420f, walkSpeed * 3.3f)
        modeTimer = 2f
    }

    fun forceFall() {
        if (mode != Mode.DRAG && mode != Mode.THROWN) {
            mode = Mode.FALL
            vy = 0f
        }
    }

    fun advance(
        regionLeft: Float,
        regionTop: Float,
        regionW: Float,
        regionH: Float,
        sprite: Float,
        dt: Float,
        beatPhase: Float,
        rng: Random,
        isMusicPlaying: Boolean
    ) {
        if (dt <= 0f) return
        walkPhase = if (isMusicPlaying && mode == Mode.SING) beatPhase else walkPhase + dt * 8f
        if (walkPhase > 1e6f) walkPhase = 0f

        val left = regionLeft
        val top = regionTop
        val right = (regionLeft + regionW - sprite).coerceAtLeast(left)
        val bottom = (regionTop + regionH - sprite).coerceAtLeast(top)

        if (!x.isFinite() || !y.isFinite()) {
            x = (left + right) * 0.5f
            y = top
            mode = Mode.FALL
            vx = 0f
            vy = 0f
        }

        when (mode) {
            Mode.WALK -> {
                if (abs(y - bottom) > sprite * 0.12f) {
                    mode = Mode.FALL
                    vy = 0f
                    return
                }
                y = bottom
                x += vx * dt
                modeTimer -= dt
                if (clampAndHandleFloorEdge(left, right, rng)) return
                if (modeTimer <= 0f) chooseFloorAction(rng)
            }

            Mode.RUN -> {
                y = bottom
                vx = walkSpeed * 1.8f * facing
                x += vx * dt
                modeTimer -= dt
                if (x <= left || x >= right) {
                    val side = if (x <= left) -1 else 1
                    x = if (side < 0) left else right
                    beginClimb(side)
                }
                if (modeTimer <= 0f && mode == Mode.RUN) startWalk()
            }

            Mode.CRAWL -> {
                y = bottom
                vx = walkSpeed * 0.42f * facing
                x += vx * dt
                modeTimer -= dt
                if (x <= left || x >= right) {
                    val side = if (x <= left) -1 else 1
                    x = if (side < 0) left else right
                    beginClimb(side)
                }
                if (modeTimer <= 0f && mode == Mode.CRAWL) {
                    mode = Mode.LIE
                    vx = 0f
                    modeTimer = rng.nextFloat() * 2f + 1.2f
                }
            }

            Mode.FALL -> advanceAirborne(left, top, right, bottom, sprite, dt, bounce = false)
            Mode.JUMP -> advanceAirborne(left, top, right, bottom, sprite, dt, bounce = false)
            Mode.THROWN -> advanceAirborne(left, top, right, bottom, sprite, dt, bounce = true)

            Mode.CLIMB_L, Mode.CLIMB_R -> {
                x = if (mode == Mode.CLIMB_L) left else right
                facing = if (mode == Mode.CLIMB_L) 1 else -1
                y += vy * dt
                if (y <= top) {
                    y = top
                    vy = 0f
                    mode = Mode.HANG
                    modeTimer = 1.1f
                    hangExit = HangExit.CEILING
                } else if (vy > 0f && y >= floorLandingThreshold(bottom, sprite)) {
                    // 向下爬时在脚已经进入地面接触带后立即落地，避免人物明明
                    // 已靠近屏幕底边却仍播放攀爬帧。向上爬不走这条分支。
                    y = bottom
                    startWalk()
                }
            }

            Mode.CEILING_CRAWL -> {
                y = top
                vx = max(110f, walkSpeed * 0.78f) * facing
                x += vx * dt
                modeTimer -= dt
                if (x <= left || x >= right) {
                    val side = if (x <= left) -1 else 1
                    x = if (side < 0) left else right
                    beginClimb(side, descending = true)
                }
                if (modeTimer <= 0f && mode == Mode.CEILING_CRAWL) {
                    mode = Mode.HANG
                    modeTimer = rng.nextFloat() * 2f + 0.8f
                    hangExit = HangExit.DROP
                    vx = 0f
                    vy = 0f
                }
            }

            Mode.HANG -> {
                y = top
                vx = 0f
                vy = 0f
                modeTimer -= dt
                if (modeTimer <= 0f) {
                    if (hangExit == HangExit.CEILING) {
                        mode = Mode.CEILING_CRAWL
                        vx = max(110f, walkSpeed * 0.78f) * facing
                        modeTimer = rng.nextFloat() * 4f + 4f
                    } else {
                        mode = Mode.FALL
                        vy = 0f
                    }
                }
            }

            Mode.SIT -> {
                y = bottom
                vx = 0f
                modeTimer -= dt
                if (modeTimer <= 0f) {
                    if (rng.nextFloat() < 0.34f) {
                        mode = Mode.LIE
                        modeTimer = rng.nextFloat() * 3f + 1.5f
                    } else startWalk()
                }
            }

            Mode.LIE -> {
                y = bottom
                vx = 0f
                modeTimer -= dt
                if (modeTimer <= 0f) startWalk()
            }

            Mode.PETTED -> {
                vx = 0f
                vy = 0f
                modeTimer -= dt
                if (modeTimer <= 0f) {
                    if (y >= bottom - sprite * 0.15f) {
                        y = bottom
                        mode = Mode.SIT
                        modeTimer = 1.6f
                    } else mode = Mode.FALL
                }
            }

            Mode.SING -> {
                y = bottom
                vx = 0f
                if (!isMusicPlaying) startWalk()
            }

            Mode.DRAG -> Unit
        }
    }

    private fun advanceAirborne(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        sprite: Float,
        dt: Float,
        bounce: Boolean
    ) {
        vy += 900f * dt
        x += vx * dt
        y += vy * dt
        vx *= 0.998f

        val snap = sprite * 0.12f
        val canGrabWall = y > top + sprite * 0.04f && y < bottom - sprite * 0.12f &&
            (!bounce || abs(vx) < walkSpeed * 3f)
        if (canGrabWall && x <= left + snap) {
            x = left
            beginClimb(-1)
            return
        } else if (canGrabWall && x >= right - snap) {
            x = right
            beginClimb(1)
            return
        } else if (x <= left) {
            x = left
            vx = abs(vx) * if (bounce) 0.68f else 0.2f
            facing = 1
        } else if (x >= right) {
            x = right
            vx = -abs(vx) * if (bounce) 0.68f else 0.2f
            facing = -1
        }
        if (y >= bottom) {
            y = bottom
            if (bounce && floorBounces < 1 && abs(vy) > 420f) {
                vy = -abs(vy) * 0.32f
                vx *= 0.7f
                floorBounces++
            } else {
                floorBounces = 0
                startWalk()
            }
        }
    }

    private fun clampAndHandleFloorEdge(left: Float, right: Float, rng: Random): Boolean {
        if (x > left && x < right) return false
        val side = if (x <= left) -1 else 1
        x = if (side < 0) left else right
        beginClimb(side)
        return true
    }

    private fun chooseFloorAction(rng: Random) {
        when (rng.nextFloat()) {
            in 0f..<0.22f -> {
                mode = Mode.RUN
                modeTimer = rng.nextFloat() * 2f + 1.2f
            }
            in 0.22f..<0.34f -> {
                mode = Mode.JUMP
                vx = walkSpeed * 1.1f * facing
                vy = -max(360f, walkSpeed * 3f)
            }
            else -> {
                facing = if (rng.nextBoolean()) 1 else -1
                startWalk()
            }
        }
    }

    private fun beginClimb(side: Int, descending: Boolean = false) {
        mode = if (side < 0) Mode.CLIMB_L else Mode.CLIMB_R
        facing = if (side < 0) 1 else -1
        vx = 0f
        val climbSpeed = max(240f, walkSpeed * 1.65f)
        vy = if (descending) climbSpeed else -climbSpeed
        modeTimer = Float.POSITIVE_INFINITY
    }

    /**
     * 屏幕下边是唯一地面。用一个很窄的接触带提前完成“墙 -> 地面”转角，
     * 只影响向下攀爬，不会让刚从地面开始向上爬的角色被立刻吸回地面。
     */
    private fun floorLandingThreshold(bottom: Float, sprite: Float): Float =
        (bottom - sprite * FLOOR_CONTACT_RATIO).coerceAtLeast(0f)

    private fun startWalk() {
        mode = Mode.WALK
        vx = walkSpeed * facing
        vy = 0f
        modeTimer = 2.2f
    }

    fun walkBounce(): Float = when (mode) {
        Mode.WALK, Mode.SING -> abs(sin(walkPhase.toDouble()).toFloat()) * 1.5f
        Mode.RUN -> abs(sin(walkPhase.toDouble() * 1.5).toFloat()) * 2f
        Mode.HANG, Mode.PETTED -> sin(walkPhase.toDouble() * 0.5).toFloat() * 1.2f
        else -> 0f
    }

    fun walkSwayDeg(): Float = when (mode) {
        Mode.SING -> sin(walkPhase.toDouble() * 0.7).toFloat() * 1.5f
        Mode.HANG -> sin(walkPhase.toDouble() * 0.6).toFloat() * 1.2f
        Mode.FALL, Mode.JUMP -> sin(walkPhase.toDouble() * 0.5).toFloat() * 10f
        Mode.THROWN -> walkPhase * 18f
        else -> 0f
    }

    /**
     * 精灵在屏幕坐标中的水平朝向。15 帧素材本身朝右，因此左墙攀爬镜像、
     * 右墙攀爬保持原图；攀爬时的 [facing] 还负责到顶后的横移方向，不能混用。
     */
    fun renderFacingScaleX(): Float = when (mode) {
        Mode.CLIMB_L -> -1f
        Mode.CLIMB_R -> 1f
        else -> if (facing > 0) 1f else -1f
    }

    /**
     * 地面活动仍可保留用户设置的安全边距，但攀爬窗口必须落在物理屏幕边缘，
     * 否则即使帧内手掌已经顶到 View 边缘，屏幕上仍会看到整段空隙。
     */
    fun wallAlignedWindowX(modeledX: Float, screenWidth: Float, sprite: Float): Float = when (mode) {
        Mode.CLIMB_L -> 0f
        Mode.CLIMB_R -> (screenWidth - sprite).coerceAtLeast(0f)
        else -> modeledX
    }

    /**
     * 两套素材使用同一 5x3/15 帧动作契约：
     * 0..4 仅用于地面走路，5..9 仅用于左右墙攀爬，13..14 仅用于顶部悬挂。
     *
     * 旧实现把 SIT/LIE/PETTED/FALL 复用到 6/10/12/13，恰好都是攀爬、
     * 顶边或悬挂姿势，导致角色在地面和半空也像在爬墙。
     */
    fun walkFrame(): Int = when (mode) {
        Mode.WALK, Mode.SING, Mode.CRAWL -> cycleFrames(0, 5, 0.62f)
        Mode.RUN -> cycleFrames(0, 5, 1.05f)
        Mode.CLIMB_L, Mode.CLIMB_R -> cycleFrames(5, 5, 0.72f)
        Mode.CEILING_CRAWL, Mode.HANG -> cycleFrames(13, 2, 0.36f)
        Mode.FALL, Mode.JUMP, Mode.THROWN -> 2
        Mode.SIT, Mode.LIE, Mode.PETTED -> 0
        Mode.DRAG -> 13
    }

    private fun cycleFrames(start: Int, count: Int, rate: Float): Int =
        start + (((walkPhase * rate).toInt() % count + count) % count)

    fun headBob(): Float {
        if (mode != Mode.SING && mode != Mode.PETTED) return 0f
        val s = sin(walkPhase.toDouble()).toFloat()
        return if (s > 0.7f) (s - 0.7f) / 0.3f * 5f else 0f
    }

    companion object {
        private const val FLOOR_CONTACT_RATIO = 0.10f

        fun spawn(
            regionLeft: Float,
            regionW: Float,
            regionH: Float,
            sprite: Float,
            walkSpeed: Float,
            seedOffset: Int,
            petStyle: Int = 0
        ): ShimejiMascot {
            val rng = Random(System.nanoTime() + seedOffset * 9_973L)
            val facing = if (rng.nextBoolean()) 1 else -1
            val safeW = max(0f, regionW - sprite)
            val startsOnFloor = rng.nextFloat() < 0.72f
            val y = if (startsOnFloor) regionH - sprite
            else rng.nextFloat() * max(1f, regionH * 0.45f)
            return ShimejiMascot(
                x = regionLeft + rng.nextFloat() * safeW,
                y = y,
                vx = walkSpeed * facing,
                vy = 0f,
                facing = facing,
                mode = if (startsOnFloor) Mode.WALK else Mode.FALL,
                modeTimer = rng.nextFloat() * 3f + 1f,
                walkPhase = rng.nextFloat() * 6.28f,
                walkSpeed = walkSpeed,
                petStyle = petStyle
            )
        }
    }
}
