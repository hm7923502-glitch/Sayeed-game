package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.model.MatchPlayer
import com.example.model.OperatorSpec
import com.example.model.ServerRegion
import com.example.model.WeaponRarity
import com.example.model.WeaponSpec
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CrimsonSignal
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EpicViolet
import com.example.ui.theme.SafeGreen
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

const val WORLD_SIZE = 2400f

enum class ArenaPhase {
    DROPPING,
    COMBAT,
    FINISHED
}

data class ArenaSector(
    val id: String,
    val enName: String,
    val jaName: String,
    val centerX: Float,
    val centerY: Float,
    val accentColor: Color
)

data class ArenaObstacle(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val heightFactor: Float,
    val trimColor: Color
)

enum class LootKind {
    WEAPON,
    ARMOR_PLATE,
    MEDKIT
}

data class ArenaLoot(
    val id: String,
    val x: Float,
    val y: Float,
    val kind: LootKind,
    val weapon: WeaponSpec? = null,
    val rarity: WeaponRarity = WeaponRarity.COMMON,
    val collected: Boolean = false
)

data class ArenaCombatant(
    val id: String,
    val callsign: String,
    val operator: OperatorSpec,
    val originRegion: ServerRegion,
    val isLocal: Boolean,
    val isRemoteHuman: Boolean,
    val x: Float,
    val y: Float,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val headingRad: Float = 0f,
    val hp: Float = 100f,
    val maxHp: Float = 100f,
    val shield: Float = 50f,
    val maxShield: Float = 100f,
    val weapon: WeaponSpec = WeaponSpec.KURO_47,
    val ammoInMag: Int = 30,
    val plates: Int = 2,
    val kills: Int = 0,
    val alive: Boolean = true,
    val lastShotMs: Long = 0L,
    val reloadFinishMs: Long = 0L,
    val dashCooldownUntilMs: Long = 0L,
    val muzzleFlashUntilMs: Long = 0L,
    val hitFlashUntilMs: Long = 0L,
    val micActive: Boolean = false,
    val speakingLevel: Float = 0f,
    val aiStrafeSign: Float = 1f,
    val aiNextDecisionMs: Long = 0L
)

data class ArenaProjectile(
    val id: Long,
    val ownerId: String,
    val x: Float,
    val y: Float,
    val prevX: Float,
    val prevY: Float,
    val vx: Float,
    val vy: Float,
    val damage: Float,
    val remainingRange: Float,
    val color: Color
)

data class ArenaParticle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val radius: Float,
    val color: Color,
    val life: Float,
    val maxLife: Float
)

data class FloatingDamageText(
    val id: Long,
    val x: Float,
    val y: Float,
    val amount: Int,
    val isShieldBreak: Boolean,
    val life: Float
)

data class KillFeedEntry(
    val id: Long,
    val killerName: String,
    val victimName: String,
    val weaponNameEn: String,
    val weaponNameJa: String,
    val timestampMs: Long
)

data class TacticalPingMarker(
    val x: Float,
    val y: Float,
    val type: String,
    val callsign: String,
    val createdMs: Long
)

data class BattleArenaState(
    val phase: ArenaPhase = ArenaPhase.DROPPING,
    val dropProgress: Float = 0f,
    val elapsedMs: Long = 0L,
    val combatants: List<ArenaCombatant> = emptyList(),
    val obstacles: List<ArenaObstacle> = emptyList(),
    val sectors: List<ArenaSector> = emptyList(),
    val lootItems: List<ArenaLoot> = emptyList(),
    val projectiles: List<ArenaProjectile> = emptyList(),
    val particles: List<ArenaParticle> = emptyList(),
    val damageNumbers: List<FloatingDamageText> = emptyList(),
    val killFeed: List<KillFeedEntry> = emptyList(),
    val pings: List<TacticalPingMarker> = emptyList(),
    val zoneCenterX: Float = WORLD_SIZE * 0.5f,
    val zoneCenterY: Float = WORLD_SIZE * 0.5f,
    val zoneRadius: Float = WORLD_SIZE * 0.48f,
    val targetZoneRadius: Float = WORLD_SIZE * 0.16f,
    val stormPulsePhase: Float = 0f,
    val localOutsideZone: Boolean = false,
    val localIsAds: Boolean = false,
    val localReloadProgress: Float = 0f,
    val placement: Int = 12,
    val winnerCallsign: String = "",
    val didWin: Boolean = false,
    val hitMarkerFlashUntilMs: Long = 0L,
    val screenShake: Float = 0f
) {
    val localPlayer: ArenaCombatant?
        get() = combatants.firstOrNull { it.isLocal }

    val aliveCount: Int
        get() = combatants.count { it.alive }
}

class BattleRoyaleEngine {

    private var nextId = 1L

