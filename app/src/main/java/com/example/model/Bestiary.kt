package com.example.model

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Drop table entry for an enemy type in the Bestiary.
 */
data class BestiaryDropEntry(
    val itemType: LootType,
    val displayName: String,
    val dropRatePercent: Int,
    val description: String
)

/**
 * Representative baseline statistics for a bestiary enemy entry.
 */
data class BestiaryStats(
    val baseHp: Int,
    val baseShield: Int,
    val attack: Int,
    val defense: Int,
    val ap: Int,
    val expValue: Int,
    val creditValue: Int
)

/**
 * AI profile detailing decision-making logic and stance switching triggers.
 */
data class EnemyAiProfile(
    val defaultStance: EnemyStance = EnemyStance.TACTICAL,
    val stanceStrategy: String,
    val aggressiveCondition: String,
    val defensiveCondition: String
)

/**
 * Detailed Bestiary entry representing an enemy type encountered in the Cyber Dungeon.
 */
data class BestiaryEntry(
    val id: String,
    val name: String,
    val archetype: EnemyArchetype,
    val category: String,
    val description: String,
    val threatLevel: String,
    val weakness: String,
    val stats: BestiaryStats,
    val dropTable: List<BestiaryDropEntry>,
    val aiProfile: EnemyAiProfile = EnemyAiProfile(
        defaultStance = EnemyStance.TACTICAL,
        stanceStrategy = "Standard tactical decision matrix based on proximity and threat level.",
        aggressiveCondition = "Player HP < 50% or Player Shield depleted",
        defensiveCondition = "Self HP < 30% or Player HP > 75%"
    ),
    val isDiscovered: Boolean = false,
    val encounterCount: Int = 0,
    val defeatCount: Int = 0,
    val firstEncounteredFloor: Int? = null
)

/**
 * State wrapper for the player's current bestiary progress.
 */
data class BestiaryState(
    val entries: Map<String, BestiaryEntry> = emptyMap()
) {
    val totalDiscoveredCount: Int get() = entries.values.count { it.isDiscovered }
    val totalTypesCount: Int get() = entries.size
    val discoveryPercentage: Float
        get() = if (entries.isEmpty()) 0f else (totalDiscoveredCount.toFloat() / totalTypesCount.toFloat()) * 100f
}

/**
 * Bestiary repository & manager object that tracks discovered enemy types,
 * stats, and drop tables as the player encounters and defeats hostiles in combat.
 */
object BestiaryManager {

