package ru.nto.guestmanagement.mobile.ui.login
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ru.nto.guestmanagement.mobile.data.ApiResult
import ru.nto.guestmanagement.mobile.data.RequestsApi
import ru.nto.guestmanagement.mobile.di.AppContainer
import ru.nto.guestmanagement.mobile.ui.TestIds

    @Composable
    fun LoginScreen(
        container: AppContainer,
        sessionExpired: Boolean,
        onLoggedIn: () -> Unit
    ) {
        val scope = rememberCoroutineScope()
        var code by rememberSaveable { mutableStateOf("") }
        var loading by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf("") }
        var checked by remember { mutableStateOf(false) }

        val api = remember { RequestsApi(container.httpClient) }

        LaunchedEffect(Unit) {
            if (!checked) {
                checked = true
                val saved = container.session.current()
                if (!saved.isNullOrEmpty()) onLoggedIn()
            }
        }

        val valid = code.matches(Regex("[A-Za-z0-9]{4}"))

        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text("Вход", style = MaterialTheme.typography.headlineMedium)

            Spacer(Modifier.height(20.dp))

            OutlinedTextField(
                value = code,
                onValueChange = {
                    code = it
                    error = ""
                },
                label = { Text("Код сотрудника") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag(TestIds.AUTH_CODE),
                enabled = !loading
            )

            if (sessionExpired) {
                Text(
                    "Сессия завершена",
                    Modifier.testTag(TestIds.AUTH_SESSION_EXPIRED)
                )
            }

            if (error.isNotEmpty()) {
                Text(
                    error,
                    Modifier.testTag(TestIds.AUTH_ERROR),
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = {
                    if (!valid || loading) return@Button

                    error = ""
                    loading = true

                    scope.launch {
                        try {
                            when (val result = api.auth(code)) {
                                is ApiResult.Success -> {
                                    container.session.save(code)
                                    onLoggedIn()
                                }

                                ApiResult.Unauthorized -> {
                                    error = "Неверный код сотрудника"
                                }

                                ApiResult.Network -> {
                                    error = "Нет связи с сервером"
                                }

                                is ApiResult.Failure -> {
                                    error = result.message ?: "Не удалось войти"
                                }

                                else -> {
                                    error = "Не удалось войти"
                                }
                            }
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            error = "Не удалось выполнить вход"
                        } finally {
                            loading = false
                        }
                    }
                },
                enabled = valid && !loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(TestIds.AUTH_SUBMIT)
            ) {
                Text("Войти")
            }

            if (loading) {
                CircularProgressIndicator(
                    Modifier.padding(top = 12.dp).testTag(TestIds.AUTH_LOADING)
                )
            }
        }
    }