    fun createInitialState(
        localUid: String,
        localCallsign: String,
        localOperator: OperatorSpec,
        localRegion: ServerRegion,
        remotePlayers: List<MatchPlayer>
    ): BattleArenaState {
        val sectors = listOf(
            ArenaSector("shibuya", "SHIBUYA CORE", "渋谷コア", WORLD_SIZE * 0.5f, WORLD_SIZE * 0.5f, ElectricCyan),
            ArenaSector("reactor", "REACTOR DOCKS", "原子炉埠頭", WORLD_SIZE * 0.22f, WORLD_SIZE * 0.24f, AmberGold),
            ArenaSector("skybridge", "SKYBRIDGE PLAZA", "スカイブリッジ", WORLD_SIZE * 0.78f, WORLD_SIZE * 0.24f, EpicViolet),
            ArenaSector("shrine", "OBSIDIAN SHRINE", "黒曜神社", WORLD_SIZE * 0.24f, WORLD_SIZE * 0.78f, CrimsonSignal),
            ArenaSector("maglev", "MAGLEV YARD", "リニア操車場", WORLD_SIZE * 0.78f, WORLD_SIZE * 0.76f, SafeGreen)
        )

        val obstacles = buildArenaArchitecture()
        val loot = buildArenaLoot(obstacles)

        val localMaxShield = if (localOperator == OperatorSpec.TETSU) 125f else 100f
        val localSpawn = findClearSpawn(WORLD_SIZE * 0.5f, WORLD_SIZE * 0.54f, obstacles)

        val combatants = mutableListOf<ArenaCombatant>()
        combatants += ArenaCombatant(
            id = localUid,
            callsign = localCallsign,
            operator = localOperator,
            originRegion = localRegion,
            isLocal = true,
            isRemoteHuman = false,
            x = localSpawn.first,
            y = localSpawn.second,
            shield = if (localOperator == OperatorSpec.TETSU) 75f else 50f,
            maxShield = localMaxShield,
            weapon = WeaponSpec.KURO_47,
            ammoInMag = WeaponSpec.KURO_47.magSize
        )

        // Add remote real-time multiplayer players from Firestore
        remotePlayers.filter { it.userId != localUid }.forEachIndexed { idx, mp ->
            val op = OperatorSpec.fromId(mp.operatorId)
            val angle = (idx + 1) * (2f * PI.toFloat() / max(1, remotePlayers.size))
            val fallbackPos = findClearSpawn(
                WORLD_SIZE * 0.5f + cos(angle) * 520f,
                WORLD_SIZE * 0.5f + sin(angle) * 520f,
                obstacles
            )
            val rx = if (mp.posX in 0.05..0.95) (mp.posX.toFloat() * WORLD_SIZE) else fallbackPos.first
            val ry = if (mp.posY in 0.05..0.95) (mp.posY.toFloat() * WORLD_SIZE) else fallbackPos.second
            combatants += ArenaCombatant(
                id = mp.userId,
                callsign = mp.callsign.ifBlank { "OP-${idx + 2}" },
                operator = op,
                originRegion = ServerRegion.fromCode(mp.originRegion),
                isLocal = false,
                isRemoteHuman = true,
                x = rx,
                y = ry,
                headingRad = Math.toRadians(mp.headingDeg).toFloat(),
                hp = mp.hp.toFloat().coerceIn(0f, 100f),
                shield = mp.shield.toFloat().coerceIn(0f, 125f),
                kills = mp.kills.toInt(),
                weapon = WeaponSpec.fromId(mp.weaponId),
                alive = mp.alive,
                micActive = mp.micActive,
                speakingLevel = mp.speakingLevel.toFloat()
            )
        }

        // Fill remaining slots up to 12 with regional cross-server tactical AI combatants
        val botRoster = listOf(
            Triple("KAZE-TYO", OperatorSpec.KAGEROU, ServerRegion.JP_TYO),
            Triple("AKIRA-09", OperatorSpec.RAIJIN, ServerRegion.JP_TYO),
            Triple("TETSUO-JP", OperatorSpec.TETSU, ServerRegion.JP_TYO),
            Triple("NOVA-PDX", OperatorSpec.RAIJIN, ServerRegion.US_PDX),
            Triple("VALKYRIE-EU", OperatorSpec.KAGEROU, ServerRegion.EU_FRA),
            Triple("ZERO-SIN", OperatorSpec.TETSU, ServerRegion.SG_SIN),
            Triple("HIBIKI-JP", OperatorSpec.KAGEROU, ServerRegion.JP_TYO),
            Triple("VORTEX-US", OperatorSpec.RAIJIN, ServerRegion.US_PDX),
            Triple("KRONOS-EU", OperatorSpec.TETSU, ServerRegion.EU_FRA),
            Triple("SHINOBI-SG", OperatorSpec.KAGEROU, ServerRegion.SG_SIN),
            Triple("MIKAZE-07", OperatorSpec.RAIJIN, ServerRegion.JP_TYO)
        )

        var botIdx = 0
        while (combatants.size < 12 && botIdx < botRoster.size) {
            val (name, op, region) = botRoster[botIdx]
            val ringAngle = (botIdx * 2f * PI.toFloat()) / 11f
            val dist = 620f + (botIdx % 3) * 180f
            val spawn = findClearSpawn(
                WORLD_SIZE * 0.5f + cos(ringAngle) * dist,
                WORLD_SIZE * 0.5f + sin(ringAngle) * dist,
                obstacles
            )
            val botWeapon = when (botIdx % 4) {
                0 -> WeaponSpec.KURO_47
                1 -> WeaponSpec.SHINOBI_SMG
                2 -> WeaponSpec.ONI_SHOTGUN
                else -> WeaponSpec.RAIJIN_RAIL
            }
            combatants += ArenaCombatant(
                id = "bot_$botIdx",
                callsign = name,
                operator = op,
                originRegion = region,
                isLocal = false,
                isRemoteHuman = false,
                x = spawn.first,
                y = spawn.second,
                headingRad = ringAngle + PI.toFloat(),
                weapon = botWeapon,
                ammoInMag = botWeapon.magSize,
                aiStrafeSign = if (botIdx % 2 == 0) 1f else -1f
            )
            botIdx++
        }

        return BattleArenaState(
            phase = ArenaPhase.DROPPING,
            dropProgress = 0f,
            combatants = combatants,
            obstacles = obstacles,
            sectors = sectors,
            lootItems = loot,
            zoneCenterX = WORLD_SIZE * (0.46f + Random.nextFloat() * 0.08f),
            zoneCenterY = WORLD_SIZE * (0.46f + Random.nextFloat() * 0.08f),
            zoneRadius = WORLD_SIZE * 0.48f,
            placement = combatants.size
        )
    }

