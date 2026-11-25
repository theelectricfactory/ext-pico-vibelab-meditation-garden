package com.pico.theelectricfactory.vibelab.meditation

/**
 * The languages the app is written and spoken in. English is the default. [tag] is what is saved, and the start of
 * the device's language code that picks it on the first launch.
 */
enum class AppLanguage(val tag: String) {
    EN("en"),
    ZH("zh");

    companion object {
        val DEFAULT = EN

        /** The language a saved [tag] names, or null if none does (nothing saved yet, or something unknown). */
        fun fromTag(tag: String?): AppLanguage? = entries.firstOrNull { it.tag == tag }

        /**
         * The language for the first launch, from the device's language code ("zh", "zh-CN", "zh-Hant-TW"…): Chinese if
         * the device is in Chinese, English otherwise.
         */
        fun forDevice(deviceLanguage: String?): AppLanguage =
            if (deviceLanguage?.lowercase()?.let { it == "zh" || it.startsWith("zh-") || it.startsWith("zh_") } == true) ZH else DEFAULT

        /** What the app starts in: the saved choice if there is one, else what the device is in. */
        fun resolve(saved: String?, deviceLanguage: String?): AppLanguage = fromTag(saved) ?: forDevice(deviceLanguage)
    }
}

/**
 * Every text the panel shows, in one language. Pure data: every text must exist in both languages,
 * and the Chinese fonts must contain every character used. The logo is an image and stays as it is.
 */
data class UiText(
    val tip: String,
    val menuTitle: String,
    val menuSubtitle: String,
    val guided: String,
    val start: String,
    val hint: String,
    val completeTitle: String,
    val restart: String,
    val backHome: String,
    /** The button, always on the panel, that leaves the app; and the card that asks first. */
    val exit: String,
    val exitTitle: String,
    val exitSubtitle: String,
    val exitStay: String,
    val exitConfirm: String,
    private val minutesFormat: String,
    private val summaryFormat: String,
    private val durationNames: Map<MeditationDuration, String>,
    private val phaseLabels: Map<Phase, String>,
    private val breathCues: Map<BreathStage, String>,
    private val lines: Map<String, String>,
) {
    /** "3 min". */
    fun minutes(duration: MeditationDuration): String = minutesFormat.format(duration.minutes)

    /** Under the title of the end card: "3 min  ·  3 phases". */
    fun summary(duration: MeditationDuration): String = summaryFormat.format(duration.minutes, Phase.entries.size)

    fun durationName(duration: MeditationDuration): String = durationNames.getValue(duration)

    fun phaseLabel(phase: Phase): String = phaseLabels.getValue(phase)

    /** What is written for a moment of the guided breathing; null for the rest, which says nothing. */
    fun breathCue(stage: BreathStage): String? = breathCues[stage]

    /** A line of the script, in this language. The script is written in English, so English is the line itself. */
    fun line(line: ScriptItem.Line): String = lines[line.text] ?: line.text
}

/** The texts of each language. */
object Texts {
    /** The name of each language, written in that language: what the language picker shows, whatever the app is in. */
    val NATIVE_NAMES: Map<AppLanguage, String> = mapOf(AppLanguage.EN to "English", AppLanguage.ZH to "中文")

    fun of(language: AppLanguage): UiText = when (language) {
        AppLanguage.EN -> EN
        AppLanguage.ZH -> ZH
    }

    private val EN = UiText(
        tip = IntroTiming.TIP_TEXT,
        menuTitle = "Guided Meditation",
        menuSubtitle = "Choose your time and settle in.",
        guided = "GUIDED",
        start = "Start Meditation",
        hint = "Point and pinch to select",
        completeTitle = "Meditation Complete",
        restart = "Restart",
        backHome = "Back Home",
        exit = "Exit",
        exitTitle = "Leave the garden?",
        exitSubtitle = "Your meditation will end here.",
        exitStay = "Stay",
        exitConfirm = "Leave",
        minutesFormat = "%d min",
        summaryFormat = "%d min  ·  %d phases",
        durationNames = mapOf(
            MeditationDuration.THREE to "Quick Reset",
            MeditationDuration.FIVE to "Calm Breath",
            MeditationDuration.TEN to "Deep Stillness",
        ),
        phaseLabels = mapOf(
            Phase.GROUNDING to "I  ·  GROUNDING",
            Phase.SYNCING to "II  ·  SYNCING",
            Phase.AWAKENING to "III  ·  AWAKENING",
        ),
        breathCues = BreathStage.entries.mapNotNull { stage -> stage.cue?.let { stage to it } }.toMap(),
        lines = MeditationScript.lines.associate { it.text to it.text },
    )

