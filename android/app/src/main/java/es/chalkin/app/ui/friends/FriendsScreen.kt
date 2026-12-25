package es.chalkin.app.ui.friends

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.data.remote.FriendDto
import es.chalkin.app.data.remote.FriendshipRequestDto
import es.chalkin.app.data.remote.UserSearchResultDto
import es.chalkin.app.ui.components.Hairline
import es.chalkin.app.ui.components.ProfileAvatar
import es.chalkin.app.ui.components.SectionKicker
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinInk
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange
import es.chalkin.app.ui.theme.ChalkinSuccess

@Composable
fun FriendsScreen(
    onBack: () -> Unit,
    onOpenUser: (Int) -> Unit,
    viewModel: FriendsViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    var pendingRemove by remember { mutableStateOf<FriendDto?>(null) }
    LifecycleResumeEffect(Unit) {
        viewModel.reload()
        onPauseOrDispose {}
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, top = 8.dp, end = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
            }
            Text(
                "Amigos",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }

        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::setQuery,
            placeholder = { Text("Buscar usuarios…") },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        )

        if (state.searching) {
            Text(
                "Buscando…",
                color = ChalkinMuted,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }

        if (state.query.trim().length >= 2) {
            LazyColumn(
                modifier = Modifier.padding(horizontal = 20.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
            ) {
                item {
                    SectionKicker("Resultados")
                    Spacer(Modifier.height(8.dp))
                }
                items(state.results, key = { it.id }) { user ->
                    SearchResultRow(
                        user = user,
                        busy = state.actionInProgress == user.id,
                        onAdd = { viewModel.sendRequest(user.id) },
                        onOpen = { onOpenUser(user.id) },
                    )
                    Hairline()
                }
                if (state.results.isEmpty() && !state.searching) {
                    item {
                        Text(
                            "No se han encontrado usuarios.",
                            color = ChalkinMuted,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                }
            }
            return@Column
        }

        if (state.query.isBlank() && state.suggestions.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier.padding(horizontal = 20.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 8.dp),
            ) {
                item {
                    SectionKicker("Sugerencias")
                    Spacer(Modifier.height(8.dp))
                }
                items(state.suggestions, key = { "sug-${it.id}" }) { user ->
                    SearchResultRow(
                        user = user,
                        busy = state.actionInProgress == user.id,
                        onAdd = { viewModel.sendRequest(user.id) },
                        onOpen = { onOpenUser(user.id) },
                    )
                    Hairline()
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        FriendTabs(
            selected = state.tab,
            onSelect = viewModel::selectTab,
        )

        when {
            state.loading -> Text(
                "Cargando…",
                color = ChalkinMuted,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            )

            state.tab == FriendsTab.FRIENDS && state.friends.isEmpty() -> EmptyFriends(
                "Aún no tienes amigos. ¡Busca usuarios para añadir!",
            )

            state.tab == FriendsTab.REQUESTS && state.requests.isEmpty() -> EmptyFriends(
                "No tienes solicitudes pendientes.",
            )

            else -> LazyColumn(
                modifier = Modifier.padding(horizontal = 20.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
            ) {
                if (state.tab == FriendsTab.FRIENDS) {
                    items(state.friends, key = { "friend-${it.id}" }) { friend ->
                        FriendRow(
                            friend = friend,
                            busy = state.actionInProgress == friend.id,
                            onRemove = { pendingRemove = friend },
                            onOpen = { onOpenUser(friend.id) },
                        )
                        Hairline()
                    }
                } else {
                    items(state.requests, key = { "req-${it.id}" }) { request ->
                        RequestRow(
                            request = request,
                            busy = state.actionInProgress == request.id,
                            onAccept = { viewModel.accept(request) },
                            onReject = { viewModel.reject(request) },
                            onOpen = { onOpenUser(request.userId) },
                        )
                        Hairline()
                    }
                }
            }
        }
    }

    pendingRemove?.let { friend ->
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            title = { Text("Eliminar amigo") },
            text = { Text("¿Seguro que quieres eliminar a ${friend.username} de tus amigos?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.remove(friend)
                        pendingRemove = null
                    },
                ) { Text("Eliminar", color = ChalkinOrange) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemove = null }) { Text("Cancelar") }
            },
        )
    }

    state.error?.let {
        AlertDialog(
            onDismissRequest = viewModel::clearError,
            title = { Text("Error") },
            text = { Text(it) },
            confirmButton = {
                TextButton(onClick = viewModel::clearError) { Text("Entendido") }
            },
        )
    }
}

@Composable
private fun FriendTabs(
    selected: FriendsTab,
    onSelect: (FriendsTab) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        listOf(
            FriendsTab.FRIENDS to "Mis Amigos",
            FriendsTab.REQUESTS to "Solicitudes",
        ).forEach { (tab, label) ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onSelect(tab) }
                    .padding(top = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected == tab) ChalkinInk else ChalkinMuted,
                    fontWeight = if (selected == tab) FontWeight.Bold else FontWeight.Medium,
                )
                Spacer(Modifier.height(7.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(if (selected == tab) ChalkinOrange else Color.Transparent),
                )
            }
        }
    }
    Hairline()
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun SearchResultRow(
    user: UserSearchResultDto,
    busy: Boolean,
    onAdd: () -> Unit,
    onOpen: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.clickable(onClick = onOpen)) {
            ProfileAvatar(user.username, user.profilePicture, size = 44.dp)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            user.username,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f).clickable(onClick = onOpen),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        when (user.friendshipStatus) {
            "accepted" -> Text("Amigos", color = ChalkinMuted, fontSize = 13.sp)
            "pending" -> Text("Pendiente", color = ChalkinMuted, fontSize = 13.sp)
            "pending_received" -> Button(
                onClick = onAdd,
                enabled = !busy,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ChalkinSuccess),
            ) { Text("Aceptar", fontWeight = FontWeight.Bold) }
            else -> Button(
                onClick = onAdd,
                enabled = !busy,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color.White,
                    )
                } else {
                    Text("Añadir", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun FriendRow(
    friend: FriendDto,
    busy: Boolean,
    onRemove: () -> Unit,
    onOpen: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.clickable(onClick = onOpen)) {
            ProfileAvatar(friend.username, friend.profilePicture, size = 44.dp)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            friend.username,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f).clickable(onClick = onOpen),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        IconButton(onClick = onRemove, enabled = !busy) {
            Icon(Icons.Default.Delete, contentDescription = "Eliminar amigo", tint = ChalkinMuted)
        }
    }
}

@Composable
private fun RequestRow(
    request: FriendshipRequestDto,
    busy: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onOpen: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.clickable(onClick = onOpen)) {
            ProfileAvatar(
                request.userUsername ?: "?",
                request.userProfilePicture,
                size = 44.dp,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).clickable(onClick = onOpen)) {
            Text(
                request.userUsername ?: "Usuario",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "quiere ser tu amigo",
                style = MaterialTheme.typography.bodySmall,
                color = ChalkinMuted,
            )
        }
        IconButton(onClick = onReject, enabled = !busy) {
            Icon(Icons.Default.Close, contentDescription = "Rechazar", tint = ChalkinMuted)
        }
        IconButton(onClick = onAccept, enabled = !busy) {
            Icon(Icons.Default.Check, contentDescription = "Aceptar", tint = ChalkinSuccess)
        }
    }
}

@Composable
private fun EmptyFriends(message: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "🖐️",
            fontSize = 38.sp,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        Text(
            message,
            color = ChalkinMuted,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
