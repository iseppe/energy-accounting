package com.empathie.energyaccounting.ui.daily

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.empathie.energyaccounting.R
import com.empathie.energyaccounting.domain.model.FeelingCueSpec
import com.empathie.energyaccounting.domain.model.FeelingPhraseSpec
import com.empathie.energyaccounting.domain.model.FeelingStateCatalog
import com.empathie.energyaccounting.domain.model.FeelingStateSelection
import com.empathie.energyaccounting.domain.model.FeelingStateSpec
import com.empathie.energyaccounting.ui.common.FeelingSearchMatch
import com.empathie.energyaccounting.ui.common.LocalAppHaptics
import com.empathie.energyaccounting.ui.common.feelingCueLabel
import com.empathie.energyaccounting.ui.common.feelingEmotionSubtitle
import com.empathie.energyaccounting.ui.common.feelingPhraseLabel
import com.empathie.energyaccounting.ui.common.feelingStateColor
import com.empathie.energyaccounting.ui.common.feelingStateName
import com.empathie.energyaccounting.ui.common.formatFeelingStateCompact
import com.empathie.energyaccounting.ui.common.searchFeelingPhrases
import com.empathie.energyaccounting.ui.theme.LocalEmpathieColors

private enum class FeelingPickerMode { WHEEL, LIST }

