package com.librarium.app.feature.grouping

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.librarium.app.R
import com.librarium.app.design.component.MetaText
import com.librarium.app.design.component.SectionHeader
import com.librarium.app.design.theme.LocalLibrariumColors

@Composable
internal fun GroupMembersSection(
    state: GroupDetailUi,
    onOpenWork: (String) -> Unit,
    onAddWork: () -> Unit,
    onMarkCompleted: (String) -> Unit,
    onMove: (String, Int) -> Unit,
    onRemove: (String) -> Unit,
) {
    SectionHeader(
        title = stringResource(R.string.group_members),
        actionLabel = stringResource(R.string.group_add_work),
        onAction = onAddWork,
    )
    if (state.members.isEmpty()) {
        MetaText(stringResource(R.string.group_no_members))
        return
    }
    state.members.forEachIndexed { index, member ->
        GroupMemberRow(
            member = member,
            index = index,
            onClick = { onOpenWork(member.workId) },
            onMarkCompleted = { onMarkCompleted(member.workId) },
            onMoveUp = { onMove(member.workId, -1) },
            onMoveDown = { onMove(member.workId, 1) },
            onRemove = { onRemove(member.workId) },
        )
    }
}

@Composable
private fun GroupMemberRow(
    member: GroupMemberUi,
    index: Int,
    onClick: () -> Unit,
    onMarkCompleted: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = LocalLibrariumColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = member.positionLabel ?: (index + 1).toString(),
            style = MaterialTheme.typography.labelMedium,
            color = colors.inkSecondary,
            modifier = Modifier.width(24.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = member.title, style = MaterialTheme.typography.titleSmall, color = colors.ink)
            if (member.authors.isNotBlank()) MetaText(member.authors)
        }
        IconButton(onClick = onMarkCompleted) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = stringResource(R.string.mark_completed),
                tint = if (member.completed) colors.success else colors.divider,
            )
        }
        IconButton(onClick = onMoveUp) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowUp,
                contentDescription = stringResource(R.string.action_move_up),
                tint = colors.inkSecondary,
            )
        }
        IconButton(onClick = onMoveDown) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = stringResource(R.string.action_move_down),
                tint = colors.inkSecondary,
            )
        }
        IconButton(onClick = onRemove) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = stringResource(R.string.action_remove),
                tint = colors.inkSecondary,
            )
        }
    }
}
