package com.empathie.energyaccounting.ui.common

import android.content.Context
import androidx.compose.ui.graphics.Color
import com.empathie.energyaccounting.R
import com.empathie.energyaccounting.domain.model.FeelingPhraseSpec
import com.empathie.energyaccounting.domain.model.FeelingStateCatalog
import com.empathie.energyaccounting.domain.model.FeelingStateSelection
import com.empathie.energyaccounting.domain.model.FeelingStateSpec
import com.empathie.energyaccounting.ui.theme.EmpathieColors
import java.text.Normalizer
import java.util.Locale

data class FeelingSearchMatch(
    val state: FeelingStateSpec,
    val phrase: FeelingPhraseSpec,
)

fun feelingStateColor(colors: EmpathieColors, stateId: String): Color =
    colors.feelingStateColors[stateId] ?: colors.onSurfaceMuted

fun feelingStateName(context: Context, stateId: String): String {
    val state = FeelingStateCatalog.findState(stateId) ?: return stateId
    val res = feelingStringRes(state.nameKey) ?: return stateId
    return context.getString(res)
}

fun feelingEmotionSubtitle(context: Context, stateId: String): String {
    val state = FeelingStateCatalog.findState(stateId) ?: return stateId
    val res = feelingStringRes(state.emotionKey) ?: return stateId
    return context.getString(res)
}

fun feelingPhraseLabel(context: Context, stateId: String, phraseId: String): String {
    val phrase = FeelingStateCatalog.findPhrase(stateId, phraseId) ?: return phraseId
    val res = feelingStringRes(phrase.labelKey) ?: return phraseId
    return context.getString(res)
}

fun feelingCueLabel(
    context: Context,
    stateId: String,
    phraseId: String,
    cueId: String,
): String {
    val cue = FeelingStateCatalog.findCue(stateId, phraseId, cueId) ?: return cueId
    val res = feelingStringRes(cue.labelKey) ?: return cueId
    return context.getString(res)
}

/**
 * Ledger chip summary: depth 1 shows only the state, depth 2-3 state + phrase.
 */
fun formatFeelingStateCompact(context: Context, selection: FeelingStateSelection): String =
    buildList {
        add(feelingStateName(context, selection.stateId))
        selection.phraseId?.let { phraseId ->
            add(feelingPhraseLabel(context, selection.stateId, phraseId))
        }
    }.joinToString(" · ")

/**
 * Export summary joining every selected level: State, Phrase, Cue.
 */
fun formatFeelingStateFull(context: Context, selection: FeelingStateSelection): String =
    buildList {
        add(feelingStateName(context, selection.stateId))
        selection.phraseId?.let { phraseId ->
            add(feelingPhraseLabel(context, selection.stateId, phraseId))
            selection.cueId?.let { cueId ->
                add(feelingCueLabel(context, selection.stateId, phraseId, cueId))
            }
        }
    }.joinToString(" · ")

/**
 * Context-free export lookup keyed by canonical segment path:
 * "stateId" -> state name, "stateId/phraseId" -> phrase label,
 * "stateId/phraseId/cueId" -> cue label.
 */
fun buildFeelingStateLabelMap(context: Context): Map<String, String> = buildMap {
    FeelingStateCatalog.states.forEach { state ->
        put(state.id, feelingStateName(context, state.id))
        state.phrases.forEach { phrase ->
            val phrasePath = "${state.id}/${phrase.id}"
            put(phrasePath, feelingPhraseLabel(context, state.id, phrase.id))
            phrase.cues.forEach { cue ->
                put(
                    "$phrasePath/${cue.id}",
                    feelingCueLabel(context, state.id, phrase.id, cue.id),
                )
            }
        }
    }
}

/**
 * Searches localized state names, emotions, phrases, and cues. Matching is
 * case-insensitive, diacritic-insensitive (NFD plus combining-mark stripping),
 * and treats curly and straight apostrophes alike.
 */
