package ru.nto.guestmanagement.mobile.ui.details
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ru.nto.guestmanagement.mobile.data.*
import ru.nto.guestmanagement.mobile.di.AppContainer
import ru.nto.guestmanagement.mobile.ui.TestIds
import ru.nto.guestmanagement.mobile.ui.common.StatusLabel
import ru.nto.guestmanagement.mobile.ui.refresh.RefreshGate
import ru.nto.guestmanagement.mobile.ui.refresh.ResumeEffect

@Composable
fun RequestDetailsScreen(
    container: AppContainer,
    requestId: Long,
    onBack: () -> Unit,
    onSessionExpired: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val api = remember { RequestsApi(container.httpClient) }
    val gate = remember { RefreshGate() }

    var details by remember { mutableStateOf<RequestDetails?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var offline by remember { mutableStateOf(false) }
    var cancelError by remember { mutableStateOf("") }
    var conflictMessage by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var cancelling by remember { mutableStateOf(false) }

    fun load() {
        if (loading) return

        gate.launch(scope) {
            loading = true

            val code = container.session.current()

            val result = if (code == null) {
                ApiResult.Unauthorized
            } else {
                api.get(code, requestId)
            }

            when (result) {
                is ApiResult.Success -> {
                    details = result.value
                    error = ""
                    offline = false
                }

                ApiResult.Unauthorized -> {
                    container.session.clear()
                    onSessionExpired()
                }

                ApiResult.Network -> {
                    if (details != null) offline = true
                    else error = "Не удалось загрузить заявку"
                }

                ApiResult.NotFound -> {
                    if (details != null) offline = true
                    else error = "Заявка не найдена"
                }

                is ApiResult.Failure -> {
                    if (details != null) offline = true
                    else error = result.message ?: "Не удалось загрузить заявку"
                }

                else -> {
                    if (details != null) offline = true
                    else error = "Не удалось загрузить заявку"
                }
            }

            loading = false
        }
    }

    ResumeEffect { load() }

    Column(
        Modifier.fillMaxSize().padding(16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Заявка",
                style = MaterialTheme.typography.headlineSmall
            )

            TextButton(
                onClick = onBack,
                modifier = Modifier.testTag(TestIds.DETAILS_BACK)
            ) {
                Text("Назад")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
                onClick = { load() },
                modifier = Modifier.testTag(TestIds.DETAILS_REFRESH)
            ) {
                Text("Обновить")
            }

            if (details?.status == RequestStatus.PENDING) {
                Button(
                    onClick = { confirm = true },
                    enabled = !cancelling,
                    modifier = Modifier.testTag(TestIds.DETAILS_CANCEL)
                ) {
                    Text("Отменить заявку")
                }
            }
        }

        if (offline) {
            Text(
                "Нет связи",
                Modifier.testTag(TestIds.DETAILS_OFFLINE),
                color = MaterialTheme.colorScheme.error
            )
        }

        if (error.isNotEmpty()) {
            Text(
                error,
                Modifier.testTag(TestIds.DETAILS_ERROR),
                color = MaterialTheme.colorScheme.error
            )

            TextButton(
                onClick = { load() },
                modifier = Modifier.testTag(TestIds.DETAILS_RETRY)
            ) {
                Text("Повторить")
            }
        }

        if (loading && details == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        if (conflictMessage) {
            Text(
                "Заявка уже рассмотрена",
                color = MaterialTheme.colorScheme.error
            )
        }

        if (cancelError.isNotEmpty()) {
            Text(
                cancelError,
                Modifier.testTag(TestIds.DETAILS_CANCEL_ERROR),
                color = MaterialTheme.colorScheme.error
            )
        }

        details?.let { d ->
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("ID: ${d.id}", Modifier.testTag(TestIds.DETAILS_ID))
                Text("ФИО: ${d.fullName}", Modifier.testTag(TestIds.DETAILS_NAME))
                Text("Телефон: ${d.phone}", Modifier.testTag(TestIds.DETAILS_PHONE))

                if (!d.organization.isNullOrBlank()) {
                    Text(
                        "Организация: ${d.organization}",
                        Modifier.testTag(TestIds.DETAILS_ORGANIZATION)
                    )
                }

                Text(
                    "Цель: ${d.purpose}",
                    Modifier.testTag(TestIds.DETAILS_PURPOSE)
                )

                Text(
                    "Начало: ${formatDateTime(d.validFrom)}",
                    Modifier.testTag(TestIds.DETAILS_VALID_FROM)
                )

                Text(
                    "Окончание: ${formatDateTime(d.validTo)}",
                    Modifier.testTag(TestIds.DETAILS_VALID_TO)
                )

                Row(
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    Text("Статус: ")
                    StatusLabel(d.status, TestIds.DETAILS_STATUS)
                }

                Text(
                    "Создана: ${formatDateTime(d.createdAt)}",
                    Modifier.testTag(TestIds.DETAILS_CREATED_AT)
                )

                Text(
                    "Изменена: ${formatDateTime(d.updatedAt)}",
                    Modifier.testTag(TestIds.DETAILS_UPDATED_AT)
                )

                if (
                    d.status == RequestStatus.REJECTED &&
                    !d.comment.isNullOrBlank()
                ) {
                    Text(
                        "Комментарий охраны: ${d.comment}",
                        Modifier.testTag(TestIds.DETAILS_COMMENT)
                    )
                }
            }
        }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Отменить заявку?") },
            text = {
                Text("Вы действительно хотите отменить заявку?")
            },
            confirmButton = {
                TextButton(
                    modifier = Modifier.testTag(TestIds.DETAILS_CANCEL_CONFIRM),
                    onClick = {
                        confirm = false

                        if (cancelling) return@TextButton

                        cancelling = true

                        scope.launch {
                            val code = container.session.current()

                            val result = if (code == null) {
                                ApiResult.Unauthorized
                            } else {
                                api.cancel(code, requestId)
                            }

                            when (result) {
                                is ApiResult.Success -> {
                                    details = result.value
                                    cancelError = ""
                                    conflictMessage = false
                                }

                                ApiResult.Unauthorized -> {
                                    container.session.clear()
                                    onSessionExpired()
                                }

                                is ApiResult.Conflict -> {
                                    conflictMessage = true
                                    load()
                                }

                                ApiResult.Network -> {
                                    cancelError = "Нет связи. Повторите отмену"
                                }

                                is ApiResult.Failure -> {
                                    cancelError =
                                        result.message ?: "Не удалось отменить заявку"
                                }

                                else -> {
                                    cancelError = "Не удалось отменить заявку"
                                }
                            }

                            cancelling = false
                        }
                    }
                ) {
                    Text("Отменить заявку")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirm = false },
                    modifier = Modifier.testTag(TestIds.DETAILS_CANCEL_DISMISS)
                ) {
                    Text("Назад")
                }
            }
        )
    }
}