    fun step(
        state: BattleArenaState,
        dtSec: Float,
        moveX: Float,
        moveY: Float,
        aimX: Float,
        aimY: Float,
        isFiring: Boolean,
        isAds: Boolean,
        autoFire: Boolean,
        aimAssist: Boolean,
        sensitivity: Float,
        remotePlayers: List<MatchPlayer>,
        localMicActive: Boolean,
        localSpeakingLevel: Float
    ): BattleArenaState {
        if (state.phase == ArenaPhase.FINISHED) return state

        val clampedDt = dtSec.coerceIn(0.004f, 0.05f)
        val newElapsed = state.elapsedMs + (clampedDt * 1000f).toLong()
        val pulse = (state.stormPulsePhase + clampedDt * 2.4f) % (2f * PI.toFloat())

        // Dropping intro phase (2.2s cinematic drop pod descent)
        if (state.phase == ArenaPhase.DROPPING) {
            val nextDrop = (state.dropProgress + clampedDt / 2.2f).coerceAtMost(1f)
            val updatedParticles = updateParticles(state.particles, clampedDt).toMutableList()
            val local = state.localPlayer
            if (local != null && Random.nextFloat() < 0.7f) {
                updatedParticles += ArenaParticle(
                    x = local.x + (Random.nextFloat() - 0.5f) * 28f,
                    y = local.y + (Random.nextFloat() - 0.5f) * 28f,
                    vx = (Random.nextFloat() - 0.5f) * 80f,
                    vy = -120f - Random.nextFloat() * 80f,
                    radius = 5f + Random.nextFloat() * 6f,
                    color = if (Random.nextBoolean()) ElectricCyan else CrimsonSignal,
                    life = 0.35f,
                    maxLife = 0.35f
                )
            }
            val landed = nextDrop >= 1f
            if (landed && local != null) {
                repeat(24) { i ->
                    val a = i * (2f * PI.toFloat() / 24f)
                    updatedParticles += ArenaParticle(
                        x = local.x,
                        y = local.y,
                        vx = cos(a) * 240f,
                        vy = sin(a) * 240f,
                        radius = 6f,
                        color = ElectricCyan,
                        life = 0.5f,
                        maxLife = 0.5f
                    )
                }
            }
            return state.copy(
                phase = if (landed) ArenaPhase.COMBAT else ArenaPhase.DROPPING,
                dropProgress = nextDrop,
                elapsedMs = newElapsed,
                stormPulsePhase = pulse,
                particles = updatedParticles,
                screenShake = if (landed) 12f else 0f
            )
        }

        // Combat phase
        val nextZoneRadius = max(state.targetZoneRadius, state.zoneRadius - clampedDt * 9.5f)
        val combatants = state.combatants.toMutableList()
        val projectiles = state.projectiles.toMutableList()
        val particles = updateParticles(state.particles, clampedDt).toMutableList()
        val damages = state.damageNumbers.mapNotNull {
            val nl = it.life - clampedDt
            if (nl <= 0f) null else it.copy(y = it.y - 38f * clampedDt, life = nl)
        }.toMutableList()
        val killFeed = state.killFeed.filter { newElapsed - it.timestampMs < 6500L }.toMutableList()
        val lootItems = state.lootItems.toMutableList()
        val remoteById = remotePlayers.associateBy { it.userId }
        var hitMarkerUntil = state.hitMarkerFlashUntilMs
        var screenShake = max(0f, state.screenShake - clampedDt * 28f)

        // Update each combatant
        for (i in combatants.indices) {
            var c = combatants[i]
            if (!c.alive) continue

            // Sync remote human state from Firestore if present
            if (c.isRemoteHuman) {
                val remote = remoteById[c.id]
                if (remote != null) {
                    c = c.copy(
                        x = (remote.posX.toFloat() * WORLD_SIZE).coerceIn(40f, WORLD_SIZE - 40f),
                        y = (remote.posY.toFloat() * WORLD_SIZE).coerceIn(40f, WORLD_SIZE - 40f),
                        headingRad = Math.toRadians(remote.headingDeg).toFloat(),
                        hp = remote.hp.toFloat(),
                        shield = remote.shield.toFloat(),
                        kills = remote.kills.toInt(),
                        weapon = WeaponSpec.fromId(remote.weaponId),
                        alive = remote.alive,
                        micActive = remote.micActive,
                        speakingLevel = remote.speakingLevel.toFloat()
                    )
                    combatants[i] = c
                    continue
                }
            }

            // Storm damage check
            val distFromCenter = hypot(c.x - state.zoneCenterX, c.y - state.zoneCenterY)
            if (distFromCenter > nextZoneRadius) {
                val stormDmg = 5.5f * clampedDt
                c = applyDamage(c, stormDmg)
            }

            // Operator passive perk: Raijin slow shield regen after 4s out of combat
            if (c.operator == OperatorSpec.RAIJIN && newElapsed - c.hitFlashUntilMs > 4000L && c.shield < c.maxShield && c.alive) {
                c = c.copy(shield = min(c.maxShield, c.shield + 2.5f * clampedDt))
            }

            // Reload completion
            if (c.reloadFinishMs in 1..newElapsed) {
                c = c.copy(ammoInMag = c.weapon.magSize, reloadFinishMs = 0L)
            }

            if (c.isLocal) {
                // Local player movement
                val baseSpeed = if (isAds) 185f else 275f
                val dashBoost = if (c.dashCooldownUntilMs - newElapsed > 2700L) 2.25f else 1f
                val speed = baseSpeed * dashBoost
                val mag = hypot(moveX, moveY)
                val normMx = if (mag > 1f) moveX / mag else moveX
                val normMy = if (mag > 1f) moveY / mag else moveY
                val resolved = moveWithCollisions(
                    c.x, c.y,
                    normMx * speed * clampedDt,
                    normMy * speed * clampedDt,
                    18f,
                    state.obstacles
                )

                var nextHeading = c.headingRad
                val aimMag = hypot(aimX, aimY)
                if (aimMag > 0.15f) {
                    val targetAngle = atan2(aimY, aimX)
                    nextHeading = lerpAngle(c.headingRad, targetAngle, (clampedDt * 12f * sensitivity).coerceAtMost(1f))
                } else if (mag > 0.2f && !isFiring) {
                    nextHeading = atan2(normMy, normMx)
                }

                // Tactical Aim Assist / Auto-Fire target detection
                val nearestEnemy = combatants.filter { !it.isLocal && it.alive }
                    .minByOrNull { hypot(it.x - resolved.first, it.y - resolved.second) }

                var autoFireTrigger = false
                if (nearestEnemy != null) {
                    val distToEnemy = hypot(nearestEnemy.x - resolved.first, nearestEnemy.y - resolved.second)
                    val angleToEnemy = atan2(nearestEnemy.y - resolved.second, nearestEnemy.x - resolved.first)
                    val angleDiff = kotlin.math.abs(normalizeAngle(angleToEnemy - nextHeading))
                    if (aimAssist && distToEnemy <= c.weapon.rangeWorld && angleDiff < 0.34f && (isFiring || aimMag > 0.2f)) {
                        nextHeading = lerpAngle(nextHeading, angleToEnemy, 0.25f)
                    }
                    if (autoFire && distToEnemy <= c.weapon.rangeWorld * 0.9f && angleDiff < 0.28f && hasLineOfSight(resolved.first, resolved.second, nearestEnemy.x, nearestEnemy.y, state.obstacles)) {
                        autoFireTrigger = true
                    }
                }

                c = c.copy(
                    x = resolved.first,
                    y = resolved.second,
                    headingRad = nextHeading,
                    micActive = localMicActive,
                    speakingLevel = localSpeakingLevel
                )

                // Loot pickup
                for (li in lootItems.indices) {
                    val item = lootItems[li]
                    if (!item.collected && hypot(item.x - c.x, item.y - c.y) < 38f) {
                        lootItems[li] = item.copy(collected = true)
                        c = when (item.kind) {
                            LootKind.WEAPON -> {
                                val w = item.weapon ?: c.weapon
                                c.copy(weapon = w, ammoInMag = w.magSize, reloadFinishMs = 0L)
                            }
                            LootKind.ARMOR_PLATE -> c.copy(plates = (c.plates + 1).coerceAtMost(5))
                            LootKind.MEDKIT -> c.copy(hp = min(c.maxHp, c.hp + 45f))
                        }
                        repeat(8) {
                            val a = Random.nextFloat() * 2f * PI.toFloat()
                            particles += ArenaParticle(
                                x = item.x, y = item.y,
                                vx = cos(a) * 90f, vy = sin(a) * 90f,
                                radius = 4f, color = item.rarity.color, life = 0.35f, maxLife = 0.35f
                            )
                        }
                    }
                }

                // Local firing
                val wantsFire = (isFiring || autoFireTrigger) && c.reloadFinishMs == 0L
                if (wantsFire && c.ammoInMag > 0 && newElapsed - c.lastShotMs >= c.weapon.fireRateMs) {
                    val fired = spawnWeaponShots(c, newElapsed, isAds)
                    projectiles += fired.first
                    particles += fired.second
                    screenShake = max(screenShake, if (c.weapon == WeaponSpec.RAIJIN_RAIL || c.weapon == WeaponSpec.ONI_SHOTGUN) 5.5f else 2.2f)
                    val remainingAmmo = c.ammoInMag - 1
                    c = c.copy(
                        ammoInMag = remainingAmmo,
                        lastShotMs = newElapsed,
                        muzzleFlashUntilMs = newElapsed + 75L,
                        reloadFinishMs = if (remainingAmmo <= 0) newElapsed + 1350L else 0L
                    )
                }
            } else {
                // Tactical AI Bot behavior
                val distCenter = hypot(c.x - state.zoneCenterX, c.y - state.zoneCenterY)
                val target = combatants.filter { it.id != c.id && it.alive }
                    .minByOrNull { hypot(it.x - c.x, it.y - c.y) }

                var desiredDx = 0f
                var desiredDy = 0f
                var desiredHeading = c.headingRad
                var botShouldFire = false

                if (distCenter > nextZoneRadius * 0.88f) {
                    // Run toward safe zone center
                    val a = atan2(state.zoneCenterY - c.y, state.zoneCenterX - c.x)
                    desiredDx = cos(a)
                    desiredDy = sin(a)
                    desiredHeading = a
                } else if (target != null) {
                    val distTarget = hypot(target.x - c.x, target.y - c.y)
                    val aToTarget = atan2(target.y - c.y, target.x - c.x)
                    desiredHeading = aToTarget
                    if (newElapsed > c.aiNextDecisionMs) {
                        c = c.copy(
                            aiStrafeSign = if (Random.nextBoolean()) 1f else -1f,
                            aiNextDecisionMs = newElapsed + 900L + Random.nextLong(900L)
                        )
                    }
                    val strafeAngle = aToTarget + c.aiStrafeSign * (PI.toFloat() * 0.5f)
                    val approachFactor = when {
                        distTarget > c.weapon.rangeWorld * 0.72f -> 0.85f
                        distTarget < 140f -> -0.5f
                        else -> 0.1f
                    }
                    desiredDx = cos(aToTarget) * approachFactor + cos(strafeAngle) * 0.7f
                    desiredDy = sin(aToTarget) * approachFactor + sin(strafeAngle) * 0.7f

                    if (distTarget <= c.weapon.rangeWorld * 0.92f &&
                        hasLineOfSight(c.x, c.y, target.x, target.y, state.obstacles)
                    ) {
                        botShouldFire = true
                    }
                }

                val dMag = hypot(desiredDx, desiredDy).coerceAtLeast(0.001f)
                val botSpeed = 190f
                val resolved = moveWithCollisions(
                    c.x, c.y,
                    (desiredDx / dMag) * botSpeed * clampedDt,
                    (desiredDy / dMag) * botSpeed * clampedDt,
                    18f,
                    state.obstacles
                )
                c = c.copy(
                    x = resolved.first,
                    y = resolved.second,
                    headingRad = lerpAngle(c.headingRad, desiredHeading, (clampedDt * 6f).coerceAtMost(1f))
                )

                if (botShouldFire && c.reloadFinishMs == 0L && newElapsed - c.lastShotMs >= (c.weapon.fireRateMs * 2.1f).toLong()) {
                    if (c.ammoInMag > 0) {
                        val fired = spawnWeaponShots(c, newElapsed, isAds = false)
                        projectiles += fired.first
                        particles += fired.second
                        val rem = c.ammoInMag - 1
                        c = c.copy(
                            ammoInMag = rem,
                            lastShotMs = newElapsed,
                            muzzleFlashUntilMs = newElapsed + 65L,
                            reloadFinishMs = if (rem <= 0) newElapsed + 1800L else 0L
                        )
                    }
                }
            }

            combatants[i] = c
        }

        // Advance projectiles and check obstacle / combatant hits
        val survivingProjectiles = mutableListOf<ArenaProjectile>()
        for (proj in projectiles) {
            val nx = proj.x + proj.vx * clampedDt
            val ny = proj.y + proj.vy * clampedDt
            val stepDist = hypot(nx - proj.x, ny - proj.y)
            val remRange = proj.remainingRange - stepDist

            if (nx < 0f || nx > WORLD_SIZE || ny < 0f || ny > WORLD_SIZE || remRange <= 0f) {
                continue
            }

            // Obstacle impact
            if (pointHitsObstacle(nx, ny, state.obstacles)) {
                repeat(4) {
                    val a = Random.nextFloat() * 2f * PI.toFloat()
                    particles += ArenaParticle(
                        x = nx, y = ny,
                        vx = cos(a) * 110f, vy = sin(a) * 110f,
                        radius = 3f, color = proj.color, life = 0.22f, maxLife = 0.22f
                    )
                }
                continue
            }

            // Combatant impact
            var hitTargetIndex = -1
            for (ci in combatants.indices) {
                val target = combatants[ci]
                if (!target.alive || target.id == proj.ownerId) continue
                if (hypot(nx - target.x, ny - target.y) <= 22f) {
                    hitTargetIndex = ci
                    break
                }
            }

            if (hitTargetIndex >= 0) {
                val victim = combatants[hitTargetIndex]
                val hadShield = victim.shield > 0f
                val damaged = applyDamage(victim, proj.damage).copy(hitFlashUntilMs = newElapsed + 120L)
                val brokeShield = hadShield && damaged.shield <= 0f
                combatants[hitTargetIndex] = damaged

                if (proj.ownerId == state.localPlayer?.id) {
                    hitMarkerUntil = newElapsed + 160L
                    damages += FloatingDamageText(
                        id = nextId++,
                        x = victim.x + (Random.nextFloat() - 0.5f) * 18f,
                        y = victim.y - 24f,
                        amount = proj.damage.toInt(),
                        isShieldBreak = brokeShield,
                        life = 0.7f
                    )
                }

                repeat(if (brokeShield) 12 else 6) {
                    val a = Random.nextFloat() * 2f * PI.toFloat()
                    particles += ArenaParticle(
                        x = nx, y = ny,
                        vx = cos(a) * 150f, vy = sin(a) * 150f,
                        radius = if (brokeShield) 4.5f else 3f,
                        color = if (brokeShield) ElectricCyan else CrimsonSignal,
                        life = 0.3f, maxLife = 0.3f
                    )
                }

                if (!damaged.alive) {
                    val killerIdx = combatants.indexOfFirst { it.id == proj.ownerId }
                    if (killerIdx >= 0) {
                        val killer = combatants[killerIdx]
                        combatants[killerIdx] = killer.copy(kills = killer.kills + 1)
                        killFeed += KillFeedEntry(
                            id = nextId++,
                            killerName = killer.callsign,
                            victimName = victim.callsign,
                            weaponNameEn = killer.weapon.enName,
                            weaponNameJa = killer.weapon.jaName,
                            timestampMs = newElapsed
                        )
                    }
                    // Elimination explosion burst
                    repeat(20) {
                        val a = Random.nextFloat() * 2f * PI.toFloat()
                        val spd = 80f + Random.nextFloat() * 190f
                        particles += ArenaParticle(
                            x = victim.x, y = victim.y,
                            vx = cos(a) * spd, vy = sin(a) * spd,
                            radius = 5.5f,
                            color = if (it % 2 == 0) CrimsonSignal else AmberGold,
                            life = 0.55f, maxLife = 0.55f
                        )
                    }
                    // Drop armor plate at eliminated player
                    lootItems += ArenaLoot(
                        id = "drop_${nextId++}",
                        x = victim.x,
                        y = victim.y,
                        kind = LootKind.ARMOR_PLATE,
                        rarity = WeaponRarity.RARE
                    )
                }
                continue
            }

            survivingProjectiles += proj.copy(x = nx, y = ny, prevX = proj.x, prevY = proj.y, remainingRange = remRange)
        }

        // Check match end conditions
        val local = combatants.firstOrNull { it.isLocal }
        val aliveList = combatants.filter { it.alive }
        val isLocalEliminated = local == null || !local.alive
        val isVictory = local != null && local.alive && aliveList.size <= 1
        val finished = isLocalEliminated || isVictory

        val localOutside = local != null && hypot(local.x - state.zoneCenterX, local.y - state.zoneCenterY) > nextZoneRadius
        val reloadProg = if (local != null && local.reloadFinishMs > newElapsed) {
            (1f - ((local.reloadFinishMs - newElapsed) / 1350f)).coerceIn(0f, 1f)
        } else 0f

        val placement = when {
            isVictory -> 1
            isLocalEliminated -> (aliveList.size + 1).coerceAtLeast(2)
            else -> aliveList.size
        }

        return state.copy(
            phase = if (finished) ArenaPhase.FINISHED else ArenaPhase.COMBAT,
            elapsedMs = newElapsed,
            combatants = combatants,
            lootItems = lootItems,
            projectiles = survivingProjectiles,
            particles = particles,
            damageNumbers = damages,
            killFeed = killFeed,
            zoneRadius = nextZoneRadius,
            stormPulsePhase = pulse,
            localOutsideZone = localOutside,
            localIsAds = isAds,
            localReloadProgress = reloadProg,
            placement = placement,
            winnerCallsign = if (isVictory) local?.callsign.orEmpty() else aliveList.firstOrNull()?.callsign.orEmpty(),
            didWin = isVictory,
            hitMarkerFlashUntilMs = hitMarkerUntil,
            screenShake = screenShake
        )
    }