    private val defaultCatalog: Map<String, BestiaryEntry> = mapOf(
        "SECOPS_ENFORCER" to BestiaryEntry(
            id = "SECOPS_ENFORCER",
            name = "SecOps Enforcer",
            archetype = EnemyArchetype.MELEE,
            category = "Corporate Security",
            description = "Heavy armored cybernetic grunt equipped with high-impact shock batons. Protects corporate perimeter zones with brutal melee strikes.",
            threatLevel = "Medium",
            weakness = "Acid / Poison Surfaces",
            stats = BestiaryStats(
                baseHp = 40,
                baseShield = 18,
                attack = 10,
                defense = 4,
                ap = 6,
                expValue = 32,
                creditValue = 45
            ),
            dropTable = listOf(
                BestiaryDropEntry(LootType.CREDITS, "Cyber Credits", 65, "Standard corporate payroll chips"),
                BestiaryDropEntry(LootType.SHIELD_CELL, "Shield Cell", 35, "Recharges 30 Shield units"),
                BestiaryDropEntry(LootType.MEDKIT, "Nanite Medkit", 20, "Restores 40 HP units")
            ),
            aiProfile = EnemyAiProfile(
                defaultStance = EnemyStance.TACTICAL,
                stanceStrategy = "Closes distance aggressively when target is vulnerable; braces with shock baton when under heavy fire.",
                aggressiveCondition = "Player HP < 50% or Player Shield = 0",
                defensiveCondition = "Enforcer HP < 30% or Player HP > 80%"
            )
        ),
        "CYBER_SNIPER" to BestiaryEntry(
            id = "CYBER_SNIPER",
            name = "Cyber Sniper Unit",
            archetype = EnemyArchetype.RANGED,
            category = "Covert Recon",
            description = "Long-range precision assassin equipped with optical targeting and high-frequency laser rifles. Relies on distance to eliminate targets.",
            threatLevel = "High",
            weakness = "Close-Quarters Melee",
            stats = BestiaryStats(
                baseHp = 30,
                baseShield = 15,
                attack = 14,
                defense = 2,
                ap = 6,
                expValue = 38,
                creditValue = 55
            ),
            dropTable = listOf(
                BestiaryDropEntry(LootType.WEAPON_MOD, "Weapon Mod Chip", 45, "Boosts weapon attack by +15%"),
                BestiaryDropEntry(LootType.CREDITS, "Crypto Credits", 60, "Encrypted data wallet"),
                BestiaryDropEntry(LootType.KEYCARD, "Security Keycard", 25, "Unlocks encrypted blast doors")
            ),
            aiProfile = EnemyAiProfile(
                defaultStance = EnemyStance.TACTICAL,
                stanceStrategy = "Maintains maximum line-of-sight range. Shifts to SURGE stance to execute wounded players with high-energy beam shots.",
                aggressiveCondition = "Player HP < 40%",
                defensiveCondition = "Enemy in Melee Range or Shield < 25%"
            )
        ),
        "THERMAL_PYRO" to BestiaryEntry(
            id = "THERMAL_PYRO",
            name = "Thermal Pyromancer",
            archetype = EnemyArchetype.PYRO,
            category = "Heavy Assault",
            description = "Pyrotechnic specialist armed with high-temperature plasma throwers. Ignites grid tiles into infernos to trap intruders.",
            threatLevel = "High",
            weakness = "Water / Electrified Water",
            stats = BestiaryStats(
                baseHp = 45,
                baseShield = 25,
                attack = 12,
                defense = 5,
                ap = 6,
                expValue = 45,
                creditValue = 65
            ),
            dropTable = listOf(
                BestiaryDropEntry(LootType.SHIELD_CELL, "Shield Battery", 50, "Restores full shield capacity"),
                BestiaryDropEntry(LootType.WEAPON_MOD, "Thermal Mod Core", 35, "Plasma weapon amplification"),
                BestiaryDropEntry(LootType.CREDITS, "Credits", 70, "Bounty reward chips")
            ),
            aiProfile = EnemyAiProfile(
                defaultStance = EnemyStance.AGGRESSIVE,
                stanceStrategy = "Launches devastating Fireballs when player HP drops. Uses nanite shield battery when personal shields collapse.",
                aggressiveCondition = "Player HP < 60%",
                defensiveCondition = "Thermal Pyromancer HP < 25%"
            )
        ),
        "ACID_SCRAPPER" to BestiaryEntry(
            id = "ACID_SCRAPPER",
            name = "Acid Scrapper Guard",
            archetype = EnemyArchetype.TOXIC,
            category = "Hazard Control",
            description = "Mutated slum scavenger wielding bio-hazardous acid sprayers. Leaves toxic chemical pools across the combat floor.",
            threatLevel = "Medium",
            weakness = "Fire / Plasma Detonation",
            stats = BestiaryStats(
                baseHp = 35,
                baseShield = 12,
                attack = 11,
                defense = 3,
                ap = 6,
                expValue = 30,
                creditValue = 40
            ),
            dropTable = listOf(
                BestiaryDropEntry(LootType.MEDKIT, "Bio-Repair Serum", 55, "Restores 50 HP"),
                BestiaryDropEntry(LootType.TERMINAL, "Hack Data", 30, "Increases Cyber-Hacking skill"),
                BestiaryDropEntry(LootType.CREDITS, "Scrap Credits", 75, "Recovered junk currency")
            ),
            aiProfile = EnemyAiProfile(
                defaultStance = EnemyStance.TACTICAL,
                stanceStrategy = "Spam toxic poison darts to induce lingering damage, then shifts DEFENSIVE to let bio-acid deplete player health.",
                aggressiveCondition = "Player is POISONED & HP < 50%",
                defensiveCondition = "Player HP > 70% or Scrapper Shield = 0"
            )
        ),
        "ROGUE_MAINFRAME" to BestiaryEntry(
            id = "ROGUE_MAINFRAME",
            name = "Rogue AI Mainframe",
            archetype = EnemyArchetype.RANGED,
            category = "AI Construct",
            description = "Corrupted artificial intelligence defense core node. Fires deadly neural voltage surges at any non-registered biological entity.",
            threatLevel = "Extreme",
            weakness = "Shock Pulse Disruption",
            stats = BestiaryStats(
                baseHp = 70,
                baseShield = 40,
                attack = 18,
                defense = 8,
                ap = 6,
                expValue = 80,
                creditValue = 120
            ),
            dropTable = listOf(
                BestiaryDropEntry(LootType.DATA_STORE, "Classified Data Core", 80, "High-value vault intel"),
                BestiaryDropEntry(LootType.WEAPON_MOD, "Neural Optimizer", 60, "Drastically increases combat damage"),
                BestiaryDropEntry(LootType.CREDITS, "Mainframe Bounty", 100, "Corporate destruction reward")
            ),
            aiProfile = EnemyAiProfile(
                defaultStance = EnemyStance.SURGE,
                stanceStrategy = "Calculates lethality vectors continuously. Switches to OVERCHARGE when player HP < 30% for catastrophic electric strikes.",
                aggressiveCondition = "Player HP < 50%",
                defensiveCondition = "Mainframe Shield < 20%"
            )
        ),
        "NETRUNNER_OPERATIVE" to BestiaryEntry(
            id = "NETRUNNER_OPERATIVE",
            name = "Netrunner Operative",
            archetype = EnemyArchetype.RANGED,
            category = "Covert Ops",
            description = "Hostile cyberdeck hacker capable of remote system overloads, shield drain, and environmental hacking.",
            threatLevel = "High",
            weakness = "Physical Strike",
            stats = BestiaryStats(
                baseHp = 35,
                baseShield = 30,
                attack = 15,
                defense = 3,
                ap = 6,
                expValue = 50,
                creditValue = 85
            ),
            dropTable = listOf(
                BestiaryDropEntry(LootType.COMPUTER, "Encryption Drive", 70, "Boosts Hacking skill by +3"),
                BestiaryDropEntry(LootType.KEYCARD, "Master Passcard", 40, "Bypasses high-security gates"),
                BestiaryDropEntry(LootType.CREDITS, "Crypto Tokens", 85, "Decrypted currency")
            ),
            aiProfile = EnemyAiProfile(
                defaultStance = EnemyStance.TACTICAL,
                stanceStrategy = "Drains player shields with EMP pulses; transitions to AGGRESSIVE stance when target shield collapses.",
                aggressiveCondition = "Player Shield = 0",
                defensiveCondition = "Netrunner HP < 40%"
            )
        ),
        "HEAVY_MECH" to BestiaryEntry(
            id = "HEAVY_MECH",
            name = "Heavy Mech Unit",
            archetype = EnemyArchetype.MELEE,
            category = "Armored Vehicle",
            description = "Massive titanium walker unit designed for heavy industrial suppression. Absorbs immense physical punishment.",
            threatLevel = "Extreme",
            weakness = "Corrosive Acid",
            stats = BestiaryStats(
                baseHp = 90,
                baseShield = 50,
                attack = 20,
                defense = 10,
                ap = 6,
                expValue = 100,
                creditValue = 150
            ),
            dropTable = listOf(
                BestiaryDropEntry(LootType.SHIELD_CELL, "Heavy Battery Core", 85, "Maxes out shield reserves"),
                BestiaryDropEntry(LootType.WEAPON_MOD, "Titanium Alloy Barrel", 70, "Major damage upgrade"),
                BestiaryDropEntry(LootType.CREDITS, "Mech Salvage Fund", 100, "High credit bounty")
            ),
            aiProfile = EnemyAiProfile(
                defaultStance = EnemyStance.DEFENSIVE,
                stanceStrategy = "Frontline juggernaut. Maintains high defense until player HP drops below threshold, then triggers AGGRESSIVE crushing strikes.",
                aggressiveCondition = "Player HP < 45%",
                defensiveCondition = "Player HP > 60%"
            )
        ),
        "CYBER_HOUND" to BestiaryEntry(
            id = "CYBER_HOUND",
            name = "Cyber Hound Patrol",
            archetype = EnemyArchetype.MELEE,
            category = "Biomechanical Unit",
            description = "Quadruped robotic scout beast. Uses high movement speed to flank intruders and assault weak points.",
            threatLevel = "Low",
            weakness = "Ranged Laser Shot",
            stats = BestiaryStats(
                baseHp = 25,
                baseShield = 8,
                attack = 8,
                defense = 2,
                ap = 6,
                expValue = 22,
                creditValue = 30
            ),
            dropTable = listOf(
                BestiaryDropEntry(LootType.MEDKIT, "Nanite Serum", 40, "Emergency medical patch"),
                BestiaryDropEntry(LootType.CREDITS, "Patrol Bounty", 50, "Bounty reward")
            ),
            aiProfile = EnemyAiProfile(
                defaultStance = EnemyStance.AGGRESSIVE,
                stanceStrategy = "Relentless pack hunter. Continuously presses melee attacks and executes low health targets.",
                aggressiveCondition = "Always active unless critically damaged",
                defensiveCondition = "Cyber Hound HP < 15%"
            )
        )
    )