fun searchFeelingPhrases(
    context: Context,
    query: String,
    visibleStates: List<FeelingStateSpec> = FeelingStateCatalog.visibleStates(null),
): List<FeelingSearchMatch> {
    val normalizedQuery = normalizeSearchText(query).trim()
    if (normalizedQuery.isEmpty()) return emptyList()

    val matches = mutableListOf<FeelingSearchMatch>()
    visibleStates.forEach { state ->
        val stateFields = listOf(
            normalizeSearchText(feelingStateName(context, state.id)),
            normalizeSearchText(feelingEmotionSubtitle(context, state.id)),
        )
        FeelingStateCatalog.visiblePhrases(state, selectedPhraseId = null).forEach { phrase ->
            val phraseLabel = normalizeSearchText(
                feelingPhraseLabel(context, state.id, phrase.id),
            )
            val cueLabels = FeelingStateCatalog.visibleCues(phrase, selectedCueId = null).map { cue ->
                normalizeSearchText(
                    feelingCueLabel(context, state.id, phrase.id, cue.id),
                )
            }
            val haystacks = buildList {
                addAll(stateFields)
                add(phraseLabel)
                addAll(cueLabels)
            }
            if (haystacks.any { it.contains(normalizedQuery) }) {
                matches += FeelingSearchMatch(state, phrase)
            }
        }
    }
    return matches
}

private val COMBINING_MARKS = Regex("\\p{M}+")

private fun normalizeSearchText(value: String): String {
    val apostropheNormalized = value
        .replace('’', '\'')
        .replace('‘', '\'')
    val decomposed = Normalizer.normalize(apostropheNormalized, Normalizer.Form.NFD)
    return COMBINING_MARKS.replace(decomposed, "").lowercase(Locale.ROOT)
}

/**
 * Explicit key-to-resource map (no reflection) so R8/resource shrinking keeps
 * every catalog string reachable from release builds.
 */