    fun triggerLocalReload(state: BattleArenaState): BattleArenaState {
        val updated = state.combatants.map { c ->
            if (c.isLocal && c.alive && c.reloadFinishMs == 0L && c.ammoInMag < c.weapon.magSize) {
                c.copy(reloadFinishMs = state.elapsedMs + 1350L)
            } else c
        }
        return state.copy(combatants = updated)
    }

    fun triggerLocalPlateHeal(state: BattleArenaState): BattleArenaState {
        val updated = state.combatants.map { c ->
            if (c.isLocal && c.alive && c.plates > 0 && (c.shield < c.maxShield || c.hp < c.maxHp)) {
                val shieldBoost = if (c.operator == OperatorSpec.TETSU) 65f else 50f
                c.copy(
                    plates = c.plates - 1,
                    shield = min(c.maxShield, c.shield + shieldBoost),
                    hp = min(c.maxHp, c.hp + 15f)
                )
            } else c
        }
        return state.copy(combatants = updated)
    }

    fun triggerLocalDash(state: BattleArenaState): BattleArenaState {
        val updated = state.combatants.map { c ->
            if (c.isLocal && c.alive && state.elapsedMs >= c.dashCooldownUntilMs) {
                val cd = if (c.operator == OperatorSpec.RAIJIN) 2900L else 3400L
                c.copy(dashCooldownUntilMs = state.elapsedMs + cd)
            } else c
        }
        return state.copy(combatants = updated)
    }