    private val _bestiaryState = MutableStateFlow(BestiaryState(entries = defaultCatalog))
    val bestiaryState: StateFlow<BestiaryState> = _bestiaryState.asStateFlow()

    /**
     * Finds the catalog entry key for a given enemy object.
     */
    private fun findCatalogKey(enemy: Enemy): String {
        val nameUpper = enemy.name.uppercase()
        return when {
            nameUpper.contains("ENFORCER") -> "SECOPS_ENFORCER"
            nameUpper.contains("SNIPER") -> "CYBER_SNIPER"
            nameUpper.contains("PYRO") || nameUpper.contains("THERMAL") -> "THERMAL_PYRO"
            nameUpper.contains("SCRAPPER") || nameUpper.contains("ACID") -> "ACID_SCRAPPER"
            nameUpper.contains("MAINFRAME") || nameUpper.contains("AI") -> "ROGUE_MAINFRAME"
            nameUpper.contains("NETRUNNER") -> "NETRUNNER_OPERATIVE"
            nameUpper.contains("MECH") -> "HEAVY_MECH"
            nameUpper.contains("HOUND") -> "CYBER_HOUND"
            else -> when (enemy.archetype) {
                EnemyArchetype.MELEE -> "SECOPS_ENFORCER"
                EnemyArchetype.RANGED -> "CYBER_SNIPER"
                EnemyArchetype.PYRO -> "THERMAL_PYRO"
                EnemyArchetype.TOXIC -> "ACID_SCRAPPER"
            }
        }
    }

