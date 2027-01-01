package com.example.game

import com.example.model.*
import kotlin.math.abs

class PuzzleManager {
    val switches = mutableListOf<SwitchState>()
    val doors = mutableListOf<DoorState>()
    val crates = mutableListOf<CrateState>()
    val checkpoints = mutableListOf<CheckpointState>()

    fun load(
        switchDefs: List<SwitchDef>,
        doorDefs: List<DoorDef>,
        crateDefs: List<CrateDef>,
        checkpointDefs: List<CheckpointDef>
    ) {
        switches.clear()
        doors.clear()
        crates.clear()
        checkpoints.clear()
        switchDefs.forEach { switches.add(SwitchState(it)) }
        doorDefs.forEach { doors.add(DoorState(it)) }
        crateDefs.forEach { crates.add(CrateState(it)) }
        checkpointDefs.forEach { checkpoints.add(CheckpointState(it)) }
    }

    fun update(
        dt: Float,
        platforms: List<MovingPlatformState>,
        onSwitchActivated: (SwitchState) -> Unit
    ) {
        // Update switches (weighted by crates or timed)
        for (sw in switches) {
            if (sw.activated && sw.def.isTimed) {
                sw.timer -= dt
                if (sw.timer <= 0f) {
                    sw.activated = false
                    sw.timer = 0f
                }
            }
            // Pressure switch triggered by crate sitting on top
            if (!sw.def.isCrystalSwitch && !sw.activated) {
                val heldByCrate = crates.any { cr ->
                    val cx = cr.x + cr.def.size * 0.5f
                    val cb = cr.y + cr.def.size
                    abs(cx - sw.def.x) < 38f && abs(cb - sw.def.y) < 18f
                }
                if (heldByCrate) {
                    sw.activated = true
                    sw.timer = sw.def.duration
                    onSwitchActivated(sw)
                }
            }
        }

        // Smooth door opening animation
        for (door in doors) {
            if (!door.isOpen && door.def.linkedSwitchId != null) {
                if (switches.any { it.def.id == door.def.linkedSwitchId && it.activated }) {
                    door.isOpen = true
                }
            }
            val target = if (door.isOpen) 1f else 0f
            door.openProgress += (target - door.openProgress) * (dt * 6f).coerceIn(0f, 1f)
        }

        // Crate gravity & solid platform rest
        for (cr in crates) {
            cr.vy += 1500f * dt
            cr.vx *= 0.85f
            cr.x += cr.vx * dt
            cr.y += cr.vy * dt
            for (p in platforms) {
                if (!p.isSolidNow) continue
                if (cr.x + cr.def.size > p.x && cr.x < p.x + p.def.width) {
                    if (cr.vy >= 0f && cr.y + cr.def.size >= p.y && cr.y + cr.def.size - cr.vy * dt <= p.y + 18f) {
                        cr.y = p.y - cr.def.size
                        cr.vy = 0f
                    }
                }
            }
        }

        // Checkpoint pulse animation
        for (cp in checkpoints) {
            if (cp.activated) {
                cp.pulseTimer += dt
            }
        }
    }

    fun tryInteractPrompt(player: Player): String? {
        for (sw in switches) {
            if (!sw.activated && abs(player.centerX - sw.def.x) < 58f && abs(player.bottom - sw.def.y) < 62f) {
                return "ACTIVATE"
            }
        }
        for (door in doors) {
            if (!door.isOpen && door.def.requiresKey && abs(player.centerX - (door.def.x + door.def.width * 0.5f)) < 72f &&
                abs(player.centerY - (door.def.y + door.def.height * 0.5f)) < 90f
            ) {
                return if (player.keysHeld > 0) "UNLOCK" else "NEED KEY"
            }
        }
        return null
    }

    fun triggerNearbyInteraction(
        player: Player,
        onSwitch: (SwitchState) -> Unit,
        onDoorOpen: (DoorState) -> Unit
    ): Boolean {
        for (sw in switches) {
            if (!sw.activated && abs(player.centerX - sw.def.x) < 68f && abs(player.bottom - sw.def.y) < 72f) {
                sw.activated = true
                sw.timer = sw.def.duration
                player.interactAnimTimer = 0.28f
                onSwitch(sw)
                return true
            }
        }
        for (door in doors) {
            if (!door.isOpen && door.def.requiresKey && player.keysHeld > 0 &&
                abs(player.centerX - (door.def.x + door.def.width * 0.5f)) < 82f &&
                abs(player.centerY - (door.def.y + door.def.height * 0.5f)) < 98f
            ) {
                player.keysHeld--
                door.isOpen = true
                player.interactAnimTimer = 0.30f
                onDoorOpen(door)
                return true
            }
        }
        return false
    }
}