/**
 * Modal picker for the optional three-level Feeling State check-in.
 *
 * [initialSelection] seeds the local draft and stays the visibility baseline so a
 * historical retired state/phrase/cue remains visible while editing. Close and
 * system back call [onDismiss] without committing; Clear commits `null`; Use
 * commits the current local selection at whatever depth the user stopped.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun FeelingStatePickerSheet(
    initialSelection: FeelingStateSelection?,
    onConfirm: (FeelingStateSelection?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalAppHaptics.current
    val colors = LocalEmpathieColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetSurface = MaterialTheme.colorScheme.surface
    val maxSheetHeight = (LocalConfiguration.current.screenHeightDp * 0.9f).dp

    var localSelection by remember(initialSelection) { mutableStateOf(initialSelection) }
    var mode by remember { mutableStateOf(FeelingPickerMode.WHEEL) }
    var searchQuery by remember { mutableStateOf("") }

    val visibleStates = remember(initialSelection) {
        FeelingStateCatalog.visibleStates(selectedStateId = initialSelection?.stateId)
    }
    val selectedState = localSelection?.stateId?.let { stateId ->
        visibleStates.firstOrNull { it.id == stateId }
            ?: FeelingStateCatalog.findState(stateId)
    }
    val selectedStateId = localSelection?.stateId

    fun selectState(state: FeelingStateSpec) {
        searchQuery = ""
        if (localSelection?.stateId != state.id) {
            localSelection = FeelingStateSelection(state.id)
        }
    }

    fun togglePhrase(state: FeelingStateSpec, phrase: FeelingPhraseSpec) {
        haptics.tick()
        val current = localSelection
        localSelection = if (current?.stateId == state.id && current.phraseId == phrase.id) {
            FeelingStateSelection(state.id)
        } else {
            FeelingStateSelection(state.id, phrase.id)
        }
    }

    fun toggleCue(
        state: FeelingStateSpec,
        phrase: FeelingPhraseSpec,
        cue: FeelingCueSpec,
    ) {
        haptics.tick()
        val current = localSelection
        localSelection = if (
            current?.stateId == state.id &&
            current.phraseId == phrase.id &&
            current.cueId == cue.id
        ) {
            FeelingStateSelection(state.id, phrase.id)
        } else {
            FeelingStateSelection(state.id, phrase.id, cue.id)
        }
    }

    val currentSelection = localSelection
    val useLabel = if (currentSelection == null) {
        stringResource(R.string.feeling_state_use_empty)
    } else {
        stringResource(
            R.string.feeling_state_use_prefix,
            formatFeelingStateCompact(context, currentSelection),
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetSurface,
        contentWindowInsets = {
            WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical)
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.feeling_state_picker_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        haptics.tick()
                        onDismiss()
                    },
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.close),
                    )
                }
            }

            ModeToggle(
                mode = mode,
                onModeChange = { newMode ->
                    haptics.tick()
                    mode = newMode
                },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.feeling_state_search_placeholder),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = null)
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    shape = RoundedCornerShape(50),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.surfaceRaised,
                        unfocusedContainerColor = colors.surfaceRaised,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = colors.border,
                        focusedLeadingIconColor = MaterialTheme.colorScheme.primary,
                        unfocusedLeadingIconColor = colors.onSurfaceMuted,
                        focusedPlaceholderColor = colors.onSurfaceMuted,
                        unfocusedPlaceholderColor = colors.onSurfaceMuted,
                        cursorColor = MaterialTheme.colorScheme.primary,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = {
                        haptics.tick()
                        localSelection = FeelingStateCatalog.NOT_SURE_SELECTION
                        searchQuery = ""
                    },
                    modifier = Modifier.height(56.dp),
                ) {
                    Text(stringResource(R.string.feeling_state_not_sure))
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (searchQuery.isNotBlank()) {
                    SearchResults(
                        query = searchQuery,
                        visibleStates = visibleStates,
                        onSelect = { match ->
                            haptics.tick()
                            localSelection = FeelingStateSelection(
                                stateId = match.state.id,
                                phraseId = match.phrase.id,
                            )
                            mode = FeelingPickerMode.LIST
                            searchQuery = ""
                        },
                    )
                } else {
                    when (mode) {
                        FeelingPickerMode.WHEEL -> {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                FeelingStateWheel(
                                    states = visibleStates,
                                    selectedStateId = selectedStateId,
                                    onSelectState = ::selectState,
                                    sheetSurface = sheetSurface,
                                )
                            }
                        }

                        FeelingPickerMode.LIST -> {
                            if (selectedState == null) {
                                StateGrid(
                                    states = visibleStates,
                                    selectedStateId = selectedStateId,
                                    onSelectState = { state ->
                                        haptics.tick()
                                        selectState(state)
                                    },
                                )
                            } else {
                                Breadcrumb(
                                    selectedState = selectedState,
                                    onAllStates = {
                                        haptics.tick()
                                        localSelection = null
                                    },
                                )
                            }
                        }
                    }

                    if (selectedState != null) {
                        Level2And3(
                            state = selectedState,
                            selection = localSelection,
                            initialSelection = initialSelection,
                            onTogglePhrase = { phrase -> togglePhrase(selectedState, phrase) },
                            onToggleCue = { phrase, cue ->
                                toggleCue(selectedState, phrase, cue)
                            },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = {
                        haptics.tick()
                        onConfirm(null)
                    },
                    enabled = initialSelection != null || localSelection != null,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.feeling_state_clear))
                }
                Button(
                    onClick = {
                        haptics.tick()
                        onConfirm(localSelection)
                    },
                    enabled = localSelection != null,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Text(
                        text = useLabel,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeToggle(
    mode: FeelingPickerMode,
    onModeChange: (FeelingPickerMode) -> Unit,
) {
    val colors = LocalEmpathieColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(colors.surfaceRaised)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        FeelingPickerMode.entries.forEach { option ->
            val selected = option == mode
            val label = stringResource(
                when (option) {
                    FeelingPickerMode.WHEEL -> R.string.feeling_state_mode_wheel
                    FeelingPickerMode.LIST -> R.string.feeling_state_mode_list
                },
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                } else {
                    Color.Transparent
                },
                border = if (selected) {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                } else {
                    null
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .selectable(
                        selected = selected,
                        role = Role.Tab,
                        onClick = { onModeChange(option) },
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            colors.onSurfaceMuted
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun StateGrid(
    states: List<FeelingStateSpec>,
    selectedStateId: String?,
    onSelectState: (FeelingStateSpec) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        states.chunked(2).forEach { rowStates ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowStates.forEach { state ->
                    StateCard(
                        state = state,
                        selected = state.id == selectedStateId,
                        onClick = { onSelectState(state) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowStates.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun StateCard(
    state: FeelingStateSpec,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalEmpathieColors.current
    val context = LocalContext.current
    val stateColor = feelingStateColor(colors, state.id)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) stateColor.copy(alpha = 0.18f) else colors.surfaceRaised,
        border = BorderStroke(1.dp, if (selected) stateColor else colors.border),
        modifier = modifier
            .heightIn(min = 56.dp)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(stateColor),
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = feelingStateName(context, state.id),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = feelingEmotionSubtitle(context, state.id),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun Breadcrumb(
    selectedState: FeelingStateSpec,
    onAllStates: () -> Unit,
) {
    val colors = LocalEmpathieColors.current
    val context = LocalContext.current
    val stateColor = feelingStateColor(colors, selectedState.id)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TextButton(
            onClick = onAllStates,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Icon(
                Icons.Filled.ChevronLeft,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(2.dp))
            Text(stringResource(R.string.feeling_state_all_states))
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = stateColor.copy(alpha = 0.18f),
            border = BorderStroke(1.dp, stateColor),
            modifier = Modifier
                .weight(1f, fill = false)
                .heightIn(min = 48.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(stateColor),
                )
                Text(
                    text = feelingStateName(context, selectedState.id),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Level2And3(
    state: FeelingStateSpec,
    selection: FeelingStateSelection?,
    initialSelection: FeelingStateSelection?,
    onTogglePhrase: (FeelingPhraseSpec) -> Unit,
    onToggleCue: (FeelingPhraseSpec, FeelingCueSpec) -> Unit,
) {
    val colors = LocalEmpathieColors.current
    val context = LocalContext.current
    val stateColor = feelingStateColor(colors, state.id)
    val historyPhraseId = initialSelection
        ?.takeIf { it.stateId == state.id }
        ?.phraseId
    val phrases = FeelingStateCatalog.visiblePhrases(state, historyPhraseId)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.feeling_state_step2_hint),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurfaceMuted,
        )
        phrases.forEach { phrase ->
            val phraseActive = selection?.stateId == state.id &&
                selection.phraseId == phrase.id
            PhraseCard(
                phrase = phrase,
                stateId = state.id,
                accent = stateColor,
                active = phraseActive,
                onClick = { onTogglePhrase(phrase) },
            )
            if (phraseActive) {
                val historyCueId = initialSelection
                    ?.takeIf { it.stateId == state.id && it.phraseId == phrase.id }
                    ?.cueId
                val cues = FeelingStateCatalog.visibleCues(phrase, historyCueId)
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    cues.forEach { cue ->
                        CuePill(
                            label = feelingCueLabel(context, state.id, phrase.id, cue.id),
                            selected = selection.cueId == cue.id,
                            accent = stateColor,
                            onClick = { onToggleCue(phrase, cue) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhraseCard(
    phrase: FeelingPhraseSpec,
    stateId: String,
    accent: Color,
    active: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalEmpathieColors.current
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (active) accent.copy(alpha = 0.16f) else colors.surfaceRaised,
        border = BorderStroke(1.dp, if (active) accent else colors.border),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .selectable(
                selected = active,
                role = Role.RadioButton,
                onClick = onClick,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = feelingPhraseLabel(context, stateId, phrase.id),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.weight(1f),
            )
            if (active) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun CuePill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    val colors = LocalEmpathieColors.current
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) accent.copy(alpha = 0.22f) else colors.surfaceRaised,
        border = BorderStroke(1.dp, if (selected) accent else colors.border),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (selected) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
    }
}

@Composable
private fun SearchResults(
    query: String,
    visibleStates: List<FeelingStateSpec>,
    onSelect: (FeelingSearchMatch) -> Unit,
) {
    val colors = LocalEmpathieColors.current
    val context = LocalContext.current
    val matches = searchFeelingPhrases(context, query, visibleStates)
    if (matches.isEmpty()) {
        Text(
            text = stringResource(R.string.feeling_state_no_results),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceMuted,
            modifier = Modifier.padding(vertical = 16.dp),
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            matches.forEach { match ->
                SearchResultRow(
                    match = match,
                    onClick = { onSelect(match) },
                )
            }
        }
    }
}

@Composable
private fun SearchResultRow(
    match: FeelingSearchMatch,
    onClick: () -> Unit,
) {
    val colors = LocalEmpathieColors.current
    val context = LocalContext.current
    val stateColor = feelingStateColor(colors, match.state.id)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceRaised,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(stateColor),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = feelingPhraseLabel(context, match.state.id, match.phrase.id),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = feelingStateName(context, match.state.id),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceMuted,
                )
            }
        }
    }
}