    /**
     * Records an enemy encounter in combat or on the tactical map.
     * Updates discovery status, encounter counter, baseline stats, and floor number.
     */
    fun recordEncounter(enemy: Enemy, floorNumber: Int) {
        val key = findCatalogKey(enemy)
        _bestiaryState.update { state ->
            val currentMap = state.entries.toMutableMap()
            val existing = currentMap[key] ?: return@update state

            val updatedStats = BestiaryStats(
                baseHp = enemy.maxHp,
                baseShield = enemy.maxShield,
                attack = enemy.attack,
                defense = enemy.defense,
                ap = enemy.maxAp,
                expValue = enemy.expValue,
                creditValue = enemy.creditValue
            )

            val updated = existing.copy(
                isDiscovered = true,
                encounterCount = existing.encounterCount + 1,
                firstEncounteredFloor = existing.firstEncounteredFloor ?: floorNumber,
                stats = updatedStats
            )

            currentMap[key] = updated
            BestiaryState(entries = currentMap)
        }
    }

    /**
     * Records the defeat of a hostile in combat.
     * Increments the defeat counter for the corresponding bestiary entry.
     */
    fun recordDefeat(enemy: Enemy) {
        val key = findCatalogKey(enemy)
        _bestiaryState.update { state ->
            val currentMap = state.entries.toMutableMap()
            val existing = currentMap[key] ?: return@update state

            val updated = existing.copy(
                isDiscovered = true,
                defeatCount = existing.defeatCount + 1
            )

            currentMap[key] = updated
            BestiaryState(entries = currentMap)
        }
    }

    /**
     * Gets all discovered bestiary entries.
     */
    fun getDiscoveredEntries(): List<BestiaryEntry> {
        return _bestiaryState.value.entries.values.filter { it.isDiscovered }
    }

    /**
     * Gets all entries in the bestiary (both discovered and undiscovered).
     */
    fun getAllEntries(): List<BestiaryEntry> {
        return _bestiaryState.value.entries.values.toList()
    }

    /**
     * Returns a specific Bestiary entry by ID or null if not found.
     */
    fun getEntry(id: String): BestiaryEntry? {
        return _bestiaryState.value.entries[id]
    }

    /**
     * Returns a Bestiary entry for a specific enemy instance.
     */
    fun getEntryForEnemy(enemy: Enemy): BestiaryEntry? {
        val key = findCatalogKey(enemy)
        return _bestiaryState.value.entries[key]
    }

    /**
     * Calculates current discovery completion percentage (0.0 to 100.0).
     */
    fun getDiscoveryPercentage(): Float {
        return _bestiaryState.value.discoveryPercentage
    }

    /**
     * Resets the bestiary state back to undiscovered default catalog.
     */
    fun reset() {
        _bestiaryState.value = BestiaryState(entries = defaultCatalog)
    }
}