    fun addTacticalPing(state: BattleArenaState, type: String, callsign: String): BattleArenaState {
        val local = state.localPlayer ?: return state
        val px = (local.x + cos(local.headingRad) * 180f).coerceIn(40f, WORLD_SIZE - 40f)
        val py = (local.y + sin(local.headingRad) * 180f).coerceIn(40f, WORLD_SIZE - 40f)
        val nextPings = (state.pings.filter { state.elapsedMs - it.createdMs < 8000L } +
            TacticalPingMarker(px, py, type, callsign, state.elapsedMs)).takeLast(6)
        return state.copy(pings = nextPings)
    }

    private fun spawnWeaponShots(
        shooter: ArenaCombatant,
        nowMs: Long,
        isAds: Boolean
    ): Pair<List<ArenaProjectile>, List<ArenaParticle>> {
        val projs = mutableListOf<ArenaProjectile>()
        val parts = mutableListOf<ArenaParticle>()
        val muzzleX = shooter.x + cos(shooter.headingRad) * 24f
        val muzzleY = shooter.y + sin(shooter.headingRad) * 24f
        val spreadScale = if (isAds) {
            if (shooter.operator == OperatorSpec.KAGEROU) 0.25f else 0.45f
        } else 1.0f

        repeat(shooter.weapon.pellets) {
            val spreadRad = Math.toRadians(((Random.nextFloat() - 0.5f) * 2f * shooter.weapon.spreadDeg * spreadScale).toDouble()).toFloat()
            val angle = shooter.headingRad + spreadRad
            projs += ArenaProjectile(
                id = nextId++,
                ownerId = shooter.id,
                x = muzzleX,
                y = muzzleY,
                prevX = muzzleX,
                prevY = muzzleY,
                vx = cos(angle) * shooter.weapon.projectileSpeed,
                vy = sin(angle) * shooter.weapon.projectileSpeed,
                damage = shooter.weapon.damage.toFloat(),
                remainingRange = shooter.weapon.rangeWorld,
                color = shooter.weapon.tracerColor
            )
        }

        repeat(4) {
            val a = shooter.headingRad + (Random.nextFloat() - 0.5f) * 0.9f
            parts += ArenaParticle(
                x = muzzleX,
                y = muzzleY,
                vx = cos(a) * 170f,
                vy = sin(a) * 170f,
                radius = 3.5f,
                color = AmberGold,
                life = 0.14f,
                maxLife = 0.14f
            )
        }
        return projs to parts
    }

