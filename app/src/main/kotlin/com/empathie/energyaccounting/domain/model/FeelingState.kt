package com.empathie.energyaccounting.domain.model

/**
 * An optional structured self-description attached to an [Entry].
 *
 * Depths are expressed by nullable fields:
 * - depth 1: [stateId] only (for example `"overloaded"`)
 * - depth 2: [stateId] + [phraseId] (for example `"overloaded/fullhead"`)
 * - depth 3: [stateId] + [phraseId] + [cueId] (for example `"overloaded/fullhead/foggy_slow"`)
 */
data class FeelingStateSelection(
    val stateId: String,
    val phraseId: String? = null,
    val cueId: String? = null,
) {
    init {
        require(stateId.isNotBlank()) { "stateId must not be blank" }
        require(cueId == null || phraseId != null) { "cueId requires phraseId" }
    }

    fun toStorageKey(): String = buildList {
        add(stateId)
        phraseId?.let(::add)
        cueId?.let(::add)
    }.joinToString("/")
}

data class FeelingCueSpec(
    val id: String,
    val labelKey: String,
    val isRetired: Boolean = false,
)

data class FeelingPhraseSpec(
    val id: String,
    val labelKey: String,
    val cues: List<FeelingCueSpec>,
    val isRetired: Boolean = false,
)

data class FeelingStateSpec(
    val id: String,
    val nameKey: String,
    val emotionKey: String,
    val phrases: List<FeelingPhraseSpec>,
    val isRetired: Boolean = false,
)

object FeelingStateCatalog {
    private val defaultAliases: Map<String, String> = emptyMap()

    val NOT_SURE_SELECTION: FeelingStateSelection =
        FeelingStateSelection("disconnected", "dunno")

    val states: List<FeelingStateSpec> = listOf(
        stateSpec(
            "regulated",
            phraseSpec("regulated", "steady", "calm_present", "safe_solid"),
            phraseSpec("regulated", "open", "warm_reachable", "at_ease"),
            phraseSpec("regulated", "clear", "focused_awake", "easy_thinking"),
            phraseSpec("regulated", "capable", "ready_steady", "can_do"),
            phraseSpec("regulated", "rested", "content_rested", "full_enough"),
        ),
        stateSpec(
            "activated",
            phraseSpec("activated", "focus", "locked_in", "no_clock"),
            phraseSpec("activated", "interest", "high_momentum", "hard_to_stop"),
            phraseSpec("activated", "updown", "fast_unstoppable", "sudden_drop"),
            phraseSpec("activated", "stim", "restless_buzzing", "need_outlet"),
            phraseSpec("activated", "wired", "keyed_up", "off_balance"),
        ),
        stateSpec(
            "overloaded",
            phraseSpec("overloaded", "sensory", "on_edge", "need_to_leave"),
            phraseSpec("overloaded", "fullhead", "foggy_slow", "stuck_blank"),
            phraseSpec("overloaded", "switchoff", "one_more_minute", "stuck_transition"),
            phraseSpec("overloaded", "people", "need_quiet", "done_talking"),
            phraseSpec("overloaded", "notime", "rushed_behind", "panicked_squeezed"),
        ),
        stateSpec(
            "dysregulated",
            phraseSpec("dysregulated", "unfair", "too_unfair", "cant_let_go"),
            phraseSpec("dysregulated", "meltdown", "losing_control", "bursting_out"),
            phraseSpec("dysregulated", "allatonce", "wobbly_too_much", "drowning"),
            phraseSpec("dysregulated", "snappy", "short_patience", "regret_after"),
            phraseSpec("dysregulated", "wrong", "irritated_stuck", "cant_unsee"),
        ),
        stateSpec(
            "shutdown",
            phraseSpec("shutdown", "spent", "running_out", "offline"),
            phraseSpec("shutdown", "empty", "flat_gray", "feel_nothing"),
            phraseSpec("shutdown", "pointless", "low_why_bother", "giving_up"),
            phraseSpec("shutdown", "space", "need_space", "leave_me_be"),
            phraseSpec("shutdown", "cant", "not_now", "body_says_no"),
        ),
        stateSpec(
            "disconnected",
            phraseSpec("disconnected", "dunno", "no_words", "unsure_blank"),
            phraseSpec("disconnected", "delayed", "takes_time", "hits_later"),
            phraseSpec("disconnected", "floating", "far_watching", "floating_away"),
            phraseSpec("disconnected", "body", "hungry_tired", "guessing"),
            phraseSpec("disconnected", "flat", "numb_muffled", "gray_flat"),
        ),
        stateSpec(
            "alert",
            phraseSpec("alert", "scan", "danger_everywhere", "reading_faces"),
            phraseSpec("alert", "predict", "worst_case", "need_plan"),
            phraseSpec("alert", "wired", "always_on", "raw_nerves"),
            phraseSpec("alert", "bracing", "guarded_watching", "full_alarm"),
            phraseSpec("alert", "hurt", "hit_hard", "shaken"),
        ),
        stateSpec(
            "scattered",
            phraseSpec("scattered", "lost", "adrift", "where_was_i"),
            phraseSpec("scattered", "who", "no_anchor", "unsteady"),
            phraseSpec("scattered", "jump", "no_thread", "restless_scattered"),
            phraseSpec("scattered", "start", "step_zero", "what_first"),
            phraseSpec("scattered", "tabs", "crowded_head", "crashing"),
        ),
        stateSpec(
            "masking",
            phraseSpec("masking", "hold", "cant_drop", "pushing_through"),
            phraseSpec("masking", "versions", "shaping_room", "who_am_i"),
            phraseSpec("masking", "hide", "under_cover", "erasing_self"),
            phraseSpec("masking", "copy", "blend_in", "nothing_left"),
            phraseSpec("masking", "robot", "robot_mode", "performing_tense"),
        ),
        stateSpec(
            "frozen",
            phraseSpec("frozen", "stopped", "full_pause", "powered_down"),
            phraseSpec("frozen", "body", "glued_heavy", "hard_to_move"),
            phraseSpec("frozen", "mute", "slow_words", "non_verbal"),
            phraseSpec("frozen", "choose", "no_right_option", "paralyzed"),
            phraseSpec("frozen", "firststep", "slow_react", "cant_initiate"),
        ),
        stateSpec(
            "fawning",
            phraseSpec("fawning", "role", "lost_in_role", "bending_fit"),
            phraseSpec("fawning", "conflict", "peace_any_cost", "smoothing_over"),
            phraseSpec("fawning", "toomuch", "till_empty", "eager_help"),
            phraseSpec("fawning", "small", "no_needs", "stay_invisible"),
            phraseSpec("fawning", "no", "trapped", "auto_yes"),
        ),
        stateSpec(
            "shame",
            phraseSpec("shame", "ruined", "cant_forgive", "trying_fix"),
            phraseSpec("shame", "seen", "on_guard", "what_if_knew"),
            phraseSpec("shame", "normal", "blaming_brain", "why_cant_i"),
            phraseSpec("shame", "time", "sad_past", "regret"),
            phraseSpec("shame", "toomuch", "broken_wrong", "embarrassed"),
        ),
    )

