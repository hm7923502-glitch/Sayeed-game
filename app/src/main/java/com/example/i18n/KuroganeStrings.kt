package com.example.i18n

import androidx.compose.runtime.compositionLocalOf
import com.example.model.AppLanguage
import com.example.model.ControlElementId
import com.example.model.ControlPreset
import com.example.model.GameAspectMode
import com.example.model.GraphicsPreset
import com.example.model.OperatorSpec
import com.example.model.ServerRegion
import com.example.model.WeaponRarity
import com.example.model.WeaponSpec

data class KuroganeStrings(
    val language: AppLanguage,
    val appTitle: String,
    val appTagline: String,
    val signInWithGoogle: String,
    val signInWithFacebook: String,
    val signInWithPhone: String,
    val phoneNumberLabel: String,
    val phoneNumberHint: String,
    val sendOtpAction: String,
    val otpCodeLabel: String,
    val verifyOtpAction: String,
    val cancelAction: String,
    val signInHeadline: String,
    val signInSubtitle: String,
    val signOut: String,
    val tabDeploy: String,
    val tabServers: String,
    val tabControls: String,
    val tabCommsGraphics: String,
    val quickDeploy: String,
    val lobbyStartButton: String,
    val lobbyModeTitle: String,
    val lobbyModeSubtitle: String,
    val lobbySquadTitle: String,
    val lobbyEmptySlot: String,
    val lobbyTierAce: String,
    val lobbyLoadoutWeapon: String,
    val matchmakingSearching: String,
    val createRoom: String,
    val joinRoomCode: String,
    val joinAction: String,
    val roomCodeHint: String,
    val openCrossServerRooms: String,
    val loadMoreRooms: String,
    val noOpenRooms: String,
    val dropNow: String,
    val leaveSquad: String,
    val waitingForSquad: String,
    val hostLabel: String,
    val crossServerMeshTitle: String,
    val crossServerMeshDesc: String,
    val bridgeActiveBadge: String,
    val selectRegion: String,
    val selectOperator: String,
    val callsignLabel: String,
    val saveProfile: String,
    val careerWins: String,
    val careerElims: String,
    val careerRank: String,
    val customControlsTitle: String,
    val customControlsSubtitle: String,
    val dragToReposition: String,
    val scaleLabel: String,
    val opacityLabel: String,
    val sensitivityLabel: String,
    val autoFireLabel: String,
    val aimAssistLabel: String,
    val resetLayout: String,
    val layoutSaved: String,
    val voiceCommsTitle: String,
    val voiceCommsDesc: String,
    val micPermissionGrant: String,
    val micReady: String,
    val micMuted: String,
    val channelSquad: String,
    val channelProximity: String,
    val channelMuted: String,
    val pushToTalkHint: String,
    val testVoiceLoop: String,
    val graphicsTitle: String,
    val graphicsDesc: String,
    val aspectRatioTitle: String,
    val aspectRatioDesc: String,
    val languageSectionTitle: String,
    val aliveLabel: String,
    val killsLabel: String,
    val stormClosing: String,
    val outsideZoneWarning: String,
    val dropPodInbound: String,
    val tapMapToDrop: String,
    val reloadShort: String,
    val healShort: String,
    val dashShort: String,
    val adsShort: String,
    val fireShort: String,
    val moveShort: String,
    val pttShort: String,
    val pingShort: String,
    val victoryTitle: String,
    val eliminatedTitle: String,
    val placementLabel: String,
    val returnToLobby: String,
    val playAgain: String,
    val tacticalFeedEnemy: String,
    val tacticalFeedLoot: String,
    val tacticalFeedRegroup: String,
    val tacticalFeedBackup: String,
    val tacticalFeedZone: String,
    val tacticalFeedGg: String
) {
    fun regionName(region: ServerRegion): String =
        if (language == AppLanguage.JA) region.jaName else region.enName

    fun operatorName(op: OperatorSpec): String =
        if (language == AppLanguage.JA) op.jaName else op.enName

    fun operatorRole(op: OperatorSpec): String =
        if (language == AppLanguage.JA) op.jaRole else op.enRole

    fun operatorPerk(op: OperatorSpec): String =
        if (language == AppLanguage.JA) op.jaPerk else op.enPerk

    fun weaponName(w: WeaponSpec): String =
        if (language == AppLanguage.JA) w.jaName else w.enName

    fun rarityName(r: WeaponRarity): String =
        if (language == AppLanguage.JA) r.jaLabel else r.enLabel

    fun presetName(p: ControlPreset): String = when (p) {
        ControlPreset.TWO_THUMB -> if (language == AppLanguage.JA) "2本指クラシック" else "2-Thumb"
        ControlPreset.THREE_FINGER_CLAW -> if (language == AppLanguage.JA) "3本指クロー" else "3-Finger Claw"
        ControlPreset.FOUR_FINGER_PRO -> if (language == AppLanguage.JA) "4本指プロ" else "4-Finger Pro"
    }

    fun graphicsName(g: GraphicsPreset): String = when (g) {
        GraphicsPreset.ULTRA -> if (language == AppLanguage.JA) "ウルトラ (60FPS + Bloom)" else "Ultra (60FPS + Bloom)"
        GraphicsPreset.HIGH -> if (language == AppLanguage.JA) "高画質 (バランス)" else "High (Balanced)"
        GraphicsPreset.PERFORMANCE -> if (language == AppLanguage.JA) "軽量 (省電力)" else "Performance"
    }

    fun aspectModeLabel(mode: GameAspectMode): String = when (mode) {
        GameAspectMode.RATIO_16_19 -> if (language == AppLanguage.JA) "16:19 (縦長タクティカル)" else "16:19 (Tactical Frame)"
        GameAspectMode.RATIO_16_9 -> if (language == AppLanguage.JA) "16:9 (ワイド画面)" else "16:9 (Widescreen)"
        GameAspectMode.FULL -> if (language == AppLanguage.JA) "フル画面 (自動)" else "Full Viewport"
    }

    fun controlElementName(id: ControlElementId): String = when (id) {
        ControlElementId.MOVE_STICK -> moveShort
        ControlElementId.FIRE_STICK -> fireShort
        ControlElementId.ADS_BUTTON -> adsShort
        ControlElementId.RELOAD_BUTTON -> reloadShort
        ControlElementId.HEAL_BUTTON -> healShort
        ControlElementId.DASH_BUTTON -> dashShort
        ControlElementId.VOICE_PTT_BUTTON -> pttShort
        ControlElementId.PING_BUTTON -> pingShort
    }

    fun calloutText(key: String): String = when (key) {
        "enemy_spotted" -> tacticalFeedEnemy
        "loot_here" -> tacticalFeedLoot
        "regroup" -> tacticalFeedRegroup
        "need_backup" -> tacticalFeedBackup
        "zone_moving" -> tacticalFeedZone
        "gg" -> tacticalFeedGg
        else -> if (language == AppLanguage.JA) "音声通信中" else "Voice Comms"
    }
}

