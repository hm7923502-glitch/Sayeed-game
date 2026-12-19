package com.example.model

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CrimsonSignal
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EpicViolet
import com.example.ui.theme.SafeGreen
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val callsign: String = "ROOKIE-01",
    val operatorId: String = "raijin",
    val preferredLanguage: String = "en",
    val preferredRegion: String = "JP-TYO",
    val crossServerEnabled: Boolean = true,
    val wins: Long = 0L,
    val eliminations: Long = 0L,
    val matchesPlayed: Long = 0L,
    val rankPoints: Long = 1000L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchRoom(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val roomCode: String = "",
    val primaryRegion: String = "JP-TYO",
    val crossServerBridge: Boolean = true,
    val status: String = "waiting",
    val playerUids: List<String> = emptyList(),
    val maxPlayers: Long = 12L,
    val zoneRadius: Double = 0.95,
    val zoneCenterX: Double = 0.5,
    val zoneCenterY: Double = 0.5,
    val winnerUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchPlayer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val roomId: String = "",
    val memberUids: List<String> = emptyList(),
    val callsign: String = "",
    val operatorId: String = "raijin",
    val originRegion: String = "JP-TYO",
    val latencyMs: Long = 18L,
    val posX: Double = 0.5,
    val posY: Double = 0.5,
    val headingDeg: Double = 0.0,
    val hp: Long = 100L,
    val shield: Long = 50L,
    val kills: Long = 0L,
    val weaponId: String = "kuro_47",
    val alive: Boolean = true,
    val micActive: Boolean = false,
    val speakingLevel: Double = 0.0,
    val voiceChannel: String = "squad",
    val pingX: Double = 0.5,
    val pingY: Double = 0.5,
    val pingType: String = "none",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VoiceSignal(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderCallsign: String = "",
    val originRegion: String = "JP-TYO",
    val roomId: String = "",
    val memberUids: List<String> = emptyList(),
    val channel: String = "squad",
    val calloutKey: String = "voice_burst",
    val audioBase64: String = "",
    val durationMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class AppLanguage(val code: String) {
    EN("en"),
    JA("ja");

    companion object {
        fun fromCode(raw: String): AppLanguage =
            entries.firstOrNull { it.code == raw } ?: EN
    }
}

enum class ServerRegion(
    val code: String,
    val enName: String,
    val jaName: String,
    val basePingMs: Int,
    val flagLabel: String
) {
    JP_TYO("JP-TYO", "Tokyo Core", "東京コア", 14, "JP"),
    SG_SIN("SG-SIN", "Singapore Relay", "シンガポール", 46, "SG"),
    US_PDX("US-PDX", "NA West Bridge", "北米西部", 94, "US"),
    EU_FRA("EU-FRA", "Frankfurt Node", "フランクフルト", 138, "EU"),
    CROSS_GLOBAL("CROSS-GLOBAL", "Global Mesh", "グローバル連携", 32, "MESH");

    companion object {
        fun fromCode(raw: String): ServerRegion =
            entries.firstOrNull { it.code == raw } ?: JP_TYO
    }
}

enum class GraphicsPreset(val id: String) {
    ULTRA("ultra"),
    HIGH("high"),
    PERFORMANCE("performance");

    companion object {
        fun fromId(raw: String): GraphicsPreset =
            entries.firstOrNull { it.id == raw } ?: ULTRA
    }
}

enum class GameAspectMode(
    val id: String,
    val badgeLabel: String,
    val ratio: Float?
) {
    RATIO_16_19("16_19", "16:19", 16f / 19f),
    RATIO_16_9("16_9", "16:9", 16f / 9f),
    FULL("full", "FULL", null);

    companion object {
        fun fromId(raw: String): GameAspectMode =
            entries.firstOrNull { it.id == raw } ?: RATIO_16_19
    }
}

enum class OperatorSpec(
    val id: String,
    val enName: String,
    val jaName: String,
    val enRole: String,
    val jaRole: String,
    val enPerk: String,
    val jaPerk: String,
    val accentColor: Color,
    @DrawableRes val portraitRes: Int
) {
    RAIJIN(
        id = "raijin",
        enName = "RAIJIN",
        jaName = "雷神 (RAIJIN)",
        enRole = "Assault Vanguard",
        jaRole = "強襲ヴァンガード",
        enPerk = "+15% Dash Impulse & Shield Regen",
        jaPerk = "ダッシュ加速 +15% & シールド急速回復",
        accentColor = ElectricCyan,
        portraitRes = R.drawable.img_operator_raijin_1797562488328
    ),
    KAGEROU(
        id = "kagerou",
        enName = "KAGEROU",
        jaName = "陽炎 (KAGEROU)",
        enRole = "Stealth Recon",
        jaRole = "隠密リコン",
        enPerk = "Extended Radar Pulse & Tight ADS",
        jaPerk = "広域レーダー探知 & ADS精密照準",
        accentColor = CrimsonSignal,
        portraitRes = R.drawable.img_operator_kagerou_1797562487094
    ),
    TETSU(
        id = "tetsu",
        enName = "TETSU",
        jaName = "鉄 (TETSU)",
        enRole = "Heavy Breacher",
        jaRole = "重装ブリーチャー",
        enPerk = "+25 Max Armor & Rapid Plate Swap",
        jaPerk = "最大アーマー +25 & プレート高速装着",
        accentColor = AmberGold,
        portraitRes = R.drawable.img_operator_tetsu_1797562488742
    );

    companion object {
        fun fromId(raw: String): OperatorSpec =
            entries.firstOrNull { it.id == raw } ?: RAIJIN
    }
}

enum class WeaponRarity(val color: Color, val enLabel: String, val jaLabel: String) {
    COMMON(Color(0xFF8C9BB5), "COMMON", "一般"),
    RARE(ElectricCyan, "RARE", "レア"),
    EPIC(EpicViolet, "EPIC", "エピック"),
    LEGENDARY(AmberGold, "LEGENDARY", "レジェンダリー")
}

enum class WeaponSpec(
    val id: String,
    val enName: String,
    val jaName: String,
    val damage: Int,
    val fireRateMs: Long,
    val rangeWorld: Float,
    val spreadDeg: Float,
    val pellets: Int,
    val magSize: Int,
    val projectileSpeed: Float,
    val rarity: WeaponRarity,
    val tracerColor: Color
) {
    KURO_47(
        id = "kuro_47",
        enName = "KURO-47 AR",
        jaName = "黒鉄47 アサルト",
        damage = 19,
        fireRateMs = 125L,
        rangeWorld = 640f,
        spreadDeg = 3.2f,
        pellets = 1,
        magSize = 30,
        projectileSpeed = 1480f,
        rarity = WeaponRarity.RARE,
        tracerColor = ElectricCyan
    ),
    SHINOBI_SMG(
        id = "shinobi_smg",
        enName = "SHINOBI-9 SMG",
        jaName = "忍-9 サブマシンガン",
        damage = 13,
        fireRateMs = 72L,
        rangeWorld = 420f,
        spreadDeg = 5.5f,
        pellets = 1,
        magSize = 38,
        projectileSpeed = 1320f,
        rarity = WeaponRarity.COMMON,
        tracerColor = SafeGreen
    ),
    RAIJIN_RAIL(
        id = "raijin_rail",
        enName = "RAIJIN RAILGUN",
        jaName = "雷神レールスナイパー",
        damage = 58,
        fireRateMs = 680L,
        rangeWorld = 960f,
        spreadDeg = 0.6f,
        pellets = 1,
        magSize = 6,
        projectileSpeed = 2400f,
        rarity = WeaponRarity.LEGENDARY,
        tracerColor = AmberGold
    ),
    ONI_SHOTGUN(
        id = "oni_shotgun",
        enName = "ONI BREACHER",
        jaName = "鬼ブリーチャーSG",
        damage = 14,
        fireRateMs = 520L,
        rangeWorld = 300f,
        spreadDeg = 16.0f,
        pellets = 6,
        magSize = 8,
        projectileSpeed = 1200f,
        rarity = WeaponRarity.EPIC,
        tracerColor = CrimsonSignal
    );

    companion object {
        fun fromId(raw: String): WeaponSpec =
            entries.firstOrNull { it.id == raw } ?: KURO_47
    }
}

enum class ControlElementId {
    MOVE_STICK,
    FIRE_STICK,
    ADS_BUTTON,
    RELOAD_BUTTON,
    HEAL_BUTTON,
    DASH_BUTTON,
    VOICE_PTT_BUTTON,
    PING_BUTTON
}

enum class ControlPreset(val id: String) {
    TWO_THUMB("two_thumb"),
    THREE_FINGER_CLAW("three_claw"),
    FOUR_FINGER_PRO("four_pro")
}

data class HudControlTransform(
    val xFraction: Float,
    val yFraction: Float,
    val scale: Float = 1f,
    val alpha: Float = 0.88f
)

data class CustomControlsConfig(
    val preset: ControlPreset = ControlPreset.TWO_THUMB,
    val aimSensitivity: Float = 1.0f,
    val autoFire: Boolean = false,
    val aimAssist: Boolean = true,
    val elements: Map<ControlElementId, HudControlTransform> = defaultControlMap(ControlPreset.TWO_THUMB)
) {
    companion object {
        fun defaultControlMap(preset: ControlPreset): Map<ControlElementId, HudControlTransform> = when (preset) {
            ControlPreset.TWO_THUMB -> mapOf(
                ControlElementId.MOVE_STICK to HudControlTransform(0.16f, 0.74f, 1.0f, 0.85f),
                ControlElementId.FIRE_STICK to HudControlTransform(0.84f, 0.72f, 1.05f, 0.90f),
                ControlElementId.ADS_BUTTON to HudControlTransform(0.73f, 0.62f, 0.95f, 0.85f),
                ControlElementId.RELOAD_BUTTON to HudControlTransform(0.90f, 0.50f, 0.90f, 0.85f),
                ControlElementId.HEAL_BUTTON to HudControlTransform(0.12f, 0.48f, 0.90f, 0.85f),
                ControlElementId.DASH_BUTTON to HudControlTransform(0.76f, 0.84f, 0.95f, 0.88f),
                ControlElementId.VOICE_PTT_BUTTON to HudControlTransform(0.24f, 0.48f, 0.88f, 0.85f),
                ControlElementId.PING_BUTTON to HudControlTransform(0.88f, 0.34f, 0.85f, 0.82f)
            )
            ControlPreset.THREE_FINGER_CLAW -> mapOf(
                ControlElementId.MOVE_STICK to HudControlTransform(0.16f, 0.75f, 1.0f, 0.85f),
                ControlElementId.FIRE_STICK to HudControlTransform(0.17f, 0.25f, 1.10f, 0.90f),
                ControlElementId.ADS_BUTTON to HudControlTransform(0.85f, 0.64f, 1.0f, 0.88f),
                ControlElementId.RELOAD_BUTTON to HudControlTransform(0.90f, 0.48f, 0.92f, 0.85f),
                ControlElementId.HEAL_BUTTON to HudControlTransform(0.12f, 0.48f, 0.90f, 0.85f),
                ControlElementId.DASH_BUTTON to HudControlTransform(0.80f, 0.82f, 1.0f, 0.90f),
                ControlElementId.VOICE_PTT_BUTTON to HudControlTransform(0.32f, 0.25f, 0.88f, 0.85f),
                ControlElementId.PING_BUTTON to HudControlTransform(0.88f, 0.32f, 0.85f, 0.82f)
            )
            ControlPreset.FOUR_FINGER_PRO -> mapOf(
                ControlElementId.MOVE_STICK to HudControlTransform(0.16f, 0.76f, 0.98f, 0.82f),
                ControlElementId.FIRE_STICK to HudControlTransform(0.15f, 0.24f, 1.12f, 0.88f),
                ControlElementId.ADS_BUTTON to HudControlTransform(0.85f, 0.25f, 1.05f, 0.88f),
                ControlElementId.RELOAD_BUTTON to HudControlTransform(0.89f, 0.56f, 0.92f, 0.85f),
                ControlElementId.HEAL_BUTTON to HudControlTransform(0.28f, 0.84f, 0.90f, 0.85f),
                ControlElementId.DASH_BUTTON to HudControlTransform(0.80f, 0.78f, 1.02f, 0.90f),
                ControlElementId.VOICE_PTT_BUTTON to HudControlTransform(0.30f, 0.24f, 0.85f, 0.82f),
                ControlElementId.PING_BUTTON to HudControlTransform(0.73f, 0.56f, 0.88f, 0.82f)
            )
        }
    }
}
