package com.jerryteam.jokerbox.core.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jerryteam.jokerbox.core.R

@Composable
fun JokerBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilledTonalIconButton(
        onClick = onClick,
        modifier = modifier.padding(start = 6.dp, end = 4.dp),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        )
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_joker_arrow_back),
            contentDescription = stringResource(R.string.joker_core_action_back),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
fun JokerMoreButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_joker_more_vert),
            contentDescription = stringResource(R.string.joker_core_action_more),
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
fun JokerClearButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_joker_close),
            contentDescription = stringResource(R.string.joker_core_action_clear),
            modifier = Modifier.size(20.dp)
        )
    }
}