val EnglishStrings = KuroganeStrings(
    language = AppLanguage.EN,
    appTitle = "KUROGANE",
    appTagline = "CROSS-SERVER TACTICAL BATTLE ROYALE",
    signInWithGoogle = "Continue with Google",
    signInWithFacebook = "Continue with Facebook",
    signInWithPhone = "Phone Number",
    phoneNumberLabel = "Mobile Number (E.164)",
    phoneNumberHint = "+81 90 1234 5678",
    sendOtpAction = "Send SMS Code",
    otpCodeLabel = "6-Digit Verification Code",
    verifyOtpAction = "Verify & Enter Lobby",
    cancelAction = "Cancel",
    signInHeadline = "DROP INTO NEO-TOKYO SECTOR 09",
    signInSubtitle = "Choose your authentication provider to enter the cross-server staging lobby.",
    signOut = "Sign Out",
    tabDeploy = "Lobby",
    tabServers = "Servers",
    tabControls = "Controls",
    tabCommsGraphics = "Comms & GFX",
    quickDeploy = "QUICK DEPLOY",
    lobbyStartButton = "START",
    lobbyModeTitle = "CLASSIC • SECTOR 09",
    lobbyModeSubtitle = "TPP Squad • Cross-Server Mesh",
    lobbySquadTitle = "SQUAD",
    lobbyEmptySlot = "Invite / Open",
    lobbyTierAce = "ACE MASTER",
    lobbyLoadoutWeapon = "LOBBY ARMORY",
    matchmakingSearching = "MATCHING...",
    createRoom = "CREATE ROOM",
    joinRoomCode = "Join Room Code",
    joinAction = "JOIN",
    roomCodeHint = "Enter 6-char code",
    openCrossServerRooms = "ACTIVE CROSS-SERVER LOBBIES",
    loadMoreRooms = "LOAD MORE LOBBIES",
    noOpenRooms = "No active rooms yet. Create one or hit START.",
    dropNow = "LAUNCH MATCH",
    leaveSquad = "Leave Room",
    waitingForSquad = "READY • CROSS-SERVER LINKED",
    hostLabel = "HOST",
    crossServerMeshTitle = "Seamless Cross-Server Bridge",
    crossServerMeshDesc = "Bridge Tokyo, Singapore, NA West, and EU nodes with predictive netcode and instant JP/EN callouts.",
    bridgeActiveBadge = "MESH ACTIVE",
    selectRegion = "PRIMARY SERVER NODE",
    selectOperator = "OPERATOR",
    callsignLabel = "Operator Callsign",
    saveProfile = "Save",
    careerWins = "WINS",
    careerElims = "ELIMS",
    careerRank = "RATING",
    customControlsTitle = "HUD CONTROL CUSTOMIZER",
    customControlsSubtitle = "Drag buttons anywhere, tune scale & opacity, or pick a claw preset.",
    dragToReposition = "Drag any control to reposition",
    scaleLabel = "Scale",
    opacityLabel = "Opacity",
    sensitivityLabel = "Aim Sensitivity",
    autoFireLabel = "Auto-Fire on Target Lock",
    aimAssistLabel = "Tactical Aim Assist",
    resetLayout = "Reset",
    layoutSaved = "Saved to device",
    voiceCommsTitle = "REAL-TIME VOICE COMMS",
    voiceCommsDesc = "Low-latency squad & proximity voice radio with live waveform VAD and noise suppression.",
    micPermissionGrant = "Enable Microphone",
    micReady = "MIC READY",
    micMuted = "MUTED",
    channelSquad = "Squad",
    channelProximity = "Proximity",
    channelMuted = "Off",
    pushToTalkHint = "Hold PTT in match to transmit live voice audio bursts to squadmates.",
    testVoiceLoop = "Test Mic Level",
    graphicsTitle = "RENDERING & GRAPHICS QUALITY",
    graphicsDesc = "Dynamic storm lightning arcs, directional vision lighting, tracer bloom, and rain particles.",
    aspectRatioTitle = "GAME VIEWPORT ASPECT RATIO",
    aspectRatioDesc = "Default 16:19 tactical frame locks HUD controls and radar proportionally across mobile & tablet screens.",
    languageSectionTitle = "LOCALIZATION / 言語設定",
    aliveLabel = "ALIVE",
    killsLabel = "KILLS",
    stormClosing = "ZONE",
    outsideZoneWarning = "OUTSIDE SAFE ZONE — STORM DAMAGE",
    dropPodInbound = "DROP POD INBOUND",
    tapMapToDrop = "DEPLOYING TO SECTOR 09",
    reloadShort = "RELOAD",
    healShort = "PLATE",
    dashShort = "DASH",
    adsShort = "ADS",
    fireShort = "FIRE",
    moveShort = "MOVE",
    pttShort = "PTT",
    pingShort = "PING",
    victoryTitle = "VICTORY ROYALE",
    eliminatedTitle = "OPERATOR ELIMINATED",
    placementLabel = "RANK",
    returnToLobby = "RETURN TO LOBBY",
    playAgain = "REDEPLOY",
    tacticalFeedEnemy = "Enemy spotted!",
    tacticalFeedLoot = "High-tier loot here!",
    tacticalFeedRegroup = "Regroup on my mark!",
    tacticalFeedBackup = "Need backup!",
    tacticalFeedZone = "Storm ring moving!",
    tacticalFeedGg = "Good fight!"
)