    private val ZH = UiText(
        tip = "建议坐着体验",
        menuTitle = "引导冥想",
        menuSubtitle = "选择时长，安心坐好。",
        guided = "引导",
        start = "开始冥想",
        hint = "指向并捏合以选择",
        completeTitle = "冥想完成",
        restart = "重新开始",
        backHome = "返回首页",
        exit = "退出",
        exitTitle = "离开花园？",
        exitSubtitle = "本次冥想将在此结束。",
        exitStay = "留下",
        exitConfirm = "离开",
        minutesFormat = "%d 分钟",
        summaryFormat = "%d 分钟  ·  %d 个阶段",
        durationNames = mapOf(
            MeditationDuration.THREE to "片刻放松",
            MeditationDuration.FIVE to "平静呼吸",
            MeditationDuration.TEN to "深度静心",
        ),
        phaseLabels = mapOf(
            Phase.GROUNDING to "一  ·  扎根",
            Phase.SYNCING to "二  ·  同频",
            Phase.AWAKENING to "三  ·  苏醒",
        ),
        breathCues = mapOf(
            BreathStage.INHALE to "吸气…",
            BreathStage.HOLD to "屏息…",
            BreathStage.EXHALE to "呼气…",
        ),
        // A line too long for one line of the panel (13 characters or more) is broken by hand after its comma, where the
        // phrase pauses, instead of wherever the width runs out (which split 休息 across two lines).
        lines = mapOf(
            "Welcome to this space." to "欢迎来到这里。",
            "Settle into the floor." to "让身体安稳地落在地面上。",
            "Feel the mat beneath you." to "感受身下的垫子。",
            "Let the world fade." to "让外界渐渐淡去。",
            "Hear the quiet around you." to "聆听周围的宁静。",
            "Look at the stones and the plants." to "看看这些石头和草木。",
            "Ancient, grounded, and still." to "古老，沉稳，安静。",
            "Borrow their heavy weight." to "借用它们沉沉的重量。",
            "Feel your weight, supported." to "感受你的重量被稳稳承托。",
            "Soften your shoulders." to "放松你的肩膀。",
            "Let your jaw rest." to "让下颌放松下来。",
            "Breathe into this space." to "在这片空间里呼吸。",
            "Rest here, rest now." to "就在这里，\n就在此刻，休息。",
            "The sky opens above." to "天空在头顶展开。",
            "Vast, quiet, and deep." to "辽阔，宁静，深远。",
            "Let the sky hold your thoughts." to "让天空承载你的思绪。",
            "Notice the petals. They drift upward." to "留意花瓣，\n它们正向上飘去。",
            "Watch your thoughts drift away like petals." to "看着思绪像花瓣一样飘远。",
            "Butterflies wake around you." to "蝴蝶在你身边醒来。",
            "Count them, one by one." to "一只一只，数一数它们。",
            "Nothing to solve. Nothing to hold." to "无需解决，无需抓住。",
            "Find your natural rhythm." to "找到你自然的节奏。",
            "Let us breathe together." to "让我们一起呼吸。",
            "A new light breaks." to "新的光亮破晓而出。",
            "Feel the returning warmth." to "感受温暖慢慢回来。",
            "Notice the colors waking." to "留意色彩渐渐苏醒。",
            "Gentle energy fills you." to "温和的能量充满全身。",
            "Let the petals carry your gaze upward." to "让花瓣带着你的目光向上。",
            "Rise with the light, slowly." to "随着光，慢慢升起。",
            "Feel your quiet strength." to "感受你内在安静的力量。",
            "Let a small smile arrive." to "让一抹微笑浮现。",
            "Listen to the chimes." to "聆听风铃声。",
            "Let the warmth reach your chest." to "让温暖抵达你的胸口。",
            "Awaken to your space." to "在这片空间中醒来。",
            "Carry this peace onward." to "带着这份平静继续前行。",
        ),
    )
}