    private fun applyDamage(target: ArenaCombatant, rawDamage: Float): ArenaCombatant {
        var shield = target.shield
        var hp = target.hp
        if (shield > 0f) {
            val absorbed = min(shield, rawDamage)
            shield -= absorbed
            val overflow = rawDamage - absorbed
            hp -= overflow
        } else {
            hp -= rawDamage
        }
        val alive = hp > 0f
        return target.copy(
            shield = max(0f, shield),
            hp = max(0f, hp),
            alive = alive
        )
    }

    private fun updateParticles(particles: List<ArenaParticle>, dt: Float): List<ArenaParticle> {
        return particles.mapNotNull { p ->
            val nl = p.life - dt
            if (nl <= 0f) null
            else p.copy(
                x = p.x + p.vx * dt,
                y = p.y + p.vy * dt,
                vx = p.vx * 0.92f,
                vy = p.vy * 0.92f,
                life = nl
            )
        }
    }

    private fun buildArenaArchitecture(): List<ArenaObstacle> = listOf(
        // Shibuya Core Plaza buildings
        ArenaObstacle(1020f, 1020f, 110f, 70f, 1.3f, ElectricCyan),
        ArenaObstacle(1270f, 1020f, 110f, 70f, 1.3f, ElectricCyan),
        ArenaObstacle(1020f, 1310f, 110f, 70f, 1.3f, CrimsonSignal),
        ArenaObstacle(1270f, 1310f, 110f, 70f, 1.3f, CrimsonSignal),
        // Reactor Docks
        ArenaObstacle(420f, 440f, 160f, 90f, 1.5f, AmberGold),
        ArenaObstacle(650f, 560f, 90f, 150f, 1.1f, AmberGold),
        ArenaObstacle(380f, 700f, 130f, 70f, 1.0f, ElectricCyan),
        // Skybridge Plaza
        ArenaObstacle(1680f, 420f, 180f, 80f, 1.4f, EpicViolet),
        ArenaObstacle(1840f, 620f, 90f, 160f, 1.2f, EpicViolet),
        ArenaObstacle(1520f, 660f, 120f, 70f, 1.0f, ElectricCyan),
        // Obsidian Shrine
        ArenaObstacle(440f, 1660f, 170f, 85f, 1.4f, CrimsonSignal),
        ArenaObstacle(690f, 1820f, 90f, 140f, 1.1f, CrimsonSignal),
        ArenaObstacle(360f, 1920f, 140f, 70f, 1.2f, AmberGold),
        // Maglev Yard
        ArenaObstacle(1660f, 1680f, 200f, 75f, 1.3f, SafeGreen),
        ArenaObstacle(1860f, 1880f, 150f, 80f, 1.2f, SafeGreen),
        ArenaObstacle(1560f, 1920f, 90f, 140f, 1.1f, ElectricCyan),
        // Mid-ring tactical cover walls
        ArenaObstacle(820f, 840f, 85f, 40f, 0.7f, ElectricCyan),
        ArenaObstacle(1500f, 840f, 85f, 40f, 0.7f, EpicViolet),
        ArenaObstacle(820f, 1520f, 85f, 40f, 0.7f, CrimsonSignal),
        ArenaObstacle(1500f, 1520f, 85f, 40f, 0.7f, SafeGreen)
    )