val JapaneseStrings = KuroganeStrings(
    language = AppLanguage.JA,
    appTitle = "クロガネ",
    appTagline = "クロスサーバー対応タクティカル・バトルロイヤル",
    signInWithGoogle = "Googleでログイン",
    signInWithFacebook = "Facebookでログイン",
    signInWithPhone = "電話番号でログイン",
    phoneNumberLabel = "携帯電話番号 (国番号付き)",
    phoneNumberHint = "+81 90 1234 5678",
    sendOtpAction = "認証コード送信",
    otpCodeLabel = "6桁のSMS認証コード",
    verifyOtpAction = "認証してロビーへ",
    cancelAction = "キャンセル",
    signInHeadline = "ネオ東京セクター09へ降下せよ",
    signInSubtitle = "認証方法を選択して、クロスサーバー対応ロビーへログインしてください。",
    signOut = "ログアウト",
    tabDeploy = "ロビー",
    tabServers = "サーバー",
    tabControls = "カスタム操作",
    tabCommsGraphics = "音声・画質",
    quickDeploy = "クイック出撃",
    lobbyStartButton = "START",
    lobbyModeTitle = "CLASSIC • セクター09",
    lobbyModeSubtitle = "分隊戦 • クロスサーバー連携",
    lobbySquadTitle = "スクワッド",
    lobbyEmptySlot = "空きスロット",
    lobbyTierAce = "エース帯",
    lobbyLoadoutWeapon = "装備武器",
    matchmakingSearching = "マッチング中...",
    createRoom = "ルーム作成",
    joinRoomCode = "ルームコードで参加",
    joinAction = "参加",
    roomCodeHint = "6桁のコードを入力",
    openCrossServerRooms = "公開中のクロスサーバーロビー",
    loadMoreRooms = "さらにロビーを読み込む",
    noOpenRooms = "待機中のルームがありません。作成またはSTARTを押してください。",
    dropNow = "出撃開始",
    leaveSquad = "ルーム退出",
    waitingForSquad = "出撃待機中 • クロスサーバー同期済",
    hostLabel = "ホスト",
    crossServerMeshTitle = "シームレス・クロスサーバー連携",
    crossServerMeshDesc = "東京・シンガポール・北米・欧州ノードを自動接続し、日英リアルタイムラジオ翻訳で連携します。",
    bridgeActiveBadge = "連携稼働中",
    selectRegion = "優先サーバーノード",
    selectOperator = "オペレーター",
    callsignLabel = "コールサイン",
    saveProfile = "保存",
    careerWins = "勝利数",
    careerElims = "撃破数",
    careerRank = "レート",
    customControlsTitle = "カスタムHUD操作設定",
    customControlsSubtitle = "ボタンを自由にドラッグ配置し、サイズ・透明度・感度を調整できます。",
    dragToReposition = "ボタンをドラッグして配置変更",
    scaleLabel = "サイズ",
    opacityLabel = "透明度",
    sensitivityLabel = "エイム感度",
    autoFireLabel = "照準ロック時オート射撃",
    aimAssistLabel = "タクティカル・エイムアシスト",
    resetLayout = "初期化",
    layoutSaved = "端末に保存済み",
    voiceCommsTitle = "リアルタイム・ボイスチャット",
    voiceCommsDesc = "ノイズ抑制付き低遅延分隊・近接ボイス無線とリアルタイム波形検知。",
    micPermissionGrant = "マイクを有効化",
    micReady = "マイク待機中",
    micMuted = "ミュート中",
    channelSquad = "分隊",
    channelProximity = "近接",
    channelMuted = "オフ",
    pushToTalkHint = "試合中はPTTボタン長押しでリアルタイム音声を分隊へ送信します。",
    testVoiceLoop = "マイク入力テスト",
    graphicsTitle = "グラフィック・描画品質",
    graphicsDesc = "プラズマストーム稲妻・視界ライティング・銃弾トレーサー発光・雨粒パーティクル。",
    aspectRatioTitle = "ゲーム画面アスペクト比",
    aspectRatioDesc = "標準16:19フレームにより、端末を問わずHUD操作とレーダーを正確な比率で配置します。",
    languageSectionTitle = "言語設定 / LOCALIZATION",
    aliveLabel = "生存",
    killsLabel = "撃破",
    stormClosing = "安全地帯",
    outsideZoneWarning = "安全地帯外 — ストームダメージ受領中",
    dropPodInbound = "ドロップポッド降下中",
    tapMapToDrop = "セクター09へ展開中",
    reloadShort = "リロード",
    healShort = "回復",
    dashShort = "ダッシュ",
    adsShort = "精密",
    fireShort = "射撃",
    moveShort = "移動",
    pttShort = "通話",
    pingShort = "ピン",
    victoryTitle = "ビクトリーロイヤル",
    eliminatedTitle = "作戦行動不能",
    placementLabel = "順位",
    returnToLobby = "ロビーへ戻る",
    playAgain = "再出撃",
    tacticalFeedEnemy = "敵を発見！",
    tacticalFeedLoot = "高レア物資を発見！",
    tacticalFeedRegroup = "現在地に集合せよ！",
    tacticalFeedBackup = "援護を要請！",
    tacticalFeedZone = "安全地帯が縮小開始！",
    tacticalFeedGg = "ナイスファイト！"
)

fun stringsFor(language: AppLanguage): KuroganeStrings =
    if (language == AppLanguage.JA) JapaneseStrings else EnglishStrings

val LocalKuroganeStrings = compositionLocalOf { EnglishStrings }
