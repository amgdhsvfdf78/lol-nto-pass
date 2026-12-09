package ru.nto.guestmanagement.mobile.ui.list
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ru.nto.guestmanagement.mobile.data.*
import ru.nto.guestmanagement.mobile.ui.TestIds
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.input.pointer.pointerInput
import ru.nto.guestmanagement.mobile.di.AppContainer
import ru.nto.guestmanagement.mobile.ui.common.StatusLabel
import ru.nto.guestmanagement.mobile.ui.refresh.RefreshGate
import ru.nto.guestmanagement.mobile.ui.refresh.ResumeEffect

@Composable
fun RequestListScreen(
    container: AppContainer,
    onOpenDetails: (Long) -> Unit,
    onAddRequest: () -> Unit,
    onLogout: () -> Unit,
    onSessionExpired: () -> Unit,
) {

    val scope = rememberCoroutineScope()
    val api = remember { RequestsApi(container.httpClient) }
    val gate = remember { RefreshGate() }

    var filter by remember { mutableStateOf<RequestStatus?>(null) }
    var items by remember { mutableStateOf<List<RequestSummary>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var offline by remember { mutableStateOf(false) }

    fun load() {
        if (loading) return

        gate.launch(scope) {
            loading = true

            val code = container.session.current()
            val result = if (code == null) {
                ApiResult.Unauthorized
            } else {
                api.list(code, filter)
            }

            when (result) {
                is ApiResult.Success -> {
                    items = result.value
                    loaded = true
                    error = ""
                    offline = false
                }

                ApiResult.Unauthorized -> {
                    container.session.clear()
                    onSessionExpired()
                }

                ApiResult.Network -> {
                    if (loaded) offline = true
                    else error = "Не удалось загрузить заявки"
                }

                is ApiResult.Failure -> {
                    if (loaded) offline = true
                    else error = result.message ?: "Не удалось загрузить заявки"
                }

                else -> {
                    if (loaded) offline = true
                    else error = "Не удалось загрузить заявки"
                }
            }

            loading = false
        }
    }

    ResumeEffect { load() }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 12.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Мои заявки",
                style = MaterialTheme.typography.headlineSmall
            )

            Row {
                TextButton(
                    onClick = { load() },
                    modifier = Modifier.testTag(TestIds.REQUESTS_REFRESH)
                ) {
                    Text("Обновить")
                }

                TextButton(
                    onClick = {
                        scope.launch {
                            container.session.clear()
                            onLogout()
                        }
                    },
                    modifier = Modifier.testTag(TestIds.REQUESTS_LOGOUT)
                ) {
                    Text("Выйти")
                }
            }
        }

        val filters = listOf(
            null to ("Все" to TestIds.REQUESTS_FILTER_ALL),
            RequestStatus.PENDING to ("На рассмотрении" to TestIds.REQUESTS_FILTER_PENDING),
            RequestStatus.APPROVED to ("Одобрены" to TestIds.REQUESTS_FILTER_APPROVED),
            RequestStatus.REJECTED to ("Отклонены" to TestIds.REQUESTS_FILTER_REJECTED),
            RequestStatus.CANCELLED to ("Отменены" to TestIds.REQUESTS_FILTER_CANCELLED)
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            filters.forEach { (status, pair) ->
                FilterChip(
                    selected = filter == status,
                    onClick = {
                        if (filter != status) {
                            gate.cancel()
                            loading = false
                            filter = status
                            load()
                        }
                    },
                    label = { Text(pair.first) },
                    modifier = Modifier.testTag(pair.second)
                )
            }
        }

        Button(
            onClick = onAddRequest,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
                .testTag(TestIds.REQUESTS_ADD)
        ) {
            Text("Новая заявка")
        }

        if (offline) {
            Text(
                "Нет связи",
                Modifier.testTag(TestIds.REQUESTS_OFFLINE),
                color = MaterialTheme.colorScheme.error
            )
        }

        if (error.isNotEmpty()) {
            Text(
                error,
                Modifier.testTag(TestIds.REQUESTS_ERROR),
                color = MaterialTheme.colorScheme.error
            )
        }

        if (!loaded && loading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        if (loaded && items.isEmpty() && error.isEmpty()) {
            Text(
                "Заявок нет",
                Modifier.testTag(TestIds.REQUESTS_EMPTY)
            )
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(items) { index, item ->
                Card(
                    Modifier
                        .fillMaxWidth()
                        .pointerInput(item.id) {
                            detectTapGestures {
                                onOpenDetails(item.id)
                            }
                        }
                        .testTag(TestIds.requestsPos(index))
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            item.fullName,
                            Modifier.testTag(TestIds.REQUEST_NAME),
                            style = MaterialTheme.typography.titleMedium
                        )

                        Text(
                            formatDate(item.validFrom),
                            Modifier.testTag(TestIds.REQUEST_DATE)
                        )

                        Text(
                            formatInterval(item.validFrom, item.validTo),
                            Modifier.testTag(TestIds.REQUEST_TIME)
                        )

                        StatusLabel(item.status, TestIds.REQUEST_STATUS)
                    }
                }
            }
        }
    }
}