    private fun buildArenaLoot(obstacles: List<ArenaObstacle>): List<ArenaLoot> {
        val spots = listOf(
            Triple(1195f, 1195f, WeaponSpec.RAIJIN_RAIL),
            Triple(1195f, 940f, WeaponSpec.KURO_47),
            Triple(940f, 1195f, WeaponSpec.ONI_SHOTGUN),
            Triple(1450f, 1195f, WeaponSpec.SHINOBI_SMG),
            Triple(560f, 520f, WeaponSpec.KURO_47),
            Triple(1780f, 540f, WeaponSpec.RAIJIN_RAIL),
            Triple(560f, 1820f, WeaponSpec.ONI_SHOTGUN),
            Triple(1760f, 1800f, WeaponSpec.KURO_47),
            Triple(740f, 1190f, WeaponSpec.SHINOBI_SMG),
            Triple(1640f, 1190f, WeaponSpec.ONI_SHOTGUN)
        )
        val items = mutableListOf<ArenaLoot>()
        spots.forEachIndexed { idx, (x, y, weapon) ->
            val clear = findClearSpawn(x, y, obstacles)
            items += ArenaLoot(
                id = "loot_w_$idx",
                x = clear.first,
                y = clear.second,
                kind = LootKind.WEAPON,
                weapon = weapon,
                rarity = weapon.rarity
            )
        }
        val utilitySpots = listOf(
            1100f to 1180f,
            1300f to 1220f,
            510f to 650f,
            1720f to 680f,
            540f to 1760f,
            1700f to 1770f,
            960f to 960f,
            1420f to 1420f
        )
        utilitySpots.forEachIndexed { idx, (x, y) ->
            val clear = findClearSpawn(x, y, obstacles)
            val isArmor = idx % 2 == 0
            items += ArenaLoot(
                id = "loot_u_$idx",
                x = clear.first,
                y = clear.second,
                kind = if (isArmor) LootKind.ARMOR_PLATE else LootKind.MEDKIT,
                rarity = if (isArmor) WeaponRarity.RARE else WeaponRarity.EPIC
            )
        }
        return items
    }