    fun findState(stateId: String): FeelingStateSpec? =
        states.firstOrNull { it.id == stateId }

    fun findPhrase(stateId: String, phraseId: String): FeelingPhraseSpec? =
        findState(stateId)?.phrases?.firstOrNull { it.id == phraseId }

    fun findCue(stateId: String, phraseId: String, cueId: String): FeelingCueSpec? =
        findPhrase(stateId, phraseId)?.cues?.firstOrNull { it.id == cueId }

    fun parseOrNull(
        raw: String?,
        aliases: Map<String, String> = defaultAliases,
    ): FeelingStateSelection? = try {
        parseStrict(raw, aliases)
    } catch (_: IllegalArgumentException) {
        null
    }

    fun parseStrict(
        raw: String?,
        aliases: Map<String, String> = defaultAliases,
    ): FeelingStateSelection? {
        if (raw.isNullOrBlank()) return null
        val resolved = aliases[raw] ?: raw
        val parts = resolved.split("/")
        require(parts.size in 1..3) { "Invalid feeling state storage key: '$raw'" }
        require(parts.all { it.isNotBlank() }) { "Invalid feeling state storage key: '$raw'" }

        val stateId = parts[0]
        val phraseId = parts.getOrNull(1)
        val cueId = parts.getOrNull(2)

        require(findState(stateId) != null) { "Unknown feeling state: '$stateId'" }
        if (phraseId != null) {
            require(findPhrase(stateId, phraseId) != null) {
                "Unknown feeling phrase: '$raw'"
            }
        }
        if (cueId != null) {
            require(phraseId != null && findCue(stateId, phraseId, cueId) != null) {
                "Unknown feeling cue: '$raw'"
            }
        }
        return FeelingStateSelection(stateId, phraseId, cueId)
    }

    fun visibleStates(
        selectedStateId: String?,
        allStates: List<FeelingStateSpec> = states,
    ): List<FeelingStateSpec> =
        allStates.filter { !it.isRetired || it.id == selectedStateId }

    fun visiblePhrases(
        state: FeelingStateSpec,
        selectedPhraseId: String?,
    ): List<FeelingPhraseSpec> =
        state.phrases.filter { !it.isRetired || it.id == selectedPhraseId }

    fun visibleCues(
        phrase: FeelingPhraseSpec,
        selectedCueId: String?,
    ): List<FeelingCueSpec> =
        phrase.cues.filter { !it.isRetired || it.id == selectedCueId }

    private fun stateSpec(
        stateId: String,
        vararg phrases: FeelingPhraseSpec,
    ): FeelingStateSpec = FeelingStateSpec(
        id = stateId,
        nameKey = "feeling_state_$stateId",
        emotionKey = "feeling_emo_$stateId",
        phrases = phrases.toList(),
    )

    private fun phraseSpec(
        stateId: String,
        phraseId: String,
        cue1: String,
        cue2: String,
    ): FeelingPhraseSpec = FeelingPhraseSpec(
        id = phraseId,
        labelKey = "feeling_phrase_${stateId}_${phraseId}",
        cues = listOf(
            cueSpec(stateId, phraseId, cue1),
            cueSpec(stateId, phraseId, cue2),
        ),
    )

    private fun cueSpec(
        stateId: String,
        phraseId: String,
        cueId: String,
    ): FeelingCueSpec = FeelingCueSpec(
        id = cueId,
        labelKey = "feeling_cue_${stateId}_${phraseId}_${cueId}",
    )
}