private fun feelingStringRes(key: String): Int? = when (key) {
    "feeling_state_regulated" -> R.string.feeling_state_regulated
    "feeling_emo_regulated" -> R.string.feeling_emo_regulated
    "feeling_phrase_regulated_steady" -> R.string.feeling_phrase_regulated_steady
    "feeling_cue_regulated_steady_calm_present" -> R.string.feeling_cue_regulated_steady_calm_present
    "feeling_cue_regulated_steady_safe_solid" -> R.string.feeling_cue_regulated_steady_safe_solid
    "feeling_phrase_regulated_open" -> R.string.feeling_phrase_regulated_open
    "feeling_cue_regulated_open_warm_reachable" -> R.string.feeling_cue_regulated_open_warm_reachable
    "feeling_cue_regulated_open_at_ease" -> R.string.feeling_cue_regulated_open_at_ease
    "feeling_phrase_regulated_clear" -> R.string.feeling_phrase_regulated_clear
    "feeling_cue_regulated_clear_focused_awake" -> R.string.feeling_cue_regulated_clear_focused_awake
    "feeling_cue_regulated_clear_easy_thinking" -> R.string.feeling_cue_regulated_clear_easy_thinking
    "feeling_phrase_regulated_capable" -> R.string.feeling_phrase_regulated_capable
    "feeling_cue_regulated_capable_ready_steady" -> R.string.feeling_cue_regulated_capable_ready_steady
    "feeling_cue_regulated_capable_can_do" -> R.string.feeling_cue_regulated_capable_can_do
    "feeling_phrase_regulated_rested" -> R.string.feeling_phrase_regulated_rested
    "feeling_cue_regulated_rested_content_rested" -> R.string.feeling_cue_regulated_rested_content_rested
    "feeling_cue_regulated_rested_full_enough" -> R.string.feeling_cue_regulated_rested_full_enough
    "feeling_state_activated" -> R.string.feeling_state_activated
    "feeling_emo_activated" -> R.string.feeling_emo_activated
    "feeling_phrase_activated_focus" -> R.string.feeling_phrase_activated_focus
    "feeling_cue_activated_focus_locked_in" -> R.string.feeling_cue_activated_focus_locked_in
    "feeling_cue_activated_focus_no_clock" -> R.string.feeling_cue_activated_focus_no_clock
    "feeling_phrase_activated_interest" -> R.string.feeling_phrase_activated_interest
    "feeling_cue_activated_interest_high_momentum" -> R.string.feeling_cue_activated_interest_high_momentum
    "feeling_cue_activated_interest_hard_to_stop" -> R.string.feeling_cue_activated_interest_hard_to_stop
    "feeling_phrase_activated_updown" -> R.string.feeling_phrase_activated_updown
    "feeling_cue_activated_updown_fast_unstoppable" -> R.string.feeling_cue_activated_updown_fast_unstoppable
    "feeling_cue_activated_updown_sudden_drop" -> R.string.feeling_cue_activated_updown_sudden_drop
    "feeling_phrase_activated_stim" -> R.string.feeling_phrase_activated_stim
    "feeling_cue_activated_stim_restless_buzzing" -> R.string.feeling_cue_activated_stim_restless_buzzing
    "feeling_cue_activated_stim_need_outlet" -> R.string.feeling_cue_activated_stim_need_outlet
    "feeling_phrase_activated_wired" -> R.string.feeling_phrase_activated_wired
    "feeling_cue_activated_wired_keyed_up" -> R.string.feeling_cue_activated_wired_keyed_up
    "feeling_cue_activated_wired_off_balance" -> R.string.feeling_cue_activated_wired_off_balance
    "feeling_state_overloaded" -> R.string.feeling_state_overloaded
    "feeling_emo_overloaded" -> R.string.feeling_emo_overloaded
    "feeling_phrase_overloaded_sensory" -> R.string.feeling_phrase_overloaded_sensory
    "feeling_cue_overloaded_sensory_on_edge" -> R.string.feeling_cue_overloaded_sensory_on_edge
    "feeling_cue_overloaded_sensory_need_to_leave" -> R.string.feeling_cue_overloaded_sensory_need_to_leave
    "feeling_phrase_overloaded_fullhead" -> R.string.feeling_phrase_overloaded_fullhead
    "feeling_cue_overloaded_fullhead_foggy_slow" -> R.string.feeling_cue_overloaded_fullhead_foggy_slow
    "feeling_cue_overloaded_fullhead_stuck_blank" -> R.string.feeling_cue_overloaded_fullhead_stuck_blank
    "feeling_phrase_overloaded_switchoff" -> R.string.feeling_phrase_overloaded_switchoff
    "feeling_cue_overloaded_switchoff_one_more_minute" -> R.string.feeling_cue_overloaded_switchoff_one_more_minute
    "feeling_cue_overloaded_switchoff_stuck_transition" -> R.string.feeling_cue_overloaded_switchoff_stuck_transition
    "feeling_phrase_overloaded_people" -> R.string.feeling_phrase_overloaded_people
    "feeling_cue_overloaded_people_need_quiet" -> R.string.feeling_cue_overloaded_people_need_quiet
    "feeling_cue_overloaded_people_done_talking" -> R.string.feeling_cue_overloaded_people_done_talking
    "feeling_phrase_overloaded_notime" -> R.string.feeling_phrase_overloaded_notime
    "feeling_cue_overloaded_notime_rushed_behind" -> R.string.feeling_cue_overloaded_notime_rushed_behind
    "feeling_cue_overloaded_notime_panicked_squeezed" -> R.string.feeling_cue_overloaded_notime_panicked_squeezed
    "feeling_state_dysregulated" -> R.string.feeling_state_dysregulated
    "feeling_emo_dysregulated" -> R.string.feeling_emo_dysregulated
    "feeling_phrase_dysregulated_unfair" -> R.string.feeling_phrase_dysregulated_unfair
    "feeling_cue_dysregulated_unfair_too_unfair" -> R.string.feeling_cue_dysregulated_unfair_too_unfair
    "feeling_cue_dysregulated_unfair_cant_let_go" -> R.string.feeling_cue_dysregulated_unfair_cant_let_go
    "feeling_phrase_dysregulated_meltdown" -> R.string.feeling_phrase_dysregulated_meltdown
    "feeling_cue_dysregulated_meltdown_losing_control" -> R.string.feeling_cue_dysregulated_meltdown_losing_control
    "feeling_cue_dysregulated_meltdown_bursting_out" -> R.string.feeling_cue_dysregulated_meltdown_bursting_out
    "feeling_phrase_dysregulated_allatonce" -> R.string.feeling_phrase_dysregulated_allatonce
    "feeling_cue_dysregulated_allatonce_wobbly_too_much" -> R.string.feeling_cue_dysregulated_allatonce_wobbly_too_much
    "feeling_cue_dysregulated_allatonce_drowning" -> R.string.feeling_cue_dysregulated_allatonce_drowning
    "feeling_phrase_dysregulated_snappy" -> R.string.feeling_phrase_dysregulated_snappy
    "feeling_cue_dysregulated_snappy_short_patience" -> R.string.feeling_cue_dysregulated_snappy_short_patience
    "feeling_cue_dysregulated_snappy_regret_after" -> R.string.feeling_cue_dysregulated_snappy_regret_after
    "feeling_phrase_dysregulated_wrong" -> R.string.feeling_phrase_dysregulated_wrong
    "feeling_cue_dysregulated_wrong_irritated_stuck" -> R.string.feeling_cue_dysregulated_wrong_irritated_stuck
    "feeling_cue_dysregulated_wrong_cant_unsee" -> R.string.feeling_cue_dysregulated_wrong_cant_unsee
    "feeling_state_shutdown" -> R.string.feeling_state_shutdown
    "feeling_emo_shutdown" -> R.string.feeling_emo_shutdown
    "feeling_phrase_shutdown_spent" -> R.string.feeling_phrase_shutdown_spent
    "feeling_cue_shutdown_spent_running_out" -> R.string.feeling_cue_shutdown_spent_running_out
    "feeling_cue_shutdown_spent_offline" -> R.string.feeling_cue_shutdown_spent_offline
    "feeling_phrase_shutdown_empty" -> R.string.feeling_phrase_shutdown_empty
    "feeling_cue_shutdown_empty_flat_gray" -> R.string.feeling_cue_shutdown_empty_flat_gray
    "feeling_cue_shutdown_empty_feel_nothing" -> R.string.feeling_cue_shutdown_empty_feel_nothing
    "feeling_phrase_shutdown_pointless" -> R.string.feeling_phrase_shutdown_pointless
    "feeling_cue_shutdown_pointless_low_why_bother" -> R.string.feeling_cue_shutdown_pointless_low_why_bother
    "feeling_cue_shutdown_pointless_giving_up" -> R.string.feeling_cue_shutdown_pointless_giving_up
    "feeling_phrase_shutdown_space" -> R.string.feeling_phrase_shutdown_space
    "feeling_cue_shutdown_space_need_space" -> R.string.feeling_cue_shutdown_space_need_space
    "feeling_cue_shutdown_space_leave_me_be" -> R.string.feeling_cue_shutdown_space_leave_me_be
    "feeling_phrase_shutdown_cant" -> R.string.feeling_phrase_shutdown_cant
    "feeling_cue_shutdown_cant_not_now" -> R.string.feeling_cue_shutdown_cant_not_now
    "feeling_cue_shutdown_cant_body_says_no" -> R.string.feeling_cue_shutdown_cant_body_says_no
    "feeling_state_disconnected" -> R.string.feeling_state_disconnected
    "feeling_emo_disconnected" -> R.string.feeling_emo_disconnected
    "feeling_phrase_disconnected_dunno" -> R.string.feeling_phrase_disconnected_dunno
    "feeling_cue_disconnected_dunno_no_words" -> R.string.feeling_cue_disconnected_dunno_no_words
    "feeling_cue_disconnected_dunno_unsure_blank" -> R.string.feeling_cue_disconnected_dunno_unsure_blank
    "feeling_phrase_disconnected_delayed" -> R.string.feeling_phrase_disconnected_delayed
    "feeling_cue_disconnected_delayed_takes_time" -> R.string.feeling_cue_disconnected_delayed_takes_time
    "feeling_cue_disconnected_delayed_hits_later" -> R.string.feeling_cue_disconnected_delayed_hits_later
    "feeling_phrase_disconnected_floating" -> R.string.feeling_phrase_disconnected_floating
    "feeling_cue_disconnected_floating_far_watching" -> R.string.feeling_cue_disconnected_floating_far_watching
    "feeling_cue_disconnected_floating_floating_away" -> R.string.feeling_cue_disconnected_floating_floating_away
    "feeling_phrase_disconnected_body" -> R.string.feeling_phrase_disconnected_body
    "feeling_cue_disconnected_body_hungry_tired" -> R.string.feeling_cue_disconnected_body_hungry_tired
    "feeling_cue_disconnected_body_guessing" -> R.string.feeling_cue_disconnected_body_guessing
    "feeling_phrase_disconnected_flat" -> R.string.feeling_phrase_disconnected_flat
    "feeling_cue_disconnected_flat_numb_muffled" -> R.string.feeling_cue_disconnected_flat_numb_muffled
    "feeling_cue_disconnected_flat_gray_flat" -> R.string.feeling_cue_disconnected_flat_gray_flat
    "feeling_state_alert" -> R.string.feeling_state_alert
    "feeling_emo_alert" -> R.string.feeling_emo_alert
    "feeling_phrase_alert_scan" -> R.string.feeling_phrase_alert_scan
    "feeling_cue_alert_scan_danger_everywhere" -> R.string.feeling_cue_alert_scan_danger_everywhere
    "feeling_cue_alert_scan_reading_faces" -> R.string.feeling_cue_alert_scan_reading_faces
    "feeling_phrase_alert_predict" -> R.string.feeling_phrase_alert_predict
    "feeling_cue_alert_predict_worst_case" -> R.string.feeling_cue_alert_predict_worst_case
    "feeling_cue_alert_predict_need_plan" -> R.string.feeling_cue_alert_predict_need_plan
    "feeling_phrase_alert_wired" -> R.string.feeling_phrase_alert_wired
    "feeling_cue_alert_wired_always_on" -> R.string.feeling_cue_alert_wired_always_on
    "feeling_cue_alert_wired_raw_nerves" -> R.string.feeling_cue_alert_wired_raw_nerves
    "feeling_phrase_alert_bracing" -> R.string.feeling_phrase_alert_bracing
    "feeling_cue_alert_bracing_guarded_watching" -> R.string.feeling_cue_alert_bracing_guarded_watching
    "feeling_cue_alert_bracing_full_alarm" -> R.string.feeling_cue_alert_bracing_full_alarm
    "feeling_phrase_alert_hurt" -> R.string.feeling_phrase_alert_hurt
    "feeling_cue_alert_hurt_hit_hard" -> R.string.feeling_cue_alert_hurt_hit_hard
    "feeling_cue_alert_hurt_shaken" -> R.string.feeling_cue_alert_hurt_shaken
    "feeling_state_scattered" -> R.string.feeling_state_scattered
    "feeling_emo_scattered" -> R.string.feeling_emo_scattered
    "feeling_phrase_scattered_lost" -> R.string.feeling_phrase_scattered_lost
    "feeling_cue_scattered_lost_adrift" -> R.string.feeling_cue_scattered_lost_adrift
    "feeling_cue_scattered_lost_where_was_i" -> R.string.feeling_cue_scattered_lost_where_was_i
    "feeling_phrase_scattered_who" -> R.string.feeling_phrase_scattered_who
    "feeling_cue_scattered_who_no_anchor" -> R.string.feeling_cue_scattered_who_no_anchor
    "feeling_cue_scattered_who_unsteady" -> R.string.feeling_cue_scattered_who_unsteady
    "feeling_phrase_scattered_jump" -> R.string.feeling_phrase_scattered_jump
    "feeling_cue_scattered_jump_no_thread" -> R.string.feeling_cue_scattered_jump_no_thread
    "feeling_cue_scattered_jump_restless_scattered" -> R.string.feeling_cue_scattered_jump_restless_scattered
    "feeling_phrase_scattered_start" -> R.string.feeling_phrase_scattered_start
    "feeling_cue_scattered_start_step_zero" -> R.string.feeling_cue_scattered_start_step_zero
    "feeling_cue_scattered_start_what_first" -> R.string.feeling_cue_scattered_start_what_first
    "feeling_phrase_scattered_tabs" -> R.string.feeling_phrase_scattered_tabs
    "feeling_cue_scattered_tabs_crowded_head" -> R.string.feeling_cue_scattered_tabs_crowded_head
    "feeling_cue_scattered_tabs_crashing" -> R.string.feeling_cue_scattered_tabs_crashing
    "feeling_state_masking" -> R.string.feeling_state_masking
    "feeling_emo_masking" -> R.string.feeling_emo_masking
    "feeling_phrase_masking_hold" -> R.string.feeling_phrase_masking_hold
    "feeling_cue_masking_hold_cant_drop" -> R.string.feeling_cue_masking_hold_cant_drop
    "feeling_cue_masking_hold_pushing_through" -> R.string.feeling_cue_masking_hold_pushing_through
    "feeling_phrase_masking_versions" -> R.string.feeling_phrase_masking_versions
    "feeling_cue_masking_versions_shaping_room" -> R.string.feeling_cue_masking_versions_shaping_room
    "feeling_cue_masking_versions_who_am_i" -> R.string.feeling_cue_masking_versions_who_am_i
    "feeling_phrase_masking_hide" -> R.string.feeling_phrase_masking_hide
    "feeling_cue_masking_hide_under_cover" -> R.string.feeling_cue_masking_hide_under_cover
    "feeling_cue_masking_hide_erasing_self" -> R.string.feeling_cue_masking_hide_erasing_self
    "feeling_phrase_masking_copy" -> R.string.feeling_phrase_masking_copy
    "feeling_cue_masking_copy_blend_in" -> R.string.feeling_cue_masking_copy_blend_in
    "feeling_cue_masking_copy_nothing_left" -> R.string.feeling_cue_masking_copy_nothing_left
    "feeling_phrase_masking_robot" -> R.string.feeling_phrase_masking_robot
    "feeling_cue_masking_robot_robot_mode" -> R.string.feeling_cue_masking_robot_robot_mode
    "feeling_cue_masking_robot_performing_tense" -> R.string.feeling_cue_masking_robot_performing_tense
    "feeling_state_frozen" -> R.string.feeling_state_frozen
    "feeling_emo_frozen" -> R.string.feeling_emo_frozen
    "feeling_phrase_frozen_stopped" -> R.string.feeling_phrase_frozen_stopped
    "feeling_cue_frozen_stopped_full_pause" -> R.string.feeling_cue_frozen_stopped_full_pause
    "feeling_cue_frozen_stopped_powered_down" -> R.string.feeling_cue_frozen_stopped_powered_down
    "feeling_phrase_frozen_body" -> R.string.feeling_phrase_frozen_body
    "feeling_cue_frozen_body_glued_heavy" -> R.string.feeling_cue_frozen_body_glued_heavy
    "feeling_cue_frozen_body_hard_to_move" -> R.string.feeling_cue_frozen_body_hard_to_move
    "feeling_phrase_frozen_mute" -> R.string.feeling_phrase_frozen_mute
    "feeling_cue_frozen_mute_slow_words" -> R.string.feeling_cue_frozen_mute_slow_words
    "feeling_cue_frozen_mute_non_verbal" -> R.string.feeling_cue_frozen_mute_non_verbal
    "feeling_phrase_frozen_choose" -> R.string.feeling_phrase_frozen_choose
    "feeling_cue_frozen_choose_no_right_option" -> R.string.feeling_cue_frozen_choose_no_right_option
    "feeling_cue_frozen_choose_paralyzed" -> R.string.feeling_cue_frozen_choose_paralyzed
    "feeling_phrase_frozen_firststep" -> R.string.feeling_phrase_frozen_firststep
    "feeling_cue_frozen_firststep_slow_react" -> R.string.feeling_cue_frozen_firststep_slow_react
    "feeling_cue_frozen_firststep_cant_initiate" -> R.string.feeling_cue_frozen_firststep_cant_initiate
    "feeling_state_fawning" -> R.string.feeling_state_fawning
    "feeling_emo_fawning" -> R.string.feeling_emo_fawning
    "feeling_phrase_fawning_role" -> R.string.feeling_phrase_fawning_role
    "feeling_cue_fawning_role_lost_in_role" -> R.string.feeling_cue_fawning_role_lost_in_role
    "feeling_cue_fawning_role_bending_fit" -> R.string.feeling_cue_fawning_role_bending_fit
    "feeling_phrase_fawning_conflict" -> R.string.feeling_phrase_fawning_conflict
    "feeling_cue_fawning_conflict_peace_any_cost" -> R.string.feeling_cue_fawning_conflict_peace_any_cost
    "feeling_cue_fawning_conflict_smoothing_over" -> R.string.feeling_cue_fawning_conflict_smoothing_over
    "feeling_phrase_fawning_toomuch" -> R.string.feeling_phrase_fawning_toomuch
    "feeling_cue_fawning_toomuch_till_empty" -> R.string.feeling_cue_fawning_toomuch_till_empty
    "feeling_cue_fawning_toomuch_eager_help" -> R.string.feeling_cue_fawning_toomuch_eager_help
    "feeling_phrase_fawning_small" -> R.string.feeling_phrase_fawning_small
    "feeling_cue_fawning_small_no_needs" -> R.string.feeling_cue_fawning_small_no_needs
    "feeling_cue_fawning_small_stay_invisible" -> R.string.feeling_cue_fawning_small_stay_invisible
    "feeling_phrase_fawning_no" -> R.string.feeling_phrase_fawning_no
    "feeling_cue_fawning_no_trapped" -> R.string.feeling_cue_fawning_no_trapped
    "feeling_cue_fawning_no_auto_yes" -> R.string.feeling_cue_fawning_no_auto_yes
    "feeling_state_shame" -> R.string.feeling_state_shame
    "feeling_emo_shame" -> R.string.feeling_emo_shame
    "feeling_phrase_shame_ruined" -> R.string.feeling_phrase_shame_ruined
    "feeling_cue_shame_ruined_cant_forgive" -> R.string.feeling_cue_shame_ruined_cant_forgive
    "feeling_cue_shame_ruined_trying_fix" -> R.string.feeling_cue_shame_ruined_trying_fix
    "feeling_phrase_shame_seen" -> R.string.feeling_phrase_shame_seen
    "feeling_cue_shame_seen_on_guard" -> R.string.feeling_cue_shame_seen_on_guard
    "feeling_cue_shame_seen_what_if_knew" -> R.string.feeling_cue_shame_seen_what_if_knew
    "feeling_phrase_shame_normal" -> R.string.feeling_phrase_shame_normal
    "feeling_cue_shame_normal_blaming_brain" -> R.string.feeling_cue_shame_normal_blaming_brain
    "feeling_cue_shame_normal_why_cant_i" -> R.string.feeling_cue_shame_normal_why_cant_i
    "feeling_phrase_shame_time" -> R.string.feeling_phrase_shame_time
    "feeling_cue_shame_time_sad_past" -> R.string.feeling_cue_shame_time_sad_past
    "feeling_cue_shame_time_regret" -> R.string.feeling_cue_shame_time_regret
    "feeling_phrase_shame_toomuch" -> R.string.feeling_phrase_shame_toomuch
    "feeling_cue_shame_toomuch_broken_wrong" -> R.string.feeling_cue_shame_toomuch_broken_wrong
    "feeling_cue_shame_toomuch_embarrassed" -> R.string.feeling_cue_shame_toomuch_embarrassed
    else -> null
}