    private fun findClearSpawn(x: Float, y: Float, obstacles: List<ArenaObstacle>): Pair<Float, Float> {
        var cx = x.coerceIn(70f, WORLD_SIZE - 70f)
        var cy = y.coerceIn(70f, WORLD_SIZE - 70f)
        repeat(8) {
            val hit = obstacles.firstOrNull { o ->
                cx in (o.x - 28f)..(o.x + o.w + 28f) && cy in (o.y - 28f)..(o.y + o.h + 28f)
            } ?: return cx to cy
            cx = (hit.x - 36f).coerceIn(70f, WORLD_SIZE - 70f)
            cy = (hit.y - 36f).coerceIn(70f, WORLD_SIZE - 70f)
        }
        return cx to cy
    }

    private fun moveWithCollisions(
        x: Float,
        y: Float,
        dx: Float,
        dy: Float,
        radius: Float,
        obstacles: List<ArenaObstacle>
    ): Pair<Float, Float> {
        var nx = (x + dx).coerceIn(radius + 20f, WORLD_SIZE - radius - 20f)
        var ny = y
        for (o in obstacles) {
            if (nx + radius > o.x && nx - radius < o.x + o.w && ny + radius > o.y && ny - radius < o.y + o.h) {
                nx = x
                break
            }
        }
        ny = (y + dy).coerceIn(radius + 20f, WORLD_SIZE - radius - 20f)
        for (o in obstacles) {
            if (nx + radius > o.x && nx - radius < o.x + o.w && ny + radius > o.y && ny - radius < o.y + o.h) {
                ny = y
                break
            }
        }
        return nx to ny
    }

    private fun pointHitsObstacle(x: Float, y: Float, obstacles: List<ArenaObstacle>): Boolean {
        return obstacles.any { o -> x in o.x..(o.x + o.w) && y in o.y..(o.y + o.h) }
    }

    private fun hasLineOfSight(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        obstacles: List<ArenaObstacle>
    ): Boolean {
        val steps = 8
        for (s in 1 until steps) {
            val t = s / steps.toFloat()
            val px = x1 + (x2 - x1) * t
            val py = y1 + (y2 - y1) * t
            if (pointHitsObstacle(px, py, obstacles)) return false
        }
        return true
    }

    private fun normalizeAngle(angle: Float): Float {
        var a = angle
        while (a > PI) a -= (2f * PI).toFloat()
        while (a < -PI) a += (2f * PI).toFloat()
        return a
    }

    private fun lerpAngle(from: Float, to: Float, fraction: Float): Float {
        val diff = normalizeAngle(to - from)
        return from + diff * fraction
    }
}
