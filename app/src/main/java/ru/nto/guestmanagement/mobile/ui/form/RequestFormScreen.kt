package ru.nto.guestmanagement.mobile.ui.form
import android.R.attr.enabled
import androidx.compose.foundation.layout.*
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
import ru.nto.guestmanagement.mobile.di.AppContainer
import ru.nto.guestmanagement.mobile.ui.TestIds
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

private val inputDateFormat =
    DateTimeFormatter.ofPattern("dd.MM.uuuu")
        .withResolverStyle(ResolverStyle.STRICT)

private val inputTimeFormat =
    DateTimeFormatter.ofPattern("HH:mm")
        .withResolverStyle(ResolverStyle.STRICT)

@Composable
fun RequestFormScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onCreated: () -> Unit,
    onSessionExpired: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val api = remember { RequestsApi(container.httpClient) }

    var fullName by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var organization by rememberSaveable { mutableStateOf("") }
    var purpose by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf("") }
    var from by rememberSaveable { mutableStateOf("") }
    var to by rememberSaveable { mutableStateOf("") }

    var tried by rememberSaveable { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var commonError by remember { mutableStateOf("") }
    var serverErrors by remember {
        mutableStateOf<Map<String, String>>(emptyMap())
    }

    val cleanName = fullName.trim()
    val cleanPhone = phone.trim()
    val cleanOrg = organization.trim()
    val cleanPurpose = purpose.trim()

    val day = try {
        LocalDate.parse(date.trim(), inputDateFormat)
    } catch (_: Exception) {
        null
    }

    val startTime = try {
        LocalTime.parse(from.trim(), inputTimeFormat)
    } catch (_: Exception) {
        null
    }

    val endTime = try {
        LocalTime.parse(to.trim(), inputTimeFormat)
    } catch (_: Exception) {
        null
    }

    val start = if (day != null && startTime != null) {
        LocalDateTime.of(day, startTime)
    } else null

    val end = if (day != null && endTime != null) {
        LocalDateTime.of(day, endTime)
    } else null

    val errors = linkedMapOf<String, String>()

    if (cleanName.length !in 5..150) {
        errors["fullName"] = "Введите ФИО (от 5 до 150 символов)"
    }

    if (!cleanPhone.matches(Regex("\\+7[0-9]{10}"))) {
        errors["phone"] = "Введите номер в формате +7XXXXXXXXXX"
    }

    if (cleanOrg.length > 150) {
        errors["organization"] = "Не более 150 символов"
    }

    if (cleanPurpose.length !in 5..200) {
        errors["purpose"] = "Введите цель (от 5 до 200 символов)"
    }

    if (day == null) {
        errors["date"] = "Введите существующую дату в формате ДД.ММ.ГГГГ"
    }

    if (startTime == null) {
        errors["validFrom"] = "Введите время в формате ЧЧ:ММ"
    } else if (
        day != null &&
        start != null &&
        start.isBefore(container.timeProvider.now())
    ) {
        errors["validFrom"] =
            "Начало не может быть раньше текущего времени"
    }

    if (endTime == null) {
        errors["validTo"] = "Введите время в формате ЧЧ:ММ"
    } else if (
        start != null &&
        end != null &&
        !end.isAfter(start)
    ) {
        errors["validTo"] =
            "Окончание должно быть позже начала в тот же день"
    }

    fun edit(key: String, change: () -> Unit) {
        change()
        serverErrors = serverErrors - key
        commonError = ""
    }

    @Composable
    fun field(
        label: String,
        value: String,
        tag: String,
        key: String,
        errorTag: String,
        change: (String) -> Unit
    ) {
        OutlinedTextField(
            value,
            {
                edit(key) { change(it) }
            },
            label = { Text(label) },
            modifier = Modifier.fillMaxWidth().testTag(tag),
            singleLine = true
        )

        val message = serverErrors[key] ?: if (tried) errors[key] else null

        if (message != null) {
            Text(
                message,
                Modifier.testTag(errorTag),
                color = MaterialTheme.colorScheme.error
            )
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Новая заявка",
                style = MaterialTheme.typography.headlineSmall
            )

            TextButton(
                onClick = onBack,
                modifier = Modifier.testTag(TestIds.FORM_BACK)
            ) {
                Text("Назад")
            }
        }

        field(
            "ФИО гостя", fullName,
            TestIds.FORM_FULL_NAME, "fullName",
            TestIds.FORM_ERROR_FULL_NAME
        ) { fullName = it }

        field(
            "Телефон (+7XXXXXXXXXX)", phone,
            TestIds.FORM_PHONE, "phone",
            TestIds.FORM_ERROR_PHONE
        ) { phone = it }

        field(
            "Организация (необязательно)", organization,
            TestIds.FORM_ORGANIZATION, "organization",
            TestIds.FORM_ERROR_ORGANIZATION
        ) { organization = it }

        field(
            "Цель посещения", purpose,
            TestIds.FORM_PURPOSE, "purpose",
            TestIds.FORM_ERROR_PURPOSE
        ) { purpose = it }

        field(
            "Дата (ДД.ММ.ГГГГ)", date,
            TestIds.FORM_DATE, "date",
            TestIds.FORM_ERROR_DATE
        ) { date = it }

        field(
            "Время начала (ЧЧ:ММ)", from,
            TestIds.FORM_TIME_FROM, "validFrom",
            TestIds.FORM_ERROR_VALID_FROM
        ) { from = it }

        field(
            "Время окончания (ЧЧ:ММ)", to,
            TestIds.FORM_TIME_TO, "validTo",
            TestIds.FORM_ERROR_VALID_TO
        ) { to = it }

        if (commonError.isNotEmpty()) {
            Text(
                commonError,
                Modifier.testTag(TestIds.FORM_ERROR_COMMON),
                color = MaterialTheme.colorScheme.error
            )
        }

        Button(
            onClick = {
                tried = true
                commonError = ""

                if (errors.isNotEmpty() || loading) {
                    return@Button
                }

                loading = true

                scope.launch {
                    try {
                        val code = container.session.current()

                        val body = CreateRequestBody(
                            cleanName,
                            cleanPhone,
                            cleanOrg.ifEmpty { null },
                            cleanPurpose,
                            start!!.toApi(),
                            end!!.toApi()
                        )

                        val result = if (code == null) {
                            ApiResult.Unauthorized
                        } else {
                            api.create(code, body)
                        }

                        when (result) {
                            is ApiResult.Success -> onCreated()

                            ApiResult.Unauthorized -> {
                                container.session.clear()
                                onSessionExpired()
                            }

                            is ApiResult.FieldErrors -> {
                                serverErrors = result.errors
                            }

                            is ApiResult.Conflict -> {
                                commonError =
                                    "На это время уже есть заявка для указанного телефона"
                            }

                            ApiResult.Network -> {
                                commonError =
                                    "Нет связи с сервером. Проверьте подключение и повторите отправку"
                            }

                            is ApiResult.Failure -> {
                                commonError =
                                    result.message ?: "Не удалось отправить заявку"
                            }

                            else -> {
                                commonError = "Не удалось отправить заявку"
                            }
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        commonError = "Не удалось отправить заявку"
                    } finally {
                        loading = false
                    }
                }
            },
            enabled = !loading,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TestIds.FORM_SUBMIT)
        ) {
            Text("Отправить")
        }

        if (loading) {
            CircularProgressIndicator(
                Modifier.padding(top = 8.dp).testTag(TestIds.FORM_LOADING)
            )
        }
    }
}
